package io.tedd.cmp.hig.components.foundation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSNumber
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSUserDefaults
import platform.UIKit.UIApplicationWillEnterForegroundNotification

/** UIKit 이 틴트 강도 슬라이더 값을 읽는 설정 도메인. 공개 API 가 없어 UIKit 과 같은 저장소를 직접 읽는다. */
internal const val SystemGlassTintSuite = "com.apple.UIKit"

/** [SystemGlassTintSuite] 안의 틴트 강도 키(0..1). */
internal const val SystemGlassTintKey = "UIViewGlassTintAmount"

/** [defaults] 의 [SystemGlassTintKey] 값으로 정한 강도. 값이 없거나 숫자가 아니면 [HigGlassTint.Default]. */
internal fun readGlassTint(defaults: NSUserDefaults?): HigGlassTint =
    systemGlassTint((defaults?.objectForKey(SystemGlassTintKey) as? NSNumber)?.floatValue)

/** 시스템 강도 읽기. 테스트가 바꿔 끼우는 지점. */
internal var systemGlassTintReader: () -> HigGlassTint = { readGlassTint(NSUserDefaults(suiteName = SystemGlassTintSuite)) }

@Composable
actual fun rememberSystemGlassTint(): HigGlassTint {
    var value by remember { mutableStateOf(systemGlassTintReader()) }
    DisposableEffect(Unit) {
        val center = NSNotificationCenter.defaultCenter
        val token = center.addObserverForName(UIApplicationWillEnterForegroundNotification, null, NSOperationQueue.mainQueue) {
            value = systemGlassTintReader()
        }
        onDispose { center.removeObserver(token) }
    }
    return value
}
