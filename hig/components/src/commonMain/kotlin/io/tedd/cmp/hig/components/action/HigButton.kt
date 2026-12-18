package io.tedd.cmp.hig.components.action

import io.tedd.cmp.hig.components.foundation.higDebounceClickable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigGlassShape
import io.tedd.cmp.hig.components.foundation.HigIcon
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigContentColor
import io.tedd.cmp.hig.components.foundation.LocalHigTextStyle
import io.tedd.cmp.hig.components.foundation.HigGlassMaterial
import io.tedd.cmp.hig.components.foundation.HigGlassTint
import io.tedd.cmp.hig.components.foundation.LocalHigGlassTint
import io.tedd.cmp.hig.components.foundation.higGlassSurface
import io.tedd.cmp.hig.components.foundation.rememberLazyPressProgress
import io.tedd.cmp.hig.components.foundation.rememberPressGlow
import io.tedd.cmp.hig.components.foundation.trackPressGlow
import io.tedd.cmp.hig.components.foundation.glassPressScale
import io.tedd.cmp.hig.components.foundation.higTouchTarget
import io.tedd.cmp.hig.icons.HigGlyph
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.icons.SymbolWeight
import io.tedd.cmp.hig.tokens.color.HigColors
import io.tedd.cmp.hig.tokens.haptics.HigImpact
import io.tedd.cmp.hig.tokens.motion.HigDurations
import io.tedd.cmp.hig.tokens.motion.MotionToken
import io.tedd.cmp.hig.tokens.type.HigTextStyle

/** SwiftUI `.borderedProminent / .bordered(tint) / .bordered(gray) / .borderless / .glass / .glassProminent` 대응. */
enum class HigButtonStyle { Filled, Tinted, Gray, Plain, Glass, ProminentGlass }

enum class HigButtonRole { Normal, Cancel, Destructive }

/**
 * iOS 26.5 UIButton.Configuration 실측(goldens/ios-native/metrics.json): 높이 28 / 34.333 / 50.333.
 * 아이콘 전용은 높이 = 원 지름.
 */
enum class HigButtonSize(
    val height: Dp, val hPad: Dp, val textStyle: HigTextStyle, val icon: Dp,
) {
    Small(28.dp, 10.dp, HigTextStyle.Subheadline, 22.dp),
    Medium(34.333.dp, 12.dp, HigTextStyle.Body, 28.dp),
    Large(50.333.dp, 20.dp, HigTextStyle.Body, 28.dp),
}

internal data class ButtonColors(val container: Color, val content: Color)

internal fun buttonColors(style: HigButtonStyle, tint: Color?, role: HigButtonRole, enabled: Boolean, c: HigColors): ButtonColors {
    val accent = tint ?: if (role == HigButtonRole.Destructive) c.systemRed else c.accent
    if (!enabled) {
        return when (style) {
            HigButtonStyle.Filled -> ButtonColors(c.quaternaryFill, c.tertiaryLabel)
            HigButtonStyle.Tinted, HigButtonStyle.Gray -> ButtonColors(c.quaternaryFill, c.tertiaryLabel)
            else -> ButtonColors(Color.Transparent, c.tertiaryLabel)
        }
    }
    return when (style) {
        HigButtonStyle.Filled -> ButtonColors(accent, Color.White)
        HigButtonStyle.Tinted -> ButtonColors(accent.copy(alpha = 0.18f), accent)
        HigButtonStyle.Gray -> ButtonColors(c.secondaryFill, accent)
        HigButtonStyle.Plain -> ButtonColors(Color.Transparent, accent)
        HigButtonStyle.Glass -> ButtonColors(Color.Transparent, if (tint != null || role == HigButtonRole.Destructive) accent else c.label)
        HigButtonStyle.ProminentGlass -> ButtonColors(accent, Color.White)
    }
}

internal const val PressDim = 0.75f
private val PlainPressDim = 0.2f

private val Glassy = setOf(HigButtonStyle.Glass, HigButtonStyle.ProminentGlass)

/**
 * 버튼 공통 면. 글래스 틴트의 Hue 혼합은 아래 화소에 따라 결과가 달라 코너 마스크 층(투명 바탕)과 가운데 직접 재생(렌즈 본체 바탕)에서 다르게 나오므로,
 * 불투명 면색을 먼저 깔아 어느 쪽에서도 같은 색이 되게 한다.
 */
