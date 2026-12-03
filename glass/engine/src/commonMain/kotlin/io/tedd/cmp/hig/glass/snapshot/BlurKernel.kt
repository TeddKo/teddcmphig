package io.tedd.cmp.hig.glass.snapshot

import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.math.adjustMatrix
import io.tedd.cmp.hig.glass.model.Adjust
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

private fun boxSizes(sigma: Float): IntArray {
    val ideal = sqrt(4f * sigma * sigma + 1f)
    var lower = floor(ideal).toInt()
    if (lower % 2 == 0) lower--
    if (lower < 1) lower = 1
    val upper = lower + 2
    val lowerCount = ((12f * sigma * sigma - 3f * lower * lower - 12f * lower - 9f) / (-4f * lower - 4f)).roundToInt()
    return IntArray(3) { if (it < lowerCount) lower else upper }
}

private fun boxPass(src: IntArray, dst: IntArray, lines: Int, lineStep: Int, step: Int, len: Int, radius: Int) {
    val size = 2 * radius + 1
    val half = size / 2
    for (line in 0 until lines) {
        val base = line * lineStep
        var sa = 0
        var sr = 0
        var sg = 0
        var sb = 0
        for (k in -radius..radius) {
            val p = src[base + min(max(k, 0), len - 1) * step]
            sa += p ushr 24
            sr += (p shr 16) and 0xFF
            sg += (p shr 8) and 0xFF
            sb += p and 0xFF
        }
        for (i in 0 until len) {
            dst[base + i * step] = ((sa + half) / size shl 24) or
                ((sr + half) / size shl 16) or
                ((sg + half) / size shl 8) or
                ((sb + half) / size)
            val add = src[base + min(i + radius + 1, len - 1) * step]
            val rem = src[base + max(i - radius, 0) * step]
            sa += (add ushr 24) - (rem ushr 24)
            sr += ((add shr 16) and 0xFF) - ((rem shr 16) and 0xFF)
            sg += ((add shr 8) and 0xFF) - ((rem shr 8) and 0xFF)
            sb += (add and 0xFF) - (rem and 0xFF)
        }
    }
}

/**
 * 분리형 박스 3패스 근사 가우시안 블러(ARGB 정수 화소, 가장자리는 끝 화소 연장).
 * [sigma] 가 0 이하이면 사본을 반환하며 입력 배열은 바꾸지 않음.
 */
internal fun boxBlur3(src: IntArray, w: Int, h: Int, sigma: Float): IntArray {
    if (!(sigma > 0f) || w <= 0 || h <= 0 || src.size < w * h) return src.copyOf()
    return boxBlur3InPlace(src.copyOf(), w, h, sigma)
}

/**
 * [boxBlur3] 의 제자리 판: [src] 와 같은 크기 보조 배열 하나만 써서 결과를 담은 배열(둘 중 하나)을 반환하고 입력 내용은 파괴한다.
 * 저사양 기기의 힙 상한 안에서 큰 스냅샷을 굽는 동안 정수 배열 사본이 겹치지 않도록 한다.
 */
internal fun boxBlur3InPlace(src: IntArray, w: Int, h: Int, sigma: Float): IntArray {
    if (!(sigma > 0f) || w <= 0 || h <= 0 || src.size < w * h) return src
    var a = src
    var b = IntArray(src.size)
    for (size in boxSizes(sigma)) {
        val radius = (size - 1) / 2
        if (radius <= 0) continue
        boxPass(a, b, h, w, 1, w, radius)
        val t1 = a
        a = b
        b = t1
        boxPass(a, b, w, 1, w, h, radius)
        val t2 = a
        a = b
        b = t2
    }
    return a
}

/** 비프리멀티 ARGB 화소에 4x5 색 행렬(행 우선, 오프셋 열 0~1 정규화)을 제자리 적용. */
internal fun applyColorMatrix(pixels: IntArray, m: FloatArray) {
    for (i in pixels.indices) {
        val p = pixels[i]
        val a = (p ushr 24) / 255f
        val r = ((p shr 16) and 0xFF) / 255f
        val g = ((p shr 8) and 0xFF) / 255f
        val b = (p and 0xFF) / 255f
        pixels[i] = (channel(m, 15, r, g, b, a) shl 24) or
            (channel(m, 0, r, g, b, a) shl 16) or
            (channel(m, 5, r, g, b, a) shl 8) or
            channel(m, 10, r, g, b, a)
    }
}

private fun channel(m: FloatArray, row: Int, r: Float, g: Float, b: Float, a: Float): Int {
    val v = m[row] * r + m[row + 1] * g + m[row + 2] * b + m[row + 3] * a + m[row + 4]
    return (min(max(v, 0f), 1f) * 255f + 0.5f).toInt()
}

/** 스냅샷 화소에 색 조정(F6)을 먼저, 블러(F7)를 나중에 굽는 CPU 경로. 둘 다 무연산이면 사본. */
@OptIn(ExperimentalGlassApi::class)
internal fun bakeCpu(src: IntArray, w: Int, h: Int, adjust: Adjust?, sigma: Float): IntArray = bakeCpuInPlace(src.copyOf(), w, h, adjust, sigma)

/** [bakeCpu] 의 제자리 판: [px] 를 파괴하고 결과 배열을 반환. */
@OptIn(ExperimentalGlassApi::class)
internal fun bakeCpuInPlace(px: IntArray, w: Int, h: Int, adjust: Adjust?, sigma: Float): IntArray {
    if (adjust != null && !adjust.isNoOp) applyColorMatrix(px, adjustMatrix(adjust.brightness, adjust.contrast, adjust.saturation))
    return boxBlur3InPlace(px, w, h, sigma)
}
