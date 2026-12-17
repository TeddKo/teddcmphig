package io.tedd.cmp.hig.components.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import io.tedd.cmp.hig.components.foundation.higFadeBleed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.tedd.cmp.hig.components.foundation.HigGlassShape
import io.tedd.cmp.hig.components.selection.highlightedIndex
import io.tedd.cmp.hig.components.selection.shownThumbPosition
import io.tedd.cmp.hig.components.foundation.HigIcon
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalGlassEdgeVeil
import io.tedd.cmp.hig.components.foundation.LocalGlassSource
import io.tedd.cmp.hig.components.foundation.LocalHigBackground
import io.tedd.cmp.hig.components.foundation.ControlGlass
import io.tedd.cmp.hig.components.foundation.ControlGlassBox
import io.tedd.cmp.hig.components.foundation.LocalScrollReporter
import io.tedd.cmp.hig.components.foundation.HigGlassMaterial
import io.tedd.cmp.hig.components.foundation.HigGlassTint
import io.tedd.cmp.hig.components.foundation.LocalHigGlassTint
import io.tedd.cmp.hig.components.foundation.higGlass
import io.tedd.cmp.hig.components.foundation.step
import io.tedd.cmp.hig.components.foundation.higGlassSurface
import io.tedd.cmp.hig.components.foundation.higLog
import io.tedd.cmp.hig.components.foundation.GlassBlack
import io.tedd.cmp.hig.components.foundation.GlassWhite
import androidx.compose.ui.graphics.BlendMode
import io.tedd.cmp.hig.components.foundation.ZeroProgress
import io.tedd.cmp.hig.components.foundation.drawPressGlow
import io.tedd.cmp.hig.components.foundation.chipReach
import io.tedd.cmp.hig.components.foundation.higLens
import io.tedd.cmp.hig.components.foundation.bleedLayout
import io.tedd.cmp.hig.components.foundation.rememberOwnReach
import io.tedd.cmp.hig.components.foundation.trackRootBounds
import io.tedd.cmp.hig.components.foundation.rememberLensProgress
import io.tedd.cmp.hig.components.foundation.rememberLocalGlassSources
import io.tedd.cmp.hig.components.foundation.rememberPressGlow
import io.tedd.cmp.hig.components.foundation.trackPressGlow
import io.tedd.cmp.hig.components.glass.GlassPresets
import io.tedd.cmp.hig.tokens.material.HigMaterial
import io.tedd.cmp.hig.tokens.material.HigMaterials
import io.tedd.cmp.hig.glass.model.GlassSources
import io.tedd.cmp.hig.glass.model.GlassSpec
import io.tedd.cmp.hig.glass.model.SourceLayer
import io.tedd.cmp.hig.glass.node.glass
import io.tedd.cmp.hig.glass.node.rememberGlassWindowHold
import io.tedd.cmp.hig.glass.snapshot.GlassWindowHold
import io.tedd.cmp.hig.glass.source.glassSource
import io.tedd.cmp.hig.glass.source.glassSourceVolatile
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import io.tedd.cmp.hig.components.foundation.rememberControlGlass
import io.tedd.cmp.hig.components.status.HigBadge
import io.tedd.cmp.hig.icons.HigGlyph
import io.tedd.cmp.hig.tokens.type.HigTypography
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.icons.SymbolWeight
import io.tedd.cmp.hig.tokens.motion.MotionToken
import io.tedd.cmp.hig.tokens.type.HigTextStyle
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** 탭 선언 범위. [badge] 가 null 이 아니면 아이콘 오른쪽 위에 빨강 배지(빈 문자열이면 점). */
interface HigTabBarScope {
    fun item(icon: HigGlyph, selectedIcon: HigGlyph, label: String, badge: String? = null)
    fun item(icon: HigGlyph, label: String, badge: String? = null) = item(icon, icon, label, badge)
}

/** 트레일링 분리 원형 검색 탭. 선택 인덱스 = 일반 탭 수. */
class HigSearchTab(val label: String = "Search", val icon: HigGlyph = HigIcons.Search)

internal class HigTab(val icon: HigGlyph, val selectedIcon: HigGlyph, val label: String, val badge: String?)

private class TabCollector : HigTabBarScope {
    val items = mutableListOf<HigTab>()
    override fun item(icon: HigGlyph, selectedIcon: HigGlyph, label: String, badge: String?) { items += HigTab(icon, selectedIcon, label, badge) }
}

/** 측정 단계의 항목 폭(px)을 제스처가 읽도록 넘기는 비상태 홀더. */
internal class TabLayoutInfo { var widths: IntArray = IntArray(0); var trackInsetPx = 0; var totalPx = 0 }

