package io.tedd.cmp.hig.components.foundation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.graphicsLayer
import io.tedd.cmp.hig.glass.source.glassSource
import io.tedd.cmp.hig.glass.source.rememberGlassSource
import io.tedd.cmp.hig.tokens.motion.MotionToken

enum class FabPosition { Start, Center, End }

private enum class Slot { Content, Edges, Top, Bottom, Fab }

/** 맨 위에서 아래로 당긴 손가락 이동량(px). 큰 제목 확대가 읽는다. 놓으면 [MotionToken.Bounce] 스프링으로 0 복귀. */
@Stable
internal class HigPullState {
    var pullPx by mutableFloatStateOf(0f)
    internal var releaseKey by mutableIntStateOf(0)

    val connection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            if (pullPx > 0f && available.y < 0f) pullPx = (pullPx + available.y).coerceAtLeast(0f)
            return Offset.Zero
        }

        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (source == NestedScrollSource.UserInput && available.y > 0f) pullPx += available.y
            return Offset.Zero
        }

        override suspend fun onPreFling(available: androidx.compose.ui.unit.Velocity): androidx.compose.ui.unit.Velocity {
            if (pullPx > 0f) releaseKey++
            return androidx.compose.ui.unit.Velocity.Zero
        }
    }
}

internal val LocalHigPull = staticCompositionLocalOf<HigPullState?> { null }

/**
 * iOS 26 화면 골격(F7). 콘텐츠가 바 아래까지 연장되고 바는 위에 떠 있으며 [content] 는 바 높이만큼의 패딩을 받는다.
 * 바 슬롯에는 글래스 소스 G1(콘텐츠가 소스)이 주어지고, 콘텐츠 안 `HigList`/`HigScrollColumn` 이 스크롤 상태를 등록한다.
 * 위쪽 바는 자기 상태 바 인셋을 스스로 포함하고(예: `HigNavigationBar(windowInsets = ...)`), [contentWindowInsets] 는 좌우와 아래쪽
 * (하단 바 아래 여백)에 적용된다. 위/아래 바 뒤에는 콘텐츠가 바 아래로 들어왔을 때만 스크롤 에지 띠가 나타난다(뷰당 위·아래 각 1개).
 * [glassTint] 는 [topBar]·[bottomBar]·[floatingButton]·[content] 하위 트리 전체에 [LocalHigGlassTint] 로 제공되는 틴트 강도.
 */
