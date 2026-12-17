package io.tedd.cmp.hig.components.presentation

import androidx.compose.foundation.background
import io.tedd.cmp.hig.components.foundation.step
import io.tedd.cmp.hig.components.foundation.LocalHigGlassTint
import io.tedd.cmp.hig.components.foundation.HigGlassTint
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import io.tedd.cmp.hig.components.adaptive.LocalHigFold
import io.tedd.cmp.hig.components.adaptive.higOcclusionInsets
import io.tedd.cmp.hig.components.adaptive.sheetHorizontalBounds
import io.tedd.cmp.hig.components.adaptive.verticalGap
import io.tedd.cmp.hig.components.foundation.HigGlassShape
import io.tedd.cmp.hig.tokens.material.HigMaterial
import io.tedd.cmp.hig.tokens.material.HigMaterials
import io.tedd.cmp.hig.components.foundation.LocalOverlayHost
import io.tedd.cmp.hig.components.foundation.HigOverlay
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.glass.model.GlassSpec
import io.tedd.cmp.hig.glass.node.PrewarmGlassShapes
import io.tedd.cmp.hig.glass.node.glass
import io.tedd.cmp.hig.glass.node.rememberGlassWindowHold
import io.tedd.cmp.hig.glass.snapshot.GlassWindowHold
import io.tedd.cmp.hig.glass.source.GlassSource
import io.tedd.cmp.hig.glass.source.rememberGlassSource
import io.tedd.cmp.hig.components.foundation.LocalGlassExport
import io.tedd.cmp.hig.components.foundation.ZeroProgress
import io.tedd.cmp.hig.components.foundation.rememberHoldBox
import io.tedd.cmp.hig.components.foundation.rememberLocalGlassSources
import io.tedd.cmp.hig.components.foundation.RootBounds
import io.tedd.cmp.hig.components.foundation.sheetReach
import io.tedd.cmp.hig.components.foundation.trackRootBounds
import io.tedd.cmp.hig.components.glass.GlassPresets
import io.tedd.cmp.hig.components.glass.RadiiSpecMemo
import io.tedd.cmp.hig.components.foundation.press
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal val SheetSideInset = 8.dp
internal val SheetBottomInset = 8.dp
internal val SheetFloatingRadius = 48.dp
internal val SheetLargeTopRadius = 38.dp
internal val SheetLargeBottomRadius = 62.dp
internal val SheetGrabberWidth = 36.dp
internal val SheetGrabberHeight = 5.dp
internal val SheetGrabberTop = 5.dp
internal val SheetHeaderHeight = 56.dp

/** 등장·해제 중 높이가 0 에 가까워도 내용은 이 높이 이상으로 측정(0 높이 글래스 그리기 방지), 보이는 영역은 노드 경계로 자른다. */
internal val SheetMinContentHeight = 160.dp

/** 헤더 슬롯 정렬. `Modifier.leading()` 은 취소, `title()` 은 제목, `trailing()` 은 완료 위치. */
interface HigSheetHeaderScope : BoxScope {
    fun Modifier.leading(): Modifier
    fun Modifier.title(): Modifier
    fun Modifier.trailing(): Modifier
}

private class HeaderScopeImpl(private val box: BoxScope) : HigSheetHeaderScope, BoxScope by box {
    override fun Modifier.leading(): Modifier = with(box) { align(Alignment.CenterStart) }
    override fun Modifier.title(): Modifier = with(box) { align(Alignment.Center) }
    override fun Modifier.trailing(): Modifier = with(box) { align(Alignment.CenterEnd) }
}

@Composable
fun rememberHigSheetState(
    initial: SheetDetent? = SheetDetent.Medium,
    detents: List<SheetDetent> = listOf(SheetDetent.Medium, SheetDetent.Large),
): HigSheetState = remember { HigSheetState(initial, detents) }

