package io.tedd.cmp.hig.components.foundation

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 바깥 그림자(글래스 반경 24 + 오프셋, 플랫폼 고도 그림자 40dp)가 번지는 최대 범위를 담는 기본 여유. */
internal val FadeBleed: Dp = 64.dp

/** [size] 를 [bleed] px 만큼 사방으로 넓힌 사각형. */
internal fun fadeBleedRect(size: Size, bleed: Float): Rect = Rect(0f - bleed, 0f - bleed, size.width + bleed, size.height + bleed)

/**
 * 안쪽 그리기 전체에 [alpha] 를 적용하는 페이드. 컴포즈 `graphicsLayer { alpha }` 는 오프스크린 층을 노드 크기에 묶어 노드 밖으로 번지는 그림자를 사각형으로 잘라내므로,
 * 그림자 번짐 여유 [bleed] 만큼 넓힌 경계의 `saveLayer` 로 직접 적용한다. 알파가 1 이면 층을 열지 않는다.
 * 배율·이동은 이 한정자보다 바깥의 `graphicsLayer` 에 두고 알파만 여기 둔다.
 */
internal fun Modifier.higFadeBleed(bleed: Dp = FadeBleed, alpha: () -> Float): Modifier = drawWithCache {
    val paint = Paint()
    val bounds = fadeBleedRect(size, bleed.toPx())
    onDrawWithContent {
        val a = alpha().coerceIn(0f, 1f)
        if (a >= 1f) {
            drawContent()
        } else if (a > 0f) {
            drawIntoCanvas { canvas ->
                paint.alpha = a
                canvas.saveLayer(bounds, paint)
                drawContent()
                canvas.restore()
            }
        }
    }
}
