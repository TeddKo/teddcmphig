package io.tedd.cmp.hig.glass.gl

import android.graphics.Bitmap
import android.graphics.PorterDuff
import android.media.Image
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.View
import android.view.ViewTreeObserver
import androidx.annotation.RequiresApi
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.requireView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.ceil
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.body.CornerMaskResolver
import io.tedd.cmp.hig.glass.body.EffectChainFactory
import io.tedd.cmp.hig.glass.body.EffectChainPlan
import io.tedd.cmp.hig.glass.body.EffectChainState
import io.tedd.cmp.hig.glass.body.GlassBodyRenderer
import io.tedd.cmp.hig.glass.body.GraphicsImageLayerHost
import io.tedd.cmp.hig.glass.body.LensUniforms
import io.tedd.cmp.hig.glass.body.SourceInput
import io.tedd.cmp.hig.glass.body.Transform14
import io.tedd.cmp.hig.glass.model.GlassSpec
import io.tedd.cmp.hig.glass.snapshot.MonotonicMillis
import io.tedd.cmp.hig.glass.snapshot.WindowDrawGate
import io.tedd.cmp.hig.glass.source.GlassSource
import io.tedd.cmp.hig.glass.source.HideableLayer
import androidx.compose.ui.graphics.Canvas as ComposeCanvas

private const val LogTag = "cmphig-gl"
private const val HeldImages = 4
private const val DispersionReach = 5f / 3f
private const val SampleMargin = 2f
private const val MaxScale = 4f
private const val OutputStep = 32
private const val KickCooldownFrames = 8
private const val RigidEpsilon = 0.05f
private const val MovedEpsilon = 0.001f
private const val InputKeySize = 8
private const val StallPollMs = 500L
private const val FrozenPollMs = 100L

/** API 29 미만에서 첫 렌더가 아직 안 끝났을 때 한 프레임 세대 전체가 기다리는 최대 시간. 렌즈 첫 프레임이 비어 보이지 않게 하되 메인 스레드를 오래 잡지 않는다. */
private const val FirstKickWaitMs = 60L

/** 프레임 세대마다 누적되는 대기 예산. 세대가 바뀌면 처음부터 센다. */
internal class FrameWaitBudget(private val limitMs: Long) {
    private var generation = -1
    private var spent = 0L

    fun remaining(generation: Int): Long {
        if (generation != this.generation) {
            this.generation = generation
            spent = 0L
        }
        return (limitMs - spent).coerceAtLeast(0L)
    }

    fun spend(generation: Int, ms: Long) {
        remaining(generation)
        spent += ms
    }
}

private val FirstKickBudget = FrameWaitBudget(FirstKickWaitMs)

/** 첫 렌더를 기다려도 되는 상태인지. 안전장치가 켜졌거나 GL 정지가 확정·의심되면 기다리지 않는다. */
internal fun firstKickAwaits(tripped: Boolean, stalled: Boolean, suspected: Boolean): Boolean = !tripped && !stalled && !suspected

/** 끝난 첫 렌더를 이번 그리기에서 채택할 수 있는지. 렌더가 있고 끝났으며 오류가 없을 때만 true. */
internal fun firstKickAdoptable(finished: Boolean, present: Boolean, failed: Boolean): Boolean = finished && present && !failed

/** 선제 렌더 [kick] 이 아직 안 끝났는데 GL 정지가 의심되거나 안전장치가 켜졌으면 기다리지 않고 포기한다. */
internal fun drainSkips(kick: GlKick, suspected: Boolean, tripped: Boolean): Boolean = kick.done.count > 0L && (suspected || tripped)

/** [kick] 이 없거나 [timeoutMs] 안에 끝나면 true. 끝나지 않으면 [GlKickRegistry.suspectUntil] 을 올려 뒤따르는 해제가 기다리지 않게 하고 false. */
internal fun awaitOrSuspect(kick: GlKick?, timeoutMs: Long = GlTimeoutMs, nowMs: () -> Long = SystemClock::uptimeMillis): Boolean {
    if (kick == null || kick.awaitQuietly(timeoutMs)) return true
    GlKickRegistry.suspectUntil = nowMs() + GlTimeoutMs
    return false
}

/** 이번 프레임에 출력을 실제로 그렸는지. 기록이 있고 이번 그리기에서 호스트를 그렸으며 렌더 실패·대체 요청이 없을 때만 true. */
internal fun outputDrawable(recorded: Boolean, drew: Boolean, failed: Boolean, fallbackRequested: Boolean): Boolean = recorded && drew && !failed && !fallbackRequested

/**
 * 최근 기록 소스를 낡음 처리에서 건너뛸 때 남은 시간 뒤로 다시 확인할 지연. 이미 간격이 지났으면 0.
 * 재시도 자신([isRetry])은 최종 따라잡기라 건너뛰지 않는다. 재시도가 다시 건너뛰면 소스끼리 서로의 기록을 최근으로 만들어 재시도가 끝없이 이어진다.
 */
internal fun staleRetryDelay(nowMs: Long, recordedAtMs: Long, minAgeMs: Long, isRetry: Boolean = false): Long =
    if (isRetry) 0L else (minAgeMs - (nowMs - recordedAtMs)).coerceAtLeast(0L)

/** 재시도가 따라잡을 대상인지. 원래 호출 시각 이전에 기록된 소스만 해당하고, 그 뒤에 기록된 소스는 이미 따라잡았으므로 제외. */
internal fun retryCatchUpTarget(recordedAtMs: Long, originMs: Long): Boolean = recordedAtMs <= originMs

/** 시간 초과가 이만큼 연속되면 API 29 이상도 스냅샷 렌더러로 전환한다. */
internal const val StallLimit = 2

/** 장치 좌표 사각형이 뷰 영역과 겹치지 않는지. 맞닿기만 해도 밖으로 본다. */
internal fun outsideView(originX: Int, originY: Int, width: Int, height: Int, viewWidth: Int, viewHeight: Int): Boolean =
    originX >= viewWidth || originY >= viewHeight || originX + width <= 0 || originY + height <= 0

/** 안전장치가 켜진 뒤에는 GL 렌더를 더 올리지 않는다. */
internal fun glSubmitAllowed(tripped: Boolean): Boolean = !tripped

