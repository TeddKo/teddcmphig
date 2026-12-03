package io.tedd.cmp.hig.glass.gl

import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGL15
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLUtils
import android.os.Handler
import android.os.HandlerThread
import android.os.Build
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.view.Surface
import androidx.annotation.RequiresApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

/** 모든 글래스가 공유하는 GL 스레드. 호출 스레드는 [call] 이 끝날 때까지 기다린다. */
internal object GlThread {
    private val thread = HandlerThread("cmphig-gl", Process.THREAD_PRIORITY_DISPLAY).also { it.start() }
    private val handler = Handler(thread.looper)

    val engine: GlEngine? by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        try {
            call { GlEngine.create() }
        } catch (e: GlTimeoutException) {
            GlFallback.trip()
            null
        }
    }

    private val warmStarted = AtomicBoolean(false)

    /**
     * 첫 글래스 그리기 전에 엔진(EGL 컨텍스트·셰이더 프로그램)을 별도 스레드에서 미리 만든다. 지연 초기화는 GL 스레드 안에서 직접 밟으면
     * UI 스레드가 먼저 잠근 경우 서로 기다리므로 GL 스레드가 아닌 호출 전용 스레드에서 밟고, UI 스레드는 끝날 때까지 잠금에서 기다릴 뿐이다.
     * 첫 프레임에 UI 스레드가 엔진 생성(24~43ms)을 동기로 기다리던 끊김을 없앤다. 호출은 프로세스당 한 번만 스레드를 띄운다.
     */
    fun warmUp() {
        if (!warmStarted.compareAndSet(false, true)) return
        thread(name = "cmphig-gl-warm", isDaemon = true) {
            try {
                engine
            } catch (e: RuntimeException) {
                Unit
            }
        }
    }

    /** 기다리지 않고 GL 스레드에 작업을 올린다. 완료 통지는 호출 쪽 책임. */
    fun post(block: () -> Unit) {
        handler.post(block)
    }

    /** 해제용. 안전장치가 켜진 뒤에는 GL 스레드가 멈췄을 수 있어 기다리지 않고 올리기만 한다. */
    fun release(block: () -> Unit) {
        if (GlFallback.tripped || GlKickRegistry.suspected()) {
            post(block)
            return
        }
        try {
            call(block)
        } catch (e: GlTimeoutException) {
            GlKickRegistry.suspectUntil = SystemClock.uptimeMillis() + GlTimeoutMs
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) GlFallback.trip()
        }
    }

    @Suppress("UNCHECKED_CAST")
    fun <T> call(block: () -> T): T {
        if (Looper.myLooper() === thread.looper) return block()
        val latch = CountDownLatch(1)
        var result: Any? = null
        var error: Throwable? = null
        handler.post {
            try {
                result = block()
            } catch (t: Throwable) {
                error = t
            }
            latch.countDown()
        }
        if (!latch.await(GlTimeoutMs, TimeUnit.MILLISECONDS)) throw GlTimeoutException("GL 스레드 호출 시간 초과")
        error?.let { throw it }
        return result as T
    }
}

/** 프레임 도착 콜백 전용 스레드. GL 스레드가 대기하는 동안에도 콜백이 전달되도록 GL 스레드와 분리한다. */
internal object CallbackHandler {
    val handler = Handler(HandlerThread("cmphig-gl-cb").also { it.start() }.looper)
}

private const val FrameWaitMs = 100L

/** GPU 완료 펜스를 기다리는 최대 시간(나노초). */
private const val FenceWaitNs = 1_000_000_000L

/** EGL 1.5 펜스. EGL15 는 API 29 부터라 별도 객체로 두어 그 미만에서 [GlEngine] 클래스 검증에 섞이지 않게 한다. */
@RequiresApi(Build.VERSION_CODES.Q)
private object GlFence {
    /** 펜스가 신호를 받으면 true. 만들지 못했거나 시간 초과·실패면 false 이며 호출 쪽이 [GLES20.glFinish] 로 대신한다. */
    fun await(display: EGLDisplay): Boolean = try {
        val sync = EGL15.eglCreateSync(display, EGL15.EGL_SYNC_FENCE, longArrayOf(EGL14.EGL_NONE.toLong()), 0)
        if (sync == null || sync == EGL15.EGL_NO_SYNC) {
            false
        } else {
            val result = EGL15.eglClientWaitSync(display, sync, EGL15.EGL_SYNC_FLUSH_COMMANDS_BIT, FenceWaitNs)
            EGL15.eglDestroySync(display, sync)
            result == EGL15.EGL_CONDITION_SATISFIED
        }
    } catch (e: RuntimeException) {
        false
    }
}

