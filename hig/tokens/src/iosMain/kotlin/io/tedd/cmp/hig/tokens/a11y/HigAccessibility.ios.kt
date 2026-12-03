package io.tedd.cmp.hig.tokens.a11y

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIAccessibilityBoldTextStatusDidChangeNotification
import platform.UIKit.UIAccessibilityDarkerSystemColorsEnabled
import platform.UIKit.UIAccessibilityDarkerSystemColorsStatusDidChangeNotification
import platform.UIKit.UIAccessibilityIsBoldTextEnabled
import platform.UIKit.UIAccessibilityIsOnOffSwitchLabelsEnabled
import platform.UIKit.UIAccessibilityIsReduceMotionEnabled
import platform.UIKit.UIAccessibilityIsReduceTransparencyEnabled
import platform.UIKit.UIAccessibilityOnOffSwitchLabelsDidChangeNotification
import platform.UIKit.UIAccessibilityReduceMotionStatusDidChangeNotification
import platform.UIKit.UIAccessibilityReduceTransparencyStatusDidChangeNotification
import platform.UIKit.UIAccessibilityShouldDifferentiateWithoutColor
import platform.UIKit.UIAccessibilityShouldDifferentiateWithoutColorDidChangeNotification
import platform.UIKit.UIApplication
import platform.UIKit.UIContentSizeCategoryDidChangeNotification

private fun readIosAccessibility() = HigAccessibility(
    reduceMotion = UIAccessibilityIsReduceMotionEnabled(),
    reduceTransparency = UIAccessibilityIsReduceTransparencyEnabled(),
    increaseContrast = UIAccessibilityDarkerSystemColorsEnabled(),
    boldText = UIAccessibilityIsBoldTextEnabled(),
    contentSize = HigContentSize.fromIosCategory(UIApplication.sharedApplication.preferredContentSizeCategory),
    onOffLabels = UIAccessibilityIsOnOffSwitchLabelsEnabled(),
    differentiateWithoutColor = UIAccessibilityShouldDifferentiateWithoutColor(),
)

@Composable
actual fun rememberSystemAccessibility(): HigAccessibility {
    var value by remember { mutableStateOf(readIosAccessibility()) }
    DisposableEffect(Unit) {
        val center = NSNotificationCenter.defaultCenter
        val names = listOf(
            UIAccessibilityReduceMotionStatusDidChangeNotification,
            UIAccessibilityReduceTransparencyStatusDidChangeNotification,
            UIAccessibilityDarkerSystemColorsStatusDidChangeNotification,
            UIAccessibilityBoldTextStatusDidChangeNotification,
            UIAccessibilityOnOffSwitchLabelsDidChangeNotification,
            UIAccessibilityShouldDifferentiateWithoutColorDidChangeNotification,
            UIContentSizeCategoryDidChangeNotification,
        )
        val tokens = names.map { name ->
            center.addObserverForName(name, null, NSOperationQueue.mainQueue) { value = readIosAccessibility() }
        }
        value = readIosAccessibility()
        onDispose { tokens.forEach(center::removeObserver) }
    }
    return value
}
