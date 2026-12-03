package io.tedd.cmp.hig.components.foundation

import androidx.compose.runtime.Composable

/**
 * 시스템 바(상태/내비게이션) 모양. [darkIcons] true 면 어두운 아이콘(밝은 배경용).
 * Android: 투명 바 + 엣지 투 엣지, iOS: 상태 바 스타일, 그 외 no-op. 화면 인셋은 `WindowInsets.safeDrawing` 이 플랫폼별로 제공한다.
 */
@Composable
expect fun SystemBars(darkIcons: Boolean)
