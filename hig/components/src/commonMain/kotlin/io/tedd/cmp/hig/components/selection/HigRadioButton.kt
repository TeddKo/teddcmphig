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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigMinTouchTarget
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigHaptics
import io.tedd.cmp.hig.components.foundation.higTouchTarget
import io.tedd.cmp.hig.tokens.motion.MotionToken

val HigRadioSize: Dp = 24.dp

/**
 * 목록 밖 단독 라디오(24pt). 선택 = accent 링 + 안쪽 점(링 지름의 10/24). 네이티브 대응이 없어 자체 스냅샷만 골든이다.
 * 여러 개는 부모에 `Modifier.selectableGroup()` 을 건다. [onClick] null 이면 표시 전용.
 */
@Composable
fun HigRadioButton(
    selected: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = HigRadioSize,
    label: (@Composable () -> Unit)? = null,
) {
    val haptics = LocalHigHaptics.current
    val select = if (onClick != null) {
        Modifier.selectable(
            selected = selected, enabled = enabled, role = Role.RadioButton,
            interactionSource = remember { MutableInteractionSource() }, indication = null,
        ) { haptics.selection(); onClick() }
    } else {
        Modifier.semantics(mergeDescendants = true) { this.selected = selected; role = Role.RadioButton }
    }
    if (label == null) {
        Box(modifier.then(select).higTouchTarget()) { RadioMark(selected, enabled, size) }
    } else {
        Row(
            modifier.then(select).heightIn(min = HigMinTouchTarget),
            horizontalArrangement = Arrangement.spacedBy(HigCheckboxLabelGap),
            verticalAlignment = Alignment.CenterVertically,
        ) { RadioMark(selected, enabled, size); label() }
    }
}

@Composable
private fun RadioMark(selected: Boolean, enabled: Boolean, size: Dp) {
    val colors = HigTheme.colors
    val p by animateFloatAsState(if (selected) 1f else 0f, HigTheme.motion.spec(MotionToken.Selection))
    val t = p.coerceIn(0f, 1f)
    Box(
        Modifier
            .size(size)
            .graphicsLayer { alpha = if (enabled) 1f else DisabledAlpha }
            .border(HigCheckboxRingWidth, lerp(colors.opaqueSeparator, colors.accent, t), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(size * (10f / 24f) * t).background(colors.accent, CircleShape))
    }
}
