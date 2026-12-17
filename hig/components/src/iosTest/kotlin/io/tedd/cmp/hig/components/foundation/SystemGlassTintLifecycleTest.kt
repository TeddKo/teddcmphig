package io.tedd.cmp.hig.components.foundation

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import platform.Foundation.NSNotificationCenter
import platform.UIKit.UIApplicationWillEnterForegroundNotification
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SystemGlassTintLifecycleTest {
    private val original = systemGlassTintReader
    private var stored: HigGlassTint = HigGlassTint.Tinted
    private var reads = 0

    init {
        systemGlassTintReader = { reads++; stored }
    }

    @AfterTest fun restore() {
        systemGlassTintReader = original
    }

    private fun foreground() = NSNotificationCenter.defaultCenter.postNotificationName(UIApplicationWillEnterForegroundNotification, null)

    @Test fun themeDefaultIsSystemTint() = runComposeUiTest {
        var seen: HigGlassTint? = null
        setContent {
            HigTheme {
                val tint = LocalHigGlassTint.current
                SideEffect { seen = tint }
            }
        }
        waitForIdle()
        assertEquals(HigGlassTint.Tinted, seen)
    }

    @Test fun foregroundRereadsUntilDisposed() = runComposeUiTest {
        var show by mutableStateOf(true)
        var seen: HigGlassTint? = null
        setContent {
            if (show) {
                val tint = rememberSystemGlassTint()
                SideEffect { seen = tint }
            }
        }
        waitForIdle()
        assertEquals(HigGlassTint.Tinted, seen)
        stored = HigGlassTint.Clear
        foreground()
        waitUntil { seen == HigGlassTint.Clear }
        show = false
        waitForIdle()
        reads = 0
        foreground()
        waitForIdle()
        assertEquals(0, reads)
    }
}
