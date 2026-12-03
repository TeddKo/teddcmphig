package io.tedd.cmp.hig.components.foundation

import kotlin.test.Test
import kotlin.test.assertEquals

class LensShownTest {
    @Test
    fun 렌즈_출력이_없으면_진행도와_무관하게_원래_면_알파가_1이다() {
        listOf(0f, 0.3f, 1f).forEach { assertEquals(1f, 1f - lensShown(false, it), 1e-6f) }
    }

    @Test
    fun 렌즈_출력이_있으면_원래_면_알파가_진행도만큼_줄어든다() {
        assertEquals(1f, 1f - lensShown(true, 0f), 1e-6f)
        assertEquals(0.7f, 1f - lensShown(true, 0.3f), 1e-6f)
        assertEquals(0f, 1f - lensShown(true, 1f), 1e-6f)
    }
}
