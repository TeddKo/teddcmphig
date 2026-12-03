package io.tedd.cmp.hig.components.list

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.status.ACTIVITY_SPOKES
import io.tedd.cmp.hig.tokens.haptics.HigImpact
import io.tedd.cmp.hig.tokens.motion.HigDurations
import io.tedd.cmp.hig.tokens.motion.MotionSpring
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** 손을 뗐을 때 임계 미만 복귀·새로고침 유지 정착(실측: 당김 거리가 시정수 0.1s 로 1차 감쇠). 과감쇠 스프링으로 근사한다. */
internal val RefreshReleaseSpring = MotionSpring.fromOmega(78f, 4f)

/**
 * [HigRefreshBox] 의 상태. [pull] 은 콘텐츠가 아래로 밀린 거리(dp)로, 스캐폴드가 큰 제목·바 연동에 읽을 수 있다.
 */
@Stable
class HigRefreshState {
    private var pullState by mutableFloatStateOf(0f)
    internal var spinning by mutableStateOf(false)
    internal var spinElapsedMs by mutableIntStateOf(0)
    internal var spinElapsedOverrideMs: Int? = null

    /** 콘텐츠가 밀린 거리(dp, 0 이상). */
    var pull: Float
        get() = pullState
        internal set(v) { pullState = v }
}

@Composable
fun rememberHigRefreshState(): HigRefreshState = remember { HigRefreshState() }

/**
 * iOS `UIRefreshControl` 대응 당겨서 새로고침. [content]([HigList] 또는 일반 스크롤)가 맨 위에서 아래로 끌릴 때 콘텐츠가 따라 내려오고
 * 스피너 스포크가 당긴 거리에 비례해 하나씩 나타난다. 임계(화면 높이 기준)를 넘으면 햅틱 + [onRefresh] + 회전, 손을 떼면 [refreshing] 이 true 인 동안
 * 컨트롤 높이만큼 머물고 false 가 되면 되돌아간다. [refreshing] 은 호출자가 관리한다(onRefresh 에서 true 로, 끝나면 false 로).
 *
 * [topInset] 은 스크롤 콘텐츠가 쉬는 상단 위치(스캐폴드의 큰 제목 위 바 높이 등): 스피너는 그 아래 [REFRESH_SPINNER_CENTER] 에 놓이고 밀려난 만큼만 보인다.
 * [enabled] 기본값은 Android·iOS true, 데스크톱·웹 false(휠 스크롤과 구분 불가): false 면 제스처 없이 [refreshing] 표시와 접근성 동작만 남는다.
 * 접근성: 제스처가 유일한 경로가 되지 않도록 [refreshActionLabel] 동작을 `customActions` 로 노출하고, 새로고침 중에는 미정 진행 표시로 읽힌다.
 * 오버스크롤: 맨 위에서의 사용자 드래그는 이 컨트롤이 소비하므로 플랫폼 오버스크롤(Android stretch 등)은 나타나지 않고, 플링으로 밀린 잔여만 기존 효과가 처리한다.
 */
