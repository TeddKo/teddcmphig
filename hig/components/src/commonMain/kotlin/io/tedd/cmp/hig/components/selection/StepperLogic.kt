package io.tedd.cmp.hig.components.selection

import kotlin.math.roundToInt

/** 길게 누름 자동 반복 시작 지연(ms). 간격은 [stepperRepeatIntervalMs]. */
internal const val STEPPER_REPEAT_DELAY_MS = 500L

/** 자동 반복 [repeatIndex] 번째 간격(ms). 초기값: 처음 5회 200, 이후 10회 100, 그 뒤 50(UIStepper 모션은 미측정). */
internal fun stepperRepeatIntervalMs(repeatIndex: Int): Long = when {
    repeatIndex < 5 -> 200L
    repeatIndex < 15 -> 100L
    else -> 50L
}

internal fun stepperCanStep(value: Int, range: IntRange, direction: Int): Boolean =
    if (direction > 0) value < range.last else value > range.first

internal fun stepperNext(value: Int, range: IntRange, step: Int, direction: Int): Int =
    (value + direction * step).coerceIn(range.first, range.last)

/** [range] 시작에서 [step] 격자 위 가장 가까운 값. 끝값이 격자에 안 맞으면 끝값을 넘지 않는다. */
internal fun stepperSnap(target: Float, range: IntRange, step: Int): Int {
    val n = ((target - range.first) / step).roundToInt()
    return (range.first + n * step).coerceIn(range.first, range.last)
}
