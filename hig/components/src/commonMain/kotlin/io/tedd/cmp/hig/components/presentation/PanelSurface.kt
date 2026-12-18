package io.tedd.cmp.hig.components.presentation

import androidx.compose.foundation.background
import io.tedd.cmp.hig.glass.model.GlassSpec
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import io.tedd.cmp.hig.glass.math.CornerRadii
import kotlin.math.roundToInt
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.glass.node.glass
import io.tedd.cmp.hig.components.foundation.HigGlassShape
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.ZeroProgress
import io.tedd.cmp.hig.components.foundation.radii
import io.tedd.cmp.hig.components.foundation.rememberLocalGlassSources
import io.tedd.cmp.hig.components.foundation.LocalHigGlassTint
import io.tedd.cmp.hig.components.foundation.rememberOwnReach
import io.tedd.cmp.hig.components.foundation.step
import io.tedd.cmp.hig.components.foundation.surfaceFill
import io.tedd.cmp.hig.components.glass.GlassPresets
import io.tedd.cmp.hig.tokens.material.HigMaterial
import io.tedd.cmp.hig.tokens.material.HigMaterials

/**
 * 패널 면(메뉴·알림=[HigMaterial.GlassPanel], 확인 대화상자=[HigMaterial.GlassDialog], 팝오버=[HigMaterial.GlassPopover]).
 * 패널·대화상자 프리셋을 쓰고 면색은 [HigMaterials] 가 정한다. 알림 스크림은 호스트가 글래스 소스 안에 그린다.
 */
@Composable
internal fun Modifier.higPanel(
    shape: HigGlassShape,
    material: HigMaterial,
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null,
    hideOwnContent: Boolean = false,
): Modifier {
    val acc = HigTheme.accessibility
    val colors = HigTheme.colors
    val sources = rememberLocalGlassSources()
    val s = when (shape) {
        HigGlassShape.Capsule -> RoundedCornerShape(percent = 50)
        HigGlassShape.Circle -> CircleShape
        is HigGlassShape.Rounded -> RoundedCornerShape(shape.radius)
    }
    val base = if (acc.increaseContrast) border(1.dp, colors.opaqueSeparator, s) else this
    if (acc.reduceTransparency || sources == null) return base.then(if (layerBlock == null) Modifier else Modifier.graphicsLayer(layerBlock)).background(HigMaterials.opaque(material, colors.isDark), s)
    val dark = colors.isDark
    val own = rememberOwnReach()
    val step = LocalHigGlassTint.current.step
    val spec = remember(shape, material, dark, step) {
        when (material) {
            HigMaterial.GlassDialog -> GlassPresets.dialog(dark, shape.radii(), step)
            HigMaterial.GlassPopover -> GlassPresets.popover(shape.radii(), step, dark)
            HigMaterial.GlassSearch -> GlassPresets.searchField(step, dark)
            else -> GlassPresets.panel(shape.radii(), step, dark)
        }
    }
    val fill = remember(material, dark) { surfaceFill(HigMaterials.surface(material, dark)) }
    return base.then(own.modifier).glass(sources, ZeroProgress, { spec }, layerBlock = layerBlock, reach = own.reach, surface = fill, hideOwnContent = hideOwnContent)
}

/** 그리기 단계에 [radiusDp] 를 읽어 반경이 매 프레임 바뀌는 둥근 사각형. 반경은 짧은 변의 절반으로 제한한다. */
internal class MorphRoundedShape(private val radiusDp: () -> Float) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Rounded(RoundRect(size.toRect(), CornerRadius(minOf(radiusDp() * density.density, size.minDimension / 2f))))
}

/** 반경을 0.5dp 단위로 반올림해 [GlassPresets.panel] 의 반경·단계 캐시를 적중시킨다. 고정 강도에서는 프레임마다 새 스펙을 만들지 않는다. */
internal fun morphPanelSpec(radiusDp: Float, step: Int, dark: Boolean): GlassSpec {
    val r = (radiusDp * 2f).roundToInt() / 2f
    return GlassPresets.panel(CornerRadii(r, r, r, r), step, dark)
}

/**
 * [higPanel] 의 반경 가변 판. 메뉴 모프처럼 면 크기와 모서리 반경이 함께 변하는 패널용으로, 반경은 [radiusDp] 를 그리기 단계에서 읽는다.
 * 글래스 반경은 0.5dp 단위로 반올림해 프리셋 캐시 항목 수를 제한한다.
 */
@Composable
internal fun Modifier.higMorphPanel(radiusDp: () -> Float, material: HigMaterial): Modifier {
    val acc = HigTheme.accessibility
    val colors = HigTheme.colors
    val sources = rememberLocalGlassSources()
    val s = MorphRoundedShape(radiusDp)
    val base = if (acc.increaseContrast) border(1.dp, colors.opaqueSeparator, s) else this
    if (acc.reduceTransparency || sources == null) return base.background(HigMaterials.opaque(material, colors.isDark), s)
    val dark = colors.isDark
    val own = rememberOwnReach()
    val fill = remember(material, dark) { surfaceFill(HigMaterials.surface(material, dark)) }
    val step by rememberUpdatedState(LocalHigGlassTint.current.step)
    return base.then(own.modifier).glass(sources, ZeroProgress, { morphPanelSpec(radiusDp(), step, dark) }, reach = own.reach, surface = fill)
}
