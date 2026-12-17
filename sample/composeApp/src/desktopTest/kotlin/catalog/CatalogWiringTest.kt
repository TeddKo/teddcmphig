package io.tedd.cmp.hig.sample.catalog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import io.tedd.cmp.hig.components.foundation.HigGlassTint
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigGlassTint
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

private const val SceneWidth = 400
private const val SceneHeight = 1600

/** 카탈로그 테마 배선과 설정 화면 슬라이더 배선을 실제 조성에서 확인한다. */
@OptIn(ExperimentalComposeUiApi::class)
class CatalogWiringTest {
    private fun scene(content: @Composable () -> Unit) = ImageComposeScene(SceneWidth, SceneHeight, Density(1f), content = content)

    private fun SemanticsNode.texts(): List<String> =
        (config.getOrNull(SemanticsProperties.Text)?.map { it.text }.orEmpty()) + children.flatMap { it.texts() }

    private fun ImageComposeScene.glassTintTitle(): String =
        semanticsOwners.flatMap { it.unmergedRootSemanticsNode.texts() }.single { it.startsWith("Liquid Glass tint") }

    @Test
    fun 설정의_틴트_강도가_하위_조성의_틴트로_내려간다() {
        val settings = CatalogSettings(darkOverride = null)
        settings.glassTintAmount = 0f
        var seen: HigGlassTint? = null
        val scene = scene {
            CatalogTheme(settings, HigAccessibility()) {
                val tint = LocalHigGlassTint.current
                SideEffect { seen = tint }
            }
        }
        try {
            scene.render()
            assertEquals(HigGlassTint.Clear, seen)
            settings.glassTintAmount = 1f
            scene.render()
            assertEquals(HigGlassTint.Tinted, seen)
        } finally {
            scene.close()
        }
    }

    @Test
    fun 고른_강도가_없으면_바깥_테마_강도를_이어받는다() {
        var seen: HigGlassTint? = null
        val scene = scene {
            HigTheme(glassTint = HigGlassTint.Tinted) {
                CatalogTheme(CatalogSettings(darkOverride = null), HigAccessibility()) {
                    val tint = LocalHigGlassTint.current
                    SideEffect { seen = tint }
                }
            }
        }
        try {
            scene.render()
            assertEquals(HigGlassTint.Tinted, seen)
        } finally {
            scene.close()
        }
    }

    @Test
    fun 섹션_제목은_틴트_강도를_5_단위로_반올림해_표시한다() {
        val settings = CatalogSettings(darkOverride = null)
        settings.glassTintAmount = 0.29f
        val scene = scene { HigTheme { SettingsScreen(settings, onBack = {}) } }
        try {
            scene.render()
            assertEquals("Liquid Glass tint 30%", scene.glassTintTitle())
        } finally {
            scene.close()
        }
    }

    @Test
    fun 고른_강도가_없으면_제목은_바깥_테마_강도를_표시한다() {
        val scene = scene { HigTheme(glassTint = HigGlassTint.Tinted) { SettingsScreen(CatalogSettings(darkOverride = null), onBack = {}) } }
        try {
            scene.render()
            assertEquals("Liquid Glass tint 100%", scene.glassTintTitle())
        } finally {
            scene.close()
        }
    }

    private fun SemanticsNode.sliderNodes(): List<SemanticsNode> =
        (if (config.contains(SemanticsProperties.ProgressBarRangeInfo)) listOf(this) else emptyList()) + children.flatMap { it.sliderNodes() }

    @Test
    fun 슬라이더는_0_1_배수가_아닌_0_05_정지점에_도달한다() {
        for (target in listOf(0.05f, 0.55f, 0.95f)) {
            val settings = CatalogSettings(darkOverride = null)
            val scene = scene { HigTheme { SettingsScreen(settings, onBack = {}) } }
            try {
                scene.render()
                val slider = scene.semanticsOwners.flatMap { it.unmergedRootSemanticsNode.sliderNodes() }.single()
                slider.config[SemanticsActions.SetProgress].action?.invoke(target)
                scene.render()
                val amount = checkNotNull(settings.glassTintAmount) { "슬라이더가 설정 값을 쓰지 않음" }
                assertTrue(abs(amount - target) < 1e-3f, "정지점 $target 에 도달하지 못함: $amount")
            } finally {
                scene.close()
            }
        }
    }

    @Test
    fun 슬라이더를_끌면_설정_틴트_강도가_0_05_단계로_바뀐다() {
        val settings = CatalogSettings(darkOverride = null)
        val start = settings.glassTintAmount
        val scene = scene { HigTheme { SettingsScreen(settings, onBack = {}) } }
        try {
            scene.render()
            var y = 0f
            while (y < SceneHeight && settings.glassTintAmount == start) {
                scene.sendPointerEvent(PointerEventType.Press, Offset(SceneWidth / 2f, y))
                scene.render()
                for (dx in listOf(10f, 30f, 60f, 90f)) {
                    scene.sendPointerEvent(PointerEventType.Move, Offset(SceneWidth / 2f + dx, y))
                    scene.render()
                }
                scene.sendPointerEvent(PointerEventType.Release, Offset(SceneWidth / 2f + 90f, y))
                scene.render()
                y += 6f
            }
            val amount = checkNotNull(settings.glassTintAmount) { "슬라이더가 설정 값을 쓰지 않음" }
            assertNotEquals(start, amount)
            assertTrue(abs(amount * 20 - (amount * 20).roundToInt()) < 1e-3f, "0.05 단계 아님: $amount")
            scene.render()
            val percent = scene.glassTintTitle().removePrefix("Liquid Glass tint ").removeSuffix("%").toInt()
            assertEquals(glassTintPercent(amount), percent)
            assertEquals(0, percent % 5)
        } finally {
            scene.close()
        }
    }
}
