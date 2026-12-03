package io.tedd.cmp.hig.components.navigation

import androidx.compose.animation.core.EaseOut
import io.tedd.cmp.hig.components.foundation.lensScale
import io.tedd.cmp.hig.components.selection.segmentIndexAt
import io.tedd.cmp.hig.components.selection.segmentPosition
import io.tedd.cmp.hig.components.selection.segmentRect
import io.tedd.cmp.hig.components.selection.segmentWidths
import kotlin.math.abs
import kotlin.math.sign

/**
 * iOS 26.5 UITabBarController 실측(tools/ios-probe `uikit-tabbar`, goldens/reports/tabbar.md). 단위 pt(dp).
 * 402 폭: 플래터 290x62 (x 21), 검색 플래터 62x62 (간격 8, 오른쪽 21), 렌즈 100.7x54(플래터 안쪽 4), 항목 피치 90.667(= 272/3).
 */
object TabBarMetrics {
    const val PlatterHeight = 62f
    const val SideMargin = 21f
    const val BottomMargin = 21f
    const val SearchSize = 62f
    const val SearchGap = 8f
    const val LensInset = 4f
    const val LensHeight = 54f
    const val TrackInset = 9f
    const val LensOverhang = 10f
    const val IconSize = 24f
    const val LabelSp = 10f
    const val PressGrow = 16f
    const val PanelOffsetMax = 2f
    const val LensOvershootMax = 8f
    const val LensOvershootRange = 48f
    const val MinimizedSize = 48f
    const val MinimizedMargin = 28f

    /** iOS 26.5 실측(`tabBarMinimizeBehavior = .onScrollDown`): 최소화 시 항목 줄의 아이콘 중심(위에서 20)을 62 플래터 중심(31)으로 내리는 거리. */
    const val MinimizedIconDrop = 11f

    /** iOS 26.5 실측: 최소화 전이는 감쇠비 1 스프링, 시간상수에서 구한 각진동수 약 27 rad/s 의 제곱. */
    const val MinimizeStiffness = 730f
    const val BadgeHeight = 18.333f

    /** 최소화로 넘어가는 스크롤 누적 거리. iOS 미측정(실기 관찰 근사)이라 결정값. */
    const val MinimizeTravel = 24f
    const val RecommendedMaxTabs = 5
}

fun tabPlatterWidth(totalWidth: Float, hasSearch: Boolean): Float =
    totalWidth - 2 * TabBarMetrics.SideMargin - if (hasSearch) TabBarMetrics.SearchSize + TabBarMetrics.SearchGap else 0f

/** 항목 피치(= 트랙 폭 / 항목 수). 트랙 = 플래터 - 2x9. */
fun tabPitch(platterWidth: Float, count: Int): Float = (platterWidth - 2 * TabBarMetrics.TrackInset) / count

/** 렌즈 폭 = 피치 + 10(이웃 항목과 겹침). */
fun tabLensWidth(platterWidth: Float, count: Int): Float = tabPitch(platterWidth, count) + TabBarMetrics.LensOverhang

/** 트랙(px) 을 항목별 폭으로. 트랙 = 플래터 - 2x[trackInsetPx](px, dp 아님). 나머지는 뒤쪽 항목이 1px 씩. */
fun tabWidths(platterPx: Int, count: Int, trackInsetPx: Int): IntArray = segmentWidths(platterPx - 2 * trackInsetPx, count)

/** 렌즈 왼쪽(px): 중심 [centerPx] 기준으로 놓되 플래터 양끝 [insetPx] 안쪽으로 밀어 넣는다(폭이 넘치면 왼쪽 우선). 그 위에 끝을 넘은 손가락 쪽 겹침 [overshootPx] 를 더한다. */
fun tabLensLeft(centerPx: Float, lensWidthPx: Float, platterPx: Float, insetPx: Float, overshootPx: Float = 0f): Float =
    (centerPx - lensWidthPx / 2f).coerceAtMost(platterPx - insetPx - lensWidthPx).coerceAtLeast(insetPx) + overshootPx

