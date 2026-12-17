package io.tedd.cmp.hig.components.foundation

import platform.Foundation.NSUserDefaults
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class HigGlassTintIosTest {
    private val suite = "io.tedd.cmp.hig.components.test.glassTint"
    private val defaults = NSUserDefaults(suiteName = suite)

    @AfterTest fun clear() {
        defaults.removePersistentDomainForName(suite)
    }

    @Test fun defaultReaderReadsUiKitDomain() {
        val system = NSUserDefaults(suiteName = SystemGlassTintSuite)
        val saved = system.objectForKey(SystemGlassTintKey)
        try {
            system.setFloat(0.85f, SystemGlassTintKey)
            assertEquals(HigGlassTint.Amount(0.85f), systemGlassTintReader())
        } finally {
            if (saved == null) system.removeObjectForKey(SystemGlassTintKey) else system.setObject(saved, SystemGlassTintKey)
        }
    }

    @Test fun readsUiKitDomainAndKey() {
        assertEquals("com.apple.UIKit", SystemGlassTintSuite)
        assertEquals("UIViewGlassTintAmount", SystemGlassTintKey)
    }

    @Test fun storedAmountBecomesTint() {
        defaults.setFloat(0.2f, SystemGlassTintKey)
        assertEquals(HigGlassTint.Amount(0.2f), readGlassTint(defaults))
        assertEquals(4, readGlassTint(defaults).step)
    }

    @Test fun missingOrNonNumberIsDefault() {
        assertEquals(HigGlassTint.Default, readGlassTint(defaults))
        defaults.setObject("x", SystemGlassTintKey)
        assertEquals(HigGlassTint.Default, readGlassTint(defaults))
        assertEquals(HigGlassTint.Default, readGlassTint(null))
    }
}
