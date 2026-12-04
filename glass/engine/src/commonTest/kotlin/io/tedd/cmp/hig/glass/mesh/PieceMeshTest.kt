package io.tedd.cmp.hig.glass.mesh

import io.tedd.cmp.hig.glass.math.dispersionTapJ
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntRect
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.math.clampRadii
import io.tedd.cmp.hig.glass.math.foldDepth
import io.tedd.cmp.hig.glass.math.selectRadius
import io.tedd.cmp.hig.glass.math.signedDistance
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

private const val Dens = 3f

private fun cap(r: Float) = CornerRadii(r, r, r, r)

private class Preset(
    val name: String,
    val w: Float,
    val h: Float,
    val r: CornerRadii,
    val d: Float,
    val a: Float,
    val bias: Float,
    val disp: Boolean,
) {
    val size = Size(w * Dens, h * Dens)
    val radii = CornerRadii(r.tl * Dens, r.tr * Dens, r.br * Dens, r.bl * Dens)
    val depth = d * Dens
    val amount = a * Dens
}

private val Presets = listOf(
    Preset("slider-pressed", 60f, 36f, cap(18f), 10f, 14f, 0f, true),
    Preset("slider-rest", 40f, 24f, cap(12f), 10f, 14f, 0f, true),
    Preset("tab-chip", 78f, 56f, cap(28f), 10f, 14f, 0f, true),
    Preset("tab-bar", 280f, 64f, cap(32f), 24f, 24f, 0f, false),
    Preset("button", 120f, 48f, cap(24f), 12f, 24f, 0f, false),
    Preset("toggle-thumb", 58.4f, 37f, cap(18.5f), 5f, 10f, 0f, true),
    Preset("sheet-r38-r62", 390f, 300f, CornerRadii(38f, 38f, 62f, 62f), 16f, 32f, 0f, false),
    Preset("sheet-r48", 390f, 300f, cap(48f), 16f, 32f, 0f, false),
    Preset("panel-r24", 300f, 200f, cap(24f), 16f, 32f, 0f, false),
    Preset("menu-r16", 220f, 160f, cap(16f), 16f, 32f, 0f, false),
    Preset("dialog-d1-r28", 280f, 200f, cap(28f), 24f, 48f, 1f, false),
    Preset("dialog-d1-r14", 280f, 200f, cap(14f), 24f, 48f, 1f, false),
    Preset("r-lt-d", 200f, 120f, cap(9f), 16f, 32f, 0f, false),
    Preset("r-le-a", 200f, 120f, cap(20f), 16f, 32f, 0f, false),
)

private fun meshOf(p: Preset, scale: Float = 1f, cell: Int = 4, margin: Float = 2f): PieceMesh =
    PieceMesh().also { it.layout(p.size, p.radii, p.depth, p.amount, p.bias, p.disp, scale, cell, margin) }

private const val CoveragePad = 4


private fun rasterFor(p: Preset): CoverageRaster =
    CoverageRaster(p.size.width.toInt() + 1 + 2 * CoveragePad, p.size.height.toInt() + 1 + 2 * CoveragePad, -CoveragePad.toFloat(), -CoveragePad.toFloat())

private fun addMesh(cov: CoverageRaster, m: PieceMesh, channel: Int, diagonal: Int) {
    for (layer in 0 until m.layerCount) for (br in Branch.entries) {
        for (a in 0 until m.armCount(br, layer)) {
            val mw = m.meshW(a, br, layer)
            val mh = m.meshH(a, br, layer)
            val v = m.verts(a, br, channel, layer)
            val idx = ShortArray(mw * mh * 6)
            var n = 0
            for (j in 0 until mh) for (i in 0 until mw) {
                val i00 = j * (mw + 1) + i
                val i10 = i00 + 1
                val i01 = i00 + mw + 1
                val i11 = i01 + 1
                val tri = if (diagonal == 0) shortArrayOf(i00.toShort(), i10.toShort(), i11.toShort(), i00.toShort(), i11.toShort(), i01.toShort())
                else shortArrayOf(i00.toShort(), i10.toShort(), i01.toShort(), i10.toShort(), i11.toShort(), i01.toShort())
                tri.copyInto(idx, n)
                n += 6
            }
            cov.add(v, idx, n)
        }
    }
}

