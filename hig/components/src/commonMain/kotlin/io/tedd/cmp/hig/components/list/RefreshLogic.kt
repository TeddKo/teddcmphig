package io.tedd.cmp.hig.components.list

import androidx.compose.animation.core.CubicBezierEasing
import io.tedd.cmp.hig.components.status.ACTIVITY_SPOKES
import kotlin.math.exp

/**
 * iOS 26.5 `UIRefreshControl`(UITableView, iPhone 17 Pro, 높이 874) 실측(goldens/reports/refresh.md).
 * 거리 단위는 dp(pt). 화면 높이에 따른 변화는 [refreshDimension] 한 값으로만 반영한다.
 */

/** 손가락 이동이 이 값까지는 콘텐츠가 1:1 로 따라온다(= 컨트롤 높이). */
internal const val REFRESH_FREE_PULL = 60f

/** 새로고침 중 콘텐츠가 머무는 당김 거리(컨트롤 높이). */
internal const val REFRESH_HOLD = 60f

/** 임계를 넘으면 [refreshDimension] 의 이 비율에서 새로고침이 시작된다(실측 173.3 / 866). */
internal const val REFRESH_TRIGGER_FRACTION = 0.2f

/** 스포크가 나타나기 시작하는 당김 거리. */
internal const val REFRESH_REVEAL_START = 6f

/** 스크롤 뷰 고무줄 상수. */
internal const val REFRESH_RUBBER_COEFFICIENT = 0.55f

/** 콘텐츠 상단에서 스피너 중심까지의 거리(컨트롤 높이 60 의 절반). 당김 거리와 무관하게 고정. */
internal const val REFRESH_SPINNER_CENTER = 30f

/** 새로고침 스피너 한 칸(45도) 회전 간격(ms). 8칸 = 1초 1회전, 이산 스텝. */
internal const val REFRESH_SPIN_STEP_MS = 125

/** 새로고침이 시작된 뒤 스포크당 알파 기울기가 임계감쇠로 [REFRESH_TAIL_SLOPE] 까지 자라는 각진동수(rad/s, 실측 2.7). */
internal const val REFRESH_TAIL_OMEGA = 2.7f

/** 새로고침 스피너의 정착 스포크당 알파 기울기(CAReplicatorLayer instanceAlphaOffset 0.08). */
internal const val REFRESH_TAIL_SLOPE = 0.08f

/** 정착 알파 = 1 - (머리 보정 5.5 + 머리까지 거리) * 기울기: 머리 0.56, 꼬리 0. */
private const val REFRESH_TAIL_HEAD_BIAS = 5.5f

/** 스피너 형상(실측): 안쪽·바깥 반지름, 두께. */
internal const val REFRESH_SPOKE_INNER = 5f
internal const val REFRESH_SPOKE_OUTER = 15f
internal const val REFRESH_SPOKE_THICKNESS = 3.667f

/** 완전히 나타난 스포크의 알파(색은 secondaryLabel 기준 불투명 색). */
internal const val REFRESH_SPOKE_ALPHA = 0.75f

private val RevealEasing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

/** 고무줄·임계의 기준 길이. 실측 866 = 화면 높이 874 - 8. */
internal fun refreshDimension(viewportDp: Float): Float = (viewportDp - 8f).coerceAtLeast(REFRESH_FREE_PULL)

/** 새로고침 시작 당김 거리. 컨트롤 높이보다 짧아지지 않게 한다. */
internal fun refreshTrigger(dimension: Float): Float = maxOf(dimension * REFRESH_TRIGGER_FRACTION, REFRESH_HOLD)

/** 스포크 나타남 진행도 0..1(실측: 당김 6 에서 시작, 임계 폭만큼 선형). */
internal fun refreshProgress(pull: Float, dimension: Float): Float =
    ((pull - REFRESH_REVEAL_START) / (dimension * REFRESH_TRIGGER_FRACTION)).coerceIn(0f, 1f)

/** 손가락 이동량 [finger] -> 콘텐츠 당김 거리. 처음 [REFRESH_FREE_PULL] 은 1:1, 그 뒤는 고무줄(상한 [dimension]). */
internal fun refreshPullFromFinger(finger: Float, dimension: Float): Float {
    if (finger <= 0f) return 0f
    if (finger <= REFRESH_FREE_PULL) return finger
    val over = finger - REFRESH_FREE_PULL
    return REFRESH_FREE_PULL + (1f - 1f / (over * REFRESH_RUBBER_COEFFICIENT / dimension + 1f)) * dimension
}

/** [refreshPullFromFinger] 의 역함수. 이미 당겨진 상태에서 손가락 이동을 이어 붙일 때 쓴다. */
internal fun refreshFingerFromPull(pull: Float, dimension: Float): Float {
    if (pull <= 0f) return 0f
    if (pull <= REFRESH_FREE_PULL) return pull
    val y = (pull - REFRESH_FREE_PULL).coerceAtMost(dimension * 0.999f)
    return REFRESH_FREE_PULL + y / (1f - y / dimension) / REFRESH_RUBBER_COEFFICIENT
}

/** 새로고침을 시작하는 순간: 임계를 아래에서 위로 넘을 때만. */
internal fun refreshCrossedTrigger(prev: Float, cur: Float, trigger: Float): Boolean = prev < trigger && cur >= trigger

/** 손을 뗀 뒤 정착 목표: 새로고침 중이면 [REFRESH_HOLD], 아니면 0. */
internal fun refreshSettleTarget(refreshing: Boolean): Float = if (refreshing) REFRESH_HOLD else 0f

/**
 * 당기는 동안(새로고침 전) 스포크 [index](12시 기준 시계 방향 0..7)의 알파 비율 0..1.
 * 실측: 계층 알파 e = 이징(진행도), 스포크 i 는 e * max(0, 1 - i * (1 - e)) (CAReplicatorLayer instanceAlphaOffset = e - 1).
 */
internal fun refreshPullSpokeAlpha(index: Int, progress: Float): Float {
    val e = RevealEasing.transform(progress.coerceIn(0f, 1f))
    return e * maxOf(0f, 1f - index * (1f - e))
}

/**
 * 새로고침 중 스포크 [index] 의 알파 비율. [step] 칸만큼 시계 방향으로 회전한 패턴(머리 = 인스턴스 7).
 * 실측: 인스턴스 j 알파 = 1 - (5.5 + 7 - j) * 기울기, 기울기는 새로고침 시작([elapsedMs])부터 임계감쇠(ω 2.7)로 0 -> 0.08.
 */
internal fun refreshSpinSpokeAlpha(index: Int, step: Int, elapsedMs: Int): Float {
    val x = REFRESH_TAIL_OMEGA * elapsedMs.coerceAtLeast(0) / 1000f
    val slope = REFRESH_TAIL_SLOPE * (1f - (1f + x) * exp(-x))
    val instance = ((index - step) % ACTIVITY_SPOKES + ACTIVITY_SPOKES) % ACTIVITY_SPOKES
    return (1f - (REFRESH_TAIL_HEAD_BIAS + ACTIVITY_SPOKES - 1 - instance) * slope).coerceIn(0f, 1f)
}

/** 경과 시간으로 본 회전 칸(0..7). */
internal fun refreshSpinStep(elapsedMs: Int): Int = (elapsedMs / REFRESH_SPIN_STEP_MS).mod(ACTIVITY_SPOKES)