/**
 * iOS 26 탭 바(`TabView`): 하단 안전 영역 위에 떠 있는 글래스 캡슐 플래터(402 폭에서 290x62)와 선택 렌즈. 렌즈는 누르면 커지고(G3)
 * 끌면 손가락을 따라가며 놓은 위치의 탭을 선택하고 스프링으로 정착한다. 탭 비활성/숨김은 없다(HIG). 항목 5개 초과는 디버그 경고.
 * [searchTab] 이 있으면 트레일링에 분리된 62 원형 플래터, 선택 인덱스는 `items 수`. [minimizeOnScroll] 이면 아래로 스크롤 시 선택 탭 아이콘만 남는
 * 48 캡슐로 줄고(위로 스크롤·탭하면 복원) [accessory] 는 줄어든 캡슐 오른쪽으로 옮겨진다. 스크롤은 [LocalScrollReporter] 를 읽는다.
 * 구조는 Kyant 의 하단 탭과 같다: 실제 탭 줄 위에 칩이 맨 위로 그려지고, 칩 렌즈는 페이지와 사본 줄(알파 0 의 완전한 글래스 바 + 강조색 항목)을 읽으며, 항목은 각자 중심 기준으로 눌림 진행도에 따라 커진다.
 * 끌기 누적 이동에 따라 바·사본·칩이 함께 최대 2 까지 밀리고(손가락이 끝을 넘으면 렌즈만 6~9 더 밀림) 놓으면 스프링(감쇠 1, 강성 300)으로 복귀하며, 눌린 플래터는 폭 기준 16 만큼 균일 확대됨.
 * 최소화 전이는 iOS 26.5 실측 감쇠비 1 스프링이며, 검색 플래터는 48 원으로 줄어 트레일링에 남는다. 복원 전이 시간은 미측정이라 같은 스프링을 쓴다.
 *
 * @param windowInsets 하단 인셋. 플래터가 화면 아래에서 21 떨어지도록 모자란 만큼 바 높이에 더하고 넘치는 만큼 아래로 내린다.
 * @param glassTint 탭 바 플래터·선택 렌즈 글래스에 적용하고 [accessory]·[items] 하위 트리 전체에 [LocalHigGlassTint] 로 제공하는 틴트 강도.
 */
@Composable
fun HigTabBar(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    minimizeOnScroll: Boolean = false,
    accessory: (@Composable () -> Unit)? = null,
    searchTab: HigSearchTab? = null,
    windowInsets: WindowInsets = WindowInsets.safeDrawing,
    glassTint: HigGlassTint = HigTheme.glassTint,
    items: HigTabBarScope.() -> Unit,
) = CompositionLocalProvider(LocalHigGlassTint provides glassTint) {
    TabBarContent(selectedIndex, onSelect, modifier, minimizeOnScroll, accessory, searchTab, windowInsets, items)
}

/** 틴트 강도 인자가 없는 0.2.x 바이너리 호환 시그니처. */
@Deprecated("glassTint 인자를 받는 HigTabBar 를 사용", level = DeprecationLevel.HIDDEN)
@Composable
fun HigTabBar(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    minimizeOnScroll: Boolean = false,
    accessory: (@Composable () -> Unit)? = null,
    searchTab: HigSearchTab? = null,
    windowInsets: WindowInsets = WindowInsets.safeDrawing,
    items: HigTabBarScope.() -> Unit,
) = HigTabBar(selectedIndex, onSelect, modifier, minimizeOnScroll, accessory, searchTab, windowInsets, HigTheme.glassTint, items)

