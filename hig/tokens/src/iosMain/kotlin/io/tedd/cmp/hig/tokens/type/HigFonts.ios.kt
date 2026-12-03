package io.tedd.cmp.hig.tokens.type

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily

actual object HigFonts {
    @Composable
    actual fun fontFamily(): FontFamily = FontFamily.Default

    actual fun trackingPt(sizePt: Float, higTrackingPt: Float): Float = IosTracking.trackingPt(sizePt, higTrackingPt)
}
