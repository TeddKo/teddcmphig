package io.tedd.cmp.hig.components.selection

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.tedd.cmp.hig.components.foundation.ControlGlass
import io.tedd.cmp.hig.components.foundation.ControlGlassBox
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.GlassBlack
import io.tedd.cmp.hig.components.foundation.LocalGlassSource
import io.tedd.cmp.hig.components.foundation.LocalHigBackground
import io.tedd.cmp.hig.glass.source.glassSnapshotExcluded
import io.tedd.cmp.hig.glass.body.glassLensFadeCrossover
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.source.glassSourceVolatile
import androidx.compose.ui.unit.IntRect
import io.tedd.cmp.hig.components.foundation.chipReach
import io.tedd.cmp.hig.components.foundation.higLens
import io.tedd.cmp.hig.components.foundation.lensShown
import io.tedd.cmp.hig.components.foundation.rememberLensProgress
import io.tedd.cmp.hig.components.glass.GlassPresets
import io.tedd.cmp.hig.glass.model.GlassSpec
import io.tedd.cmp.hig.glass.node.rememberGlassWindowHold
import io.tedd.cmp.hig.glass.snapshot.GlassWindowHold
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.RoundRect
import io.tedd.cmp.hig.components.foundation.higTouchTarget
import io.tedd.cmp.hig.components.foundation.rememberControlGlass
import io.tedd.cmp.hig.icons.HigGlyph
import io.tedd.cmp.hig.icons.SymbolScale
import io.tedd.cmp.hig.icons.SymbolWeight
import io.tedd.cmp.hig.tokens.motion.MotionToken
import io.tedd.cmp.hig.tokens.type.HigTextStyle
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

/** 세그먼트 선언 범위. 한 컨트롤 안에서 텍스트와 아이콘 세그먼트를 섞을 수 없다(HIG). */
interface HigSegmentScope {
    fun segment(text: String)
    fun segment(icon: ImageVector, contentDescription: String)
    fun segment(glyph: HigGlyph, contentDescription: String) =
        segment(glyph.imageVector(SymbolWeight.Regular, SymbolScale.Medium), contentDescription)
}

internal class HigSegment(val text: String?, val icon: ImageVector?, val contentDescription: String?)

private class SegmentCollector : HigSegmentScope {
    val items = mutableListOf<HigSegment>()
    override fun segment(text: String) { items += HigSegment(text, null, null) }
    override fun segment(icon: ImageVector, contentDescription: String) { items += HigSegment(null, icon, contentDescription) }
}

/** 측정 단계에서 계산한 세그먼트 폭을 제스처가 읽도록 넘기는 비상태 홀더. */
internal class SegmentLayoutInfo { var widths: IntArray = IntArray(0) }

/**
 * iOS 26 UISegmentedControl(`Picker(...).pickerStyle(.segmented)`). 높이 32 캡슐 트랙에 흰 필(2dp 인셋)이 선택 세그먼트를 가리킨다.
 * 필을 누르거나 끌면 글래스 렌즈로 커지고(G3), 손가락을 따라 이동한 뒤 놓은 위치의 세그먼트를 선택하며 스프링으로 정착한다.
 * 폭은 [modifier] 가 정하고(기본: 부모 폭), 세그먼트는 균등 폭이거나 [proportionalWidths] 로 내용 폭에 비례한다.
 *
 * @param segments `segment(text)` 또는 `segment(icon, contentDescription)` 를 선언. 두 종류 혼합 금지, 최소 2개.
 */
