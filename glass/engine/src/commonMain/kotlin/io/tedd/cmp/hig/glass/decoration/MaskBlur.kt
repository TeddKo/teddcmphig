package io.tedd.cmp.hig.glass.decoration

import androidx.compose.ui.graphics.Paint

/** 페인트에 가우시안 마스크 블러를 건다. radius 는 사양 σ(r) 식의 반경 r(px). 소프트웨어 캔버스 전용. */
internal expect fun Paint.setMaskBlur(radius: Float)
