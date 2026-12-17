package io.tedd.cmp.hig.components.presentation

import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.CompositionLocalProvider
import io.tedd.cmp.hig.components.foundation.LocalHigGlassTint
import io.tedd.cmp.hig.components.foundation.HigGlassTint
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.WindowInsets
import io.tedd.cmp.hig.components.foundation.HigAnchor
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.tedd.cmp.hig.components.foundation.higElevationShadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import io.tedd.cmp.hig.components.foundation.higFadeBleed
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigBackground
import io.tedd.cmp.hig.tokens.material.HigMaterials
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigGlassShape
import io.tedd.cmp.hig.components.foundation.HigOverlay
import io.tedd.cmp.hig.tokens.material.HigMaterial
import io.tedd.cmp.hig.tokens.motion.MotionToken
import kotlin.math.roundToInt

private val PopoverShadow = Color.Black.copy(alpha = 0.15f)

/**
 * iOS 26 팝오버(`.popover`). 상자의 앵커 쪽 변에 앵커를 가리키는 화살표가 붙는다(iOS 26.5 네이티브 프로브 실측: 폭 28pt·높이 12pt) —
 * [arrowEdge] 는 상자가 앵커의 어느 쪽에 놓이는지를 정한다([PopoverEdge.Top] = 앵커 아래). 자리가 없으면 반대편으로 뒤집고 화면 안으로 민다.
 * 콤팩트 폭(< 600dp)에서는 [compactAdaptation] = Sheet 면 [HigSheet](detent medium/large)로 적응한다(HIG).
 * 바깥 탭/뒤로가기/Esc = [onDismissRequest]. [content] 둘레에는 iOS 와 같이 13.5dp 안쪽 여백이 더해진다(콘텐츠 자체 여백은 호출 측).
 * [glassTint] 는 팝오버 글래스 면에 적용되고 [content] 하위 트리에 [LocalHigGlassTint] 로 제공된다.
 */
@Composable
fun HigPopover(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    anchor: HigAnchor,
    modifier: Modifier = Modifier,
    arrowEdge: PopoverEdge = PopoverEdge.Top,
    width: Dp = Dp.Unspecified,
    compactAdaptation: PopoverCompactAdaptation = PopoverCompactAdaptation.Sheet,
    glassTint: HigGlassTint = HigTheme.glassTint,
    content: @Composable () -> Unit,
) = CompositionLocalProvider(LocalHigGlassTint provides glassTint) {
    PopoverHost(visible, onDismissRequest, anchor, modifier, arrowEdge, width, compactAdaptation, content)
}

/** 틴트 강도 인자가 없는 0.2.x 바이너리 호환 시그니처. */
@Deprecated("glassTint 인자를 받는 HigPopover 를 사용", level = DeprecationLevel.HIDDEN)
@Composable
fun HigPopover(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    anchor: HigAnchor,
    modifier: Modifier = Modifier,
    arrowEdge: PopoverEdge = PopoverEdge.Top,
    width: Dp = Dp.Unspecified,
    compactAdaptation: PopoverCompactAdaptation = PopoverCompactAdaptation.Sheet,
    content: @Composable () -> Unit,
) = HigPopover(visible, onDismissRequest, anchor, modifier, arrowEdge, width, compactAdaptation, HigTheme.glassTint, content)

@Composable
private fun PopoverHost(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    anchor: HigAnchor,
    modifier: Modifier,
    arrowEdge: PopoverEdge,
    width: Dp,
    compactAdaptation: PopoverCompactAdaptation,
    content: @Composable () -> Unit,
) {
    val inset: @Composable () -> Unit = { Box(Modifier.padding(PopoverMetrics.ContentInset.dp)) { content() } }
    val windowWidthDp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp().value }
    if (!usesPopover(windowWidthDp, compactAdaptation)) {
        if (visible) {
            val state = rememberHigSheetState(SheetDetent.Medium, listOf(SheetDetent.Medium, SheetDetent.Large))
            HigSheet(state, onDismissRequest, modifier) { inset() }
        }
        return
    }
    val presence = rememberPresence(visible, MotionToken.PopoverOpen, MotionToken.PopoverClose)
    val arrow = remember { mutableStateOf<PopoverArrow?>(null) }
    HigOverlay(presence.registered, onDismissRequest, scrim = null, dismissOnScrimTap = true) {
        PopoverPositioner(anchor.placedBounds, arrowEdge, { arrow.value = it }) {
            PopoverCard(modifier.then(if (width != Dp.Unspecified) Modifier.width(width) else Modifier), presence.progress, arrowEdge, { arrow.value }, inset)
        }
    }
}

