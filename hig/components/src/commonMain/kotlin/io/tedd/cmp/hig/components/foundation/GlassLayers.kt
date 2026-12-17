package io.tedd.cmp.hig.components.foundation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import io.tedd.cmp.hig.glass.model.GlassSpec
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.model.GlassSources
import io.tedd.cmp.hig.glass.model.SourceLayer
import io.tedd.cmp.hig.glass.node.glass
import io.tedd.cmp.hig.glass.source.GlassSource
import io.tedd.cmp.hig.glass.source.glassSource
import io.tedd.cmp.hig.glass.source.rememberGlassSource
import io.tedd.cmp.hig.components.glass.GlassPresets
import io.tedd.cmp.hig.components.glass.GlassTintTables
import io.tedd.cmp.hig.tokens.material.HigMaterial
import io.tedd.cmp.hig.tokens.material.HigMaterials

enum class HigGlassMaterial { Regular, Clear }

/** 엔진 굴절 지원 집합만 받는다(그 외 Shape 는 굴절 누락이라 타입으로 막음). */
sealed interface HigGlassShape {
    data object Capsule : HigGlassShape
    data object Circle : HigGlassShape
    data class Rounded(val radius: Dp) : HigGlassShape
}

internal fun HigGlassShape.toShape(): Shape = when (this) {
    HigGlassShape.Capsule -> RoundedCornerShape(percent = 50)
    HigGlassShape.Circle -> CircleShape
    is HigGlassShape.Rounded -> RoundedCornerShape(radius)
}

internal fun HigGlassShape.radii(): CornerRadii = when (this) {
    HigGlassShape.Capsule, HigGlassShape.Circle -> GlassPresets.capsuleShape()
    is HigGlassShape.Rounded -> CornerRadii(radius.value, radius.value, radius.value, radius.value)
}

internal val ZeroProgress: () -> Float = { 0f }

/** 변환 없는 격리용 빈 층 블록. 소스 노드를 자기 층에 가둬 조상·형제의 무효화가 소스 재기록으로 번지지 않게 한다. */
internal val IsolateLayer: GraphicsLayerScope.() -> Unit = {}

/** 글래스 면색·눌림 광에 쓰는 순수 흰색·검정(토큰에 없는 SPEC 값). */
internal val GlassWhite = Color(red = 1f, green = 1f, blue = 1f)
internal val GlassBlack = Color(red = 0f, green = 0f, blue = 0f)

/** [page] 와 [export] 를 순서대로 읽는 소스 목록(identity 변환). 소스가 없으면 null. */
@Composable
internal fun rememberGlassSources(page: GlassSource?, export: GlassSource?, base: Color): GlassSources? =
    remember(page, export, base) {
        page?.let { GlassSources(listOfNotNull(SourceLayer(it, null), export?.let { e -> SourceLayer(e, null) }), base) }
    }

/** 현재 서브트리의 [LocalGlassSource]·[LocalGlassExport] 를 읽는 소스 목록. 글래스 소스가 없으면 null(불투명 폴백). */
@Composable
internal fun rememberLocalGlassSources(): GlassSources? =
    rememberGlassSources(LocalGlassSource.current, LocalGlassExport.current, LocalHigBackground.current)

/** 눌림 없는 정적 글래스 면의 면색 덧그림. 색이 [Color.Transparent] 면 그리지 않는다. */
internal fun surfaceFill(color: Color): (DrawScope.() -> Unit)? =
    if (color.alpha <= 0f) null else ({ drawRect(color) })

/** 버튼 틴트 면: 틴트를 Hue 혼합으로 얹은 뒤 알파 [alpha](기본 0.75)로 한 번 더 덮는다(F17 버튼). */
internal fun tintSurface(tint: Color, alpha: Float = 0.75f): DrawScope.() -> Unit = {
    drawRect(tint, blendMode = BlendMode.Hue)
    drawRect(tint, alpha = alpha)
}

/**
 * 글래스 면. 해석 순서: (1) 투명도 줄이기 -> 불투명 머티리얼 단색 (2) [LocalGlassSource] 가 null -> 같은 불투명 폴백
 * (3) 그 외 엔진 글래스(F17 버튼 프리셋). 대비 증가면 1dp 윤곽선을 더한다.
 * [glassTint] 는 이 면에만 적용되며(하위 트리에 [LocalHigGlassTint] 를 제공하지 않음) 기본값은 [HigTheme.glassTint].
 */
@Composable
fun Modifier.higGlass(
    shape: HigGlassShape,
    material: HigGlassMaterial = HigGlassMaterial.Regular,
    tint: Color? = null,
    glassTint: HigGlassTint = HigTheme.glassTint,
): Modifier = higGlassSurface(shape, material, tint, null, null, glassTint = glassTint)

/** 틴트 강도 인자가 없는 0.2.x 바이너리 호환 시그니처. */
@Deprecated("glassTint 인자를 받는 higGlass 를 사용", level = DeprecationLevel.HIDDEN)
@Composable
fun Modifier.higGlass(
    shape: HigGlassShape,
    material: HigGlassMaterial = HigGlassMaterial.Regular,
    tint: Color? = null,
): Modifier = higGlass(shape, material, tint, HigTheme.glassTint)

