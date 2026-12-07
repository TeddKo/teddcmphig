package io.tedd.cmp.hig.components

import io.tedd.cmp.hig.components.navigation.VerticalBarEdge
import io.tedd.cmp.hig.components.navigation.verticalBarEdge
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NavBarEdgeTest {
    @Test
    fun 오른쪽만_84면_오른쪽() = assertEquals(VerticalBarEdge.Right, verticalBarEdge(0f, 84f))

    @Test
    fun 왼쪽만_84면_왼쪽() = assertEquals(VerticalBarEdge.Left, verticalBarEdge(84f, 0f))

    @Test
    fun 일반_가로_양쪽_인셋은_null() = assertNull(verticalBarEdge(62f, 62f))

    @Test
    fun 인셋_없음은_null() = assertNull(verticalBarEdge(0f, 0f))

    @Test
    fun 한쪽이_80_미만이면_null() = assertNull(verticalBarEdge(0f, 79f))

    @Test
    fun 경계_80은_세로_바() = assertEquals(VerticalBarEdge.Right, verticalBarEdge(0f, 80f))
}
