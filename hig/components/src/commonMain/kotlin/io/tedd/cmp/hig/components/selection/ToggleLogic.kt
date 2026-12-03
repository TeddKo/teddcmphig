package io.tedd.cmp.hig.components.selection

import androidx.compose.ui.geometry.Rect
import io.tedd.cmp.hig.components.foundation.thumbReach

/** iOS 26.5 UISwitch 실측(goldens/ios-native/metrics.json, K §2). 단위 dp(= pt). */
internal object ToggleMetrics {
    const val TrackWidthDp = 63f
    const val TrackHeightDp = 28f
    const val ThumbWidthDp = 37f
    const val ThumbHeightDp = 24f
    const val ThumbInsetDp = 2f
    const val LensWidthDp = 57.4f
    const val LensHeightDp = 37.2f
    const val TravelDp = TrackWidthDp - 2 * ThumbInsetDp - ThumbWidthDp
}

/** 드래그 중 썸 위치 0(꺼짐 끝)..1(켜짐 끝). RTL 은 켜짐 끝이 왼쪽이라 방향을 뒤집는다. */
internal fun toggleDragPosition(start: Float, dragPx: Float, travelPx: Float, rtl: Boolean): Float {
    val d = if (rtl) -dragPx else dragPx
    return (start + d / travelPx).coerceIn(0f, 1f)
}

/** 놓을 때 상태: 탭이면 반전, 드래그면 썸이 중간을 넘은 쪽. */
internal fun toggleSettle(checked: Boolean, dragged: Boolean, position: Float): Boolean =
    if (dragged) position >= 0.5f else !checked

/** 토글 썸 이동 범위(px): 트랙 경계를 눌린 렌즈 절반 크기만큼 넓힌 값. */
internal fun toggleThumbReach(track: Rect, density: Float): Rect =
    thumbReach(track, ToggleMetrics.LensWidthDp * density, ToggleMetrics.LensHeightDp * density)