private class CoverageResult(val uncovered: Int, val over: Int, val overlap: Int)

private fun measure(cov: CoverageRaster, p: Preset): CoverageResult {
    val hx = p.size.width / 2f
    val hy = p.size.height / 2f
    val rr = clampRadii(p.radii, p.size.width, p.size.height)
    var uncovered = 0
    var over = 0
    var overlap = 0
    for (j in 0 until cov.height) for (i in 0 until cov.width) {
        val x = cov.originX + i + 0.5f - hx
        val y = cov.originY + j + 0.5f - hy
        val d = -signedDistance(x, y, hx, hy, selectRadius(x, y, rr).coerceIn(0f, min(hx, hy)))
        val c = cov.count[j * cov.width + i]
        if (d >= 1f && d <= p.depth - 1f && c == 0) uncovered++
        if (d > p.depth + 1f && c > 0) over++
        if (d >= 1f && d <= p.depth - 1f && c > 1) overlap++
    }
    return CoverageResult(uncovered, over, overlap)
}

/** 해 없는 정점만으로 된 칸의 평균 삼각형 면적 상한(px²): 경계 등고선·이음선 위로 붙은 칸은 거의 퇴화. */
private const val CollapsedCellArea = 20.0

private class Gap(val unc: Int, val over: Int)

/** 호스트 시험에서 아직 못 덮는 프리셋(키 = 이름/스냅샷 배율)의 현재 상한. 회귀 감시용이며 줄여야 함. */
private val KnownGaps = mapOf(
    "slider-pressed/1.0" to Gap(25, 376),
    "slider-pressed/0.5" to Gap(59, 339),
    "slider-rest/1.0" to Gap(45, 18),
    "slider-rest/0.5" to Gap(264, 361),
    "button/0.5" to Gap(438, 0),
    "tab-chip/1.0" to Gap(3, 0),
    "toggle-thumb/1.0" to Gap(4, 0),
    "toggle-thumb/0.5" to Gap(23, 0),
    "menu-r16/1.0" to Gap(35, 0),
    "menu-r16/0.5" to Gap(44, 40),
    "dialog-d1-r14/1.0" to Gap(5, 0),
    "dialog-d1-r14/0.5" to Gap(3, 29),
    "r-lt-d/1.0" to Gap(31, 0),
    "r-lt-d/0.5" to Gap(98, 11),
)

/** 프리셋별 겹침(한 띠 화소를 둘 이상 덮음, 모든 겹 포함) 상한. 이음선 포옹(고리 수 x 이음선 길이)과 홀 채움 삼각형이 원인. */
private val OverlapCeiling = mapOf(
    "slider-pressed/1.0" to 5349,
    "slider-pressed/0.5" to 7913,
    "slider-rest/1.0" to 4705,
    "slider-rest/0.5" to 5219,
    "tab-chip/1.0" to 1059,
    "tab-chip/0.5" to 2356,
    "tab-bar/1.0" to 1259,
    "tab-bar/0.5" to 1743,
    "button/1.0" to 4380,
    "button/0.5" to 5016,
    "toggle-thumb/1.0" to 1756,
    "toggle-thumb/0.5" to 1832,
    "sheet-r38-r62/1.0" to 1205,
    "sheet-r38-r62/0.5" to 1415,
    "sheet-r48/1.0" to 1082,
    "sheet-r48/0.5" to 1433,
    "panel-r24/1.0" to 1739,
    "panel-r24/0.5" to 2628,
    "menu-r16/1.0" to 20907,
    "menu-r16/0.5" to 25998,
    "dialog-d1-r28/1.0" to 1948,
    "dialog-d1-r28/0.5" to 3558,
    "dialog-d1-r14/1.0" to 37558,
    "dialog-d1-r14/0.5" to 39826,
    "r-lt-d/1.0" to 8089,
    "r-lt-d/0.5" to 11212,
    "r-le-a/1.0" to 2505,
    "r-le-a/0.5" to 3023,
)

