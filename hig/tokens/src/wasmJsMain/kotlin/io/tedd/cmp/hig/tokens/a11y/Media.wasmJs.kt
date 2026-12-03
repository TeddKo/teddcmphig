@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package io.tedd.cmp.hig.tokens.a11y

private fun matchMediaOf(query: String): JsAny = js("window.matchMedia(query)")
private fun matchesOf(mql: JsAny): Boolean = js("mql.matches")
private fun listen(mql: JsAny, cb: () -> Unit): JsAny =
    js("(() => { mql.addEventListener('change', cb); return () => mql.removeEventListener('change', cb); })()")
private fun invoke(f: JsAny) { js("f()") }

internal actual fun mediaMatches(query: String): Boolean = matchesOf(matchMediaOf(query))

internal actual fun observeMedia(query: String, onChange: () -> Unit): () -> Unit {
    val dispose = listen(matchMediaOf(query), onChange)
    return { invoke(dispose) }
}
