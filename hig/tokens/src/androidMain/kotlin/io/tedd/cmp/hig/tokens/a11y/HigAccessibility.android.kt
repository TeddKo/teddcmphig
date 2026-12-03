package io.tedd.cmp.hig.tokens.a11y

import android.app.UiModeManager
import android.content.Context
import android.content.res.Configuration
import android.database.ContentObserver
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity

private const val HIGH_TEXT_CONTRAST = "high_text_contrast_enabled"

internal fun androidAccessibility(
    animatorScale: Float,
    highTextContrast: Boolean,
    uiContrast: Float,
    fontWeightAdjustment: Int,
    fontScale: Float,
): HigAccessibility = HigAccessibility(
    reduceMotion = animatorScale == 0f,
    increaseContrast = highTextContrast || uiContrast >= 0.5f,
    boldText = fontWeightAdjustment != Configuration.FONT_WEIGHT_ADJUSTMENT_UNDEFINED && fontWeightAdjustment > 0,
    contentSize = HigContentSize.fromFontScale(fontScale),
)

private class Reading(val animatorScale: Float, val highTextContrast: Boolean)

private fun Context.readSettings() = Reading(
    animatorScale = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f),
    highTextContrast = Settings.Secure.getInt(contentResolver, HIGH_TEXT_CONTRAST, 0) == 1,
)

@Composable
actual fun rememberSystemAccessibility(): HigAccessibility {
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val fontScale = LocalDensity.current.fontScale
    var reading by remember(context) { mutableStateOf(context.readSettings()) }
    DisposableEffect(context) {
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) { reading = context.readSettings() }
        }
        val cr = context.contentResolver
        cr.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer)
        cr.registerContentObserver(Settings.Secure.getUriFor(HIGH_TEXT_CONTRAST), false, observer)
        reading = context.readSettings()
        onDispose { cr.unregisterContentObserver(observer) }
    }
    val sdk = Build.VERSION.SDK_INT
    var uiContrast by remember(context) { mutableStateOf(0f) }
    DisposableEffect(context) {
        if (Build.VERSION.SDK_INT >= 34) {
            val manager = context.getSystemService(UiModeManager::class.java)
            val listener = UiModeManager.ContrastChangeListener { uiContrast = it }
            uiContrast = manager.contrast
            manager.addContrastChangeListener(context.mainExecutor, listener)
            onDispose { manager.removeContrastChangeListener(listener) }
        } else {
            onDispose {}
        }
    }
    val weight = if (sdk >= 31) config.fontWeightAdjustment else Configuration.FONT_WEIGHT_ADJUSTMENT_UNDEFINED
    return androidAccessibility(reading.animatorScale, reading.highTextContrast, uiContrast, weight, fontScale)
}
