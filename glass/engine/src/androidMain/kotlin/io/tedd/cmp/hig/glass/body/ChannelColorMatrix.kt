package io.tedd.cmp.hig.glass.body

import io.tedd.cmp.hig.glass.math.dispersionTapWeights

private val AlphaConstant = 255f

/** 표본 가중치(R·G·B)로 채널을 스케일하고 알파를 상수 1 로 만드는 4x5 행렬. 오프셋은 안드로이드 규약(0~255). */
internal fun channelColorMatrix(channel: BandChannel): FloatArray {
    val m = FloatArray(20)
    if (channel.tap < 0) {
        m[0] = 1f
        m[6] = 1f
        m[12] = 1f
        m[18] = 1f
        return m
    }
    val w = dispersionTapWeights()[channel.tap]
    m[0] = w[0]
    m[6] = w[1]
    m[12] = w[2]
    m[19] = AlphaConstant
    return m
}

/** 정규화 오프셋(0~1) 4x5 색 행렬을 안드로이드 `ColorMatrix` 규약(오프셋 ×255)으로 환산한 사본. */
internal fun androidColorMatrix(normalized: FloatArray): FloatArray {
    val out = normalized.copyOf()
    for (row in 0 until 4) out[row * 5 + 4] *= 255f
    return out
}
