package io.tedd.cmp.hig.tokens.a11y

internal actual fun mediaMatches(query: String): Boolean =
    js("window.matchMedia(query).matches").unsafeCast<Boolean>()

internal actual fun observeMedia(query: String, onChange: () -> Unit): () -> Unit {
    val mql = js("window.matchMedia(query)")
    val listener: (dynamic) -> Unit = { onChange() }
    mql.addEventListener("change", listener)
    return { mql.removeEventListener("change", listener) }
}
