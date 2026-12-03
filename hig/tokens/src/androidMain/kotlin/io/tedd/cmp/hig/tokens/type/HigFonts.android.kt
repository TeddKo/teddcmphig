package io.tedd.cmp.hig.tokens.type

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

actual object HigFonts {
    /**
     * OS 기본 글꼴. API 28 미만은 기본 글꼴이 굵기를 일반·굵게 두 단계로만 골라 Medium(500)이 일반으로 떨어지므로,
     * 시스템 `sans-serif-medium` 을 500 굵기로 묶은 글꼴 묶음 사용.
     */
    @Composable
    actual fun fontFamily(): FontFamily = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) LegacyFamily else FontFamily.Default

    actual fun trackingPt(sizePt: Float, higTrackingPt: Float): Float = 0f
}

/** API 28 미만용 400·500·700 굵기의 시스템 산세리프 묶음. 그 밖의 굵기는 가장 가까운 굵기로 매칭. */
private val LegacyFamily = FontFamily(
    Font(DeviceFontFamilyName("sans-serif"), FontWeight.Normal),
    Font(DeviceFontFamilyName("sans-serif-medium"), FontWeight.Medium),
    Font(DeviceFontFamilyName("sans-serif"), FontWeight.Bold),
)