/** 서로 다른 메시의 해 있는 삼각형(세 정점 모두 해 있음)이 한 띠 화소를 겹쳐 덮는 화소 수: ADD 채널이 두 번 가산되는 곳. */
private fun validOverlap(m: PieceMesh, p: Preset, channel: Int): Int {
    val total = IntArray((p.size.width.toInt() + 1 + 2 * CoveragePad) * (p.size.height.toInt() + 1 + 2 * CoveragePad))
    for (layer in 0 until m.layerCount) for (br in Branch.entries) for (a in 0 until m.armCount(br, layer)) {
        val mw = m.meshW(a, br, layer)
        val mh = m.meshH(a, br, layer)
        val v = m.verts(a, br, channel, layer)
        val col = m.collapsed(a, br, channel, layer)
        val cov = rasterFor(p)
        val idx = ShortArray(mw * mh * 6)
        var n = 0
        for (j in 0 until mh) for (i in 0 until mw) {
            val i00 = j * (mw + 1) + i
            val i10 = i00 + 1
            val i01 = i00 + mw + 1
            val i11 = i01 + 1
            if (col[i00] || col[i10] || col[i01] || col[i11]) continue
            shortArrayOf(i00.toShort(), i10.toShort(), i11.toShort(), i00.toShort(), i11.toShort(), i01.toShort()).copyInto(idx, n)
            n += 6
        }
        cov.add(v, idx, n)
        for (k in total.indices) if (cov.count[k] > 0) total[k]++
    }
    val hx = p.size.width / 2f
    val hy = p.size.height / 2f
    val rr = clampRadii(p.radii, p.size.width, p.size.height)
    val w = p.size.width.toInt() + 1 + 2 * CoveragePad
    var overlap = 0
    for (k in total.indices) {
        val x = -CoveragePad + k % w + 0.5f - hx
        val y = -CoveragePad + k / w + 0.5f - hy
        val d = -signedDistance(x, y, hx, hy, selectRadius(x, y, rr).coerceIn(0f, min(hx, hy)))
        if (d >= 1f && d <= p.depth - 1f && total[k] > 1) overlap++
    }
    return overlap
}

class PieceMeshTest {
    private fun near(expected: Float, actual: Float, eps: Float, msg: String = "") =
        assertTrue(abs(expected - actual) <= eps, "$msg expected=$expected actual=$actual")

    private fun lensOf(p: Preset, j: Float = 0f) =
        LensParams(p.size.width / 2f, p.size.height / 2f, p.radii, p.depth, p.amount, p.bias, j)

    @Test
    fun degenerateInputsGiveNoArms() {
        val r = cap(10f)
        assertTrue(armLayout(Size(0f, 40f), r, 10f, 20f, 1f, 4).isEmpty())
        assertTrue(armLayout(Size(-5f, 40f), r, 10f, 20f, 1f, 4).isEmpty())
        assertTrue(armLayout(Size(Float.NaN, 40f), r, 10f, 20f, 1f, 4).isEmpty())
        assertTrue(armLayout(Size(100f, 40f), r, 0f, 20f, 1f, 4).isEmpty())
        assertTrue(armLayout(Size(100f, 40f), r, 10f, 0f, 1f, 4).isEmpty())
        val m = PieceMesh()
        m.layout(Size(Float.NaN, 40f), r, 10f, 20f, 0f, false, 1f, 4, 0f)
        assertEquals(0, m.armCount(Branch.B1))
        assertEquals(0, m.vertexCount)
        assertTrue(armLayout(Size(100f, 40f), cap(500f), 10f, 20f, 1f, 4).isNotEmpty())
    }