/** 트랙 안 시각 좌표 [x] 아래 항목(논리 순서). 밖은 양끝 클램프, RTL 좌우 반전. */
fun tabIndexAt(x: Float, widths: IntArray, rtl: Boolean): Int = segmentIndexAt(x, widths, rtl)

/** 드래그 중 렌즈 위치(분수 인덱스). */
fun tabDragPosition(x: Float, widths: IntArray, rtl: Boolean): Float = segmentPosition(x, widths, rtl)

/** 분수 인덱스 [position] 에서 렌즈의 (왼쪽, 폭) — 플래터 좌표(논리 순서), 플래터 안으로 클램프. */
fun tabLensRect(position: Float, platterWidth: Float, count: Int): Pair<Float, Float> {
    val pitch = tabPitch(platterWidth, count)
    val width = pitch + TabBarMetrics.LensOverhang
    val p = position.coerceIn(0f, (count - 1).toFloat())
    val center = TabBarMetrics.TrackInset + pitch * (p + 0.5f)
    return (center - width / 2f) to width
}

/** 최소화 상태기계: 아래로(콘텐츠가 위로 밀리는 방향, delta > 0) 누적 -> 최소화, 위로 누적 -> 복원, 방향이 뒤집히면 누적 리셋, 맨 위면 복원. */
data class TabMinimizeState(val minimized: Boolean = false, val travel: Float = 0f) {
    fun onScroll(delta: Float, atTop: Boolean): TabMinimizeState {
        if (atTop) return TabMinimizeState()
        if (delta == 0f) return this
        val t = if (travel != 0f && (travel > 0f) != (delta > 0f)) delta else travel + delta
        return when {
            t >= TabBarMetrics.MinimizeTravel -> TabMinimizeState(true, 0f)
            t <= -TabBarMetrics.MinimizeTravel -> TabMinimizeState(false, 0f)
            else -> copy(travel = t)
        }
    }

    fun expand(): TabMinimizeState = TabMinimizeState()
}

/** 스크롤 오프셋 변화(dp). 주 스크롤러가 바뀐([sameSource] false) 첫 변화는 스크롤이 아니라 탭 전환의 오프셋 점프라 0. */
fun tabScrollDelta(offsetPx: Int, prevPx: Int, sameSource: Boolean, density: Float): Float =
    if (sameSource) (offsetPx - prevPx) / density else 0f

fun tabBarLerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

/** 플래터가 화면 아래에서 21 위에 오도록 하단 인셋이 모자라면 바 높이에 더하는 값. */
fun tabBarBottomExtra(insetBottom: Float): Float = (TabBarMetrics.BottomMargin - insetBottom).coerceAtLeast(0f)

/** 인셋이 21 보다 크면 그만큼 아래로 내려 플래터를 화면 아래 21 에 둔다(iPhone 34 -> 13 하강). */
fun tabBarDropBelowInset(insetBottom: Float): Float = (insetBottom - TabBarMetrics.BottomMargin).coerceAtLeast(0f)

fun tabCountExceedsGuideline(count: Int): Boolean = count > TabBarMetrics.RecommendedMaxTabs

/**
 * 끌기 누적 이동 [o](px)에서 바·사본·칩이 함께 밀리는 표시 오프셋(px). 비율 `f = o / 전체 폭` 을 -1~1 로 자르고
 * `2dp · sign(f) · EaseOut(|f|)` 로 줄임(F16-2, iOS 실측 범위 안 1 이하·화면 끝 약 2). 가장자리에 닿을수록 저항 증가. 부호는 화면 좌표 그대로라 RTL 도 동일.
 */
