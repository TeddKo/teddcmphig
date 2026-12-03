package io.tedd.cmp.hig.glass.body

import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asSkiaBitmap
import org.jetbrains.skia.ColorFilter
import org.jetbrains.skia.ColorMatrix
import org.jetbrains.skia.FilterMipmap
import org.jetbrains.skia.FilterMode
import org.jetbrains.skia.FilterTileMode
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageFilter
import org.jetbrains.skia.Matrix33
import org.jetbrains.skia.MipmapMode
import org.jetbrains.skia.RuntimeEffect
import org.jetbrains.skia.RuntimeShaderBuilder
import org.jetbrains.skia.Shader

/** iOS·desktop·js·wasm SkSL 효과 체인 생성기. Skia 색 행렬 오프셋은 정규화 값 그대로 쓴다. */
internal class SkslEffectFactory : EffectChainFactory<RenderEffect> {
    private val effect = RuntimeEffect.makeForShader(lensShaderSource())
    private val emptyMask: Shader by lazy(LazyThreadSafetyMode.NONE) { Shader.makeEmpty() }

    override fun create(plan: EffectChainPlan): RenderEffect {
        var chain: ImageFilter? = null
        val matrix = plan.colorMatrix
        if (matrix != null) {
            chain = ImageFilter.makeColorFilter(ColorFilter.makeMatrix(ColorMatrix(matrix)), chain, null)
        }
        if (plan.blurSigma > 0f) {
            chain = ImageFilter.makeBlur(plan.blurSigma, plan.blurSigma, FilterTileMode.CLAMP, chain)
        }
        return ImageFilter.makeRuntimeShader(lensBuilder(plan), LensShaderNames.input, chain).asComposeRenderEffect()
    }

    private fun lensBuilder(plan: EffectChainPlan): RuntimeShaderBuilder {
        val u = plan.uniforms
        val builder = RuntimeShaderBuilder(effect)
        builder.uniform("halfSize", u.halfSize[0], u.halfSize[1])
        builder.uniform("radii", u.radii[0], u.radii[1], u.radii[2], u.radii[3])
        builder.uniform("lens", u.lens[0], u.lens[1], u.lens[2])
        builder.uniform("dispersion", u.dispersion)
        builder.uniform("fieldGain", u.fieldGain)
        builder.uniform("fieldStep", u.fieldStep)
        builder.uniform("fieldScale", u.fieldScale[0], u.fieldScale[1])
        builder.uniform("fld", u.fieldTable)
        builder.uniform("fpTl", u.footprints[0], u.footprints[1])
        builder.uniform("fpTr", u.footprints[2], u.footprints[3])
        builder.uniform("fpBr", u.footprints[4], u.footprints[5])
        builder.uniform("fpBl", u.footprints[6], u.footprints[7])
        builder.uniform("pad", u.pad[0], u.pad[1])
        for (i in 0 until 4) builder.child(LensShaderNames.maskShaders[i], maskShader(plan.masks, i))
        return builder
    }

    private fun maskShader(masks: CornerMaskSlots, i: Int): Shader {
        val image = masks.bitmap[i] ?: return emptyMask
        if (masks.fx[i] <= 0 || masks.fy[i] <= 0) return emptyMask
        val skia = Image.makeFromBitmap(image.asSkiaBitmap())
        val fit = Matrix33.makeScale(masks.fx[i].toFloat() / image.width, masks.fy[i].toFloat() / image.height)
        return skia.makeShader(FilterTileMode.CLAMP, FilterTileMode.CLAMP, FilterMipmap(FilterMode.LINEAR, MipmapMode.NONE), fit)
    }
}
