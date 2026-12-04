package io.tedd.cmp.hig.components.list

import io.tedd.cmp.hig.components.foundation.higDebounceClickable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigIcon
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.higTouchTarget
import io.tedd.cmp.hig.components.foundation.rememberLazyPressProgress
import io.tedd.cmp.hig.components.selection.HigToggle
import io.tedd.cmp.hig.icons.HigGlyph
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.icons.SymbolWeight
import io.tedd.cmp.hig.tokens.motion.HigDurations
import io.tedd.cmp.hig.tokens.shape.ContinuousRoundedShape
import io.tedd.cmp.hig.tokens.type.HigTextStyle
import io.tedd.cmp.hig.components.foundation.higDimClickable

/** 행 트레일링 요소. [Checkmark] 는 `selected` 일 때만 보이고(단일 선택), [Toggle] 은 행 자체 클릭이 없다. */
@Immutable
sealed interface RowAccessory {
    data object None : RowAccessory
    data object Chevron : RowAccessory
    data object Checkmark : RowAccessory
    data object Info : RowAccessory
    data class Value(val text: String, val chevron: Boolean = true) : RowAccessory
    data class Toggle(val checked: Boolean, val onChange: (Boolean) -> Unit) : RowAccessory

    /** 펼침 그룹 머리 행의 셰브론: 오른쪽(닫힘) -> 아래(열림) 90도 회전. */
    data class Disclosure(val expanded: Boolean) : RowAccessory
}

private const val DisabledRowAlpha = 0.3f
private const val HighlightFadeMs = 250

/** 접근성 큰 글자 단계(AX1=28pt) 부터 제목·값을 세로로 쌓는다. */
private const val StackBodyPt = 28

private val SidebarSelectionShape = ContinuousRoundedShape(10.dp)

/**
 * 목록 행(iOS `UIListContentConfiguration` 셀). 최소 높이 52, 텍스트 리딩 인셋 16.
 * 눌림은 행 전체가 `systemGray4`(UIKit 목록 셀 실측 #D1D1D6)로 칠해지고(카드 모서리에 맞춰 클립) 손을 떼면 페이드 아웃한다.
 * 행 하나가 병합된 시맨틱이며 [onClick] 이 있으면 버튼(Checkmark 면 라디오), 토글 행은 내장 토글이 시맨틱을 낸다.
 * 접근성 큰 글자(AX1 이상)에서는 제목과 값을 세로로 쌓는다.
 */
@Composable
fun HigRowScope.HigListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: (@Composable () -> Unit)? = null,
    accessory: RowAccessory = RowAccessory.None,
    onClick: (() -> Unit)? = null,
    onInfoClick: (() -> Unit)? = null,
    selected: Boolean = false,
    enabled: Boolean = true,
    stateDescription: String? = null,
) {
    val colors = HigTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val highlight by rememberLazyPressProgress(if (pressed) 1f else 0f, if (pressed) snap() else tween(HighlightFadeMs))
    val sidebarSelected = selected && style == HigListStyle.Sidebar
    val semantic = when {
        onClick != null && accessory is RowAccessory.Checkmark ->
            Modifier.selectable(selected = selected, enabled = enabled, role = Role.RadioButton, interactionSource = interaction, indication = null) { onClick() }
        onClick != null && accessory is RowAccessory.Disclosure ->
            Modifier.clickable(interaction, indication = null, enabled = enabled, role = Role.Button) { onClick() }
        onClick != null && accessory !is RowAccessory.Toggle ->
            Modifier.higDebounceClickable(interaction, indication = null, enabled = enabled, role = Role.Button) { onClick() }
        accessory is RowAccessory.Toggle -> Modifier.semantics(mergeDescendants = true) {
            role = Role.Switch
            toggleableState = ToggleableState(accessory.checked)
            onClick { accessory.onChange(!accessory.checked); true }
        }
        else -> Modifier.semantics(mergeDescendants = true) {}
    }.semantics {
        if (!enabled) disabled()
        if (stateDescription != null) this.stateDescription = stateDescription
    }
    val inset = separatorStartInset(icon != null)
    val endInset = separatorEndInset(style)
    val separator = showsSeparator(style, position)
    val sepColor = colors.separator
    val hlColor = colors.systemGray4
    val highlightShape = if (sidebarSelected) SidebarSelectionShape else shape
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val stacked = HigTheme.accessibility.contentSize.bodyPt >= StackBodyPt
    val isInfo = accessory is RowAccessory.Info

    Row(
        modifier.fillMaxWidth().drawBehind {
            val a = if (sidebarSelected) 1f else highlight
            if (a > 0f) drawOutline(highlightShape.createOutline(size, layoutDirection, this), hlColor, alpha = a)
            if (separator) {
                val h = SeparatorThickness.toPx()
                val i = inset.toPx()
                val e = endInset.toPx()
                val x0 = if (rtl) e else i
                val x1 = if (rtl) size.width - i else size.width - e
                drawLine(sepColor, Offset(x0, size.height - h / 2), Offset(x1, size.height - h / 2), h)
            }
        },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).then(semantic).heightIn(min = RowMinHeight)
                .padding(start = if (icon != null) RowIconInset else RowTextInset, end = if (isInfo) 0.dp else RowTextInset)
                .graphicsLayer { alpha = if (enabled) 1f else DisabledRowAlpha },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) {
                Box(Modifier.size(RowIconSize), contentAlignment = Alignment.Center) { icon() }
                Spacer(Modifier.width(RowIconGap))
            }
            val value = (accessory as? RowAccessory.Value)?.text
            if (stacked && value != null) {
                Column(Modifier.weight(1f).padding(vertical = 11.dp)) {
                    RowTexts(title, subtitle)
                    HigText(value, color = colors.secondaryLabel)
                }
            } else {
                Column(Modifier.weight(1f).padding(vertical = 11.dp)) { RowTexts(title, subtitle) }
                if (value != null) HigText(value, Modifier.padding(start = 8.dp), color = colors.secondaryLabel, maxLines = 1)
            }
            Trailing(accessory, selected, enabled)
        }
        if (isInfo) {
            Box(
                Modifier.higDimClickable(enabled = onInfoClick != null, debounce = true) { onInfoClick?.invoke() }.higTouchTarget(),
                contentAlignment = Alignment.Center,
            ) { HigIcon(HigIcons.Info, "Info", tint = colors.accent, size = 22.dp) }
            Spacer(Modifier.width(8.dp))
        }
    }
}

