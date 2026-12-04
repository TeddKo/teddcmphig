package io.tedd.cmp.hig.components.list

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.Stable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigSurface
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.ReportScroll
import io.tedd.cmp.hig.tokens.color.HigColors
import io.tedd.cmp.hig.tokens.shape.ContinuousRoundedShape
import io.tedd.cmp.hig.tokens.shape.HigRadius
import io.tedd.cmp.hig.tokens.type.HigTextStyle

/** [HigListScope.section] 안의 행 하나가 자기 위치·스타일을 아는 스코프. [HigListRow] 가 이 값으로 구분선·눌림 모양을 정한다. */
@Stable
class HigRowScope internal constructor(val style: HigListStyle, val position: RowPosition) {
    internal val shape: Shape get() = rowShape(style, position)
}

@DslMarker
annotation class HigListDsl

@HigListDsl
interface HigSectionScope {
    /** 행 1개. [key] 를 주면 삽입·삭제 애니메이션과 스크롤 위치 복원이 그 키를 따른다. */
    fun row(key: Any? = null, swipeActions: HigSwipeActions? = null, content: @Composable HigRowScope.() -> Unit)

    /** 같은 모양의 행 [count] 개. 화면에 보이는 행만 합성된다. */
    fun rows(count: Int, key: ((Int) -> Any)? = null, content: @Composable HigRowScope.(Int) -> Unit)
}

@HigListDsl
interface HigListScope {
    val style: HigListStyle

    /**
     * 머리말·꼬리말과 행 묶음. 카드 모양은 컨테이너 없이 행마다 자기 위치(첫/중간/끝/단독)에 맞게 그려 Lazy 가상화를 유지한다.
     * [stickyHeader] 기본은 [HigListStyle.Plain] 일 때만 true.
     */
    fun section(
        header: String? = null,
        footer: String? = null,
        key: Any? = null,
        stickyHeader: Boolean = style == HigListStyle.Plain,
        content: HigSectionScope.() -> Unit,
    )

    /** 섹션 밖 자유 항목. */
    fun item(key: Any? = null, content: @Composable () -> Unit)
}

/**
 * iOS `List`(UICollectionView 목록) 대응. [LazyColumn] 기반이며 [LocalScrollReporter][io.tedd.cmp.hig.components.foundation.LocalScrollReporter] 에 상태를 등록한다.
 * InsetGrouped 는 카드 반경 26·좌우 마진 16, 배경 `systemGroupedBackground`, 카드 `secondarySystemGroupedBackground`.
 * 카드 면은 [HigSurface] 로 공급되어 행 안 컨트롤(토글 등)의 글래스 백드롭이 실제 면 색을 따른다.
 */
@Composable
fun HigList(
    modifier: Modifier = Modifier,
    style: HigListStyle = HigListStyle.InsetGrouped,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: HigListScope.() -> Unit,
) {
    val colors = HigTheme.colors
    HigSurface(listBackground(style, colors), modifier) {
        ReportScroll(state)
        val coordinator = remember { SwipeCoordinator() }
        LaunchedEffect(state, coordinator) {
            snapshotFlow { state.isScrollInProgress }.collect { if (it) coordinator.closeAll() }
        }
        CompositionLocalProvider(LocalSwipeCoordinator provides coordinator) {
            val coords = remember { arrayOfNulls<LayoutCoordinates>(1) }
            LazyColumn(
                Modifier.fillMaxWidth().onGloballyPositioned { coords[0] = it }.pointerInput(coordinator) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        if (coordinator.dismissOutside(coords[0]?.localToRoot(down.position) ?: down.position)) down.consume()
                    }
                },
                state, contentPadding,
            ) { ListBuilder(style, this).content() }
        }
    }
}

internal fun listBackground(style: HigListStyle, c: HigColors): Color =
    if (style == HigListStyle.Plain) c.systemBackground else c.systemGroupedBackground

internal fun rowSurface(style: HigListStyle, c: HigColors): Color = when (style) {
    HigListStyle.Plain -> c.systemBackground
    HigListStyle.Sidebar -> c.systemGroupedBackground
    else -> c.secondarySystemGroupedBackground
}

private val CardTop = ContinuousRoundedShape(HigRadius.Card, HigRadius.Card, 0.dp, 0.dp)
private val CardBottom = ContinuousRoundedShape(0.dp, 0.dp, HigRadius.Card, HigRadius.Card)
private val CardAll = ContinuousRoundedShape(HigRadius.Card)

internal fun rowShape(style: HigListStyle, position: RowPosition): Shape {
    val c = rowCorners(style, position)
    return when {
        c.top && c.bottom -> CardAll
        c.top -> CardTop
        c.bottom -> CardBottom
        else -> androidx.compose.ui.graphics.RectangleShape
    }
}