/** GL 정지가 확정됐을 때 API 29 미만은 즉시, 그 이상은 시간 초과가 [StallLimit] 번 연속되면 스냅샷 렌더러로 전환한다. */
internal fun stallTripsFallback(legacyOutput: Boolean, streak: Int): Boolean = legacyOutput || streak >= StallLimit

/** 소스를 다시 기록해야 하는지. 에포크가 바뀌었거나 따라잡기 표시가 있으면 기록하고, 같은 소스를 읽는 글래스들은 핸들을 공유해 기록은 에포크당 1회다. */
internal fun needsRecord(recordedEpoch: Int, epoch: Int, catchUp: Boolean): Boolean = recordedEpoch != epoch || catchUp

/** 효과 체인 키가 바뀔 때만 만들어지는 GL 입력. 값은 [EffectChainPlan] 의 것을 그대로 참조한다. */
internal class GlPlan(val plan: EffectChainPlan)

/** 창이 그려질 때마다 오르는 세대. 같은 프레임의 선제 제출과 그리기를 짝짓는 식별자이며 소스 변경 판단에는 쓰지 않는다. */
internal object GlWindowFrames {
    var generation = 0
}

/**
 * 렌즈가 표본을 항상 노드 사각형 안쪽으로만 옮기는지. 세기·편향이 0 이상이고 분산·반경 굴절장이 없으며 세기가 반크기 이하이면
 * 모든 표본이 노드 사각형 안에 있어 렌즈 변위 여유가 필요 없다.
 */
internal fun insetOnlyLens(u: LensUniforms): Boolean =
    u.lens[1] >= 0f && u.lens[2] >= 0f && u.dispersion <= 0.5f && u.fieldGain == 0f && u.lens[1] <= minOf(u.halfSize[0], u.halfSize[1])

/**
 * 변위 여유를 뺀 여백. 합성 격자 반해상도 위상이 바뀌지 않도록 원래 여백 [full] 과 짝홀이 같게 맞춘다.
 */
internal fun insetMargin(full: Int, blurPx: Float): Int {
    val m = ceil(3f * blurPx + SampleMargin).toInt()
    return if ((full - m) % 2 != 0) m + 1 else m
}

/** [done] 이 [timeoutMs] 안에 열리지 않으면 GL 스레드가 멈춘 것으로 보고 예외를 던진다. */
internal fun awaitGlDone(done: CountDownLatch, timeoutMs: Long) {
    if (!done.await(timeoutMs, TimeUnit.MILLISECONDS)) throw GlTimeoutException("GL 렌더 시간 초과")
}

/** GL 스레드에 올라간 렌더 한 건. [done] 은 렌더가 끝나면 열리고 실패는 [error] 로 전달한다. */
internal class GlKick(val generation: Int, val plan: EffectChainPlan, val signature: FloatArray, val count: Int) {
    val done = CountDownLatch(1)

    @Volatile
    var error: Throwable? = null

    /** GL 스레드가 이미지 도착 신호를 이미 소비했는지. 이 렌더를 되찾는 쪽은 true 면 신호를 다시 기다리지 않는다. */
    @Volatile
    var imageConsumed = false

    /** 렌더 완료까지 기다리되 [timeoutMs] 를 넘기면 GL 스레드가 멈춘 것으로 보고 예외를 던진다. */
    fun awaitDone(timeoutMs: Long = GlTimeoutMs) = awaitGlDone(done, timeoutMs)

    /** 던지지 않고 기다린다. 시간 안에 끝났으면 true. */
    fun awaitQuietly(timeoutMs: Long = GlTimeoutMs): Boolean = done.await(timeoutMs, TimeUnit.MILLISECONDS)
}

/**
 * GL 경로의 프로세스 단위 안전장치. API 29 미만은 렌더 실패·시간 초과가 한 번이라도, 그 이상은 시간 초과가 [StallLimit] 번 연속되면 켜지고
 * 이후 만들어지는 글래스는 스냅샷 렌더러를 쓴다. API 29 이상도 두 번 연속 정지하면 프로세스가 끝날 때까지 스냅샷 렌더러로 남는다. 이미 만들어진 GL 글래스도 다음 그리기에서 알아채고 스냅샷 렌더러로 다시 만들어진다.
 */
internal object GlFallback {
    @Volatile
    var tripped = false
        private set

    fun trip() {
        tripped = true
    }

    @VisibleForTesting
    fun reset() {
        tripped = false
    }
}

/** 글래스 렌더러 목록. 소스가 기록된 순간 아직 그려지지 않은 다른 글래스의 렌더를 먼저 올리는 데 쓴다. UI 스레드 전용. */
internal object GlKickRegistry {
    val renderers = ArrayList<GlBodyRenderer>()

    /** 이 시각까지 GL 정지가 의심돼 모든 글래스가 GL 에 올리거나 기다리지 않고 직전 출력만 그린다. 메인 스레드 블록을 프로세스 전체에서 한 번으로 묶는다. */
    var suspectUntil = 0L

    fun suspected(): Boolean = SystemClock.uptimeMillis() < suspectUntil

    /** [handle] 을 읽는 진행 중 선제 렌더가 전부 끝났으면 true. 하나라도 시간 초과면 false 이고 그 소스는 기록하지 않아야 한다. */
    fun drain(handle: GlSourceHandle): Boolean {
        for (i in 0 until renderers.size) if (!renderers[i].drainKick(handle)) return false
        return true
    }

    /** 창 그리기 신호 낮은 빈도 보정: 읽는 글래스가 있고 에포크가 그대로인 소스를 낡음 처리하고 그 소스를 읽는 글래스를 다시 그리게 한다. */
    fun markStale(root: View) {
        for (i in 0 until renderers.size) if (renderers[i].rootView() === root) renderers[i].markSourcesStale()
    }

    /** [root] 창에 붙은 렌더러가 하나도 없으면 true. */
    fun noneOn(root: View): Boolean = renderers.none { it.rootView() === root }
}

/** API 23~32 GL 경로의 창 그리기 낮은 빈도 관문. 창(루트 뷰)마다 하나라 다이얼로그 등 다른 창의 그리기·자기 사건이 서로 섞이지 않는다. */
internal object GlWindowDrawGate {
    private val main = Handler(Looper.getMainLooper())
    private val gates = HashMap<View, WindowDrawGate>()

    private fun gate(root: View): WindowDrawGate =
        gates.getOrPut(root) { WindowDrawGate(MonotonicMillis(), { delayMs, block -> main.postDelayed(block, delayMs) }) { GlKickRegistry.markStale(root) } }