/** 떠 있음(1) -> Large(0) 에 따른 모서리: 위 48 -> 38, 아래 48 -> 62(iOS 26.5 실측). */
internal fun sheetShape(floating: Float, flush: Boolean = false) = RoundedCornerShape(
    topStart = lerp(SheetLargeTopRadius, SheetFloatingRadius, floating), topEnd = lerp(SheetLargeTopRadius, SheetFloatingRadius, floating),
    bottomEnd = if (flush) 0.dp else lerp(SheetLargeBottomRadius, SheetFloatingRadius, floating),
    bottomStart = if (flush) 0.dp else lerp(SheetLargeBottomRadius, SheetFloatingRadius, floating),
)

/**
 * 바텀 시트(SwiftUI `.sheet` + `presentationDetents`, UISheetPresentationController).
 * 구성에 들어오면 등장하고, 아래로 끌어 닫기·스크림 탭·뒤로가기·[HigSheetState.hide] 가 끝나면 [onDismissRequest] 가 불린다
 * (호출부가 구성에서 뺀다). [dismissible] 이 false 면 해제 시도는 [onDismissAttempt] 로만 전달된다.
 *
 * 면: 떠 있는 detent 는 글래스, Large 로 갈수록 불투명 `systemBackground`. iOS 26.5 실측으로 배경 화면은 축소되지 않고 스크림은 일정(라이트 20% / 다크 48%).
 * 내부 스크롤러와는 NestedScroll 로 연동한다(위로 끌면 시트가 먼저 커지고, 맨 위에서 아래로 끌면 시트가 내려감).
 * 키보드가 뜨면 가장 큰 detent 로 자동 확장하고 닫히면 복귀한다.
 *
 * @param glassTint 시트 면 글래스에 적용하고 [header]·[content] 하위 트리 전체에 [LocalHigGlassTint] 로 제공하는 틴트 강도.
 * @param modal 오버레이 호스트가 항상 뒤 화면을 막으므로 false 는 스크림과 스크림 탭 해제만 없앤다(뒤 화면 상호작용은 미지원).
 * @param topInset Large 상단 여백. null 이면 시스템 상태 바.
 * @param windowInsets 시스템 영역. 하단(내비게이션 바·홈 인디케이터)은 콘텐츠가 피하고, 면(배경)은 화면 가장자리까지 이어지며 떠 있는 detent 의 하단 여백(8dp)만큼은 인셋에서 뺀다. 키보드가 보이면 키보드 패딩이 대신한다.
 *   좌우는 시트 면 자체가 피한다. 기본값은 좌우 가장자리 occlusion(수직 바 등)을 포함하며, 세로 division(힌지)이 있으면 떠 있는 detent 는 더 넓은 한 페인에만 놓인다(Large 로 갈수록 전체 폭).
 */
@Composable
fun HigSheet(
    state: HigSheetState,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    showGrabber: Boolean = state.detents.size > 1,
    dismissible: Boolean = true,
    modal: Boolean = true,
    onDismissAttempt: () -> Unit = {},
    topInset: Dp? = null,
    windowInsets: WindowInsets = WindowInsets.navigationBars.union(higOcclusionInsets()),
    grabberDescription: String = "Resize sheet",
    glassTint: HigGlassTint = HigTheme.glassTint,
    header: (@Composable HigSheetHeaderScope.() -> Unit)? = null,
    content: @Composable () -> Unit,
) = CompositionLocalProvider(LocalHigGlassTint provides glassTint) {
    SheetHost(state, onDismissRequest, modifier, showGrabber, dismissible, modal, onDismissAttempt, topInset, windowInsets, grabberDescription, header, content)
}

/** 틴트 강도 인자가 없는 0.2.x 바이너리 호환 시그니처. */
@Deprecated("glassTint 인자를 받는 HigSheet 를 사용", level = DeprecationLevel.HIDDEN)
@Composable
fun HigSheet(
    state: HigSheetState,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    showGrabber: Boolean = state.detents.size > 1,
    dismissible: Boolean = true,
    modal: Boolean = true,
    onDismissAttempt: () -> Unit = {},
    topInset: Dp? = null,
    windowInsets: WindowInsets = WindowInsets.navigationBars.union(higOcclusionInsets()),
    grabberDescription: String = "Resize sheet",
    header: (@Composable HigSheetHeaderScope.() -> Unit)? = null,
    content: @Composable () -> Unit,
) = HigSheet(state, onDismissRequest, modifier, showGrabber, dismissible, modal, onDismissAttempt, topInset, windowInsets, grabberDescription, HigTheme.glassTint, header, content)

