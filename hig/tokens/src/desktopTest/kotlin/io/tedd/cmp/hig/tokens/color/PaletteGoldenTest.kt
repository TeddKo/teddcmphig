package io.tedd.cmp.hig.tokens.color

import androidx.compose.ui.graphics.Color
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PaletteGoldenTest {
    private val root = generateSequence(File("").absoluteFile) { it.parentFile }.first { File(it, "tools/gen_palette.py").exists() }
    private val json = File(root, "goldens/ios-native/colors.json")
    private val generated = File(root, "hig/tokens/src/commonMain/kotlin/io/tedd/cmp/hig/tokens/color/HigPalette.kt")

    @Test
    fun regeneratedOutputMatchesCheckedInByteForByte() {
        val out = File.createTempFile("HigPalette", ".kt")
        try {
            val p = ProcessBuilder("python3", File(root, "tools/gen_palette.py").path, json.path, out.path)
                .redirectErrorStream(true).start()
            val log = p.inputStream.bufferedReader().readText()
            assertEquals(0, p.waitFor(), log)
            assertTrue(generated.readBytes().contentEquals(out.readBytes()), "HigPalette.kt 가 생성기 출력과 다름")
        } finally {
            out.delete()
        }
    }

    @Test
    fun paletteValuesMatchColorsJson() {
        val text = json.readText()
        val combos = Regex("\"(\\w+_(?:normal|high)_(?:base|elevated))\"\\s*:\\s*\\{").findAll(text).toList()
        assertEquals(8, combos.size)
        var checked = 0
        for ((i, m) in combos.withIndex()) {
            val block = text.substring(m.range.last, combos.getOrNull(i + 1)?.range?.first ?: text.length)
            val entry = Regex("\"(\\w+)\"\\s*:\\s*\\[([^\\]]*)]")
            for (e in entry.findAll(block)) {
                val (r, g, b, a) = e.groupValues[2].split(",").map { it.trim().toDouble() }
                fun q(v: Double) = Math.round(v * 255).toInt().coerceIn(0, 255)
                val expected = Color(q(r), q(g), q(b), q(a))
                val dyn = HigPalette::class.java.getDeclaredField(e.groupValues[1].replaceFirstChar { it.uppercase() })
                    .also { it.isAccessible = true }.get(HigPalette) as DynamicColor
                val (dark, hc, elev) = when (m.groupValues[1]) {
                    "light_normal_base", "light_normal_elevated" -> Triple(false, false, false)
                    "light_high_base", "light_high_elevated" -> Triple(false, true, false)
                    "dark_normal_base" -> Triple(true, false, false)
                    "dark_high_base" -> Triple(true, true, false)
                    "dark_normal_elevated" -> Triple(true, false, true)
                    else -> Triple(true, true, true)
                }
                assertEquals(expected, dyn.resolve(dark, hc, elev), "${m.groupValues[1]} ${e.groupValues[1]}")
                checked++
            }
        }
        assertEquals(39 * 8, checked)
    }
}
