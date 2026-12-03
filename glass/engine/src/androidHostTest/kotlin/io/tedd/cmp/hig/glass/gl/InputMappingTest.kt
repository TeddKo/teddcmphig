package io.tedd.cmp.hig.glass.gl

import kotlin.test.Test
import kotlin.test.assertEquals

class InputMappingTest {
    private fun map(m: FloatArray, x: Float, y: Float) = floatArrayOf(m[0] * x + m[1] * y + m[2], m[3] * x + m[4] * y + m[5])

    private fun assertPoint(expected: FloatArray, actual: FloatArray) {
        assertEquals(expected[0], actual[0], 1e-3f)
        assertEquals(expected[1], actual[1], 1e-3f)
    }

    private fun mapping(
        gx: Float = 0f, gy: Float = 0f, pivotX: Float = 0f, pivotY: Float = 0f, fx: Float = 1f, fy: Float = 1f, margin: Float = 0f,
        tx: Float = 0f, ty: Float = 0f, rot: Float = 0f, lsx: Float = 1f, lsy: Float = 1f, cx: Float = 50f, cy: Float = 50f,
    ): FloatArray = FloatArray(6).also { inputMapping(it, gx, gy, pivotX, pivotY, fx, fy, margin, tx, ty, rot, lsx, lsy, cx, cy) }

    @Test
    fun 항등_변환은_합성_좌표를_그대로_소스_좌표로_돌린다() {
        assertPoint(floatArrayOf(13f, 29f), map(mapping(), 13f, 29f))
    }

    @Test
    fun 마진과_글래스_원점은_소스_좌표_이동으로_환산된다() {
        assertPoint(floatArrayOf(100f + 5f - 8f, 200f + 7f - 8f), map(mapping(gx = 100f, gy = 200f, margin = 8f), 5f, 7f))
    }

    @Test
    fun F14_배율은_피벗을_고정점으로_하고_소스를_배율만큼_성기게_읽는다() {
        val m = mapping(gx = 40f, gy = 60f, pivotX = 10f, pivotY = 20f, fx = 2f, fy = 0.5f)
        assertPoint(floatArrayOf(50f, 80f), map(m, 10f, 20f))
        assertPoint(floatArrayOf(40f + 10f + 2f * 4f, 60f + 20f + 0.5f * 6f), map(m, 14f, 26f))
    }

    @Test
    fun 층_이동은_읽는_위치를_반대로_옮긴다() {
        assertPoint(floatArrayOf(3f - 11f, 4f + 6f), map(mapping(tx = 11f, ty = -6f), 3f, 4f))
    }

    @Test
    fun 층_회전과_배율은_층_중심_기준_역변환이다() {
        assertPoint(floatArrayOf(50f, 40f), map(mapping(rot = 90f), 60f, 50f))
        assertPoint(floatArrayOf(50f + 5f, 50f), map(mapping(lsx = 2f), 60f, 50f))
    }
}