@Composable
private fun SheetHost(
    state: HigSheetState,
    onDismissRequest: () -> Unit,
    modifier: Modifier,
    showGrabber: Boolean,
    dismissible: Boolean,
    modal: Boolean,
    onDismissAttempt: () -> Unit,
    topInset: Dp?,
    windowInsets: WindowInsets,
    grabberDescription: String,
    header: (@Composable HigSheetHeaderScope.() -> Unit)?,
    content: @Composable () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val currentOnDismiss by rememberUpdatedState(onDismissRequest)
    val currentOnAttempt by rememberUpdatedState(onDismissAttempt)
    var presented by remember { mutableStateOf(false) }

    SideEffect {
        state.scope = scope
        state.dismissible = dismissible
        state.onDismissAttempt = currentOnAttempt
    }
    val requestDismiss: () -> Unit = {
        if (dismissible) scope.launch { state.hide() } else currentOnAttempt()
    }

    LaunchedEffect(state.current, presented) {
        if (presented && state.current == null) currentOnDismiss()
    }

    HigOverlay(
        visible = true,
        onDismissRequest = requestDismiss,
        scrim = null,
        dismissOnScrimTap = false,
        imePadding = false,
    ) {
        SheetBody(
            state, modifier, topInset, windowInsets, modal, showGrabber, dismissible, requestDismiss, grabberDescription,
            onPresented = { presented = true }, header, content,
        )
    }
}