@Composable
private fun TabBarContent(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier,
    minimizeOnScroll: Boolean,
    accessory: (@Composable () -> Unit)?,
    searchTab: HigSearchTab?,
    windowInsets: WindowInsets,
    items: HigTabBarScope.() -> Unit,
) {
    val tabs = TabCollector().apply(items).items
    val count = tabs.size
    require(count >= 1) { "탭은 1개 이상이어야 합니다" }
    LaunchedEffect(count) { if (tabCountExceedsGuideline(count)) higLog("HigTabBar: 탭 ${count}개 - 5개 이하 권장") }
    val total = count + if (searchTab != null) 1 else 0
    val searchSelected = searchTab != null && selectedIndex == count

    val motion = HigTheme.motion
    val haptics = HigTheme.haptics
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val reporter = LocalScrollReporter.current
    var mstate by remember { mutableStateOf(TabMinimizeState()) }
    LaunchedEffect(reporter, minimizeOnScroll) {
        if (!minimizeOnScroll || reporter == null) { mstate = TabMinimizeState(); return@LaunchedEffect }
        var prev = reporter.offsetPx
        var generation = reporter.sourceGeneration
        snapshotFlow { Triple(reporter.offsetPx, reporter.isScrolledPastTop, reporter.sourceGeneration) }.collect { (o, past, g) ->
            val delta = tabScrollDelta(o, prev, g == generation, density.density)
            prev = o
            generation = g
            mstate = mstate.onScroll(delta, atTop = !past)
        }
    }
    val m by animateFloatAsState(if (mstate.minimized) 1f else 0f, spring(1f, TabBarMetrics.MinimizeStiffness))
    var pressed by remember { mutableStateOf(false) }
    val chipShown by animateFloatAsState(if (searchSelected && !pressed) 0f else 1f, spring(1f, TabBarMetrics.MinimizeStiffness))

    val insetBottom = with(density) { windowInsets.getBottom(density).toDp().value }
    val extra = tabBarBottomExtra(insetBottom)
    val drop = tabBarDropBelowInset(insetBottom)
    val movableAccessory = remember(accessory) { accessory?.let { a -> movableContentOf { a() } } }

    val anim = remember { Animatable(selectedIndex.coerceAtMost(count - 1).toFloat()) }
    var dragging by remember { mutableStateOf(false) }
    var dragPos by remember { mutableFloatStateOf(0f) }
    var handoff by remember { mutableStateOf<Float?>(null) }
    var settleKey by remember { mutableIntStateOf(0) }
    val currentSelected by rememberUpdatedState(selectedIndex)
    val currentOnSelect by rememberUpdatedState(onSelect)
    val info = remember { TabLayoutInfo() }
    fun position(): Float = shownThumbPosition(dragging, dragPos, handoff, anim.value)

    fun commit(index: Int) {
        if (index == currentSelected || index !in 0 until total) return
        haptics.selection()
        currentOnSelect(index)
    }
    LaunchedEffect(selectedIndex, settleKey, dragging) {
        if (dragging) return@LaunchedEffect
        handoff?.let { anim.snapTo(it); handoff = null }
        anim.animateTo(selectedIndex.coerceAtMost(count - 1).toFloat(), motion.spec(MotionToken.Selection))
    }
    val hold = rememberGlassWindowHold()
    val lens = rememberLensProgress(pressed, hold) { snapshotFlow { anim.isRunning }.first { !it } }
    val dragHighlight by remember { derivedStateOf { highlightedIndex(dragging, dragPos, currentSelected) } }
    val glow = rememberPressGlow()
    val glass = rememberControlGlass()
    val panelO = remember { mutableFloatStateOf(0f) }
    var panelHeld by remember { mutableStateOf(false) }
    val lensExcess = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(panelHeld) {
        if (panelHeld || (panelO.floatValue == 0f && lensExcess.floatValue == 0f)) return@LaunchedEffect
        launch { Animatable(panelO.floatValue).animateTo(0f, spring(1f, 300f, 0.5f)) { panelO.floatValue = value } }
        Animatable(lensExcess.floatValue).animateTo(0f, spring(1f, 300f, 0.5f)) { lensExcess.floatValue = value }
    }

    BoxWithConstraints(modifier.fillMaxWidth().padding(bottom = extra.dp).offset(y = drop.dp)) {
        val maxWidthPx by rememberUpdatedState(constraints.maxWidth.toFloat())
        val panelShift = remember(density) { { tabPanelOffset(panelO.floatValue, maxWidthPx, density.density) } }
        val platterLayer = remember(panelShift) {
            val block: GraphicsLayerScope.() -> Unit = {
                val s = tabPlatterScale(lens.value, size.width, this.density)
                scaleX = s
                scaleY = s
                translationX = panelShift()
            }
            block
        }
        val fullPlatter = tabPlatterWidth(maxWidth.value, searchTab != null)
        val platterW = tabBarLerp(fullPlatter, TabBarMetrics.MinimizedSize, m)
        val platterH = tabBarLerp(TabBarMetrics.PlatterHeight, TabBarMetrics.MinimizedSize, m)
        val margin = tabBarLerp(TabBarMetrics.SideMargin, TabBarMetrics.MinimizedMargin, m)
        val inline = m > 0.5f
        Column(Modifier.fillMaxWidth(), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(TabBarMetrics.SearchGap.dp)) {
            if (movableAccessory != null && !inline) {
                Box(
                    Modifier.padding(horizontal = TabBarMetrics.SideMargin.dp).fillMaxWidth().height(AccessoryHeight.dp)
                        .higFadeBleed { 1f - m }.higGlass(HigGlassShape.Capsule),
                    contentAlignment = Alignment.Center,
                ) { movableAccessory() }
            }
            Row(
                Modifier.fillMaxWidth().height(TabBarMetrics.PlatterHeight.dp).padding(horizontal = margin.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val platterModifier = Modifier
                    .tabBarGlass(hold, { glow.g }, { tabChipCenter(info, position(), rtl) }, platterLayer)
                    .then(if (m > 0.001f) Modifier.clip(RoundedCornerShape(percent = 50)) else Modifier)
                val gestures = if (inline) {
                    Modifier.pointerInput(Unit) { detectTapGestures { mstate = mstate.expand() } }
                } else {
                    Modifier
                        .pointerInput(rtl) {
                            detectTapGestures { p ->
                                info.widths.takeIf { it.size == count }?.let { commit(tabIndexAt(p.x - info.trackInsetPx, it, rtl)) }
                            }
                        }
                        .pointerInput(rtl, count) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val widths = info.widths.takeIf { it.size == count } ?: return@awaitEachGesture
                                pressed = true
                                val trackW = widths.sum()
                                val rect = io.tedd.cmp.hig.components.selection.segmentRect(anim.value, widths)
                                val centerX = rect.left + rect.width / 2f
                                val startX = if (rtl) trackW - centerX else centerX
                                var sum = 0f
                                val slop = awaitHorizontalTouchSlopOrCancellation(down.id) { c, over -> c.consume(); sum += over }
                                if (slop != null) {
                                    val o0 = panelO.floatValue
                                    panelHeld = true
                                    panelO.floatValue = o0 + sum
                                    dragPos = tabDragPosition(startX + sum, widths, rtl)
                                    lensExcess.floatValue = tabLensExcess(startX + sum, widths, rtl)
                                    dragging = true
                                    horizontalDrag(slop.id) { c ->
                                        sum += c.positionChange().x
                                        panelO.floatValue = o0 + sum
                                        dragPos = tabDragPosition(startX + sum, widths, rtl)
                                        lensExcess.floatValue = tabLensExcess(startX + sum, widths, rtl)
                                        c.consume()
                                    }
                                    panelHeld = false
                                    val target = tabIndexAt(startX + sum, widths, rtl)
                                    handoff = dragPos
                                    dragging = false
                                    commit(target)
                                    settleKey++
                                }
                                pressed = false
                            }
                        }
                }
                TabBarBody(
                    tabs = tabs, glass = glass, info = info, fullPlatterDp = fullPlatter, minimize = { m },
                    position = { position() }, lens = { lens.value }, hold = hold,
                    highlighted = if (searchSelected) -1 else dragHighlight, chipAlpha = { chipShown },
                    selectedForMinimize = selectedIndex.coerceAtMost(count - 1), onSelect = { commit(it) }, total = total,
                    modifier = Modifier.size(platterW.dp, platterH.dp).trackPressGlow(glow).then(gestures),
                    platterModifier = platterModifier,
                    panelShift = panelShift,
                    lensOver = { tabLensOvershoot(lensExcess.floatValue, density.density) },
                )
                if (movableAccessory != null && inline) {
                    Box(
                        Modifier.padding(horizontal = TabBarMetrics.SearchGap.dp).weight(1f).height(AccessoryHeight.dp)
                            .higFadeBleed { m }.higGlass(HigGlassShape.Capsule),
                        contentAlignment = Alignment.Center,
                    ) { movableAccessory() }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (searchTab != null) {
                    SearchPlatter(
                        searchTab, searchSelected, total, { commit(count) },
                        Modifier.size(tabBarLerp(TabBarMetrics.SearchSize, TabBarMetrics.MinimizedSize, m).dp),
                    )
                }
            }
        }
    }
}