@Composable
fun HigSegmentedControl(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    proportionalWidths: Boolean = false,
    segments: HigSegmentScope.() -> Unit,
) {
    val items = SegmentCollector().apply(segments).items
    require(items.size >= 2) { "세그먼트는 2개 이상이어야 합니다" }
    require(items.all { it.text != null } || items.all { it.icon != null }) { "텍스트와 아이콘 세그먼트를 섞을 수 없습니다" }
    val count = items.size

    val motion = HigTheme.motion
    val haptics = HigTheme.haptics
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val info = remember { SegmentLayoutInfo() }

    val anim = remember { Animatable(selectedIndex.toFloat()) }
    var pressed by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    var dragPos by remember { mutableFloatStateOf(0f) }
    var handoff by remember { mutableStateOf<Float?>(null) }
    var settleKey by remember { mutableIntStateOf(0) }
    val currentSelected by rememberUpdatedState(selectedIndex)
    val currentOnSelect by rememberUpdatedState(onSelect)

    fun commit(index: Int) {
        if (index == currentSelected || index !in 0 until count) return
        haptics.selection()
        currentOnSelect(index)
    }

    LaunchedEffect(selectedIndex, settleKey, dragging) {
        if (dragging) return@LaunchedEffect
        handoff?.let { anim.snapTo(it); handoff = null }
        anim.animateTo(selectedIndex.toFloat(), motion.spec(MotionToken.Selection))
    }
    val hold = rememberGlassWindowHold()
    val lens = rememberLensProgress(pressed, hold) { snapshotFlow { anim.isRunning }.first { !it } }
    val highlighted by remember { derivedStateOf { highlightedIndex(dragging, dragPos, currentSelected) } }

    val glass = rememberControlGlass()
    val gestures = if (enabled) {
        Modifier
            .pointerInput(rtl) {
                detectTapGestures { p -> info.widths.takeIf { it.size == count }?.let { commit(segmentIndexAt(p.x, it, rtl)) } }
            }
            .pointerInput(rtl, count) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val widths = info.widths.takeIf { it.size == count } ?: return@awaitEachGesture
                    pressed = true
                    val rect = segmentRect(anim.value, widths)
                    val centerX = rect.left + rect.width / 2f
                    val startX = if (rtl) widths.sum() - centerX else centerX
                    var sum = 0f
                    val slop = awaitHorizontalTouchSlopOrCancellation(down.id) { c, over -> c.consume(); sum += over }
                    if (slop != null) {
                        dragPos = segmentPosition(startX + sum, widths, rtl)
                        dragging = true
                        horizontalDrag(slop.id) { c ->
                            sum += c.positionChange().x
                            dragPos = segmentPosition(startX + sum, widths, rtl)
                            c.consume()
                        }
                        val target = segmentIndexAt(startX + sum, widths, rtl)
                        handoff = dragPos
                        dragging = false
                        commit(target)
                        settleKey++
                    }
                    pressed = false
                }
            }
    } else {
        Modifier
    }

    SegmentedBody(
        items = items,
        glass = glass,
        position = { shownThumbPosition(dragging, dragPos, handoff, anim.value) },
        highlighted = highlighted,
        lens = { lens.value },
        enabled = enabled,
        proportionalWidths = proportionalWidths,
        info = info,
        onSelect = { commit(it) },
        modifier = modifier.then(gestures).higTouchTarget(),
        hold = hold,
    )
}