@Composable
internal fun PopoverCard(
    modifier: Modifier,
    progress: Float,
    edge: PopoverEdge,
    arrow: () -> PopoverArrow? = { null },
    content: @Composable () -> Unit,
) {
    val arrowColor = HigMaterials.surface(HigMaterial.GlassPopover, HigTheme.colors.isDark).compositeOver(LocalHigBackground.current)
    val origin = when (edge) {
        PopoverEdge.Top -> TransformOrigin(0.5f, 0f)
        PopoverEdge.Bottom -> TransformOrigin(0.5f, 1f)
        PopoverEdge.Leading -> TransformOrigin(0f, 0.5f)
        PopoverEdge.Trailing -> TransformOrigin(1f, 0.5f)
    }
    Box(
        modifier
            .graphicsLayer {
                val s = 0.9f + 0.1f * progress
                scaleX = s; scaleY = s; transformOrigin = origin
            }
            .higFadeBleed { progress }
            .drawWithCache {
                val path = arrow()?.let { popoverArrowPath(it, size) }
                onDrawWithContent {
                    if (path != null) drawPopoverArrow(path, null)
                    drawContent()
                    if (path != null) drawPopoverArrow(path, arrowColor)
                }
            }
            .higElevationShadow(40.dp, RoundedCornerShape(PopoverMetrics.Radius.dp), PopoverShadow, PopoverShadow)
            .higPanel(HigGlassShape.Rounded(PopoverMetrics.Radius.dp), HigMaterial.GlassPopover)
            .semantics { isTraversalGroup = true },
    ) { content() }
}

/** 오버레이 전체 크기 안에 [content] 를 창 좌표 [anchor] 기준으로 놓는다. [anchor] 가 null 이면 가운데. */
@Composable
internal fun PopoverPositioner(anchor: Rect?, edge: PopoverEdge, onArrow: (PopoverArrow?) -> Unit = {}, content: @Composable () -> Unit) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    var origin by remember { mutableStateOf(Offset.Zero) }
    Layout(content, Modifier.windowInsetsPadding(WindowInsets.safeDrawing).fillMaxSize().onGloballyPositioned { origin = it.positionInWindow() }) { ms, c ->
        val margin = PopoverMetrics.Margin.dp.toPx()
        val child = ms.first().measure(c.copy(minWidth = 0, minHeight = 0, maxWidth = (c.maxWidth - 2 * margin).roundToInt().coerceAtLeast(0), maxHeight = (c.maxHeight - 2 * margin).roundToInt().coerceAtLeast(0)))
        val size = Size(child.width.toFloat(), child.height.toFloat())
        val container = Size(c.maxWidth.toFloat(), c.maxHeight.toFloat())
        val at = if (anchor == null) {
            onArrow(null)
            IntOffset(((container.width - size.width) / 2).roundToInt(), ((container.height - size.height) / 2).roundToInt())
        } else {
            val local = anchor.translate(-origin)
            val placed = placePopover(local, size, container, edge, rtl, margin, PopoverMetrics.Gap.dp.toPx())
            val r = placed.rect
            onArrow(popoverArrow(local, r, placed.edge, rtl, PopoverMetrics.ArrowInset.dp.toPx()))
            IntOffset(r.left.roundToInt(), r.top.roundToInt())
        }
        layout(c.maxWidth, c.maxHeight) { child.place(at) }
    }
}

/** 상자 변 바깥으로 솟은 둥근 끝 화살표 윤곽. 밑변은 상자 안쪽으로 1dp 겹쳐 이음매가 비치지 않는다. */
internal fun Density.popoverArrowPath(arrow: PopoverArrow, size: Size): Path {
    val h = PopoverMetrics.ArrowHeight.dp.toPx()
    val half = PopoverMetrics.ArrowWidth.dp.toPx() / 2f
    val overlap = 1.dp.toPx()
    val a = arrow.along
    fun at(u: Float, v: Float): Offset = when (arrow.side) {
        PopoverArrowSide.Top -> Offset(a + u, -v)
        PopoverArrowSide.Bottom -> Offset(a + u, size.height + v)
        PopoverArrowSide.Left -> Offset(-v, a + u)
        PopoverArrowSide.Right -> Offset(size.width + v, a + u)
    }
    return Path().apply {
        moveTo(at(-half, -overlap))
        lineTo(at(-half, 0f))
        cubicTo(at(-half * 0.45f, 0f), at(-half * 0.2f, h), at(0f, h))
        cubicTo(at(half * 0.2f, h), at(half * 0.45f, 0f), at(half, 0f))
        lineTo(at(half, -overlap))
        close()
    }
}

/** [path] 를 [color] 로 채운다. [color] 가 null 이면 상자 뒤에 깔 번진 그림자만 그린다. */
internal fun DrawScope.drawPopoverArrow(path: Path, color: Color?) {
    if (color != null) {
        drawPath(path, color)
        return
    }
    for (spread in ArrowShadowSpreads) drawPath(path, PopoverShadow.copy(alpha = ArrowShadowAlpha), style = Stroke(spread.dp.toPx(), join = StrokeJoin.Round))
}

private val ArrowShadowSpreads = listOf(12f, 9f, 6f, 3f)
private const val ArrowShadowAlpha = 0.015f

private fun Path.moveTo(p: Offset) = moveTo(p.x, p.y)

private fun Path.lineTo(p: Offset) = lineTo(p.x, p.y)

private fun Path.cubicTo(c1: Offset, c2: Offset, p: Offset) = cubicTo(c1.x, c1.y, c2.x, c2.y, p.x, p.y)