@Composable
private fun ButtonSurface(
    onClick: () -> Unit,
    modifier: Modifier,
    style: HigButtonStyle,
    role: HigButtonRole,
    enabled: Boolean,
    tint: Color?,
    circle: Boolean,
    haptic: HigImpact?,
    interactionSource: MutableInteractionSource?,
    textStyle: HigTextStyle,
    sizeMod: Modifier,
    contentPadding: Modifier,
    description: String?,
    content: @Composable RowScope.() -> Unit,
) {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val colors = buttonColors(style, tint, role, enabled, HigTheme.colors)
    val motion = HigTheme.motion
    val glass = style in Glassy
    val p by rememberLazyPressProgress(
        if (pressed && enabled) 1f else 0f,
        if (glass) motion.spec(if (pressed) MotionToken.GlassPress else MotionToken.GlassRelease)
        else tween(if (pressed) 100 else 400),
    )
    val dim = if (style == HigButtonStyle.Plain) PlainPressDim else PressDim
    val shape = if (circle) CircleShape else RoundedCornerShape(percent = 50)
    val haptics = HigTheme.haptics
    val glow = rememberPressGlow()
    Box(
        modifier
            .higDebounceClickable(source, indication = null, enabled = enabled, role = Role.Button) {
                haptic?.let { haptics.impact(it) }
                onClick()
            }
            .then(if (description != null) Modifier.semantics { contentDescription = description } else Modifier)
            .higTouchTarget(),
        contentAlignment = Alignment.Center,
    ) {
        var boxWidth by remember { mutableFloatStateOf(0f) }
        Box(sizeMod.onSizeChanged { boxWidth = it.width.toFloat() }.then(if (glass) Modifier.trackPressGlow(glow) else Modifier)) {
            if (glass) {
                Box(
                    Modifier.matchParentSize().higGlassSurface(
                        if (circle) HigGlassShape.Circle else HigGlassShape.Capsule, HigGlassMaterial.Regular,
                        colors.container.takeIf { it != Color.Transparent },
                        layerBlock = {
                            val s = glassPressScale(p, size.width, HigDurations.GlassPressGrow.dp.toPx())
                            scaleX = s
                            scaleY = s
                        },
                        glow = glow,
                        surfaceColor = colors.container,
                    ),
                )
            } else if (colors.container != Color.Transparent) {
                Box(Modifier.matchParentSize().clip(shape).background(colors.container))
            }
            CompositionLocalProvider(
                LocalHigContentColor provides colors.content,
                LocalHigTextStyle provides HigTheme.typography[textStyle],
            ) {
                Row(
                    contentPadding
                        .graphicsLayer {
                            if (glass) {
                                val s = glassPressScale(p, boxWidth, HigDurations.GlassPressGrow.dp.toPx())
                                scaleX = s
                                scaleY = s
                            }
                            alpha = 1f - (1f - dim) * p
                        }
                        .align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(0.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                    content = content,
                )
            }
        }
    }
}

/**
 * iOS 26 버튼. [content] 는 [LocalHigContentColor]/[LocalHigTextStyle] 이 스타일에 맞게 설정된 Row.
 * 글래스 스타일은 [io.tedd.cmp.hig.components.foundation.HigGlassContainer]/스캐폴드 백드롭 안에서 굴절하고, 밖이면 불투명 폴백.
 * [haptic] null 이면 햅틱 없음. 눌림: 글래스는 내용까지 폭 +16.5pt 균일 확대([HigDurations.GlassPressGrow], 누름 ω120 ζ1, 해제 ω18.4 ζ0.52), 그 외는 라벨 불투명도 0.75(Plain 0.2).
 * [glassTint] 는 글래스 스타일 버튼 면에 적용되고 [content] 슬롯 하위 트리에 [LocalHigGlassTint] 로 제공되며, 글래스가 아닌 스타일은 면에 영향이 없다.
 */
@Composable
fun HigButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: HigButtonStyle = HigButtonStyle.Filled,
    size: HigButtonSize = HigButtonSize.Medium,
    role: HigButtonRole = HigButtonRole.Normal,
    enabled: Boolean = true,
    tint: Color? = null,
    haptic: HigImpact? = null,
    interactionSource: MutableInteractionSource? = null,
    glassTint: HigGlassTint = HigTheme.glassTint,
    content: @Composable RowScope.() -> Unit,
) = CompositionLocalProvider(LocalHigGlassTint provides glassTint) {
    ButtonSurface(
        onClick, modifier, style, role, enabled, tint, circle = false, haptic, interactionSource, size.textStyle,
        sizeMod = Modifier.height(size.height), contentPadding = Modifier.padding(horizontal = size.hPad), description = null, content = content,
    )
}