@Composable
private fun SheetBody(
    state: HigSheetState,
    modifier: Modifier,
    topInset: Dp?,
    windowInsets: WindowInsets,
    modal: Boolean,
    showGrabber: Boolean,
    dismissible: Boolean,
    requestDismiss: () -> Unit,
    grabberDescription: String,
    onPresented: () -> Unit,
    header: (@Composable HigSheetHeaderScope.() -> Unit)?,
    content: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val dark = HigTheme.colors.isDark
    val motion = HigTheme.motion
    val scope = rememberCoroutineScope()
    val hold = rememberGlassWindowHold()
    val holdBox = rememberHoldBox()
    val exportSource = rememberGlassSource(HigTheme.colors.systemBackground)
    val statusTop = WindowInsets.statusBars.getTop(density).toFloat()
    val inset = topInset?.let { with(density) { it.toPx() } } ?: statusTop
    val ime = WindowInsets.ime
    val flush = WindowInsets.tappableElement.getBottom(density) > 0
    val bottomGap = if (flush) 0.dp else SheetBottomInset
    val imeVisible by remember(density, ime) { derivedStateOf { ime.getBottom(density) > 0 } }
    SideEffect { state.motion = motion }

    val fold = LocalHigFold.current
    val layoutDirection = LocalLayoutDirection.current
    var originX by remember { mutableFloatStateOf(0f) }
    val containerBounds = remember { RootBounds() }
    BoxWithConstraints(Modifier.fillMaxSize().onGloballyPositioned { originX = it.positionInWindow().x }.trackRootBounds(containerBounds)) {
        val container = constraints.maxHeight.toFloat()
        val containerW = constraints.maxWidth.toFloat()
        fun Density.horizontal(floating: Float) = sheetHorizontalBounds(
            containerW, windowInsets.getLeft(this, layoutDirection).toFloat(), windowInsets.getRight(this, layoutDirection).toFloat(),
            fold.verticalGap(originX, containerW), floating, layoutDirection == LayoutDirection.Rtl,
        )
        val metrics = remember(state.detents, container, inset, density.density) {
            val pairs = state.detents.map { it to SheetMath.resolve(it, container, inset, density.density) }
                .distinctBy { it.second }.sortedBy { it.second }
            SheetMetrics(container, inset, pairs.map { it.first }, pairs.map { it.second })
        }
        var ready by remember { mutableStateOf(false) }
        LaunchedEffect(metrics) {
            state.metrics = metrics
            if (ready) state.snapToCurrent()
        }
        LaunchedEffect(Unit) {
            state.metrics = metrics
            state.presentTo(if (state.initial in metrics.detents) state.initial else metrics.detents.first())
            ready = true
            onPresented()
        }

        var imeExpanded by remember { mutableStateOf(false) }
        var previousIndex by remember { mutableStateOf(0) }
        LaunchedEffect(imeVisible, ready) {
            if (!ready) return@LaunchedEffect
            val m = state.metrics ?: return@LaunchedEffect
            val cur = m.detents.indexOf(state.current)
            if (imeVisible) {
                val t = SheetMath.imeTarget(true, cur, m.detents.lastIndex)
                if (t != cur) { previousIndex = cur; imeExpanded = true; state.animateToInternal(m.detents[t], 0f) }
            } else {
                SheetMath.imeRestore(imeExpanded, previousIndex)?.let { imeExpanded = false; state.animateToInternal(m.detents[it], 0f) }
            }
        }

        val connection = remember(state) { SheetNestedScroll(state) }
        val drag = rememberDraggableState { state.dragBy(-it) }

        if (modal) {
            val host = checkNotNull(LocalOverlayHost.current)
            val scrimAlpha = remember(state, metrics, dark) {
                derivedStateOf { (SheetMath.scrim(state.heightPx, metrics.heights.first(), dark) * 255f).roundToInt() / 255f }
            }
            DisposableEffect(host, state, metrics, dark) {
                val scrim: () -> Float = { scrimAlpha.value }
                host.externalScrims += scrim
                onDispose { host.externalScrims -= scrim }
            }
            Box(
                Modifier.fillMaxSize()
                    .pointerInput(requestDismiss) { detectTapGestures { requestDismiss() } }
                    .clearAndSetSemantics { },
            )
        }

        Box(
            modifier.align(Alignment.BottomCenter)
                .absoluteOffset {
                    val h = horizontal(floating(state, metrics))
                    IntOffset(((h.start + h.end) / 2f - containerW / 2f).roundToInt(), -(bottomGap * floating(state, metrics)).roundToPx())
                }
                .layout { m, c ->
                    val f = floating(state, metrics)
                    val side = (SheetSideInset * f).roundToPx()
                    val bottom = (bottomGap * f).roundToPx()
                    val span = horizontal(f)
                    val w = (span.size.roundToInt() - 2 * side).coerceAtLeast(0)
                    val h = (state.heightPx - bottom).roundToInt().coerceAtLeast(0)
                    val p = m.measure(Constraints.fixed(w, maxOf(h, SheetMinContentHeight.roundToPx())))
                    layout(w, h) { p.place(0, 0) }
                }
                .clipSheetBounds()
                .nestedScroll(connection)
                .draggable(
                    drag, Orientation.Vertical,
                    onDragStarted = { holdBox.press(hold) },
                    onDragStopped = {
                        val token = holdBox.take()
                        try {
                            state.endDrag(-it)
                            state.awaitSettle()
                        } finally {
                            token?.release()
                        }
                    },
                ),
        ) {
            SheetSurface(state, metrics, flush, exportSource, hold, containerBounds, containerW)
            CompositionLocalProvider(LocalGlassExport provides exportSource) {
                Column(Modifier.fillMaxSize().graphicsLayer { shape = sheetShape(floating(state, metrics), flush); clip = true }) {
                    if (header != null) {
                        Box(Modifier.fillMaxWidth().height(SheetHeaderHeight).padding(horizontal = 16.dp)) { HeaderScopeImpl(this).header() }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth().sheetBottomInset(state, metrics, windowInsets, imeVisible, bottomGap).imePadding()) { content() }
                }
            }
            if (showGrabber) {
                val color = HigTheme.colors.systemGray3
                Box(
                    Modifier.align(Alignment.TopCenter).size(64.dp, 24.dp)
                        .clickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button) {
                            state.nextDetent()?.let { d -> scope.launch { state.animateTo(d) } }
                        }
                        .semantics { contentDescription = grabberDescription; role = Role.Button },
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(
                        Modifier.padding(top = SheetGrabberTop).size(SheetGrabberWidth, SheetGrabberHeight)
                            .background(color, RoundedCornerShape(percent = 50)),
                    )
                }
            }
        }
    }
}

