package io.tedd.cmp.hig.glass.gl

import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.HardwareBuffer
import android.media.ImageReader
import android.os.Build
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import io.tedd.cmp.hig.glass.model.RadialField
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit
import kotlin.math.ceil
import kotlin.math.max

private const val MaxInputs = 4
private const val MaxBlurRadius = 48f
private const val ImageWaitMs = 100L

/** 합성에 들어가는 소스 하나. [row] 는 [inputMapping] 결과. */
internal class GlInputFrame {
    var source: GlSourceTexture? = null
    val row = FloatArray(6)
    var alpha = 1f
    var version = 0

    fun copyFrom(o: GlInputFrame) {
        source = o.source
        System.arraycopy(o.row, 0, row, 0, row.size)
        alpha = o.alpha
        version = o.version
    }
}

/** UI 스레드가 채우고 GL 스레드가 [GlGlass.render] 동안 읽는 한 프레임 값. 호출이 막힌 채 끝나므로 재사용해도 안전하다. */
internal class GlFrame {
    var width = 0
    var height = 0
    var margin = 0
    var devOffX = 0f
    var devOffY = 0f
    var scaleX = 1f
    var scaleY = 1f
    var pivotX = 0f
    var pivotY = 0f
    var inputCount = 0
    val inputs = Array(MaxInputs) { GlInputFrame() }
    /** 출력 격자(화면 화소)의 왼쪽 위 루트 좌표. */
    var originX = 0
    var originY = 0
    val halfSize = FloatArray(2)
    val radii = FloatArray(4)
    val lens = FloatArray(3)
    var dispersion = 0f
    var edgeClamp = 0f
    var fieldGain = 0f
    var fieldStep = 0f
    val fieldScale = FloatArray(2)
    val fieldTable = FloatArray(RadialField.Knots * 4)
    val footprints = FloatArray(8)
    var colorMatrix: FloatArray? = null
    var blurSigma = 0f
    val masks = arrayOfNulls<Bitmap>(4)

    /** 다른 프레임 값을 통째로 복사. 선제 제출용 레시피 보관에 쓴다. */
    fun copyFrom(o: GlFrame) {
        width = o.width
        height = o.height
        margin = o.margin
        devOffX = o.devOffX
        devOffY = o.devOffY
        scaleX = o.scaleX
        scaleY = o.scaleY
        pivotX = o.pivotX
        pivotY = o.pivotY
        inputCount = o.inputCount
        for (i in 0 until MaxInputs) inputs[i].copyFrom(o.inputs[i])
        originX = o.originX
        originY = o.originY
        System.arraycopy(o.halfSize, 0, halfSize, 0, halfSize.size)
        System.arraycopy(o.radii, 0, radii, 0, radii.size)
        System.arraycopy(o.lens, 0, lens, 0, lens.size)
        dispersion = o.dispersion
        edgeClamp = o.edgeClamp
        fieldGain = o.fieldGain
        fieldStep = o.fieldStep
        System.arraycopy(o.fieldScale, 0, fieldScale, 0, fieldScale.size)
        System.arraycopy(o.fieldTable, 0, fieldTable, 0, fieldTable.size)
        System.arraycopy(o.footprints, 0, footprints, 0, footprints.size)
        colorMatrix = o.colorMatrix
        blurSigma = o.blurSigma
        for (i in 0 until 4) masks[i] = o.masks[i]
    }
}

/**
 * 글래스 하나의 GL 쪽 자원: 출력 [ImageReader]·창 표면과 중간 텍스처 3장. 모든 메서드는 GL 스레드에서만 부른다.
 * 출력 이미지는 [acquire] 로 UI 스레드가 가져가 하드웨어 비트맵으로 감싼다.
 */
internal class GlGlass(private val engine: GlEngine) {
    var reader: ImageReader? = null
        private set

