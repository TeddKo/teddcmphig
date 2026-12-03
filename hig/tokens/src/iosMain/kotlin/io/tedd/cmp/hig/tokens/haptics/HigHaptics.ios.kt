package io.tedd.cmp.hig.tokens.haptics

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.cinterop.ExperimentalForeignApi
import platform.UIKit.UIImpactFeedbackGenerator
import platform.UIKit.UIImpactFeedbackStyle
import platform.UIKit.UINotificationFeedbackGenerator
import platform.UIKit.UINotificationFeedbackType
import platform.UIKit.UISelectionFeedbackGenerator

@OptIn(ExperimentalForeignApi::class)
private class IosHaptics : HigHaptics {
    private val selectionGen by lazy { UISelectionFeedbackGenerator() }
    private val notificationGen by lazy { UINotificationFeedbackGenerator() }
    private val impactGens = HigImpact.entries.associateWith { style ->
        lazy {
            UIImpactFeedbackGenerator(
                when (style) {
                    HigImpact.Light -> UIImpactFeedbackStyle.UIImpactFeedbackStyleLight
                    HigImpact.Medium -> UIImpactFeedbackStyle.UIImpactFeedbackStyleMedium
                    HigImpact.Heavy -> UIImpactFeedbackStyle.UIImpactFeedbackStyleHeavy
                    HigImpact.Soft -> UIImpactFeedbackStyle.UIImpactFeedbackStyleSoft
                    HigImpact.Rigid -> UIImpactFeedbackStyle.UIImpactFeedbackStyleRigid
                },
            )
        }
    }

    override fun selection() = selectionGen.selectionChanged()

    override fun impact(style: HigImpact, intensity: Float) =
        impactGens.getValue(style).value.impactOccurredWithIntensity(intensity.coerceIn(0f, 1f).toDouble())

    override fun notification(type: HigNotification) = notificationGen.notificationOccurred(
        when (type) {
            HigNotification.Success -> UINotificationFeedbackType.UINotificationFeedbackTypeSuccess
            HigNotification.Warning -> UINotificationFeedbackType.UINotificationFeedbackTypeWarning
            HigNotification.Error -> UINotificationFeedbackType.UINotificationFeedbackTypeError
        },
    )
}

@Composable
internal actual fun rememberPlatformHaptics(): HigHaptics = remember { IosHaptics() }
