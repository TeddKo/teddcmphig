package io.tedd.cmp.hig.components.presentation

import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import io.tedd.cmp.hig.components.foundation.higDebounceClickable
import io.tedd.cmp.hig.components.foundation.HigAnchor
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import io.tedd.cmp.hig.components.foundation.higFadeBleed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import io.tedd.cmp.hig.components.action.HigButtonRole
import io.tedd.cmp.hig.components.foundation.HigIcon
import io.tedd.cmp.hig.components.foundation.HigOverlay
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigContentColor
import io.tedd.cmp.hig.components.foundation.higGlass
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.icons.SymbolWeight
import io.tedd.cmp.hig.tokens.material.HigMaterial
import io.tedd.cmp.hig.tokens.motion.MotionToken
import io.tedd.cmp.hig.tokens.type.HigTextStyle
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * iOS 26.5 `UIMenu` 시뮬레이터 실측(goldens/reports/menu.md, pt==dp): 패널 폭 250, 반경 ~32(원호 적합), 행 피치 42, 상하 여백 10,
 * 섹션 제목 행 40(인셋 28.6), 인라인 섹션 간격 21(구분선 좌우 24), 텍스트 시작: 체크만 44 / 아이콘 있으면 64.7.
 */
internal object MenuMetrics {
    val PanelMinWidth = 250.dp
    val PanelMaxWidth = 340.dp
    val Radius = 32.dp
    val RowHeight = 42.dp
    val SectionTitleHeight = 40.dp
    val SectionGap = 21.dp
    val PanelPaddingV = 10.dp
    val PanelPaddingH = 10.dp
    val SeparatorInset = 14.dp
    val TitleInset = 18.6.dp
    val RowEnd = 14.dp
    val Margin = 8.dp
    const val HoldMillis = 350L
}

/**
 * 모프 모서리 반경: 크기 반(캡슐·원)에서 [MenuMetrics.Radius] 로, 실측(iOS 26.5, 풀다운 열림) 시작 후 0.15s 지연 뒤 약 0.17s 동안 감소.
 * 닫힘 구간은 미측정이라 빠른 복귀([MorphRadiusCloseMillis])로 둔 추정값.
 */
private const val MorphRadiusDelayMillis = 150
private const val MorphRadiusMillis = 170
private const val MorphRadiusCloseMillis = 120

/** 내용이 보이기 시작하는 폭 진행도. 실측 내용은 패널이 거의 다 자란 시점(시작 후 0.12s~0.21s)에 선명해지며, 값은 이를 폭 스프링에 맞춘 추정. */
private const val ContentFadeFrom = 0.6f

/**
 * 컨텍스트 메뉴 패널 성장 시작값(전체 크기 대비 폭·높이 비율)과 패널·내용이 나타나는 진행도 구간. 실측(iOS 26.5 롱프레스 컨텍스트 메뉴)은
 * 미리보기 아래 변 밑에서 폭 약 0.6·높이 약 0.45 로 시작해 가로 중심 유지·위 변 기준 성장, 내용은 첫 40ms 안에 선명해지는 거동.
 */
internal class MenuGrowStart(val width: Float, val height: Float, val fadeFrom: Float, val fadeTo: Float)

/** 행 앞쪽 슬롯: 패널 가장자리 기준 아이콘 32/체크 22 에서 시작해 텍스트가 64.7/44 에서 시작한다. */
internal enum class LeadingKind(val start: Float, val slot: Float) {
    None(18.6f, 0f), Check(12f, 22f), Icon(22f, 32.7f);

    /** 패널 안쪽 여백(10) 을 뺀 행 내부 시작 여백. */
    val startInRow get() = (start - 10f).coerceAtLeast(0f).dp
}

/**
 * 눌러 끌기 제스처: 트리거를 [HigAnchor] 경계로 기록하고, 누른 채 슬롭 이상 움직이거나 [MenuMetrics.HoldMillis] 이상 누르면
 * [onOpen] 을 부른 뒤 손가락 위치를 메뉴에 전달한다(항목 위에서 떼면 선택). 단순 탭은 건드리지 않으므로 탭 열기는 호출부 `clickable` 몫.
 */