private const val AccessoryHeight = 48f

/** 사본 소스를 플래터 바깥으로 넓히는 여백(dp). 사본 플래터의 바깥 그림자(반경 13·아래 10)가 소스에 기록돼 렌즈 띠가 그림자 위 페이지를 읽도록 한다. */
private const val TabSourceBleed = 24f

@Composable
private fun SearchPlatter(tab: HigSearchTab, selected: Boolean, total: Int, onClick: () -> Unit, modifier: Modifier) {
    val colors = HigTheme.colors
    Box(
        modifier.higGlassSurface(HigGlassShape.Circle, HigGlassMaterial.Regular, null, null, null, HigMaterials.barSurface(colors.isDark))
            .semantics(mergeDescendants = true) {
                role = Role.Tab
                this.selected = selected
                contentDescription = tab.label
                collectionItemInfo = CollectionItemInfo(0, 1, total - 1, 1)
            }
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Box(Modifier.size((TabBarMetrics.SearchSize - 2 * TabBarMetrics.LensInset).dp).drawBehind { drawCircle(if (colors.isDark) TabPillDark else TabPillLight) })
        HigIcon(tab.icon, null, size = 28.dp, tint = if (selected) colors.accent else colors.label, weight = SymbolWeight.Regular)
    }
}

/**
 * 상태 없는 그리기부. 스냅샷 시험이 위치·렌즈·최소화 진행도를 고정해 부른다.
 * 사본 줄은 눌림 진행도가 바뀔 때마다 소스 에포크를 올리는 격리 층 안에 둔다. GL 경로는 소스를 에포크가 바뀔 때만 다시 기록하므로, 항목 배율·사본 플래터 값이 그래픽 층 람다로만 바뀌면 칩 렌즈가 눌림 직전의 낡은 사본(배율 1.0)을 읽는다.
 * 글래스가 켜져 있으면 플래터 글래스([platterModifier])·사본 줄·칩이 같은 좌표의 형제 층이라, 칩이 플래터 글래스의 모서리 마스크에 잘리지 않고 눌림으로 플래터 밖까지 커진 채 보임.
 */
