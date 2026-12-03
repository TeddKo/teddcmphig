package io.tedd.cmp.hig.tokens.shape

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.min

/**
 * Apple 연속 모서리(`cornerCurve = .continuous`, SwiftUI `.continuous`)를 따르는 둥근 사각형.
 *
 * 비글래스 표면 전용이다. 글래스 굴절은 원/캡슐/균일 둥근 사각형만 지원하므로 글래스에는 쓰지 않는다.
 *
 * @param smoothing 0 이면 일반 원호 모서리, 1 이면 iOS 실측 곡선. 변 길이가 모자라면 모서리별로 자동 감소한다.
 */
@Immutable
class ContinuousRoundedShape(
    topStart: CornerSize,
    topEnd: CornerSize,
    bottomEnd: CornerSize,
    bottomStart: CornerSize,
    val smoothing: Float = 1f,
) : CornerBasedShape(topStart, topEnd, bottomEnd, bottomStart) {

    constructor(radius: Dp, smoothing: Float = 1f) : this(
        CornerSize(radius), CornerSize(radius), CornerSize(radius), CornerSize(radius), smoothing,
    )

    constructor(topStart: Dp, topEnd: Dp, bottomEnd: Dp, bottomStart: Dp, smoothing: Float = 1f) : this(
        CornerSize(topStart), CornerSize(topEnd), CornerSize(bottomEnd), CornerSize(bottomStart), smoothing,
    )

    override fun copy(topStart: CornerSize, topEnd: CornerSize, bottomEnd: CornerSize, bottomStart: CornerSize) =
        ContinuousRoundedShape(topStart, topEnd, bottomEnd, bottomStart, smoothing)

    override fun createOutline(
        size: Size,
        topStart: Float,
        topEnd: Float,
        bottomEnd: Float,
        bottomStart: Float,
        layoutDirection: LayoutDirection,
    ): Outline {
        val ltr = layoutDirection == LayoutDirection.Ltr
        return Outline.Generic(
            continuousRoundedPath(
                size.width, size.height,
                if (ltr) topStart else topEnd, if (ltr) topEnd else topStart,
                if (ltr) bottomEnd else bottomStart, if (ltr) bottomStart else bottomEnd,
                smoothing.toDouble(),
            ),
        )
    }

    override fun equals(other: Any?) = other is ContinuousRoundedShape &&
        topStart == other.topStart && topEnd == other.topEnd && bottomEnd == other.bottomEnd &&
        bottomStart == other.bottomStart && smoothing == other.smoothing

    override fun hashCode() = 31 * (31 * (31 * (31 * topStart.hashCode() + topEnd.hashCode()) + bottomEnd.hashCode()) + bottomStart.hashCode()) + smoothing.hashCode()

    override fun toString() = "ContinuousRoundedShape($topStart, $topEnd, $bottomEnd, $bottomStart, smoothing=$smoothing)"
}

/** 좌상, 우상, 우하, 좌하 순 반지름(px). 반지름은 짧은 변의 절반으로, 인접 모서리 연장 합은 변 길이로 제한한다. */
internal fun continuousRoundedPath(
    w: Float, h: Float, tl: Float, tr: Float, br: Float, bl: Float, smoothing: Double,
): Path {
    val maxR = min(w, h) / 2.0
    val rs = doubleArrayOf(tl.toDouble().coerceIn(0.0, maxR), tr.toDouble().coerceIn(0.0, maxR), br.toDouble().coerceIn(0.0, maxR), bl.toDouble().coerceIn(0.0, maxR))
    // 변: 위(tl,tr) 오른(tr,br) 아래(br,bl) 왼(bl,tl)
    val sides = arrayOf(intArrayOf(0, 1, 0), intArrayOf(1, 2, 1), intArrayOf(2, 3, 0), intArrayOf(3, 0, 1))
    for ((i, s) in sides.withIndex()) {
        val len = (if (i % 2 == 0) w else h).toDouble()
        val sum = rs[s[0]] + rs[s[1]]
        if (sum > len) { rs[s[0]] *= len / sum; rs[s[1]] *= len / sum }
    }
    val ext = DoubleArray(4) { ContinuousCorner(rs[it], smoothing).p }
    val scale = doubleArrayOf(1.0, 1.0, 1.0, 1.0)
    for ((i, s) in sides.withIndex()) {
        val len = (if (i % 2 == 0) w else h).toDouble()
        val sum = ext[s[0]] + ext[s[1]]
        if (sum > len) {
            val f = len / sum
            scale[s[0]] = min(scale[s[0]], f)
            scale[s[1]] = min(scale[s[1]], f)
        }
    }
    val corners = Array(4) { ContinuousCorner(rs[it], ContinuousCorner.smoothingFor(rs[it], smoothing, ext[it] * scale[it])) }
    val path = Path()
    // 시계 방향. 시작점은 좌상 꼭짓점의 왼쪽 변 위.
    path.moveTo(0f, corners[0].p.toFloat())
    corners[0].appendTo(path, 0f, 0f, 0f, 1f, 1f, 0f)
    corners[1].appendTo(path, w, 0f, -1f, 0f, 0f, 1f)
    corners[2].appendTo(path, w, h, 0f, -1f, -1f, 0f)
    corners[3].appendTo(path, 0f, h, 1f, 0f, 0f, -1f)
    path.close()
    return path
}
