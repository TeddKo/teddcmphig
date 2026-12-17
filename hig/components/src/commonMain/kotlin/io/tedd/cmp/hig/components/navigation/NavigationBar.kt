package io.tedd.cmp.hig.components.navigation

import io.tedd.cmp.hig.components.foundation.higDebounceClickable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigGlassShape
import io.tedd.cmp.hig.components.foundation.HigIcon
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigRootLayer
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigPull
import io.tedd.cmp.hig.components.foundation.LocalOverlayHost
import io.tedd.cmp.hig.components.foundation.LocalScrollReporter
import io.tedd.cmp.hig.components.foundation.HigGlassTint
import io.tedd.cmp.hig.components.foundation.LocalHigGlassTint
import io.tedd.cmp.hig.components.foundation.higGlass
import io.tedd.cmp.hig.icons.HigGlyph
import io.tedd.cmp.hig.icons.SymbolWeight
import io.tedd.cmp.hig.tokens.motion.HigDurations
import io.tedd.cmp.hig.tokens.type.HigTextStyle

enum class TitleDisplayMode { Large, Inline, Automatic }

/**
 * iOS 26 상단 바(N1). 바 배경 없음: 스크롤 에지 효과는 [io.tedd.cmp.hig.components.foundation.HigScaffold] 가 뒤에 깐다.
 * 리딩/트레일링은 각각 글래스 그룹(그룹당 캡슐 하나, [HigNavBarGroup] 권장)을 놓는 슬롯. 제목은 15자 미만 권고.
 * 큰 제목은 바 안(콘텐츠 위쪽 52dp 영역)에 고정되어 있다가 스크롤 오프셋이 [NavBarMetrics.CollapseThreshold] 에 닿는 순간
 * inline 제목으로 0.2s ease-in-out 교차한다(실측). 맨 위에서 당기면 큰 제목이 1.0 -> 1.1 로 확대된다.
 * 큰 제목이 있으면 [LocalScrollReporter] 오프셋을 읽는다(스캐폴드 밖이면 접히지 않음).
 *
 * iPhone Duo 처럼 한쪽 가로 인셋만 80dp 이상이면([verticalBarEdge]) 리딩/트레일링 버튼을 상단 행에서 빼
 * 창 가장자리 세로 띠에 위에서부터 쌓고(뒤로 버튼 먼저), 제목은 인라인으로 앞쪽 정렬한다.
 *
 * @param windowInsets 상태 바 영역(바 높이에 포함).
 * @param glassTint 리딩/트레일링 글래스 그룹에 적용하고 [leading]·[trailing]·[searchField] 하위 트리 전체에 [LocalHigGlassTint] 로 제공하는 틴트 강도.
 */
