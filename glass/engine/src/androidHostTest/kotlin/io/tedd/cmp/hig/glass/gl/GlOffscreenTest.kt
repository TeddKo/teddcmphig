package io.tedd.cmp.hig.glass.gl

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GlOffscreenTest {
    @Test
    fun 뷰_안에_일부라도_겹치면_밖이_아니다() {
        assertFalse(outsideView(100, 100, 50, 50, 1080, 2280))
        assertFalse(outsideView(-10, 0, 50, 50, 1080, 2280))
        assertFalse(outsideView(1070, 2270, 50, 50, 1080, 2280))
    }

    @Test
    fun 화면_오른쪽으로_밀려난_전환_중_위치는_밖이다() {
        assertTrue(outsideView(1189, 354, 436, 110, 1080, 2280))
        assertTrue(outsideView(1080, 0, 10, 10, 1080, 2280))
    }

    @Test
    fun 맞닿기만_하면_밖이다() {
        assertTrue(outsideView(-50, 0, 50, 50, 1080, 2280))
        assertTrue(outsideView(0, 2280, 50, 50, 1080, 2280))
    }

    @Test
    fun 변형과_피벗을_반영해_밖인지_판정한다() {
        assertTrue(outsideAt(1189f, 354f, 0f, 0f, 1f, 1f, 436, 110, 1080, 2280))
        assertFalse(outsideAt(100f, 100f, 0f, 0f, 1f, 1f, 50, 50, 1080, 2280))
        assertFalse(outsideAt(1100f, 0f, 100f, 0f, 2f, 1f, 100, 50, 1080, 2280))
        assertTrue(outsideAt(1100f, 0f, 0f, 0f, 2f, 1f, 100, 50, 1080, 2280))
    }

    @Test
    fun 소수_좌표_경계에서_원점은_내림_끝은_올림으로_판정한다() {
        assertEquals(1079, deviceOrigin(1079.6f, 0f, 1f))
        assertEquals(-1, deviceOrigin(-0.6f, 0f, 1f))
        assertEquals(2, deviceExtent(1079.6f, 0f, 1f, 1))
        assertEquals(2, deviceExtent(-0.6f, 0f, 1f, 1))
        assertEquals(1079, deviceOrigin(1000f, 159.2f, 0.5f))
        assertFalse(outsideAt(1079.6f, 0f, 0f, 0f, 1f, 1f, 1, 50, 1080, 2280))
        assertFalse(outsideAt(1000f, 0f, 159.2f, 0f, 0.5f, 1f, 1, 50, 1080, 2280))
        assertTrue(outsideAt(1080f, 0f, 0f, 0f, 1f, 1f, 1, 50, 1080, 2280))
        assertTrue(outsideAt(1000f, 0f, 160f, 0f, 0.5f, 1f, 1, 50, 1080, 2280))
        assertFalse(outsideAt(-0.6f, 0f, 0f, 0f, 1f, 1f, 1, 50, 1080, 2280))
        assertTrue(outsideAt(-1f, 0f, 0f, 0f, 1f, 1f, 1, 50, 1080, 2280))
    }

    @Test
    fun 감시_전에는_창이_그려도_확인을_예약하지_않는다() {
        val w = OffscreenWatch()
        assertFalse(w.watching)
        assertFalse(w.onWindowDraw())
    }

    @Test
    fun 건너뛴_뒤_창이_그리면_확인을_한_번만_예약한다() {
        val w = OffscreenWatch()
        w.parked()
        assertTrue(w.onWindowDraw())
        assertFalse(w.onWindowDraw())
    }

    @Test
    fun 계속_밖이면_다시_그리기를_요청하지_않고_감시를_이어간다() {
        val w = OffscreenWatch()
        w.parked()
        repeat(20) {
            assertTrue(w.onWindowDraw())
            assertFalse(w.check(outside = true))
            assertTrue(w.watching)
        }
    }

    @Test
    fun 안으로_들어오면_다시_그리기를_한_번만_요청하고_감시를_끝낸다() {
        val w = OffscreenWatch()
        w.parked()
        w.onWindowDraw()
        assertTrue(w.check(outside = false))
        assertFalse(w.watching)
        assertFalse(w.onWindowDraw())
        assertFalse(w.check(outside = false))
    }

    @Test
    fun 화면_안에서_그리면_감시와_대기_중인_확인을_버린다() {
        val w = OffscreenWatch()
        w.parked()
        w.onWindowDraw()
        w.reset()
        assertFalse(w.watching)
        assertFalse(w.check(outside = false))
        w.parked()
        assertTrue(w.onWindowDraw())
    }

    @Test
    fun 화면_밖에_정지한_뒤_다시_안으로_들어와도_재진입_감시가_동작한다() {
        val w = OffscreenWatch()
        w.parked()
        w.onWindowDraw()
        assertTrue(w.check(outside = false))
        w.parked()
        assertTrue(w.onWindowDraw())
        assertTrue(w.check(outside = false))
    }
}
