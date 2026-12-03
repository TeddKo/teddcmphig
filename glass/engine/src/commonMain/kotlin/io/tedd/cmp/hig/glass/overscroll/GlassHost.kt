package io.tedd.cmp.hig.glass.overscroll

import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import io.tedd.cmp.hig.glass.ExperimentalGlassApi

/**
 * 테마 루트용 오버스크롤 호스트: 하위 모든 스크롤 컨테이너에 플랫폼 방식 오버스크롤 제공.
 * Android 는 전 API 에서 스트레치(31+ 플랫폼, 23~30 동일 수식 구현), 그 외 플랫폼은 Compose 기본값 유지.
 * 효과가 스크롤 컨테이너 자체 그리기 안에서 적용되어 GlassSource 기록본에도 늘어난 내용이 담김.
 */
@ExperimentalGlassApi
@Composable
fun GlassHost(content: @Composable () -> Unit) {
    val factory = glassOverscrollFactory()
    if (factory == null) content() else CompositionLocalProvider(LocalOverscrollFactory provides factory, content)
}

/** 플랫폼별 제공 팩토리, null 이면 상위 값 유지. */
@Composable
internal expect fun glassOverscrollFactory(): OverscrollFactory?