/** 틴트 강도 인자가 없는 0.2.x 바이너리 호환 시그니처. */
@Deprecated("glassTint 인자를 받는 HigButton 을 사용", level = DeprecationLevel.HIDDEN)
@Composable
fun HigButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: HigButtonStyle = HigButtonStyle.Filled,
    size: HigButtonSize = HigButtonSize.Medium,
    role: HigButtonRole = HigButtonRole.Normal,
    enabled: Boolean = true,
    tint: Color? = null,
    haptic: HigImpact? = null,
    interactionSource: MutableInteractionSource? = null,
    content: @Composable RowScope.() -> Unit,
) = HigButton(onClick, modifier, style, size, role, enabled, tint, haptic, interactionSource, HigTheme.glassTint, content)

@Composable
fun HigButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: HigButtonStyle = HigButtonStyle.Filled,
    size: HigButtonSize = HigButtonSize.Medium,
    role: HigButtonRole = HigButtonRole.Normal,
    enabled: Boolean = true,
    icon: HigGlyph? = null,
    tint: Color? = null,
    haptic: HigImpact? = null,
    glassTint: HigGlassTint = HigTheme.glassTint,
) = HigButton(onClick, modifier, style, size, role, enabled, tint, haptic, null, glassTint) {
    if (icon != null) HigIcon(icon, contentDescription = null, size = size.icon, weight = SymbolWeight.Medium)
    HigText(text, maxLines = 1)
}

/** 틴트 강도 인자가 없는 0.2.x 바이너리 호환 시그니처. */
@Deprecated("glassTint 인자를 받는 HigButton 을 사용", level = DeprecationLevel.HIDDEN)
@Composable
fun HigButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: HigButtonStyle = HigButtonStyle.Filled,
    size: HigButtonSize = HigButtonSize.Medium,
    role: HigButtonRole = HigButtonRole.Normal,
    enabled: Boolean = true,
    icon: HigGlyph? = null,
    tint: Color? = null,
    haptic: HigImpact? = null,
) = HigButton(text, onClick, modifier, style, size, role, enabled, icon, tint, haptic, HigTheme.glassTint)

/**
 * 원형 아이콘 버튼(툴바·내비 바 글래스 원). [contentDescription] 은 접근성 라벨(필수).
 * [glassTint] 는 글래스 스타일 버튼 면에 적용되고 아이콘 슬롯 하위 트리에 [LocalHigGlassTint] 로 제공되며, 글래스가 아닌 스타일은 면에 영향이 없다.
 */
@Composable
fun HigIconButton(
    onClick: () -> Unit,
    icon: HigGlyph,
    contentDescription: String,
    modifier: Modifier = Modifier,
    style: HigButtonStyle = HigButtonStyle.Glass,
    size: HigButtonSize = HigButtonSize.Medium,
    role: HigButtonRole = HigButtonRole.Normal,
    enabled: Boolean = true,
    tint: Color? = null,
    haptic: HigImpact? = null,
    glassTint: HigGlassTint = HigTheme.glassTint,
) = CompositionLocalProvider(LocalHigGlassTint provides glassTint) {
    ButtonSurface(
        onClick, modifier, style, role, enabled, tint, circle = true, haptic, null, size.textStyle,
        sizeMod = Modifier.size(size.height), contentPadding = Modifier, description = contentDescription,
    ) {
        HigIcon(icon, contentDescription = null, size = size.icon, weight = SymbolWeight.Medium)
    }
}

/** 틴트 강도 인자가 없는 0.2.x 바이너리 호환 시그니처. */
@Deprecated("glassTint 인자를 받는 HigIconButton 을 사용", level = DeprecationLevel.HIDDEN)
@Composable
fun HigIconButton(
    onClick: () -> Unit,
    icon: HigGlyph,
    contentDescription: String,
    modifier: Modifier = Modifier,
    style: HigButtonStyle = HigButtonStyle.Glass,
    size: HigButtonSize = HigButtonSize.Medium,
    role: HigButtonRole = HigButtonRole.Normal,
    enabled: Boolean = true,
    tint: Color? = null,
    haptic: HigImpact? = null,
) = HigIconButton(onClick, icon, contentDescription, modifier, style, size, role, enabled, tint, haptic, HigTheme.glassTint)

