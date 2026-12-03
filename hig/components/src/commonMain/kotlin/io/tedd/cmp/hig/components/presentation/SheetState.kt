package io.tedd.cmp.hig.components.presentation

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.tedd.cmp.hig.tokens.motion.HigMotion
import io.tedd.cmp.hig.tokens.motion.MotionToken
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** [HigSheet] 가 레이아웃 때마다 갱신하는 px 단위 치수. [heights] 는 [detents] 와 같은 순서(오름차순). */
internal class SheetMetrics(
    val container: Float,
    val topInset: Float,
    val detents: List<SheetDetent>,
    val heights: List<Float>,
) {
    val large: Float get() = (container - topInset).coerceAtLeast(0f)
}

/**
 * 시트 상태. [detents] 중 하나에 정착하며 [current] 가 목표 detent(숨김 중이면 null).
 * 높이 애니메이션은 [HigSheet] 가 구성에 들어온 뒤에만 동작한다.
 */
@Stable
class HigSheetState(initial: SheetDetent?, val detents: List<SheetDetent> = listOf(SheetDetent.Medium, SheetDetent.Large)) {
    init {
        require(detents.isNotEmpty()) { "detents 가 비어 있다" }
        require(initial == null || initial in detents) { "initial 은 detents 안에 있어야 한다" }
    }

    /** 현재 목표 detent. 숨김 애니메이션이 끝나면 null. */
    var current: SheetDetent? by mutableStateOf(initial)
        internal set

    internal val initial: SheetDetent = initial ?: detents.first()
    internal var heightPx by mutableFloatStateOf(0f)
    internal var metrics: SheetMetrics? = null
    internal var motion: HigMotion = HigMotion(reduceMotion = false)
    internal var scope: CoroutineScope? = null
    internal var dismissible: Boolean = true
    internal var onDismissAttempt: () -> Unit = {}
    internal var dragging: Boolean = false
        private set
    private var raw = 0f
    private var job: Job? = null
    private var floatingMetrics: SheetMetrics? = null
    private var floatingState: State<Float>? = null

    /**
     * [m] 기준 떠 있는 정도. 파생 상태라 값이 실제로 바뀔 때만 그리기·레이아웃 읽기를 무효화한다.
     * 목표 높이 근처 스프링 꼬리에서 높이가 미세하게 바뀌어도 시트 면 기록과 글래스 재렌더가 매 프레임 돌지 않게 한다.
     */
    internal fun floatingFor(m: SheetMetrics): Float {
        val cached = floatingState
        if (cached != null && floatingMetrics === m) return cached.value
        val created = derivedStateOf { SheetMath.floatingness(heightPx, m.heights, m.large) }
        floatingMetrics = m
        floatingState = created
        return created.value
    }

    private fun requireBound(): Pair<CoroutineScope, SheetMetrics> =
        checkNotNull(scope) { "HigSheet 가 구성에 들어오기 전에는 쓸 수 없다" } to checkNotNull(metrics) { "HigSheet 치수 미확정" }

    private fun launchAnim(target: Float, velocity: Float, token: MotionToken?, onEnd: () -> Unit = {}): Job {
        val (sc, _) = requireBound()
        job?.cancel()
        val spec = if (token != null) motion.spec<Float>(token)
        else if (motion.reduceMotion) motion.enterExit() else spring(MotionToken.SheetPresent.spring.dampingRatio, MotionToken.SheetPresent.spring.stiffness)
        val j = sc.launch {
            animate(heightPx, target, velocity, spec) { v, _ -> heightPx = v }
            onEnd()
        }
        job = j
        return j
    }

    /** 진행 중인 높이 애니메이션(스냅·해제)이 모두 끝날 때까지 기다린다. 끝난 뒤 새로 시작된 것도 기다린다. */
    internal suspend fun awaitSettle() {
        while (true) {
            val j = job ?: return
            if (!j.isActive) return
            j.join()
        }
    }

    private suspend fun Job.joinOrCancel() {
        try { join() } catch (e: CancellationException) { cancel(); throw e }
    }

    internal fun presentTo(d: SheetDetent) {
        val m = checkNotNull(metrics)
        heightPx = 0f
        current = d
        launchAnim(m.heights[m.detents.indexOf(d).coerceAtLeast(0)], 0f, null)
    }

    internal fun snapToCurrent() {
        val m = metrics ?: return
        if (dragging || job?.isActive == true) return
        val i = m.detents.indexOf(current)
        if (i >= 0) heightPx = m.heights[i]
    }

    /** 애니메이션 없이 [d] 로 즉시 이동(정지 상태 스냅샷·복원용). */
    internal fun jumpTo(d: SheetDetent) {
        val m = checkNotNull(metrics)
        job?.cancel()
        current = d
        heightPx = m.heights[m.detents.indexOf(d).coerceAtLeast(0)]
    }

    suspend fun animateTo(d: SheetDetent) = animateToInternal(d, 0f).joinOrCancel()

    internal fun animateToInternal(d: SheetDetent, velocityUp: Float): Job {
        val (_, m) = requireBound()
        val i = m.detents.indexOf(d)
        require(i >= 0) { "$d 는 detents 에 없다" }
        current = d
        return launchAnim(m.heights[i], velocityUp, MotionToken.SheetDetent)
    }

    /** 아래로 내려 숨기고 [current] 를 null 로 만든다. 끝나면 [HigSheet] 가 `onDismissRequest` 를 부른다. */
    suspend fun hide() = hideInternal(0f).joinOrCancel()

    internal fun hideInternal(velocityUp: Float): Job =
        launchAnim(0f, velocityUp, MotionToken.SheetDismiss) { current = null }

    internal fun nextDetent(): SheetDetent? {
        val m = metrics ?: return null
        val i = m.detents.indexOf(current)
        return m.detents.getOrNull(if (i < 0) 0 else (i + 1) % m.detents.size)
    }

    internal fun dragBy(deltaHeight: Float) {
        val m = metrics ?: return
        if (!dragging) { dragging = true; job?.cancel(); raw = heightPx }
        raw += deltaHeight
        heightPx = SheetMath.dragHeight(raw, m.heights, dismissible, m.container)
    }

    internal fun endDrag(velocityUp: Float) {
        val m = metrics ?: return
        if (!dragging) return
        dragging = false
        if (!dismissible && SheetMath.settle(raw, velocityUp, m.heights, true) == SheetMath.HIDE) onDismissAttempt()
        settle(velocityUp, m)
    }

    /** 놓은 뒤 스냅/해제. 드래그 중이 아니어도 중첩 플링 잔여 속도로 호출된다. */
    internal fun settle(velocityUp: Float, m: SheetMetrics = checkNotNull(metrics)) {
        val i = SheetMath.settle(heightPx, velocityUp, m.heights, dismissible)
        if (i == SheetMath.HIDE) hideInternal(velocityUp) else animateToInternal(m.detents[i], velocityUp)
    }
}
