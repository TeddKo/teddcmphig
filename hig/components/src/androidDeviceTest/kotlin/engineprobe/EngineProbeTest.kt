@file:OptIn(io.tedd.cmp.hig.glass.ExperimentalGlassApi::class)

package io.tedd.cmp.hig.components.engineprobe

import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.tedd.cmp.hig.glass.debug.Counts
import io.tedd.cmp.hig.glass.debug.GlassDebug
import io.tedd.cmp.hig.glass.debug.NoCounters
import io.tedd.cmp.hig.glass.debug.RecordingGlassCounters
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.model.BodyEffects
import io.tedd.cmp.hig.glass.model.GlassSources
import io.tedd.cmp.hig.glass.model.GlassSpec
import io.tedd.cmp.hig.glass.model.Lens
import io.tedd.cmp.hig.glass.model.SourceLayer
import io.tedd.cmp.hig.glass.node.ProvideGlassWindow
import io.tedd.cmp.hig.glass.node.glass
import io.tedd.cmp.hig.glass.node.rememberGlassWindowHold
import io.tedd.cmp.hig.glass.snapshot.GlassWindowHold
import io.tedd.cmp.hig.glass.snapshot.HoldToken
import io.tedd.cmp.hig.glass.source.glassSource
import io.tedd.cmp.hig.glass.source.rememberGlassSource
import io.tedd.cmp.hig.components.glassshot.GlassShotActivity
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.ceil

private const val GlassX = 200
private const val GlassY = 700
private const val CapsuleRadius = 1024f

private val BaseColor = Color(red = 1f, green = 1f, blue = 1f)
private val CellA = Color(red = 0.96f, green = 0.55f, blue = 0.12f)
private val CellB = Color(red = 0.15f, green = 0.62f, blue = 0.68f)
private val CellA2 = Color(red = 0.55f, green = 0.2f, blue = 0.75f)
private val CellB2 = Color(red = 0.85f, green = 0.85f, blue = 0.2f)
private val LineColor = Color(red = 0.05f, green = 0.05f, blue = 0.1f)
private val InkColor = Color(red = 0f, green = 0f, blue = 0f)
private val MarkerColor = Color(red = 1f, green = 0f, blue = 0f)

private const val Cell = 8f
private const val GridStep = 40f
private const val PatternTop = 250f
private const val PatternBottom = 1700f

private const val StripeA = 500f
private const val StripeB = 900f
private const val StripeWidth = 10f

private fun DrawScope.pattern(variant: Int, measurer: TextMeasurer) {
    drawRect(BaseColor, Offset.Zero, size)
    if (variant == 2) {
        drawRect(InkColor, Offset(StripeA, 0f), Size(StripeWidth, size.height))
        drawRect(InkColor, Offset(StripeB, 0f), Size(StripeWidth, size.height))
        return
    }
    val a = if (variant == 0) CellA else CellA2
    val b = if (variant == 0) CellB else CellB2
    val top = PatternTop
    val bottom = minOf(PatternBottom, size.height)
    val cols = ceil(size.width / Cell).toInt()
    val rows = ceil((bottom - top) / Cell).toInt()
    for (r in 0 until rows) for (c in 0 until cols) {
        drawRect(if ((r + c) % 2 == 0) a else b, Offset(c * Cell, top + r * Cell), Size(Cell, Cell))
    }
    var x = 0f
    while (x < size.width) {
        drawRect(LineColor, Offset(x, top), Size(2f, bottom - top))
        x += GridStep
    }
    var y = top
    while (y < bottom) {
        drawRect(LineColor, Offset(0f, y), Size(size.width, 2f))
        y += GridStep
    }
    drawLine(LineColor, Offset(0f, top), Offset(size.width, bottom), strokeWidth = 3f)
    var row = 0
    var ty = 380f
    while (ty < 1500f) {
        drawText(measurer, "Tab $row row 8  Home Explore Alerts  HIG", Offset(30f, ty), TextStyle(fontSize = 26.sp, color = InkColor))
        row++
        ty += 74f
    }
}

private class Case(
    val name: String,
    val pi: Float,
    val scale: Float,
    val layoutDx: Int,
    val translationX: Float,
    val variant: Int,
    val held: Boolean,
)