@Composable
fun HigNavigationBar(
    title: String,
    modifier: Modifier = Modifier,
    displayMode: TitleDisplayMode = TitleDisplayMode.Automatic,
    subtitle: String? = null,
    leading: (@Composable RowScope.() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    searchField: (@Composable () -> Unit)? = null,
    windowInsets: WindowInsets = WindowInsets.statusBars,
    glassTint: HigGlassTint = HigTheme.glassTint,
) = CompositionLocalProvider(LocalHigGlassTint provides glassTint) {
    NavigationBarContent(title, modifier, displayMode, subtitle, leading, trailing, searchField, windowInsets)
}

/** 틴트 강도 인자가 없는 0.2.x 바이너리 호환 시그니처. */
@Deprecated("glassTint 인자를 받는 HigNavigationBar 를 사용", level = DeprecationLevel.HIDDEN)
@Composable
fun HigNavigationBar(
    title: String,
    modifier: Modifier = Modifier,
    displayMode: TitleDisplayMode = TitleDisplayMode.Automatic,
    subtitle: String? = null,
    leading: (@Composable RowScope.() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    searchField: (@Composable () -> Unit)? = null,
    windowInsets: WindowInsets = WindowInsets.statusBars,
) = HigNavigationBar(title, modifier, displayMode, subtitle, leading, trailing, searchField, windowInsets, HigTheme.glassTint)

@Composable
private fun NavigationBarContent(
    title: String,
    modifier: Modifier,
    displayMode: TitleDisplayMode,
    subtitle: String?,
    leading: (@Composable RowScope.() -> Unit)?,
    trailing: (@Composable RowScope.() -> Unit)?,
    searchField: (@Composable () -> Unit)?,
    windowInsets: WindowInsets,
) {
    val large = displayMode != TitleDisplayMode.Inline
    val reporter = LocalScrollReporter.current
    val pull = LocalHigPull.current
    val density = LocalDensity.current
    val offsetDp = with(density) { (reporter?.offsetPx ?: 0).toDp().value }
    val collapsed = !large || isTitleCollapsed(offsetDp, NavBarMetrics.CollapseThreshold)
    val reduceMotion = HigTheme.motion.reduceMotion
    val progress by animateFloatAsState(
        if (collapsed) 1f else 0f,
        tween(if (reduceMotion) 0 else HigDurations.Default, easing = LinearEasing),
    )
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val margin = NavBarMetrics.SideMargin.dp
    val safe = WindowInsets.safeDrawing
    val leftDp = with(density) { safe.getLeft(this, LayoutDirection.Ltr).toDp().value }
    val rightDp = with(density) { safe.getRight(this, LayoutDirection.Ltr).toDp().value }
    val edge = verticalBarEdge(leftDp, rightDp)
    val windowSize = LocalWindowInfo.current.containerSize
    val barTop = verticalBarTop(with(density) { windowSize.width.toDp().value }, with(density) { windowSize.height.toDp().value })
    val vertical = edge != null && LocalOverlayHost.current != null
    HigRootLayer(vertical) {
        if (edge != null) CompositionLocalProvider(LocalNavBarVertical provides true) {
            Box(Modifier.fillMaxSize()) {
                VerticalStack(
                    Modifier.align(if (edge == VerticalBarEdge.Right) AbsoluteAlignment.TopRight else AbsoluteAlignment.TopLeft)
                        .width(maxOf(leftDp, rightDp).dp).padding(top = barTop.dp),
                    NavBarMetrics.VerticalBarSpacing.dp,
                ) {
                    if (leading != null) leading()
                    if (trailing != null) trailing()
                }
            }
        }
    }
    Column(
        modifier.fillMaxWidth().windowInsetsPadding(windowInsets)
            .then(if (vertical) Modifier.windowInsetsPadding(safe.only(WindowInsetsSides.Horizontal)) else Modifier),
    ) {
        Box(Modifier.fillMaxWidth().height(NavBarMetrics.ContentHeight.dp).padding(horizontal = margin)) {
            if (!vertical) Row(Modifier.fillMaxWidth().height(NavBarMetrics.ButtonSize.dp), verticalAlignment = Alignment.CenterVertically) {
                if (leading != null) leading()
                Box(Modifier.weight(1f))
                if (trailing != null) trailing()
            }
            Column(
                Modifier.align(if (vertical) Alignment.TopStart else Alignment.TopCenter).height(NavBarMetrics.ButtonSize.dp)
                    .graphicsLayer { alpha = inlineTitleAlpha(progress) },
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = if (vertical) Alignment.Start else Alignment.CenterHorizontally,
            ) {
                HigText(title, style = HigTextStyle.Headline, maxLines = 1, modifier = Modifier.semantics { heading() })
                if (subtitle != null) HigText(subtitle, style = HigTextStyle.Caption1, color = HigTheme.colors.secondaryLabel, maxLines = 1)
            }
        }
        if (large) {
            Box(Modifier.fillMaxWidth().height(NavBarMetrics.LargeAreaHeight.dp)) {
                HigText(
                    title, style = HigTextStyle.LargeTitle, emphasized = true, maxLines = 1,
                    modifier = Modifier.wrapContentHeight(Alignment.Top, unbounded = true)
                        .padding(start = margin, end = margin, top = NavBarMetrics.LargeTitleTop.dp)
                        .graphicsLayer {
                            alpha = largeTitleAlpha(progress)
                            val s = bounceScale(pull?.pullPx ?: 0f)
                            scaleX = s; scaleY = s
                            transformOrigin = TransformOrigin(if (rtl) 1f else 0f, 0.5f)
                        },
                )
            }
        }
        if (searchField != null) Box(Modifier.fillMaxWidth().padding(horizontal = margin, vertical = 8.dp)) { searchField() }
    }
}

/**
 * 한 그룹 = 글래스 캡슐 하나(버튼이 여럿이면 캡슐 안에 나란히, 하나면 44dp 원). 그룹은 바당 3개 이하 권고.
 * [glassTint] 는 그룹 글래스 캡슐에 적용되고 [content] 하위 트리에 [LocalHigGlassTint] 로 제공된다.
 */
@Composable
fun HigNavBarGroup(modifier: Modifier = Modifier, glassTint: HigGlassTint = HigTheme.glassTint, content: @Composable RowScope.() -> Unit) {
    if (LocalNavBarVertical.current) {
        VerticalStack(modifier.width(NavBarMetrics.ButtonSize.dp).higGlass(HigGlassShape.Capsule, glassTint = glassTint), 0.dp) {
            CompositionLocalProvider(LocalHigGlassTint provides glassTint) { content() }
        }
        return
    }
    Row(
        modifier.height(NavBarMetrics.ButtonSize.dp).higGlass(HigGlassShape.Capsule, glassTint = glassTint),
        verticalAlignment = Alignment.CenterVertically, content = { CompositionLocalProvider(LocalHigGlassTint provides glassTint) { content() } },
    )
}

/** 틴트 강도 인자가 없는 0.2.x 바이너리 호환 시그니처. */
@Deprecated("glassTint 인자를 받는 HigNavBarGroup 을 사용", level = DeprecationLevel.HIDDEN)
@Composable
fun HigNavBarGroup(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) =
    HigNavBarGroup(modifier, HigTheme.glassTint, content)

/** [HigNavBarGroup] 안의 44dp 아이콘 버튼(글래스 없음). [contentDescription] 필수. */
@Composable
fun HigNavBarButton(icon: HigGlyph, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier.size(NavBarMetrics.ButtonSize.dp)
            .higDebounceClickable(remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onClick)
            .semantics { this.contentDescription = contentDescription },
        contentAlignment = Alignment.Center,
    ) { HigIcon(icon, contentDescription = null, size = 28.dp, weight = SymbolWeight.Medium) }
}

/** 세로 띠 안인지. true 면 [HigNavBarGroup] 이 캡슐을 세로로 쌓는다. */
internal val LocalNavBarVertical = staticCompositionLocalOf { false }

/** [RowScope] 슬롯의 직계 자식을 가로 가운데 정렬로 위에서부터 [spacing] 간격으로 쌓는다. 스코프는 빈 Row 에서 얻는다(상태 없는 싱글턴). */
@Composable
private fun VerticalStack(modifier: Modifier, spacing: Dp, content: @Composable RowScope.() -> Unit) {
    var scope: RowScope? = null
    Row(Modifier.size(0.dp)) { scope = this }
    val rowScope = scope ?: return
    Layout(content = { rowScope.content() }, modifier = modifier) { measurables, constraints ->
        val gap = spacing.roundToPx()
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth else placeables.maxOfOrNull { it.width } ?: 0
        val height = placeables.sumOf { it.height } + gap * (placeables.size - 1).coerceAtLeast(0)
        layout(width, height) {
            var y = 0
            placeables.forEach { it.placeRelative((width - it.width) / 2, y); y += it.height + gap }
        }
    }
}