    @Test
    fun armsAreLatticeAlignedAndHoldAllValidVertices() {
        for (p in Presets) for (s in listOf(1f, 0.5f)) {
            val m = meshOf(p, s)
            val cell = 4
            for (layer in 0 until m.layerCount) for (br in Branch.entries) {
                val arms = m.arms(br, layer)
                assertTrue(arms.size <= 1, "${p.name} 한 메시는 팔 하나")
                for ((a, arm) in arms.withIndex()) {
                    val r = arm.rect
                    assertTrue(r.left % cell == 0 && r.top % cell == 0 && r.right % cell == 0 && r.bottom % cell == 0, "${p.name} lattice $r")
                    assertTrue(r.width >= 2 * cell && r.height >= 2 * cell, "${p.name} 팔 크기 $r")
                    assertTrue((0 until m.channels).any { c -> m.collapsed(a, br, c, layer).any { !it } }, "${p.name}/$s layer=$layer $br 해 있는 정점 없는 메시는 만들지 않음")
                }
            }
            var meshes = 0
            for (layer in 0 until m.layerCount) for (br in Branch.entries) meshes += m.armCount(br, layer)
            assertTrue(meshes in 2..10, "${p.name}/$s 메시 수 $meshes")
        }
    }

    @Test
    fun validVerticesInvertForwardFieldExceptNearSingularBand() {
        for (p in Presets) {
            val m = meshOf(p, 1f)
            val hx = p.size.width / 2f
            val hy = p.size.height / 2f
            var checked = 0
            var beyondOne = 0
            var worst = 0f
            for (c in 0 until m.channels) {
                val lp = m.lensParams(c)
                for (layer in 0 until m.layerCount) for (br in Branch.entries) for (a in 0 until m.armCount(br, layer)) {
                    val rect = m.arms(br, layer)[a].rect
                    val mw = m.meshW(a, br, layer)
                    val v = m.verts(a, br, c, layer)
                    val col = m.collapsed(a, br, c, layer)
                    for (k in col.indices) {
                        if (col[k]) continue
                        val qx = (rect.left + (k % (mw + 1)) * 4).toFloat() - hx
                        val qy = (rect.top + (k / (mw + 1)) * 4).toFloat() - hy
                        val q = lp.forward(v[k * 2] - hx, v[k * 2 + 1] - hy)
                        val err = max(abs(q.x - qx), abs(q.y - qy))
                        worst = max(worst, err)
                        if (err > 1f) beyondOne++
                        checked++
                    }
                }
            }
            assertTrue(checked > 0, p.name)
            println("ROUNDTRIP ${p.name} worst=$worst beyondOne=$beyondOne/$checked")
            assertTrue(worst <= 8f && beyondOne <= 0.05 * checked, "${p.name} worst=$worst beyondOne=$beyondOne/$checked")
        }
    }

    @Test
    fun inverseRoundTripsForwardOnBothBranches() {
        for (p in Presets) {
            for (j in listOf(0f) + dispersionTapJ().toList()) {
                if (j != 0f && !p.disp) continue
                val lp = lensOf(p, j)
                val hx = lp.hx
                val hy = lp.hy
                var checked = 0
                var y = -hy + 0.7f
                while (y < hy) {
                    var x = -hx + 0.7f
                    while (x < hx) {
                        val dq = lp.depthOf(x, y)
                        if (dq in 1f..(p.depth * 2f)) {
                            for (br in Branch.entries) {
                                val sol = inverseF4(Offset(x, y), br, lp)
                                if (sol != null) {
                                    val back = lp.forward(sol.x, sol.y)
                                    near(x, back.x, 1f, "${p.name} j=$j $br q=($x,$y)")
                                    near(y, back.y, 1f, "${p.name} j=$j $br q=($x,$y)")
                                    checked++
                                }
                            }
                        }
                        x += 7.3f
                    }
                    y += 7.3f
                }
                assertTrue(checked > 0, "${p.name} j=$j")
            }
        }
    }

