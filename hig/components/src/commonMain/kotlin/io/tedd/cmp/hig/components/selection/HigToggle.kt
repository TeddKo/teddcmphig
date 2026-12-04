package io.tedd.cmp.hig.components.selection

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.ControlGlass
import io.tedd.cmp.hig.components.foundation.ControlGlassBox
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.GlassWhite
import io.tedd.cmp.hig.components.foundation.higLens
import io.tedd.cmp.hig.components.foundation.lensScale
import io.tedd.cmp.hig.components.foundation.rememberLensProgress
import io.tedd.cmp.hig.components.glass.GlassPresets
import io.tedd.cmp.hig.glass.model.GlassSpec
import io.tedd.cmp.hig.glass.node.rememberGlassWindowHold
import io.tedd.cmp.hig.glass.snapshot.GlassWindowHold
import io.tedd.cmp.hig.glass.source.glassSourceVolatile
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.GraphicsLayerScope
import io.tedd.cmp.hig.components.foundation.higTouchTarget
import io.tedd.cmp.hig.components.foundation.rememberControlGlass
import io.tedd.cmp.hig.tokens.motion.MotionToken
import kotlinx.coroutines.flow.first
import kotlin.time.Duration.Companion.milliseconds
import kotlin.math.roundToInt

/** 비활성 컨트롤 전체에 적용하는 알파(E §5: 켜진 트랙 #34C759 -> #BCEDC8 은 흰 배경 위 약 0.33). */
private const val ToggleDisabledAlpha = 0.33f

/** iOS 26.5 UISwitch 영상 실측: 짧은 탭에서 렌즈 축소가 눌린 지 약 0.16s 뒤에 시작한다. */
private val ToggleLensMinHold = 160.milliseconds

/**
 * iOS 26 UISwitch(`Toggle`). 트랙 63x28, 썸 37x24 흰 캡슐. 누르거나 드래그하는 동안 썸이 글래스 렌즈(약 57x37)로 커져
 * 아래 트랙을 비춘다(G3 로컬 백드롭). 탭 또는 드래그(중간 넘으면 반대 상태)로 전환, 놓으면 스프링으로 정착.
 *
 * @param onCheckedChange null 이면 읽기 전용(제스처·클릭 액션 없음).
 * @param onOffLabels 켜짐/꺼짐 표식(I / O)을 트랙에 그린다. 기본은 시스템 설정("켬/끔 레이블").
 */
@Composable
fun HigToggle(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = HigTheme.colors.systemGreen,
    onOffLabels: Boolean = HigTheme.accessibility.onOffLabels,
) {
    val motion = HigTheme.motion
    val haptics = HigTheme.haptics
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val travelPx = with(LocalDensity.current) { ToggleMetrics.TravelDp.dp.toPx() }
    val interactive = enabled && onCheckedChange != null

    val anim = remember { Animatable(if (checked) 1f else 0f) }
    var pressed by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var dragPos by remember { mutableFloatStateOf(0f) }
    var handoff by remember { mutableStateOf<Float?>(null) }
    var settleKey by remember { mutableIntStateOf(0) }
    val currentChecked by rememberUpdatedState(checked)
    val currentOnChange by rememberUpdatedState(onCheckedChange)

    fun change(value: Boolean) {
        if (value == currentChecked) return
        haptics.toggle(value)
        currentOnChange?.invoke(value)
    }

    LaunchedEffect(checked, settleKey, dragging) {
        if (dragging) return@LaunchedEffect
        handoff?.let { anim.snapTo(it); handoff = null }
        anim.animateTo(if (checked) 1f else 0f, motion.spec(MotionToken.ToggleOn))
    }
    val hold = rememberGlassWindowHold()
    val lens = rememberLensProgress(pressed, hold, minHold = ToggleLensMinHold) { snapshotFlow { anim.isRunning }.first { !it } }

    val glass = rememberControlGlass()
    val gestures = if (interactive) {
        Modifier
            .toggleable(
                value = checked, interactionSource = null, indication = null,
                role = Role.Switch, onValueChange = { change(it) },
            )
            .pointerInput(rtl, travelPx) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    val start = anim.value
                    var sum = 0f
                    val slop = awaitHorizontalTouchSlopOrCancellation(down.id) { c, over -> c.consume(); sum += over }
                    if (slop != null) {
                        dragPos = toggleDragPosition(start, sum, travelPx, rtl)
                        dragging = true
                        horizontalDrag(slop.id) { c ->
                            sum += c.positionChange().x
                            dragPos = toggleDragPosition(start, sum, travelPx, rtl)
                            c.consume()
                        }
                        val target = toggleSettle(currentChecked, true, dragPos)
                        handoff = dragPos
                        dragging = false
                        change(target)
                        settleKey++
                    }
                    pressed = false
                }
            }
    } else {
        Modifier.semantics {
            role = Role.Switch
            toggleableState = ToggleableState(checked)
            if (!enabled) disabled()
        }
    }

    ToggleBody(
        glass = glass,
        position = { shownThumbPosition(dragging, dragPos, handoff, anim.value) },
        lens = { lens.value },
        tint = tint,
        enabled = enabled,
        onOffLabels = onOffLabels,
        modifier = modifier.then(gestures).higTouchTarget(),
        hold = hold,
    )
}

