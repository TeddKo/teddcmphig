package io.tedd.cmp.hig.components.list

import androidx.compose.animation.core.animate
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import io.tedd.cmp.hig.components.foundation.HigSurface
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.action.HigButtonRole
import io.tedd.cmp.hig.components.foundation.HigIcon
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.tokens.haptics.HigImpact
import io.tedd.cmp.hig.tokens.motion.MotionToken
import io.tedd.cmp.hig.tokens.type.HigTextStyle
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import io.tedd.cmp.hig.components.foundation.higDimClickable

@Immutable
data class SwipeAction(
    val label: String,
    val icon: ImageVector?,
    val tint: Color,
    val role: HigButtonRole = HigButtonRole.Normal,
    val onClick: () -> Unit,
)

/** 행 스와이프 액션 묶음(iOS `.swipeActions`). 목록에서는 `row(swipeActions = ...)` 로 쓴다. 첫 액션이 가장 바깥쪽이며 전체 스와이프로 실행된다. */
@Immutable
class HigSwipeActions(
    val leading: List<SwipeAction> = emptyList(),
    val trailing: List<SwipeAction> = emptyList(),
    val allowsFullSwipe: Boolean = true,
)

/** 같은 목록 안에서 한 번에 한 행만 열려 있게 하는 조정자. 스크롤이 시작되면 [HigList] 가 모두 닫는다. */
@Stable
class SwipeCoordinator {
    private var open: (() -> Unit)? = null
    private var openBounds: (() -> Rect?)? = null

    internal fun opened(close: () -> Unit, bounds: () -> Rect? = { null }) {
        val prev = open
        open = close
        openBounds = bounds
        if (prev != null && prev !== close) prev()
    }

    internal fun released(close: () -> Unit) {
        if (open === close) { open = null; openBounds = null }
    }

    fun closeAll() {
        val prev = open
        open = null
        openBounds = null
        prev?.invoke()
    }

    /** 열린 행이 있고 루트 좌표 [position] 이 그 행 밖이면 모두 닫고 true(호출자가 터치를 소비). 행 안쪽 터치는 행이 직접 처리한다. */
    internal fun dismissOutside(position: Offset): Boolean {
        if (open == null) return false
        val b = openBounds?.invoke()
        if (b != null && b.contains(position)) return false
        closeAll()
        return true
    }

    /** [except] 가 아닌 열린 행만 닫는다. */
    internal fun closeOthers(except: () -> Unit) {
        if (open !== except) closeAll()
    }
}

val LocalSwipeCoordinator = staticCompositionLocalOf<SwipeCoordinator?> { null }

/**
 * [content] 를 좌우로 끌어 [actions] 를 드러낸다. iOS 목록 셀처럼 카드 면([surface], [shape])은 제자리에서 폭만 줄고(가장자리 고정, 반대쪽 모서리가 둥글게 따라옴, 면 색 유지) 내용은 `offset {}` 레이아웃으로 밀려난다(글래스 기록 호환). 놓으면 열림 정지 또는 닫힘,
 * 행 폭의 1/3 넘게 끌거나 빠르게 던지면 전체 스와이프(첫 액션 실행). 열림 폭 밖은 [HigSwipeActions.allowsFullSwipe] 가 false 일 때 고무줄 저항.
 * [initiallyOpen] 은 해당 쪽을 연 채로 시작한다(상태 복원·스냅샷용). [revealedShape] 는 열린 동안의 면 모양(드러난 쪽 모서리가 둥글게). [edgeInset] 은 카드 좌우 마진: 액션 알약은 카드의 원래 범위 안에 놓인다.
 * 접근성: 스와이프가 유일한 경로가 되지 않도록 모든 액션을 `customActions` 로도 노출한다. RTL 에서는 리딩/트레일링 방향이 반전된다.
 */
