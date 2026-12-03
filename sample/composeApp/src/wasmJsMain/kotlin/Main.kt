package io.tedd.cmp.hig.sample

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.sample.catalog.CatalogApp
import kotlinx.browser.window

/** URL 쿼리 `?scene=<id>&variant=<v>` 로 장면 직행(Android intent extra·iOS `-scene` 과 동일 의미). */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val query = window.location.search.removePrefix("?").split('&').filter { '=' in it }
        .associate { it.substringBefore('=') to it.substringAfter('=') }
    ComposeViewport { HigTheme { CatalogApp(query["scene"], query["variant"]) } }
}