/** 상태 없는 그리기부. 스냅샷 시험이 위치·렌즈 진행도를 고정해 부른다. */
@Composable
internal fun ToggleBody(
    glass: ControlGlass,
    position: () -> Float,
    lens: () -> Float,
    tint: Color,
    enabled: Boolean,
    onOffLabels: Boolean,
    modifier: Modifier = Modifier,
    hold: GlassWindowHold? = null,
) {
    val colors = HigTheme.colors
    val offColor = colors.tertiaryLabel
    val density = LocalDensity.current.density
    val reachOf = remember(density) { { track: Rect -> toggleThumbReach(track, density) } }
    val lensReady = remember { mutableStateOf(false) }
    ControlGlassBox(
        glass,
        modifier.size(ToggleMetrics.TrackWidthDp.dp, ToggleMetrics.TrackHeightDp.dp)
            .graphicsLayer { alpha = if (enabled) 1f else ToggleDisabledAlpha },
        source = {
            Box(
                Modifier.size(ToggleMetrics.TrackWidthDp.dp, ToggleMetrics.TrackHeightDp.dp).glassSourceVolatile(glass.track).drawBehind {
                    val p = position().coerceIn(0f, 1f)
                    drawRoundRect(lerp(offColor, tint, p), cornerRadius = CornerRadius(size.height / 2))
                    if (onOffLabels) drawOnOffMarks(p)
                },
            )
        },
    ) {
        Box(
            Modifier.align(Alignment.CenterStart)
                .layout { measurable, _ ->
                    val w = (ToggleMetrics.ThumbWidthDp * density).roundToInt()
                    val h = (ToggleMetrics.ThumbHeightDp * density).roundToInt()
                    val placeable = measurable.measure(Constraints.fixed(w, h))
                    val centerX = (ToggleMetrics.ThumbInsetDp + ToggleMetrics.ThumbWidthDp / 2 +
                        ToggleMetrics.TravelDp * position().coerceIn(0f, 1f)) * density
                    layout(w, h) { placeable.placeRelative((centerX - w / 2f).roundToInt(), 0) }
                }
                .higLens(
                    spec = ToggleThumbSpec, progress = { lens().coerceIn(0f, 1f) }, hold = hold, fill = GlassWhite,
                    surface = { pi -> drawRect(GlassWhite, alpha = GlassPresets.thumbSurfaceAlpha(pi)) },
                    layerBlock = {
                        val l = lens().coerceIn(0f, 1f)
                        scaleX = lensScale(l, ToggleMetrics.ThumbWidthDp, ToggleMetrics.LensWidthDp)
                        scaleY = lensScale(l, ToggleMetrics.ThumbHeightDp, ToggleMetrics.LensHeightDp)
                    },
                    overlay = glass.track, overlayTransform = ToggleTrackTransform,
                    container = glass.bounds, reachOf = reachOf, outputReady = lensReady,
                ),
        )
    }
}

private val ToggleThumbSpec: (Float) -> GlassSpec = { GlassPresets.toggleThumb(it) }

/** 트랙 층 배율(F17 토글 썸): x lerp(2/3, 0.75, π), y lerp(0, 0.75, π). */
private val ToggleTrackTransform: GraphicsLayerScope.(Float) -> Unit = { pi ->
    scaleX = TrackScaleXRest + (TrackScaleXPressed - TrackScaleXRest) * pi
    scaleY = TrackScaleYPressed * pi
}

private const val TrackScaleXRest = 2f / 3f
private const val TrackScaleXPressed = 0.75f
private const val TrackScaleYPressed = 0.75f

/** 켬/끔 레이블: 켜진 쪽 끝(썸 반대편)에 'I', 꺼진 쪽에 'O'. 진행도에 따라 교차 페이드. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawOnOffMarks(p: Float) {
    val d = density
    val cy = size.height / 2
    val onX = (ToggleMetrics.ThumbInsetDp + ToggleMetrics.ThumbWidthDp / 2 - 4f) * d
    val offX = size.width - onX
    if (p > 0f) drawLine(GlassWhite.copy(alpha = p), Offset(onX, cy - 4.5f * d), Offset(onX, cy + 4.5f * d), strokeWidth = 1.5f * d)
    if (p < 1f) drawCircle(GlassWhite.copy(alpha = 0.6f * (1f - p)), 4.5f * d, Offset(offX, cy), style = Stroke(1.5f * d))
}
