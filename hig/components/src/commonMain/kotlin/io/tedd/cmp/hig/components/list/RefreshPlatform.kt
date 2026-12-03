package io.tedd.cmp.hig.components.list

/** 당겨서 새로고침 제스처 기본 사용 여부. 터치 플랫폼(Android·iOS)만 true, 데스크톱·웹은 휠 스크롤과 구분할 수 없어 false. */
internal expect val higPullToRefreshDefault: Boolean

/** [HigRefreshBox] 기본값 노출(다른 모듈의 데모·스캐폴드가 플랫폼 기본 동작을 읽을 때). */
object HigRefreshDefaults {
    val pullGestureEnabled: Boolean get() = higPullToRefreshDefault
}
