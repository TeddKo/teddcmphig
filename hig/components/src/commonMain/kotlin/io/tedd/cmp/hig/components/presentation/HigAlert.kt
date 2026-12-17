package io.tedd.cmp.hig.components.presentation

import io.tedd.cmp.hig.components.foundation.higDebounceClickable
import io.tedd.cmp.hig.components.foundation.LocalHigGlassTint
import io.tedd.cmp.hig.components.foundation.HigGlassTint
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import io.tedd.cmp.hig.components.foundation.higElevationShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import io.tedd.cmp.hig.components.foundation.higFadeBleed
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.action.HigButtonRole
import io.tedd.cmp.hig.components.foundation.HigGlassShape
import io.tedd.cmp.hig.components.foundation.HigOverlay
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigContentColor
import io.tedd.cmp.hig.components.foundation.ScrimSpec
import io.tedd.cmp.hig.components.foundation.higTouchTarget
import io.tedd.cmp.hig.tokens.material.HigMaterial
import io.tedd.cmp.hig.tokens.color.HigColors
import io.tedd.cmp.hig.tokens.motion.HigDurations
import io.tedd.cmp.hig.tokens.motion.MotionToken
import io.tedd.cmp.hig.tokens.type.HigTextStyle

@DslMarker
annotation class HigAlertDsl

@HigAlertDsl
class HigAlertScope internal constructor() {
    internal val items = mutableListOf<AlertAction>()

    /** [role] Cancel 은 가로 배치에서 맨 앞, 세로에서 맨 뒤로 정렬되고 뒤로가기/Esc 가 이 행동을 실행한다. 누른 뒤 `onDismissRequest` 가 불린다. */
    fun action(title: String, role: HigButtonRole = HigButtonRole.Normal, enabled: Boolean = true, onClick: () -> Unit = {}) {
        items += AlertAction(title, role, enabled, onClick)
    }
}

/**
 * iOS 26 알림(`.alert`). 폭 320, 반경 34, 리딩 정렬 제목·메시지, 캡슐 버튼(채움 회색, 높이 48, 간격 8). 버튼 2개 = 가로, 1개·3개 = 세로.
 * 스크림 탭으로는 닫히지 않으며 뒤로가기/Esc = Cancel 행동(없으면 [onDismissRequest] 만). 행동은 최대 3개(초과 시 IllegalArgumentException).
 * [glassTint] 는 알림 카드 글래스 면에 적용되고 [textField]·[actions] 를 포함한 하위 트리에 [LocalHigGlassTint] 로 제공된다.
 */
@Composable
fun HigAlert(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    title: String,
    message: String? = null,
    modifier: Modifier = Modifier,
    textField: (@Composable () -> Unit)? = null,
    glassTint: HigGlassTint = HigTheme.glassTint,
    actions: HigAlertScope.() -> Unit,
) = CompositionLocalProvider(LocalHigGlassTint provides glassTint) {
    AlertHost(visible, onDismissRequest, title, message, modifier, textField, actions)
}

/** 틴트 강도 인자가 없는 0.2.x 바이너리 호환 시그니처. */
@Deprecated("glassTint 인자를 받는 HigAlert 를 사용", level = DeprecationLevel.HIDDEN)
@Composable
fun HigAlert(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    title: String,
    message: String? = null,
    modifier: Modifier = Modifier,
    textField: (@Composable () -> Unit)? = null,
    actions: HigAlertScope.() -> Unit,
) = HigAlert(visible, onDismissRequest, title, message, modifier, textField, HigTheme.glassTint, actions)

@Composable
private fun AlertHost(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    title: String,
    message: String?,
    modifier: Modifier,
    textField: (@Composable () -> Unit)?,
    actions: HigAlertScope.() -> Unit,
) {
    val list = HigAlertScope().apply(actions).items
    requireAlertActionCount(list.size)
    val presence = rememberPresence(visible, MotionToken.AlertAppear, MotionToken.AlertAppear)
    val reduce = HigTheme.accessibility.reduceMotion
    val dismiss by rememberUpdatedState(onDismissRequest)
    val onBack = {
        list.firstOrNull { it.role == HigButtonRole.Cancel }?.onClick?.invoke()
        dismiss()
    }
    HigOverlay(presence.registered, onBack, ScrimSpec.Dialog, dismissOnScrimTap = false) {
        val scale = if (visible && !reduce) HigDurations.AlertScaleFrom + (1f - HigDurations.AlertScaleFrom) * presence.progress else 1f
        Box(
            modifier.align(Alignment.Center).windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 16.dp).widthIn(max = AlertMetrics.Width.dp).fillMaxWidth()
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .higFadeBleed { presence.progress }
                .higElevationShadow(40.dp, RoundedCornerShape(AlertMetrics.Radius.dp), Color.Black.copy(alpha = 0.15f), Color.Black.copy(alpha = 0.15f))
                .higPanel(HigGlassShape.Rounded(AlertMetrics.Radius.dp), HigMaterial.GlassPanel)
                .semantics { paneTitle = title; isTraversalGroup = true },
        ) {
            AlertCardContent(title, message, textField, list, AlertMetrics.Width - 2 * AlertMetrics.ButtonInset, HigTextStyle.Subheadline) { a ->
                a.onClick(); dismiss()
            }
        }
    }
}

