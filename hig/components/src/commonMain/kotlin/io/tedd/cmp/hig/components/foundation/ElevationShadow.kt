package io.tedd.cmp.hig.components.foundation

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp

/** 플랫폼 고도 그림자의 ambient·spot 색 지정을 존중하는지 여부. Android 27 이하는 색이 무시돼 시스템 기본 그림자가 과하게 짙다. */
internal expect val ElevationShadowHonorsColor: Boolean

/**
 * 색을 지정한 고도 그림자. 색을 존중하지 않는 플랫폼에서는 그리지 않고 [higPanel][io.tedd.cmp.hig.components.presentation.higPanel] 글래스 프리셋의 번짐 그림자만 남겨 API 별 농도 차이를 없앤다.
 */
internal fun Modifier.higElevationShadow(elevation: Dp, shape: Shape, ambientColor: Color, spotColor: Color): Modifier =
    if (ElevationShadowHonorsColor) shadow(elevation, shape, ambientColor = ambientColor, spotColor = spotColor) else this
