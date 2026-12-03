package io.tedd.cmp.hig.tokens.haptics

import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

internal object AndroidHapticMap {
    fun selection(sdk: Int): Int =
        if (sdk >= 34) HapticFeedbackConstants.SEGMENT_FREQUENT_TICK else HapticFeedbackConstants.CLOCK_TICK

    fun impact(style: HigImpact, sdk: Int): Int = when (style) {
        HigImpact.Light, HigImpact.Soft ->
            if (sdk >= 27) HapticFeedbackConstants.KEYBOARD_PRESS else HapticFeedbackConstants.KEYBOARD_TAP
        HigImpact.Medium, HigImpact.Rigid -> HapticFeedbackConstants.CONTEXT_CLICK
        HigImpact.Heavy -> HapticFeedbackConstants.LONG_PRESS
    }

    fun notification(type: HigNotification, sdk: Int): Int = when (type) {
        HigNotification.Success -> if (sdk >= 30) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS
        HigNotification.Error -> if (sdk >= 30) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
        HigNotification.Warning -> HapticFeedbackConstants.LONG_PRESS
    }

    fun toggle(on: Boolean, sdk: Int): Int = when {
        sdk >= 34 -> if (on) HapticFeedbackConstants.TOGGLE_ON else HapticFeedbackConstants.TOGGLE_OFF
        else -> selection(sdk)
    }
}

private class AndroidHaptics(private val view: View) : HigHaptics {
    private val sdk = android.os.Build.VERSION.SDK_INT
    override fun selection() { view.performHapticFeedback(AndroidHapticMap.selection(sdk)) }
    override fun impact(style: HigImpact, intensity: Float) { view.performHapticFeedback(AndroidHapticMap.impact(style, sdk)) }
    override fun notification(type: HigNotification) { view.performHapticFeedback(AndroidHapticMap.notification(type, sdk)) }
    override fun toggle(on: Boolean) { view.performHapticFeedback(AndroidHapticMap.toggle(on, sdk)) }
}

@Composable
internal actual fun rememberPlatformHaptics(): HigHaptics {
    val view = LocalView.current
    return remember(view) { AndroidHaptics(view) }
}
