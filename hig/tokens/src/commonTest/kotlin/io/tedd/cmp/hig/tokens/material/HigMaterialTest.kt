package io.tedd.cmp.hig.tokens.material

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import io.tedd.cmp.hig.tokens.color.HigPalette
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class HigMaterialTest {
    private val standard = listOf(HigMaterial.UltraThin, HigMaterial.Thin, HigMaterial.Regular, HigMaterial.Thick)

    private fun assertRgb(expected: IntArray, c: Color, tol: Int = 2, msg: String) {
        val got = intArrayOf((c.red * 255 + 0.5f).toInt(), (c.green * 255 + 0.5f).toInt(), (c.blue * 255 + 0.5f).toInt())
        for (i in 0..2) assertTrue(abs(expected[i] - got[i]) <= tol, "$msg: expected ${expected.toList()} got ${got.toList()}")
    }

    @Test
    fun veilAndBlurGrowWithThickness() {
        for (dark in listOf(false, true)) {
            val s = standard.map { checkNotNull(HigMaterials.blurStyle(it, dark)) }
            for (i in 1 until s.size) {
                assertTrue(s[i].veilAlpha > s[i - 1].veilAlpha, "veil dark=$dark i=$i")
                assertTrue(s[i].blurDp >= s[i - 1].blurDp, "blur dark=$dark i=$i")
            }
        }
    }

    /** iOS 26.5 실측 적합 모델(tools/fit_material.py)의 단색 백드롭 출력. 라이트 3종 +-3/255 기준(H §6 V1)에 반올림 오차 여유 2 */
    @Test
    fun colorStageMatchesFitOverFlatBackdrops() {
        val white = Color.White; val black = Color.Black; val grey = Color(0.5f, 0.5f, 0.5f)
        assertRgb(intArrayOf(246, 246, 246), checkNotNull(HigMaterials.blurStyle(HigMaterial.UltraThin, false)).colorOver(white), msg = "ultraThin light white")
        assertRgb(intArrayOf(88, 88, 88), checkNotNull(HigMaterials.blurStyle(HigMaterial.UltraThin, false)).colorOver(black), msg = "ultraThin light black")
        assertRgb(intArrayOf(168, 168, 168), checkNotNull(HigMaterials.blurStyle(HigMaterial.UltraThin, false)).colorOver(grey), msg = "ultraThin light grey")
        assertRgb(intArrayOf(141, 143, 140), checkNotNull(HigMaterials.blurStyle(HigMaterial.Thin, false)).colorOver(black), msg = "thin light black")
        assertRgb(intArrayOf(222, 223, 219), checkNotNull(HigMaterials.blurStyle(HigMaterial.Regular, false)).colorOver(grey), msg = "regular light grey")
        assertRgb(intArrayOf(230, 232, 230), checkNotNull(HigMaterials.blurStyle(HigMaterial.Thick, false)).colorOver(black), msg = "thick light black")
        assertRgb(intArrayOf(102, 102, 102), checkNotNull(HigMaterials.blurStyle(HigMaterial.UltraThin, true)).colorOver(grey), msg = "ultraThin dark grey")
        assertRgb(intArrayOf(59, 59, 61), checkNotNull(HigMaterials.blurStyle(HigMaterial.Regular, true)).colorOver(grey), msg = "regular dark grey")
    }

    @Test
    fun opaqueFallbackIsStyleOverWhiteLightBlackDark() {
        assertRgb(intArrayOf(245, 247, 243), HigMaterials.opaque(HigMaterial.Regular, dark = false), msg = "regular light")
        assertRgb(intArrayOf(29, 29, 31), HigMaterials.opaque(HigMaterial.Regular, dark = true), msg = "regular dark")
        assertRgb(intArrayOf(30, 30, 30), HigMaterials.opaque(HigMaterial.UltraThin, dark = true), msg = "ultraThin dark")
    }

    @Test
    fun resolveFollowsReduceTransparency() {
        for (m in HigMaterial.entries) {
            assertIs<HigMaterialFill.Glass>(HigMaterials.resolve(m, dark = false, reduceTransparency = false, tint = Color.Blue))
            assertIs<HigMaterialFill.Solid>(HigMaterials.resolve(m, dark = true, reduceTransparency = true, tint = Color.Blue))
        }
    }

    @Test
    fun glassSurfacesFollowPresetTable() {
        assertEquals(0.5f, HigMaterials.surface(HigMaterial.GlassPanel, false).alpha, 0.005f)
        assertEquals(0.4f, HigMaterials.surface(HigMaterial.GlassPanel, true).alpha, 0.005f)
        assertEquals(0.6f, HigMaterials.surface(HigMaterial.GlassDialog, false).alpha, 0.005f)
        assertEquals(0.4f, HigMaterials.surface(HigMaterial.GlassDialog, true).alpha, 0.005f)
        assertEquals(HigMaterials.panelSurface(true), HigMaterials.surface(HigMaterial.GlassPopover, true))
        assertEquals(Color.Transparent, HigMaterials.surface(HigMaterial.GlassRegular, false))
        assertEquals(Color.Blue, HigMaterials.surface(HigMaterial.GlassTinted, false, Color.Blue))
    }

    @Test
    fun glassOpaqueFallbackIsSecondarySystemBackgroundToken() {
        for (m in listOf(HigMaterial.GlassPanel, HigMaterial.GlassDialog, HigMaterial.GlassPopover, HigMaterial.GlassRegular, HigMaterial.GlassClear)) {
            assertEquals(HigPalette.SecondarySystemBackground.resolve(dark = false, highContrast = false), HigMaterials.opaque(m, dark = false), "$m light")
            assertEquals(HigPalette.SecondarySystemBackground.resolve(dark = true, highContrast = false), HigMaterials.opaque(m, dark = true), "$m dark")
        }
    }

    @Test
    fun tintedOpaqueFallbackIsTintOverTokenBase() {
        val tint = Color(0f, 0.5f, 1f)
        assertEquals(tint, HigMaterials.opaque(HigMaterial.GlassTinted, dark = false, tint = tint))
        val translucent = tint.copy(alpha = 0.5f)
        val base = HigPalette.SecondarySystemBackground.resolve(dark = true, highContrast = false)
        assertEquals(translucent.compositeOver(base), HigMaterials.opaque(HigMaterial.GlassTinted, dark = true, tint = translucent))
    }

    @Test
    fun blurOpaqueBackdropIsSystemBackgroundToken() {
        val light = HigPalette.SystemBackground.resolve(dark = false, highContrast = false)
        val dark = HigPalette.SystemBackground.resolve(dark = true, highContrast = false)
        assertEquals(HigMaterials.blurStyle(HigMaterial.Regular, false)?.colorOver(light), HigMaterials.opaque(HigMaterial.Regular, dark = false))
        assertEquals(HigMaterials.blurStyle(HigMaterial.Regular, true)?.colorOver(dark), HigMaterials.opaque(HigMaterial.Regular, dark = true))
    }
}