fun Modifier.higMenuTrigger(anchor: HigAnchor, enabled: Boolean = true, onOpen: () -> Unit): Modifier =
    this.then(anchor.modifier).then(
        if (!enabled) Modifier else Modifier.pointerInput(anchor) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                menuPressDrag(anchor, down.id, down.position, MenuMetrics.HoldMillis, opened = false, toWindow = { anchor.bounds.topLeft + it }, open = onOpen)
            }
        },
    )

/**
 * 눌러 끌기 공통부. 열기 전에는 탭(뗌)이면 아무것도 안 하고, 슬롭 초과·[holdMillis] 경과 시 [open]. 열린 뒤에는
 * 포인터를 [HigAnchor.drag] 로 보고, 시작점에서 슬롭 넘게 움직인 뒤 뗀 위치만 [HigAnchor.dragEnd] 로 남긴다(눌러 연 뒤 제자리에서 뗀 경우는 선택 아님).
 */
internal suspend fun AwaitPointerEventScope.menuPressDrag(
    anchor: HigAnchor,
    id: PointerId,
    start: Offset,
    holdMillis: Long,
    opened: Boolean,
    toWindow: (Offset) -> Offset,
    open: () -> Unit,
) {
    var last = start
    if (!opened) {
        val slop = viewConfiguration.touchSlop
        val goOn = withTimeoutOrNull(holdMillis) {
            var verdict: Boolean? = null
            while (verdict == null) {
                val c = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == id }
                verdict = when {
                    c == null || c.changedToUpIgnoreConsumed() -> false
                    (c.position - start).getDistance() > slop -> true.also { last = c.position }
                    else -> null
                }
            }
            verdict
        }
        if (goOn == false) return
        open()
    }
    anchor.dragEnd = null
    anchor.drag = toWindow(last)
    val slop = viewConfiguration.touchSlop
    while (true) {
        val c = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == id } ?: break
        if (c.changedToUpIgnoreConsumed()) {
            if ((c.position - start).getDistance() > slop) anchor.dragEnd = toWindow(c.position)
            break
        }
        anchor.drag = toWindow(c.position)
    }
    anchor.drag = null
}

private class RevealHolder {
    var full = IntSize.Zero
    var up = false
    var rightAnchored = false
}

/** 모프 중 폭·높이 진행도 상한. 스프링 오버슈트(실측 폭 약 5%, 높이 약 8%)를 레이아웃 크기에 그대로 싣는다. */
private const val RevealMax = 1.2f

private fun revealSize(tw: Float, th: Float, a: Size, full: IntSize) = IntSize(
    lerp(minOf(a.width.roundToInt(), full.width), full.width, tw),
    lerp(minOf(a.height.roundToInt(), full.height), full.height, th),
)

/**
 * 패널 레이아웃 크기를 폭 [progressW]·높이 [progressH] 에 따라 트리거 크기에서 전체 크기로 키운다. 내용은 전체 크기로 측정해 시작 모서리에 붙여 둔다.
 * 글래스·클립·그림자는 이 수정자보다 바깥에 두어야 이 크기를 따라간다(안쪽에 두면 전체 크기 그대로 그려진다).
 */
private fun Modifier.menuReveal(progressW: () -> Float, progressH: () -> Float, anchorSize: () -> Size, holder: RevealHolder, grow: Boolean): Modifier = layout { m, c ->
    val p = m.measure(c)
    holder.full = IntSize(p.width, p.height)
    val sz = if (grow) revealSize(progressW().coerceIn(0f, RevealMax), progressH().coerceIn(0f, RevealMax), anchorSize(), holder.full) else holder.full
    layout(sz.width, sz.height) { p.place(if (holder.rightAnchored) sz.width - p.width else 0, if (holder.up) sz.height - p.height else 0) }
}