@Composable
fun HigSwipeActionsBox(
    actions: HigSwipeActions?,
    modifier: Modifier = Modifier,
    initiallyOpen: SwipeEdge? = null,
    edgeInset: Dp = 0.dp,
    shape: Shape = RectangleShape,
    revealedShape: ((revealOnRight: Boolean) -> Shape)? = null,
    surface: Color = Color.Unspecified,
    content: @Composable () -> Unit,
) {
    if (actions == null || (actions.leading.isEmpty() && actions.trailing.isEmpty())) {
        Box(modifier.padding(horizontal = edgeInset)) { CardSurface(surface, shape, Modifier.fillMaxWidth(), content) }
        return
    }
    val density = LocalDensity.current.density
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val haptics = HigTheme.haptics
    val motion = HigTheme.motion
    val coordinator = LocalSwipeCoordinator.current
    val scope = rememberCoroutineScope()
    val current by rememberUpdatedState(actions)
    var x by remember { mutableFloatStateOf(0f) }
    var width by remember { mutableFloatStateOf(0f) }
    val anim = remember { arrayOfNulls<Job>(1) }
    val rowBounds = remember { arrayOfNulls<Rect>(1) }

    fun actionsFor(edge: SwipeEdge) = if (edge == SwipeEdge.Leading) current.leading else current.trailing
    fun edgeOf(v: Float) = swipeEdgeFor(if (v < 0f) -1 else 1, rtl)
    fun openWidthPx(edge: SwipeEdge) = swipeActionsWidth(actionsFor(edge).size) * density

    fun settleTo(target: Float, after: () -> Unit = {}) {
        anim[0]?.cancel()
        anim[0] = scope.launch {
            animate(x, target, animationSpec = motion.spec<Float>(MotionToken.SwipeActions)) { v, _ -> x = v }
            after()
        }
    }

    val close: () -> Unit = remember { { settleTo(0f) } }
    LaunchedEffect(initiallyOpen) {
        if (initiallyOpen != null) {
            val onRight = (initiallyOpen == SwipeEdge.Trailing) != rtl
            x = (if (onRight) -1f else 1f) * openWidthPx(initiallyOpen)
            coordinator?.opened(close) { rowBounds[0] }
        }
    }
    DisposableEffect(coordinator) { onDispose { coordinator?.released(close) } }

    fun commitFull(edge: SwipeEdge) {
        val first = actionsFor(edge).firstOrNull() ?: return settleTo(0f)
        val dir = if (x < 0f) -1f else 1f
        settleTo(dir * width) { first.onClick(); settleTo(0f) }
    }

    fun release(velocityPx: Float) {
        val dir = if (x < 0f) -1f else 1f
        val edge = edgeOf(x)
        val open = openWidthPx(edge)
        val settle = swipeSettle(
            abs(x) / density, velocityPx * dir / density, open / density, width / density, current.allowsFullSwipe,
        )
        when (settle) {
            SwipeSettle.Closed -> { coordinator?.released(close); settleTo(0f) }
            SwipeSettle.Open -> { coordinator?.opened(close) { rowBounds[0] }; settleTo(dir * open) }
            SwipeSettle.Full -> { coordinator?.released(close); commitFull(edge) }
        }
    }

    val customActions = remember(actions) {
        (actions.leading + actions.trailing).map { a -> CustomAccessibilityAction(a.label) { a.onClick(); true } }
    }

    Box(modifier.clipToBounds().onSizeChanged { width = it.width.toFloat() }.onGloballyPositioned { rowBounds[0] = it.boundsInRoot() }) {
        Box(
            Modifier
                .semantics { this.customActions = customActions }
                .pointerInput(rtl, density) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        anim[0]?.cancel()
                        coordinator?.closeOthers(close)
                        val tracker = VelocityTracker()
                        tracker.addPosition(down.uptimeMillis, down.position)
                        val start = x
                        if (start != 0f) down.consume()
                        var sum = 0f
                        val slop = awaitHorizontalTouchSlopOrCancellation(down.id) { c, over -> c.consume(); sum += over }
                        if (slop == null) {
                            if (start != 0f) settleTo(0f)
                            return@awaitEachGesture
                        }
                        tracker.addPosition(slop.uptimeMillis, slop.position)
                        var prevMag = abs(x) / density
                        horizontalDrag(slop.id) { change ->
                            sum += change.positionChange().x
                            tracker.addPosition(change.uptimeMillis, change.position)
                            change.consume()
                            val raw = start + sum
                            val edge = edgeOf(raw)
                            val dir = if (raw < 0f) -1f else 1f
                            val shown = swipeOffset(abs(raw), openWidthPx(edge), width, current.allowsFullSwipe && actionsFor(edge).isNotEmpty())
                            x = dir * shown
                            val mag = shown / density
                            if (current.allowsFullSwipe && crossedFullThreshold(prevMag, mag, width / density)) haptics.impact(HigImpact.Medium)
                            prevMag = mag
                        }
                        release(tracker.calculateVelocity().x)
                    }
                },
        ) {
            Box(
                Modifier.padding(horizontal = edgeInset).layout { m, c ->
                    val w = (c.maxWidth - abs(x).roundToInt()).coerceAtLeast(0)
                    val p = m.measure(Constraints(w, w, 0, c.maxHeight))
                    layout(c.maxWidth, p.height) { p.place(if (x > 0f) x.roundToInt() else 0, 0) }
                },
            ) {
                CardSurface(
                    surface,
                    if (x != 0f && revealedShape != null) revealedShape((edgeOf(x) == SwipeEdge.Trailing) != rtl) else shape,
                    Modifier.fillMaxWidth(),
                ) {
                    Box(Modifier.fillMaxWidth().clipToBounds()) {
                        Box(
                            Modifier.layout { m, c ->
                                val full = c.maxWidth + abs(x).roundToInt()
                                val p = m.measure(Constraints(full, full, 0, c.maxHeight))
                                layout(c.maxWidth, p.height) { p.place(0, 0) }
                            }.offset { IntOffset(if (x < 0f) x.roundToInt() else 0, 0) },
                        ) {
                            content()
                        }
                    }
                }
            }
        }
        if (x != 0f) ActionsLayer(actionsFor(edgeOf(x)), edgeOf(x), rtl, abs(x) / density, edgeInset, close)
    }
}

