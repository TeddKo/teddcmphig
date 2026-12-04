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

/** 취소 글리프가 눌림·해제 중에 어두워지는 불투명도. iOS 26.5 실측: 해제 시작 프레임부터 슬라이드 아웃 내내 약 0.23(글리프 대비 0.94 에서 0.23). */
internal const val SearchCancelDimAlpha = 0.23f

/** 취소 버튼 노드 알파. 활성(등장) 중에는 진행도를 따라 페이드 인하고, 해제(퇴장) 중에는 1 을 유지한 채 슬라이드 아웃한다(iOS 26.5 실측: 퇴장 내내 노드 알파 1). */
internal fun searchCancelNodeAlpha(active: Boolean, slot: Float): Float = if (active) slot.coerceIn(0f, 1f) else 1f

/** 취소 글리프 불투명도. 눌린 동안과 해제 중에는 [SearchCancelDimAlpha]. */
internal fun searchCancelGlyphAlpha(active: Boolean, pressed: Boolean): Float = if (!active || pressed) SearchCancelDimAlpha else 1f
