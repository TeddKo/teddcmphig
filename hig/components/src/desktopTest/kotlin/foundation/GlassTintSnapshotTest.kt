package foundation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigGlassContainer
import io.tedd.cmp.hig.components.foundation.HigGlassMaterial
import io.tedd.cmp.hig.components.foundation.HigGlassShape
import io.tedd.cmp.hig.components.foundation.HigGlassTint
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.higGlass
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** 틴트 강도 0(t0)·1(t1) 의 글래스 버튼 렌더: 체커 무늬 배경 위 Regular·Clear·틴트, 폴백은 기존 골든과 같은 id 로 비교. */
class GlassTintSnapshotTest {
    private val size = DpSize(220.dp, 120.dp)
    private val frames = LongArray(40) { 16_666_667L * (it + 1) }
    private val checkerA = Color(red = 0.95f, green = 0.3f, blue = 0.25f)
    private val checkerB = Color(red = 0.15f, green = 0.35f, blue = 0.9f)
    private val accent = Color(red = 0f, green = 0.53f, blue = 1f)

    @Composable
    private fun Checker() {
        Box(
            Modifier.fillMaxSize().drawBehind {
                val cell = 8.dp.toPx()
                drawRect(checkerA)
                var y = 0
                while (y * cell < this.size.height) {
                    var x = 0
                    while (x * cell < this.size.width) {
                        if ((x + y) % 2 == 0) drawRect(checkerB, Offset(x * cell, y * cell), Size(cell, cell))
                        x++
                    }
                    y++
                }
            },
        )
    }

    @Composable
    private fun Gradient() {
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(Color(red = 1f, green = 0.231f, blue = 0.188f), Color(red = 0f, green = 0.478f, blue = 1f), Color(red = 0.204f, green = 0.78f, blue = 0.349f)))))
    }

    @Composable
    private fun Button(glassTint: () -> HigGlassTint?, material: HigGlassMaterial, tint: Color?) {
        val g = glassTint()
        val glass = if (g == null) Modifier.higGlass(HigGlassShape.Capsule, material, tint) else Modifier.higGlass(HigGlassShape.Capsule, material, tint, g)
        Box(Modifier.size(120.dp, 44.dp).then(glass), contentAlignment = Alignment.Center) {
            HigText("Glass")
        }
    }

    private fun scene(
        id: String,
        glassTint: HigGlassTint?,
        dark: Boolean = false,
        material: HigGlassMaterial = HigGlassMaterial.Regular,
        tint: Color? = null,
        acc: HigAccessibility = HigAccessibility(),
        background: @Composable () -> Unit = { Checker() },
    ) {
        snapshot(id, size, frameNanos = frames) {
            HigTheme(darkTheme = dark, accessibility = acc, fontFamily = SnapshotInter) {
                HigGlassContainer({ background() }, Modifier.fillMaxSize()) {
                    Box(Modifier.align(Alignment.Center)) { Button({ glassTint }, material, tint) }
                }
            }
        }
    }

    @Test fun buttonT0Light() = scene("glassTint_button_t0_light", HigGlassTint.Clear)
    @Test fun buttonT1Light() = scene("glassTint_button_t1_light", HigGlassTint.Tinted)
    @Test fun buttonT0Dark() = scene("glassTint_button_t0_dark", HigGlassTint.Clear, dark = true)
    @Test fun buttonT1Dark() = scene("glassTint_button_t1_dark", HigGlassTint.Tinted, dark = true)

    @Test fun clearT0() = scene("glassTint_clear_t0", HigGlassTint.Clear, material = HigGlassMaterial.Clear)
    @Test fun clearT1() = scene("glassTint_clear_t1", HigGlassTint.Tinted, material = HigGlassMaterial.Clear)

    @Test fun tintedT0() = scene("glassTint_tinted_t0", HigGlassTint.Clear, tint = accent)
    @Test fun tintedT1() = scene("glassTint_tinted_t1", HigGlassTint.Tinted, tint = accent)

    @Test fun fallbackT0() = scene("glass-reduce-transparency", HigGlassTint.Clear, acc = HigAccessibility(reduceTransparency = true), background = { Gradient() })
    @Test fun fallbackT1() = scene("glass-reduce-transparency", HigGlassTint.Tinted, acc = HigAccessibility(reduceTransparency = true), background = { Gradient() })

    /** 인자 없는 호출 = 강도 기능 도입 전 렌더와 같아야 하는 기준(기본값 골든은 origin/main 렌더와 바이트 동일함을 확인). */
    @Test fun defaultLight() = scene("glassTint_default_light", null)
    @Test fun defaultDark() = scene("glassTint_default_dark", null, dark = true)
    @Test fun defaultClear() = scene("glassTint_default_clear", null, material = HigGlassMaterial.Clear)
    @Test fun defaultTinted() = scene("glassTint_default_tinted", null, tint = accent)
    @Test fun explicitDefaultEqualsOmitted() = scene("glassTint_default_light", HigGlassTint.Default)

    @Test fun stepChangeSwapsSpec() {
        snapshot("glassTint_button_t1_light", size, frameNanos = frames) {
            HigTheme(darkTheme = false, fontFamily = SnapshotInter) {
                var amount by remember { mutableStateOf<HigGlassTint>(HigGlassTint.Clear) }
                SideEffect { amount = HigGlassTint.Tinted }
                HigGlassContainer({ Checker() }, Modifier.fillMaxSize()) {
                    Box(Modifier.align(Alignment.Center)) { Button({ amount }, HigGlassMaterial.Regular, null) }
                }
            }
        }
    }
}
