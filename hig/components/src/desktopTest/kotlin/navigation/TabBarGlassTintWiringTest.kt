package navigation

import io.tedd.cmp.hig.components.glass.GlassPresets
import io.tedd.cmp.hig.components.navigation.tabChipSpec
import io.tedd.cmp.hig.components.navigation.tabCopySpec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull

/** 탭 바 칩·사본 플래터 스펙 배선이 틴트 단계와 눌림 진행도(pi > 0)를 프리셋에 전달하는지 확인한다(정지 골든은 pi = 0 이라 못 잡는 경로). */
class TabBarGlassTintWiringTest {
    @Test fun chipSpecIsAbsentAtRestAndFollowsStepWhenPressed() {
        listOf(0, 20).forEach { step ->
            val spec = tabChipSpec(step)
            assertNull(spec(0f))
            listOf(0.5f, 1f).forEach { pi -> assertEquals(GlassPresets.tabChip(pi, step), spec(pi), "step=$step pi=$pi") }
        }
        assertNotEquals(tabChipSpec(10)(1f), tabChipSpec(20)(1f))
    }

    @Test fun copySpecFollowsStepAndDarkWhenPressed() {
        listOf(0, 20).forEach { step ->
            listOf(false, true).forEach { dark ->
                listOf(0f, 0.5f, 1f).forEach { pi ->
                    assertEquals(GlassPresets.tabCopy(pi, step, dark), tabCopySpec(step, dark, false)(pi), "step=$step dark=$dark pi=$pi")
                }
            }
        }
        assertNotEquals(tabCopySpec(0, false, false)(1f), tabCopySpec(20, false, false)(1f))
    }

    @Test fun flatCopySpecDropsLensOnly() {
        val full = checkNotNull(tabCopySpec(20, false, false)(1f))
        val flat = checkNotNull(tabCopySpec(20, false, true)(1f))
        assertNull(flat.body.lens)
        assertEquals(full.copy(body = full.body.copy(lens = null)), flat)
    }
}
