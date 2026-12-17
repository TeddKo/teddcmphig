package io.tedd.cmp.hig.components.foundation

import androidx.compose.runtime.Composable

/** 시스템 강도 읽기. 데스크톱은 시스템 설정이 없어 [HigGlassTint.Default], 테스트가 바꿔 끼우는 지점. */
internal var systemGlassTintReader: () -> HigGlassTint = { HigGlassTint.Default }

@Composable
actual fun rememberSystemGlassTint(): HigGlassTint = systemGlassTintReader()