@Composable
private fun RowTexts(title: String, subtitle: String?) {
    HigText(title)
    if (subtitle != null) HigText(subtitle, style = HigTextStyle.Subheadline, color = HigTheme.colors.secondaryLabel)
}

@Composable
private fun Trailing(accessory: RowAccessory, selected: Boolean, enabled: Boolean) {
    val colors = HigTheme.colors
    when (accessory) {
        RowAccessory.None, RowAccessory.Info -> Unit
        RowAccessory.Chevron -> RowChevron(false)
        is RowAccessory.Value -> if (accessory.chevron) RowChevron(false)
        RowAccessory.Checkmark -> if (selected) HigIcon(
            HigIcons.Checkmark, null, Modifier.padding(start = 8.dp).width(16.dp).wrapContentWidth(unbounded = true),
            size = 20.dp, tint = colors.accent, weight = SymbolWeight.Semibold,
        )
        is RowAccessory.Toggle -> {
            val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
            HigToggle(
                accessory.checked, accessory.onChange,
                Modifier.padding(start = 8.dp).offset(if (rtl) (-2).dp else 2.dp).clearAndSetSemantics {}, enabled = enabled,
            )
        }
        is RowAccessory.Disclosure -> RowChevron(accessory.expanded)
    }
}

@Composable
private fun RowChevron(expanded: Boolean) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val spec = if (HigTheme.motion.reduceMotion) snap<Float>() else tween(HigDurations.Default, easing = HigDurations.DefaultEasing)
    val turn by animateFloatAsState(if (expanded) 1f else 0f, spec, label = "disclosureRotate")
    HigIcon(
        HigIcons.ChevronForward, null,
        Modifier.padding(start = 8.dp).width(7.dp).wrapContentWidth(unbounded = true)
            .graphicsLayer { rotationZ = 90f * turn * (if (rtl) -1f else 1f) },
        size = 20.dp, tint = HigTheme.colors.tertiaryLabel, weight = SymbolWeight.Semibold,
    )
}

/** 행 아이콘 타일(설정 앱 스타일): [background] 색 29pt 둥근 사각형 위 흰 글리프. */
@Composable
fun HigRowIcon(icon: ImageVector, background: Color, modifier: Modifier = Modifier) {
    Box(modifier.size(RowIconSize).background(background, ContinuousRoundedShape(6.5.dp)), contentAlignment = Alignment.Center) {
        HigIcon(icon, null, size = 17.dp, tint = Color.White)
    }
}

@Composable
fun HigRowIcon(glyph: HigGlyph, background: Color, modifier: Modifier = Modifier) =
    HigRowIcon(glyph.imageVector(SymbolWeight.Medium), background, modifier)