/** 상태 없는 그리기부. 스냅샷 시험이 위치·렌즈 진행도를 고정해 부른다. */
@Composable
internal fun SegmentedBody(
    items: List<HigSegment>,
    glass: ControlGlass,
    position: () -> Float,
    highlighted: Int,
    lens: () -> Float,
    enabled: Boolean,
    proportionalWidths: Boolean,
    modifier: Modifier = Modifier,
    info: SegmentLayoutInfo? = null,
    onSelect: (Int) -> Unit = {},
    hold: GlassWindowHold? = null,
) {
    val colors = HigTheme.colors
    val trackColor = colors.tertiaryFill
    val pillColor = if (colors.isDark) SegmentedPillDark else Color.White
    val count = items.size
    val densityScale = LocalDensity.current.density
    val background = LocalHigBackground.current
    val glassOn = !HigTheme.accessibility.reduceTransparency && LocalGlassSource.current != null
    val lensReady = remember { mutableStateOf(false) }
    val sink = info ?: remember { SegmentLayoutInfo() }
    ControlGlassBox(
        glass,
        modifier.fillMaxWidth().height(SegmentedMetrics.TrackHeightDp.dp)
            .graphicsLayer { alpha = if (enabled) 1f else SegmentedMetrics.DisabledAlpha }
            .selectableGroup()
            .semantics { collectionInfo = CollectionInfo(rowCount = 1, columnCount = count) },
        source = {
            Box(
                Modifier.fillMaxSize().padding(SourceBleed).glassSourceVolatile(glass.track).drawBehind {
                    val corner = CornerRadius(size.height / 2)
                    drawRoundRect(background, cornerRadius = corner)
                    drawRoundRect(trackColor, cornerRadius = corner)
                },
            ) {
                Layout(
                    modifier = Modifier.fillMaxSize(),
                    content = {
                        Box(
                            Modifier.glassSnapshotExcluded().drawBehind {
                                val alpha = if (glassOn) segmentPillAlpha(lensReady.value, lens().coerceIn(0f, 1f), lensFadeCrossover) else 1f
                                drawRoundRect(pillColor, cornerRadius = CornerRadius(size.height / 2), alpha = alpha)
                            },
                        )
                        items.forEachIndexed { i, item ->
                            SegmentLabel(item, i, i == highlighted, enabled, onSelect, overlay = false, hidden = glassOn)
                        }
                    },
                ) { measurables, constraints ->
                    val total = constraints.maxWidth
                    val labels = measurables.drop(1)
                    val pad = (LabelPaddingDp * density).roundToInt() * 2
                    val content = if (proportionalWidths) IntArray(count) { labels[it].maxIntrinsicWidth(Int.MAX_VALUE) + pad } else null
                    val widths = segmentWidths(total, count, content)
                    sink.widths = widths
                    val rtl = layoutDirection == LayoutDirection.Rtl
                    val h = constraints.maxHeight
                    val placeables = labels.mapIndexed { i, m -> m.measure(Constraints.fixed(widths[i], h)) }
                    val pill = pillBounds(widths, position(), total, h, (SegmentedMetrics.PillInsetDp * density).roundToInt(), rtl)
                    val base = measurables[0].measure(Constraints.fixed(pill.width, pill.height))
                    layout(total, h) {
                        base.place(pill.left, pill.top)
                        var left = 0
                        placeables.forEachIndexed { i, p ->
                            p.place(if (rtl) total - left - widths[i] else left, 0)
                            left += widths[i]
                        }
                    }
                }
            }
        },
    ) {
        if (glassOn) {
            Layout(
                modifier = Modifier.matchParentSize(),
                content = {
                    Box(
                        Modifier.higLens(
                            spec = SegmentChipSpec, progress = { lens().coerceIn(0f, 1f) }, hold = hold, fill = pillColor,
                            surface = { pi ->
                                drawRect(GlassBlack, alpha = GlassPresets.chipPressedVeilAlpha(pi))
                                drawLensMarginTint(pillColor, pi, densityScale)
                            },
                            layerBlock = {
                                val l = lens().coerceIn(0f, 1f)
                                scaleX = segmentLensScale(l, size.width, SegmentedMetrics.LensGrowWidthDp, density)
                                scaleY = segmentLensScale(l, size.height, SegmentedMetrics.LensGrowHeightDp, density)
                                if (lensFadeCrossover) alpha = lensFadeAlpha(l)
                            },
                            overlay = glass.track,
                            container = glass.bounds, reachOf = ::chipReach, outputReady = lensReady,
                        ),
                    )
                },
            ) { measurables, constraints ->
                val total = constraints.maxWidth
                val h = constraints.maxHeight
                val rtl = layoutDirection == LayoutDirection.Rtl
                val pill = pillBounds(sink.widths, position(), total, h, (SegmentedMetrics.PillInsetDp * density).roundToInt(), rtl)
                val chip = measurables[0].measure(Constraints.fixed(pill.width, pill.height))
                layout(total, h) { chip.place(pill.left, pill.top) }
            }
        }
        if (glassOn) {
            Layout(
                modifier = Modifier.matchParentSize(),
                content = {
                    items.forEachIndexed { i, item ->
                        SegmentLabel(item, i, i == highlighted, enabled, onSelect, overlay = true, hidden = false)
                    }
                },
            ) { measurables, constraints ->
                val total = constraints.maxWidth
                val h = constraints.maxHeight
                val rtl = layoutDirection == LayoutDirection.Rtl
                val widths = sink.widths.takeIf { it.size == count } ?: segmentWidths(total, count)
                val placeables = measurables.mapIndexed { i, m -> m.measure(Constraints.fixed(widths[i], h)) }
                layout(total, h) {
                    var left = 0
                    placeables.forEachIndexed { i, p ->
                        p.place(if (rtl) total - left - widths[i] else left, 0)
                        left += widths[i]
                    }
                }
            }
        }
    }
}

/**
 * 세그먼트 라벨 한 칸. 렌즈가 있을 때는 소스 쪽 사본([overlay] false)을 투명([hidden])하게 두고 치수 계산에만 쓰며,
 * 렌즈 위에 얹은 사본([overlay] true)이 선명한 글자와 접근성 의미를 맡는다.
 */
