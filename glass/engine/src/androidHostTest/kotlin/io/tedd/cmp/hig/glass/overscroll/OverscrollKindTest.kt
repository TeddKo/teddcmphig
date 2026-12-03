package io.tedd.cmp.hig.glass.overscroll

import kotlin.test.Test
import kotlin.test.assertEquals

class OverscrollKindTest {
    @Test
    fun api23to30_stretchImplementation() {
        for (sdk in 23..30) assertEquals(OverscrollKind.Stretch, overscrollKindFor(sdk), "sdk=$sdk")
    }

    @Test
    fun api31plus_platform() {
        for (sdk in 31..37) assertEquals(OverscrollKind.Platform, overscrollKindFor(sdk), "sdk=$sdk")
    }
}