@Composable
internal fun TabBarBody(
    tabs: List<HigTab>,
    glass: ControlGlass,
    info: TabLayoutInfo?,
    fullPlatterDp: Float,
    minimize: () -> Float,
    position: () -> Float,
    lens: () -> Float,
    highlighted: Int,
    chipAlpha: () -> Float = { 1f },
    selectedForMinimize: Int,
    onSelect: (Int) -> Unit,
    total: Int,
    modifier: Modifier = Modifier,
    hold: GlassWindowHold? = null,
    platterModifier: Modifier = Modifier,
    panelShift: () -> Float = { 0f },
    lensOver: () -> Float = { 0f },
) {
    val colors = HigTheme.colors
    val count = tabs.size
    val platterColor = if (colors.isDark) colors.secondarySystemBackground else colors.systemBackground
    val pillColor = if (colors.isDark) TabPillDark else TabPillLight
    val typography = HigTheme.typography
    val bodyRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val acc = HigTheme.accessibility
    val glassOn = !acc.reduceTransparency && LocalGlassSource.current != null
    val edgeVeil = LocalGlassEdgeVeil.current
    val tintStep = LocalHigGlassTint.current.step
    val chipSpec = remember(tintStep) { tabChipSpec(tintStep) }
    val lensReady = remember { mutableStateOf(false) }
    val copyScale: () -> Float = { 1f + (TabCopyScale - 1f) * lens().coerceIn(0f, 1f) }
    val chip: @Composable () -> Unit = {
        Box(
            Modifier.higFadeBleed { (1f - minimize()) * chipAlpha() }.higLens(
                spec = chipSpec, progress = { lens().coerceIn(0f, 1f) }, hold = hold, fill = pillColor,
                surface = { pi ->
                    val corner = CornerRadius(size.minDimension / 2f)
                    drawRoundRect(if (colors.isDark) GlassWhite else GlassBlack, cornerRadius = corner, alpha = GlassPresets.chipSurfaceAlpha(pi) * chipAlpha())
                    drawRoundRect(GlassBlack, cornerRadius = corner, alpha = GlassPresets.tabChipPressedVeilAlpha(pi) * chipAlpha())
                },
                layerBlock = {
                    val l = lens().coerceIn(0f, 1f)
                    val widths = info?.widths
                    val platterPx = (info?.totalPx ?: 0).toFloat()
                    if (info != null && widths != null && widths.isNotEmpty() && platterPx > 0f) {
                        val left = tabChipLeft(position(), widths, info.trackInsetPx, bodyRtl, platterPx, size.width, TabBarMetrics.LensInset * density * (1f - l), lensOver())
                        val t = tabChipLayer(
                            tabPlatterScale(l, platterPx, density), size.width, size.height,
                            TabBarMetrics.PressGrow * density * l, left + size.width / 2f, platterPx / 2f,
                        )
                        scaleX = t.scaleX
                        scaleY = t.scaleY
                        translationX = t.translationX
                    }
                },
                overlay = glass.track, pageExtra = edgeVeil?.source,
                container = glass.bounds, reachOf = ::chipReach, outputReady = lensReady,
            ),
        )
    }
    val chipOutside = glassOn
    val platterScaleLayer: GraphicsLayerScope.() -> Unit = {
        val s = tabPlatterScale(lens(), size.width, density)
        scaleX = s
        scaleY = s
    }
    CompositionLocalProvider(LocalHigBackground provides platterColor) {
        Box(modifier.selectableGroup().semantics { collectionInfo = CollectionInfo(rowCount = 1, columnCount = total) }) {
            val wide: @Composable (Modifier, Boolean, @Composable BoxScope.() -> Unit) -> Unit = { extra, dropIcons, content ->
                Box(Modifier.fillMaxSize().wrapContentSize(Alignment.CenterStart, unbounded = true)) {
                    Box(
                        Modifier.requiredSize(fullPlatterDp.dp, TabBarMetrics.PlatterHeight.dp)
                            .graphicsLayer {
                                val m = minimize()
                                if (m > 0f) {
                                    val pitch = tabPitch(fullPlatterDp, count) * density
                                    val cx = TabBarMetrics.TrackInset * density + pitch * (selectedForMinimize + 0.5f)
                                    val shift = (cx - TabBarMetrics.MinimizedSize * density / 2f) * m
                                    translationX = if (bodyRtl) shift else -shift
                                    if (dropIcons) translationY = TabBarMetrics.MinimizedIconDrop * density * m
                                }
                            }
                            .then(extra),
                        content = content,
                    )
                }
            }
            Box(Modifier.matchParentSize().then(platterModifier)) {
                wide(Modifier, true) {
                    TabLayout(
                        tabs, info, minimize, position, selectedForMinimize, copy = false,
                        chip = if (chipOutside) null else chip, chipAbove = false,
                        lens = lens,
                        itemModifier = { i ->
                            Modifier.semantics(mergeDescendants = true) {
                                role = Role.Tab
                                selected = i == highlighted
                                collectionItemInfo = CollectionItemInfo(0, 1, i, 1)
                                onClick { onSelect(i); true }
                            }
                        },
                    ) { i, tab ->
                        val isSelected = i == highlighted
                        TabItemFace(tab, isSelected, if (isSelected) colors.accent else colors.label, typography, minimize)
                    }
                }
            }
            Box(Modifier.matchParentSize().graphicsLayer { translationX = panelShift() }) {
                wide(Modifier.trackRootBounds(glass.bounds), true) {
                    Box(
                        Modifier.matchParentSize().clearAndSetSemantics { }.graphicsLayer { alpha = 0f }.bleedLayout(TabSourceBleed.dp).glassSource(glass.track),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.requiredSize(fullPlatterDp.dp, TabBarMetrics.PlatterHeight.dp).glassSourceVolatile(glass.track).drawBehind { lens() }) {
                            Box(Modifier.matchParentSize().tabCopyGlass(hold, lens, platterScaleLayer))
                            Box(Modifier.matchParentSize().graphicsLayer(platterScaleLayer)) {
                                TabLayout(tabs, info, minimize, position, selectedForMinimize, copy = true) { _, tab ->
                                    TabItemFace(tab, true, colors.accent, typography, minimize, copyScale)
                                }
                            }
                        }
                    }
                }
            }
            if (chipOutside) {
                Box(Modifier.matchParentSize().graphicsLayer { translationX = panelShift() }) {
                    wide(Modifier, false) {
                        TabLayout(
                            tabs, info, minimize, position, selectedForMinimize, copy = true,
                            chip = chip, chipAbove = true, chipOnly = true, lens = lens, overshoot = lensOver,
                        ) { _, _ -> }
                    }
                }
            }
        }
    }
}

