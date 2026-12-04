package io.tedd.cmp.hig.components.selection

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.ControlGlass
import io.tedd.cmp.hig.components.foundation.ControlGlassBox
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.GlassBlack
import io.tedd.cmp.hig.components.foundation.GlassWhite
import io.tedd.cmp.hig.components.foundation.higLens
import io.tedd.cmp.hig.components.foundation.lensScale
import io.tedd.cmp.hig.components.foundation.rememberLensProgress
import io.tedd.cmp.hig.components.glass.GlassPresets
import io.tedd.cmp.hig.glass.model.GlassSpec
import io.tedd.cmp.hig.glass.node.rememberGlassWindowHold
import io.tedd.cmp.hig.glass.snapshot.GlassWindowHold
import io.tedd.cmp.hig.glass.source.glassSnapshotExcluded
import io.tedd.cmp.hig.glass.source.glassSourceVolatile
import androidx.compose.ui.graphics.GraphicsLayerScope
import io.tedd.cmp.hig.components.foundation.higTouchTarget
import io.tedd.cmp.hig.components.foundation.rememberControlGlass
import io.tedd.cmp.hig.tokens.motion.MotionToken
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/** 비활성 컨트롤 전체에 적용하는 알파(HigToggle 과 동일). */
private const val SliderDisabledAlpha = 0.33f

/** iOS 26.5 UISlider 실측: 탭이 아무리 짧아도 누른 지 약 0.22s 뒤에 축소가 시작된다(down 0.05·0.1·0.25s 탭에서 0.217·0.245·0.30s). */
private val SliderLensMinHold = 220.milliseconds

/** 눌림이 이보다 짧으면 렌즈 상태가 한 번도 관찰되지 않을 수 있어(adb 즉시 탭) 해제를 두 프레임 미룬다. */
private val SliderMinPressObserved = 50.milliseconds

/** 다크 눌린 렌즈 안쪽 면의 흰색 알파: iOS 실측 바탕 0 에서 렌즈 평탄부 26. */
private const val SliderLensVeilAlphaDark = 0.102f

/** 눌린 렌즈 안쪽 면의 검정 알파: iOS 26.5 실측 렌즈 아래쪽 평탄부 255 -> 247. */
private const val SliderLensVeilAlpha = 0.031f

/** 미채움 트랙: 라이트 검정, 다크 흰색 각 알파 0.10(K §3, 실측 #DADADE / #191919 on 배경). */
private const val TrackAlpha = 0.10f

/**
 * iOS 26 UISlider(`Slider`). 트랙 높이 6, 썸 37x24 흰 캡슐. 누르거나 드래그하는 동안 썸이 글래스 렌즈(약 57x37)로 커져
 * 아래 트랙을 비춘다(G3 로컬 백드롭).
 *
 * @param steps 양 끝 사이의 중간 정지점 수(0 = 연속). 스텝 슬라이더는 정지점을 지날 때마다 selection 햅틱, 연속은 양 끝점에서만(iOS).
 * @param minimumIcon/maximumIcon 트랙 양 끝(RTL 에서는 시작이 오른쪽) 아이콘 슬롯.
 * @param onValueChangeFinished 손을 떼거나 키보드 조작이 끝났을 때.
 */
