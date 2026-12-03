package io.tedd.cmp.hig.components.input

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText

/** 취소 원형 버튼 지름(dp)과 필드와의 간격. iOS 26.5 UISearchBar 실측 44, 11(필드 331 + 간격 11 + 버튼 44 = 바 386). */
internal const val SearchCancelSizeDp = 44f
internal const val SearchCancelGapDp = 11f

/** 취소: 쿼리를 비우고 비활성화. */
internal fun searchCancel(state: TextFieldState, onActiveChange: (Boolean) -> Unit) {
    state.clearText()
    onActiveChange(false)
}

/** 지우기: 쿼리만 비움(활성 유지). */
internal fun searchClear(state: TextFieldState) = state.clearText()

/** 지우기 버튼은 텍스트가 있으면 항상 보인다(UISearchBar 는 편집 여부와 무관). */
internal fun searchClearVisible(hasText: Boolean): Boolean = hasText

/** 활성 중 필드 오른쪽에서 취소 버튼이 차지하는 폭(dp). */
internal fun searchCancelSlotDp(active: Boolean): Float = if (active) SearchCancelSizeDp + SearchCancelGapDp else 0f

internal fun searchSubmit(state: TextFieldState, onSubmit: (String) -> Unit) = onSubmit(state.text.toString())

/**
 * 취소 버튼의 가로 오프셋(dp). 진행도 [slot] 0 에서 행 오른쪽 가장자리(필드 끝 + 간격에서 간격만큼 되돌림), 1 에서 필드 끝 + 간격.
 * iOS 26.5 실측: 버튼은 크기를 유지한 채 오른쪽 가장자리에서 44 슬라이드하고 필드는 55 줄어든다(버튼 x = 필드 끝 + 11 * 진행도).
 * 글래스가 루트 좌표로 배경을 읽으므로 graphicsLayer 이동이 아니라 레이아웃 오프셋으로 적용해야 이동 중 옛 위치의 배경·글리프 사본(잔상)이 따라붙지 않는다.
 */
internal fun searchCancelOffsetDp(slot: Float): Float = SearchCancelGapDp * (slot - 1f)
