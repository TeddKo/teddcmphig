package io.tedd.cmp.hig.components.presentation

import io.tedd.cmp.hig.components.foundation.higDebounceClickable
import io.tedd.cmp.hig.components.foundation.HigTheme
import androidx.compose.runtime.CompositionLocalProvider
import io.tedd.cmp.hig.components.foundation.LocalHigGlassTint
import io.tedd.cmp.hig.components.foundation.HigGlassTint
import io.tedd.cmp.hig.components.foundation.HigAnchor
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.tedd.cmp.hig.components.foundation.higElevationShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import io.tedd.cmp.hig.components.foundation.higFadeBleed
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigGlassShape
import io.tedd.cmp.hig.components.foundation.HigOverlay
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.ScrimSpec
import io.tedd.cmp.hig.components.foundation.higTouchTarget
import io.tedd.cmp.hig.tokens.material.HigMaterial
import io.tedd.cmp.hig.tokens.motion.MotionToken
import io.tedd.cmp.hig.tokens.type.HigTextStyle
import androidx.compose.foundation.layout.BoxWithConstraints
import io.tedd.cmp.hig.components.foundation.higDimClickable
import androidx.compose.ui.draw.clip

private val CardShadow = Color.Black.copy(alpha = 0.15f)

/**
 * iOS 액션 시트(`.confirmationDialog`). [anchor] 가 null 이면 하단 떠 있는 카드 2개(본 카드 298.5 폭 + 아래 별도 Cancel 캡슐), 있으면 앵커 팝오버
 * 카드(폭 240, Cancel 은 그리지 않고 바깥 탭이 취소 — iOS 26 실측). 행동은 세로 캡슐(높이 48, 간격 8), Destructive = systemRed.
 * 스크롤하지 않지만 화면을 넘치면 스크롤을 허용한다. 행동·바깥 탭·뒤로가기/Esc 뒤에 [onDismissRequest] 가 불린다(뒤로가기는 Cancel 행동 실행).
 * [glassTint] 는 대화상자 글래스 면에 적용되고 [actions] 를 포함한 하위 트리에 [LocalHigGlassTint] 로 제공된다.
 */
@Composable
fun HigConfirmationDialog(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    title: String? = null,
    message: String? = null,
    modifier: Modifier = Modifier,
    anchor: HigAnchor? = null,
    glassTint: HigGlassTint = HigTheme.glassTint,
    actions: HigAlertScope.() -> Unit,
) = CompositionLocalProvider(LocalHigGlassTint provides glassTint) {
    ConfirmationHost(visible, onDismissRequest, title, message, modifier, anchor, actions)
}

/** 틴트 강도 인자가 없는 0.2.x 바이너리 호환 시그니처. */
@Deprecated("glassTint 인자를 받는 HigConfirmationDialog 를 사용", level = DeprecationLevel.HIDDEN)
@Composable
fun HigConfirmationDialog(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    title: String? = null,
    message: String? = null,
    modifier: Modifier = Modifier,
    anchor: HigAnchor? = null,
    actions: HigAlertScope.() -> Unit,
) = HigConfirmationDialog(visible, onDismissRequest, title, message, modifier, anchor, HigTheme.glassTint, actions)

@Composable
private fun ConfirmationHost(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    title: String?,
    message: String?,
    modifier: Modifier,
    anchor: HigAnchor?,
    actions: HigAlertScope.() -> Unit,
) {
    val list = HigAlertScope().apply(actions).items
    val (main, cancel) = splitConfirmationActions(list)
    val dismiss by rememberUpdatedState(onDismissRequest)
    val popover = anchor != null
    val presence = rememberPresence(visible, if (popover) MotionToken.PopoverOpen else MotionToken.SheetPresent, if (popover) MotionToken.PopoverClose else MotionToken.SheetDismiss)
    val onAction: (AlertAction) -> Unit = { it.onClick(); dismiss() }
    val onBack = { cancel?.onClick?.invoke(); dismiss() }
    HigOverlay(presence.registered, onBack, scrim = if (popover) null else ScrimSpec.Dialog, dismissOnScrimTap = true) {
        val p = presence.progress
        if (popover) {
            PopoverPositioner(anchor?.placedBounds, PopoverEdge.Top) {
                PopoverCard(modifier.widthIn(max = AlertMetrics.ConfirmationWidth.dp).fillMaxWidth(), p, PopoverEdge.Top) {
                    Box(Modifier.semantics { title?.let { paneTitle = it } }) {
                        AlertCardContent(title, message, null, main, AlertMetrics.ConfirmationWidth - 2 * AlertMetrics.ButtonInset, HigTextStyle.Subheadline, allowHorizontal = false, strongFill = false, onAction = onAction)
                    }
                }
            }
        } else {
            BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
                val scroll = rememberScrollState()
                val maxH = maxHeight
                Column(
                    modifier.align(Alignment.BottomCenter).padding(horizontal = 8.dp).padding(bottom = AlertMetrics.ConfirmationSheetMargin.dp)
                        .widthIn(max = AlertMetrics.ConfirmationSheetWidth.dp).fillMaxWidth()
                        .graphicsLayer { translationY = (1f - p) * 60.dp.toPx() }
                        .higFadeBleed { p }
                        .semantics { title?.let { paneTitle = it }; isTraversalGroup = true },
                    verticalArrangement = Arrangement.spacedBy(AlertMetrics.ConfirmationSheetMargin.dp),
                ) {
                    val cardShape = RoundedCornerShape(AlertMetrics.Radius.dp + 2.dp)
                    Box(
                        Modifier.fillMaxWidth().heightIn(max = maxH - 80.dp)
                            .higElevationShadow(40.dp, cardShape, CardShadow, CardShadow)
                            .higPanel(HigGlassShape.Rounded(AlertMetrics.Radius.dp + 2.dp), HigMaterial.GlassDialog)
                            .verticalScroll(scroll),
                    ) {
                        AlertCardContent(title, message, null, main, AlertMetrics.ConfirmationSheetWidth - 2 * AlertMetrics.ButtonInset, HigTextStyle.Subheadline, allowHorizontal = false, strongFill = false, onAction = onAction)
                    }
                    if (cancel != null) CancelPill(cancel, onAction)
                }
            }
        }
    }
}

@Composable
private fun CancelPill(cancel: AlertAction, onAction: (AlertAction) -> Unit) {
    Box(
        Modifier.fillMaxWidth().height(AlertMetrics.ButtonHeight.dp)
            .higElevationShadow(40.dp, RoundedCornerShape(percent = 50), CardShadow, CardShadow)
            .higPanel(HigGlassShape.Capsule, HigMaterial.GlassDialog)
            .clip(RoundedCornerShape(percent = 50))
            .higDebounceClickable(role = Role.Button) { onAction(cancel) }
            .higTouchTarget(),
        contentAlignment = Alignment.Center,
    ) { HigText(cancel.title, style = HigTextStyle.Headline, maxLines = 1) }
}
