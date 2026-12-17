package io.tedd.cmp.hig.components.navigation

import io.tedd.cmp.hig.components.foundation.higDebounceClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.action.PressDim
import io.tedd.cmp.hig.components.foundation.HigGlassMaterial
import io.tedd.cmp.hig.components.foundation.HigGlassShape
import io.tedd.cmp.hig.components.foundation.glassPressScale
import io.tedd.cmp.hig.components.foundation.higGlassSurface
import io.tedd.cmp.hig.tokens.motion.HigDurations
import io.tedd.cmp.hig.tokens.motion.MotionToken
import io.tedd.cmp.hig.components.foundation.HigIcon
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.HigGlassTint
import io.tedd.cmp.hig.components.foundation.LocalHigGlassTint
import io.tedd.cmp.hig.components.foundation.higGlass
import io.tedd.cmp.hig.icons.HigGlyph
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.icons.SymbolWeight
import io.tedd.cmp.hig.tokens.type.HigTextStyle

/** 그룹 안 버튼 선언. 아이콘 버튼은 [contentDescription] 필수. */
interface HigToolbarGroupScope {
    fun button(icon: HigGlyph, contentDescription: String, onClick: () -> Unit)
    fun button(text: String, onClick: () -> Unit)
}

/** 툴바 선언. `group` = 글래스 캡슐 하나(안에 버튼 여럿), `spacer` = 유연 간격, `title` = 가운데 상태 글자. */
interface HigToolbarScope {
    fun group(prominent: Boolean = false, content: HigToolbarGroupScope.() -> Unit)
    fun spacer()
    fun title(text: String)
}

private sealed interface ToolbarButton {
    val onClick: () -> Unit
    class Icon(val glyph: HigGlyph, val description: String, override val onClick: () -> Unit) : ToolbarButton
    class Text(val text: String, override val onClick: () -> Unit) : ToolbarButton
}

private sealed interface ToolbarDecl {
    class Group(val prominent: Boolean, val buttons: List<ToolbarButton>) : ToolbarDecl
    class Title(val text: String) : ToolbarDecl
    data object Spacer : ToolbarDecl
}

private class ToolbarCollector : HigToolbarScope {
    val decls = mutableListOf<ToolbarDecl>()
    override fun group(prominent: Boolean, content: HigToolbarGroupScope.() -> Unit) {
        val buttons = mutableListOf<ToolbarButton>()
        object : HigToolbarGroupScope {
            override fun button(icon: HigGlyph, contentDescription: String, onClick: () -> Unit) { buttons += ToolbarButton.Icon(icon, contentDescription, onClick) }
            override fun button(text: String, onClick: () -> Unit) { buttons += ToolbarButton.Text(text, onClick) }
        }.content()
        decls += ToolbarDecl.Group(prominent, buttons)
    }
    override fun spacer() { decls += ToolbarDecl.Spacer }
    override fun title(text: String) { decls += ToolbarDecl.Title(text) }
}

/**
 * iOS 26 하단 툴바(`ToolbarItemGroup(placement: .bottomBar)`). 바 배경 없음(스캐폴드가 하단 스크롤 에지를 깐다), 그룹마다 높이 48 글래스 캡슐,
 * 양옆 28, 화면 아래 28. 폭이 모자라면 제목을 먼저 버리고 그래도 모자라면 뒤쪽 그룹이 "더보기" 원 버튼으로 모이며 [onOverflow] 에 숨은 버튼 설명이 간다.
 * [prominent] 그룹은 액센트 틴트 글래스 + 흰 내용(`.prominent`). 눌림: 버튼 하나짜리 그룹만 글래스 확대·불투명도 피드백이 있다.
 * [glassTint] 는 그룹 글래스 캡슐에 적용되며 [content] 가 선언한 버튼을 포함한 하위 트리 전체에 [LocalHigGlassTint] 로 제공된다.
 */
@Composable
fun HigToolbar(
    modifier: Modifier = Modifier,
    onOverflow: (hiddenDescriptions: List<String>) -> Unit = {},
    windowInsets: WindowInsets = WindowInsets.safeDrawing,
    glassTint: HigGlassTint = HigTheme.glassTint,
    content: HigToolbarScope.() -> Unit,
) = CompositionLocalProvider(LocalHigGlassTint provides glassTint) {
    ToolbarContent(modifier, onOverflow, windowInsets, content)
}

/** 틴트 강도 인자가 없는 0.2.x 바이너리 호환 시그니처. */
@Deprecated("glassTint 인자를 받는 HigToolbar 를 사용", level = DeprecationLevel.HIDDEN)
@Composable
fun HigToolbar(
    modifier: Modifier = Modifier,
    onOverflow: (hiddenDescriptions: List<String>) -> Unit = {},
    windowInsets: WindowInsets = WindowInsets.safeDrawing,
    content: HigToolbarScope.() -> Unit,
) = HigToolbar(modifier, onOverflow, windowInsets, HigTheme.glassTint, content)

