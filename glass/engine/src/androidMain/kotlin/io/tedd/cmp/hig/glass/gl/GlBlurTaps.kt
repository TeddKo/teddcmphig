package io.tedd.cmp.hig.glass.gl

import kotlin.math.ceil
import kotlin.math.exp

/** 블러 한 방향 한쪽의 선형 표집 최대 개수. 반경 상한 48 표본을 둘씩 묶은 값. */
internal const val MaxBlurTaps = 24

/**
 * 가우시안 한 방향의 선형 표집 표. 이웃한 정수 표본 둘(가중 a·b)을 가중 a+b, 위치 (i·a+(i+1)·b)/(a+b) 의 이중선형 읽기 한 번으로 묶어
 * 읽기 수를 절반으로 줄인다. 합이 1 이 되게 정규화한 값이라 셰이더는 나누지 않는다.
 * [table] 은 (오프셋 표본 수, 가중) 쌍이 [count] 개이고 [center] 는 가운데 표본의 가중.
 */
internal class BlurTaps {
    val table = FloatArray(MaxBlurTaps * 2)
    var count = 0
        private set
    var center = 1f
        private set
    private val w = DoubleArray(2 * MaxBlurTaps + 2)

    fun fill(sigma: Float, maxRadius: Float) {
        val radius = minOf(ceil(3f * sigma), maxRadius).toInt()
        val inv = 1.0 / (2.0 * sigma * sigma)
        var sum = 1.0
        for (i in 1..radius) {
            w[i] = exp(-i.toDouble() * i * inv)
            sum += 2.0 * w[i]
        }
        count = 0
        var i = 1
        while (i <= radius) {
            val a = w[i]
            val b = if (i + 1 <= radius) w[i + 1] else 0.0
            table[count * 2] = (if (b > 0.0) (i * a + (i + 1) * b) / (a + b) else i.toDouble()).toFloat()
            table[count * 2 + 1] = ((a + b) / sum).toFloat()
            count++
            i += 2
        }
        center = (1.0 / sum).toFloat()
    }
}