enum class HigFloatingSize(val diameter: Dp, val icon: Dp) {
    Small(41.7.dp, 32.dp), Medium(49.3.dp, 36.dp), Large(63.3.dp, 40.dp),
}

/**
 * 원형 글래스 단독 버튼(FAB 유사). [prominent] 면 액센트 틴트 글래스.
 * [glassTint] 는 버튼 글래스 면에 적용되고 아이콘 슬롯 하위 트리에 [LocalHigGlassTint] 로 제공된다.
 */
@Composable
fun HigFloatingButton(
    onClick: () -> Unit,
    icon: HigGlyph,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: HigFloatingSize = HigFloatingSize.Medium,
    prominent: Boolean = true,
    enabled: Boolean = true,
    haptic: HigImpact? = null,
    glassTint: HigGlassTint = HigTheme.glassTint,
) = CompositionLocalProvider(LocalHigGlassTint provides glassTint) {
    ButtonSurface(
        onClick, modifier, if (prominent) HigButtonStyle.ProminentGlass else HigButtonStyle.Glass, HigButtonRole.Normal, enabled, null,
        circle = true, haptic, null, HigTextStyle.Body,
        sizeMod = Modifier.size(size.diameter), contentPadding = Modifier, description = contentDescription,
    ) {
        HigIcon(icon, contentDescription = null, size = size.icon, weight = SymbolWeight.Medium)
    }
}

/** 틴트 강도 인자가 없는 0.2.x 바이너리 호환 시그니처. */
@Deprecated("glassTint 인자를 받는 HigFloatingButton 을 사용", level = DeprecationLevel.HIDDEN)
@Composable
fun HigFloatingButton(
    onClick: () -> Unit,
    icon: HigGlyph,
    contentDescription: String,
    modifier: Modifier = Modifier,
    size: HigFloatingSize = HigFloatingSize.Medium,
    prominent: Boolean = true,
    enabled: Boolean = true,
    haptic: HigImpact? = null,
) = HigFloatingButton(onClick, icon, contentDescription, modifier, size, prominent, enabled, haptic, HigTheme.glassTint)

/**
 * iOS 26 내비 바 뒤로 버튼: 글래스 원 안 chevron.backward(RTL 에서 자동 반전). [title] 이 있으면 캡슐.
 * [glassTint] 는 버튼 글래스 면에 적용되고 아이콘·제목 슬롯 하위 트리에 [LocalHigGlassTint] 로 제공된다.
 */
@Composable
fun HigBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    contentDescription: String = title ?: "Back",
    enabled: Boolean = true,
    glassTint: HigGlassTint = HigTheme.glassTint,
) = CompositionLocalProvider(LocalHigGlassTint provides glassTint) {
    if (title == null) {
        ButtonSurface(
            onClick, modifier, HigButtonStyle.Glass, HigButtonRole.Normal, enabled, null, circle = true, haptic = null, interactionSource = null,
            textStyle = HigTextStyle.Body, sizeMod = Modifier.size(44.dp), contentPadding = Modifier, description = contentDescription,
        ) { HigIcon(HigIcons.ChevronBackward, contentDescription = null, size = 28.dp, weight = SymbolWeight.Medium) }
    } else {
        ButtonSurface(
            onClick, modifier, HigButtonStyle.Glass, HigButtonRole.Normal, enabled, null, circle = false, haptic = null, interactionSource = null,
            textStyle = HigButtonSize.Medium.textStyle, sizeMod = Modifier.height(44.dp), contentPadding = Modifier.padding(horizontal = 12.dp),
            description = contentDescription,
        ) {
            HigIcon(HigIcons.ChevronBackward, contentDescription = null, size = 28.dp, weight = SymbolWeight.Medium)
            HigText(title, maxLines = 1)
        }
    }
}

/** 틴트 강도 인자가 없는 0.2.x 바이너리 호환 시그니처. */
@Deprecated("glassTint 인자를 받는 HigBackButton 을 사용", level = DeprecationLevel.HIDDEN)
@Composable
fun HigBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    contentDescription: String = title ?: "Back",
    enabled: Boolean = true,
) = HigBackButton(onClick, modifier, title, contentDescription, enabled, HigTheme.glassTint)