@Composable
private fun ToolbarContent(
    modifier: Modifier,
    onOverflow: (hiddenDescriptions: List<String>) -> Unit,
    windowInsets: WindowInsets,
    content: HigToolbarScope.() -> Unit,
) {
    val decls = ToolbarCollector().apply(content).decls
    val measurer = rememberTextMeasurer()
    val body = HigTheme.typography[HigTextStyle.Body]
    val density = LocalDensity.current
    fun textWidth(t: String) = with(density) { measurer.measure(t, body, maxLines = 1).size.width.toDp().value }
    val entries = decls.map { d ->
        when (d) {
            is ToolbarDecl.Group -> ToolbarEntry.Group(toolbarGroupWidth(d.buttons.map { if (it is ToolbarButton.Text) ToolbarItemKind.Text(textWidth(it.text)) else ToolbarItemKind.Icon }))
            is ToolbarDecl.Title -> ToolbarEntry.Title(textWidth(d.text) + 2 * ToolbarMetrics.TextPadding)
            ToolbarDecl.Spacer -> ToolbarEntry.Spacer
        }
    }
    val insetBottom = with(density) { windowInsets.getBottom(density).toDp().value }
    BoxWithConstraints(modifier.fillMaxWidth().padding(horizontal = ToolbarMetrics.SideMargin.dp)) {
        val fit = fitToolbar(entries, maxWidth.value, ToolbarMetrics.Gap, ToolbarMetrics.ItemHeight)
        val groups = decls.filterIsInstance<ToolbarDecl.Group>()
        val shown = if (fit.overflowFrom >= 0) groups.take(fit.overflowFrom) else null
        val hidden = if (fit.overflowFrom < 0) emptyList() else
            groups.drop(fit.overflowFrom).flatMap { g -> g.buttons.map { (it as? ToolbarButton.Icon)?.description ?: (it as ToolbarButton.Text).text } }
        val extra = (ToolbarMetrics.BottomMargin - insetBottom).coerceAtLeast(0f)
        val drop = (insetBottom - ToolbarMetrics.BottomMargin).coerceAtLeast(0f)
        Row(
            Modifier.fillMaxWidth().padding(bottom = extra.dp).offset(y = drop.dp).height(ToolbarMetrics.ItemHeight.dp),
            horizontalArrangement = Arrangement.spacedBy(ToolbarMetrics.Gap.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            if (shown != null) {
                shown.forEach { GroupCapsule(it) }
                Box(Modifier.weight(1f))
                GroupCapsule(ToolbarDecl.Group(false, listOf(ToolbarButton.Icon(HigIcons.More, "More") { onOverflow(hidden) })))
            } else {
                val keepTitle = fit.visible.any { it is ToolbarEntry.Title }
                decls.forEach { d ->
                    when (d) {
                        is ToolbarDecl.Group -> GroupCapsule(d)
                        is ToolbarDecl.Title -> if (keepTitle) {
                            Box(Modifier.height(ToolbarMetrics.ItemHeight.dp).higGlass(HigGlassShape.Capsule).padding(horizontal = ToolbarMetrics.TextPadding.dp), contentAlignment = Alignment.Center) {
                                HigText(d.text, style = HigTextStyle.Body, maxLines = 1)
                            }
                        }
                        ToolbarDecl.Spacer -> Box(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/**
 * 글래스 그룹 캡슐. 버튼이 하나뿐인 그룹은 누르면 내용까지 [HigDurations.GlassPressGrow] 만큼 균일 확대하고 내용이 흐려진다(iOS 26.5 툴바 원 버튼 실측).
 * 버튼이 여럿인 그룹은 항목별 눌림 하이라이트를 아직 그리지 않는다.
 */
@Composable
private fun GroupCapsule(g: ToolbarDecl.Group) {
    val colors = HigTheme.colors
    val content = if (g.prominent) Color.White else colors.label
    val single = g.buttons.size == 1
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val motion = HigTheme.motion
    val p by animateFloatAsState(if (pressed && single) 1f else 0f, motion.spec(if (pressed) MotionToken.GlassPress else MotionToken.GlassRelease))
    var width by remember { mutableFloatStateOf(0f) }
    val pressLayer: GraphicsLayerScope.() -> Unit = {
        val s = glassPressScale(p, width, HigDurations.GlassPressGrow.dp.toPx())
        scaleX = s
        scaleY = s
        alpha = 1f - (1f - PressDim) * p
    }
    val pressGlass: GraphicsLayerScope.() -> Unit = {
        val s = glassPressScale(p, size.width, HigDurations.GlassPressGrow.dp.toPx())
        scaleX = s
        scaleY = s
    }
    Row(
        Modifier.height(ToolbarMetrics.ItemHeight.dp).onSizeChanged { width = it.width.toFloat() }
            .higGlassSurface(HigGlassShape.Capsule, HigGlassMaterial.Regular, if (g.prominent) colors.accent else null, if (single) pressGlass else null, null),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        g.buttons.forEach { b ->
            val modifier = Modifier.higDebounceClickable(source, indication = null, role = Role.Button, onClick = b.onClick)
            val pressModifier = if (single) Modifier.graphicsLayer(pressLayer) else Modifier
            when (b) {
                is ToolbarButton.Icon -> Box(
                    modifier.size(ToolbarMetrics.ItemHeight.dp).semantics { contentDescription = b.description }.then(pressModifier),
                    contentAlignment = Alignment.Center,
                ) { HigIcon(b.glyph, null, size = 24.dp, tint = content, weight = SymbolWeight.Regular) }
                is ToolbarButton.Text -> Box(modifier.height(ToolbarMetrics.ItemHeight.dp).padding(horizontal = ToolbarMetrics.TextPadding.dp).then(pressModifier), contentAlignment = Alignment.Center) {
                    HigText(b.text, style = HigTextStyle.Body, color = content, maxLines = 1)
                }
            }
        }
    }
}