/** 탭 사본 항목 배율: 플래터 배율(폭 기준 16dp 성장)과 곱해 iOS 26.5 실측(아이콘 75 -> 92px, 라벨 70 -> 85px, 약 1.23배)이 되도록 눌림 진행도에 따라 항목이 자기 중심 기준 1.15배로 커진다. */
private const val TabCopyScale = 1.15f

/** 칩 중심 x(px, 플래터 안 시각 좌표). 항목 폭이 아직 측정되지 않았으면 0. */
internal fun tabChipCenter(info: TabLayoutInfo, position: Float, rtl: Boolean): Float {
    val widths = info.widths
    if (widths.isEmpty()) return 0f
    val rect = io.tedd.cmp.hig.components.selection.segmentRect(position, widths)
    val cx = info.trackInsetPx + rect.left + rect.width / 2f
    return if (rtl) info.totalPx - cx else cx
}

/** 항목의 아이콘·라벨·배지. 바 항목과 탭 사본이 같은 얼굴을 쓴다. [scale] 은 항목 자기 중심 기준 배율(사본 전용). */
@Composable
private fun BoxScope.TabItemFace(
    tab: HigTab, selected: Boolean, tint: Color, typography: HigTypography, minimize: () -> Float, scale: (() -> Float)? = null,
) {
    Column(
        Modifier.padding(top = 6.dp).then(if (scale == null) Modifier else Modifier.graphicsLayer { val s = scale(); scaleX = s; scaleY = s }),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.height(28.dp), contentAlignment = Alignment.Center) {
            HigIcon(if (selected) tab.selectedIcon else tab.icon, null, size = TabBarMetrics.IconSize.dp, tint = tint)
        }
        Box(Modifier.padding(top = 1.dp).graphicsLayer { alpha = 1f - minimize() }) {
            BasicText(
                tab.label,
                style = typography[HigTextStyle.Caption2].copy(
                    fontSize = TabBarMetrics.LabelSp.sp, lineHeight = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    color = tint, textAlign = TextAlign.Center,
                ),
                maxLines = 1, overflow = TextOverflow.Clip,
            )
        }
    }
    if (tab.badge != null) {
        HigBadge(
            tab.badge.takeIf { it.isNotEmpty() },
            Modifier.align(Alignment.TopCenter).offset(x = 11.dp, y = 4.dp).graphicsLayer { alpha = 1f - minimize() },
        )
    }
}

/**
 * 항목 줄 배치(측정·배치). [copy] 가 false 면 항목 폭을 [info] 에 기록한다. [chip] 이 있으면 [chipAbove] 에 따라 항목 위(true, 글래스 렌즈)
 * 또는 아래(false, 불투명 폴백 알약)에 그린다. [chipOnly] 면 항목 없이 칩만 배치한다(칩을 플래터 글래스 바깥 형제 층에 둘 때). 칩 위치는 [position]·[lens] 에서 읽는다. 사본([copy] = true)은 같은 배치로 항목만 그린다.
 */
