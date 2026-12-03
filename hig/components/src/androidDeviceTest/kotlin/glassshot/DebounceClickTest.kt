@file:OptIn(io.tedd.cmp.hig.glass.ExperimentalGlassApi::class)

package io.tedd.cmp.hig.components.glassshot

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.tedd.cmp.hig.components.action.HigButton
import io.tedd.cmp.hig.components.foundation.HigTheme
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals

/** 연속 탭 차단 시험. 앱 전역 게이트가 300ms 안의 두 번째 클릭을 거르고 이후 클릭은 통과시키는지 본다. */
@RunWith(AndroidJUnit4::class)
class DebounceClickTest : GlassShotBase() {
    @Test
    fun doubleTapOnButtonFiresOnce() {
        val hits = AtomicInteger()
        rule.setContent { HigTheme(darkTheme = false) { Box(Modifier.fillMaxSize()) { HigButton("Go", { hits.incrementAndGet() }) } } }
        rule.waitForIdle()
        rule.onNodeWithText("Go").performClick()
        rule.onNodeWithText("Go").performClick()
        assertEquals(1, hits.get())
        Thread.sleep(400)
        rule.onNodeWithText("Go").performClick()
        assertEquals(2, hits.get())
    }
}