private class MenuEntry(val key: Int, val enabled: Boolean, val action: () -> Unit)

/**
 * iOS 26 메뉴 패널(P1). [expanded] 동안 오버레이로 뜨고 트리거 위를 덮으며 시작 모서리에 정렬, 화면 밖이면 뒤집는다.
 * 열림·닫힘: 글래스 면이 트리거 크기·캡슐 모양에서 패널 크기·반경 32 로 폭·높이 개별 스프링으로 모프하고(iOS 26.5 실측 적합, [MotionToken.MenuMorphOpenWidth] 등) 내용은 뒤따라 나타난다. 투명도 줄이기/모션 줄이기는 페이드.
 * 처음부터 [expanded] 면 열림 애니메이션 없이 열린 상태로 시작한다. 트리거를 눌러 끌어 항목 위에서 떼면 선택된다([higMenuTrigger]), 항목 위로 지날 때 selection 햅틱.
 */
@Composable
fun HigMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    anchor: HigAnchor,
    modifier: Modifier = Modifier,
    content: HigMenuScope.() -> Unit,
) {
    val motion = HigTheme.motion
    val progress = remember { Animatable(if (expanded) 1f else 0f) }
    val progressH = remember { Animatable(if (expanded) 1f else 0f) }
    val morph = remember { Animatable(if (expanded) 1f else 0f) }
    var registered by remember { mutableStateOf(expanded) }
    LaunchedEffect(expanded) {
        if (expanded) {
            registered = true
            coroutineScope {
                launch { progress.animateTo(1f, motion.spec(MotionToken.MenuMorphOpenWidth)) }
                launch { progressH.animateTo(1f, motion.spec(MotionToken.MenuMorphOpenHeight)) }
                launch { morph.animateTo(1f, if (motion.reduceMotion) snap() else tween(MorphRadiusMillis, MorphRadiusDelayMillis, LinearOutSlowInEasing)) }
            }
        } else if (registered) {
            coroutineScope {
                launch { progress.animateTo(0f, motion.spec(MotionToken.MenuMorphCloseWidth)) }
                launch { progressH.animateTo(0f, motion.spec(MotionToken.MenuMorphCloseHeight)) }
                launch { morph.animateTo(0f, if (motion.reduceMotion) snap() else tween(MorphRadiusCloseMillis)) }
            }
            registered = false
        }
    }
    val marginPx = with(LocalDensity.current) { MenuMetrics.Margin.toPx() }
    HigOverlay(visible = registered, onDismissRequest = onDismissRequest, scrim = null) {
        MenuSurface(anchor, { progress.value }, modifier, grow = true, marginPx, onDismissRequest, content, progressH = { progressH.value }, morph = { morph.value }) { rel, full, window, rtl ->
            menuPlacement(rel, full, window, marginPx, rtl)
        }
    }
}

/**
 * 패널 + 배치 + 드래그 선택 공통 구현. [place] 가 오버레이 좌표로 옮긴 트리거 경계와 패널 전체 크기·창 크기로 위치를 정한다.
 * [grow] = false 면 크기 애니 없이 알파만 쓰고, [growStart] 가 있으면 트리거 크기 대신 그 비율에서 가로 중심을 유지하며 자란다(컨텍스트 메뉴).
 */
