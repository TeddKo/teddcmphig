package io.tedd.cmp.hig.components

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import io.tedd.cmp.hig.components.foundation.fadeBleedRect
import kotlin.test.Test
import kotlin.test.assertEquals

class FadeBleedTest {
    @Test
    fun 여유_0이면_노드_경계_그대로() {
        assertEquals(Rect(0f, 0f, 80f, 40f), fadeBleedRect(Size(80f, 40f), 0f))
    }

    @Test
    fun 여유만큼_사방으로_넓힘() {
        assertEquals(Rect(-64f, -64f, 144f, 104f), fadeBleedRect(Size(80f, 40f), 64f))
    }
}