@Composable
fun HigScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    floatingButton: @Composable () -> Unit = {},
    floatingButtonPosition: FabPosition = FabPosition.End,
    background: Color = HigTheme.colors.systemBackground,
    contentWindowInsets: WindowInsets = WindowInsets.safeDrawing,
    glassTint: HigGlassTint = HigTheme.glassTint,
    content: @Composable (PaddingValues) -> Unit,
) {
    val reporter = remember { HigScrollReporter() }
    val pageSource = rememberGlassSource(background)
    val veilSource = rememberGlassSource(Color.Transparent)
    val edgeVeil = remember(veilSource) { EdgeVeil(veilSource) }
    val pull = remember { HigPullState() }
    val motion = HigTheme.motion
    LaunchedEffect(pull.releaseKey) {
        if (pull.releaseKey == 0) return@LaunchedEffect
        val a = Animatable(pull.pullPx)
        a.animateTo(0f, motion.spec(MotionToken.Bounce)) { pull.pullPx = value }
    }
    val scrolled = reporter.isScrolledPastTop
    val edgeAlpha by animateFloatAsState(
        if (scrolled) 1f else 0f,
        if (scrolled) spring(ScrollEdgeIn.dampingRatio, ScrollEdgeIn.stiffness) else spring(ScrollEdgeOut.dampingRatio, ScrollEdgeOut.stiffness),
    )
    val density = LocalDensity.current
    val dir = LocalLayoutDirection.current
    CompositionLocalProvider(LocalScrollReporter provides reporter, LocalHigPull provides pull, LocalHigBackground provides background, LocalHigGlassTint provides glassTint) {
        SubcomposeLayout(modifier.fillMaxSize().nestedScroll(pull.connection)) { constraints ->
            val w = constraints.maxWidth
            val h = constraints.maxHeight
            val loose = constraints.copy(minWidth = 0, minHeight = 0)
            fun insetPx(d: Density) = with(contentWindowInsets) {
                IntArray(4).also {
                    it[0] = getLeft(d, dir); it[1] = getTop(d); it[2] = getRight(d, dir); it[3] = getBottom(d)
                }
            }
            val inset = insetPx(this)
            fun bar(slot: Slot, body: @Composable () -> Unit) =
                subcompose(slot) {
                    CompositionLocalProvider(
                        LocalGlassSource provides pageSource,
                        LocalGlassEdgeVeil provides if (slot == Slot.Bottom) edgeVeil else null,
                        content = body,
                    )
                }.map { it.measure(loose) }
            val top = bar(Slot.Top, topBar)
            val bottom = bar(Slot.Bottom, bottomBar)
            val fab = bar(Slot.Fab, floatingButton)
            val topH = top.maxOfOrNull { it.height } ?: 0
            val bottomBarH = bottom.maxOfOrNull { it.height } ?: 0
            val bottomPad = if (bottomBarH > 0) bottomBarH + inset[3] else inset[3]
            val padding = PaddingValues(
                start = inset[0].toDp(), top = topH.toDp(), end = inset[2].toDp(), bottom = bottomPad.toDp(),
            )
            val ext = 16.dp.roundToPx()
            val bleed = 24.dp.roundToPx()
            val contentP = subcompose(Slot.Content) {
                GlassSourceBox(pageSource, Color.Unspecified, Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().padding(bleed.toDp()).background(background)) { content(padding) }
                }
            }.map { it.measure(Constraints.fixed(w + 2 * bleed, h + 2 * bleed)) }
            val topEdgeH = (topH + ext).toDp()
            val bottomEdgeH = (bottomBarH + inset[3] + ext).toDp()
            val edges = subcompose(Slot.Edges) {
                CompositionLocalProvider(LocalGlassSource provides pageSource) {
                    Box(Modifier.fillMaxSize()) {
                        if (bottomBarH > 0 && edgeVeil.users > 0) {
                            Box(Modifier.fillMaxSize().graphicsLayer { alpha = 0f }.glassSource(veilSource)) {
                                Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(bottomEdgeH).drawScrollEdgeVeil(background, top = false))
                            }
                        }
                        if (topH > 0) Box(Modifier.align(Alignment.TopStart).fillMaxWidth().height(topEdgeH).higScrollEdgeEffect(VerticalEdge.Top) { edgeAlpha })
                        if (bottomBarH > 0) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().height(bottomEdgeH).higScrollEdgeEffect(VerticalEdge.Bottom))
                    }
                }
            }.map { it.measure(Constraints.fixed(w, h)) }
            layout(w, h) {
                contentP.forEach { it.place(-bleed, -bleed) }
                edges.forEach { it.place(0, 0) }
                top.forEach { it.place(0, 0) }
                bottom.forEach { it.place(0, h - bottomBarH - inset[3]) }
                val margin = 16.dp.roundToPx()
                fab.forEach {
                    val start = when (floatingButtonPosition) {
                        FabPosition.Start -> margin
                        FabPosition.Center -> (w - it.width) / 2
                        FabPosition.End -> w - it.width - margin
                    }
                    val x = if (dir == LayoutDirection.Rtl && floatingButtonPosition != FabPosition.Center) w - start - it.width else start
                    it.place(x, h - bottomPad - it.height - margin)
                }
            }
        }
    }
}

/** 틴트 강도 인자가 없는 0.2.x 바이너리 호환 시그니처. */
@Deprecated("glassTint 인자를 받는 HigScaffold 를 사용", level = DeprecationLevel.HIDDEN)
@Composable
fun HigScaffold(
    modifier: Modifier = Modifier,
    topBar: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    floatingButton: @Composable () -> Unit = {},
    floatingButtonPosition: FabPosition = FabPosition.End,
    background: Color = HigTheme.colors.systemBackground,
    contentWindowInsets: WindowInsets = WindowInsets.safeDrawing,
    content: @Composable (PaddingValues) -> Unit,
) = HigScaffold(modifier, topBar, bottomBar, floatingButton, floatingButtonPosition, background, contentWindowInsets, HigTheme.glassTint, content)