/** GL 스레드 응답을 기다리는 최대 시간. 넘기면 [GlTimeoutException] 으로 GL 스레드 정지로 판정한다. */
internal const val GlTimeoutMs = 3000L

/** GL 스레드가 제한 시간 안에 응답하지 않았음을 나타내는 예외. */
internal open class GlTimeoutException(message: String) : IllegalStateException(message)

/** 다른 글래스의 선제 렌더 대기 중 난 시간 초과. 정지는 그 글래스가 처리하므로 기다린 쪽은 연속 횟수에 더하지 않는다. */
internal class GlDrainTimeoutException : GlTimeoutException("선제 렌더 대기 시간 초과")

/** 컴파일된 GL 프로그램 하나와 유니폼 위치 캐시. */
internal class GlProgram(vertex: String, fragment: String) {
    val id: Int
    private val locations = HashMap<String, Int>()

    init {
        val v = compile(GLES20.GL_VERTEX_SHADER, vertex)
        val f = compile(GLES20.GL_FRAGMENT_SHADER, fragment)
        id = GLES20.glCreateProgram()
        GLES20.glAttachShader(id, v)
        GLES20.glAttachShader(id, f)
        GLES20.glBindAttribLocation(id, 0, "aPos")
        GLES20.glLinkProgram(id)
        val status = IntArray(1)
        GLES20.glGetProgramiv(id, GLES20.GL_LINK_STATUS, status, 0)
        check(status[0] != 0) { "프로그램 링크 실패: ${GLES20.glGetProgramInfoLog(id)}" }
        GLES20.glDeleteShader(v)
        GLES20.glDeleteShader(f)
    }

    fun u(name: String): Int = locations.getOrPut(name) { GLES20.glGetUniformLocation(id, name) }

    private fun compile(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val status = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, status, 0)
        check(status[0] != 0) { "셰이더 컴파일 실패: ${GLES20.glGetShaderInfoLog(shader)}" }
        return shader
    }

    fun release() = GLES20.glDeleteProgram(id)
}

/** 프레임버퍼 텍스처 하나. 크기가 바뀔 때만 다시 만든다. */
internal class GlTarget {
    var tex = 0
        private set
    var fbo = 0
        private set
    var width = 0
        private set
    var height = 0
        private set

    fun ensure(w: Int, h: Int) {
        if (tex != 0 && w == width && h == height) return
        release()
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        tex = ids[0]
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
        GLES20.glGenFramebuffers(1, ids, 0)
        fbo = ids[0]
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, fbo)
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, tex, 0)
        width = w
        height = h
    }

    fun release() {
        if (tex == 0) return
        GLES20.glDeleteFramebuffers(1, intArrayOf(fbo), 0)
        GLES20.glDeleteTextures(1, intArrayOf(tex), 0)
        tex = 0
        fbo = 0
        width = 0
        height = 0
    }
}

/** 소스 층 하나를 받는 SurfaceTexture. 생성·해제·[latch] 는 GL 스레드에서만. */
internal class GlSourceTexture(val width: Int, val height: Int) {
    val texId: Int
    val surfaceTexture: SurfaceTexture
    val surface: Surface
    val matrix = FloatArray(16)

    /** 새 프레임이 큐에 올라 아직 텍스처로 가져오지 않았으면 true. UI 스레드가 쓰고 GL 스레드가 읽는다. */
    @Volatile
    var pendingLatch = false
    private val frameSignal = Semaphore(0)

    /** 기록 직전에 부르는 신호 초기화. 하드웨어 캔버스 제출은 비동기라 프레임 도착 콜백이 올 때까지 [latchNow] 가 기다린다. */
    fun expectFrame() {
        frameSignal.drainPermits()
        pendingLatch = true
    }

    init {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        texId = ids[0]
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, texId)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        surfaceTexture = SurfaceTexture(texId)
        surfaceTexture.setDefaultBufferSize(width, height)
        surfaceTexture.setOnFrameAvailableListener({ frameSignal.release() }, CallbackHandler.handler)
        surface = Surface(surfaceTexture)
    }

    fun latchNow() {
        frameSignal.tryAcquire(FrameWaitMs, TimeUnit.MILLISECONDS)
        surfaceTexture.updateTexImage()
        surfaceTexture.getTransformMatrix(matrix)
        pendingLatch = false
    }

    fun release() {
        surface.release()
        surfaceTexture.release()
        GLES20.glDeleteTextures(1, intArrayOf(texId), 0)
    }
}

/**
 * GL 스레드 전용 EGL·ES2 자원. 컨텍스트 하나를 모든 글래스가 공유하고 창 표면은 글래스마다 따로 만든다.
 * 렌더 패스는 합성 → (색·다운샘플 → 블러 2패스) → 렌즈·마스크 순이다.
 */
