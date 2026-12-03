package io.tedd.cmp.hig.sample

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.sample.catalog.CatalogApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scene = intent.getStringExtra("scene")
        val variant = intent.getStringExtra("variant")
        if (scene != "overscroll") {
            enableEdgeToEdge(navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false
        }
        setContent { if (scene == "overscroll") OverscrollScene(intent.getStringExtra("start")) else HigTheme { CatalogApp(scene, variant) } }
    }
}
