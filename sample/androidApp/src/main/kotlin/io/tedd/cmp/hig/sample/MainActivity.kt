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
import io.tedd.cmp.hig.sample.catalog.DarkOverrideStore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val scene = intent.getStringExtra("scene")
        val variant = intent.getStringExtra("variant")
        if (scene != "overscroll") {
            enableEdgeToEdge(navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false
        }
        val prefs = getSharedPreferences("catalog", MODE_PRIVATE)
        val darkStore = object : DarkOverrideStore {
            override fun load(): Boolean? = if (prefs.contains("dark")) prefs.getBoolean("dark", false) else null

            override fun save(value: Boolean?) = prefs.edit().apply { if (value == null) remove("dark") else putBoolean("dark", value) }.apply()
        }
        setContent { if (scene == "overscroll") OverscrollScene(intent.getStringExtra("start")) else HigTheme { CatalogApp(scene, variant, darkStore) } }
    }
}