internal class GlEngine private constructor(
    private val display: EGLDisplay,
    private val config: EGLConfig,
    private val context: EGLContext,
    private val pbuffer: EGLSurface,
) {
    private val quad: FloatBuffer = ByteBuffer.allocateDirect(8 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().also {
        it.put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
        it.position(0)
    }
    private val maskTextures = LinkedHashMap<Bitmap, Int>(16, 0.75f, true)
    private val dummyMask: Int
    val compose = GlProgram(VertexSource, ComposeSource)
    val prefilter = GlProgram(VertexSource, PrefilterSource)
    val blur = GlProgram(VertexSource, BlurSource)
    val lens = GlProgram(VertexSource, lensShaderSource())
    val lensDirect = GlProgram(VertexSource, lensShaderSource(direct = true))
    val lensPlain = GlProgram(VertexSource, lensShaderSource(plain = true))
    val lensDirectPlain = GlProgram(VertexSource, lensShaderSource(direct = true, plain = true))

    init {
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        dummyMask = ids[0]
        configure2d(dummyMask)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_ALPHA, 1, 1, 0, GLES20.GL_ALPHA, GLES20.GL_UNSIGNED_BYTE, ByteBuffer.wrap(byteArrayOf(-1)))
    }

    fun makeCurrent(surface: EGLSurface = pbuffer) {
        check(EGL14.eglMakeCurrent(display, surface, surface, context)) { "eglMakeCurrent 실패 ${EGL14.eglGetError()}" }
    }

    fun createWindowSurface(surface: Surface): EGLSurface =
        EGL14.eglCreateWindowSurface(display, config, surface, intArrayOf(EGL14.EGL_NONE), 0)

    fun destroySurface(surface: EGLSurface) {
        EGL14.eglMakeCurrent(display, pbuffer, pbuffer, context)
        EGL14.eglDestroySurface(display, surface)
    }

    fun swap(surface: EGLSurface) = EGL14.eglSwapBuffers(display, surface)

    /**
     * 지금까지 올린 GL 명령이 GPU 에서 끝나기를 GL 스레드에서 기다린다. 이미지 리더 출력은 소비자에게 펜스가 전달되지 않으므로 큐에 올리기 전에 끝나 있어야 한다.
     * EGL 1.5 펜스(API 29+)가 없거나 신호를 받지 못하면 [GLES20.glFinish] 로 대신한다.
     */
    fun waitGpu() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && GlFence.await(display)) return
        GLES20.glFinish()
    }

    fun drawQuad() {
        GLES20.glEnableVertexAttribArray(0)
        GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 0, quad)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
    }

    /** 코너 마스크 비트맵(ALPHA_8)의 텍스처. 오래된 항목은 32개를 넘으면 지운다. */
    fun maskTexture(bitmap: Bitmap?): Int {
        if (bitmap == null || bitmap.isRecycled) return dummyMask
        maskTextures[bitmap]?.let { return it }
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        configure2d(ids[0])
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        maskTextures[bitmap] = ids[0]
        if (maskTextures.size > 32) {
            val eldest = maskTextures.entries.first()
            GLES20.glDeleteTextures(1, intArrayOf(eldest.value), 0)
            maskTextures.remove(eldest.key)
        }
        return ids[0]
    }

    private fun configure2d(id: Int) {
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glPixelStorei(GLES20.GL_UNPACK_ALIGNMENT, 1)
    }

    companion object {
        /** EGL 초기화·셰이더 컴파일이 하나라도 실패하면 null 이며 호출 쪽은 스냅샷 경로로 남는다. */
        fun create(): GlEngine? = try {
            val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            val version = IntArray(2)
            check(EGL14.eglInitialize(display, version, 0, version, 1)) { "eglInitialize 실패" }
            val attribs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT or EGL14.EGL_PBUFFER_BIT,
                EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_NONE,
            )
            val configs = arrayOfNulls<EGLConfig>(1)
            val count = IntArray(1)
            check(EGL14.eglChooseConfig(display, attribs, 0, configs, 0, 1, count, 0) && count[0] > 0) { "EGL 설정 없음" }
            val config = checkNotNull(configs[0])
            val context = EGL14.eglCreateContext(display, config, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0)
            val pbuffer = EGL14.eglCreatePbufferSurface(display, config, intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0)
            check(EGL14.eglMakeCurrent(display, pbuffer, pbuffer, context)) { "eglMakeCurrent 실패" }
            GlEngine(display, config, context, pbuffer)
        } catch (t: Throwable) {
            android.util.Log.w("cmphig-gl", "GL 엔진 초기화 실패", t)
            null
        }
    }
}