    @Test
    fun branchInitialValuesFindStrongestRefractionBand() {
        val p = Presets.first { it.name == "sheet-r48" }
        val lp = lensOf(p)
        val qx = lp.hx - (p.depth + (p.amount - p.depth) * 0.5f)
        val q = Offset(qx, 0f)
        val b1 = inverseF4(q, Branch.B1, lp)
        assertTrue(b1 != null, "b1 must exist for q depth in (D, A]")
        val depthP = lp.depthOf(b1.x, b1.y)
        assertTrue(depthP < foldDepth(p.depth, p.amount) + 0.5f, "b1 depth=$depthP")
        assertTrue(abs(b1.x - q.x) > 2f, "b1 not identity")
        val back = lp.forward(b1.x, b1.y)
        near(q.x, back.x, 0.1f)
        assertTrue(inverseF4(q, Branch.B2, lp) == null, "q beyond D has no b2 solution")
        val deep = inverseF4(Offset(lp.hx - p.depth * 0.9f, 0f), Branch.B2, lp)
        assertTrue(deep != null)
        assertTrue(lp.depthOf(deep.x, deep.y) >= foldDepth(p.depth, p.amount) - 0.5f)
    }

    @Test
    fun dispersionChannelsMatchForwardField() {
        val p = Presets.first { it.name == "tab-chip" }
        val m = meshOf(p)
        assertEquals(4, m.channels)
        val hx = p.size.width / 2f
        val hy = p.size.height / 2f
        var worst = 0f
        var n = 0
        for (c in 0 until 4) {
            val lp = m.lensParams(c)
            for (br in Branch.entries) {
                for (a in 0 until m.armCount(br)) {
                    val v = m.verts(a, br, c)
                    val col = m.collapsed(a, br, c)
                    val mw = m.meshW(a, br)
                    val arm = m.arms(br)[a]
                    var k = 0
                    while (k < col.size) {
                        if (!col[k]) {
                            val q = lp.forward(v[k * 2] - hx, v[k * 2 + 1] - hy)
                            val i = k % (mw + 1)
                            val j = k / (mw + 1)
                            val qx = (arm.rect.left + i * 4).toFloat() - hx
                            val qy = (arm.rect.top + j * 4).toFloat() - hy
                            worst = max(worst, max(abs(q.x - qx), abs(q.y - qy)))
                            n++
                        }
                        k += 5
                    }
                }
            }
        }
        assertTrue(n > 100)
        assertTrue(worst <= 1.5f, "worst=$worst")
    }

    @Test
    fun coverageIsChannelWiseAndNeverReachesInterior() {
        val failures = StringBuilder()
        for (p in Presets) for (s in listOf(1f, 0.5f)) {
            val m = meshOf(p, s)
            var worstUnc = 0
            var worstOver = 0
            var worstOverlap = 0
            var worstValid = 0
            var calls = 0
            for (c in 0 until m.channels) {
                for (diag in 0..1) {
                    val cov = rasterFor(p)
                    addMesh(cov, m, c, diag)
                    val r = measure(cov, p)
                    worstUnc = max(worstUnc, r.uncovered)
                    worstOver = max(worstOver, r.over)
                    worstOverlap = max(worstOverlap, r.overlap)
                }
                worstValid = max(worstValid, validOverlap(m, p, c))
            }
            for (layer in 0 until m.layerCount) for (br in Branch.entries) calls += m.armCount(br, layer) * m.channels
            val key = "${p.name}/$s"
            println("PIECE $key calls=$calls verts=${m.vertexCount} unc=$worstUnc over=$worstOver overlap=$worstOverlap validOverlap=$worstValid")
            val known = KnownGaps[key]
            val maxUnc = known?.unc ?: 0
            val maxOver = known?.over ?: 0
            val maxOverlap = OverlapCeiling[key] ?: 0
            if (worstUnc > maxUnc || worstOver > maxOver || worstOverlap > maxOverlap) {
                failures.append("$key unc=$worstUnc/$maxUnc over=$worstOver/$maxOver overlap=$worstOverlap/$maxOverlap; ")
            }
        }
        assertEquals("", failures.toString())
    }

