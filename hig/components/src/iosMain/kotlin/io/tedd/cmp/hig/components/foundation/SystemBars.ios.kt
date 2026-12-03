package io.tedd.cmp.hig.components.foundation

import androidx.compose.runtime.Composable

/**
 * no-op. `UIApplication.setStatusBarStyle` 은 Kotlin/Native 에서 사용 불가(iOS 13+ 제거)이고, 상태 바 스타일은
 * 호스트 `UIViewController.preferredStatusBarStyle` 이 결정한다. 샘플 앱 진입점에서 설정한다.
 */
@Composable
actual fun SystemBars(darkIcons: Boolean) {}
