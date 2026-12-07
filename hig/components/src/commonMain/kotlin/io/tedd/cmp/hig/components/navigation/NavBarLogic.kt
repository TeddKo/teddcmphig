package io.tedd.cmp.hig.components.navigation

import io.tedd.cmp.hig.tokens.motion.HigDurations

/**
 * iOS 26.5 UINavigationController 큰 제목 실측(tools/ios-probe `uikit-navbar`, goldens/reports/navbar.md).
 * 단위 pt(dp). 상태 바 인셋 62 위에 [ContentHeight] 54 + 큰 제목 영역 [LargeAreaHeight] 52 = 총 168.
 */
object NavBarMetrics {
    const val ContentHeight = 54f
    const val LargeAreaHeight = 52f
    const val ButtonSize = 44f
    const val SideMargin = 16f
    const val LargeTitleTop = 13.7f

    /** 오프셋이 큰 제목 영역 높이에 도달하면 큰 제목 -> inline 제목으로 교차(실측 48 이하는 큰 제목, 52 이상은 inline). */
    const val CollapseThreshold = LargeAreaHeight

    /** 큰 제목 확대 상한(스펙 1.0 -> ~1.1; 프로그램 오프셋 실측은 1.0 이라 제스처 값은 미확정). */
    const val BounceMaxScale = 1.1f

    /** 고무줄 한계 거리와 확대가 상한에 이르는 당김 거리. */
    const val PullDimension = 300f
    const val BounceFullPull = 100f
    const val RubberCoefficient = 0.55f

    /** iPhone Duo 세로 바: 한쪽 가로 인셋이 이 값 이상이면 상태 바와 공유하는 세로 띠(84dp)로 본다. */
    const val VerticalBarMinInset = 80f

    /** 세로 띠에서 첫 버튼의 창 상단 기준 위치(실측 Settings 뒤로 버튼)와 버튼 사이 간격. */
    const val VerticalBarTop = 124f

    /** 접힌(외부) 화면은 상태 표시 블록이 세로 띠 152dp 까지 내려와 첫 버튼이 174dp(실측 Settings 뒤로 버튼)에 놓인다. */
    const val VerticalBarTopOuter = 174f

    /** 창 짧은 변이 이 값 미만이면 접힌 외부 화면(실측 466x678 대 내부 669x951)으로 본다. */
    const val OuterDisplayMaxShortSide = 600f
    const val VerticalBarSpacing = 8f
}

/** 세로 바가 놓이는 가로 가장자리(레이아웃 방향이 아닌 하드웨어 기준 좌/우). */
internal enum class VerticalBarEdge { Left, Right }

/** 한쪽 인셋만 [NavBarMetrics.VerticalBarMinInset] 이상이고 반대쪽이 0 일 때만 그쪽 가장자리. 일반 가로 모드(양쪽 인셋)는 null. */
internal fun verticalBarEdge(leftDp: Float, rightDp: Float): VerticalBarEdge? = when {
    rightDp >= NavBarMetrics.VerticalBarMinInset && leftDp == 0f -> VerticalBarEdge.Right
    leftDp >= NavBarMetrics.VerticalBarMinInset && rightDp == 0f -> VerticalBarEdge.Left
    else -> null
}

/** 창 크기 [widthDp] x [heightDp] 에 맞는 세로 띠 첫 버튼의 창 상단 기준 위치. */
internal fun verticalBarTop(widthDp: Float, heightDp: Float): Float =
    if (minOf(widthDp, heightDp) < NavBarMetrics.OuterDisplayMaxShortSide) NavBarMetrics.VerticalBarTopOuter else NavBarMetrics.VerticalBarTop

/** 스크롤 오프셋 [offsetPx] 대비 접힘 진행 0..1(선형, 영역 높이 [largeAreaPx] 기준). */
fun collapseProgress(offsetPx: Float, largeAreaPx: Float): Float =
    if (largeAreaPx <= 0f) 0f else (offsetPx / largeAreaPx).coerceIn(0f, 1f)

/** iOS 는 오프셋이 임계에 닿는 순간 한 번 전환한다(스크롤에 비례한 알파가 아님). */
fun isTitleCollapsed(offsetPx: Float, thresholdPx: Float): Boolean = offsetPx >= thresholdPx

/** 전환 0.2s ease-in-out(0.42, 0, 0.58, 1) 의 진행 [t] 0..1 -> 알파 0..1. */
fun titleCrossfade(t: Float): Float = HigDurations.EaseInOutEasing.transform(t.coerceIn(0f, 1f))

/** 교차 진행 [p](0 = 큰 제목, 1 = inline) 에서의 inline 제목 알파. */
fun inlineTitleAlpha(p: Float): Float = titleCrossfade(p)

fun largeTitleAlpha(p: Float): Float = 1f - titleCrossfade(p)

/** UIScrollView 고무줄: 손가락 이동 [x] -> 화면 이동. */
fun rubberBand(x: Float, d: Float = NavBarMetrics.PullDimension): Float =
    if (x <= 0f) 0f else (1f - 1f / (x * NavBarMetrics.RubberCoefficient / d + 1f)) * d

/** 위로 당긴 양(손가락 이동) [pullPx] -> 큰 제목 배율 1.0..[NavBarMetrics.BounceMaxScale]. */
fun bounceScale(pullPx: Float): Float {
    val shown = rubberBand(pullPx)
    val ref = rubberBand(NavBarMetrics.BounceFullPull)
    return 1f + (NavBarMetrics.BounceMaxScale - 1f) * (shown / ref).coerceIn(0f, 1f)
}

/** 바 전체 높이(콘텐츠 패딩이 되는 값). */
fun navBarHeight(statusInset: Float, large: Boolean): Float =
    statusInset + NavBarMetrics.ContentHeight + if (large) NavBarMetrics.LargeAreaHeight else 0f
