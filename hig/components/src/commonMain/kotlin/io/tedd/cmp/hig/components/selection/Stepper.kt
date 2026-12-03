package io.tedd.cmp.hig.components.selection

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventTimeoutCancellationException
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigIcon
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.icons.SymbolWeight

private val StepperWidth = 94.dp
private val StepperCapsuleWidth = 93.dp
private val StepperHeight = 32.dp
private val StepperHitHeight = 44.dp
private val StepperGlyph = 20.dp
private val StepperDividerHeight = 24.dp

/**
 * 값 [value] 를 [range] 안에서 [step] 씩 바꾸는 캡슐 스테퍼(UIStepper 프레임 94x32, 실측 캡슐 93x32, 히트 영역 각 쪽 44).
 * 탭은 손을 뗄 때 한 칸, 500ms 이상 누르면 자동 반복(가속). 끝값 쪽은 비활성.
 * 레이아웃 높이는 터치 영역 44, 캡슐은 가운데 32.
 */
@Composable
fun HigStepper(
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange,
    modifier: Modifier = Modifier,
    step: Int = 1,
    enabled: Boolean = true,
    contentDescription: String? = null,
) {
    require(step > 0) { "step must be positive" }
    val colors = HigTheme.colors
    val haptics = HigTheme.haptics
    val currentValue by rememberUpdatedState(value)
    val currentRange by rememberUpdatedState(range)
    val onChange by rememberUpdatedState(onValueChange)
    var pressed by remember { mutableIntStateOf(0) }

    fun stepBy(direction: Int): Boolean {
        if (!enabled || !stepperCanStep(currentValue, currentRange, direction)) return false
        onChange(stepperNext(currentValue, currentRange, step, direction))
        haptics.selection()
        return true
    }

    val steps = ((range.last - range.first) / step - 1).coerceAtLeast(0)
    Box(
        modifier
            .size(StepperWidth, StepperHitHeight)
            .semantics {
                if (contentDescription != null) this.contentDescription = contentDescription
                stateDescription = value.toString()
                progressBarRangeInfo = ProgressBarRangeInfo(
                    value.coerceIn(range).toFloat(), range.first.toFloat()..range.last.toFloat(), steps,
                )
                if (!enabled) disabled()
                setProgress { target ->
                    val snapped = stepperSnap(target, currentRange, step)
                    if (enabled && snapped != currentValue) { onChange(snapped); true } else false
                }
                customActions = listOf(
                    CustomAccessibilityAction("Increment") { stepBy(+1) },
                    CustomAccessibilityAction("Decrement") { stepBy(-1) },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        val dim = colors.label.copy(alpha = 0.22f)
        val label = if (enabled) colors.label else dim
        Row(
            Modifier.size(StepperCapsuleWidth, StepperHeight).clip(CircleShape).background(colors.tertiaryFill),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StepperHalf(HigIcons.Minus, pressed == -1, if (stepperCanStep(value, range, -1)) label else dim)
            Box(Modifier.width(1.dp).height(StepperDividerHeight).background(dim))
            StepperHalf(HigIcons.Plus, pressed == +1, if (stepperCanStep(value, range, +1)) label else dim)
        }
        Row(Modifier.fillMaxSize().clearAndSetSemantics { }) {
            for (direction in intArrayOf(-1, +1)) {
                Box(
                    Modifier.weight(1f).fillMaxHeight().pointerInput(direction, enabled) {
                        if (enabled) holdToRepeat(
                            canStep = { stepperCanStep(currentValue, currentRange, direction) },
                            onPress = { pressed = direction },
                            onStep = { stepBy(direction) },
                            onRelease = { pressed = 0 },
                        )
                    },
                )
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.StepperHalf(
    glyph: io.tedd.cmp.hig.icons.HigGlyph, pressed: Boolean, tint: androidx.compose.ui.graphics.Color,
) {
    Box(
        Modifier.weight(1f).fillMaxHeight().background(
            if (pressed) HigTheme.colors.tertiaryFill else androidx.compose.ui.graphics.Color.Transparent,
        ),
        contentAlignment = Alignment.Center,
    ) { HigIcon(glyph, null, size = StepperGlyph, tint = tint, weight = SymbolWeight.Semibold) }
}

/** 탭은 뗄 때 1회, [STEPPER_REPEAT_DELAY_MS] 이상 누르면 가속 간격으로 반복. 끝값에 닿으면 반복 중단. */
private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.holdToRepeat(
    canStep: () -> Boolean,
    onPress: () -> Unit,
    onStep: () -> Unit,
    onRelease: () -> Unit,
) = awaitEachGesture {
    awaitFirstDown()
    if (!canStep()) { waitForUpOrCancellation(); return@awaitEachGesture }
    onPress()
    try {
        var timeout = STEPPER_REPEAT_DELAY_MS
        var repeats = 0
        while (true) {
            try {
                val up = withTimeout(timeout) { waitForUpOrCancellation() }
                if (up != null && repeats == 0) onStep()
                break
            } catch (_: PointerEventTimeoutCancellationException) {
                if (!canStep()) { waitForUpOrCancellation(); break }
                onStep()
                timeout = stepperRepeatIntervalMs(repeats++)
            }
        }
    } finally {
        onRelease()
    }
}
