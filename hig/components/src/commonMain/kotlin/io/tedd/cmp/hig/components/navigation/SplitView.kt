package io.tedd.cmp.hig.components.navigation

import androidx.compose.animation.core.Animatable
import io.tedd.cmp.hig.components.foundation.LocalHigGlassTint
import io.tedd.cmp.hig.components.foundation.HigGlassTint
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.glass.source.rememberGlassSource
import io.tedd.cmp.hig.components.adaptive.EdgeSwipeMetrics
import io.tedd.cmp.hig.components.adaptive.HigPredictiveBack
import io.tedd.cmp.hig.components.adaptive.FoldPanes
import io.tedd.cmp.hig.components.adaptive.HigSizeClass
import io.tedd.cmp.hig.components.adaptive.LocalHigFold
import io.tedd.cmp.hig.components.adaptive.LocalHigSizeClass
import io.tedd.cmp.hig.components.adaptive.dimAlpha
import io.tedd.cmp.hig.components.adaptive.higEdgeSwipeBack
import io.tedd.cmp.hig.components.adaptive.panes
import io.tedd.cmp.hig.components.adaptive.verticalGap
import io.tedd.cmp.hig.components.adaptive.underlyingOffset
import io.tedd.cmp.hig.components.foundation.GlassSourceBox
import io.tedd.cmp.hig.components.foundation.HigGlassShape
import io.tedd.cmp.hig.components.foundation.HigSurface
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalGlassSource
import io.tedd.cmp.hig.components.presentation.higPanel
import io.tedd.cmp.hig.tokens.material.HigMaterial
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * [HigSplitView] 의 Compact 스택 상태. [column] 이 현재 맨 위 페이지(Sidebar -> Content -> Detail)이고 Regular 에서는 열 배치와 무관하게 값만 유지된다.
 * [showContent]/[showDetail] 로 push, [pop] 또는 가장자리 스와이프·시스템 뒤로로 pop.
 */
@Stable
class HigSplitState internal constructor(scope: CoroutineScope, initial: SplitColumn) {
    var column by mutableStateOf(initial)
        private set
    internal val motion = StackMotion(scope)
    internal var hasContent = false

    val canPop: Boolean get() = effectiveColumn(column, hasContent) != SplitColumn.Sidebar

    fun showContent() = push(SplitColumn.Content)
    fun showDetail() = push(SplitColumn.Detail)

    fun pop() {
        if (canPop) motion.pop(::commitPop)
    }

    private fun push(target: SplitColumn) {
        val next = stackPush(column, hasContent, target)
        if (next == effectiveColumn(column, hasContent)) return
        motion.push { column = next }
    }

    internal fun commitPop() {
        column = stackPop(column, hasContent)
    }
}

@Composable
fun rememberHigSplitState(initial: SplitColumn = SplitColumn.Sidebar): HigSplitState {
    val scope = rememberCoroutineScope()
    return remember { HigSplitState(scope, initial) }
}

/**
 * iOS 26 `NavigationSplitView`(N5). Regular(폭 600dp 이상): [splitColumns] 규칙대로 2-3 열, 사이드바는 콘텐츠 위에 떠 있는 글래스 패널
 * (콘텐츠 배경이 패널 아래까지 연장). Compact: 스택으로 접혀 [state] 의 [HigSplitState.column] 페이지만 보이고 push/pop 은 시차(0.3W)·딤·
 * 손가락을 따르는 위 페이지로 움직이며 왼쪽(RTL 오른쪽) 가장자리 스와이프 / 예측형 뒤로가기로 pop 된다.
 * [content] 가 null 이면 2열(사이드바 + 상세). 범용 내비게이션 스택은 아니다(앱이 Nav3 등 사용).
 * Regular 에서 [LocalHigFold] 의 세로 division(힌지)이 이 뷰를 가로지르면 열 경계를 그 영역에 맞춘다: 사이드바·가운데 열은 시작 쪽 페인, 상세는 반대 페인이고 영역 안에는 콘텐츠를 두지 않는다.
 *
 * @param windowInsets 떠 있는 사이드바 패널 위쪽 간격(상태 바).
 * @param glassTint 사이드바 패널 글래스에 적용하고 [sidebar]·[content]·[detail] 하위 트리 전체에 [LocalHigGlassTint] 로 제공하는 틴트 강도.
 */
@Composable
fun HigSplitView(
    modifier: Modifier = Modifier,
    state: HigSplitState = rememberHigSplitState(),
    columnVisibility: SplitVisibility = SplitVisibility.Automatic,
    windowInsets: WindowInsets = WindowInsets.statusBars,
    glassTint: HigGlassTint = HigTheme.glassTint,
    sidebar: @Composable () -> Unit,
    content: (@Composable () -> Unit)? = null,
    detail: @Composable () -> Unit,
) = CompositionLocalProvider(LocalHigGlassTint provides glassTint) {
    SplitViewHost(modifier, state, columnVisibility, windowInsets, sidebar, content, detail)
}

