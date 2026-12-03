package io.tedd.cmp.hig.glass.decoration

import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.skiaPaint
import io.tedd.cmp.hig.glass.math.blurSigma
import org.jetbrains.skia.FilterBlurMode
import org.jetbrains.skia.MaskFilter

internal actual fun Paint.setMaskBlur(radius: Float) {
    skiaPaint.maskFilter = MaskFilter.makeBlur(FilterBlurMode.NORMAL, blurSigma(radius), true)
}