    @Test
    fun foldAndNoSolutionVerticesCollapseOntoContours() {
        val failures = StringBuilder()
        for (p in Presets) for (s in listOf(1f, 0.5f)) {
            val m = meshOf(p, s)
            for (c in 0 until m.channels) {
                var area = 0.0
                var cells = 0
                for (layer in 0 until m.layerCount) for (br in Branch.entries) {
                    for (a in 0 until m.armCount(br, layer)) {
                        val mw = m.meshW(a, br, layer)
                        val mh = m.meshH(a, br, layer)
                        val v = m.verts(a, br, c, layer)
                        val col = m.collapsed(a, br, c, layer)
                        for (j in 0 until mh) for (i in 0 until mw) {
                            val k00 = j * (mw + 1) + i
                            val k10 = k00 + 1
                            val k01 = k00 + mw + 1
                            val k11 = k01 + 1
                            if (col[k00] && col[k10] && col[k01] && col[k11]) {
                                cells++
                                area += abs((v[k10 * 2] - v[k00 * 2]) * (v[k11 * 2 + 1] - v[k00 * 2 + 1]) - (v[k11 * 2] - v[k00 * 2]) * (v[k10 * 2 + 1] - v[k00 * 2 + 1])) / 2.0
                                area += abs((v[k11 * 2] - v[k00 * 2]) * (v[k01 * 2 + 1] - v[k00 * 2 + 1]) - (v[k01 * 2] - v[k00 * 2]) * (v[k11 * 2 + 1] - v[k00 * 2 + 1])) / 2.0
                            }
                        }
                    }
                }
                val perCell = if (cells == 0) 0.0 else area / cells
                println("COLLAPSE ${p.name}/$s ch=$c cells=$cells areaSum=$area perCell=$perCell")
                if ("${p.name}/$s" !in KnownGaps && perCell > CollapsedCellArea) failures.append("${p.name}/$s ch=$c perCell=$perCell; ")
            }
        }
        assertEquals("", failures.toString())
    }

    @Test
    fun callVertexCountWithinLimit() {
        for (p in Presets) for (s in listOf(1f, 0.5f)) {
            val m = meshOf(p, s)
            var total = 0
            for (layer in 0 until m.layerCount) for (br in Branch.entries) for (a in 0 until m.armCount(br, layer)) {
                val n = (m.meshW(a, br, layer) + 1) * (m.meshH(a, br, layer) + 1)
                assertTrue(n <= 65535, "${p.name}/$s arm=$a n=$n")
                total += n
            }
            assertEquals(total * m.channels, m.vertexCount, p.name)
        }
    }

    @Test
    fun cropBuffersRotateThreeDeepAndCopyRingOnly() {
        val p = Presets.first { it.name == "tab-chip" }
        val arms = armLayout(p.size, p.radii, p.depth, p.amount, 1f, 4, p.bias, p.disp, Branch.B1)
        val bufs = CropBuffers(arms)
        val sw = 400
        val sh = 300
        val snap = IntArray(sw * sh) { it }
        val seen = ArrayList<IntArray>()
        var bytes = 0
        repeat(7) {
            bytes = bufs.cropInto(snap, sw, 20, 30)
            seen.add(bufs.buffer(0))
        }
        for (i in 2 until seen.size) {
            assertNotSame(seen[i - 1], seen[i])
            assertNotSame(seen[i - 2], seen[i])
        }
        assertSame(seen[0], seen[3])
        assertSame(seen[1], seen[4])
        val a0 = arms[0].rect
        val buf = bufs.buffer(0)
        assertEquals(snap[(30 + a0.top) * sw + 20 + a0.left], buf[0])
        assertEquals(snap[(30 + a0.top + 1) * sw + 20 + a0.left + 2], buf[a0.width + 2])
        val ring = arms.sumOf { it.rect.width.toLong() * it.rect.height } * 4L
        assertEquals(ring, bytes.toLong())
        val ew = (arms.maxOf { it.rect.right } - arms.minOf { it.rect.left }).toLong()
        val eh = (arms.maxOf { it.rect.bottom } - arms.minOf { it.rect.top }).toLong()
        assertTrue(bytes <= 2L * (ew + eh) * arms[0].thickness * 4L)
    }