@Composable
private fun TabLayout(
    tabs: List<HigTab>,
    info: TabLayoutInfo?,
    minimize: () -> Float,
    position: () -> Float,
    selectedForMinimize: Int,
    copy: Boolean,
    chip: (@Composable () -> Unit)? = null,
    chipAbove: Boolean = true,
    lens: (() -> Float)? = null,
    chipOnly: Boolean = false,
    overshoot: () -> Float = { 0f },
    itemModifier: (Int) -> Modifier = { Modifier },
    item: @Composable BoxScope.(Int, HigTab) -> Unit,
) {
    val count = tabs.size
    Layout(
        modifier = Modifier.fillMaxSize(),
        content = {
            if (chip != null && !chipAbove) chip()
            if (!chipOnly) tabs.forEachIndexed { i, tab ->
                Box(
                    Modifier.graphicsLayer { alpha = if (i == selectedForMinimize) 1f else 1f - minimize() }.then(itemModifier(i)),
                    contentAlignment = Alignment.TopCenter,
                ) { item(i, tab) }
            }
            if (chip != null && chipAbove) chip()
        },
    ) { measurables, constraints ->
        val total = constraints.maxWidth
        val trackInset = (TabBarMetrics.TrackInset * density).roundToInt()
        val widths = tabWidths(total, count, trackInset)
        if (!copy) {
            info?.widths = widths
            info?.trackInsetPx = trackInset
            info?.totalPx = total
        }
        val rtl = layoutDirection == LayoutDirection.Rtl
        val h = constraints.maxHeight
        val chipIndex = if (chip == null) -1 else if (chipAbove) measurables.size - 1 else 0
        val itemStart = if (chip != null && !chipAbove) 1 else 0
        val items = if (chipOnly) emptyList() else (0 until count).map { i -> measurables[itemStart + i].measure(Constraints.fixed(widths[i], h)) }
        val l = (lens?.invoke() ?: 0f).coerceIn(0f, 1f)
        val rect = io.tedd.cmp.hig.components.selection.segmentRect(position(), widths)
        val lensW = (rect.width + TabBarMetrics.LensOverhang * density).roundToInt()
        val lensH = (TabBarMetrics.LensHeight * density).roundToInt()
        val chipP = if (chipIndex >= 0) measurables[chipIndex].measure(Constraints.fixed(lensW, lensH)) else null
        layout(total, h) {
            fun placeChip() {
                if (chipP == null) return
                val lensInset = TabBarMetrics.LensInset * density * (1f - l)
                chipP.place(tabChipLeft(position(), widths, trackInset, rtl, total.toFloat(), lensW.toFloat(), lensInset, overshoot()).roundToInt(), (h - lensH) / 2)
            }
            if (!chipAbove) placeChip()
            var left = trackInset
            items.forEachIndexed { i, p ->
                p.place(if (rtl) total - left - widths[i] else left, 0)
                left += widths[i]
            }
            if (chipAbove) placeChip()
        }
    }
}

/**
 * 플래터·사본 글래스가 읽는 소스 목록. 하단 스크롤 에지 가림막이 있으면 페이지 바로 위에 겹쳐, 화면에서 바 뒤 페이지가 에지로 옅어진 모습을 읽는다(없으면 [rememberLocalGlassSources] 와 같다).
 * 가림막은 쓰는 쪽이 등록해야 스캐폴드가 기록하므로 여기서 등록·해제한다.
 */
@Composable
private fun rememberTabSources(): GlassSources? {
    val base = rememberLocalGlassSources()
    val veil = LocalGlassEdgeVeil.current
    DisposableEffect(veil) {
        veil?.let { it.users++ }
        onDispose { veil?.let { it.users-- } }
    }
    return remember(base, veil) {
        if (base == null || veil == null) base
        else GlassSources(listOf(base.layers.first(), SourceLayer(veil.source, null)) + base.layers.drop(1), base.base)
    }
}

