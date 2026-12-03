package io.tedd.cmp.hig.components.presentation

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/** 시트가 멈추는 높이(UISheetPresentationController.Detent). */
@Immutable
sealed interface SheetDetent {
    /** 화면의 52.5%(iPhone 17 Pro 실측 459/874). */
    data object Medium : SheetDetent

    /** 상단 인셋 아래 전체 높이. */
    data object Large : SheetDetent

    /** 컨테이너 높이의 [f] 배. */
    data class Fraction(val f: Float) : SheetDetent

    /** 고정 높이 [h]. */
    data class Height(val h: Dp) : SheetDetent
}

/** 시트 높이 계산·스냅·중첩 스크롤 인계 규칙. 모든 길이는 px, 속도는 px/초. */
/**
 * 시트 드래그가 지나는 (위·아래 반경) 양자화 쌍을 모두 지나는 floating(0..1) 표본.
 * 두 반경이 [step] 단위 경계를 넘는 지점을 모두 끊고 구간 중앙을 표본으로 삼는다. 반경은 floating 에 선형.
 */
internal fun sheetPrewarmFloatings(topFrom: Float, topTo: Float, bottomFrom: Float, bottomTo: Float, step: Float): List<Float> {
    val cuts = mutableListOf(0f, 1f)
    fun addCuts(from: Float, to: Float) {
        if (from == to) return
        val lo = minOf(from, to)
        val hi = maxOf(from, to)
        var k = kotlin.math.floor(lo / step - 0.5f).toInt()
        while (true) {
            val boundary = (k + 0.5f) * step
            if (boundary >= hi) break
            if (boundary > lo) cuts += (boundary - from) / (to - from)
            k++
        }
    }
    addCuts(topFrom, topTo)
    addCuts(bottomFrom, bottomTo)
    val sorted = cuts.distinct().sorted()
    return sorted.zipWithNext { a, b -> (a + b) / 2f }
}

internal object SheetMath {
    const val MediumFraction = 0.525f

    /** 속도 투영 시간: 놓은 뒤 이만큼 더 간다고 보고 가까운 detent 선택(초기값, UIKit 모션은 미측정). */
    const val ProjectionSeconds = 0.25f

    const val HIDE = -1

    /** detent 의 가시 높이(px). Large 로 상한. */
    fun resolve(d: SheetDetent, container: Float, topInset: Float, density: Float): Float {
        val large = (container - topInset).coerceAtLeast(0f)
        val h = when (d) {
            SheetDetent.Medium -> MediumFraction * container
            SheetDetent.Large -> large
            is SheetDetent.Fraction -> d.f * container
            is SheetDetent.Height -> d.h.value * density
        }
        return h.coerceIn(0f, large)
    }

    /** 오름차순·중복 제거된 높이 목록. */
    fun heights(detents: List<SheetDetent>, container: Float, topInset: Float, density: Float): List<Float> =
        detents.map { resolve(it, container, topInset, density) }.distinct().sorted()

    /**
     * 손을 뗄 때 목표: [heights] 인덱스 또는 [HIDE]. [velocityUp] 은 위로 +.
     * 투영 높이에 가장 가까운 후보(해제 가능하면 0 포함, 즉 가장 낮은 detent 의 절반 아래는 해제).
     */
    fun settle(height: Float, velocityUp: Float, heights: List<Float>, dismissible: Boolean): Int {
        val projected = height + velocityUp * ProjectionSeconds
        var best = if (dismissible) HIDE else 0
        var bestDist = if (dismissible) abs(projected) else abs(projected - heights[0])
        for (i in heights.indices) {
            val d = abs(projected - heights[i])
            if (d < bestDist) { best = i; bestDist = d }
        }
        return best
    }

    /** UIScrollView 식 고무줄: 초과량 [x] 를 한계 [dim] 안으로 감쇠. */
    fun rubber(x: Float, dim: Float): Float = if (x <= 0f) 0f else (1f - 1f / (x * 0.55f / dim + 1f)) * dim

    /** 드래그 중 시트 높이: 범위 안은 손가락 1:1, 최대 위/(해제 불가면) 최소 아래는 고무줄. */
    fun dragHeight(raw: Float, heights: List<Float>, dismissible: Boolean, dim: Float): Float {
        val hi = heights.last()
        val lo = heights.first()
        return when {
            raw > hi -> hi + rubber(raw - hi, dim)
            raw < lo && !dismissible -> lo - rubber(lo - raw, dim)
            else -> raw.coerceAtLeast(0f)
        }
    }

    /** 스크림 불투명도(iOS 실측: medium 과 large 모두 라이트 20% / 다크 48%). 등장 중([lowest] 미만)은 비례. */
    fun scrim(height: Float, lowest: Float, dark: Boolean): Float {
        val base = if (dark) 0.48f else 0.20f
        return base * (if (lowest <= 0f) 1f else (height / lowest).coerceIn(0f, 1f))
    }

    /** 가장 낮은 detent(0) -> 가장 높은 detent(1) 진행도. detent 가 하나면 1. */
    fun expansion(height: Float, heights: List<Float>): Float {
        val lo = heights.first()
        val hi = heights.last()
        return if (hi <= lo) 1f else ((height - lo) / (hi - lo)).coerceIn(0f, 1f)
    }

    /** 좌우·하단 인셋으로 떠 있는 정도: Large 에서 0, 그보다 낮으면 1 쪽. 최저 detent 가 Large 면 항상 0. */
    fun floatingness(height: Float, heights: List<Float>, large: Float): Float {
        val lo = heights.first()
        return if (lo >= large) 0f else ((large - height) / (large - lo)).coerceIn(0f, 1f)
    }

    /** 내부 스크롤러가 움직이기 전에 시트가 소비할 dy(손가락 아래 +). 위로 끌면 Large 까지 시트가 먼저 커진다. */
    fun nestedPre(dy: Float, height: Float, maxHeight: Float): Float =
        if (dy < 0f && height < maxHeight) max(dy, -(maxHeight - height)) else 0f

    /** 내부 스크롤러가 남긴 dy 중 시트가 소비할 양: 아래로 끌린 잔여를 [floor] 까지 시트가 받는다. */
    fun nestedPost(dyLeft: Float, height: Float, floor: Float): Float =
        if (dyLeft > 0f) min(dyLeft, max(0f, height - floor)) else 0f

    /** 키보드가 뜨면 가장 큰 detent([last] 인덱스)로, 아니면 현재 유지. */
    fun imeTarget(imeVisible: Boolean, current: Int, last: Int): Int = if (imeVisible) last else current

    /** 키보드가 닫힐 때 자동 확장했다면 직전 detent 인덱스로 복귀. */
    fun imeRestore(imeWasExpanded: Boolean, previous: Int): Int? = if (imeWasExpanded) previous else null
}

/** 콘텐츠가 비울 하단 높이(px): 시스템 인셋에서 떠 있는 만큼([floating] 0..1)의 하단 여백을 뺀 값, 0 미만 없음. */
internal fun sheetContentBottomInset(insetPx: Float, bottomGapPx: Float, floating: Float): Float =
    (insetPx - bottomGapPx * floating).coerceAtLeast(0f)