    fun onWindowDraw(root: View) = gate(root).onWindowDraw()

    fun noteOwnEvent(root: View) = gate(root).noteOwnEvent()

    /** 고정 구간이 끝난 직후: 낡음 처리를 이번 프레임이 아니라 간격 뒤 한 번으로 미룬다. */
    fun settle(root: View) = gate(root).settle()

    /** 렌더러가 창에서 떨어질 때 그 창에 남은 렌더러가 없으면 관문을 버린다. */
    fun dropIfUnused(root: View) {
        if (GlKickRegistry.noneOn(root)) gates.remove(root)
    }
}

/** 소스 하나의 GL 텍스처와 기록 상태. UI 스레드 전용. */
internal class GlSourceHandle(val source: GlassSource) {
    var texture: GlSourceTexture? = null
    var recordedEpoch = Int.MIN_VALUE
    var recordedGeneration = -1
    var recordedAtMs = 0L
    var catchUp = false
    var records = 0
    var refs = 0
}

/** 소스별 [GlSourceHandle] 를 글래스 사이에 공유하고 참조가 0 이 되면 GL 자원을 반납한다. */
internal object GlSourceStore {
    private val handles = HashMap<GlassSource, GlSourceHandle>()

    fun acquire(source: GlassSource): GlSourceHandle {
        val handle = handles.getOrPut(source) { GlSourceHandle(source) }
        handle.refs++
        return handle
    }

    fun release(handle: GlSourceHandle) {
        handle.refs--
        if (handle.refs > 0) return
        handles.remove(handle.source)
        val texture = handle.texture ?: return
        handle.texture = null
        GlThread.release { GlThread.engine?.makeCurrent(); texture.release() }
    }
}

/**
 * API 29~32 본체 렌더러. 소스 층을 SurfaceTexture 에 기록(에포크가 바뀔 때만)하고 GL 스레드에서 렌즈·분산·블러·코너 마스크를
 * 화소 단위로 계산해 [android.media.ImageReader] 이미지로 받은 뒤 하드웨어 비트맵으로 같은 그리기 단계에서 그린다.
 * 소스 입력은 항상 최신이고 위치 유니폼도 같은 그리기 단계 값이라 합성 지연이 없다. 소스 멤버 글래스는 기록 동안 숨긴다.
 */
