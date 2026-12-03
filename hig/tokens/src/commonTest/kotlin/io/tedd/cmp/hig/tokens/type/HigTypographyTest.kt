package io.tedd.cmp.hig.tokens.type

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class HigTypographyTest {
    private fun typo(size: HigContentSize, bold: Boolean = false, fontScale: Float = 1f) =
        HigTypography(FontFamily.Default, size, bold, fontScale)

    @Test
    fun tableShape() {
        assertEquals(HigContentSize.entries.size, DynamicTypeTable.specs.size)
        DynamicTypeTable.specs.forEach { assertEquals(HigTextStyle.entries.size, it.size) }
    }

    @Test
    fun bodyFollowsContentSizeBodyPt() {
        for (c in HigContentSize.entries) {
            assertEquals(c.bodyPt.toFloat(), DynamicTypeTable.specs[c.ordinal][HigTextStyle.Body.ordinal].size, "$c")
        }
    }

    @Test
    fun largeCategoryMatchesHig() {
        val t = typo(HigContentSize.Large)
        val body = t[HigTextStyle.Body]
        assertEquals(17f, body.fontSize.value)
        assertEquals(FontWeight(400), body.fontWeight)
        assertTrue(abs(body.lineHeight.value - 20.287f) < 0.001f)
        assertEquals(34f, t[HigTextStyle.LargeTitle].fontSize.value)
        assertEquals(11f, t[HigTextStyle.Caption2].fontSize.value)
        assertEquals(FontWeight(600), t.emphasized(HigTextStyle.Body).fontWeight)
        assertEquals(FontWeight(700), t.emphasized(HigTextStyle.LargeTitle).fontWeight)
    }

    @Test
    fun ax5Sizes() {
        val t = typo(HigContentSize.AX5)
        assertEquals(53f, t[HigTextStyle.Body].fontSize.value)
        assertTrue(t[HigTextStyle.LargeTitle].fontSize.value > 53f)
        for (s in HigTextStyle.entries) {
            assertTrue(t[s].fontSize.value > typo(HigContentSize.Large)[s].fontSize.value, "$s")
        }
    }

    @Test
    fun sizesGrowMonotonicallyAcrossCategories() {
        for (s in HigTextStyle.entries) {
            val sizes = HigContentSize.entries.map { DynamicTypeTable.specs[it.ordinal][s.ordinal].size }
            assertEquals(sizes.sorted(), sizes, "$s")
        }
    }

    @Test
    fun boldTextUsesEmphasized() {
        val bold = typo(HigContentSize.Large, bold = true)
        for (s in HigTextStyle.entries) assertEquals(bold.emphasized(s), bold[s])
        assertEquals(FontWeight(600), bold[HigTextStyle.Body].fontWeight)
        assertEquals(FontWeight(400), typo(HigContentSize.Large)[HigTextStyle.Body].fontWeight)
    }

    @Test
    fun fontScaleIsDividedOut() {
        val t = typo(HigContentSize.Large, fontScale = 1.3f)
        assertTrue(abs(t[HigTextStyle.Body].fontSize.value * 1.3f - 17f) < 0.001f)
        assertTrue(abs(t[HigTextStyle.Body].lineHeight.value * 1.3f - 20.287f) < 0.001f)
    }

    @Test
    fun iosTrackingUsesHigTableUpTo17ThenMeasuredCorrection() {
        assertEquals(-0.43f, IosTracking.trackingPt(17f, -0.43f))
        assertEquals(0.06f, IosTracking.trackingPt(11f, 0.06f))
        assertEquals(-0.708f, IosTracking.trackingPt(20f, 0.4f), 1e-4f)
        assertEquals(-1.482f, IosTracking.trackingPt(34f, 0.4f), 1e-4f)
        assertEquals(-0.0436f * 53f, IosTracking.trackingPt(53f, 0.4f), 1e-4f)
        val mid = IosTracking.trackingPt(25f, 0f)
        assertTrue(mid < -0.894f && mid > -1.152f)
    }

    @Test
    fun interTrackingMatchesPublishedCurve() {
        assertEquals(-0.0223f + 0.185f * kotlin.math.exp(-0.1745f * 17f), InterTracking.trackingPt(17f) / 17f, 1e-5f)
        assertTrue(InterTracking.trackingPt(11f) > InterTracking.trackingPt(34f) / 34f * 11f)
    }

    @Test
    fun spUnits() {
        assertEquals(17.sp, typo(HigContentSize.Large)[HigTextStyle.Body].fontSize)
    }
}
