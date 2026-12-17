package io.tedd.cmp.hig.components.foundation

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.LayoutDirection
import io.tedd.cmp.hig.glass.node.ProvideGlassWindow
import io.tedd.cmp.hig.glass.overscroll.GlassHost
import io.tedd.cmp.hig.glass.source.glassSourceVolatile
import io.tedd.cmp.hig.glass.source.rememberGlassSource
import io.tedd.cmp.hig.components.adaptive.LocalHigFold
import io.tedd.cmp.hig.components.adaptive.LocalHigFoldOverride
import io.tedd.cmp.hig.components.adaptive.rememberHigFoldState
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import io.tedd.cmp.hig.tokens.a11y.rememberSystemAccessibility
import io.tedd.cmp.hig.tokens.color.DynamicColor
import io.tedd.cmp.hig.tokens.color.HigColors
import io.tedd.cmp.hig.tokens.color.HigPalette
import io.tedd.cmp.hig.tokens.color.higColors
import io.tedd.cmp.hig.tokens.haptics.HigHaptics
import io.tedd.cmp.hig.tokens.haptics.rememberHigHaptics
import io.tedd.cmp.hig.tokens.motion.HigMotion
import io.tedd.cmp.hig.tokens.shape.HigShapes
import io.tedd.cmp.hig.tokens.type.HigFonts
import io.tedd.cmp.hig.tokens.type.HigTextStyle
import io.tedd.cmp.hig.tokens.type.HigTypography

/**
 * 테마 루트. 토큰 CompositionLocal 제공, 글래스 창 상태, [GlassHost](오버스크롤),
 * 앱 전체 G2 글래스 소스, 오버레이 호스트를 포함한다.
 *
 * @param blockMultiTouch true 면 창 전체에서 첫 포인터만 통과시킨다(스크롤·팬 외에 핀치가 필요한 앱 콘텐츠는 false).
 * @param layoutDirection null 이면 플랫폼 값을 유지(앱이 시스템 RTL 을 덮어쓰지 않도록).
 * @param glassTint 서브트리 글래스의 기본 틴트 강도. 기본값은 [rememberSystemGlassTint](iOS 는 시스템 설정, 그 밖은 0.5).
 */
@Composable
fun HigTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accent: DynamicColor = HigPalette.TintColor,
    accessibility: HigAccessibility = rememberSystemAccessibility(),
    fontFamily: FontFamily = HigFonts.fontFamily(),
    layoutDirection: LayoutDirection? = null,
    hapticsEnabled: Boolean = true,
    blockMultiTouch: Boolean = true,
    glassTint: HigGlassTint = rememberSystemGlassTint(),
    content: @Composable () -> Unit,
) {
    val colors = remember(darkTheme, accessibility.increaseContrast, accent) {
        higColors(darkTheme, accessibility.increaseContrast, accent = accent)
    }
    val typography = remember(fontFamily, accessibility.contentSize, accessibility.boldText) {
        HigTypography(fontFamily, accessibility.contentSize, accessibility.boldText)
    }
    val motion = remember(accessibility.reduceMotion) { HigMotion(accessibility.reduceMotion) }
    val haptics = rememberHigHaptics(hapticsEnabled)
    val host = remember { HigOverlayHost() }
    val pageSource = rememberGlassSource(colors.systemBackground)
    val direction = layoutDirection ?: LocalLayoutDirection.current
    val fold = LocalHigFoldOverride.current ?: rememberHigFoldState()

    GlassHost {
        CompositionLocalProvider(
            LocalHigColors provides colors,
            LocalHigTypography provides typography,
            LocalHigShapes provides HigShapes,
            LocalHigMotion provides motion,
            LocalHigHaptics provides haptics,
            LocalHigAccessibility provides accessibility,
            LocalHigAccent provides accent,
            LocalHigGlassTint provides glassTint,
            LocalLayoutDirection provides direction,
            LocalIndication provides HigPressIndication,
            LocalHigContentColor provides colors.label,
            LocalHigTextStyle provides typography[HigTextStyle.Body],
            LocalHigBackground provides colors.systemBackground,
            LocalHigElevated provides false,
            LocalOverlayHost provides host,
            LocalHigFold provides fold,
        ) {
            ProvideGlassWindow {
                Box(Modifier.fillMaxSize().then(if (blockMultiTouch) Modifier.blockMultiTouch() else Modifier)) {
                    val modal = host.hasOverlay
                    GlassSourceBox(
                        pageSource, background = colors.systemBackground,
                        modifier = Modifier.fillMaxSize()
                            .then(if (modal) Modifier.clearAndSetSemantics { } else Modifier.semantics { isTraversalGroup = true })
                            .focusProperties { canFocus = !modal },
                    ) {
                        Box(Modifier.fillMaxSize()) {
                            content()
                            Box(
                                Modifier.matchParentSize().glassSourceVolatile(pageSource).drawBehind {
                                    val a = host.scrimAlpha(darkTheme)
                                    if (a > 0f) drawRect(GlassBlack, alpha = a)
                                },
                            )
                        }
                    }
                    RootLayers(host, pageSource)
                    OverlayLayer(host, pageSource)
                }
            }
        }
    }
}

/** 틴트 강도 인자가 없는 0.2.x 바이너리 호환 시그니처. */
@Deprecated("glassTint 파라미터가 추가된 시그니처 사용", level = DeprecationLevel.HIDDEN)
@Composable
fun HigTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accent: DynamicColor = HigPalette.TintColor,
    accessibility: HigAccessibility = rememberSystemAccessibility(),
    fontFamily: FontFamily = HigFonts.fontFamily(),
    layoutDirection: LayoutDirection? = null,
    hapticsEnabled: Boolean = true,
    blockMultiTouch: Boolean = true,
    content: @Composable () -> Unit,
) = HigTheme(
    darkTheme = darkTheme, accent = accent, accessibility = accessibility, fontFamily = fontFamily, layoutDirection = layoutDirection,
    hapticsEnabled = hapticsEnabled, blockMultiTouch = blockMultiTouch, content = content,
)

object HigTheme {
    val colors: HigColors @Composable @ReadOnlyComposable get() = LocalHigColors.current
    val typography: HigTypography @Composable @ReadOnlyComposable get() = LocalHigTypography.current
    val accessibility: HigAccessibility @Composable @ReadOnlyComposable get() = LocalHigAccessibility.current
    val motion: HigMotion @Composable @ReadOnlyComposable get() = LocalHigMotion.current
    val haptics: HigHaptics @Composable @ReadOnlyComposable get() = LocalHigHaptics.current
    val shapes: HigShapes @Composable @ReadOnlyComposable get() = LocalHigShapes.current
    val glassTint: HigGlassTint @Composable @ReadOnlyComposable get() = LocalHigGlassTint.current
}
