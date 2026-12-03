package io.tedd.cmp.hig.components.status

import io.tedd.cmp.hig.tokens.motion.HigDurations

internal const val INDETERMINATE_SEGMENT = 0.35f
internal const val ACTIVITY_SPOKES = 8
private const val ACTIVITY_HEAD_ALPHA = 0.87f
private const val ACTIVITY_FLOOR_ALPHA = 0.28f
private const val ACTIVITY_TAIL_STEP = 0.1475f

/** NaN 포함 [0, 1] 클램프. */
internal fun clampProgress(p: Float): Float = if (p.isNaN()) 0f else p.coerceIn(0f, 1f)

/** [count] 가 [max] 를 넘으면 `max+`, 0 이하면 배지 없음(null). */
internal fun badgeLabel(count: Int, max: Int = 99): String? = when {
    count <= 0 -> null
    count > max -> "$max+"
    else -> count.toString()
}

/**
 * 활동 표시기 스포크 알파. [head] 가 가장 진하고 반시계 방향 꼬리로 감쇠(iOS 26.5 실측: 5단계, 8 스포크).
 * 스포크 번호는 12시 기준 시계 방향 0..7.
 */
internal fun spokeAlpha(spoke: Int, head: Int): Float {
    val d = ((head - spoke) % ACTIVITY_SPOKES + ACTIVITY_SPOKES) % ACTIVITY_SPOKES
    return maxOf(ACTIVITY_FLOOR_ALPHA, ACTIVITY_HEAD_ALPHA - d * ACTIVITY_TAIL_STEP)
}

/** 회전 1주기 진행도 [t] (0..1) 를 16 프레임 이산 단계로. */
internal fun activityStep(t: Float): Int =
    (t * HigDurations.ActivityIndicatorFrames).toInt().mod(HigDurations.ActivityIndicatorFrames)

/** 한 프레임당 회전각: 8 스포크 패턴을 반 스포크(22.5도)씩. */
internal fun activityStepDegrees(step: Int): Float =
    (step % HigDurations.ActivityIndicatorFrames) * (360f / HigDurations.ActivityIndicatorFrames)

/** 미정 선형 막대: 길이 [INDETERMINATE_SEGMENT] 짧은 막대가 왕복. [t] 는 왕복 1주기 진행도(0..1). 반환 = (시작, 끝) 비율. */
internal fun indeterminateSegment(t: Float): Pair<Float, Float> {
    val tri = 1f - kotlin.math.abs(2f * (t - t.toInt()) - 1f)
    val start = tri * (1f - INDETERMINATE_SEGMENT)
    return start to start + INDETERMINATE_SEGMENT
}