@Composable
fun HigRefreshBox(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    state: HigRefreshState = rememberHigRefreshState(),
    enabled: Boolean = higPullToRefreshDefault,
    topInset: Dp = 0.dp,
    background: Color = HigTheme.colors.systemGroupedBackground,
    refreshActionLabel: String = "Refresh",
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current.density
    val haptics = HigTheme.haptics
    val reduceMotion = HigTheme.motion.reduceMotion
    val scope = rememberCoroutineScope()
    val refreshingNow by rememberUpdatedState(refreshing)
    val onRefreshNow by rememberUpdatedState(onRefresh)
    val enabledNow by rememberUpdatedState(enabled)
    var viewport by remember { mutableFloatStateOf(0f) }
    val anim = remember { arrayOfNulls<Job>(1) }
    val dragging = remember { booleanArrayOf(false) }
    val first = remember { booleanArrayOf(true) }

    fun dimension() = refreshDimension(viewport / density)

    fun settleTo(target: Float) {
        anim[0]?.cancel()
        anim[0] = scope.launch {
            val spec = when {
                reduceMotion -> snap<Float>()
                !refreshingNow && target == 0f && state.spinning -> tween(HigDurations.EaseInOut, easing = HigDurations.EaseInOutEasing)
                else -> spring(RefreshReleaseSpring.dampingRatio, RefreshReleaseSpring.stiffness)
            }
            animate(state.pull, target, animationSpec = spec) { v, _ -> state.pull = v }
            if (target == 0f && !dragging[0]) state.spinning = false
        }
    }

    fun dragBy(deltaPx: Float): Float {
        val dim = dimension()
        val prevPull = state.pull
        val prevFinger = refreshFingerFromPull(prevPull, dim)
        val finger = (prevFinger + deltaPx / density).coerceAtLeast(0f)
        val newPull = refreshPullFromFinger(finger, dim)
        state.pull = newPull
        if (!state.spinning && !refreshingNow && refreshCrossedTrigger(prevPull, newPull, refreshTrigger(dim))) {
            state.spinning = true
            haptics.impact(HigImpact.Medium)
            onRefreshNow()
        }
        return (finger - prevFinger) * density
    }

    fun release() {
        dragging[0] = false
        settleTo(refreshSettleTarget(refreshingNow))
    }

    val connection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!enabledNow || source != NestedScrollSource.UserInput || available.y >= 0f || state.pull <= 0f) return Offset.Zero
                anim[0]?.cancel()
                dragging[0] = true
                return Offset(0f, dragBy(available.y))
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (!enabledNow || source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
                if (!dragging[0]) { anim[0]?.cancel(); dragging[0] = true }
                return Offset(0f, dragBy(available.y))
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (!dragging[0] && state.pull <= 0f) return Velocity.Zero
                release()
                return available
            }
        }
    }

    LaunchedEffect(refreshing) {
        val initial = first[0]
        first[0] = false
        if (refreshing) state.spinning = true
        if (dragging[0] || (initial && !refreshing)) return@LaunchedEffect
        if (refreshing) settleTo(REFRESH_HOLD) else if (state.pull > 0f) settleTo(0f)
    }
    LaunchedEffect(state.spinning) {
        if (!state.spinning) { state.spinElapsedMs = 0; return@LaunchedEffect }
        var start = -1L
        while (true) {
            withFrameMillis { t ->
                if (start < 0) start = t
                state.spinElapsedMs = (t - start).toInt()
            }
        }
    }

    val customActions = remember(refreshActionLabel) {
        listOf(CustomAccessibilityAction(refreshActionLabel) { onRefreshNow(); true })
    }
    Box(
        modifier.clipToBounds().background(background).onSizeChanged { viewport = it.height.toFloat() }.nestedScroll(connection)
            .semantics { this.customActions = customActions },
    ) {
        Box(
            Modifier.fillMaxSize().layout { m, c ->
                val p = m.measure(c)
                layout(p.width, p.height) { p.place(IntOffset(0, (state.pull * density).toInt())) }
            },
        ) { content() }
        RefreshSpinner(state, topInset)
    }
}

@Composable
private fun RefreshSpinner(state: HigRefreshState, topInset: Dp) {
    val colors = HigTheme.colors
    val base = colors.secondaryLabel
    Canvas(
        Modifier.fillMaxSize().then(
            if (state.spinning) Modifier.semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate } else Modifier,
        ),
    ) {
        val d = density
        val pull = state.pull
        if (pull <= 0f) return@Canvas
        val dim = refreshDimension(size.height / d)
        val progress = refreshProgress(pull, dim)
        val elapsed = state.spinElapsedOverrideMs ?: state.spinElapsedMs
        val spin = state.spinning
        val step = refreshSpinStep(elapsed)
        val center = Offset(size.width / 2f, (topInset.value + REFRESH_SPINNER_CENTER) * d)
        clipRect(top = topInset.value * d, bottom = (topInset.value + pull) * d) {
            for (i in 0 until ACTIVITY_SPOKES) {
                val a = if (spin) refreshSpinSpokeAlpha(i, step, elapsed) else refreshPullSpokeAlpha(i, progress)
                if (a <= 0f) continue
                val rad = (45.0 * i) * PI / 180.0
                val dx = sin(rad).toFloat()
                val dy = -cos(rad).toFloat()
                val half = REFRESH_SPOKE_THICKNESS / 2f
                drawLine(
                    base.copy(alpha = REFRESH_SPOKE_ALPHA * a),
                    Offset(center.x + dx * (REFRESH_SPOKE_INNER + half) * d, center.y + dy * (REFRESH_SPOKE_INNER + half) * d),
                    Offset(center.x + dx * (REFRESH_SPOKE_OUTER - half) * d, center.y + dy * (REFRESH_SPOKE_OUTER - half) * d),
                    strokeWidth = REFRESH_SPOKE_THICKNESS * d, cap = StrokeCap.Round,
                )
            }
        }
    }
}

/** 스펙 L5 모양의 편의 오버로드: [HigList] 를 [HigRefreshBox] 로 감싼다. 배경은 목록 스타일에 맞춘다. */
@Composable
fun HigList(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    style: HigListStyle = HigListStyle.InsetGrouped,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    refreshState: HigRefreshState = rememberHigRefreshState(),
    enabled: Boolean = higPullToRefreshDefault,
    topInset: Dp = 0.dp,
    content: HigListScope.() -> Unit,
) {
    HigRefreshBox(
        refreshing, onRefresh, modifier, refreshState, enabled, topInset, listBackground(style, HigTheme.colors),
    ) { HigList(Modifier.fillMaxSize(), style, state, contentPadding, content) }
}