    /**
     * API 29 미만 출력. [ImageReader] 의 하드웨어 버퍼를 감쌀 수 없어 FBO 에 그린 결과를 GL 스레드가 [GLES20.glReadPixels] 로 읽기 버퍼에만 담고,
     * UI 스레드가 [takeBitmap] 으로 프레임마다 새 비트맵에 복사한다. 위아래는 GL 순서라 뒤집혀 있다.
     */
    private val legacyOutput = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
    private val outTarget = GlTarget()
    private var readback: ByteBuffer? = null
    private var eglSurface: EGLSurface? = null
    private var outWidth = 0
    private var outHeight = 0
    private val composed = GlTarget()
    private val stageA = GlTarget()
    private val stageB = GlTarget()
    private val imageSignal = Semaphore(0)
    private val colorM = FloatArray(16)
    private val colorB = FloatArray(4)
    private val taps = BlurTaps()

    private fun ensureOutput(w: Int, h: Int) {
        if (legacyOutput) {
            if (outTarget.tex != 0 && w == outWidth && h == outHeight) return
            releaseOutput()
            outTarget.ensure(w, h)
            check(GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE) { "출력 프레임버퍼 미완성" }
            readback = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder())
            outWidth = w
            outHeight = h
            return
        }
        if (reader != null && w == outWidth && h == outHeight) return
        releaseOutput()
        val usage = HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE or HardwareBuffer.USAGE_GPU_COLOR_OUTPUT
        val created = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, MaxImages, usage.toLong())
        created.setOnImageAvailableListener({ imageSignal.release() }, CallbackHandler.handler)
        reader = created
        eglSurface = engine.createWindowSurface(created.surface)
        outWidth = w
        outHeight = h
    }

    private fun releaseOutput() {
        outTarget.release()
        readback = null
        eglSurface?.let { engine.destroySurface(it) }
        eglSurface = null
        reader?.close()
        reader = null
    }

    /** 큐에 올라간 이미지가 소비자 쪽에 보일 때까지 기다린다. 스왑 직후 바로 가져오면 직전 이미지를 받을 수 있다. */
    fun awaitImage() {
        if (legacyOutput) return
        imageSignal.tryAcquire(ImageWaitMs, TimeUnit.MILLISECONDS)
    }

    /** 한 프레임을 출력 표면에 그리고 GPU 작업이 끝난 뒤 큐에 올린다. */
    fun render(frame: GlFrame) {
        if (legacyOutput) engine.makeCurrent()
        ensureOutput(frame.width, frame.height)
        val surface = eglSurface
        imageSignal.drainPermits()
        if (surface != null) engine.makeCurrent(surface)
        val cw = frame.width + 2 * frame.margin
        val ch = frame.height + 2 * frame.margin
        GlPerf.begin("glLatch")
        for (i in 0 until frame.inputCount) frame.inputs[i].source?.let { if (it.pendingLatch) it.latchNow() }
        GlPerf.end()
        val direct = frame.inputCount == 1 && frame.colorMatrix == null && frame.blurSigma <= 0f
        if (direct) {
            drawLens(frame, 0, cw, ch, frame.inputs[0])
            present(frame, surface)
            return
        }
        composed.ensure(cw, ch)
        GlPerf.begin("glCompose")
        drawCompose(frame, cw, ch)
        GlPerf.end()
        var tex = composed.tex
        val color = frame.colorMatrix
        GlPerf.begin("glPre")
        if (color != null || frame.blurSigma > 0f) tex = drawPre(frame, color, cw, ch)
        GlPerf.end()
        GlPerf.begin("glLens")
        drawLens(frame, tex, cw, ch)
        GlPerf.end()
        present(frame, surface)
    }

    /** 결과를 내보낸다. 창 표면이면 GPU 작업 완료 펜스를 기다린 뒤 큐에 올리고, API 29 미만이면 FBO 를 읽어 비트맵 한 장을 채운다. */
    private fun present(frame: GlFrame, surface: EGLSurface?) {
        if (surface != null) {
            GlPerf.begin("glFence")
            engine.waitGpu()
            GlPerf.end()
            engine.swap(surface)
            return
        }
        val buffer = checkNotNull(readback)
        buffer.clear()
        GLES20.glGetError()
        GLES20.glReadPixels(0, 0, frame.width, frame.height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, buffer)
        check(GLES20.glGetError() == GLES20.GL_NO_ERROR) { "glReadPixels 실패" }
    }

    /**
     * API 29 미만 출력. 완료된 렌더의 읽기 버퍼를 UI 스레드에서 새 비트맵으로 복사해 돌려준다. 렌더 완료를 확인한 뒤에만 부른다.
     * 비트맵을 재사용해 픽셀만 덮어쓰면 API 24 렌더 스레드가 같은 비트맵의 이전 텍스처를 그려 렌즈 안 내용이 몇 프레임 전 위치로 튀므로 매번 새로 할당.
     */
    fun takeBitmap(): Bitmap? {
        val buffer = readback ?: return null
        val target = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        buffer.rewind()
        target.copyPixelsFromBuffer(buffer)
        return target
    }

    private fun drawCompose(frame: GlFrame, cw: Int, ch: Int) {
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, composed.fbo)
        GLES20.glViewport(0, 0, cw, ch)
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        val p = engine.compose
        GLES20.glUseProgram(p.id)
        GLES20.glUniform1i(p.u("uSrc"), 0)
        for (i in 0 until frame.inputCount) {
            val input = frame.inputs[i]
            val source = input.source ?: continue
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, source.texId)
            GLES20.glUniformMatrix4fv(p.u("uSt"), 1, false, source.matrix, 0)
            GLES20.glUniform3f(p.u("uRow0"), input.row[0], input.row[1], input.row[2])
            GLES20.glUniform3f(p.u("uRow1"), input.row[3], input.row[4], input.row[5])
            GLES20.glUniform2f(p.u("uSrcSize"), source.width.toFloat(), source.height.toFloat())
            GLES20.glUniform1f(p.u("uAlpha"), input.alpha)
            engine.drawQuad()
        }
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawPre(frame: GlFrame, color: FloatArray?, cw: Int, ch: Int): Int {
        val scale = if (frame.blurSigma > 0f) 2 else 1
        val tw = ceil(cw / scale.toFloat()).toInt().coerceAtLeast(1)
        val th = ceil(ch / scale.toFloat()).toInt().coerceAtLeast(1)
        stageA.ensure(tw, th)
        val p = engine.prefilter
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, stageA.fbo)
        GLES20.glViewport(0, 0, tw, th)
        GLES20.glUseProgram(p.id)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, composed.tex)
        GLES20.glUniform1i(p.u("uTex"), 0)
        GLES20.glUniform2f(p.u("uOutSize"), tw.toFloat(), th.toFloat())
        if (color != null) {
            for (col in 0 until 4) for (row in 0 until 4) colorM[col * 4 + row] = color[row * 5 + col]
            for (row in 0 until 4) colorB[row] = color[row * 5 + 4]
        }
        GLES20.glUniformMatrix4fv(p.u("uColorM"), 1, false, colorM, 0)
        GLES20.glUniform4fv(p.u("uColorB"), 1, colorB, 0)
        GLES20.glUniform1f(p.u("uHasColor"), if (color != null) 1f else 0f)
        engine.drawQuad()
        if (frame.blurSigma <= 0f) return stageA.tex
        stageB.ensure(tw, th)
        val sigma = max(frame.blurSigma / scale, 0.5f)
        blurPass(stageA, stageB, tw, th, 1f / tw, 0f, sigma)
        blurPass(stageB, stageA, tw, th, 0f, 1f / th, sigma)
        return stageA.tex
    }

    private fun blurPass(from: GlTarget, to: GlTarget, tw: Int, th: Int, dx: Float, dy: Float, sigma: Float) {
        val p = engine.blur
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, to.fbo)
        GLES20.glViewport(0, 0, tw, th)
        GLES20.glUseProgram(p.id)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, from.tex)
        GLES20.glUniform1i(p.u("uTex"), 0)
        GLES20.glUniform2f(p.u("uOutSize"), tw.toFloat(), th.toFloat())
        GLES20.glUniform2f(p.u("uStep"), dx, dy)
        taps.fill(sigma, MaxBlurRadius)
        GLES20.glUniform2fv(p.u("uTap"), taps.count, taps.table, 0)
        GLES20.glUniform1i(p.u("uCount"), taps.count)
        GLES20.glUniform1f(p.u("uCenter"), taps.center)
        engine.drawQuad()
    }

    private fun drawLens(frame: GlFrame, tex: Int, cw: Int, ch: Int, direct: GlInputFrame? = null) {
        val plain = frame.fieldGain <= 0f && frame.dispersion <= 0.5f
        val p = if (direct != null) (if (plain) engine.lensDirectPlain else engine.lensDirect) else (if (plain) engine.lensPlain else engine.lens)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, if (legacyOutput) outTarget.fbo else 0)
        GLES20.glViewport(0, 0, frame.width, frame.height)
        GLES20.glClearColor(0f, 0f, 0f, 0f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)
        GLES20.glUseProgram(p.id)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        if (direct != null) {
            val source = checkNotNull(direct.source)
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, source.texId)
            GLES20.glUniform1i(p.u("uSrc"), 0)
            GLES20.glUniformMatrix4fv(p.u("uSt"), 1, false, source.matrix, 0)
            GLES20.glUniform3f(p.u("uRow0"), direct.row[0], direct.row[1], direct.row[2])
            GLES20.glUniform3f(p.u("uRow1"), direct.row[3], direct.row[4], direct.row[5])
            GLES20.glUniform2f(p.u("uSrcSize"), source.width.toFloat(), source.height.toFloat())
            GLES20.glUniform1f(p.u("uAlpha"), direct.alpha)
        } else {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex)
            GLES20.glUniform1i(p.u("uTex"), 0)
            GLES20.glUniform2f(p.u("uCSize"), cw.toFloat(), ch.toFloat())
        }
        val names = arrayOf("uMaskTl", "uMaskTr", "uMaskBr", "uMaskBl")
        for (i in 0 until 4) {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE1 + i)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, engine.maskTexture(frame.masks[i]))
            GLES20.glUniform1i(p.u(names[i]), 1 + i)
        }
        GLES20.glUniform2f(p.u("halfSize"), frame.halfSize[0], frame.halfSize[1])
        GLES20.glUniform4f(p.u("radii"), frame.radii[0], frame.radii[1], frame.radii[2], frame.radii[3])
        GLES20.glUniform3f(p.u("lens"), frame.lens[0], frame.lens[1], frame.lens[2])
        GLES20.glUniform1f(p.u("dispersion"), frame.dispersion)
        GLES20.glUniform1f(p.u("edgeClamp"), frame.edgeClamp)
        GLES20.glUniform1f(p.u("fieldGain"), frame.fieldGain)
        GLES20.glUniform1f(p.u("fieldStep"), frame.fieldStep)
        GLES20.glUniform2f(p.u("fieldScale"), frame.fieldScale[0], frame.fieldScale[1])
        GLES20.glUniform4fv(p.u("fld"), RadialField.Knots, frame.fieldTable, 0)
        GLES20.glUniform2f(p.u("fpTl"), frame.footprints[0], frame.footprints[1])
        GLES20.glUniform2f(p.u("fpTr"), frame.footprints[2], frame.footprints[3])
        GLES20.glUniform2f(p.u("fpBr"), frame.footprints[4], frame.footprints[5])
        GLES20.glUniform2f(p.u("fpBl"), frame.footprints[6], frame.footprints[7])
        GLES20.glUniform2f(p.u("uMargin"), frame.margin.toFloat(), frame.margin.toFloat())
        GLES20.glUniform2f(p.u("uOutSize"), frame.width.toFloat(), frame.height.toFloat())
        GLES20.glUniform2f(p.u("uDevOff"), frame.devOffX, frame.devOffY)
        GLES20.glUniform2f(p.u("uScale"), frame.scaleX, frame.scaleY)
        GLES20.glUniform2f(p.u("uPivot"), frame.pivotX, frame.pivotY)
        engine.drawQuad()
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    }

    fun release() {
        engine.makeCurrent()
        composed.release()
        stageA.release()
        stageB.release()
        releaseOutput()
    }

    companion object {
        const val MaxImages = 12
    }
}
