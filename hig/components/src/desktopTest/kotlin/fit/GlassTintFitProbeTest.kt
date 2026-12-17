package fit

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.action.HigBackButton
import io.tedd.cmp.hig.components.action.HigButton
import io.tedd.cmp.hig.components.action.HigButtonRole
import io.tedd.cmp.hig.components.action.HigButtonSize
import io.tedd.cmp.hig.components.action.HigButtonStyle
import io.tedd.cmp.hig.components.action.HigIconButton
import io.tedd.cmp.hig.components.foundation.HigGlassContainer
import io.tedd.cmp.hig.components.foundation.HigGlassTint
import io.tedd.cmp.hig.components.foundation.HigScaffold
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.higAnchor
import io.tedd.cmp.hig.components.foundation.rememberHigAnchor
import io.tedd.cmp.hig.components.glass.GlassPresets
import io.tedd.cmp.hig.components.glass.GlassTintPreset
import io.tedd.cmp.hig.components.glass.GlassTintTables
import io.tedd.cmp.hig.components.input.HigSearchField
import io.tedd.cmp.hig.components.navigation.HigNavBarButton
import io.tedd.cmp.hig.components.navigation.HigNavBarGroup
import io.tedd.cmp.hig.components.navigation.HigNavigationBar
import io.tedd.cmp.hig.components.navigation.HigSearchTab
import io.tedd.cmp.hig.components.navigation.HigTabBar
import io.tedd.cmp.hig.components.navigation.HigToolbar
import io.tedd.cmp.hig.components.navigation.TitleDisplayMode
import io.tedd.cmp.hig.components.presentation.HigAlert
import io.tedd.cmp.hig.components.presentation.HigConfirmationDialog
import io.tedd.cmp.hig.components.presentation.HigMenu
import io.tedd.cmp.hig.components.presentation.HigPopover
import io.tedd.cmp.hig.components.presentation.HigSheet
import io.tedd.cmp.hig.components.presentation.HigSheetState
import io.tedd.cmp.hig.components.presentation.PopoverCompactAdaptation
import io.tedd.cmp.hig.components.presentation.SheetDetent
import io.tedd.cmp.hig.icons.HigIcons
import java.io.File
import javax.imageio.ImageIO
import java.io.ByteArrayInputStream
import org.jetbrains.skia.EncodedImageFormat
import snapshot.SnapshotInter
import org.junit.Assume
import kotlin.test.Test

/**
 * 틴트 강도 밝기 아핀(GlassTintTables)의 렌더 직접 최소화 재적합 하네스(기본 실행에서는 건너뜀).
 * `tools/fit_tint.py --probe-inputs DIR` 로 만든 DIR 을 `-PfitTint=DIR` 로 넘겨 실행하면, 흰·검정 고정점 제약 아래 앵커별 k 를 우리 렌더에서 찾아 DIR/opt_out.csv 에 기록한다.
 */
class GlassTintFitProbeTest {
    private val dir: File? = System.getProperty("fitTint")?.let(::File)
    private val rectsFile by lazy { File(System.getProperty("hig.goldenDir")).parentFile.resolve("ios-native/glass_tint_272_rects.txt") }

    @Composable
    private fun Patches() {
        Box(Modifier.fillMaxSize().drawBehind {
            val rh = size.height / 4
            fun c(r: Int, g: Int, b: Int) = Color(red = r / 255f, green = g / 255f, blue = b / 255f)
            val rows = listOf(
                listOf(c(0, 0, 0), c(128, 128, 128), c(255, 255, 255)),
                listOf(c(0, 255, 0), c(0, 0, 255), c(255, 255, 0)),
                listOf(c(0, 0, 0), c(255, 255, 255)),
                listOf(c(255, 0, 0), c(0, 255, 255), c(255, 0, 255)),
            )
            rows.forEachIndexed { i, row ->
                row.forEachIndexed { j, col ->
                    drawRect(col, Offset(size.width * j / row.size, rh * i), Size(size.width / row.size + 1f, rh + 1f))
                }
            }
        })
    }

    private val insets = WindowInsets(bottom = 34.dp)

