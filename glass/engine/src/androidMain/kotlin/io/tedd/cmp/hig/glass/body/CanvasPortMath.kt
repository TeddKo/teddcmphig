package io.tedd.cmp.hig.glass.body

import androidx.compose.ui.graphics.Matrix

/** 셰이더 행렬의 선형부(a b c d)와 이동부(tx ty)를 [out] 6칸 `[a, b, c, d, tx, ty]` 에 분리. 할당 없음. */
internal fun splitAffine(matrix: Matrix, out: FloatArray) {
    val v = matrix.values
    out[0] = v[0]
    out[1] = v[4]
    out[2] = v[1]
    out[3] = v[5]
    out[4] = v[12]
    out[5] = v[13]
}

/** [src] 앞 [count] 칸(x, y 쌍)에서 ([dx], [dy]) 를 더해 [dst] 에 쓴다. [dst] 는 [src] 와 달라도 되고 새로 할당하지 않는다. */
internal fun offsetPairs(src: FloatArray, dst: FloatArray, count: Int, dx: Float, dy: Float) {
    var i = 0
    while (i + 1 < count) {
        dst[i] = src[i] + dx
        dst[i + 1] = src[i + 1] + dy
        i += 2
    }
}

/**
 * 비트맵별 셰이더 캐시. 같은 비트맵(동일성)에는 [create] 를 한 번만 부르고, 용량을 넘으면 오래된 칸부터 덮어쓴다.
 * Rest·Press 교대로 그릴 때 셰이더가 매번 새로 만들어지지 않게 한다.
 */
internal class BitmapShaderCache<B : Any, S : Any>(capacity: Int, private val create: (B) -> S) {
    private val bitmaps = arrayOfNulls<Any>(capacity)
    private val shaders = arrayOfNulls<Any>(capacity)
    private var next = 0

    var creations = 0
        private set

    @Suppress("UNCHECKED_CAST")
    fun get(bitmap: B): S {
        for (i in bitmaps.indices) if (bitmaps[i] === bitmap) return shaders[i] as S
        val made = create(bitmap)
        creations++
        bitmaps[next] = bitmap
        shaders[next] = made
        next = (next + 1) % bitmaps.size
        return made
    }
}