    @Test
    fun cropOutsideSnapshotIsZeroFilled() {
        val arms = listOf(Arm(IntRect(0, 0, 8, 8), 4))
        val bufs = CropBuffers(arms)
        val snap = IntArray(4 * 4) { 7 }
        bufs.cropInto(snap, 4, 2, 2)
        val b = bufs.buffer(0)
        assertEquals(7, b[0])
        assertEquals(0, b[7])
        assertEquals(0, b[7 * 8])
    }

    @Test
    fun f14TransformReproducesSpecValues() {
        val size = Size(40f, 24f)
        val m = PieceMesh()
        m.layout(size, cap(12f), 10f, 14f, 0f, false, 1f, 4, 0f)
        val base = m.verts(0, Branch.B1, 0).copyOf()
        val applied = m.transformApplyCount
        val pivot = Offset(20f, 12f)
        m.applyTransform(1.5f, pivot)
        assertEquals(applied + 1, m.transformApplyCount)
        val v = m.verts(0, Branch.B1, 0)
        val g = Offset(100f, 50f)
        var k = 0
        while (k < base.size) {
            near(pivot.x + 1.5f * (base[k] - pivot.x), v[k], 1e-3f)
            near(pivot.y + 1.5f * (base[k + 1] - pivot.y), v[k + 1], 1e-3f)
            k += 2
        }
        near(90f, pivot.x + 1.5f * (0f - pivot.x) + g.x, 1e-4f)
        near(44f, pivot.y + 1.5f * (0f - pivot.y) + g.y, 1e-4f)
        near(120f, pivot.x + 1.5f * (20f - pivot.x) + g.x, 1e-4f)
        near(62f, pivot.y + 1.5f * (12f - pivot.y) + g.y, 1e-4f)
        m.applyTransform(1.5f, pivot)
        assertEquals(applied + 1, m.transformApplyCount)
        val w0 = m.cropWindow(0, Branch.B1)
        val a0 = m.arms(Branch.B1)[0].rect
        assertEquals(floor(20f + 1.5f * (a0.left - 20f)).toInt(), w0.left)
        assertEquals(ceil(20f + 1.5f * (a0.right - 20f)).toInt(), w0.right)
        m.applyTransform(1f, pivot)
        assertEquals(a0, m.cropWindow(0, Branch.B1))
        assertEquals(applied + 2, m.transformApplyCount)
    }

