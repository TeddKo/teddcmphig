package io.tedd.cmp.hig.tokens.haptics

import android.view.HapticFeedbackConstants as H
import kotlin.test.Test
import kotlin.test.assertEquals

class AndroidHapticMapTest {
    @Test fun selection() {
        assertEquals(H.CLOCK_TICK, AndroidHapticMap.selection(23))
        assertEquals(H.CLOCK_TICK, AndroidHapticMap.selection(33))
        assertEquals(H.SEGMENT_FREQUENT_TICK, AndroidHapticMap.selection(34))
    }

    @Test fun impact() {
        assertEquals(H.KEYBOARD_TAP, AndroidHapticMap.impact(HigImpact.Light, 26))
        assertEquals(H.KEYBOARD_PRESS, AndroidHapticMap.impact(HigImpact.Soft, 27))
        assertEquals(H.CONTEXT_CLICK, AndroidHapticMap.impact(HigImpact.Medium, 23))
        assertEquals(H.CONTEXT_CLICK, AndroidHapticMap.impact(HigImpact.Rigid, 36))
        assertEquals(H.LONG_PRESS, AndroidHapticMap.impact(HigImpact.Heavy, 23))
    }

    @Test fun notification() {
        assertEquals(H.LONG_PRESS, AndroidHapticMap.notification(HigNotification.Success, 29))
        assertEquals(H.CONFIRM, AndroidHapticMap.notification(HigNotification.Success, 30))
        assertEquals(H.LONG_PRESS, AndroidHapticMap.notification(HigNotification.Error, 29))
        assertEquals(H.REJECT, AndroidHapticMap.notification(HigNotification.Error, 30))
        assertEquals(H.LONG_PRESS, AndroidHapticMap.notification(HigNotification.Warning, 36))
    }

    @Test fun toggle() {
        assertEquals(H.CLOCK_TICK, AndroidHapticMap.toggle(true, 33))
        assertEquals(H.TOGGLE_ON, AndroidHapticMap.toggle(true, 34))
        assertEquals(H.TOGGLE_OFF, AndroidHapticMap.toggle(false, 34))
    }
}
