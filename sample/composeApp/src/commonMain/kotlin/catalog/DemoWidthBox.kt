package io.tedd.cmp.hig.sample.catalog

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 화면보다 넓은 컨테이너 폭(Regular 820)을 [width] x [height] 로 레이아웃한 뒤 가용 폭에 맞춰 균일 축소해 보여 주는 데모 상자. 터치 좌표는 축소 변환을 따른다.
 * [shrink] 가 false 면 축소하지 않고 [width] 와 가용 폭 중 작은 쪽을 그대로 써서, 실기기 크기 그대로 보여 준다.
 */
@Composable
internal fun DemoWidthBox(width: Dp, height: Dp, modifier: Modifier = Modifier, shrink: Boolean = true, content: @Composable BoxScope.() -> Unit) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val laidOut = if (shrink) width else minOf(width, maxWidth)
        val scale = (maxWidth / laidOut).coerceAtMost(1f)
        Box(Modifier.size(laidOut * scale, height * scale).clip(RoundedCornerShape(24.dp))) {
            Box(
                Modifier.wrapContentSize(Alignment.TopStart, unbounded = true).requiredSize(laidOut, height)
                    .graphicsLayer { scaleX = scale; scaleY = scale; transformOrigin = TransformOrigin(0f, 0f) },
                content = content,
            )
        }
    }
}