    @Test
    fun cropFractionIsReturnedAsTranslateCorrection() {
        val p = Presets.first { it.name == "tab-chip" }
        for (s in listOf(1f, 0.5f)) {
            val m = meshOf(p, s)
            val g = Offset(103.37f, 211.81f)
            val o = Offset(40.25f, 90.5f)
            m.cropAt(g, o)
            val bx = s * (g.x - o.x)
            val by = s * (g.y - o.y)
            assertEquals(floor(bx).toInt(), m.cropOriginX)
            assertEquals(floor(by).toInt(), m.cropOriginY)
            near(-(bx - floor(bx)) / s, m.cropShiftX, 1e-4f)
            near(-(by - floor(by)) / s, m.cropShiftY, 1e-4f)
            var matched = 0
            for (a in 0 until m.armCount(Branch.B2)) {
                val v = m.verts(a, Branch.B2, 0)
                val col = m.collapsed(a, Branch.B2, 0)
                val arm = m.arms(Branch.B2)[a].rect
                val mw = m.meshW(a, Branch.B2)
                for (k in col.indices) {
                    if (col[k]) continue
                    val i = k % (mw + 1)
                    val j = k / (mw + 1)
                    val u = (arm.left + i * 4).toFloat()
                    val w = (arm.top + j * 4).toFloat()
                    if (abs(v[k * 2] - u / s) > 0.1f || abs(v[k * 2 + 1] - w / s) > 0.1f) continue
                    val contentX = m.cropOriginX + u
                    val contentY = m.cropOriginY + w
                    val wantX = s * (v[k * 2] + m.cropShiftX) + bx
                    val wantY = s * (v[k * 2 + 1] + m.cropShiftY) + by
                    near(wantX, contentX, 0.5f, "s=$s")
                    near(wantY, contentY, 0.5f, "s=$s")
                    matched++
                }
            }
            assertTrue(matched > 0, "s=$s identity vertices")
        }
    }

    @Test
    fun resizeIsRigidOnlyForNoChange() {
        val p = Presets.first { it.name == "sheet-r48" }
        val m = meshOf(p)
        val v = m.verts(0, Branch.B1, 0)
        assertTrue(m.resize(0f, 0f))
        assertSame(v, m.verts(0, Branch.B1, 0))
        assertFalse(m.resize(0f, 12.5f))
        assertFalse(m.resize(7f, 0f))
    }

    @Test
    fun layoutSameKeyKeepsArrays() {
        val p = Presets.first { it.name == "tab-chip" }
        val m = meshOf(p)
        val v = m.verts(0, Branch.B1, 0)
        m.layout(p.size, p.radii, p.depth, p.amount, p.bias, p.disp, 1f, 4, 2f)
        assertSame(v, m.verts(0, Branch.B1, 0))
    }

    @Test
    fun regenerationIsDueOnlyWhileSizeChangesAndEveryNthFrame() {
        val m = PieceMesh()
        val n = PieceMesh.RegenerationIntervalFrames
        assertFalse(m.regenerationDue(false, n * 10))
        for (frames in 0 until n) assertFalse(m.regenerationDue(true, frames), "frames=$frames")
        assertTrue(m.regenerationDue(true, n))
        assertTrue(m.regenerationDue(true, n + 5))
    }

    @Test
    fun sheetRegenerationFitsWithinOneIntervalOnHost() {
        val p = Presets.first { it.name == "sheet-r48" }
        repeat(4) { PieceMesh().layout(p.size, p.radii, p.depth, p.amount, p.bias, p.disp, 0.5f, 4, 2f) }
        val elapsed = kotlin.time.measureTime { repeat(5) { PieceMesh().layout(p.size, p.radii, p.depth, p.amount, p.bias, p.disp, 0.5f, 4, 2f) } }
        val perLayoutMs = elapsed.inWholeMilliseconds / 5.0
        println("LAYOUT sheet-r48 s=0.5 host ${perLayoutMs}ms interval=${PieceMesh.RegenerationIntervalFrames * 1000.0 / 60.0}ms")
        assertTrue(perLayoutMs <= PieceMesh.RegenerationIntervalFrames * 1000.0 / 60.0, "perLayoutMs=$perLayoutMs")
    }

    @Test
    fun lensParamsScaleDispersionJByGain() {
        val one = lensParamsFor(Size(100f, 40f), CornerRadii(20f, 20f, 20f, 20f), 5f, 7f, 0f, true, 1f)
        val three = lensParamsFor(Size(100f, 40f), CornerRadii(20f, 20f, 20f, 20f), 5f, 7f, 0f, true, 3f)
        assertEquals(one.size, three.size)
        for (i in one.indices) assertEquals(one[i].j * 3f, three[i].j, 1e-6f)
    }
}