@Composable
internal fun MenuSurface(
    anchor: HigAnchor,
    progress: () -> Float,
    modifier: Modifier,
    grow: Boolean,
    marginPx: Float,
    onDismissRequest: () -> Unit,
    content: HigMenuScope.() -> Unit,
    progressH: () -> Float = progress,
    morph: () -> Float = { 1f },
    growStart: MenuGrowStart? = null,
    place: (Rect, Size, Size, Boolean) -> MenuPlacement,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val holder = remember { RevealHolder() }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val rects = remember { mutableStateMapOf<Int, Rect>() }
    val expandedSubs = remember { mutableStateListOf<Int>() }
    val haptics = HigTheme.haptics
    val nodes = HigMenuScopeImpl().apply(content).nodes
    val rows = flattenMenu(nodes, expandedSubs.toSet())

    val entries = ArrayList<MenuEntry>()
    var nextKey = 0
    val rowEntries = rows.map { r ->
        when (r.kind) {
            MenuRowKind.Item -> listOf(MenuEntry(nextKey++, r.item!!.enabled) { r.item.onClick(); onDismissRequest() })
            MenuRowKind.Submenu -> listOf(MenuEntry(nextKey++, true) {
                val id = r.submenu!!.id
                if (id in expandedSubs) expandedSubs.remove(id) else expandedSubs.add(id)
            })
            MenuRowKind.ControlRow -> r.cells.map { c -> MenuEntry(nextKey++, c.enabled) { c.onClick(); onDismissRequest() } }
            MenuRowKind.SectionTitle -> emptyList()
        }.also { entries += it }
    }
    val hits = entries.map { MenuRowHit(rects[it.key] ?: Rect.Zero, it.enabled) }
    val dragIdx = anchor.drag?.let { menuHitRow(hits, it) } ?: -1
    var prevDrag by remember { mutableStateOf(-1) }
    LaunchedEffect(dragIdx) {
        if (menuDragCrossed(prevDrag, dragIdx)) haptics.selection()
        prevDrag = dragIdx
    }
    val end = anchor.dragEnd
    LaunchedEffect(end) {
        if (end != null) {
            anchor.dragEnd = null
            val i = menuHitRow(entries.map { MenuRowHit(rects[it.key] ?: Rect.Zero, it.enabled) }, end)
            if (i >= 0) entries[i].action()
        }
    }
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { firstFocus.requestFocus() } }
    val firstEnabled = entries.firstOrNull { it.enabled }?.key

    val leading = when {
        rows.any { r -> r.item?.icon != null || r.submenu?.icon != null } -> LeadingKind.Icon
        rows.any { r -> r.item?.checked != null } -> LeadingKind.Check
        else -> LeadingKind.None
    }
    val safe = WindowInsets.safeDrawing
    val density = LocalDensity.current.density
    val startSize = { growStart?.let { Size(holder.full.width * it.width, holder.full.height * it.height) } ?: anchor.bounds.size }
    val radiusDp = {
        val t = if (grow) progress().coerceIn(0f, RevealMax) else 1f
        val tH = if (grow) progressH().coerceIn(0f, RevealMax) else 1f
        val sz = revealSize(t, tH, startSize(), holder.full)
        lerp(minOf(sz.width, sz.height) / 2f / density, MenuMetrics.Radius.value, morph().coerceIn(0f, 1f))
    }
    Layout(
        content = {
            Box(
                modifier
                    .then(if (growStart == null) Modifier else Modifier.higFadeBleed { fadeIn(progress(), growStart.fadeFrom, growStart.fadeTo) })
                    .higMorphPanel(radiusDp, HigMaterial.GlassPanel)
                    .clip(MorphRoundedShape(radiusDp))
                    .pointerInput(Unit) { detectTapGestures { } }
                    .menuReveal(progress, progressH, startSize, holder, grow),
            ) {
                Column(
                    Modifier.alpha(if (grow) fadeIn(progress(), growStart?.fadeFrom ?: ContentFadeFrom, growStart?.fadeTo ?: 1f) else progress().coerceIn(0f, 1f))
                        .width(IntrinsicSize.Max)
                        .widthIn(min = MenuMetrics.PanelMinWidth, max = MenuMetrics.PanelMaxWidth)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = MenuMetrics.PanelPaddingH, vertical = MenuMetrics.PanelPaddingV)
                        .semantics { isTraversalGroup = true; collectionInfo = CollectionInfo(entries.size, 1) },
                ) {
                    rows.forEachIndexed { i, r ->
                        if (r.separatorAbove) Box(Modifier.fillMaxWidth().height(MenuMetrics.SectionGap), contentAlignment = Alignment.Center) {
                            Box(Modifier.fillMaxWidth().padding(horizontal = MenuMetrics.SeparatorInset).height(1.dp).background(HigTheme.colors.separator))
                        }
                        val es = rowEntries[i]
                        when (r.kind) {
                            MenuRowKind.SectionTitle -> Box(
                                Modifier.fillMaxWidth().heightIn(min = MenuMetrics.SectionTitleHeight).padding(horizontal = MenuMetrics.TitleInset),
                                contentAlignment = Alignment.CenterStart,
                            ) { HigText(r.title, style = HigTextStyle.Subheadline, color = HigTheme.colors.secondaryLabel, maxLines = 1) }

                            MenuRowKind.Item -> MenuItemRow(
                                r.item!!, es[0], leading, r.indented, dragIdx == es[0].key,
                                if (es[0].key == firstEnabled) Modifier.focusRequester(firstFocus) else Modifier,
                            ) { rects[es[0].key] = it }

                            MenuRowKind.Submenu -> MenuSubmenuRow(
                                r, es[0], leading, r.submenu!!.id in expandedSubs, dragIdx == es[0].key,
                                if (es[0].key == firstEnabled) Modifier.focusRequester(firstFocus) else Modifier,
                            ) { rects[es[0].key] = it }

                            MenuRowKind.ControlRow -> MenuControlRow(r, es, dragIdx) { k, b -> rects[k] = b }
                        }
                    }
                }
            }
        },
        modifier = Modifier.windowInsetsPadding(safe.only(WindowInsetsSides.Vertical)).fillMaxSize().onGloballyPositioned { origin = it.positionInWindow() },
    ) { ms, c ->
        val m2 = (2 * marginPx).roundToInt()
        val raw = anchor.bounds.translate(-origin)
        val insetL = safe.getLeft(this, LayoutDirection.Ltr).toFloat().let { if (raw.left < it) 0f else it }
        val insetR = safe.getRight(this, LayoutDirection.Ltr).toFloat().let { if (raw.right > c.maxWidth - it) 0f else it }
        val rel = raw.translate(-insetL, 0f)
        val room = if (growStart != null) c.maxHeight - m2 else menuRoomHeight(rel, c.maxHeight.toFloat(), marginPx).roundToInt()
        val child = ms.first().measure(Constraints(maxWidth = (c.maxWidth - insetL - insetR - m2).roundToInt().coerceAtLeast(0), maxHeight = room.coerceIn(0, (c.maxHeight - m2).coerceAtLeast(0))))
        val full = Size(holder.full.width.toFloat(), holder.full.height.toFloat())
        val pl = place(rel, full, Size(c.maxWidth - insetL - insetR, c.maxHeight.toFloat()), rtl).let { it.copy(x = it.x + insetL) }
        holder.up = pl.flippedUp
        holder.rightAnchored = pl.endAligned != rtl
        layout(c.maxWidth, c.maxHeight) {
            val x = when {
                growStart != null -> pl.x + (holder.full.width - child.width) / 2f
                holder.rightAnchored -> pl.x + holder.full.width - child.width
                else -> pl.x
            }
            val y = if (pl.flippedUp) pl.y + holder.full.height - child.height else pl.y
            child.place(x.roundToInt(), y.roundToInt())
        }
    }
}

