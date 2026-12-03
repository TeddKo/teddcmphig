package io.tedd.cmp.hig.components.selection

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.selection.triStateToggleable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigIcon
import io.tedd.cmp.hig.components.foundation.HigMinTouchTarget
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigHaptics
import io.tedd.cmp.hig.components.foundation.higTouchTarget
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.icons.SymbolWeight
import io.tedd.cmp.hig.tokens.motion.MotionToken

val HigCheckboxSize: Dp = 24.dp
internal val HigCheckboxLabelGap: Dp = 16.dp
internal val HigCheckboxRingWidth: Dp = 1.5.dp
internal const val DisabledAlpha = 0.3f

internal fun ToggleableState.nextCheckState(): ToggleableState =
    if (this == ToggleableState.On) ToggleableState.Off else ToggleableState.On

internal fun Boolean.toToggleableState(): ToggleableState = if (this) ToggleableState.On else ToggleableState.Off

/**
 * iOS 풍 원형 체크박스(24pt). 네이티브 대응 컨트롤이 없어 HIG 관례를 따른 자체 디자인이며 골든은 자체 스냅샷뿐이다.
 * [onClick] 이 null 이면 표시 전용. [label] 이 있으면 행 전체가 토글 영역(16pt 간격), 없으면 44pt 터치 영역.
 */
@Composable
fun HigCheckbox(
    state: ToggleableState,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = HigCheckboxSize,
    label: (@Composable () -> Unit)? = null,
) {
    val haptics = LocalHigHaptics.current
    val toggle = if (onClick != null) {
        Modifier.triStateToggleable(
            state = state, enabled = enabled, role = Role.Checkbox,
            interactionSource = remember { MutableInteractionSource() }, indication = null,
        ) { haptics.selection(); onClick() }
    } else {
        Modifier.semantics(mergeDescendants = true) { toggleableState = state; role = Role.Checkbox }
    }
    val box: @Composable () -> Unit = { CheckboxMark(state, enabled, size) }
    if (label == null) {
        Box(modifier.then(toggle).higTouchTarget()) { box() }
    } else {
        Row(
            modifier.then(toggle).heightIn(min = HigMinTouchTarget),
            horizontalArrangement = Arrangement.spacedBy(HigCheckboxLabelGap),
            verticalAlignment = Alignment.CenterVertically,
        ) { box(); label() }
    }
}

@Composable
fun HigCheckbox(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = HigCheckboxSize,
    label: (@Composable () -> Unit)? = null,
) = HigCheckbox(
    checked.toToggleableState(), onCheckedChange?.let { { it(!checked) } }, modifier, enabled, size, label,
)

@Composable
private fun CheckboxMark(state: ToggleableState, enabled: Boolean, size: Dp) {
    val colors = HigTheme.colors
    val p by animateFloatAsState(
        if (state == ToggleableState.Off) 0f else 1f,
        HigTheme.motion.spec(MotionToken.Selection),
    )
    val t = p.coerceIn(0f, 1f)
    Box(
        Modifier
            .size(size)
            .graphicsLayer { alpha = if (enabled) 1f else DisabledAlpha }
            .background(colors.accent.copy(alpha = t), CircleShape)
            .border(HigCheckboxRingWidth, colors.opaqueSeparator.copy(alpha = 1f - t), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        HigIcon(
            if (state == ToggleableState.Indeterminate) HigIcons.Minus else HigIcons.Checkmark,
            contentDescription = null,
            modifier = Modifier.graphicsLayer { alpha = t; scaleX = 0.5f + 0.5f * t; scaleY = 0.5f + 0.5f * t },
            size = size * 0.6f,
            tint = Color.White,
            weight = SymbolWeight.Bold,
        )
    }
}
