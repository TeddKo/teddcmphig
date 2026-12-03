package io.tedd.cmp.hig.components.picker

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/** 휠 위치(행 단위 실수)·스냅·원통 투영 계산. 값은 iOS 26.5 UIPickerView 실측(행 32pt, 원통 반경 88pt). */
internal object WheelMath {
    const val RowHeightDp = 32f
    const val BandHeightDp = 34f
    const val BandInsetDp = 9f
    const val RadiusDp = 88f

    /** 감속 비율 0.99/ms 에 해당하는 지수 감속률(1/초): 이동 거리 = 속도 / 감속률. */
    const val DecayRate = 10.05f

    class Projection(val offsetDp: Float, val scaleY: Float, val visible: Boolean)

    /** 중심에서 [d] 행 떨어진 행의 원통 투영: y = R·sinθ, 세로 비율 cosθ, θ = d·행높이/R. */
    fun project(d: Float): Projection {
        val theta = d * RowHeightDp / RadiusDp
        if (abs(theta) >= PI.toFloat() / 2) return Projection(0f, 0f, false)
        return Projection(RadiusDp * sin(theta), cos(theta), true)
    }

    fun wrap(i: Int, n: Int): Int = ((i % n) + n) % n

    fun indexAt(position: Float, n: Int, cyclic: Boolean): Int {
        if (n <= 0) return 0
        val r = position.roundToInt()
        return if (cyclic) wrap(r, n) else r.coerceIn(0, n - 1)
    }

    fun clampPosition(position: Float, n: Int, cyclic: Boolean): Float =
        if (cyclic || n <= 0) position else position.coerceIn(0f, (n - 1).toFloat())

    /** 감속 투영 도착점을 가장 가까운 행으로 반올림. 비순환은 범위로 클램프. [velocityRows] 단위: 행/초. */
    fun snapTarget(position: Float, velocityRows: Float, n: Int, cyclic: Boolean): Int {
        val r = (position + velocityRows / DecayRate).roundToInt()
        return if (cyclic || n <= 0) r else r.coerceIn(0, n - 1)
    }

    /** 순환 휠에서 [from] -> [to] 로 가는 가장 짧은 부호 있는 행 수. */
    fun cyclicDelta(from: Int, to: Int, n: Int): Int {
        val d = wrap(to - from, n)
        return if (d > n / 2) d - n else d
    }
}