/** 알림·확인 대화상자 공용 본문: 헤더(제목·메시지) + 버튼 영역. [innerWidth] 는 버튼 영역 폭(가로 배치 가능 여부 판정용). */
@Composable
internal fun AlertCardContent(
    title: String?, message: String?, textField: (@Composable () -> Unit)?,
    actions: List<AlertAction>, innerWidth: Float, messageStyle: HigTextStyle, allowHorizontal: Boolean = true, strongFill: Boolean = true, onAction: (AlertAction) -> Unit,
) {
    val typo = HigTheme.typography
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val widest = remember(actions, typo, density) {
        actions.maxOfOrNull { with(density) { measurer.measure(it.title, typo[HigTextStyle.Body]).size.width.toDp().value } } ?: 0f
    }
    val layout = if (allowHorizontal) alertButtonLayout(actions.size, widest, (innerWidth - AlertMetrics.ButtonGap) / 2) else AlertButtonLayout.Vertical
    val ordered = orderAlertActions(actions, layout)
    Column {
        if (title != null || message != null) {
            Column(
                Modifier.fillMaxWidth().padding(
                    start = AlertMetrics.HeaderInset.dp, end = AlertMetrics.HeaderInset.dp, top = AlertMetrics.HeaderTop.dp,
                    bottom = (if (message != null) AlertMetrics.HeaderBottomWithMessage else AlertMetrics.HeaderBottomTitleOnly).dp,
                ),
                verticalArrangement = Arrangement.spacedBy(AlertMetrics.TitleMessageGap.dp),
            ) {
                if (title != null) HigText(title, style = HigTextStyle.Headline)
                if (message != null) HigText(message, style = messageStyle, color = HigTheme.colors.secondaryLabel)
            }
        }
        if (textField != null) Box(Modifier.padding(horizontal = AlertMetrics.ButtonInset.dp, vertical = 8.dp)) { textField() }
        Box(Modifier.padding(AlertMetrics.ButtonInset.dp)) {
            if (layout == AlertButtonLayout.Horizontal) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(AlertMetrics.ButtonGap.dp)) {
                    ordered.forEach { AlertButton(it, Modifier.weight(1f), strongFill, onAction) }
                }
            } else {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(AlertMetrics.ButtonGap.dp)) {
                    ordered.forEach { AlertButton(it, Modifier.fillMaxWidth(), strongFill, onAction) }
                }
            }
        }
    }
}

/** 실측: 알림 버튼 채움은 라이트에서 알파 0.24 회색(다크는 tertiaryFill), 확인 대화상자는 tertiaryFill(라이트 0.12) 그대로. */
internal fun alertButtonFill(c: HigColors, strong: Boolean): Color = if (c.isDark || !strong) c.tertiaryFill else c.fill.copy(alpha = 0.24f)

@Composable
internal fun AlertButton(action: AlertAction, modifier: Modifier, strong: Boolean, onAction: (AlertAction) -> Unit) {
    val colors = HigTheme.colors
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val content = when {
        !action.enabled -> colors.tertiaryLabel
        action.role == HigButtonRole.Destructive -> colors.systemRed
        else -> colors.label
    }
    Box(
        modifier.height(AlertMetrics.ButtonHeight.dp).clip(RoundedCornerShape(percent = 50)).background(alertButtonFill(colors, strong))
            .higDebounceClickable(source, indication = null, enabled = action.enabled, role = Role.Button) { onAction(action) }
            .semantics { if (!action.enabled) disabled() }
            .higTouchTarget(),
        contentAlignment = Alignment.Center,
    ) {
        CompositionLocalProvider(LocalHigContentColor provides content) {
            HigText(action.title, style = HigTextStyle.Body, maxLines = 1, modifier = Modifier.alpha(if (pressed) 0.6f else 1f).padding(PaddingValues(horizontal = 12.dp)))
        }
    }
}
