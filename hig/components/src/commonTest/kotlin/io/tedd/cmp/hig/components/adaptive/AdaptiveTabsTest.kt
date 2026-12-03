package io.tedd.cmp.hig.components.adaptive

import io.tedd.cmp.hig.icons.HigIcons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AdaptiveTabsTest {
    private val tabs = collectAdaptiveTabs {
        tab("home", "Home", HigIcons.Home, HigIcons.HomeFilled)
        tab("search", "Explore", HigIcons.Search, badge = "3")
        tab("alerts", "Alerts", HigIcons.Bell, HigIcons.BellFilled)
    }

    @Test fun collectsInDeclarationOrderWithSelectedIconDefaultingToIcon() {
        assertEquals(listOf("home", "search", "alerts"), tabs.map { it.key })
        assertEquals(HigIcons.HomeFilled, tabs[0].selectedIcon)
        assertEquals(HigIcons.Search, tabs[1].selectedIcon)
        assertEquals("3", tabs[1].badge)
        assertNull(tabs[0].badge)
    }

    @Test fun selectedKeyMapsToTabBarIndexAndMissingKeyFallsBackToFirst() {
        assertEquals(2, tabs.tabBarIndex("alerts"))
        assertEquals(0, tabs.tabBarIndex("missing"))
    }

    @Test fun sidebarShowsFilledIconOnlyOnSelectedItem() {
        assertEquals(HigIcons.HomeFilled, tabs[0].sidebarIcon(selected = true))
        assertEquals(HigIcons.Home, tabs[0].sidebarIcon(selected = false))
    }
}
