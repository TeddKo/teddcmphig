package io.tedd.cmp.hig.glass.gl

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import io.tedd.cmp.hig.glass.source.GlassSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GlOffscreenRecheckTest {
    private class Rig(viewW: Int = 1000, viewH: Int = 1000, glassW: Int = 100, glassH: Int = 100) {
        val posted = ArrayList<Runnable>()
        val removed = ArrayList<Runnable>()
        var view: IntSize? = IntSize(viewW, viewH)
        var redraws = 0
        val glass = IntSize(glassW, glassH)
        val source = GlassSource(null)
        val recheck = OffscreenRecheck(
            post = { posted += it },
            remove = { posted -= it; removed += it },
            viewSize = { view },
            glassSize = { glass },
            redraw = { redraws++ },
        )

        fun observe(
            outside: Boolean = true, gx: Float = 0f, gy: Float = 0f, sx: Float = 1f, sy: Float = 1f,
            pivotX: Float = 0f, pivotY: Float = 0f,
        ) = recheck.observe(outside, source, gx, gy, sx, sy, pivotX, pivotY)

        fun drawAndRunChecks(): Int {
            recheck.onWindowDraw()
            val due = posted.toList()
            posted.clear()
            due.forEach { it.run() }
            return due.size
        }
    }

    @Test
    fun 창이_그리면_확인을_예약하고_안으로_들어오면_다시_그린다() {
        val r = Rig()
        r.observe(gx = 5000f)
        r.recheck.onWindowDraw()
        assertEquals(1, r.posted.size)
        r.source.rootOrigin = Offset(-5000f, 0f)
        r.posted.single().run()
        assertEquals(1, r.redraws)
    }

    @Test
    fun 감시_전에는_창이_그려도_예약하지_않는다() {
        val r = Rig()
        r.recheck.onWindowDraw()
        assertEquals(0, r.posted.size)
    }

    @Test
    fun 계속_밖이면_창이_그릴_때마다_확인만_하고_다시_그리지_않는다() {
        val r = Rig()
        r.observe(gx = 5000f)
        repeat(10) { assertEquals(1, r.drawAndRunChecks()) }
        assertEquals(0, r.redraws)
    }

    @Test
    fun 화면_안에서_그리면_감시를_버려_더는_예약하지_않는다() {
        val r = Rig()
        r.observe(gx = 5000f)
        r.observe(outside = false)
        r.recheck.onWindowDraw()
        assertEquals(0, r.posted.size)
    }

    @Test
    fun 화면_안에서_그리면_이미_예약된_확인이_다시_그리기를_일으키지_않는다() {
        val r = Rig()
        r.observe(gx = 5000f)
        r.recheck.onWindowDraw()
        r.observe(outside = false)
        r.source.rootOrigin = Offset(-5000f, 0f)
        r.posted.single().run()
        assertEquals(0, r.redraws)
    }

    @Test
    fun 해제하면_예약을_취소하고_감시를_버리며_늦게_돈_확인도_무시한다() {
        val r = Rig()
        r.observe(gx = 5000f)
        r.recheck.onWindowDraw()
        val check = r.posted.single()
        r.recheck.release()
        assertEquals(listOf(check), r.removed)
        r.recheck.onWindowDraw()
        assertEquals(0, r.posted.size)
        r.source.rootOrigin = Offset(-5000f, 0f)
        check.run()
        assertEquals(0, r.redraws)
    }

    @Test
    fun 해제_뒤에는_감시가_남지_않아_창이_그려도_예약하지_않는다() {
        val r = Rig()
        r.observe(gx = 5000f)
        r.recheck.release()
        r.recheck.onWindowDraw()
        assertEquals(0, r.posted.size)
    }

    @Test
    fun 뷰가_없으면_확인을_접고_다시_그리지_않는다() {
        val r = Rig()
        r.observe(gx = 5000f)
        r.view = null
        assertEquals(1, r.drawAndRunChecks())
        assertEquals(0, r.redraws)
        r.view = IntSize(1000, 1000)
        r.source.rootOrigin = Offset(-5000f, 0f)
        assertEquals(0, r.drawAndRunChecks())
        assertEquals(0, r.redraws)
    }

    private fun redrawn(
        gx: Float = 0f, gy: Float = 0f, sx: Float = 1f, sy: Float = 1f, pivotX: Float = 0f, pivotY: Float = 0f,
        origin: Offset = Offset.Zero, viewW: Int = 1000, viewH: Int = 1000,
    ): Boolean {
        val r = Rig(viewW, viewH)
        r.observe(gx = gx, gy = gy, sx = sx, sy = sy, pivotX = pivotX, pivotY = pivotY)
        r.source.rootOrigin = origin
        r.drawAndRunChecks()
        return r.redraws == 1
    }

    @Test
    fun 저장한_위치는_x_y_를_뒤바꾸지_않고_쓴다() {
        assertFalse(redrawn(gx = 1100f, viewW = 1000, viewH = 3000))
        assertTrue(redrawn(gy = 2500f, viewW = 1000, viewH = 3000))
        assertFalse(redrawn(gy = 3100f, viewW = 1000, viewH = 3000))
        assertTrue(redrawn(gx = 2500f, viewW = 3000, viewH = 1000))
    }

    @Test
    fun 저장한_배율은_축별로_쓴다() {
        assertTrue(redrawn(gx = -150f, sx = 2f, sy = 1f))
        assertTrue(redrawn(gy = -150f, sx = 1f, sy = 2f))
        assertFalse(redrawn(gx = -150f, sx = 1f, sy = 2f))
        assertFalse(redrawn(gy = -150f, sx = 2f, sy = 1f))
    }

    @Test
    fun 저장한_피벗은_축별로_쓴다() {
        assertTrue(redrawn(gx = 1050f, sx = 2f, pivotX = 100f, pivotY = 0f))
        assertTrue(redrawn(gy = 1050f, sy = 2f, pivotX = 0f, pivotY = 100f))
        assertFalse(redrawn(gx = 1050f, sx = 2f, pivotX = 0f, pivotY = 100f))
        assertFalse(redrawn(gy = 1050f, sy = 2f, pivotX = 100f, pivotY = 0f))
    }

    @Test
    fun 소스_원점은_확인_시점_값을_더해_쓴다() {
        assertTrue(redrawn(gx = 1100f, origin = Offset(-200f, 0f)))
        assertTrue(redrawn(gy = 1100f, origin = Offset(0f, -200f)))
        assertFalse(redrawn(gx = 1100f, origin = Offset(200f, 0f)))
        assertFalse(redrawn(gx = 100f, origin = Offset(0f, 5000f)))
    }
}
