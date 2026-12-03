package io.tedd.cmp.hig.tokens.color

import androidx.compose.ui.graphics.Color
import kotlin.math.pow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ContrastTest {
    private fun lin(v: Float): Double = v.toDouble().let { if (it <= 0.03928) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
    private fun lum(c: Color) = 0.2126 * lin(c.red) + 0.7152 * lin(c.green) + 0.0722 * lin(c.blue)
    private fun over(fg: Color, bg: Color) = Color(
        red = fg.red * fg.alpha + bg.red * (1 - fg.alpha),
        green = fg.green * fg.alpha + bg.green * (1 - fg.alpha),
        blue = fg.blue * fg.alpha + bg.blue * (1 - fg.alpha),
    )

    private fun ratio(a: Color, b: Color): Double {
        val x = lum(a)
        val y = lum(b)
        return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05)
    }

    private val combos = listOf(false, true).flatMap { d -> listOf(false, true).flatMap { h -> listOf(false, true).map { e -> Triple(d, h, e) } } }

    private fun HigColors.backgrounds() = mapOf(
        "systemBackground" to systemBackground,
        "secondarySystemBackground" to secondarySystemBackground,
        "systemGroupedBackground" to systemGroupedBackground,
        "secondarySystemGroupedBackground" to secondarySystemGroupedBackground,
    )

    private fun HigColors.foregrounds() = mapOf("label" to label, "secondaryLabel" to secondaryLabel, "link" to link, "accent" to accent)

    /** [min] 미달 쌍: "fg/bg dark hc elev ratio". */
    private fun below(min: Double, only: Set<String>? = null): List<String> = buildList {
        for ((d, h, e) in combos) {
            val c = higColors(d, h, e)
            for ((bn, bg) in c.backgrounds()) for ((fn, f) in c.foregrounds()) {
                if (only != null && fn !in only) continue
                val r = ratio(over(f, bg), bg)
                if (r < min) add("$fn/$bn dark=$d hc=$h elev=$e ${"%.2f".format(r)}")
            }
        }
    }

    @Test
    fun labelMeetsBodyContrastInAllCombos() = assertEquals(emptyList(), below(4.5, setOf("label")))

    @Test
    fun secondaryLabelLinkAccentMeetLargeTextContrastInAllCombos() = assertEquals(emptyList(), below(3.0))

    /**
     * Apple 원값 자체가 본문 4.5:1 에 못 미치는 쌍(값은 바꾸지 않고 예외로 기록).
     * secondaryLabel 은 라이트 보통 대비에서만, link·accent(기본 tint=systemBlue)는 일부 조합에서 3~4.5:1 미만이다.
     * label 은 8조합 전부 통과한다.
     */
    @Test
    fun appleBodyContrastExceptionsAreExactlySecondaryLabelLinkAndAccent() {
        val f = below(4.5)
        println("APPLE_BODY_CONTRAST_EXCEPTIONS(${f.size}):\n" + f.joinToString("\n"))
        assertEquals(setOf("secondaryLabel", "link", "accent"), f.map { it.substringBefore('/') }.toSet())
        assertEquals(46, f.size)
        assertTrue(f.filter { it.startsWith("secondaryLabel") }.all { "dark=false hc=false" in it })
    }
}
