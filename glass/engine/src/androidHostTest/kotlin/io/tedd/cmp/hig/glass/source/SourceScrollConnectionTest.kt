package io.tedd.cmp.hig.glass.source

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.unit.Velocity
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class SourceScrollConnectionTest {
    private fun source() = GlassSource()

    @Test
    fun 자식_스크롤이_소비되면_에포크가_오른다() {
        val s = source()
        val start = s.epoch
        s.scrollConnection.onPostScroll(Offset(0f, 12f), Offset.Zero, NestedScrollSource.UserInput)
        assertEquals(start + 1, s.epoch)
    }

    @Test
    fun 소비가_없고_잔여량만_있는_오버스크롤은_에포크를_올리지_않는다() {
        val s = source()
        val start = s.epoch
        s.scrollConnection.onPostScroll(Offset.Zero, Offset(0f, 5f), NestedScrollSource.UserInput)
        assertEquals(start, s.epoch)
    }

    @Test
    fun 이동량이_전혀_없으면_에포크는_그대로다() {
        val s = source()
        val start = s.epoch
        s.scrollConnection.onPostScroll(Offset.Zero, Offset.Zero, NestedScrollSource.UserInput)
        assertEquals(start, s.epoch)
    }

    @Test
    fun 플링이_끝나면_에포크가_오른다() {
        val s = source()
        val start = s.epoch
        runBlocking { s.scrollConnection.onPostFling(Velocity.Zero, Velocity.Zero) }
        assertEquals(start + 1, s.epoch)
    }

    @Test
    fun 스크롤_연결은_이벤트를_소비하지_않는다() {
        val s = source()
        assertEquals(Offset.Zero, s.scrollConnection.onPostScroll(Offset(0f, 9f), Offset(0f, 3f), NestedScrollSource.SideEffect))
        assertEquals(Velocity.Zero, runBlocking { s.scrollConnection.onPostFling(Velocity(0f, 9f), Velocity(0f, 3f)) })
    }

    @Test
    fun 소스_한정자는_스크롤_연결과_소스_요소를_모두_건다() {
        val count = Modifier.glassSource(source()).foldIn(0) { n, _ -> n + 1 }
        assertEquals(2, count)
    }
}
