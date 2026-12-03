package io.tedd.cmp.hig.glass.decoration

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import kotlin.math.min

/**
 * 9분할 중 가운데를 뺀 8조각의 (원본 사각형, 대상 사각형) 쌍.
 * 원본은 [tile] 좌표, 대상은 [size] 좌표(원점 왼쪽 위). [insetX]·[insetY] 는 축별 코너 조각 크기이고
 * 대상이 inset 의 두 배보다 작으면 그 축의 대상 inset 만 절반으로 줄임.
 * 크기가 0 이하·NaN 이면 빈 목록.
 */
@ExperimentalGlassApi
fun nineSliceRects(size: Size, tile: Size, insetX: Float, insetY: Float = insetX): List<Pair<Rect, Rect>> {
    val w = size.width
    val h = size.height
    if (!(w > 0f && h > 0f) || !(tile.width > 0f && tile.height > 0f) || !(insetX > 0f) || !(insetY > 0f)) return emptyList()
    val dx = min(insetX, w / 2f)
    val dy = min(insetY, h / 2f)
    val sx = min(insetX, tile.width / 2f)
    val sy = min(insetY, tile.height / 2f)
    val srcX = floatArrayOf(0f, sx, tile.width - sx, tile.width)
    val srcY = floatArrayOf(0f, sy, tile.height - sy, tile.height)
    val dstX = floatArrayOf(0f, dx, w - dx, w)
    val dstY = floatArrayOf(0f, dy, h - dy, h)
    val out = ArrayList<Pair<Rect, Rect>>(8)
    for (row in 0 until 3) {
        for (col in 0 until 3) {
            if (row == 1 && col == 1) continue
            if (dstX[col + 1] <= dstX[col] || dstY[row + 1] <= dstY[row]) continue
            out += Rect(srcX[col], srcY[row], srcX[col + 1], srcY[row + 1]) to
                Rect(dstX[col], dstY[row], dstX[col + 1], dstY[row + 1])
        }
    }
    return out
}
