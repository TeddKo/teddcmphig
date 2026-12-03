package io.tedd.cmp.hig.tokens.a11y

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity

@Composable
actual fun rememberSystemAccessibility(): HigAccessibility {
    val fontScale = LocalDensity.current.fontScale
    return remember(fontScale) { HigAccessibility(contentSize = HigContentSize.fromFontScale(fontScale)) }
}
