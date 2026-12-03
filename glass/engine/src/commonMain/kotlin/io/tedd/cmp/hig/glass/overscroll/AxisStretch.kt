package io.tedd.cmp.hig.glass.overscroll

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 한 축 스트레치 상태: 부호 side(+1 시작, -1 끝) 와 크기 distance(0..1, 컨테이너 대비), 속도 velocity(px/s).
 * EdgeEffect(스트레치 모드) 의 onPull·onRelease·onAbsorb·updateSpring 을 크기 공간에서 이식.
 */
internal class AxisStretch {
    var side = 1
        private set
    var distance = 0f
        private set
    var velocity = 0f
        private set
    var extent = 0f
    private var pulling = false
    private var receding = false

    val isStretched get() = distance != 0f
    val isActive get() = distance != 0f || receding

    fun pull(sideSign: Int, deltaPx: Float) {
        if (extent <= 0f) return
        if (distance == 0f) side = sideSign
        if (side != sideSign) return
        distance = min(1f, distance + deltaPx / extent)
        velocity = 0f
        pulling = distance != 0f
        receding = false
    }

    /** 진행 중인 스트레치를 현재 값에서 붙잡음. */
    fun catchStretch() {
        if (distance == 0f) return
        pulling = true
        receding = false
        velocity = 0f
    }

    /** 반대 방향 델타로 완화, 소비한 델타(px, 입력과 같은 부호) 반환. */
    fun relax(deltaPx: Float): Float {
        if (extent <= 0f || distance == 0f || sign(deltaPx).toInt() != -side) return 0f
        val amount = min(distance, abs(deltaPx) / extent)
        distance -= amount
        velocity = 0f
        pulling = distance != 0f
        receding = false
        return -side * amount * extent
    }

    fun release() {
        if (!pulling) return
        pulling = false
        receding = true
        velocity = 0f
    }

    fun finish() {
        distance = 0f
        velocity = 0f
        pulling = false
        receding = false
    }

    /** velocityPx 는 크기 공간 속도, 음수면 완화 방향. */
    fun absorb(sideSign: Int, velocityPx: Float) {
        if (distance == 0f) side = sideSign
        if (side != sideSign) return
        pulling = false
        receding = true
        velocity = velocityPx * StretchMath.OnAbsorbVelocityAdjustment
    }

    fun step(dtSeconds: Float) {
        if (!receding || dtSeconds < MinStep) return
        advance(dtSeconds)
        if (distance == 0f && velocity == 0f) receding = false
    }

    private fun advance(dt: Float) {
        val height = extent
        if (abs(velocity) <= StretchMath.LinearVelocityTakeOver &&
            abs(distance * height) < StretchMath.LinearDistanceTakeOver &&
            sign(velocity) == -sign(distance)
        ) {
            velocity = sign(velocity) * StretchMath.LinearVelocityTakeOver
            val target = distance + velocity * dt / height
            if (sign(target) != sign(distance)) {
                distance = 0f
                velocity = 0f
            } else {
                distance = target
            }
            return
        }
        val w = StretchMath.NaturalFrequency
        val z = StretchMath.DampingRatio
        val damped = w * sqrt(1 - z * z)
        val cosCoeff = (distance * height).toDouble()
        val sinCoeff = (1 / damped) * (z * w * distance * height + velocity)
        val decay = exp(-z * w * dt)
        val d = decay * (cosCoeff * cos(damped * dt) + sinCoeff * sin(damped * dt))
        val v = d * -w * z + decay * (-damped * cosCoeff * sin(damped * dt) + damped * sinCoeff * cos(damped * dt))
        distance = (d / height).toFloat()
        velocity = v.toFloat()
        if (distance > 1f) {
            distance = 1f
            velocity = 0f
        }
        val displacement = distance * height
        if (displacement < 0 || (abs(velocity) < StretchMath.VelocityThreshold && displacement < StretchMath.ValueThreshold)) {
            distance = 0f
            velocity = 0f
        }
    }

    private companion object {
        const val MinStep = 0.001f
    }
}
