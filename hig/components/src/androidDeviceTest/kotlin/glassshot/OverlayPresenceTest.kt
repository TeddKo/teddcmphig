@file:OptIn(io.tedd.cmp.hig.glass.ExperimentalGlassApi::class, androidx.compose.ui.test.ExperimentalTestApi::class)

package io.tedd.cmp.hig.components.glassshot

import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasTestTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.tedd.cmp.hig.components.foundation.HigOverlay
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.presentation.rememberPresence
import io.tedd.cmp.hig.tokens.motion.MotionToken
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertTrue

/** 서브컴포지션(LazyColumn 항목) 안에서 연 오버레이의 진행도가 오버레이 내용에서 갱신되는지 본다. 진행도를 구성 시점 값으로 들고 있으면 0 에 고정돼 이 시험이 실패한다. */
@RunWith(AndroidJUnit4::class)
class OverlayPresenceTest : GlassShotBase() {
    private fun shownProgress(): Float {
        val node = rule.onAllNodes(hasTestTag("progress")).fetchSemanticsNodes().firstOrNull() ?: return -1f
        val text = node.config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text
        return text?.removePrefix("p=")?.toFloatOrNull() ?: -1f
    }

    @Test
    fun progressAdvancesForOverlayOpenedInsideLazyItem() {
        var visible by mutableStateOf(false)
        rule.setContent {
            HigTheme(darkTheme = false) {
                LazyColumn {
                    item {
                        val presence = rememberPresence(visible, MotionToken.PopoverOpen, MotionToken.PopoverClose)
                        HigOverlay(presence.registered, onDismissRequest = {}) {
                            BasicText("p=${presence.progress}", Modifier.testTag("progress"))
                        }
                    }
                }
            }
        }
        rule.waitForIdle()
        visible = true
        rule.waitUntil(5_000) { shownProgress() >= 0.99f }
        assertTrue(shownProgress() >= 0.99f)
    }
}
