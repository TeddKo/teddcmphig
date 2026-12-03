package io.tedd.cmp.hig.glass.decoration

import android.graphics.BlurMaskFilter
import androidx.compose.ui.graphics.Paint

@Suppress("DEPRECATION")
internal actual fun Paint.setMaskBlur(radius: Float) {
    asFrameworkPaint().maskFilter = BlurMaskFilter(radius, BlurMaskFilter.Blur.NORMAL)
}