private fun fadeIn(p: Float, from: Float, to: Float) = ((p - from) / (to - from)).coerceIn(0f, 1f)

@Composable
private fun rowColor(role: HigButtonRole, enabled: Boolean): Color {
    val c = HigTheme.colors
    return when {
        !enabled -> c.tertiaryLabel
        role == HigButtonRole.Destructive -> c.systemRed
        else -> c.label
    }
}

@Composable
private fun MenuItemRow(
    item: MenuNode.Item,
    entry: MenuEntry,
    leading: LeadingKind,
    indented: Boolean,
    dragHover: Boolean,
    focus: Modifier,
    onBounds: (Rect) -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val c = HigTheme.colors
    val color = rowColor(item.role, item.enabled)
    val fill = when {
        item.enabled && (pressed || dragHover) -> c.fill
        else -> Color.Transparent
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = MenuMetrics.RowHeight)
            .onGloballyPositioned { onBounds(it.boundsInWindow()) }
            .then(focus)
            .clip(RoundedCornerShape(percent = 50)).background(fill)
            .higDebounceClickable(source, indication = null, enabled = item.enabled, role = Role.Button, onClick = entry.action)
            .semantics { if (item.checked != null) selected = item.checked }
            .padding(start = leading.startInRow + if (indented) 16.dp else 0.dp, end = MenuMetrics.RowEnd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalHigContentColor provides color) {
            if (leading.slot > 0f) Box(Modifier.width(leading.slot.dp)) {
                when {
                    item.checked == true -> HigIcon(HigIcons.Checkmark, null, size = 20.dp, weight = SymbolWeight.Semibold)
                    item.icon != null -> HigIcon(item.icon, null, size = 20.dp, weight = SymbolWeight.Medium)
                }
            }
            HigText(item.title, Modifier.weight(1f), style = HigTextStyle.Body, maxLines = 2)
        }
    }
}