/** 탭 바 플래터 글래스(F17 탭 바): 면색과 칩 중심 눌림 광을 `surface` 에 그리고 [layer] 로 플래터 배율을 적용하되 그림자는 배율을 따르지 않고 정지 크기로 둔다(iOS 는 눌려도 그림자가 변하지 않음). 투명도 줄이기는 불투명, 대비 증가는 굴절 끔 + 윤곽선. */
@Composable
private fun Modifier.tabBarGlass(hold: GlassWindowHold?, glowG: () -> Float, chipCenter: () -> Float, layer: GraphicsLayerScope.() -> Unit): Modifier {
    val acc = HigTheme.accessibility
    val colors = HigTheme.colors
    val sources = rememberTabSources()
    val dark = colors.isDark
    val capsule = RoundedCornerShape(percent = 50)
    val own = rememberOwnReach()
    val base = if (acc.increaseContrast) this.border(1.dp, colors.opaqueSeparator, capsule) else this
    if (acc.reduceTransparency || sources == null) return base.graphicsLayer(layer).background(HigMaterials.opaque(HigMaterial.GlassPanel, dark), capsule)
    val flat = acc.increaseContrast
    val step = LocalHigGlassTint.current.step
    val spec = rememberTabPlatterSpec(flat, step, dark)
    val surfaceColor = remember(dark) { HigMaterials.barSurface(dark) }
    val currentGlow by rememberUpdatedState(glowG)
    val currentCenter by rememberUpdatedState(chipCenter)
    val surface = remember(surfaceColor) {
        val block: DrawScope.() -> Unit = {
            drawRect(surfaceColor)
            drawPressGlow(currentGlow(), Offset(currentCenter(), size.height / 2f), GlassPresets.TabPlatterPressGlowAlpha)
        }
        block
    }
    return base.then(own.modifier).glass(sources, ZeroProgress, { spec }, layerBlock = layer, reach = own.reach, hold = hold, surface = surface, staticShadow = true)
}

/**
 * 사본 줄의 글래스 플래터(Kyant 사본 줄과 같은 완전한 바): 블러·채도·눌림 진행도에 따른 렌즈·면색을 가진다. 칩 렌즈가 페이지와 함께 읽는 알파 0 층 안에 놓인다.
 * 투명도 줄이기 또는 소스 없음이면 불투명 면색, 대비 증가면 렌즈를 끈다.
 */
@Composable
private fun Modifier.tabCopyGlass(hold: GlassWindowHold?, lens: () -> Float, layer: GraphicsLayerScope.() -> Unit): Modifier {
    val acc = HigTheme.accessibility
    val dark = HigTheme.colors.isDark
    val sources = rememberTabSources()
    val capsule = RoundedCornerShape(percent = 50)
    val own = rememberOwnReach()
    if (acc.reduceTransparency || sources == null) return this.background(HigMaterials.opaque(HigMaterial.GlassPanel, dark), capsule)
    val flat = acc.increaseContrast
    val step = LocalHigGlassTint.current.step
    val spec = rememberTabCopySpec(flat, step, dark)
    val surfaceColor = remember(dark) { HigMaterials.barSurface(dark) }
    val currentLens by rememberUpdatedState(lens)
    val progress = remember { { currentLens().coerceIn(0f, 1f) } }
    val surface = remember(surfaceColor) {
        val block: DrawScope.() -> Unit = {
            drawRect(surfaceColor)
            drawRect(GlassWhite.copy(alpha = GlassPresets.TabPlatterPressGlowAlpha * progress()), blendMode = BlendMode.Screen)
        }
        block
    }
    val currentLayer by rememberUpdatedState(layer)
    val layerBlock = remember { val block: GraphicsLayerScope.() -> Unit = { currentLayer(this) }; block }
    return this.then(own.modifier).glass(sources, progress, spec, layerBlock = layerBlock, reach = own.reach, hold = hold, surface = surface, staticShadow = true, sourceOnly = true)
}

/** 탭 바 플래터 스펙을 [flat]·[step]·[dark] 가 바뀔 때만 다시 만들어 기억. 실행 중 테마·틴트 전환에 따라가도록 키를 고정한다. */
@Composable
internal fun rememberTabPlatterSpec(flat: Boolean, step: Int, dark: Boolean): GlassSpec =
    remember(flat, step, dark) {
        GlassPresets.tabBar(step, dark).let { if (flat) it.copy(body = it.body.copy(lens = null)) else it }
    }

/** 탭 바 사본 스펙 함수를 [flat]·[step]·[dark] 가 바뀔 때만 다시 만들어 기억. */
@Composable
internal fun rememberTabCopySpec(flat: Boolean, step: Int, dark: Boolean): (Float) -> GlassSpec? =
    remember(flat, step, dark) { tabCopySpec(step, dark, flat) }

/** 눌림 진행도 pi 별 탭 칩 글래스 스펙(pi 0 이하는 없음): 틴트 단계 [step] 반영. */
internal fun tabChipSpec(step: Int): (Float) -> GlassSpec? = { pi -> if (pi <= 0f) null else GlassPresets.tabChip(pi, step) }

/** 눌림 진행도 pi 별 사본 플래터 글래스 스펙: 틴트 단계 [step] 반영, [flat](대비 증가)이면 렌즈 제거. */
internal fun tabCopySpec(step: Int, dark: Boolean, flat: Boolean): (Float) -> GlassSpec? =
    { pi -> GlassPresets.tabCopy(pi, step, dark).let { if (flat) it.copy(body = it.body.copy(lens = null)) else it } }

private val TabPillLight = Color(0xFFEBEBED)
private val TabPillDark = Color(0xFF414142)