/**
 * 엔진 단독 렌즈 정확도 측정. hig 컴포넌트 없이 알려진 고주파 패턴 소스 하나와 캡슐 글래스 하나만 쓰고,
 * 케이스마다 화면 화소를 PNG 로, 글래스 배치 값을 meta.csv 로 `/data/local/tmp/engine-probe` 에 남긴다. 판정은 호스트 스크립트가 한다.
 */
@RunWith(AndroidJUnit4::class)
class EngineProbeTest {
    @get:Rule val rule = createAndroidComposeRule<GlassShotActivity>()

    private val counters = RecordingGlassCounters()
    private val instr get() = InstrumentationRegistry.getInstrumentation()
    private var show by mutableStateOf(false)
    private var pi by mutableFloatStateOf(0f)
    private var scale by mutableFloatStateOf(1f)
    private var layoutDx by mutableIntStateOf(0)
    private var translationX by mutableFloatStateOf(0f)
    private var variant by mutableIntStateOf(0)
    private var preset by mutableIntStateOf(0)
    private var useHold by mutableStateOf(false)
    private var holdRef: GlassWindowHold? = null
    private var drive by mutableStateOf(false)
    private var reachLimited by mutableStateOf(false)
    private val outDir = File(instr.targetContext.getExternalFilesDir("engine-probe"), "").also { it.mkdirs() }
    private val meta = StringBuilder()

    @After fun restore() { GlassDebug.counters = NoCounters }

    private fun specFor(p: Float): GlassSpec {
        val chip = preset == 0
        val depth = if (chip) 10f else 5f
        val amount = if (chip) 14f else 10f
        return GlassSpec(
            CornerRadii(CapsuleRadius, CapsuleRadius, CapsuleRadius, CapsuleRadius),
            BodyEffects(null, 0f, Lens(depth * p, amount * p, 0f, true)),
            null,
            null,
            null,
        )
    }

    private fun shell(cmd: String) {
        ParcelFileDescriptor.AutoCloseInputStream(instr.uiAutomation.executeShellCommand(cmd)).use { it.readBytes() }
    }

    private fun buckets(): Map<String, Counts> {
        var m: Map<String, Counts> = emptyMap()
        rule.runOnUiThread { m = counters.snapshotBuckets() }
        return m
    }

    private fun settle() {
        rule.waitForIdle()
        var prev: Map<String, Counts>? = null
        var stable = 0
        rule.waitUntil(8_000L) {
            val now = buckets()
            stable = if (now == prev) stable + 1 else 0
            prev = now
            stable >= 12
        }
        Thread.sleep(300)
        rule.waitForIdle()
    }