@Composable
fun HigSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    tint: Color = HigTheme.colors.accent,
    minimumIcon: (@Composable () -> Unit)? = null,
    maximumIcon: (@Composable () -> Unit)? = null,
) {
    val min = valueRange.start
    val max = valueRange.endInclusive
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentFinished by rememberUpdatedState(onValueChangeFinished)
    val core: @Composable (Modifier) -> Unit = { m ->
        SliderCore(
            fractions = listOf(sliderFraction(value, min, max)),
            steps = steps,
            enabled = enabled,
            tint = tint,
            onMove = { _, f -> currentOnChange(sliderValue(f, min, max)) },
            onFinished = { currentFinished?.invoke() },
            modifier = m,
            rootSemantics = Modifier.semantics {
                if (!enabled) disabled()
                progressBarRangeInfo = ProgressBarRangeInfo(value.coerceIn(min, max), valueRange, steps)
                if (enabled) {
                    setProgress { target ->
                        val v = sliderValue(snapFraction(sliderFraction(target, min, max), steps), min, max)
                        if (v != value) currentOnChange(v)
                        true
                    }
                }
            },
        )
    }
    if (minimumIcon == null && maximumIcon == null) {
        core(modifier)
    } else {
        Row(
            modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(SliderMetrics.IconGapDp.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            minimumIcon?.invoke()
            core(Modifier.weight(1f))
            maximumIcon?.invoke()
        }
    }
}

/**
 * 썸 2개 범위 슬라이더(iOS 네이티브 없음, J S5). 썸은 서로를 넘지 못하며, 마지막으로 잡은 썸이 겹침 시 위에 놓인다.
 * 각 썸이 별도 접근성 노드(progressBarRangeInfo + setProgress)다.
 */
@Composable
fun HigRangeSlider(
    value: ClosedFloatingPointRange<Float>,
    onValueChange: (ClosedFloatingPointRange<Float>) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    tint: Color = HigTheme.colors.accent,
) {
    val min = valueRange.start
    val max = valueRange.endInclusive
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentFinished by rememberUpdatedState(onValueChangeFinished)
    val fractions = listOf(sliderFraction(value.start, min, max), sliderFraction(value.endInclusive, min, max))
    fun emit(index: Int, f: Float) {
        val v = sliderValue(f, min, max)
        currentOnChange(if (index == 0) v.coerceAtMost(value.endInclusive)..value.endInclusive else value.start..v.coerceAtLeast(value.start))
    }
    SliderCore(
        fractions = fractions,
        steps = steps,
        enabled = enabled,
        tint = tint,
        onMove = { i, f -> emit(i, f) },
        onFinished = { currentFinished?.invoke() },
        modifier = modifier,
        thumbSemantics = { i ->
            Modifier.semantics {
                if (!enabled) disabled()
                progressBarRangeInfo = ProgressBarRangeInfo(
                    if (i == 0) value.start.coerceIn(min, max) else value.endInclusive.coerceIn(min, max),
                    if (i == 0) min..value.endInclusive.coerceAtLeast(min) else value.start.coerceAtMost(max)..max,
                    steps,
                )
                if (enabled) {
                    setProgress { target ->
                        val f = constrainThumb(i, snapFraction(sliderFraction(target, min, max), steps), fractions)
                        if (f != fractions[i]) emit(i, f)
                        true
                    }
                }
            }
        },
    )
}

/** 제스처·키보드·시맨틱을 붙이는 상태부. [fractions] 는 썸 위치 0..1(1개 또는 오름차순 2개). */
@Composable
internal fun SliderCore(
    fractions: List<Float>,
    steps: Int,
    enabled: Boolean,
    tint: Color,
    onMove: (index: Int, fraction: Float) -> Unit,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    rootSemantics: Modifier = Modifier,
    thumbSemantics: ((Int) -> Modifier)? = null,
) {
    val haptics = HigTheme.haptics
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current.density
    val n = fractions.size
    val current by rememberUpdatedState(fractions)
    val move by rememberUpdatedState(onMove)
    val finished by rememberUpdatedState(onFinished)
    var pressedIndex by remember { mutableIntStateOf(-1) }
    var lastActive by remember { mutableIntStateOf(n - 1) }
    val hold = rememberGlassWindowHold()
    val scales = List(n) { remember { mutableFloatStateOf(0f) } }
    val lenses = List(n) { rememberLensProgress(pressedIndex == it, hold, rawOut = scales[it], minHold = SliderLensMinHold) }
    val overs = List(n) { remember { mutableFloatStateOf(0f) } }
    val overJobs = remember { arrayOfNulls<Job>(2) }
    val pressSeq = remember { intArrayOf(0) }
    val scope = rememberCoroutineScope()
    val releaseSpec = HigTheme.motion.spec<Float>(MotionToken.SliderThumbRelease)

    fun overdrag(index: Int, value: Float) {
        overJobs[index]?.cancel()
        overs[index].floatValue = value
    }

    fun releaseOverdrag(index: Int) {
        val from = overs[index].floatValue
        if (from == 0f) return
        overJobs[index] = scope.launch { animate(from, 0f, animationSpec = releaseSpec) { v, _ -> overs[index].floatValue = v } }
    }
    val glass = rememberControlGlass()

    fun moveTo(index: Int, raw: Float, from: Float): Float {
        val f = constrainThumb(index, snapFraction(raw, steps), current)
        if (f == from) return from
        if (sliderHaptic(from, f, steps)) haptics.selection()
        move(index, f)
        return f
    }

    fun onKey(index: Int, e: KeyEvent): Boolean {
        if (!enabled || e.type != KeyEventType.KeyDown) return false
        val from = current[index]
        val dir = if (rtl) -1f else 1f
        val target = when (e.key) {
            Key.DirectionRight -> from + dir * sliderKeyStep(steps, false)
            Key.DirectionLeft -> from - dir * sliderKeyStep(steps, false)
            Key.DirectionUp -> from + sliderKeyStep(steps, false)
            Key.DirectionDown -> from - sliderKeyStep(steps, false)
            Key.PageUp -> from + sliderKeyStep(steps, true)
            Key.PageDown -> from - sliderKeyStep(steps, true)
            Key.MoveHome -> 0f
            Key.MoveEnd -> 1f
            else -> return false
        }
        lastActive = index
        moveTo(index, target, from)
        finished()
        return true
    }

    val perThumb = thumbSemantics != null
    fun keys(index: Int): Modifier =
        if (enabled) Modifier.onKeyEvent { onKey(index, it) }.focusable() else Modifier

    val gestures = if (enabled) {
        Modifier.pointerInput(rtl, steps, n) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val w = size.width.toFloat()
                val tw = SliderMetrics.ThumbWidthDp * density
                val start = current
                var index = nearestThumb(sliderPointerFraction(down.position.x, 0f, w, tw, rtl), start)
                val onThumb = abs(down.position.x - sliderThumbCenterX(start[index], w, tw, rtl)) <= SliderMetrics.HitRadiusDp * density
                if (!onThumb) return@awaitEachGesture
                val pressMark = TimeSource.Monotonic.markNow()
                try {
                    pressSeq[0]++
                    pressedIndex = index
                    lastActive = index
                    val slop = awaitHorizontalTouchSlopOrCancellation(down.id) { c, _ -> c.consume() }
                    if (slop != null) {
                        if (n == 2 && start[0] == start[1]) {
                            val right = (slop.position.x - down.position.x) * (if (rtl) -1f else 1f) > 0f
                            index = if (right) 1 else 0
                            pressedIndex = index
                            lastActive = index
                        }
                        val sign = if (slop.position.x >= down.position.x) 1f else -1f
                        val baseline = down.position.x + sign * SliderMetrics.SlopDp * density
                        val startCenter = sliderThumbCenterX(start[index], w, tw, rtl)
                        var engaged = false
                        var cur = start[index]
                        fun drag(x: Float) {
                            if (!engaged && sign * (x - baseline) < 0f) return
                            engaged = true
                            val target = sliderDragTargetX(startCenter, baseline, x, w, tw)
                            cur = moveTo(index, sliderPointerFraction(target, 0f, w, tw, rtl), cur)
                            overdrag(index, sliderOverdrag(target, w, tw, density))
                        }
                        drag(slop.position.x)
                        horizontalDrag(slop.id) { c ->
                            drag(c.position.x)
                            c.consume()
                        }
                        finished()
                    }
                } finally {
                    val seq = pressSeq[0]
                    if (pressMark.elapsedNow() >= SliderMinPressObserved) {
                        pressedIndex = -1
                    } else {
                        scope.launch {
                            withFrameNanos { }
                            withFrameNanos { }
                            if (pressSeq[0] == seq) pressedIndex = -1
                        }
                    }
                    releaseOverdrag(index)
                }
            }
        }
    } else {
        Modifier
    }

    SliderBody(
        glass = glass,
        count = n,
        fraction = { current[it] },
        lens = { lenses[it].value },
        scale = { scales[it].floatValue },
        over = { overs[it].floatValue },
        tint = tint,
        enabled = enabled,
        zIndex = { if (it == lastActive) 1f else 0f },
        thumbModifier = { i -> if (perThumb) thumbSemantics(i).then(keys(i)) else Modifier },
        modifier = modifier.then(rootSemantics).then(if (perThumb) Modifier else keys(0)).then(gestures).higTouchTarget(),
        hold = hold,
    )
}