/** [higGlass] 에 눌림 배율([layerBlock])과 눌림 광([glow], `surface` 끝 = 내용 아래), 면색([surfaceColor], 기본 투명)을 더한 구현. [glassTint] 가 null 이면 [LocalHigGlassTint] 를 읽는다. */
@Composable
internal fun Modifier.higGlassSurface(
    shape: HigGlassShape,
    material: HigGlassMaterial,
    tint: Color?,
    layerBlock: (GraphicsLayerScope.() -> Unit)?,
    glow: PressGlowState?,
    surfaceColor: Color = Color.Transparent,
    glassTint: HigGlassTint? = null,
): Modifier {
    val acc = HigTheme.accessibility
    val colors = HigTheme.colors
    val sources = rememberLocalGlassSources()
    val dark = colors.isDark
    val step = (glassTint ?: LocalHigGlassTint.current).step
    val m = when {
        tint != null -> HigMaterial.GlassTinted
        material == HigGlassMaterial.Clear -> HigMaterial.GlassClear
        else -> HigMaterial.GlassRegular
    }
    val s = shape.toShape()
    val own = rememberOwnReach()
    val base = if (acc.increaseContrast) {
        this.border(1.dp, colors.opaqueSeparator, s)
    } else this
    if (acc.reduceTransparency || sources == null) {
        return base.background(HigMaterials.opaque(m, dark, tint ?: Color.Unspecified), s)
    }
    val spec = rememberButtonGlassSpec(shape, step, dark, material)
    val currentLayer by rememberUpdatedState(layerBlock)
    val stableLayer = remember(layerBlock != null) {
        if (layerBlock == null) null else { val block: GraphicsLayerScope.() -> Unit = { currentLayer?.invoke(this) }; block }
    }
    val tintFill = rememberTintFill(tint, step)
    val surface = remember(tintFill, glow, surfaceColor) {
        if (tintFill == null && glow == null && surfaceColor.alpha <= 0f) null else {
            val block: DrawScope.() -> Unit = {
                if (surfaceColor.alpha > 0f) drawRect(surfaceColor)
                tintFill?.invoke(this)
                if (glow != null) drawPressGlow(glow.g, glow.position)
            }
            block
        }
    }
    return base.then(own.modifier).glass(sources, ZeroProgress, { spec }, layerBlock = stableLayer, reach = own.reach, surface = surface)
}

/** 버튼 글래스 스펙을 [shape]·[step]·[dark]·[material] 이 바뀔 때만 다시 만들어 기억. 실행 중 테마·틴트 전환에 따라가도록 키를 고정한다. */
@Composable
internal fun rememberButtonGlassSpec(shape: HigGlassShape, step: Int, dark: Boolean, material: HigGlassMaterial): GlassSpec =
    remember(shape, step, dark, material) {
        (if (material == HigGlassMaterial.Clear) GlassPresets.buttonClear(step) else GlassPresets.button(step, dark)).copy(shape = shape.radii())
    }

/** 틴트 면 그리기 블록을 [tint]·[step] 이 바뀔 때만 다시 만들어 기억. 단계별 알파가 실행 중 전환을 따라가도록 키를 고정한다. */
@Composable
internal fun rememberTintFill(tint: Color?, step: Int): (DrawScope.() -> Unit)? =
    remember(tint, step) { tint?.let { tintSurface(it, GlassTintTables.tintAlpha[step]) } }

/**
 * 글래스 소스 영역. 소스-먼저-글래스 형제 순서를 지킬 것: `Box { GlassSourceBox(...) ; glassChildren }`.
 * [background] 는 소스가 불투명이어야 하므로 필수(Unspecified 면 [content] 가 직접 채움). 내부 글래스(멤버)도 같은 소스를 읽는다.
 * 소스 노드는 격리 층 안에 있어 소스 밖 조상의 다시 그리기(시트·오버레이 이동 등)로 재기록되지 않는다.
 */
@Composable
internal fun GlassSourceBox(
    source: GlassSource,
    background: Color,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier.graphicsLayer(IsolateLayer).glassSource(source).then(if (background != Color.Unspecified) Modifier.background(background) else Modifier),
    ) {
        CompositionLocalProvider(LocalGlassSource provides source, content = content)
    }
}

/**
 * 사용자 배경(사진 등) 위에 글래스 컨트롤을 두는 G4 컨테이너(SwiftUI `GlassEffectContainer` 대응).
 * [background] 가 소스, [content] 안에서는 [higGlass] 가 이 컨테이너의 소스를 읽는다.
 * [glassTint] 는 [content] 하위 트리에 [LocalHigGlassTint] 로 제공되어 그 안의 글래스 면에 적용된다.
 */
@Composable
fun HigGlassContainer(
    background: @Composable BoxScope.() -> Unit,
    modifier: Modifier = Modifier,
    glassTint: HigGlassTint = HigTheme.glassTint,
    content: @Composable BoxScope.() -> Unit,
) {
    val source = rememberGlassSource(HigTheme.colors.systemBackground)
    Box(modifier) {
        GlassSourceBox(source, background = Color.Unspecified, modifier = Modifier.matchParentSize()) {
            Box(Modifier.fillMaxSize()) { background() }
        }
        CompositionLocalProvider(LocalGlassSource provides source, LocalHigGlassTint provides glassTint) {
            content()
        }
    }
}

/** 틴트 강도 인자가 없는 0.2.x 바이너리 호환 시그니처. */
@Deprecated("glassTint 인자를 받는 HigGlassContainer 를 사용", level = DeprecationLevel.HIDDEN)
@Composable
fun HigGlassContainer(
    background: @Composable BoxScope.() -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) = HigGlassContainer(background, modifier, HigTheme.glassTint, content)
