package io.tedd.cmp.hig.tokens.type

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import io.tedd.cmp.hig.tokens.res.Res
import io.tedd.cmp.hig.tokens.res.inter_bold
import io.tedd.cmp.hig.tokens.res.inter_regular
import io.tedd.cmp.hig.tokens.res.inter_semibold
import org.jetbrains.compose.resources.Font

actual object HigFonts {
    @Composable
    actual fun fontFamily(): FontFamily = FontFamily(
        Font(Res.font.inter_regular, FontWeight.Normal),
        Font(Res.font.inter_semibold, FontWeight.SemiBold),
        Font(Res.font.inter_bold, FontWeight.Bold),
    )

    actual fun trackingPt(sizePt: Float, higTrackingPt: Float): Float = InterTracking.trackingPt(sizePt)
}