/** 틴트 강도 인자가 없는 0.2.x 바이너리 호환 시그니처. */
@Deprecated("glassTint 인자를 받는 HigSplitView 를 사용", level = DeprecationLevel.HIDDEN)
@Composable
fun HigSplitView(
    modifier: Modifier = Modifier,
    state: HigSplitState = rememberHigSplitState(),
    columnVisibility: SplitVisibility = SplitVisibility.Automatic,
    windowInsets: WindowInsets = WindowInsets.statusBars,
    sidebar: @Composable () -> Unit,
    content: (@Composable () -> Unit)? = null,
    detail: @Composable () -> Unit,
) = HigSplitView(modifier, state, columnVisibility, windowInsets, HigTheme.glassTint, sidebar, content, detail)

@Composable
private fun SplitViewHost(
    modifier: Modifier,
    state: HigSplitState,
    columnVisibility: SplitVisibility,
    windowInsets: WindowInsets,
    sidebar: @Composable () -> Unit,
    content: (@Composable () -> Unit)?,
    detail: @Composable () -> Unit,
) {
    state.hasContent = content != null
    state.motion.reduceMotion = HigTheme.motion.reduceMotion
    var originX by remember { mutableFloatStateOf(0f) }
    val fold = LocalHigFold.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    BoxWithConstraints(modifier.fillMaxSize().onGloballyPositioned { originX = it.positionInWindow().x }) {
        val cols = splitColumns(maxWidth.value, content != null, columnVisibility)
        val panes = if (cols.collapsed) null else fold.verticalGap(originX, constraints.maxWidth.toFloat())?.panes(constraints.maxWidth.toFloat(), rtl)
        CompositionLocalProvider(LocalHigSizeClass provides if (cols.collapsed) HigSizeClass.Compact else HigSizeClass.Regular) {
            if (cols.collapsed) CollapsedStack(state, sidebar, content, detail)
            else RegularColumns(cols, panes, content != null, windowInsets, sidebar, content, detail)
        }
    }
}

@Composable
private fun RegularColumns(
    cols: SplitColumns,
    panes: FoldPanes?,
    hasContent: Boolean,
    windowInsets: WindowInsets,
    sidebar: @Composable () -> Unit,
    content: (@Composable () -> Unit)?,
    detail: @Composable () -> Unit,
) {
    val pageSource = rememberGlassSource(HigTheme.colors.systemBackground)
    val density = LocalDensity.current
    val startPaneW = panes?.let { with(density) { it.start.toDp() } }
    val sidebarFloat = (SplitMetrics.FloatInsetStart + SplitMetrics.FloatGap).dp
    val sidebarW = SplitMetrics.sidebarWidth(hasContent).dp.let { w -> if (startPaneW == null) w else minOf(w, (startPaneW - sidebarFloat).coerceAtLeast(0.dp)) }
    Box(Modifier.fillMaxSize()) {
        GlassSourceBox(pageSource, background = HigTheme.colors.systemBackground, modifier = Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxSize()) {
                if (panes == null) {
                    if (cols.sidebar) Box(Modifier.width(sidebarW + sidebarFloat))
                    if (cols.content && content != null) HigSurface(HigTheme.colors.systemBackground, Modifier.width(SplitMetrics.ContentWidth.dp).fillMaxHeight()) { content() }
                } else {
                    Row(Modifier.width(startPaneW!!).fillMaxHeight()) {
                        if (cols.sidebar) Box(Modifier.width(sidebarW + sidebarFloat))
                        if (cols.content && content != null) HigSurface(HigTheme.colors.systemBackground, Modifier.weight(1f).fillMaxHeight()) { content() }
                    }
                    Spacer(Modifier.width(with(density) { panes.gap.toDp() }))
                }
                HigSurface(HigTheme.colors.systemBackground, Modifier.weight(1f).fillMaxHeight()) { detail() }
            }
        }
        if (cols.sidebar) CompositionLocalProvider(LocalGlassSource provides pageSource) {
            Box(
                Modifier.align(Alignment.TopStart).windowInsetsPadding(windowInsets)
                    .padding(start = SplitMetrics.FloatInsetStart.dp, top = SplitMetrics.FloatInsetTop.dp, bottom = SplitMetrics.FloatInsetBottom.dp)
                    .width(sidebarW).fillMaxHeight()
                    .higPanel(HigGlassShape.Rounded(SplitMetrics.PanelRadius.dp), HigMaterial.GlassPanel),
            ) { sidebar() }
        }
    }
}

@Composable
private fun CollapsedStack(
    state: HigSplitState,
    sidebar: @Composable () -> Unit,
    content: (@Composable () -> Unit)?,
    detail: @Composable () -> Unit,
) {
    val hasContent = content != null
    val top = effectiveColumn(state.column, hasContent)
    StackPages(
        motion = state.motion,
        ids = SplitColumn.entries,
        topId = top,
        underId = stackPop(top, hasContent).takeIf { top != SplitColumn.Sidebar },
        canPop = state.canPop,
        onCommit = state::commitPop,
    ) { c ->
        when (c) {
            SplitColumn.Sidebar -> sidebar()
            SplitColumn.Content -> content?.invoke()
            SplitColumn.Detail -> detail()
        }
    }
}