@Composable
private fun MenuSubmenuRow(
    row: MenuRow,
    entry: MenuEntry,
    leading: LeadingKind,
    expanded: Boolean,
    dragHover: Boolean,
    focus: Modifier,
    onBounds: (Rect) -> Unit,
) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val c = HigTheme.colors
    Row(
        Modifier.fillMaxWidth().heightIn(min = MenuMetrics.RowHeight)
            .onGloballyPositioned { onBounds(it.boundsInWindow()) }
            .then(focus)
            .clip(RoundedCornerShape(percent = 50)).background(if (pressed || dragHover) c.fill else Color.Transparent)
            .clickable(source, indication = null, role = Role.Button, onClick = entry.action)
            .semantics { selected = expanded }
            .padding(start = leading.startInRow, end = MenuMetrics.RowEnd),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalHigContentColor provides c.label) {
            val icon = row.submenu!!.icon
            if (leading.slot > 0f) Box(Modifier.width(leading.slot.dp)) {
                if (icon != null) HigIcon(icon, null, size = 20.dp, weight = SymbolWeight.Medium)
            }
            HigText(row.title, Modifier.weight(1f), style = HigTextStyle.Body, maxLines = 2)
            HigIcon(if (expanded) HigIcons.ChevronUp else HigIcons.ChevronDown, null, size = 18.dp, weight = SymbolWeight.Semibold, tint = c.secondaryLabel)
        }
    }
}

@Composable
private fun MenuControlRow(row: MenuRow, entries: List<MenuEntry>, dragIdx: Int, onBounds: (Int, Rect) -> Unit) {
    val c = HigTheme.colors
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        row.cells.forEachIndexed { i, cell ->
            val e = entries[i]
            val source = remember { MutableInteractionSource() }
            val pressed by source.collectIsPressedAsState()
            val medium = row.layout == MenuRowLayout.Medium
            Column(
                Modifier.weight(1f).heightIn(min = if (medium) 64.dp else MenuMetrics.RowHeight + 4.dp)
                    .onGloballyPositioned { onBounds(e.key, it.boundsInWindow()) }
                    .clip(RoundedCornerShape(16.dp)).background(if (cell.enabled && (pressed || dragIdx == e.key)) c.fill else Color.Transparent)
                    .higDebounceClickable(source, indication = null, enabled = cell.enabled, role = Role.Button, onClick = e.action)
                    .padding(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                CompositionLocalProvider(LocalHigContentColor provides rowColor(cell.role, cell.enabled)) {
                    if (cell.icon != null) HigIcon(cell.icon, if (medium) null else cell.title, size = 24.dp, weight = SymbolWeight.Medium)
                    if (medium) HigText(cell.title, style = HigTextStyle.Caption1, maxLines = 1)
                }
            }
        }
    }
}
