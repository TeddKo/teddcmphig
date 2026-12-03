package io.tedd.cmp.hig.glass.mesh

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * 삼각형 목록의 1px 화소 중심 커버리지 래스터(시험 보조).
 * 창은 (originX, originY) 에서 width x height 화소, 경계 위 화소도 덮인 것으로 셈.
 */
internal class CoverageRaster(val width: Int, val height: Int, val originX: Float, val originY: Float) {
    /** 화소별 덮인 삼각형 수. */
    val count = IntArray(width * height)

    fun covered(x: Int, y: Int): Boolean = count[y * width + x] > 0

    /** 인덱스 삼각형 목록 누적. 정점은 (x, y) 쌍 배열. */
    fun add(verts: FloatArray, indices: ShortArray, indexCount: Int) {
        var i = 0
        while (i + 2 < indexCount) {
            val a = (indices[i].toInt() and 0xFFFF) * 2
            val b = (indices[i + 1].toInt() and 0xFFFF) * 2
            val c = (indices[i + 2].toInt() and 0xFFFF) * 2
            triangle(verts[a], verts[a + 1], verts[b], verts[b + 1], verts[c], verts[c + 1])
            i += 3
        }
    }

    private fun triangle(ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float) {
        val area = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax)
        if (area > -1e-9f && area < 1e-9f) return
        val x0 = max(floor(min(ax, min(bx, cx)) - originX - 0.5f).toInt(), 0)
        val x1 = min(ceil(max(ax, max(bx, cx)) - originX - 0.5f).toInt(), width - 1)
        val y0 = max(floor(min(ay, min(by, cy)) - originY - 0.5f).toInt(), 0)
        val y1 = min(ceil(max(ay, max(by, cy)) - originY - 0.5f).toInt(), height - 1)
        val tol = -1e-5f
        for (y in y0..y1) {
            val py = originY + y + 0.5f
            for (x in x0..x1) {
                val px = originX + x + 0.5f
                val w0 = ((bx - ax) * (py - ay) - (by - ay) * (px - ax)) / area
                val w1 = ((cx - bx) * (py - by) - (cy - by) * (px - bx)) / area
                val w2 = ((ax - cx) * (py - cy) - (ay - cy) * (px - cx)) / area
                if (w0 >= tol && w1 >= tol && w2 >= tol) count[y * width + x]++
            }
        }
    }
}
