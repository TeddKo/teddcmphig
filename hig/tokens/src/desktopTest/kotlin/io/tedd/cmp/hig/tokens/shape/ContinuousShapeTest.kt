package io.tedd.cmp.hig.tokens.shape

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.jetbrains.skia.EncodedImageFormat

private class Spec(val id: String, val x: Int, val y: Int, val w: Int, val h: Int, val r: Int)

/** tools/ios-probe/scenes/shapes.json 과 같은 배치(pt, 밀도 3, 흰 배경 검정 도형). */
private val Specs = listOf(
    Spec("s64r10", 20, 70, 64, 64, 10), Spec("s120r20", 110, 70, 120, 120, 20), Spec("s130x100r26", 260, 70, 130, 100, 26),
    Spec("s160r40", 20, 220, 160, 160, 40), Spec("s100r50", 210, 220, 100, 100, 50), Spec("s120x60r40", 20, 420, 120, 60, 40),
    Spec("s340x200r100", 30, 520, 340, 200, 100), Spec("s60r8", 160, 430, 60, 60, 8),
)

private fun render(dir: LayoutDirection = LayoutDirection.Ltr, shapeOf: (Spec) -> Shape): BufferedImage {
    System.setProperty("java.awt.headless", "true")
    val scene = ImageComposeScene(width = 402 * 3, height = 874 * 3, density = Density(3f)) {
        Box(Modifier.size(402.dp, 874.dp).background(Color.White)) {
            Specs.forEach {
                CompositionLocalProvider(LocalLayoutDirection provides dir) {
                    Box(Modifier.absoluteOffset(it.x.dp, it.y.dp).size(it.w.dp, it.h.dp).background(Color.Black, shapeOf(it)))
                }
            }
        }
    }
    try {
        return ImageIO.read(ByteArrayInputStream(scene.render().encodeToData(EncodedImageFormat.PNG)!!.bytes))
    } finally {
        scene.close()
    }
}

private fun lum(img: BufferedImage, x: Int, y: Int) = img.getRGB(x, y) and 0xFF

/** 네 모서리의 변 위 연장(1.91r 올림) 정사각 창에서의 채널 평균/최대 차(0-255). */
private fun cornerDiff(a: BufferedImage, b: BufferedImage, s: Spec): Pair<Double, Int> {
    val win = (s.r * 3 * 1.92).toInt().coerceAtMost(minOf(s.w, s.h) * 3 / 2)
    var sum = 0L; var n = 0; var max = 0
    val x0 = s.x * 3; val y0 = s.y * 3; val x1 = (s.x + s.w) * 3; val y1 = (s.y + s.h) * 3
    for ((cx, sx) in listOf(x0 to 1, x1 - 1 to -1)) for ((cy, sy) in listOf(y0 to 1, y1 - 1 to -1)) {
        for (i in 0 until win) for (j in 0 until win) {
            val d = abs(lum(a, cx + sx * i, cy + sy * j) - lum(b, cx + sx * i, cy + sy * j))
            sum += d; n++; if (d > max) max = d
        }
    }
    return sum.toDouble() / n to max
}

class ContinuousShapeTest {
    private val native = ImageIO.read(File(System.getProperty("hig.nativeGoldenDir"), "shapes.png"))
    private val nativeSwiftUi = ImageIO.read(File(System.getProperty("hig.nativeGoldenDir"), "shapes.swiftui.png"))

    private fun ours() = render { ContinuousRoundedShape(it.r.dp) }.also {
        File(System.getProperty("hig.renderDir")).mkdirs()
        ImageIO.write(it, "png", File(System.getProperty("hig.renderDir"), "shapes.png"))
    }

    @Test
    fun iosCornerPixelsMatchWithinTwoOf255() {
        val img = ours()
        val report = Specs.associate { it.id to cornerDiff(img, nativeSwiftUi, it) }
        println("corner diff (mean, max) vs SwiftUI: $report")
        report.forEach { (id, v) -> assertTrue(v.first <= 2.0, "$id mean ${v.first}") }
        // UIKit 은 반지름이 짧은 변의 절반을 넘는 경우(s120x60r40) 렌즈 모양이라 제외하고 동일 도형만 비교한다.
        Specs.filter { it.id != "s120x60r40" }.forEach {
            val d = cornerDiff(img, native, it)
            assertTrue(d.first <= 2.0, "${it.id} UIKit mean ${d.first}")
        }
    }

    @Test
    fun smoothingZeroIsPlainRoundedRect() {
        val img = render { ContinuousRoundedShape(it.r.dp, smoothing = 0f) }
        val ref = render { RoundedCornerShape(it.r.dp) }
        Specs.forEach { assertTrue(cornerDiff(img, ref, it).first <= 0.6, "${it.id} ${cornerDiff(img, ref, it)}") }
    }

    @Test
    fun rtlMirrorsPerCornerRadii() {
        val shapeOf = { s: Spec -> ContinuousRoundedShape(topStart = (s.r * 2).coerceAtMost(s.h / 2).dp, topEnd = 0.dp, bottomEnd = s.r.dp, bottomStart = 0.dp) }
        val ltr = render(LayoutDirection.Ltr, shapeOf)
        val rtl = render(LayoutDirection.Rtl, shapeOf)
        val s = Specs[3]
        val left = s.x * 3; val right = (s.x + s.w) * 3 - 1; val top = s.y * 3
        assertTrue(lum(ltr, left, top) > 200 && lum(ltr, right, top) < 30, "LTR 좌상 둥글고 우상 직각")
        assertTrue(lum(rtl, right, top) > 200 && lum(rtl, left, top) < 30, "RTL 우상 둥글고 좌상 직각")
    }

    @Test
    fun oversizedRadiusStaysInsideBounds() {
        val img = render { ContinuousRoundedShape(500.dp) }
        val s = Specs[5]
        assertTrue(lum(img, s.x * 3 + 2, s.y * 3 + 2) > 200)
        assertTrue(lum(img, (s.x + s.w / 2) * 3, (s.y + s.h / 2) * 3) < 30)
        assertTrue(lum(img, (s.x + s.w / 2) * 3, s.y * 3 + 1) < 60, "상단 중앙은 채워져야 함")
    }

    @Test
    fun concentricSubtractsPaddingAndClampsAtZero() {
        assertEquals(18.dp, concentric(26.dp, 8.dp))
        assertEquals(0.dp, concentric(4.dp, 8.dp))
    }
}