/** 콘텐츠 하단을 [insets] 만큼 비운다. 떠 있을 때는 시트가 이미 띄워진 하단 여백만큼 덜 비우고, 키보드가 보이면 비우지 않는다. */
private fun Modifier.sheetBottomInset(state: HigSheetState, m: SheetMetrics, insets: WindowInsets, imeVisible: Boolean, gap: Dp): Modifier = layout { measurable, c ->
    val inset = if (imeVisible) 0 else sheetContentBottomInset(insets.getBottom(this).toFloat(), gap.toPx(), floating(state, m)).roundToInt()
    val h = (c.maxHeight - inset).coerceAtLeast(0)
    val p = measurable.measure(Constraints(c.minWidth, c.maxWidth, minOf(c.minHeight, h), h))
    layout(c.maxWidth, c.maxHeight) { p.place(0, 0) }
}

private fun sheetTopRadius(floating: Float): Float =
    SheetLargeTopRadius.value + (SheetFloatingRadius.value - SheetLargeTopRadius.value) * floating

private fun sheetBottomRadius(floating: Float, flush: Boolean): Float =
    if (flush) 0f else SheetLargeBottomRadius.value + (SheetFloatingRadius.value - SheetLargeBottomRadius.value) * floating

private fun floating(state: HigSheetState, m: SheetMetrics): Float = state.floatingFor(m)

/** 시트 글래스 사전 준비 대상 스펙: 틴트 단계 [step] 패널을 떠 있는 정도 구간 표본마다 만든 목록. */
internal fun sheetPrewarmSpecs(flush: Boolean, density: Float, step: Int, dark: Boolean): List<GlassSpec> {
    val quant = 2f / density
    val memo = RadiiSpecMemo { GlassPresets.sheetPanel(it, step, dark) }
    return sheetPrewarmFloatings(
        sheetTopRadius(0f), sheetTopRadius(1f), sheetBottomRadius(0f, flush), sheetBottomRadius(1f, flush), quant,
    ).map { memo.at(sheetTopRadius(it), sheetBottomRadius(it, flush), quant) }.distinct()
}

/** [sheetPrewarmSpecs] 결과를 [flush]·[density]·[step]·[dark] 가 바뀔 때만 다시 계산해 기억. 실행 중 틴트·테마 전환에 사전 준비 대상이 따라가도록 키를 고정한다. */
@Composable
internal fun rememberSheetPrewarmSpecs(flush: Boolean, density: Float, step: Int, dark: Boolean): List<GlassSpec> =
    remember(flush, density, step, dark) { sheetPrewarmSpecs(flush, density, step, dark) }

/** 시트 패널 스펙 메모를 [step]·[dark] 가 바뀔 때만 다시 만들어 기억. 실행 중 틴트·테마 전환에 따라가도록 키를 고정한다. */
@Composable
internal fun rememberSheetPanelMemo(step: Int, dark: Boolean): RadiiSpecMemo =
    remember(step, dark) { RadiiSpecMemo { GlassPresets.sheetPanel(it, step, dark) } }

/** 시트 면 바깥 그림자(반경 24 + 오프셋 4 -> 52dp)를 담는 번짐 여유. */
private val SheetShadowBleed = 56.dp

/**
 * 시트 컨테이너 자르기. 컨테이너 경계로 자르면 면 바깥 그림자가 사각형으로 끊기므로 그림자 번짐만큼 사방으로 넓혀 자른다.
 * 높이가 [SheetMinContentHeight] 미만이면 내용이 컨테이너 아래로 넘치므로 아래쪽은 넓히지 않는다.
 */
private fun Modifier.clipSheetBounds(): Modifier = drawWithContent {
    val bleed = SheetShadowBleed.toPx()
    val bottom = if (size.height >= SheetMinContentHeight.toPx()) bleed else 0f
    clipRect(-bleed, -bleed, size.width + bleed, size.height + bottom) { this@drawWithContent.drawContent() }
}

