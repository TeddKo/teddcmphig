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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigGlassShape
import io.tedd.cmp.hig.components.foundation.HigIcon
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigPull
import io.tedd.cmp.hig.components.foundation.LocalScrollReporter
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
 * @param windowInsets 상태 바 영역(바 높이에 포함).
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
    Column(modifier.fillMaxWidth().windowInsetsPadding(windowInsets)) {
        Box(Modifier.fillMaxWidth().height(NavBarMetrics.ContentHeight.dp).padding(horizontal = margin)) {
            Row(Modifier.fillMaxWidth().height(NavBarMetrics.ButtonSize.dp), verticalAlignment = Alignment.CenterVertically) {
                if (leading != null) leading()
                Box(Modifier.weight(1f))
                if (trailing != null) trailing()
            }
            Column(
                Modifier.align(Alignment.TopCenter).height(NavBarMetrics.ButtonSize.dp).graphicsLayer { alpha = inlineTitleAlpha(progress) },
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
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

/** 한 그룹 = 글래스 캡슐 하나(버튼이 여럿이면 캡슐 안에 나란히, 하나면 44dp 원). 그룹은 바당 3개 이하 권고. */
@Composable
fun HigNavBarGroup(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        modifier.height(NavBarMetrics.ButtonSize.dp).higGlass(HigGlassShape.Capsule),
        verticalAlignment = Alignment.CenterVertically, content = content,
    )
}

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