fun tabPanelOffset(o: Float, widthPx: Float, density: Float): Float {
    if (widthPx <= 0f) return 0f
    val f = (o / widthPx).coerceIn(-1f, 1f)
    return TabBarMetrics.PanelOffsetMax * density * sign(f) * EaseOut.transform(abs(f))
}

/** 플래터 균일 배율(F17 탭 바): 눌림 진행도 [l] 에서 폭 [widthPx] 이 [TabBarMetrics.PressGrow] 만큼 커지는 배율. 정지(0)에서 1. */
fun tabPlatterScale(l: Float, widthPx: Float, density: Float): Float =
    lensScale(l.coerceIn(0f, 1f), widthPx, widthPx + TabBarMetrics.PressGrow * density)

/** 칩(렌즈) 층의 변환. 플래터 배율 공간에 놓인 칩이 눌림 성장까지 합친 자기 중심 기준 배율과 이동. */
class TabChipLayer(val scaleX: Float, val scaleY: Float, val translationX: Float)

/**
 * 칩 층 변환(F17 탭 바): 칩을 플래터와 같은 균일 배율 [platterScale] 의 공간(중심 [platterCenterX] 기준)에 두고 그 위에 [growPx] 만큼 키운다.
 * 칩 중심은 플래터 배율을 따라 `(s - 1) * (칩 중심 - 플래터 중심)` 이동하고, 칩 크기는 `s * 칩 + growPx` 가 된다. 세로는 칩과 플래터 중심이 같아 이동이 없다.
 */
fun tabChipLayer(platterScale: Float, chipW: Float, chipH: Float, growPx: Float, chipCenterX: Float, platterCenterX: Float): TabChipLayer {
    if (chipW <= 0f || chipH <= 0f) return TabChipLayer(1f, 1f, 0f)
    return TabChipLayer(
        (platterScale * chipW + growPx) / chipW,
        (platterScale * chipH + growPx) / chipH,
        (platterScale - 1f) * (chipCenterX - platterCenterX),
    )
}

/** 분수 인덱스 [position] 의 칩 왼쪽(px, 플래터 안 시각 좌표). 배치와 칩 층 변환이 같은 값을 쓴다. */
internal fun tabChipLeft(
    position: Float, widths: IntArray, trackInsetPx: Int, rtl: Boolean, platterPx: Float, lensWidthPx: Float, insetPx: Float, overshootPx: Float = 0f,
): Float {
    val rect = segmentRect(position, widths)
    val cx = trackInsetPx + rect.left + rect.width / 2f
    val visual = if (rtl) platterPx - cx else cx
    return tabLensLeft(visual, lensWidthPx, platterPx, insetPx, overshootPx)
}

/**
 * 손가락 시각 좌표 [x](트랙 안, px)가 첫·마지막 항목 중심 범위를 벗어난 거리(부호 있음, 화면 좌표: 왼쪽 밖 음수·오른쪽 밖 양수). 범위 안이면 0.
 * 렌즈는 항목 중심까지만 따라가므로 이 값이 끝 너머 겹침의 입력이 된다.
 */
fun tabLensExcess(x: Float, widths: IntArray, rtl: Boolean): Float {
    if (widths.isEmpty()) return 0f
    val lo = (if (rtl) widths.last() else widths.first()) / 2f
    val hi = widths.sum() - (if (rtl) widths.first() else widths.last()) / 2f
    return if (x < lo) x - lo else if (x > hi) x - hi else 0f
}

/** 손가락이 끝을 [excessPx] 만큼 넘었을 때 렌즈만 더 밀리는 거리(px): `8dp · sign · EaseOut(|excess| / 48dp)` 로 6~9 범위에서 포화. */
fun tabLensOvershoot(excessPx: Float, density: Float): Float {
    val f = (abs(excessPx) / (TabBarMetrics.LensOvershootRange * density)).coerceIn(0f, 1f)
    return TabBarMetrics.LensOvershootMax * density * sign(excessPx) * EaseOut.transform(f)
}