/** 카드 면: [surface] 가 지정되면 [HigSurface] 로 칠해 안쪽 컨트롤이 실제 면 색을 백드롭으로 쓰게 한다. */
@Composable
private fun CardSurface(surface: Color, shape: Shape, modifier: Modifier, content: @Composable () -> Unit) {
    if (surface == Color.Unspecified) Box(modifier) { content() } else HigSurface(surface, modifier, shape, content)
}

/** 드러난 쪽에 놓이는 알약 액션들. 알약은 항상 고정 폭이라 라벨이 줄지 않고 가장자리에서 드러나며, 열림 폭을 넘으면 첫(바깥쪽) 알약만 늘어난다. */
@Composable
private fun BoxScope.ActionsLayer(
    actions: List<SwipeAction>, edge: SwipeEdge, rtl: Boolean, revealed: Float, edgeInset: Dp, close: () -> Unit,
) {
    val onRight = (edge == SwipeEdge.Trailing) != rtl
    val visual = if (onRight) actions.reversed() else actions
    val n = actions.size
    val open = swipeActionsWidth(n)
    val extra = (revealed - open).coerceAtLeast(0f)
    val inner = SWIPE_INNER_GAP.dp
    val outer = SWIPE_OUTER_MARGIN.dp
    Box(Modifier.matchParentSize().padding(horizontal = edgeInset)) {
        Box(Modifier.align(if (onRight) Alignment.CenterEnd else Alignment.CenterStart).width(revealed.dp).fillMaxHeight().clipToBounds()) {
            Row(
                Modifier.align(if (onRight) Alignment.CenterEnd else Alignment.CenterStart)
                    .requiredWidth(maxOf(revealed, open).dp).fillMaxHeight()
                    .padding(start = if (onRight) inner else outer, end = if (onRight) outer else inner),
                horizontalArrangement = Arrangement.spacedBy(SWIPE_ACTION_GAP.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (a in visual) {
                    val first = if (onRight) a === visual.last() else a === visual.first()
                    val w = SWIPE_ACTION_WIDTH + if (first) extra else 0f
                    Box(
                        Modifier.width(w.dp).height(SWIPE_ACTION_HEIGHT.dp)
                            .higDimClickable(debounce = true) { a.onClick(); close() }.background(a.tint, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) { ActionContent(a) }
                }
            }
        }
    }
}

@Composable
private fun ActionContent(a: SwipeAction) {
    if (a.icon != null) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            HigIcon(a.icon, null, size = 18.dp, tint = Color.White)
            HigText(a.label, style = HigTextStyle.Caption1, emphasized = true, color = Color.White, maxLines = 1)
        }
    } else {
        HigText(a.label, color = Color.White, maxLines = 1)
    }
}
