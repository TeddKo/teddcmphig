package io.tedd.cmp.hig.glass.mesh

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.math.clampRadii
import io.tedd.cmp.hig.glass.math.dispersionKappa
import io.tedd.cmp.hig.glass.math.dispersionTapJ
import io.tedd.cmp.hig.glass.math.lensOffset
import io.tedd.cmp.hig.glass.math.selectRadius
import io.tedd.cmp.hig.glass.math.signedDistance
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class RingMeshTest {
    private class Case(
        val name: String,
        val w: Float,
        val h: Float,
        val radii: CornerRadii,
        val depth: Float,
        val amount: Float,
        val bias: Float = 0f,
        val margin: Float = 2f,
    ) {
        fun mesh(dispersion: Boolean = false): RingMesh = RingMesh().also {
            it.layout(Size(w, h), radii, depth, amount, bias, dispersion, margin)
        }
    }

    private fun capsule(w: Float, h: Float) = CornerRadii(h / 2f, h / 2f, h / 2f, h / 2f)

    private fun uniform(r: Float) = CornerRadii(r, r, r, r)

    private val coverageCases = listOf(
        Case("tabChip", 234f, 168f, capsule(234f, 168f), 30f, 60f),
        Case("sheetR48", 300f, 260f, uniform(48f), 16f, 32f),
        Case("sheetR38R62", 300f, 260f, CornerRadii(38f, 38f, 62f, 62f), 16f, 32f),
        Case("half18A14", 36f, 36f, capsule(36f, 36f), 10f, 14f),
        Case("half28A14", 56f, 56f, capsule(56f, 56f), 10f, 14f),
        Case("half32A24", 64f, 64f, capsule(64f, 64f), 12f, 24f),
        Case("halfLeA", 24f, 24f, capsule(24f, 24f), 6f, 14f),
        Case("sheetR62ShortHeight", 300f, 150f, CornerRadii(38f, 38f, 62f, 62f), 16f, 32f),
        Case("rLessThanD", 120f, 80f, uniform(8f), 16f, 24f),
        Case("rEqualsD", 120f, 80f, uniform(16f), 16f, 24f),
        Case("rLeA", 160f, 100f, uniform(12f), 20f, 20f),
        Case("rZero", 120f, 80f, uniform(0f), 12f, 24f),
        Case("dialogBias", 300f, 200f, uniform(24f), 36f, 48f, bias = 1f),
        Case("panelMixed", 240f, 160f, CornerRadii(24f, 8f, 40f, 0f), 20f, 30f),
    )

    private fun depthAt(c: Case, x: Float, y: Float): Float {
        val hx = c.w / 2f
        val hy = c.h / 2f
        val r = clampRadii(c.radii, c.w, c.h)
        val px = x - hx
        val py = y - hy
        return -signedDistance(px, py, hx, hy, selectRadius(px, py, r))
    }

    private fun near(expected: Float, actual: Float, eps: Float, label: String = "") =
        assertTrue(abs(expected - actual) <= eps, "$label expected=$expected actual=$actual")

    @Test
    fun rows_depthSchedule() {
        for (c in coverageCases) {
            val m = c.mesh()
            val rows = m.rowDepths
            near(-c.margin, rows[0], 1e-6f, c.name)
            near(0f, rows[1], 1e-6f, c.name)
            near(c.depth, rows[m.rowCount - 1], 1e-5f, c.name)
            for (k in 1 until m.rowCount) assertTrue(rows[k] > rows[k - 1], "${c.name} row $k")
        }
    }

    @Test
    fun vertices_lieOnTheirRowDepth() {
        for (c in coverageCases) {
            val m = c.mesh()
            val rows = m.rowCount
            for (i in 0 until m.vertexCount) {
                val d = depthAt(c, m.verts[2 * i], m.verts[2 * i + 1])
                near(m.rowDepths[i % rows], d, 2e-3f, "${c.name} vertex $i")
            }
        }
    }

    @Test
    fun columns_rotationZoneAtMost4px_constantZoneTwoColumns() {
        for (c in coverageCases.filter { it.bias == 0f }) {
            val m = c.mesh()
            val rows = m.rowCount
            var long = 0
            for (col in 0 until m.columnCount) {
                val a = col * rows + 1
                val b = ((col + 1) % m.columnCount) * rows + 1
                val dx = m.verts[2 * b] - m.verts[2 * a]
                val dy = m.verts[2 * b + 1] - m.verts[2 * a + 1]
                val dist = hypot(dx, dy)
                if (dist > 4.001f) {
                    long++
                    assertTrue(abs(dx) < 1e-3f || abs(dy) < 1e-3f, "${c.name} 긴 간격은 직선 상수 구간 col=$col")
                }
            }
            assertTrue(long <= 4, "${c.name} 상수 구간 간격 수=$long")
        }
    }

    @Test
    fun columns_biasSpacingAtMost8px() {
        val c = coverageCases.first { it.bias != 0f }
        val m = c.mesh()
        val rows = m.rowCount
        for (col in 0 until m.columnCount) {
            val a = col * rows + 1
            val b = ((col + 1) % m.columnCount) * rows + 1
            val dist = hypot(m.verts[2 * b] - m.verts[2 * a], m.verts[2 * b + 1] - m.verts[2 * a + 1])
            val straight = abs(m.verts[2 * b] - m.verts[2 * a]) < 1e-3f || abs(m.verts[2 * b + 1] - m.verts[2 * a + 1]) < 1e-3f
            assertTrue(dist <= 8.001f || straight, "col=$col dist=$dist")
        }
    }

    private fun expectedQ(c: Case, vx: Float, vy: Float, channel: Int, dispersion: Boolean): Offset {
        val hx = c.w / 2f
        val hy = c.h / 2f
        val r = clampRadii(c.radii, c.w, c.h)
        val px = vx - hx
        val py = vy - hy
        val o = lensOffset(px, py, hx, hy, r, c.depth, c.amount, c.bias)
        val j = if (dispersion) dispersionTapJ()[channel] else 0f
        val k = if (dispersion) 1f + j * dispersionKappa(px, py, hx, hy) else 1f
        return Offset(vx + o.x * k, vy + o.y * k)
    }

    @Test
    fun texs_equalLensFieldAtEveryVertex_includingDispersionChannels() {
        for (c in coverageCases) {
            for (disp in listOf(false, true)) {
                val m = c.mesh(disp)
                assertEquals(if (disp) 4 else 1, m.texs.size)
                for (ch in m.texs.indices) {
                    for (i in 0 until m.vertexCount) {
                        val e = expectedQ(c, m.verts[2 * i], m.verts[2 * i + 1], ch, disp)
                        near(e.x, m.texs[ch][2 * i], 1e-3f, "${c.name} ch$ch v$i x")
                        near(e.y, m.texs[ch][2 * i + 1], 1e-3f, "${c.name} ch$ch v$i y")
                    }
                }
            }
        }
    }

    @Test
    fun texs_lastRowIsIdentity() {
        for (c in coverageCases) {
            val m = c.mesh()
            val rows = m.rowCount
            for (col in 0 until m.columnCount) {
                val i = col * rows + rows - 1
                near(m.verts[2 * i], m.texs[0][2 * i], 1e-3f, c.name)
                near(m.verts[2 * i + 1], m.texs[0][2 * i + 1], 1e-3f, c.name)
            }
        }
    }

    private fun worstMidpointError(c: Case, m: RingMesh, disp: Boolean): Float {
        val rows = m.rowCount
        var worst = 0f
        fun check(a: Int, b: Int, sameRow: Boolean) {
            var mx = (m.verts[2 * a] + m.verts[2 * b]) / 2f
            var my = (m.verts[2 * a + 1] + m.verts[2 * b + 1]) / 2f
            if (sameRow) {
                val hx = c.w / 2f
                val hy = c.h / 2f
                val r = clampRadii(c.radii, c.w, c.h)
                fun f(x: Float, y: Float) = signedDistance(x - hx, y - hy, hx, hy, selectRadius(x - hx, y - hy, r))
                val e = 0.01f
                val gx = (f(mx + e, my) - f(mx - e, my)) / (2 * e)
                val gy = (f(mx, my + e) - f(mx, my - e)) / (2 * e)
                val g2 = gx * gx + gy * gy
                if (g2 > 1e-6f) {
                    val gap = f(mx, my) + m.rowDepths[a % rows]
                    mx -= gx * gap / g2
                    my -= gy * gap / g2
                }
            }
            for (ch in m.texs.indices) {
                val e = expectedQ(c, mx, my, ch, disp)
                val tx = (m.texs[ch][2 * a] + m.texs[ch][2 * b]) / 2f
                val ty = (m.texs[ch][2 * a + 1] + m.texs[ch][2 * b + 1]) / 2f
                worst = max(worst, hypot(e.x - tx, e.y - ty))
            }
        }
        for (col in 0 until m.columnCount) {
            val next = (col + 1) % m.columnCount
            for (row in 0 until rows) {
                check(col * rows + row, next * rows + row, true)
                if (row + 1 < rows) check(col * rows + row, col * rows + row + 1, false)
            }
        }
        return worst
    }

    @Test
    fun texs_midpointInterpolationWithinHalfPixel() {
        val cases = listOf(
            Case("D10A20R12", 120f, 80f, uniform(12f), 10f, 20f),
            Case("D16A32R48", 300f, 260f, uniform(48f), 16f, 32f),
            Case("sheetR38R62", 300f, 260f, CornerRadii(38f, 38f, 62f, 62f), 16f, 32f),
        )
        for (c in cases) {
            val worst = worstMidpointError(c, c.mesh(), false)
            assertTrue(worst <= 0.5f, "${c.name} worst=$worst")
        }
    }

    private fun rasterOf(c: Case, m: RingMesh): CoverageRaster {
        val pad = 8
        val r = CoverageRaster(c.w.toInt() + 2 * pad, c.h.toInt() + 2 * pad, -pad.toFloat(), -pad.toFloat())
        r.add(m.verts, m.indices, m.indexCount)
        return r
    }

    @Test
    fun coverage_bandCoveredAndInteriorUntouched() {
        for (c in coverageCases) {
            val m = c.mesh()
            val r = rasterOf(c, m)
            for (y in 0 until r.height) {
                for (x in 0 until r.width) {
                    val d = depthAt(c, r.originX + x + 0.5f, r.originY + y + 0.5f)
                    val covered = r.covered(x, y)
                    if (d >= -c.margin + 1f && d <= c.depth - 1f) assertTrue(covered, "${c.name} 구멍 d=$d x=$x y=$y")
                    if (d >= c.depth + 1.5f) assertFalse(covered, "${c.name} 안쪽 침범 d=$d x=$x y=$y")
                }
            }
        }
    }

    @Test
    fun coverage_noDoubleCoverageInBandForCircularPresets() {
        for (c in coverageCases.filter { it.name in listOf("sheetR48", "tabChip", "dialogBias") }) {
            val m = c.mesh()
            val r = rasterOf(c, m)
            for (y in 0 until r.height) for (x in 0 until r.width) {
                val d = depthAt(c, r.originX + x + 0.5f, r.originY + y + 0.5f)
                if (d in 1f..(c.depth - 1f)) assertTrue(r.count[y * r.width + x] <= 2, "${c.name} 겹침 x=$x y=$y n=${r.count[y * r.width + x]}")
            }
        }
    }

    private fun assertMeshEquals(a: RingMesh, b: RingMesh, label: String) {
        assertEquals(a.vertexCount, b.vertexCount, label)
        for (i in 0 until a.vertexCount * 2) {
            near(a.verts[i], b.verts[i], 1e-3f, "$label verts $i")
            for (ch in a.texs.indices) near(a.texs[ch][i], b.texs[ch][i], 1e-3f, "$label texs $i")
        }
    }

    @Test
    fun resize_shiftsBottomRightOnly_noReallocation() {
        val r = uniform(24f)
        val m = RingMesh()
        m.layout(Size(300f, 200f), r, 16f, 32f, 0f, false, 2f)
        val verts = m.verts
        val tex = m.texs[0]
        val idx = m.indices
        val before = verts.copyOf()
        assertTrue(m.resize(20f, 30f))
        assertSame(verts, m.verts)
        assertSame(tex, m.texs[0])
        assertSame(idx, m.indices)
        val fresh = RingMesh().also { it.layout(Size(320f, 230f), r, 16f, 32f, 0f, false, 2f) }
        assertMeshEquals(fresh, m, "resize")
        var moved = 0
        for (i in 0 until m.vertexCount) if (abs(before[2 * i] - m.verts[2 * i]) > 1e-4f || abs(before[2 * i + 1] - m.verts[2 * i + 1]) > 1e-4f) moved++
        assertTrue(moved in 1 until m.vertexCount)
        val c = Case("resized", 320f, 230f, r, 16f, 32f)
        val raster = rasterOf(c, m)
        for (y in 0 until raster.height) for (x in 0 until raster.width) {
            val d = depthAt(c, raster.originX + x + 0.5f, raster.originY + y + 0.5f)
            if (d >= -1f && d <= 15f) assertTrue(raster.covered(x, y))
            if (d >= 17.5f) assertFalse(raster.covered(x, y))
        }
        val before2 = m.rebuildCount
        m.layout(Size(320f, 230f), r, 16f, 32f, 0f, false, 2f)
        assertEquals(before2, m.rebuildCount)
    }

    @Test
    fun resize_returnsFalseForShortSheetDispersionAndBias_thenRebuildMatchesLensField() {
        val sheet = CornerRadii(38f, 38f, 62f, 62f)
        val m = RingMesh()
        m.layout(Size(300f, 200f), sheet, 16f, 32f, 0f, false, 2f)
        assertFalse(m.resize(0f, -40f))
        val c = Case("shortSheet", 300f, 160f, sheet, 16f, 32f)
        m.layout(Size(300f, 160f), sheet, 16f, 32f, 0f, false, 2f)
        for (i in 0 until m.vertexCount) {
            val e = expectedQ(c, m.verts[2 * i], m.verts[2 * i + 1], 0, false)
            near(e.x, m.texs[0][2 * i], 0.5f)
            near(e.y, m.texs[0][2 * i + 1], 0.5f)
        }
        val d = RingMesh()
        d.layout(Size(300f, 200f), uniform(24f), 16f, 32f, 0f, true, 2f)
        assertFalse(d.resize(10f, 10f))
        val b = RingMesh()
        b.layout(Size(300f, 200f), uniform(24f), 16f, 32f, 1f, false, 2f)
        assertFalse(b.resize(10f, 10f))
        val n = RingMesh()
        n.layout(Size(300f, 200f), uniform(24f), 16f, 32f, 0f, false, 2f)
        assertFalse(n.resize(0f, -150f))
        assertFalse(n.resize(Float.NaN, 0f))
    }

    @Test
    fun preallocation_sheetHeightSweepKeepsArrays() {
        val sheet = CornerRadii(38f, 38f, 62f, 62f)
        val m = RingMesh()
        m.layout(Size(300f, 260f), sheet, 16f, 32f, 0f, false, 2f)
        val verts = m.verts
        val tex = m.texs[0]
        val idx = m.indices
        val counts = HashSet<Int>()
        for (f in 0 until 120) {
            val h = 260f - f * 2.0f
            m.layout(Size(300f, h), sheet, 16f, 32f, 0f, false, 2f)
            assertSame(verts, m.verts, "frame $f")
            assertSame(tex, m.texs[0], "frame $f")
            assertSame(idx, m.indices, "frame $f")
            assertTrue(m.vertexCount * 2 <= verts.size)
            counts.add(m.vertexCount)
        }
        assertTrue(counts.size > 1)
        m.resize(0f, 0f)
        assertSame(verts, m.verts)
    }

    @Test
    fun layout_sameKeyDoesNotRebuild_changedParameterRebuildsOnce() {
        val m = RingMesh()
        val r = uniform(24f)
        m.layout(Size(300f, 200f), r, 16f, 32f, 0f, false, 2f)
        assertEquals(1, m.rebuildCount)
        m.layout(Size(300f, 200f), r, 16f, 32f, 0f, false, 2f)
        assertEquals(1, m.rebuildCount)
        m.layout(Size(300f, 200f), r, 16f, 30f, 0f, false, 2f)
        assertEquals(2, m.rebuildCount)
        m.layout(Size(300f, 200f), r, 16f, 30f, 0f, true, 2f)
        assertEquals(3, m.rebuildCount)
        assertEquals(4, m.texs.size)
    }

    @Test
    fun vertexLimit_largeGlassStaysWithin16BitIndices() {
        val m = RingMesh()
        m.layout(Size(8000f, 8000f), uniform(4000f), 40f, 80f, 0f, true, 2f)
        assertTrue(m.vertexCount in 1..65535, "count=${m.vertexCount}")
        for (i in 0 until m.indexCount) assertTrue((m.indices[i].toInt() and 0xFFFF) < m.vertexCount)
        val sheet = RingMesh().also { it.layout(Size(300f, 260f), CornerRadii(38f, 38f, 62f, 62f), 16f, 32f, 0f, false, 2f) }
        assertTrue(sheet.vertexCount < 10_000)
    }

    @Test
    fun degenerate_sizesAndInactiveLensProduceNothing() {
        val r = uniform(10f)
        for (s in listOf(Size(0f, 10f), Size(10f, -1f), Size(Float.NaN, 10f), Size(10f, Float.POSITIVE_INFINITY))) {
            val m = RingMesh()
            m.layout(s, r, 10f, 20f, 0f, false, 2f)
            assertEquals(0, m.vertexCount)
            assertEquals(0, m.indexCount)
        }
        val a = RingMesh().also { it.layout(Size(100f, 50f), r, 0f, 20f, 0f, false, 2f) }
        assertEquals(0, a.vertexCount)
        val b = RingMesh().also { it.layout(Size(100f, 50f), r, 10f, 0f, 0f, false, 2f) }
        assertEquals(0, b.vertexCount)
    }

    @Test
    fun radiiAboveHalfMinDimAreClamped() {
        val over = RingMesh().also { it.layout(Size(100f, 40f), uniform(500f), 10f, 20f, 0f, false, 2f) }
        val exact = RingMesh().also { it.layout(Size(100f, 40f), uniform(20f), 10f, 20f, 0f, false, 2f) }
        assertMeshEquals(exact, over, "clamp")
    }

    @Test
    fun shaderMatrix_identityAndWindowShift() {
        val id = shaderMatrix(Offset(5f, 7f), Offset(5f, 7f), 1f, 1f, Offset(20f, 12f))
        near(33f, id.map(Offset(33f, 9f)).x, 1e-4f)
        near(9f, id.map(Offset(33f, 9f)).y, 1e-4f)
        val moved = shaderMatrix(Offset(15f, 7f), Offset(5f, 7f), 1f, 1f, Offset.Zero)
        near(33f - 10f, moved.map(Offset(33f, 9f)).x, 1e-4f)
        near(9f, moved.map(Offset(33f, 9f)).y, 1e-4f)
        val scaled = shaderMatrix(Offset(0f, 0f), Offset(0f, 0f), 2f, 1f, Offset.Zero)
        near(5f, scaled.map(Offset(10f, 4f)).x, 1e-4f)
        near(2f, scaled.map(Offset(10f, 4f)).y, 1e-4f)
    }

    @Test
    fun shaderMatrix_specF14Values() {
        val l = shaderMatrix(Offset(100f, 50f), Offset(0f, 0f), 1f, 1.5f, Offset(20f, 12f))
        val a = l.map(Offset(90f, 44f))
        val b = l.map(Offset(120f, 62f))
        near(0f, a.x, 1e-4f)
        near(0f, a.y, 1e-4f)
        near(20f, b.x, 1e-4f)
        near(12f, b.y, 1e-4f)
        val withWindow = shaderMatrix(Offset(100f, 50f), Offset(60f, 30f), 2f, 1.5f, Offset(20f, 12f))
        val c = withWindow.map(Offset(2f * (90f - 60f), 2f * (44f - 30f)))
        near(0f, c.x, 1e-3f)
        near(0f, c.y, 1e-3f)
    }

    @Test
    fun shaderMatrix_reusesOutAndGuardsInvalidScale() {
        val out = androidx.compose.ui.graphics.Matrix()
        val back = shaderMatrix(Offset.Zero, Offset.Zero, 1f, 1.5f, Offset.Zero, out)
        assertSame(out.values, back.values)
        val bad = shaderMatrix(Offset.Zero, Offset.Zero, 1f, 0f, Offset.Zero)
        assertEquals(1f, bad.values[0])
        assertNotEquals(Float.POSITIVE_INFINITY, bad.values[0])
        assertTrue(min(bad.values[12], 0f) == 0f)
    }

    @Test
    fun shaderMatrix_separatesHorizontalAndVerticalScale() {
        val m = shaderMatrix(Offset(100f, 50f), Offset(0f, 0f), 1f, 1.5f, Offset(20f, 12f), s14y = 1.2f)
        assertEquals(1f / 1.5f, m.values[0], 1e-6f)
        assertEquals(1f / 1.2f, m.values[5], 1e-6f)
        assertEquals(20f * (1f - 1f / 1.5f) + (0f - 100f) / 1.5f, m.values[12], 1e-4f)
        assertEquals(12f * (1f - 1f / 1.2f) + (0f - 50f) / 1.2f, m.values[13], 1e-4f)
        val uniform = shaderMatrix(Offset(100f, 50f), Offset(0f, 0f), 1f, 1.5f, Offset(20f, 12f))
        assertEquals(uniform.values[0], uniform.values[5])
    }

    @Test
    fun dispersionGainScalesChannelSpread() {
        assertEquals(1f + 0.5f * 3f * 0.2f, io.tedd.cmp.hig.glass.math.dispersionScale(0.2f, 0.5f, 3f), 1e-6f)
        assertEquals(1f, io.tedd.cmp.hig.glass.math.dispersionScale(0.2f, 0.5f, 0f), 1e-6f)
        assertEquals(1f + 0.5f * 0.2f, io.tedd.cmp.hig.glass.math.dispersionScale(0.2f, 0.5f, 1f), 1e-6f)
    }
}