    @Composable
    private fun SceneContent(scene: String) {
        when (scene) {
            "glasspress" -> HigGlassContainer({ Patches() }, Modifier.fillMaxSize()) {
                HigButton({}, Modifier.offset(40.dp, 197.dp).width(120.dp), style = HigButtonStyle.Glass, size = HigButtonSize.Large) { HigText("Button") }
                HigButton({}, Modifier.offset(220.dp, 197.dp).width(120.dp), style = HigButtonStyle.ProminentGlass, size = HigButtonSize.Large) { HigText("Button") }
                HigIconButton({}, HigIcons.Plus, "p", Modifier.offset(40.dp, 300.dp), style = HigButtonStyle.Glass, size = HigButtonSize.Large)
                HigIconButton({}, HigIcons.Plus, "p", Modifier.offset(120.dp, 300.dp), style = HigButtonStyle.ProminentGlass, size = HigButtonSize.Large)
            }
            "tabbar" -> HigScaffold(bottomBar = {
                HigTabBar(0, {}, searchTab = HigSearchTab(), windowInsets = insets) {
                    item(HigIcons.Home, HigIcons.HomeFilled, "Home")
                    item(HigIcons.Search, "Explore", badge = "3")
                    item(HigIcons.Bell, HigIcons.BellFilled, "Alerts")
                }
            }, contentWindowInsets = insets) { Patches() }
            "toolbar" -> HigScaffold(bottomBar = {
                HigToolbar(windowInsets = insets) {
                    group { button(HigIcons.Share, "Share") {} }
                    spacer()
                    title("12 items")
                    spacer()
                    group(true) { button(HigIcons.Delete, "Delete") {} }
                }
            }, contentWindowInsets = insets) { Patches() }
            "searchfield" -> HigGlassContainer({ Patches() }, Modifier.fillMaxSize()) {
                HigSearchField(TextFieldState(), Modifier.offset(16.dp, 520.dp).width(370.dp))
            }
            "navbar.collapsed" -> HigScaffold(topBar = {
                HigNavigationBar(
                    "Photos", displayMode = TitleDisplayMode.Inline, windowInsets = WindowInsets(top = 62.dp),
                    leading = { HigBackButton({}) },
                    trailing = { HigNavBarGroup { HigNavBarButton(HigIcons.Plus, "Add", {}) } },
                )
            }) { Patches() }
            "sheet" -> { Patches(); val st = remember { HigSheetState(SheetDetent.Medium) }
                HigSheet(st, {}, topInset = 62.dp) { HigText("Sheet", Modifier.padding(top = 26.dp)) }
                LaunchedEffect(Unit) { while (st.metrics == null) withFrameNanos { }; withFrameNanos { }; st.jumpTo(SheetDetent.Medium) } }
            "popover" -> { Patches(); val anchor = rememberHigAnchor()
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Box(Modifier.size(80.dp, 32.dp).higAnchor(anchor)) }
                HigPopover(true, {}, anchor, compactAdaptation = PopoverCompactAdaptation.Popover) { HigText("The arrow points to the anchor.", Modifier.padding(16.dp)) } }
            "alert" -> { Patches(); HigAlert(true, {}, "Save changes?", "Your edits will be lost if you do not save them.") { action("Cancel", HigButtonRole.Cancel); action("Save") } }
            "confirmation" -> { Patches(); HigConfirmationDialog(true, {}, "Manage photo", "Choose an action.") { action("Copy"); action("Delete", HigButtonRole.Destructive); action("Cancel", HigButtonRole.Cancel) } }
            "menu" -> { Patches(); val anchor = rememberHigAnchor()
                Box(Modifier.padding(start = 20.dp, top = 380.dp).size(88.dp, 44.dp).then(anchor.modifier))
                HigMenu(true, {}, anchor) {
                    section("Manage photo") { item("Share", icon = HigIcons.Share) {}; item("Unavailable", enabled = false) {} }
                    section { item("Delete", icon = HigIcons.Delete, role = HigButtonRole.Destructive) {} }
                } }
            else -> error(scene)
        }
    }

    private fun render(scene: String, dark: Boolean, step: Int): java.awt.image.BufferedImage {
        System.setProperty("java.awt.headless", "true")
        val panel = scene in setOf("sheet", "popover", "alert", "confirmation", "menu")
        val ms = 1_000_000L
        val frames = if (panel) longArrayOf(75 * ms, 150 * ms, 225 * ms, 300 * ms, 375 * ms, 450 * ms, 525 * ms, 600 * ms, 1500 * ms, 2500 * ms, 3000 * ms, 3016 * ms, 3033 * ms, 3050 * ms)
        else longArrayOf(17 * ms, 33 * ms, 50 * ms, 67 * ms, 500 * ms, 1000 * ms, 1017 * ms, 1033 * ms)
        val sc = ImageComposeScene(width = 402, height = 874, density = Density(1f)) {
            HigTheme(darkTheme = dark, fontFamily = SnapshotInter, hapticsEnabled = false, glassTint = HigGlassTint.Amount(step / 20f)) { SceneContent(scene) }
        }
        val png = try {
            frames.dropLast(1).forEach { sc.render(it) }
            sc.render(frames.last()).encodeToData(EncodedImageFormat.PNG).let(::checkNotNull).bytes
        } finally { sc.close(); snapshot.resetGlassZeroLag() }
        return ImageIO.read(ByteArrayInputStream(png))
    }

    private fun cellClass(xPt: Double, yPt: Double): Int {
        val rh = 874.0 / 4
        val row = (yPt / rh).toInt().coerceIn(0, 3)
        val n = if (row == 2) 2 else 3
        val col = (xPt / 402.0 * n).toInt().coerceIn(0, n - 1)
        return 1 + row * 3 + col
    }

    private val presetScenes = mapOf(
        GlassTintPreset.Button to mapOf("glasspress" to listOf("glass", "glassIcon"), "toolbar" to listOf("share", "title", "trash"), "navbar.collapsed" to listOf("back", "plus")),
        GlassTintPreset.TabBar to mapOf("tabbar" to listOf("platter")),
        GlassTintPreset.Search to mapOf("searchfield" to listOf("stf")),
        GlassTintPreset.Panel to mapOf("menu" to listOf("panel"), "alert" to listOf("panel")),
        GlassTintPreset.Sheet to mapOf("sheet" to listOf("panel")),
        GlassTintPreset.Popover to mapOf("popover" to listOf("panel")),
        GlassTintPreset.Dialog to mapOf("confirmation" to listOf("panel")),
    )

    @Suppress("UNCHECKED_CAST")
    private fun field(name: String) = GlassTintTables::class.java.getDeclaredField(name).also { it.isAccessible = true }.get(null) as Array<FloatArray>

    private fun clearCaches() {
        GlassPresets::class.java.declaredFields.forEach { f ->
            f.isAccessible = true
            val v = f.get(GlassPresets)
            if (f.name.endsWith("Steps") || f.name.endsWith("StepCache")) {
                when (v) {
                    is Array<*> -> java.util.Arrays.fill(v as Array<Any?>, null)
                    is HashMap<*, *> -> v.clear()
                }
            }
        }
    }

    private fun cells(img: java.awt.image.BufferedImage, scale: Double, x: Double, y: Double, w: Double, h: Double): Map<String, DoubleArray> {
        val sums = Array(13) { DoubleArray(3) }; val cnt = IntArray(13)
        val x0 = (x * scale).toInt(); val y0 = (y * scale).toInt(); val x1 = ((x + w) * scale).toInt(); val y1 = ((y + h) * scale).toInt()
        for (py in y0 until minOf(y1, img.height)) for (px in x0 until minOf(x1, img.width)) {
            val p = img.getRGB(px, py); val c = cellClass(px / scale, py / scale)
            sums[c][0] += ((p shr 16) and 0xFF).toDouble(); sums[c][1] += ((p shr 8) and 0xFF).toDouble(); sums[c][2] += (p and 0xFF).toDouble(); cnt[c]++
        }
        return (1..12).filter { cnt[it] > 0 }.associate { "c" + (it - 1) to doubleArrayOf(sums[it][0] / cnt[it], sums[it][1] / cnt[it], sums[it][2] / cnt[it], cnt[it] / (scale * scale)) }
    }

    @Test fun verify() {
        Assume.assumeTrue("-PfitTint 미지정", dir != null)
        val dir = checkNotNull(dir)
        val rects = rectsFile.readLines().filter { it.isNotBlank() }.map { it.split(",") }
        val out = File(dir, "verify_out.csv").also { it.delete() }
        for (scene in listOf("alert", "confirmation", "menu")) for (mode in listOf("light", "dark")) for (step in listOf(0, 5, 10, 15, 20)) {
            val img = render(scene, mode == "dark", step)
            for (r in rects.filter { it[0] == scene }) {
                val c = cells(img, 1.0, r[6].toDouble(), r[7].toDouble(), r[8].toDouble(), r[9].toDouble()).values
                val n = c.sumOf { it[3] }
                out.appendText("$scene,$mode,$step,${r[1]},${(0..2).joinToString(",") { ch -> (c.sumOf { it[ch] * it[3] } / n).toString() }}\n")
            }
        }
    }

    @Test fun optimize() {
        Assume.assumeTrue("-PfitTint 미지정", dir != null)
        val dir = checkNotNull(dir)
        val rects = rectsFile.readLines().filter { it.isNotBlank() }.map { it.split(",") }
        val ios = HashMap<String, DoubleArray>()
        File(dir, "out_ios.csv").readLines().filter { it.isNotBlank() }.forEach { l ->
            val p = l.split(","); if (p[4] != "all") ios["${p[0]},${p[1]},${p[2]},${p[3]},${p[4]}"] = doubleArrayOf(p[5].toDouble(), p[6].toDouble(), p[7].toDouble(), p[8].toDouble())
        }
        val outFile = File(dir, "opt_out.csv")
        val init = File(dir, "init.csv").readLines().filter { it.isNotBlank() }.map { it.split(",") }
        fun renderCells(scene: String, dark: Boolean, step: Int, eids: List<String>): Map<String, Map<String, DoubleArray>> {
            val img = render(scene, dark, step)
            return eids.associateWith { e ->
                val r = rects.first { it[0] == scene && it[1] == e }
                cells(img, 1.0, r[6].toDouble(), r[7].toDouble(), r[8].toDouble(), r[9].toDouble())
            }
        }
        val base = HashMap<String, Map<String, DoubleArray>>()
        fun baseOf(scene: String, mode: String, eids: List<String>, key: String) = base.getOrPut(key) { renderCells(scene, mode == "dark", 10, eids).flatMap { (e, m) -> m.map { (c, v) -> "$e,$c" to v } }.toMap() }
        for (line in init) {
            val (pName, mode, stepS, k0S, b0S) = line
            val preset = GlassTintPreset.valueOf(pName); val step = stepS.toInt(); val dark = mode == "dark"
            val scenes = presetScenes.getValue(preset)
            val slope = field(if (dark) "slopeDark" else "slopeLight")[preset.ordinal]
            val icpt = field(if (dark) "interceptDark" else "interceptLight")[preset.ordinal]
            val memo = HashMap<String, Double>()
            fun obj(k: Double, b: Double): Double = memo.getOrPut("%.4f,%.3f".format(k, b)) {
                slope[step] = k.toFloat(); icpt[step] = (b / 255.0).toFloat(); clearCaches()
                var sum = 0.0
                for ((scene, eids) in scenes) {
                    val o10 = baseOf(scene, mode, eids, "$scene,$mode")
                    val cur = renderCells(scene, dark, step, eids)
                    for ((e, m) in cur) for ((c, v) in m) {
                        val b10 = o10["$e,$c"] ?: continue
                        val it = ios["$scene,$mode,$step,$e,$c"] ?: continue; val i10 = ios["$scene,$mode,10,$e,$c"] ?: continue
                        if (b10[3] < 100 || v[3] < 100 || it[3] < 100 || i10[3] < 100) continue
                        for (ch in 0..2) { val d = (v[ch] - b10[ch]) - (it[ch] - i10[ch]); sum += d * d }
                    }
                }
                sum
            }
            val origK = slope[step]; val origB = icpt[step]
            fun c(k: Double) = obj(k, if (dark) 0.0 else (1.0 - k) * 255.0)
            val kPrev = File(dir, "prev.csv").readLines().first { it.startsWith("$pName,$mode,$step,") }.split(",")[3].toDouble()
            val grid = generateSequence(0.05) { it + 0.05 }.takeWhile { it <= 1.6001 }.toList()
            val sse = grid.associateWith { c(it) }
            val minSse = sse.values.min()
            val tol = minSse * 0.01 + 1.0
            var k = sse.filter { it.value <= minSse + tol }.keys.minBy { Math.abs(it - kPrev) }
            var best = sse.getValue(k)
            var dk = 0.025
            while (dk >= 0.003) {
                var moved = false
                for (nk in listOf(k + dk, k - dk)) { if (nk < 0.05 || nk > 1.6) continue; val v = c(nk); if (v < best - tol * 0.1) { best = v; k = nk; moved = true } }
                if (!moved) dk /= 2
            }
            slope[step] = origK; icpt[step] = origB; clearCaches()
            val b = if (dark) 0.0 else (1.0 - k) * 255.0
            outFile.appendText("$pName,$mode,$step,$k,$b,$best,${memo.size}\n")
        }
    }
}
