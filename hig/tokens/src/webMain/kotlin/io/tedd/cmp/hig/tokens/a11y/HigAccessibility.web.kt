package io.tedd.cmp.hig.tokens.a11y

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity

internal expect fun mediaMatches(query: String): Boolean

/** change 리스너 등록, 반환값은 해제 함수. */
internal expect fun observeMedia(query: String, onChange: () -> Unit): () -> Unit

@Composable
actual fun rememberSystemAccessibility(): HigAccessibility {
    val fontScale = LocalDensity.current.fontScale
    var tick by remember { mutableStateOf(0) }
    DisposableEffect(Unit) {
        val disposers = HigMediaQueries.All.map { observeMedia(it) { tick++ } }
        onDispose { disposers.forEach { it() } }
    }
    return remember(tick, fontScale) { HigMediaQueries.parse(::mediaMatches, fontScale) }
}
