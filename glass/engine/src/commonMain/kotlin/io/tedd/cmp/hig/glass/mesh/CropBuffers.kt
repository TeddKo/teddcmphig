package io.tedd.cmp.hig.glass.mesh

import io.tedd.cmp.hig.glass.ExperimentalGlassApi

/**
 * 팔별 크롭 화소 버퍼 3중 순환(직전 두 프레임에 읽힌 버퍼는 쓰지 않음). 비트맵 생성·`prepareToDraw` 는 호출 쪽 책임.
 * 버퍼 크기는 팔 사각형 크기 고정이라 프레임당 재할당 0.
 */
@ExperimentalGlassApi
class CropBuffers(private val arms: List<Arm>) {
    private val buffers: Array<Array<IntArray>> =
        Array(arms.size) { a -> Array(3) { IntArray(arms[a].rect.width * arms[a].rect.height) } }
    private var slot = 2

    /**
     * 스냅샷 화소 배열 [snap](가로 [snapW])에서 글래스 원점 ([originX], [originY]) 기준 팔 사각형들을 다음 슬롯으로 복사.
     * 스냅샷 밖은 0 으로 채움. 복사한 바이트 수를 반환.
     */
    fun cropInto(snap: IntArray, snapW: Int, originX: Int, originY: Int): Int {
        slot = (slot + 1) % 3
        val snapH = if (snapW > 0) snap.size / snapW else 0
        var bytes = 0
        for (a in arms.indices) {
            val rect = arms[a].rect
            val w = rect.width
            val h = rect.height
            val dst = buffers[a][slot]
            val sx0 = originX + rect.left
            val from = max0(sx0)
            val to = minOf(sx0 + w, snapW)
            for (y in 0 until h) {
                val sy = originY + rect.top + y
                val rowStart = y * w
                if (sy < 0 || sy >= snapH || from >= to) {
                    dst.fill(0, rowStart, rowStart + w)
                } else {
                    if (from > sx0) dst.fill(0, rowStart, rowStart + (from - sx0))
                    snap.copyInto(dst, rowStart + (from - sx0), sy * snapW + from, sy * snapW + to)
                    if (to < sx0 + w) dst.fill(0, rowStart + (to - sx0), rowStart + w)
                }
            }
            bytes += w * h * 4
        }
        return bytes
    }

    /** 가장 최근 [cropInto] 가 쓴 팔 [arm] 의 버퍼(행 우선, 가로 = 팔 너비). */
    fun buffer(arm: Int): IntArray = buffers[arm][slot]

    private fun max0(v: Int): Int = if (v < 0) 0 else v
}
