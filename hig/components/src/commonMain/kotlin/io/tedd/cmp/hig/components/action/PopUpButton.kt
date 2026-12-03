package io.tedd.cmp.hig.components.action

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigIcon
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.higTouchTarget
import io.tedd.cmp.hig.components.presentation.HigMenu
import io.tedd.cmp.hig.components.presentation.higMenuTrigger
import io.tedd.cmp.hig.components.foundation.rememberHigAnchor
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.icons.SymbolWeight
import io.tedd.cmp.hig.tokens.type.HigTextStyle

/**
 * 팝업 버튼(A5): 현재 값(액센트 semibold)과 위/아래 셰브론. 열면 선택 항목에 리딩 체크(iOS 26.5 실측: 캡슐 강조 없음).
 * 네이티브: `Picker(selection:).pickerStyle(.menu)`.
 */
@Composable
fun <T> HigPopUpButton(
    selected: T,
    options: List<T>,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    val anchor = rememberHigAnchor()
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val c = HigTheme.colors
    val color = if (enabled) c.accent else c.tertiaryLabel
    Row(
        modifier.higMenuTrigger(anchor, enabled) { expanded = true }
            .clickable(source, indication = null, enabled = enabled, role = Role.DropdownList) { expanded = true }
            .higTouchTarget()
            .alpha(if (pressed) 0.2f else 1f),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HigText(label(selected), style = HigTextStyle.Body, emphasized = true, color = color, maxLines = 1)
        HigIcon(HigIcons.ChevronUpDown, null, size = 16.dp, tint = color, weight = SymbolWeight.Semibold)
    }
    HigMenu(expanded, { expanded = false }, anchor) {
        options.forEach { o ->
            val on = o == selected
            item(label(o), checked = on) { onSelect(o) }
        }
    }
}