/** 상태 없는 그리기부. 스냅샷 시험이 썸 위치·렌즈 진행도를 고정해 부른다. */
@Composable
internal fun SliderBody(
    glass: ControlGlass,
    count: Int,
    fraction: (Int) -> Float,
    lens: (Int) -> Float,
    tint: Color,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    over: (Int) -> Float = { 0f },
    scale: (Int) -> Float = lens,
    zIndex: (Int) -> Float = { 0f },
    thumbModifier: (Int) -> Modifier = { Modifier },
    hold: GlassWindowHold? = null,
) {
    val dark = HigTheme.colors.isDark
    val trackColor = (if (dark) GlassWhite else GlassBlack).copy(alpha = TrackAlpha)
    val bleed = SliderMetrics.BleedDp.dp
    val density = LocalDensity.current.density
    val reachOf = remember(density) { { bar: Rect -> sliderThumbReach(bar, density) } }
    ControlGlassBox(
        glass,
        modifier.fillMaxWidth().height(SliderMetrics.HeightDp.dp).graphicsLayer { alpha = if (enabled) 1f else SliderDisabledAlpha }.drawBehind {
            val th = SliderMetrics.TrackHeightDp * density
            drawRoundRect(trackColor, Offset(0f, (size.height - th) / 2), Size(size.width, th), CornerRadius(th / 2))
        },
        bleed = bleed,
        source = {
            Box(
                Modifier.fillMaxSize().glassSnapshotExcluded(glass.track).glassSourceVolatile(glass.track).drawBehind {
                    val d = density
                    val left = bleed.toPx()
                    val w = size.width - 2 * left
                    val th = SliderMetrics.TrackHeightDp * d
                    val top = (size.height - th) / 2
                    val rtl = layoutDirection == LayoutDirection.Rtl
                    val tw = SliderMetrics.ThumbWidthDp * d
                    val ends = (0 until count).map {
                        left + sliderFillEndX(sliderThumbCenterX(fraction(it).coerceIn(0f, 1f), w, tw, rtl) + over(it), w, tw, rtl)
                    }
                    val a = if (count == 1) (if (rtl) left + w else left) else ends[0]
                    val b = ends.last()
                    drawRoundRect(tint, Offset(minOf(a, b), top), Size(abs(b - a), th), CornerRadius(th / 2))
                },
            )
        },
    ) {
        val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
        Layout(
            content = {
                repeat(count) { i ->
                    val lensReady = remember { mutableStateOf(false) }
                    Box(
                        thumbModifier(i).higLens(
                            spec = if (dark) SliderThumbSpecDark else SliderThumbSpec, progress = { lens(i).coerceIn(0f, 1f) }, hold = hold, fill = GlassWhite,
                            surface = { pi ->
                                drawRect(GlassWhite, alpha = GlassPresets.thumbSurfaceAlpha(pi))
                                if (dark) drawRect(GlassWhite, alpha = SliderLensVeilAlphaDark * pi) else drawRect(GlassBlack, alpha = SliderLensVeilAlpha * pi)
                            },
                            layerBlock = {
                                val l = scale(i)
                                scaleX = lensScale(l, SliderMetrics.ThumbWidthDp, SliderMetrics.LensWidthDp)
                                scaleY = lensScale(l, SliderMetrics.ThumbHeightDp, SliderMetrics.LensHeightDp)
                            },
                            overlay = glass.track,
                            container = glass.bounds, reachOf = reachOf, outputReady = lensReady,
                        ),
                    )
                }
            },
            modifier = Modifier.fillMaxSize(),
        ) { measurables, c ->
            val d = density
            val placeables = measurables.mapIndexed { i, m ->
                val w = (SliderMetrics.ThumbWidthDp * d).roundToInt()
                val h = (SliderMetrics.ThumbHeightDp * d).roundToInt()
                m.measure(Constraints.fixed(w, h))
            }
            layout(c.maxWidth, c.maxHeight) {
                placeables.forEachIndexed { i, p ->
                    val cx = sliderThumbCenterX(fraction(i).coerceIn(0f, 1f), c.maxWidth.toFloat(), SliderMetrics.ThumbWidthDp * d, rtl) + over(i)
                    val left = cx - p.width / 2f
                    val x = left.roundToInt()
                    p.place(x, (c.maxHeight - p.height) / 2, zIndex(i))
                }
            }
        }
    }
}

private val SliderThumbSpec: (Float) -> GlassSpec = { GlassPresets.sliderThumb(it) }

private val SliderThumbSpecDark: (Float) -> GlassSpec = { GlassPresets.sliderThumb(it, dark = true) }