/** 스와이프로 열린 셀의 모양(실측): 줄어든 쪽 모서리는 위아래 모두 카드 반경, 고정된 쪽은 위치 규칙 그대로. InsetGrouped 만. */
internal fun swipeRowShape(style: HigListStyle, position: RowPosition, revealOnRight: Boolean, rtl: Boolean): Shape {
    if (style != HigListStyle.InsetGrouped) return rowShape(style, position)
    val c = rowCorners(style, position)
    val r = HigRadius.Card
    val zero = 0.dp
    val tl = if (revealOnRight) (if (c.top) r else zero) else r
    val bl = if (revealOnRight) (if (c.bottom) r else zero) else r
    val tr = if (revealOnRight) r else (if (c.top) r else zero)
    val br = if (revealOnRight) r else (if (c.bottom) r else zero)
    return if (rtl) ContinuousRoundedShape(tr, tl, bl, br) else ContinuousRoundedShape(tl, tr, br, bl)
}

private class RowRun(val count: Int, val key: ((Int) -> Any)?, val swipe: HigSwipeActions?, val content: @Composable HigRowScope.(Int) -> Unit)

private class SectionBuilder : HigSectionScope {
    val runs = mutableListOf<RowRun>()
    override fun row(key: Any?, swipeActions: HigSwipeActions?, content: @Composable HigRowScope.() -> Unit) {
        runs += RowRun(1, key?.let { k -> { _ -> k } }, swipeActions) { content() }
    }
    override fun rows(count: Int, key: ((Int) -> Any)?, content: @Composable HigRowScope.(Int) -> Unit) {
        if (count > 0) runs += RowRun(count, key, null, content)
    }
}

private class ListBuilder(override val style: HigListStyle, private val lazy: LazyListScope) : HigListScope {
    private var sectionCount = 0

    @OptIn(ExperimentalFoundationApi::class)
    override fun section(header: String?, footer: String?, key: Any?, stickyHeader: Boolean, content: HigSectionScope.() -> Unit) {
        val b = SectionBuilder().apply(content)
        val total = b.runs.sumOf { it.count }
        val style = style
        val sectionIndex = sectionCount
        val first = sectionCount++ == 0
        val sectionKey = key ?: sectionIndex
        if (header != null) {
            val k = key?.let { it to "header" }
            if (stickyHeader) lazy.stickyHeader(k) { SectionHeader(header, style, sticky = true, first = first) }
            else lazy.item(k) { SectionHeader(header, style, sticky = false, first = first) }
        } else if (style != HigListStyle.Plain && style != HigListStyle.Sidebar) {
            lazy.item(key?.let { it to "gap" }) { Box(Modifier.height(SectionGap)) }
        }
        var base = 0
        for (run in b.runs) {
            val start = base
            val userKey = run.key
            lazy.items(run.count, userKey?.let { uk -> { i: Int -> sectionKey to uk(i) } }) { i ->
                val scope = HigRowScope(style, rowPosition(start + i, total))
                /**
                 * 행 높이가 제각각인 목록에서 위치 이동 애니메이션을 켜면 스크롤로 다시 들어오는 항목이 옛 오프셋에서 날아와 깜빡임이 생겨 페이드만 쓴다.
                 */
                RowContainer(scope, Modifier.animateItem(placementSpec = null), run.swipe) { run.content(scope, i) }
            }
            base += run.count
        }
        if (footer != null) lazy.item(key?.let { it to "footer" }) { SectionFooter(footer, style) }
    }

    override fun item(key: Any?, content: @Composable () -> Unit) = lazy.item(key) { content() }
}

@Composable
private fun RowContainer(scope: HigRowScope, modifier: Modifier, swipe: HigSwipeActions?, content: @Composable () -> Unit) {
    val colors = HigTheme.colors
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    HigSwipeActionsBox(
        swipe, modifier.fillMaxWidth(), edgeInset = rowSideMargin(scope.style),
        shape = scope.shape,
        revealedShape = { onRight -> swipeRowShape(scope.style, scope.position, onRight, rtl) },
        surface = rowSurface(scope.style, colors), content = content,
    )
}

@Composable
private fun SectionHeader(text: String, style: HigListStyle, sticky: Boolean, first: Boolean) {
    val c = HigTheme.colors
    val side = if (style == HigListStyle.InsetGrouped) InsetGroupedMargin + RowTextInset else RowTextInset
    val above = if (first || sticky) 0.dp else HeaderGapAbove
    HigSurface(if (sticky) c.systemBackground else listBackground(style, c), Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().padding(top = above).heightIn(min = HeaderMinHeight), contentAlignment = Alignment.BottomStart) {
            HigText(
                text, Modifier.fillMaxWidth().semantics { heading() }.padding(start = side, end = side, bottom = 10.6.dp),
                style = HigTextStyle.Subheadline, emphasized = true, color = c.secondaryLabel,
            )
        }
    }
}

@Composable
private fun SectionFooter(text: String, style: HigListStyle) {
    HigText(
        text, Modifier.fillMaxWidth().padding(footerPadding(style)),
        style = HigTextStyle.Footnote, color = HigTheme.colors.secondaryLabel,
    )
}

private fun footerPadding(style: HigListStyle) = when (style) {
    HigListStyle.InsetGrouped -> PaddingValues(start = InsetGroupedMargin + RowTextInset, end = InsetGroupedMargin + RowTextInset, top = 8.dp, bottom = 6.dp)
    else -> PaddingValues(start = RowTextInset, end = RowTextInset, top = 8.dp, bottom = 6.dp)
}