    private fun capture(name: String, c: Case?) {
        val bmp = rule.onRoot().captureToImage().asAndroidBitmap()
        val copy = bmp.copy(Bitmap.Config.ARGB_8888, false)
        File(outDir, "$name.png").outputStream().use { copy.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val d = rule.activity.resources.displayMetrics.density
        val snaps = buckets().values.sumOf { it.snapshots }
        meta.append("$name,${if (c == null) 0 else 1},${c?.pi ?: 0f},${c?.scale ?: 1f},${c?.layoutDx ?: 0},${c?.translationX ?: 0f},${c?.variant ?: 0},$preset,$d,$snaps,${copy.width},${copy.height}\n")
    }

    private fun apply(c: Case) {
        rule.runOnUiThread {
            pi = c.pi
            scale = c.scale
            layoutDx = c.layoutDx
            translationX = c.translationX
            variant = c.variant
        }
    }

    private fun run(prefix: String, c: Case) {
        apply(c)
        settle()
        capture("${prefix}_${c.name}", c)
    }

    private fun scene() {
        GlassDebug.counters = counters
        rule.runOnUiThread { rule.activity.window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
        rule.setContent {
            ProvideGlassWindow {
                val measurer = rememberTextMeasurer()
                val source = rememberGlassSource(BaseColor)
                val hold = rememberGlassWindowHold()
                holdRef = hold
                val sources = androidx.compose.runtime.remember(source) { GlassSources(listOf(SourceLayer(source, null)), BaseColor) }
                val density = LocalDensity.current.density
                Box(Modifier.fillMaxSize()) {
                    Box(Modifier.fillMaxSize().glassSource(source).drawBehind { pattern(variant, measurer) })
                    if (show) {
                        val w = if (preset == 0) 336f else 210f
                        val h = if (preset == 0) 196f else 126f
                        Box(
                            Modifier
                                .offset { IntOffset(GlassX + layoutDx, GlassY) }
                                .size((w / density).dp, (h / density).dp)
                                .glass(
                                    sources = sources,
                                    progress = { pi },
                                    spec = { p -> specFor(p) },
                                    layerBlock = {
                                        scaleX = scale
                                        scaleY = scale
                                        this.translationX = this@EngineProbeTest.translationX
                                    },
                                    reach = if (reachLimited) ({ Rect(GlassX.toFloat(), GlassY.toFloat(), GlassX + w, GlassY + h) }) else null,
                                    hold = if (useHold) hold else null,
                                    front = if (variant == 2) ({ drawRect(MarkerColor, Offset.Zero, Size(size.width, 8f)) }) else null,
                                ),
                        )
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    private fun flush(tag: String) {
        File(outDir, "meta_$tag.csv").writeText(meta.toString())
        runCatching {
            shell("mkdir -p /data/local/tmp/engine-probe")
            shell("cp -r ${outDir.absolutePath}/. /data/local/tmp/engine-probe/")
        }
    }

    private fun suite(prefix: String, withReach: Boolean) {
        scene()
        rule.runOnUiThread { preset = if (prefix.startsWith("chip")) 0 else 1; show = false; reachLimited = withReach }
        settle()
        capture("${prefix}_bare_A", null)
        rule.runOnUiThread { variant = 1 }
        settle()
        capture("${prefix}_bare_B", null)
        rule.runOnUiThread { variant = 0; show = true }
        run(prefix, Case("rest", 0f, 1f, 0, 0f, 0, false))
        run(prefix, Case("p1", 1f, 1f, 0, 0f, 0, false))
        run(prefix, Case("p1s", 1f, 1.15f, 0, 0f, 0, false))
        run(prefix, Case("p050", 0.5f, 1.075f, 0, 0f, 0, false))
        run(prefix, Case("p025", 0.25f, 1.04f, 0, 0f, 0, false))
        run(prefix, Case("p075", 0.75f, 1.11f, 0, 0f, 0, false))
        rule.runOnUiThread { useHold = true }
        run(prefix, Case("h_p1", 1f, 1f, 0, 0f, 0, true))
        var token: HoldToken? = null
        rule.runOnUiThread { token = holdRef?.press() }
        for (dx in intArrayOf(23, 61, 137, 260)) run(prefix, Case("drag_dx$dx", 1f, 1f, dx, 0f, 0, true))
        run(prefix, Case("drag_tx53", 1f, 1f, 0, 53.5f, 0, true))
        run(prefix, Case("drag_dx61_s", 1f, 1.15f, 61, 0f, 0, true))
        run(prefix, Case("drag_dx137_tx40", 1f, 1.15f, 137, 40.5f, 0, true))
        run(prefix, Case("stale_held", 1f, 1f, 137, 0f, 1, true))
        rule.runOnUiThread { token?.release() }
        settle()
        capture("${prefix}_stale_released", Case("stale_released", 1f, 1f, 137, 0f, 1, false))
        rule.runOnUiThread { useHold = false }
        run(prefix, Case("free_B_rest", 0f, 1f, 137, 0f, 0, false))
        flush(prefix)
    }


    private fun begin(prefix: String, p: Int) {
        scene()
        rule.runOnUiThread { preset = p; show = false; reachLimited = false; variant = 0 }
        settle()
        capture("${prefix}_bare_A", null)
        rule.runOnUiThread { variant = 1 }
        settle()
        capture("${prefix}_bare_B", null)
        rule.runOnUiThread { variant = 0; show = true; useHold = true }
        settle()
    }

    private fun quick(name: String, c: Case) {
        apply(c)
        rule.waitForIdle()
        Thread.sleep(45)
        capture(name, c)
    }

    @Test fun releaseSequence() {
        begin("rel", 0)
        run("rel", Case("held", 1f, 1.15f, 137, 0f, 0, true))
        var token: HoldToken? = null
        rule.runOnUiThread { token = holdRef?.press() }
        rule.runOnUiThread { token?.release() }
        for (k in 0..16) {
            val p = 1f - k / 16f
            quick("rel_f${k.toString().padStart(2, '0')}", Case("f$k", p, 1f + 0.15f * p, 137, 0f, 0, false))
        }
        settle()
        capture("rel_end", Case("end", 0f, 1f, 137, 0f, 0, false))
        flush("rel")
    }

    @Test fun pressAfterChange() {
        begin("pac", 0)
        run("pac", Case("p1", 1f, 1f, 137, 0f, 0, false))
        var token: HoldToken? = null
        rule.runOnUiThread {
            variant = 1
            token = holdRef?.press()
        }
        settle()
        capture("pac_changed_then_held", Case("changed_then_held", 1f, 1f, 137, 0f, 1, true))
        rule.runOnUiThread { token?.release() }
        settle()
        capture("pac_released", Case("released", 1f, 1f, 137, 0f, 1, false))
        flush("pac")
    }

    private fun startDrive() {
        val choreographer = android.view.Choreographer.getInstance()
        var t0 = 0L
        val callback = object : android.view.Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!drive) return
                if (t0 == 0L) t0 = frameTimeNanos
                val sec = (frameTimeNanos - t0) / 1_000_000_000f
                layoutDx = (350f * kotlin.math.sin(sec * 2.2f)).toInt() + 350
                choreographer.postFrameCallback(this)
            }
        }
        choreographer.postFrameCallback(callback)
    }

    private fun shellText(cmd: String): String =
        ParcelFileDescriptor.AutoCloseInputStream(instr.uiAutomation.executeShellCommand(cmd)).use { String(it.readBytes()) }

    /**
     * 3 초 글래스 드래그. 줄무늬 소스 위를 레이아웃 오프셋으로 좌우 왕복하며 화면 녹화와 gfxinfo 를 남긴다.
     * 글래스 안쪽 항등 구간의 줄무늬가 글래스 밖 줄무늬와 같은 x 에 있으면 같은 프레임 합성이다.
     */
    @Test fun dragFrames() {
        begin("drag", 0)
        rule.runOnUiThread { variant = 2; pi = 1f; useHold = false }
        settle()
        capture("drag_bare_stripes", null)
        shell("mkdir -p /data/local/tmp/engine-probe")
        val pkg = instr.targetContext.packageName
        shell("dumpsys gfxinfo $pkg reset")
        val rec = instr.uiAutomation.executeShellCommand("screenrecord --size 1440x3040 --bit-rate 24000000 --time-limit 6 /data/local/tmp/engine-probe/drag.mp4")
        Thread.sleep(1200)
        rule.runOnUiThread { drive = true; startDrive() }
        Thread.sleep(3000)
        rule.runOnUiThread { drive = false }
        File(outDir, "gfx.txt").writeText(shellText("dumpsys gfxinfo $pkg"))
        ParcelFileDescriptor.AutoCloseInputStream(rec).use { it.readBytes() }
        flush("drag")
        shell("cp ${outDir.absolutePath}/gfx.txt /data/local/tmp/engine-probe/gfx.txt")
    }

    /** 3 초 드래그 동안의 `dumpsys gfxinfo` 만 남긴다. 화면 녹화 없이 프레임 시간만 잰다. */
    @Test fun dragGfx() {
        begin("gfx", 0)
        rule.runOnUiThread { variant = 2; pi = 1f; useHold = false }
        settle()
        val pkg = instr.targetContext.packageName
        shell("dumpsys gfxinfo $pkg reset")
        rule.runOnUiThread { drive = true; startDrive() }
        Thread.sleep(3000)
        rule.runOnUiThread { drive = false }
        File(outDir, "gfx_gl.txt").writeText(shellText("dumpsys gfxinfo $pkg"))
        shell("mkdir -p /data/local/tmp/engine-probe")
        shell("cp ${outDir.absolutePath}/gfx_gl.txt /data/local/tmp/engine-probe/gfx_gl.txt")
    }

    @Test fun chipSuite() = suite("chip", false)

    @Test fun thumbSuite() = suite("thumb", false)

    @Test fun chipReachLimited() = suite("chipreach", true)
}