@Composable
private fun SegmentLabel(item: HigSegment, index: Int, isSelected: Boolean, enabled: Boolean, onSelect: (Int) -> Unit, overlay: Boolean, hidden: Boolean) {
    val typography = HigTheme.typography
    val label = HigTheme.colors.label
    val semanticsModifier = if (hidden) {
        Modifier.clearAndSetSemantics { }
    } else {
        Modifier.semantics(mergeDescendants = true) {
            role = Role.Tab
            selected = isSelected
            collectionItemInfo = CollectionItemInfo(0, 1, index, 1)
            item.contentDescription?.let { contentDescription = it }
            if (!enabled) disabled()
            onClick { onSelect(index); true }
        }
    }
    Box(
        (if (hidden) Modifier.graphicsLayer { alpha = 0f } else Modifier).then(semanticsModifier),
        contentAlignment = Alignment.Center,
    ) {
        if (item.text != null) {
            BasicText(
                item.text,
                style = typography[HigTextStyle.Footnote].copy(
                    fontSize = SegmentedMetrics.LabelSizeSp.sp, lineHeight = 16.sp,
                    fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal,
                    color = label, textAlign = TextAlign.Center,
                ),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        } else if (item.icon != null) {
            Image(
                rememberVectorPainter(item.icon), null,
                Modifier.size(SegmentedMetrics.IconSizeDp.dp),
                colorFilter = ColorFilter.tint(label),
            )
        }
    }
}

/** 필의 트랙 안 경계(px). 세그먼트 영역 [position] 에서 [inset] 만큼 안쪽이며 RTL 이면 좌우를 뒤집는다. 폭이 아직 측정되지 않았으면 빈 경계. */
private fun pillBounds(widths: IntArray, position: Float, total: Int, height: Int, inset: Int, rtl: Boolean): IntRect {
    if (widths.isEmpty()) return IntRect.Zero
    val rect = segmentRect(position, widths)
    val w = (rect.width - 2 * inset).roundToInt().coerceAtLeast(0)
    val h = (height - 2 * inset).coerceAtLeast(0)
    val centerX = rect.left + rect.width / 2f
    val visualCenter = if (rtl) total - centerX else centerX
    val left = (visualCenter - w / 2f).roundToInt()
    return IntRect(left, (height - h) / 2, left + w, (height - h) / 2 + h)
}

/** 렌즈 노드 좌표에서 필 자리(배율의 역수만큼 안쪽)를 뺀 돌출 띠를 [color] 로 [SegmentedMetrics.LensMarginTintAlpha]·[pi] 만큼 밝힌다. */
private fun DrawScope.drawLensMarginTint(color: Color, pi: Float, density: Float) {
    if (pi <= 0f) return
    val sx = segmentLensScale(pi, size.width, SegmentedMetrics.LensGrowWidthDp, density)
    val sy = segmentLensScale(pi, size.height, SegmentedMetrics.LensGrowHeightDp, density)
    val dx = size.width * (1f - 1f / sx) / 2f
    val dy = size.height * (1f - 1f / sy) / 2f
    val inner = Path().apply {
        addRoundRect(RoundRect(dx, dy, size.width - dx, size.height - dy, CornerRadius((size.height - 2 * dy) / 2f)))
    }
    clipPath(inner, ClipOp.Difference) {
        drawRect(color, alpha = SegmentedMetrics.LensMarginTintAlpha * pi)
    }
}

private val SegmentChipSpec: (Float) -> GlassSpec? = { pi -> if (pi <= 0f) null else GlassPresets.segmentChip(pi) }

private const val LabelPaddingDp = 12f

/** 렌즈 진행도가 이 값에 이르기 전에는 렌즈를 투명하게 섞어, 뒤에서 되살아나는 필과 이어 붙이는 구간. */
private const val LensFadeInSpan = 0.6f

/** [LensFadeInSpan] 교차 페이드를 쓰는 경로(Android API 33 미만) 여부. 그 밖의 경로는 렌즈 알파 1 로 기존 모양 유지. */
@OptIn(ExperimentalGlassApi::class)
private val lensFadeCrossover: Boolean get() = glassLensFadeCrossover

/** 필 알파. [crossover] 이면 렌즈 출력이 한 프레임 늦게 그려져도 비지 않도록 항상 1 로 두고 렌즈가 덮게 하며, 아니면 `1 - lensShown`. */
internal fun segmentPillAlpha(outputReady: Boolean, l: Float, crossover: Boolean): Float =
    if (crossover) 1f else 1f - lensShown(outputReady, l)

/** 진행도 [l] 에서 렌즈 알파. 렌즈 안은 필이 빠진 트랙이라 작고 테두리가 약한 초기 렌즈가 필을 덮으면 빈 프레임처럼 보이므로 [LensFadeInSpan] 까지 천천히 올림. */
internal fun lensFadeAlpha(l: Float): Float = (l / LensFadeInSpan).coerceIn(0f, 1f)

/** [ControlGlassBox] 기본 bleed 와 같아야 트랙이 컨트롤 크기와 일치한다. */
private val SourceBleed = 12.dp

private val SegmentedPillDark = Color(0xFF5A5A5F)
