package io.tedd.cmp.hig.tokens.shape

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 표준 반지름 토큰. Control 계열은 iOS 26.5 UIButton 실측(`goldens/ios-native/metrics.json`). */
object HigRadius {
    val Control = 14.dp
    val ControlLarge = 17.dp
    val Card = 26.dp
}

/** 글래스가 아닌 표면의 표준 모양. 글래스용 모양은 엔진의 굴절 지원 집합(원/캡슐/균일 둥근 사각형)을 따른다. */
object HigShapes {
    val Control = ContinuousRoundedShape(HigRadius.Control)
    val ControlLarge = ContinuousRoundedShape(HigRadius.ControlLarge)
    val Card = ContinuousRoundedShape(HigRadius.Card)
    val Capsule = RoundedCornerShape(percent = 50)
    val Circle = CircleShape
}

/** 동심 반지름: 바깥 컨테이너 반지름에서 안쪽 여백을 뺀 값(0 미만이면 0). */
fun concentric(outer: Dp, padding: Dp): Dp = (outer - padding).coerceAtLeast(0.dp)
