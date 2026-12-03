package io.tedd.cmp.hig.components.presentation

import io.tedd.cmp.hig.components.foundation.rememberHigAnchor
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.platform.LocalWindowInfo
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigOverlay
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.tokens.haptics.HigImpact
import io.tedd.cmp.hig.tokens.motion.MotionToken
import kotlin.math.roundToInt

private const val ContextHoldMillis = 500L
private const val LiftScale = 1.12f
private val LiftEdgeMargin = 16.dp
private val PanelGap = 16.dp
private const val ScrimLight = 0.18f

/** 실측(iOS 26.5): 딤이 시작된 뒤 패널이 나타나기까지 지연(딤 시작 3.375s·패널 첫 표시 3.422s). */
private const val PanelOpenDelayMillis = 40L
private val PanelGrowStart = MenuGrowStart(0.6f, 0.45f, 0f, 0.3f)

/**
 * 컨텍스트 메뉴(P2). 터치: [ContextHoldMillis] 길게 누름 -> impact 햅틱 -> 대상(또는 [preview])을 [LiftScale] 배로 확대해 띄우고
 * 아래 콘텐츠를 어둡게 한 뒤 그 아래 [HigMenu] 패널을 미리보기 밑에서 자라게 연다(iOS 26.5 실측). 띄운 사본이 보이는 동안 원본은 그리지 않음.
 * 사본은 이 수정자 뒤쪽 그리기만 담으므로 배경 수정자는 이 수정자보다 뒤에 둘 것(앞에 두면 배경은 사본에 실리지 않고 원본 자리에 남음). 누른 채 끌어 항목 위에서 떼면 선택.
 * 데스크톱/웹 마우스: 보조 버튼(우클릭)으로 포인터 위치에 즉시 열린다(미리보기 없음).
 * 접근성: [actionLabel] 사용자 지정 동작으로도 열 수 있다. 아래 콘텐츠 블러는 엔진에 블러 스타일이 없어 어둡게만 한다.
 */
fun Modifier.higContextMenu(
    enabled: Boolean = true,
    preview: (@Composable () -> Unit)? = null,
    actionLabel: String = "Show Menu",
    menu: HigMenuScope.() -> Unit,
): Modifier = higContextMenuImpl(enabled, preview, actionLabel, initialOpen = false, menu)

/** [initialOpen] 면 첫 구성부터 열린 상태(애니메이션 없음)로 시작한다. 스냅샷 시험용. */
internal fun Modifier.higContextMenuImpl(
    enabled: Boolean,
    preview: (@Composable () -> Unit)?,
    actionLabel: String,
    initialOpen: Boolean,
    menu: HigMenuScope.() -> Unit,
): Modifier = composed {
    // ponytail: composed 는 노드 최적화가 없다. 문맥 의존(LocalOverlayHost·햅틱)이 있어 Node 로 바꾸려면 CompositionLocalConsumerModifierNode 필요
    val anchor = rememberHigAnchor()
    val layer = rememberGraphicsLayer()
    val haptics = HigTheme.haptics
    val motion = HigTheme.motion
    val colors = HigTheme.colors
    val progress = remember { Animatable(if (initialOpen) 1f else 0f) }
    val panel = remember { Animatable(if (initialOpen) 1f else 0f) }
    var open by remember { mutableStateOf(initialOpen) }
    var pointerMode by remember { mutableStateOf(false) }
    var registered by remember { mutableStateOf(initialOpen) }
    var target by remember { mutableStateOf(Rect.Zero) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val density = LocalDensity.current
    val marginPx = with(density) { 8.dp.toPx() }
    val windowWidth = LocalWindowInfo.current.containerSize.width.toFloat()
    var liftDx by remember { mutableStateOf(0f) }

    fun show(at: Offset?) {
        pointerMode = at != null
        val grow = target.width * (LiftScale - 1f) / 2f
        val edge = with(density) { LiftEdgeMargin.toPx() }
        liftDx = (edge - (target.left - grow)).coerceAtLeast(0f) - ((target.right + grow) - (windowWidth - edge)).coerceAtLeast(0f)
        val gv = target.height * (LiftScale - 1f) / 2f
        anchor.bounds = if (at != null) Rect(at, at) else Rect(target.left - grow + liftDx, target.top - gv, target.right + grow + liftDx, target.bottom + gv)
        open = true
    }

    LaunchedEffect(open) {
        if (open) {
            registered = true
            coroutineScope {
                launch { progress.animateTo(1f, motion.spec(MotionToken.MenuOpen)) }
                launch { delay(PanelOpenDelayMillis); panel.animateTo(1f, motion.spec(MotionToken.MenuOpen)) }
            }
        } else if (registered) {
            coroutineScope {
                launch { progress.animateTo(0f, motion.spec(MotionToken.MenuClose)) }
                launch { panel.animateTo(0f, motion.spec(MotionToken.MenuPanelClose)) }
            }
            registered = false
        }
    }
    val scrimAlpha = if (colors.isDark) 0.40f else ScrimLight
    HigOverlay(visible = registered, onDismissRequest = { open = false }, scrim = null) {
        Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInWindow() }) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = scrimAlpha * progress.value.coerceIn(0f, 1f))))
            if (!pointerMode) {
                val rel = target.topLeft - origin
                Box(
                    Modifier.offset { IntOffset(rel.x.roundToInt(), rel.y.roundToInt()) }
                        .graphicsLayer {
                            val s = 1f + (LiftScale - 1f) * progress.value
                            scaleX = s; scaleY = s
                            translationX = liftDx * progress.value
                        }
                        .then(
                            if (preview == null) Modifier.requiredSize(with(density) { target.width.toDp() }, with(density) { target.height.toDp() })
                                .drawWithContent { drawLayer(layer) }
                            else Modifier,
                        ),
                ) { preview?.invoke() }
            }
            MenuSurface(
                anchor, { panel.value }, Modifier, grow = !pointerMode, marginPx, { open = false }, menu,
                growStart = PanelGrowStart,
            ) { rel, full, window, rtl ->
                if (pointerMode) menuPlacement(rel, full, window, marginPx, rtl)
                else contextMenuPlacement(rel, full, window, marginPx, gap = with(density) { PanelGap.toPx() })
            }
        }
    }

    Modifier
        .onGloballyPositioned { target = it.boundsInWindow() }
        .drawWithContent {
            layer.record { this@drawWithContent.drawContent() }
            if (pointerMode || !registered) drawLayer(layer)
        }
        .semantics { if (enabled) customActions = listOf(CustomAccessibilityAction(actionLabel) { show(null); true }) }
        .then(
            if (!enabled) Modifier else Modifier
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val e = awaitPointerEvent(PointerEventPass.Initial)
                            if (e.type == PointerEventType.Press && e.buttons.isSecondaryPressed) {
                                show(target.topLeft + e.changes.first().position)
                                e.changes.forEach { it.consume() }
                            }
                        }
                    }
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        if (down.type != PointerType.Mouse) {
                            menuPressDrag(
                                anchor, down.id, down.position, ContextHoldMillis, opened = false,
                                toWindow = { target.topLeft + it },
                                open = { haptics.impact(HigImpact.Medium); show(null) },
                            )
                        }
                    }
                },
        )
}
