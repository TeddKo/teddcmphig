package io.tedd.cmp.hig.glass.body

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.RuntimeShader
import android.graphics.Shader
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asComposeRenderEffect
import android.graphics.RenderEffect as AndroidRenderEffect

private val OffsetIndexes = intArrayOf(4, 9, 14, 19)

/** Android 33+ AGSL 효과 체인 생성기. 색 오프셋은 정규화 값에 255 를 곱해 [ColorMatrix] 에 넘긴다. */
@RequiresApi(33)
internal class AgslEffectFactory : EffectChainFactory<RenderEffect> {
    private val program = lensShaderSource()
    private val emptyMask: Shader by lazy(LazyThreadSafetyMode.NONE) {
        BitmapShader(Bitmap.createBitmap(1, 1, Bitmap.Config.ALPHA_8), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    }

    override fun create(plan: EffectChainPlan): RenderEffect {
        var chain: AndroidRenderEffect? = null
        val matrix = plan.colorMatrix
        if (matrix != null) {
            val scaled = matrix.copyOf()
            for (i in OffsetIndexes) scaled[i] *= 255f
            val filter = ColorMatrixColorFilter(ColorMatrix(scaled))
            chain = AndroidRenderEffect.createColorFilterEffect(filter)
        }
        if (plan.blurSigma > 0f) {
            val sigma = plan.blurSigma
            val inner = chain
            chain = if (inner == null) {
                AndroidRenderEffect.createBlurEffect(sigma, sigma, Shader.TileMode.CLAMP)
            } else {
                AndroidRenderEffect.createBlurEffect(sigma, sigma, inner, Shader.TileMode.CLAMP)
            }
        }
        val lens = AndroidRenderEffect.createRuntimeShaderEffect(lensShader(plan), LensShaderNames.input)
        val inner = chain
        return (if (inner == null) lens else AndroidRenderEffect.createChainEffect(lens, inner)).asComposeRenderEffect()
    }

    private fun lensShader(plan: EffectChainPlan): RuntimeShader {
        val u = plan.uniforms
        val shader = RuntimeShader(program)
        shader.setFloatUniform("halfSize", u.halfSize[0], u.halfSize[1])
        shader.setFloatUniform("radii", u.radii[0], u.radii[1], u.radii[2], u.radii[3])
        shader.setFloatUniform("lens", u.lens[0], u.lens[1], u.lens[2])
        shader.setFloatUniform("dispersion", u.dispersion)
        shader.setFloatUniform("fieldGain", u.fieldGain)
        shader.setFloatUniform("fieldStep", u.fieldStep)
        shader.setFloatUniform("fieldScale", u.fieldScale[0], u.fieldScale[1])
        shader.setFloatUniform("fld", u.fieldTable)
        shader.setFloatUniform("fpTl", u.footprints[0], u.footprints[1])
        shader.setFloatUniform("fpTr", u.footprints[2], u.footprints[3])
        shader.setFloatUniform("fpBr", u.footprints[4], u.footprints[5])
        shader.setFloatUniform("fpBl", u.footprints[6], u.footprints[7])
        shader.setFloatUniform("pad", u.pad[0], u.pad[1])
        for (i in 0 until 4) shader.setInputShader(LensShaderNames.maskShaders[i], maskShader(plan.masks, i))
        return shader
    }

    private fun maskShader(masks: CornerMaskSlots, i: Int): Shader {
        val image = masks.bitmap[i] ?: return emptyMask
        if (masks.fx[i] <= 0 || masks.fy[i] <= 0) return emptyMask
        val bitmap = image.asAndroidBitmap()
        val shader = BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        shader.filterMode = BitmapShader.FILTER_MODE_LINEAR
        val fit = Matrix()
        fit.setScale(masks.fx[i].toFloat() / bitmap.width, masks.fy[i].toFloat() / bitmap.height)
        shader.setLocalMatrix(fit)
        return shader
    }
}
