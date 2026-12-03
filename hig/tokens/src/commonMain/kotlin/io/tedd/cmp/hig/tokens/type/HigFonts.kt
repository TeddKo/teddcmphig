package io.tedd.cmp.hig.tokens.type

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily

/** 플랫폼별 글꼴과 트래킹 정책. iOS=시스템 글꼴, Android/데스크톱=OS 기본, 웹=Inter(webMain 리소스). */
expect object HigFonts {
    @Composable
    fun fontFamily(): FontFamily

    /** HIG 트래킹(pt/자)을 플랫폼 글꼴에 맞는 letterSpacing(pt/자)으로 변환. */
    fun trackingPt(sizePt: Float, higTrackingPt: Float): Float
}
