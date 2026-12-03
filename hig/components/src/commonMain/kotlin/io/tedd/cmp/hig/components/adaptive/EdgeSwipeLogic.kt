package io.tedd.cmp.hig.components.adaptive

/**
 * iOS 26.5 UINavigationController 팝 실측(tools/ios-probe `uikit-popmotion`, goldens/reports/splitview.md).
 * 아래 페이지 x = -0.3 * W * (1 - 진행), 딤 = 검은색 알파 0.1 의 레이어 불투명도 (1 - 진행), 위 페이지는 손가락을 따라 0..W.
 * 정착은 ζ 1.1 / ω 25.5 스프링 적합(rms 0.0024). 커밋 임계는 UIKit 비공개라 미실측(투영 0.5 = 스펙값).
 */
object EdgeSwipeMetrics {
    const val EdgeWidth = 20f
    const val Parallax = 0.3f
    const val DimAlpha = 0.1f
    const val SettleDamping = 1.1f
    const val SettleStiffness = 650f
    const val ProjectionSec = 0.25f
    const val CommitProjected = 0.5f
}

/** 뒤로 방향 손가락 이동 [dragPx] -> 진행 0..1. */
fun edgeSwipeProgress(dragPx: Float, widthPx: Float): Float =
    if (widthPx <= 0f) 0f else (dragPx / widthPx).coerceIn(0f, 1f)

/** 진행 [progress] 에서 아래 페이지의 가로 이동(시작 방향 기준, 음수 = 시작 쪽으로 밀려 있음). */
fun underlyingOffset(progress: Float, widthPx: Float): Float = -EdgeSwipeMetrics.Parallax * widthPx * (1f - progress)

fun dimAlpha(progress: Float): Float = EdgeSwipeMetrics.DimAlpha * (1f - progress)

/** 놓은 순간 진행 [progress] 와 뒤로 방향 속도 [velocityPx](px/s)로 0.25s 뒤 위치를 투영해 절반 이상이면 pop. */
fun shouldCommitBack(progress: Float, velocityPx: Float, widthPx: Float): Boolean {
    if (widthPx <= 0f) return false
    return progress + velocityPx / widthPx * EdgeSwipeMetrics.ProjectionSec >= EdgeSwipeMetrics.CommitProjected
}

/** 시작 가장자리(LTR 왼쪽, RTL 오른쪽) [edgePx] 안에서 눌렀는가. */
fun inEdgeZone(downX: Float, widthPx: Float, edgePx: Float, rtl: Boolean): Boolean =
    if (rtl) downX >= widthPx - edgePx else downX <= edgePx

/** 화면 좌표 가로 이동 [dx] -> 뒤로 방향 이동(RTL 은 반전). */
fun backDragDelta(dx: Float, rtl: Boolean): Float = if (rtl) -dx else dx
