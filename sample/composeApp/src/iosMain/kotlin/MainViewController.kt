package io.tedd.cmp.hig.sample

import androidx.compose.ui.window.ComposeUIViewController
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.sample.catalog.CatalogApp
import io.tedd.cmp.hig.sample.catalog.DarkOverrideStore
import platform.Foundation.NSUserDefaults

/** 첫 composition 이전에 제로랙 캡처를 켜고 카탈로그를 호스팅. 실행 인자 `-scene <id>`(골든 장면·`settings`·`page:<ID>`·json), `-variant <v>`. */
fun MainViewController() = run {
    val defaults = NSUserDefaults.standardUserDefaults
    val scene = defaults.stringForKey("scene")
    val variant = defaults.stringForKey("variant")
    val darkStore = object : DarkOverrideStore {
        override fun load(): Boolean? = if (defaults.objectForKey("catalogDark") != null) defaults.boolForKey("catalogDark") else null

        override fun save(value: Boolean?) = if (value == null) defaults.removeObjectForKey("catalogDark") else defaults.setBool(value, "catalogDark")
    }
    ComposeUIViewController { HigTheme { CatalogApp(scene, variant, darkStore) } }
}