/**
 * 면: 시트 전용 패널 글래스([GlassPresets.sheetPanel], 블러 σ 약 6.3pt·채도 1.87·[HigMaterials.sheetSurface] 면색). 형상은 [floating] 에 따라 위 48 -> 38, 아래 48 -> 62 로 변하고(2px 키 이내 양자화로 스펙 재사용),
 * 면색 위에 [floating] 이 줄수록 진해지는 불투명 systemBackground 를 덧그린다. 내용은 격리된 자식이라 본체가 재기록돼도 내용 draw 는 돌지 않는다.
 * 시트 면은 export 로 내보내져 시트 안 글래스가 페이지와 함께 읽는다.
 */
@Composable
private fun BoxScope.SheetSurface(
    state: HigSheetState, m: SheetMetrics, flush: Boolean, export: GlassSource, hold: GlassWindowHold,
    containerBounds: RootBounds, containerWidth: Float,
) {
    val colors = HigTheme.colors
    val acc = HigTheme.accessibility
    val sources = rememberLocalGlassSources()
    val dark = colors.isDark
    val density = LocalDensity.current.density
    val bg = colors.systemBackground
    val glass = HigMaterials.opaque(HigMaterial.GlassPopover, dark)
    if (acc.reduceTransparency || sources == null) {
        Box(
            Modifier.matchParentSize().drawBehind {
                val fl = floating(state, m)
                val outline = sheetShape(fl, flush).createOutline(size, layoutDirection, this)
                drawOutline(outline, glass)
                drawOutline(outline, bg, alpha = 1f - fl)
            },
        )
        return
    }
    val step = LocalHigGlassTint.current.step
    val memo = rememberSheetPanelMemo(step, dark)
    val panel = remember(dark) { HigMaterials.sheetSurface(dark) }
    val quant = 2f / density
    val spec: (Float) -> GlassSpec = remember(memo, flush, density, m) {
        { _ ->
            val fl = floating(state, m)
            memo.at(sheetTopRadius(fl), sheetBottomRadius(fl, flush), quant)
        }
    }
    val prewarmSpecs = rememberSheetPrewarmSpecs(flush, density, step, dark)
    val prewarmSizes = remember(containerWidth, m) {
        listOf(Size(containerWidth, m.heights.first()), Size(containerWidth, m.heights.last()))
    }
    PrewarmGlassShapes(hold, prewarmSpecs, prewarmSizes)
    val reach: () -> Rect? = remember(containerBounds, m) { { containerBounds.get()?.let { sheetReach(it, m.heights.last()) } } }
    val surface: DrawScope.() -> Unit = remember(panel, bg, m) {
        {
            drawRect(panel)
            drawRect(bg, alpha = 1f - floating(state, m))
        }
    }
    Box(Modifier.matchParentSize().glass(sources, ZeroProgress, spec, reach = reach, hold = hold, export = export, surface = surface))
}

/** 내부 스크롤러 연동: [SheetMath.nestedPre]/[SheetMath.nestedPost] 규칙을 [HigSheetState] 에 적용. */
private class SheetNestedScroll(private val state: HigSheetState) : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        val m = state.metrics ?: return Offset.Zero
        val c = SheetMath.nestedPre(available.y, state.heightPx, m.heights.last())
        if (c == 0f) return Offset.Zero
        state.dragBy(-c)
        return Offset(0f, c)
    }

    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
        val m = state.metrics ?: return Offset.Zero
        val c = SheetMath.nestedPost(available.y, state.heightPx, if (state.dismissible) 0f else m.heights.first())
        if (c == 0f) return Offset.Zero
        state.dragBy(-c)
        return Offset(0f, c)
    }

    override suspend fun onPreFling(available: Velocity): Velocity {
        if (!state.dragging) return Velocity.Zero
        state.endDrag(-available.y)
        return available
    }

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        if (state.metrics == null || available.y == 0f) return Velocity.Zero
        state.settle(-available.y)
        return available
    }
}