@OptIn(ExperimentalGlassApi::class)
internal class GlBodyRenderer(
    private val host: GraphicsImageLayerHost,
    resolveMasks: CornerMaskResolver,
    private val engine: GlEngine,
) : GlassBodyRenderer {
    private val chain = EffectChainState(EffectChainFactory<GlPlan> { GlPlan(it) }, resolveMasks)
    private var frame = GlFrame()
    private val handles = HashMap<GlassSource, GlSourceHandle>()
    private val held = ArrayDeque<Image>()
    private var glass: GlGlass? = null
    private var heldReader: Any? = null
    private var redraw: () -> Unit = {}
    private val main = Handler(Looper.getMainLooper())
    private var lastImage: Any? = null
    private val legacyOutput = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
    private var fallbackRequest: () -> Unit = {}
    private var fallbackRequested = false
    private var lastPlan: EffectChainPlan? = null
    private var lastSignature = FloatArray(0)
    private var signatureBuffer = FloatArray(0)
    private var failed = false
    private var hostView: View? = null
    private var frozen: () -> Boolean = { false }
    private var recipe = GlFrame()
    private val recipeHandles = arrayOfNulls<GlSourceHandle>(4)
    private val slotHandles = arrayOfNulls<GlSourceHandle>(4)
    private var recipePlan: EffectChainPlan? = null
    private var pending: GlKick? = null
    private var firstKick: GlKick? = null
    private var firstFrame = GlFrame()
    private var stalled: GlKick? = null
    private var stalledAt = 0L
    private var stallStreak = 0
    private var drewSinceWindowFrame = false
    private var drewGeneration = -1
    private var kickCooldown = 0
    private var drawnRootX = Float.NaN
    private var drawnRootY = Float.NaN
    private val offscreen = OffscreenRecheck(
        post = { main.post(it) },
        remove = { main.removeCallbacks(it) },
        viewSize = { hostView?.let { IntSize(it.width, it.height) } },
        glassSize = { IntSize(chain.width, chain.height) },
        redraw = { main.post(ownRedraw) },
    )
    private var rendered = false
    private var renderedPlan: EffectChainPlan? = null
    private var renderedSx = 0f
    private var renderedSy = 0f
    private var renderedPivotX = 0f
    private var renderedPivotY = 0f
    private var renderedWidth = 0
    private var renderedHeight = 0
    private var renderedLocalX = 0f
    private var renderedLocalY = 0f
    private var renderedCount = 0
    private val renderedKeys = FloatArray(4 * InputKeySize)
    private val currentKey = FloatArray(InputKeySize)
    private val onWindowDraw = ViewTreeObserver.OnDrawListener {
        GlWindowFrames.generation++
        if (!drewSinceWindowFrame) recipePlan = null
        drewSinceWindowFrame = false
        GlPerf.nextFrame()
        val root = hostView?.rootView ?: return@OnDrawListener
        gateRoot = root
        if (frozen()) {
            wasFrozen = true
            main.removeCallbacks(unfreezeProbe)
            main.postDelayed(unfreezeProbe, FrozenPollMs)
            return@OnDrawListener
        }
        if (wasFrozen) {
            wasFrozen = false
            GlWindowDrawGate.settle(root)
        }
        GlWindowDrawGate.onWindowDraw(root)
        offscreen.onWindowDraw()
    }
    private var gateRoot: View? = null
    private var wasFrozen = false

    /** 고정 해제는 다시 그리기를 일으키지 않으므로, 고정 중 그린 뒤에는 해제를 지켜보다가 풀리면 창을 한 번 무효화해 해제 후 첫 창 그리기(낡음 처리 예약·화면 밖 재확인)를 보장한다. */
    private val unfreezeProbe = object : Runnable {
        override fun run() {
            val view = hostView ?: return
            if (!wasFrozen) return
            if (frozen()) main.postDelayed(this, FrozenPollMs) else view.invalidate()
        }
    }
    private var retryOriginMs = 0L
    private val retryStale = Runnable { markSourcesStale(isRetry = true) }
    private val ownRedraw = Runnable {
        hostView?.rootView?.let { GlWindowDrawGate.noteOwnEvent(it) }
        redraw()
    }

    /** 첫 렌더가 [GlTimeoutMs] 안에 끝나지 않으면 GL 정지로 본다. */
    private val firstKickWatchdog = Runnable {
        val kick = firstKick ?: return@Runnable
        if (kick.done.count == 0L) return@Runnable
        holdStalled(kick)
        onStall(null)
    }

    /** 끝나지 않은 [kick] 을 정지 대기 상태로 보관한다. 이후 그리기는 이 렌더가 끝나기 전에는 GL 에 아무것도 올리지 않는다. */
    private fun holdStalled(kick: GlKick) {
        stalled = kick
        stalledAt = SystemClock.uptimeMillis()
    }

    /**
     * GL 정지 한 번을 처리한다. 진행 중이던 제출 상태를 버리고 GL 스레드가 늦게 읽을 수 있는 프레임 값은 새 인스턴스로 갈아 데이터 경합을 없앤다.
     * 연속 횟수가 [stallTripsFallback] 을 넘으면 안전장치를 켜고 스냅샷 렌더러로 전환을 요청한다.
     */
    private fun onStall(t: Throwable?) {
        Log.w(LogTag, "GL 응답 지연 ${stallStreak + 1}회", t)
        main.removeCallbacks(firstKickWatchdog)
        GlKickRegistry.suspectUntil = SystemClock.uptimeMillis() + GlTimeoutMs
        if (stalled == null) (pending ?: firstKick)?.let { if (it.done.count > 0L) holdStalled(it) }
        stallStreak++
        pending = null
        firstKick = null
        recipePlan = null
        recipe = GlFrame()
        firstFrame = GlFrame()
        frame = GlFrame()
        if (stallTripsFallback(legacyOutput, stallStreak)) {
            failed = true
            GlFallback.trip()
            requestFallback()
        } else {
            main.post(ownRedraw)
        }
    }

    /**
     * 정지 대기 중인 렌더가 아직 안 끝났으면 GL 에 올리지 않고 직전 출력만 그린다. 끝났으면 늦게 온 이미지 신호를 소비하고 평소처럼 진행한다.
     * [GlTimeoutMs] 가 더 지나도 안 끝나면 연속 시간 초과로 센다. 그리기를 마쳤으면 true.
     */
    private fun holdStall(scope: DrawScope): Boolean {
        val kick = stalled ?: return false
        if (kick.done.count == 0L) {
            if (SystemClock.uptimeMillis() - stalledAt >= GlTimeoutMs) {
                stalledAt = SystemClock.uptimeMillis()
                onStall(null)
                if (failed) return true
            }
            drawHeld(scope)
            return true
        }
        stalled = null
        val target = glass
        if (kick.error == null && target != null) {
            if (!kick.imageConsumed) target.awaitImage()
            if (!legacyOutput) acquire(target)
        }
        return false
    }

    /** 직전 출력만 그리고 일정 시간 뒤 다시 그리기를 요청한다. GL 에는 아무것도 올리지 않는다. */
    private fun drawHeld(scope: DrawScope) {
        if (rendered) {
            drewOutput = true
            scope.translate(renderedLocalX, renderedLocalY) { scale(1f / renderedSx, 1f / renderedSy, Offset.Zero) { host.draw(this) } }
        }
        main.removeCallbacks(ownRedraw)
        main.postDelayed(ownRedraw, StallPollMs)
    }

    /** [kick] 을 기다리되 시간 초과면 [holdStalled] 로 보관하고 예외를 다시 던진다. */
    private fun awaitKick(kick: GlKick) {
        try {
            kick.awaitDone()
        } catch (e: GlTimeoutException) {
            holdStalled(kick)
            throw e
        }
    }

    override val liveLayerReference: Boolean = true

    private var outputRecorded = false

    private var drewOutput = false

    /** 이번 그리기 시작 전에 첫 비동기 렌더가 끝나 이 그리기에서 채택될 차례인지. 그림자·테두리·면 교차를 렌즈 출력과 같은 프레임에 켜기 위해 그리기 전에도 출력이 있는 것으로 본다. */
    private var firstKickFinished = false

    /** 첫 렌더를 기다린다. API 29 미만은 프레임 세대당 [FirstKickWaitMs] 예산 안에서만 기다린다. 끝났으면 true. */
    private fun awaitFirstKick(fk: GlKick): Boolean {
        if (fk.done.count == 0L) return true
        val generation = GlWindowFrames.generation
        val allowed = if (legacyOutput) FirstKickBudget.remaining(generation) else 0L
        val start = SystemClock.uptimeMillis()
        val finished = allowed > 0L && fk.awaitQuietly(allowed)
        FirstKickBudget.spend(generation, SystemClock.uptimeMillis() - start)
        return finished
    }

    override val hasOutput: Boolean
        get() {
            val fk = firstKick
            val adoptable = firstKickAdoptable(firstKickFinished, fk != null, fk?.error != null)
            return outputDrawable(outputRecorded || adoptable, drewOutput || adoptable, failed, fallbackRequested)
        }

    override val readsEverySourceLive: Boolean = true

    override val rebuildCount: Int get() = chain.creations

    override val hiddenLayers: List<HideableLayer> = listOf(host.hideable)

    override fun attachRedraw(redraw: () -> Unit) {
        this.redraw = redraw
    }

    override fun attachFrozen(frozen: () -> Boolean) {
        this.frozen = frozen
    }

    /** 이 렌더러가 붙은 창의 루트 뷰. 붙기 전에는 null. */
    fun rootView(): View? = hostView?.rootView

    override fun attachFallback(request: () -> Unit) {
        fallbackRequest = request
    }

    /** API 29 미만에서 GL 실패가 확정됐을 때 한 번만 노드에 스냅샷 렌더러로의 재구성을 요청한다. */
    private fun requestFallback() {
        if (fallbackRequested) return
        fallbackRequested = true
        main.post(fallbackRequest)
    }

    override fun attachHost(node: DelegatableNode) {
        val view = node.requireView()
        hostView = view
        view.viewTreeObserver.addOnDrawListener(onWindowDraw)
        GlKickRegistry.renderers.add(this)
    }

    override fun update(spec: GlassSpec, size: Size, density: Float, rtl: Boolean): Boolean {
        val fk = firstKick
        firstKickFinished = fk != null && firstKickAwaits(GlFallback.tripped, stalled != null, GlKickRegistry.suspected()) && awaitFirstKick(fk)
        return chain.update(spec, size, density, rtl)
    }

    override fun draw(scope: DrawScope, inputs: List<SourceInput>, transform: Transform14, progress: Float, behind: (DrawScope.() -> Unit)?) {
        drewOutput = false
        val adopt = firstKickFinished
        firstKickFinished = false
        behind?.invoke(scope)
        if (!glSubmitAllowed(GlFallback.tripped)) {
            requestFallback()
            return
        }
        val plan = chain.effect?.plan ?: return
        if (failed || chain.width <= 0 || chain.height <= 0) return
        if (stalled != null && holdStall(scope)) return
        if (stalled == null && GlKickRegistry.suspected()) {
            drawHeld(scope)
            return
        }
        val sx = transform.scaleX
        val sy = transform.scaleY
        if (!(sx > 0f) || !(sy > 0f) || sx > MaxScale || sy > MaxScale) return
        val first = inputs.firstOrNull { it is SourceInput.Live } as? SourceInput.Live ?: return
        val rootX = first.g.x + first.source.rootOrigin.x
        val rootY = first.g.y + first.source.rootOrigin.y
        val pivot = transform.pivot
        val originX = deviceOrigin(rootX, pivot.x, sx)
        val originY = deviceOrigin(rootY, pivot.y, sy)
        val deviceW = deviceExtent(rootX, pivot.x, sx, chain.width)
        val deviceH = deviceExtent(rootY, pivot.y, sy, chain.height)
        val view = hostView
        val outside = view != null && outsideView(originX, originY, deviceW, deviceH, view.width, view.height)
        offscreen.observe(outside, first.source, first.g.x, first.g.y, sx, sy, pivot.x, pivot.y)
        if (outside) return
        GlDrawProbe.insideDraws++
        val moved = !(abs(rootX - drawnRootX) <= MovedEpsilon && abs(rootY - drawnRootY) <= MovedEpsilon)
        drawnRootX = rootX
        drawnRootY = rootY
        try {
            val fk = firstKick
            if (fk != null) {
                if (!adopt) return
                main.removeCallbacks(firstKickWatchdog)
                firstKick = null
                fk.error?.let { throw it }
                val adopted = glass?.let { acquire(it) }
                if (adopted != null) {
                    frame.copyFrom(firstFrame)
                    remember(fk.plan, fk.signature, adopted)
                    val bitmap = imageBitmap(adopted)
                    if (bitmap != null) recordOutput(scope, bitmap)
                } else {
                    rendered = false
                    recipePlan = null
                }
            }
            if (moved && rigidSinceRender(plan, inputs, sx, sy, pivot, rootX, rootY)) {
                drewOutput = true
                scope.translate(renderedLocalX, renderedLocalY) { scale(1f / renderedSx, 1f / renderedSy, Offset.Zero) { host.draw(this) } }
                main.post(ownRedraw)
                return
            }
            frame.width = roundUp(deviceW)
            frame.height = roundUp(deviceH)
            frame.originX = originX
            frame.originY = originY
            frame.devOffX = originX - rootX - pivot.x
            frame.devOffY = originY - rootY - pivot.y
            frame.scaleX = sx
            frame.scaleY = sy
            frame.pivotX = pivot.x
            frame.pivotY = pivot.y
            val localX = pivot.x + (originX - rootX - pivot.x) / sx
            val localY = pivot.y + (originY - rootY - pivot.y) / sy
            val firstRender = !rendered
            val image = renderFrame(plan, inputs, sx, sy, firstRender)
            if (firstRender && firstKick != null) {
                captureRender(plan, inputs, sx, sy, pivot, rootX, rootY, localX, localY)
                return
            }
            if (image == null) return
            val bitmap = imageBitmap(image) ?: return
            recordOutput(scope, bitmap)
            drewOutput = true
            scope.translate(localX, localY) { scale(1f / sx, 1f / sy, Offset.Zero) { host.draw(this) } }
            captureRender(plan, inputs, sx, sy, pivot, rootX, rootY, localX, localY)
        } catch (t: Throwable) {
            if (t is GlDrainTimeoutException) {
                drawHeld(scope)
                return
            }
            if (t is GlTimeoutException) {
                onStall(t)
                return
            }
            failed = true
            Log.w(LogTag, "GL 렌더 실패, 이 글래스는 그리지 않음", t)
            if (legacyOutput) {
                GlFallback.trip()
                requestFallback()
            }
        }
    }

    /** 출력 비트맵을 효과 층에 기록한다. API 29 미만 출력은 glReadPixels 순서라 위아래가 뒤집혀 있어 그리면서 되뒤집는다. */
    private fun recordOutput(scope: DrawScope, bitmap: Bitmap) {
        outputRecorded = true
        host.record(scope, IntSize(frame.width, frame.height)) {
            if (legacyOutput) scale(1f, -1f, Offset(size.width / 2f, size.height / 2f)) { drawImage(bitmap.asImageBitmap()) } else drawImage(bitmap.asImageBitmap())
        }
    }

    /**
     * 마지막 정확 렌더 이후 글래스와 읽는 모든 소스가 같은 변위로만 움직였는지. 효과 체인·배율·피벗·크기·입력별 상대 위치·알파·층 변환·소스 에포크가
     * 전부 같고 루트 위치만 달라졌으면 이미지는 서브픽셀 위상을 빼면 같아서 직전 이미지를 노드 층 이동에 맡겨 재사용한다.
     */
    private fun rigidSinceRender(plan: EffectChainPlan, inputs: List<SourceInput>, sx: Float, sy: Float, pivot: Offset, rootX: Float, rootY: Float): Boolean {
        val id = System.identityHashCode(this) and 0xfff
        if (!rendered || plan !== renderedPlan || sx != renderedSx || sy != renderedSy || pivot.x != renderedPivotX || pivot.y != renderedPivotY) { GlPerf.note(id, "plan"); return false }
        if (chain.width != renderedWidth || chain.height != renderedHeight || handles.isEmpty()) { GlPerf.note(id, "size"); return false }
        var n = 0
        for (i in 0 until inputs.size) {
            val input = inputs[i] as? SourceInput.Live ?: continue
            if (n == renderedCount) { GlPerf.note(id, "count"); return false }
            if (contributes(input)) {
                val handle = handles[input.source] ?: run { GlPerf.note(id, "nohandle"); return false }
                if (handle.texture == null || handle.catchUp) { GlPerf.note(id, "catchup"); return false }
                if (Snapshot.withoutReadObservation { input.source.epoch } != handle.recordedEpoch) { if (GlPerf.enabled) GlPerf.note(id, "epoch s" + (System.identityHashCode(input.source) and 0xfff) + " " + input.source.epoch + "/" + handle.recordedEpoch); return false }
            }
            fillInputKey(currentKey, input, rootX, rootY)
            val base = n * InputKeySize
            if (abs(currentKey[0] - renderedKeys[base]) > RigidEpsilon || abs(currentKey[1] - renderedKeys[base + 1]) > RigidEpsilon) { if (GlPerf.enabled) GlPerf.note(id, "rel s" + (System.identityHashCode(input.source) and 0xfff) + " d=" + (currentKey[0] - renderedKeys[base]) + "," + (currentKey[1] - renderedKeys[base + 1]) + " m=" + input.member + " o=" + input.source.rootOrigin.x + " g=" + currentKey[0] + " rx=" + rootX); return false }
            for (k in 2 until InputKeySize) if (currentKey[k] != renderedKeys[base + k]) { GlPerf.note(id, "key"); return false }
            n++
        }
        if (n != renderedCount) { GlPerf.note(id, "count2"); return false }
        return true
    }

    /** 렌더가 텍스처를 만들어 쓰는 입력인지. 층 크기가 없거나 배율이 0 인 입력은 렌더가 건너뛰어 텍스처가 영영 없으므로 재사용 판정에서도 제외한다. */
    private fun contributes(input: SourceInput.Live): Boolean {
        val size = input.source.layerSize
        return size.width > 0 && size.height > 0 && input.scaleX != 0f && input.scaleY != 0f
    }

    private fun fillInputKey(out: FloatArray, input: SourceInput.Live, rootX: Float, rootY: Float) {
        out[0] = rootX - input.source.rootOrigin.x
        out[1] = rootY - input.source.rootOrigin.y
        out[2] = input.alpha
        out[3] = input.translationX
        out[4] = input.translationY
        out[5] = input.rotationZ
        out[6] = input.scaleX
        out[7] = input.scaleY
    }

    private fun captureRender(plan: EffectChainPlan, inputs: List<SourceInput>, sx: Float, sy: Float, pivot: Offset, rootX: Float, rootY: Float, localX: Float, localY: Float) {
        var n = 0
        for (i in 0 until inputs.size) {
            val input = inputs[i] as? SourceInput.Live ?: continue
            if (n == 4) break
            fillInputKey(currentKey, input, rootX, rootY)
            System.arraycopy(currentKey, 0, renderedKeys, n * InputKeySize, InputKeySize)
            n++
        }
        renderedCount = n
        renderedPlan = plan
        renderedSx = sx
        renderedSy = sy
        renderedPivotX = pivot.x
        renderedPivotY = pivot.y
        renderedWidth = chain.width
        renderedHeight = chain.height
        renderedLocalX = localX
        renderedLocalY = localY
        rendered = true
    }

    private fun roundUp(v: Int): Int = (v + OutputStep - 1) / OutputStep * OutputStep

    private fun renderFrame(plan: EffectChainPlan, inputs: List<SourceInput>, sx: Float, sy: Float, async: Boolean): Any? {
        val u = plan.uniforms
        val deviceScale = maxOf(sx, sy)
        val reach = abs(u.lens[1]) * (if (u.dispersion > 0.5f) DispersionReach * maxOf(1f, u.dispersion) else 1f) * deviceScale
        val full = ceil(reach + 3f * plan.blurSigma * deviceScale + SampleMargin).toInt()
        val margin = if (insetOnlyLens(u)) insetMargin(full, plan.blurSigma * deviceScale) else full
        frame.margin = margin
        var n = 0
        for (i in 0 until inputs.size) {
            val input = inputs[i] as? SourceInput.Live ?: continue
            if (n == frame.inputs.size) break
            val handle = handles.getOrPut(input.source) { GlSourceStore.acquire(input.source) }
            val size = input.source.layerSize
            if (!contributes(input)) continue
            val texture = ensureRecorded(handle, input, size) ?: continue
            val slot = frame.inputs[n]
            slot.source = texture
            slotHandles[n] = handle
            slot.version = handle.records
            slot.alpha = input.alpha
            inputMapping(
                slot.row, frame.originX - input.source.rootOrigin.x, frame.originY - input.source.rootOrigin.y, 0f, 0f, 1f, 1f, margin.toFloat(),
                input.translationX, input.translationY, input.rotationZ, input.scaleX, input.scaleY, size.width / 2f, size.height / 2f,
            )
            n++
        }
        frame.inputCount = n
        System.arraycopy(u.halfSize, 0, frame.halfSize, 0, 2)
        System.arraycopy(u.radii, 0, frame.radii, 0, 4)
        System.arraycopy(u.lens, 0, frame.lens, 0, 3)
        System.arraycopy(u.footprints, 0, frame.footprints, 0, 8)
        frame.dispersion = u.dispersion
        frame.edgeClamp = u.edgeClamp
        frame.fieldGain = u.fieldGain
        frame.fieldStep = u.fieldStep
        System.arraycopy(u.fieldScale, 0, frame.fieldScale, 0, 2)
        System.arraycopy(u.fieldTable, 0, frame.fieldTable, 0, u.fieldTable.size)
        frame.colorMatrix = plan.colorMatrix
        frame.blurSigma = plan.blurSigma * deviceScale
        for (i in 0 until 4) {
            val has = plan.masks.bitmap[i] != null && plan.masks.fx[i] > 0 && plan.masks.fy[i] > 0
            frame.masks[i] = if (has) plan.masks.bitmap[i]?.asAndroidBitmap() else null
        }
        val target = glass ?: GlThread.call { GlGlass(engine) }.also { glass = it }
        val signature = fillSignature(frame, signatureBuffer.takeIf { it.size == signatureSize(frame) } ?: FloatArray(signatureSize(frame)).also { signatureBuffer = it })
        val id = System.identityHashCode(this) and 0xfff
        if (async) {
            firstFrame.copyFrom(frame)
            for (i in 0 until frame.inputCount) recipeHandles[i] = slotHandles[i]
            val first = GlKick(GlWindowFrames.generation, plan, signature.copyOf(), frame.inputCount)
            firstKick = first
            submit(firstFrame, target, first, true)
            main.removeCallbacks(firstKickWatchdog)
            main.postDelayed(firstKickWatchdog, GlTimeoutMs)
            kickOthers()
            return null
        }
        if (kickCooldown > 0) kickCooldown--
        val kick = pending
        pending = null
        if (kick != null) {
            val hit = kick.generation == GlWindowFrames.generation && kick.plan === plan && kick.signature.contentEquals(signature)
            if (hit) {
                kickOthers()
                val waitStart = GlPerf.now()
                GlPerf.begin("kickWait")
                val image = takeKick(kick, target)
                GlPerf.end()
                GlPerf.glass(id, frame.width, frame.height, "kick", waitStart, waitStart, GlPerf.now())
                return image?.also { remember(plan, signature, it) }
            }
            kickCooldown = KickCooldownFrames
            GlPerf.glass(id, frame.width, frame.height, "kmiss", 0L, 0L, 0L)
            if (legacyOutput) {
                awaitKick(kick)
                kick.error?.let { throw it }
            } else {
                takeKick(kick, target)
            }
        }
        val reused = lastImage
        if (reused != null && lastPlan === plan && signature.contentEquals(lastSignature) && heldReader === target.reader) {
            GlPerf.glass(id, frame.width, frame.height, "reuse", 0L, 0L, 0L)
            remember(plan, signature, reused)
            return reused
        }
        val renderStart = GlPerf.now()
        GlPerf.begin("glRender")
        val own = GlKick(GlWindowFrames.generation, plan, signature, frame.inputCount)
        submit(frame, target, own)
        kickOthers()
        awaitKick(own)
        own.error?.let { throw it }
        GlPerf.end()
        val renderEnd = GlPerf.now()
        GlPerf.begin("glWait")
        target.awaitImage()
        GlPerf.end()
        GlPerf.glass(id, frame.width, frame.height, "render", renderStart, renderEnd, GlPerf.now())
        val image = acquire(target) ?: return null
        remember(plan, signature, image)
        return image
    }

    /** 출력을 그릴 비트맵으로 바꾼다. API 29 이상 이미지는 하드웨어 버퍼를 복사 없이 감싸고, 그보다 낮으면 GL 스레드가 채워 둔 비트맵을 그대로 쓴다. */
    private fun imageBitmap(output: Any): Bitmap? = when (output) {
        is Bitmap -> output
        is Image -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) wrapHardware(output) else null
        else -> null
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun wrapHardware(image: Image): Bitmap? = image.hardwareBuffer?.let { Bitmap.wrapHardwareBuffer(it, null) }

    private fun acquire(target: GlGlass): Any? {
        if (legacyOutput) return target.takeBitmap()
        val reader = target.reader ?: return null
        if (heldReader !== reader) {
            closeHeld()
            heldReader = reader
        }
        val image = reader.acquireLatestImage() ?: return null
        held.addLast(image)
        while (held.size > HeldImages) held.removeFirst().close()
        return image
    }

    /** 선제 제출된 렌더를 기다려 결과 이미지를 가져온다. 버리는 경우에도 이미지 큐 신호를 소비해 다음 렌더와 섞이지 않게 한다. */
    private fun takeKick(kick: GlKick, target: GlGlass): Any? {
        awaitKick(kick)
        kick.error?.let { throw it }
        target.awaitImage()
        return acquire(target)
    }

    private fun submit(f: GlFrame, target: GlGlass, kick: GlKick, notify: Boolean = false) {
        GlThread.post {
            try {
                target.render(f)
                if (notify) {
                    target.awaitImage()
                    kick.imageConsumed = true
                }
            } catch (t: Throwable) {
                kick.error = t
            } finally {
                kick.done.countDown()
                if (notify) main.post(ownRedraw)
            }
        }
    }

    /** 이번 프레임 결과를 다음 프레임 선제 제출의 레시피로 보관. */
    private fun remember(plan: EffectChainPlan, signature: FloatArray, image: Any) {
        lastImage = image
        lastPlan = plan
        lastSignature = signature.copyOf()
        recipe.copyFrom(frame)
        recipePlan = plan
        for (i in 0 until frame.inputCount) recipeHandles[i] = slotHandles[i]
        drewSinceWindowFrame = true
        drewGeneration = GlWindowFrames.generation
        stallStreak = 0
    }

    private fun kickOthers() {
        val all = GlKickRegistry.renderers
        for (i in 0 until all.size) if (all[i] !== this) all[i].tryKick()
    }

    /**
     * 직전 프레임과 입력이 같다고 예측되는 이 글래스의 렌더를 그리기 전에 GL 스레드에 올린다.
     * 읽는 소스가 전부 현재 에포크로 기록되고 그중 하나가 이번 세대에 기록된 뒤에만 올려 이번 프레임에 그릴 글래스로 한정하며,
     * 그리기 때 입력이 달라졌으면 [renderFrame] 이 버리고 동기 렌더한다.
     */
    private fun tryKick() {
        val plan = recipePlan ?: return
        val target = glass ?: return
        val generation = GlWindowFrames.generation
        if (pending != null || failed || kickCooldown > 0 || drewGeneration == generation) return
        val n = recipe.inputCount
        var recordedNow = false
        for (i in 0 until n) {
            val handle = recipeHandles[i] ?: return
            if (handle.texture == null || handle.catchUp || handle.recordedEpoch != Snapshot.withoutReadObservation { handle.source.epoch }) return
            if (handle.recordedGeneration == generation) recordedNow = true
        }
        if (!recordedNow) return
        for (i in 0 until n) {
            val handle = checkNotNull(recipeHandles[i])
            recipe.inputs[i].source = handle.texture
            recipe.inputs[i].version = handle.records
        }
        val kick = GlKick(generation, plan, fillSignature(recipe, FloatArray(signatureSize(recipe))), n)
        pending = kick
        submit(recipe, target, kick)
    }

    /** [handle] 소스를 다시 기록하거나 텍스처를 바꾸기 전에 그 소스를 읽는 진행 중 선제 렌더를 기다린다. */
    fun drainKick(handle: GlSourceHandle): Boolean {
        val kick = pending ?: firstKick ?: return true
        for (i in 0 until kick.count) if (recipeHandles[i] === handle) {
            if (drainSkips(kick, GlKickRegistry.suspected(), GlFallback.tripped)) return false
            if (kick.awaitQuietly()) return true
            holdStalled(kick)
            onStall(null)
            return false
        }
        return true
    }

    /** 이 글래스가 읽는 소스 중 에포크가 그대로인 것을 따라잡기 대상으로 표시하고 다시 그리게 한다. 소스 핸들은 글래스끼리 공유하므로 표시가 이미 있어도 다시 그리게 한다. */
    fun markSourcesStale(isRetry: Boolean = false) {
        if (frozen()) return
        var any = false
        var retryMs = -1L
        val now = SystemClock.uptimeMillis()
        for (handle in handles.values) {
            if (handle.texture == null || !handle.source.hasActiveReader()) continue
            if (isRetry && !retryCatchUpTarget(handle.recordedAtMs, retryOriginMs)) continue
            val wait = staleRetryDelay(now, handle.recordedAtMs, WindowDrawGate.StaleIntervalMs / 2, isRetry)
            if (wait > 0L) {
                retryMs = if (retryMs < 0L) wait else minOf(retryMs, wait)
                continue
            }
            if (!handle.catchUp && Snapshot.withoutReadObservation { handle.source.epoch } != handle.recordedEpoch) continue
            handle.catchUp = true
            any = true
        }
        if (retryMs >= 0L) {
            retryOriginMs = now
            main.removeCallbacks(retryStale)
            main.postDelayed(retryStale, retryMs)
        }
        if (any) main.post(ownRedraw)
    }

    private fun signatureSize(f: GlFrame): Int = 14 + f.inputCount * 8

    private fun fillSignature(f: GlFrame, out: FloatArray): FloatArray {
        out[0] = f.width.toFloat()
        out[1] = f.height.toFloat()
        out[2] = f.originX.toFloat()
        out[3] = f.originY.toFloat()
        out[4] = f.devOffX
        out[5] = f.devOffY
        out[6] = f.scaleX
        out[7] = f.scaleY
        out[8] = f.pivotX
        out[9] = f.pivotY
        out[10] = f.margin.toFloat()
        out[11] = f.inputCount.toFloat()
        out[12] = 0f
        out[13] = 0f
        for (i in 0 until f.inputCount) {
            val slot = f.inputs[i]
            val base = 14 + i * 8
            for (k in 0 until 6) out[base + k] = slot.row[k]
            out[base + 6] = slot.alpha
            out[base + 7] = slot.version.toFloat()
        }
        return out
    }

    /**
     * 소스 텍스처 기록. 에포크가 바뀌었을 때만 다시 기록한다. 같은 소스를 읽는 글래스들은 핸들을 공유해 기록은 에포크당 1회다.
     * 소스 서브트리 안 스크롤은 소스의 스크롤 연결이 에포크를 올려 반영하고, 에포크가 오르지 않는 변화는 창 그리기 신호의 낮은 빈도 보정([markSourcesStale])이 따라잡기로 반영한다.
     */
    private fun ensureRecorded(handle: GlSourceHandle, input: SourceInput.Live, size: IntSize): GlSourceTexture? {
        var texture = handle.texture
        if (texture == null || texture.width != size.width || texture.height != size.height) {
            if (!GlKickRegistry.drain(handle)) throw GlDrainTimeoutException()
            val old = texture
            texture = GlThread.call {
                engine.makeCurrent()
                old?.release()
                GlSourceTexture(size.width, size.height)
            }
            handle.texture = texture
            handle.recordedEpoch = Int.MIN_VALUE
        }
        val epoch = Snapshot.withoutReadObservation { input.source.epoch }
        val changed = epoch != handle.recordedEpoch
        if (needsRecord(handle.recordedEpoch, epoch, handle.catchUp)) {
            if (GlPerf.enabled) GlPerf.note(System.identityHashCode(this) and 0xfff, "rec s" + (System.identityHashCode(handle.source) and 0xfff) + " ch=" + changed + " cu=" + handle.catchUp + " m=" + input.member)
            if (!GlKickRegistry.drain(handle)) throw GlDrainTimeoutException()
            record(handle.source, texture, size)
            handle.recordedGeneration = GlWindowFrames.generation
            handle.recordedAtMs = SystemClock.uptimeMillis()
            handle.records++
            handle.recordedEpoch = epoch
            val again = changed && input.member
            handle.catchUp = again
            if (again) main.post(ownRedraw)
        }
        return texture
    }

    private fun record(source: GlassSource, texture: GlSourceTexture, size: IntSize) {
        val surface = texture.surface
        val start = GlPerf.now()
        GlPerf.begin("srcRecord")
        texture.expectFrame()
        source.hideMembers {
            val canvas = surface.lockHardwareCanvas()
            try {
                canvas.drawColor(0, PorterDuff.Mode.CLEAR)
                CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, ComposeCanvas(canvas), Size(size.width.toFloat(), size.height.toFloat())) {
                    drawLayer(source.layer)
                }
            } finally {
                surface.unlockCanvasAndPost(canvas)
            }
        }
        GlPerf.end()
        GlPerf.record(System.identityHashCode(source) and 0xfff, size.width, size.height, start)
    }

    private fun closeHeld() {
        lastImage = null
        while (held.isNotEmpty()) held.removeFirst().close()
    }

    override fun release() {
        val root = gateRoot ?: hostView?.rootView
        gateRoot = null
        main.removeCallbacks(retryStale)
        main.removeCallbacks(unfreezeProbe)
        hostView?.viewTreeObserver?.takeIf { it.isAlive }?.removeOnDrawListener(onWindowDraw)
        GlKickRegistry.renderers.remove(this)
        hostView = null
        root?.let { GlWindowDrawGate.dropIfUnused(it) }
        main.removeCallbacks(firstKickWatchdog)
        if (!GlFallback.tripped && stalled == null && !GlKickRegistry.suspected()) {
            if (awaitOrSuspect(pending)) awaitOrSuspect(firstKick)
        }
        main.removeCallbacks(ownRedraw)
        offscreen.release()
        pending = null
        firstKick = null
        chain.release()
        closeHeld()
        heldReader = null
        val target = glass
        glass = null
        if (target != null) GlThread.release { target.release() }
        for (handle in handles.values) GlSourceStore.release(handle)
        handles.clear()
        host.release()
    }
}
