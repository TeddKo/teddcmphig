package snapshot

import androidx.compose.runtime.Composable
import androidx.compose.ui.ComposeUiFlags
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.useLegacyRenderNodeLayers
import androidx.compose.ui.text.platform.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import javax.imageio.ImageIO
import org.jetbrains.skia.EncodedImageFormat

/** 스냅샷 전용 Inter(OFL). 시스템 글꼴 의존을 없애 머신 간 결정성을 확보. */
val SnapshotInter: FontFamily = FontFamily(
    Font("Inter-Regular", resource("fonts/Inter-Regular.ttf"), FontWeight.Normal),
    Font("Inter-Bold", resource("fonts/Inter-Bold.ttf"), FontWeight.Bold),
)

private fun resource(path: String): ByteArray =
    checkNotNull(object {}.javaClass.classLoader.getResourceAsStream(path)) { "missing test resource $path" }.use { it.readBytes() }

/** 레거시 렌더 노드 레이어 플래그를 기본값으로 되돌린다([snapshot] 은 자동). */
@OptIn(ExperimentalComposeUiApi::class)
fun resetGlassZeroLag() { ComposeUiFlags.useLegacyRenderNodeLayers = false }

/** 채널 차 허용치(0-255)와 허용 불일치 픽셀 비율. 같은 머신·같은 Skia 면 사실상 동일. */
const val CHANNEL_TOLERANCE = 2
const val MAX_DIFF_PIXEL_RATIO = 0.001

/**
 * 헤드리스 렌더 후 goldens/desktop/<id>.png 와 비교. `-PrecordGoldens` 면 기록.
 * [warmupFrames] 는 글래스처럼 다음 프레임에 확정되는 장면용 선렌더 횟수.
 * 실패 시 build/snapshot-reports/<id>/{actual,expected,diff}.png 를 남기고 AssertionError.
 */
fun snapshot(id: String, size: DpSize, density: Float = 3f, warmupFrames: Int = 0, frameNanos: LongArray? = null, content: @Composable () -> Unit) {
    System.setProperty("java.awt.headless", "true")
    val scene = ImageComposeScene(
        width = (size.width.value * density).toInt(),
        height = (size.height.value * density).toInt(),
        density = Density(density),
    ) { content() }
    val png = try {
        repeat(warmupFrames) { scene.render() }
        (frameNanos ?: longArrayOf(System.nanoTime())).let { t -> t.dropLast(1).forEach { scene.render(it) }; scene.render(t.last()) }.encodeToData(EncodedImageFormat.PNG)!!.bytes
    } finally {
        scene.close()
        resetGlassZeroLag()
    }
    val golden = File(System.getProperty("hig.goldenDir"), "$id.png")
    if (System.getProperty("hig.recordGoldens") == "true") {
        golden.parentFile.mkdirs()
        golden.writeBytes(png)
        return
    }
    check(golden.isFile) { "골든 없음: $golden (-PrecordGoldens 로 기록)" }
    val expected = ImageIO.read(golden)
    val actual = ImageIO.read(ByteArrayInputStream(png))
    val report = diff(expected, actual)
    if (report.ok) return
    val dir = File(System.getProperty("hig.reportDir"), id).also { it.mkdirs() }
    File(dir, "actual.png").writeBytes(png)
    golden.copyTo(File(dir, "expected.png"), overwrite = true)
    report.diffImage?.let { ImageIO.write(it, "png", File(dir, "diff.png")) }
    throw AssertionError("스냅샷 불일치 [$id]: ${report.message} -> $dir")
}

private class DiffReport(val ok: Boolean, val message: String, val diffImage: BufferedImage?)

private fun diff(e: BufferedImage, a: BufferedImage): DiffReport {
    if (e.width != a.width || e.height != a.height) {
        return DiffReport(false, "크기 ${e.width}x${e.height} != ${a.width}x${a.height}", null)
    }
    val out = BufferedImage(e.width, e.height, BufferedImage.TYPE_INT_ARGB)
    var bad = 0
    var maxDelta = 0
    for (y in 0 until e.height) for (x in 0 until e.width) {
        val p = e.getRGB(x, y)
        val q = a.getRGB(x, y)
        var d = 0
        for (shift in intArrayOf(0, 8, 16, 24)) {
            d = maxOf(d, Math.abs(((p ushr shift) and 0xFF) - ((q ushr shift) and 0xFF)))
        }
        if (d > maxDelta) maxDelta = d
        if (d > CHANNEL_TOLERANCE) {
            bad++
            out.setRGB(x, y, 0xFFFF0000.toInt())
        } else {
            out.setRGB(x, y, (0x40 shl 24) or (q and 0xFFFFFF))
        }
    }
    val ratio = bad.toDouble() / (e.width * e.height)
    val ok = ratio <= MAX_DIFF_PIXEL_RATIO
    return DiffReport(ok, "다른 픽셀 $bad (${"%.4f".format(ratio * 100)}%), 최대 채널 차 $maxDelta", if (ok) null else out)
}
