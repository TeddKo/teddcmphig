package io.tedd.cmp.hig.components.foundation

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Color
import android.os.Build
import android.view.View
import android.view.WindowInsetsController
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalView

internal tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Suppress("DEPRECATION")
@Composable
actual fun SystemBars(darkIcons: Boolean) {
    val view = LocalView.current
    if (view.isInEditMode) return
    DisposableEffect(view, darkIcons) {
        val window = view.context.findActivity()?.window ?: return@DisposableEffect onDispose {}
        val statusColor = window.statusBarColor
        val navColor = window.navigationBarColor
        val visibility = window.decorView.systemUiVisibility
        val appearance = if (Build.VERSION.SDK_INT >= 30) window.insetsController?.systemBarsAppearance else null
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            window.insetsController?.setSystemBarsAppearance(if (darkIcons) mask else 0, mask)
        } else {
            var light = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            if (Build.VERSION.SDK_INT >= 26) light = light or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            val base = visibility or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            window.decorView.systemUiVisibility = if (darkIcons) base or light else base and light.inv()
        }
        onDispose {
            window.statusBarColor = statusColor
            window.navigationBarColor = navColor
            if (Build.VERSION.SDK_INT >= 30) {
                if (appearance != null) {
                    val mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                    window.insetsController?.setSystemBarsAppearance(appearance, mask)
                }
            } else {
                window.decorView.systemUiVisibility = visibility
            }
        }
    }
}
