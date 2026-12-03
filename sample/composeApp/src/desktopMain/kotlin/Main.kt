package io.tedd.cmp.hig.sample

import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.res.loadImageBitmap
import androidx.compose.ui.res.useResource
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.sample.catalog.CatalogApp
import java.io.File

/** 인자: `[scene|scene.json] [variant]`. `.json` 은 파일을 읽어 scene json 으로 넘긴다. */
fun main(args: Array<String>) {
    run(args)
}

private fun run(args: Array<String>) = application {
    val icon = BitmapPainter(useResource("icon.png", ::loadImageBitmap))
    val scene = args.firstOrNull()?.let { if (it.endsWith(".json")) File(it).readText() else it }
    Window(onCloseRequest = ::exitApplication, title = "teddcmphig", icon = icon) {
        HigTheme { CatalogApp(scene, args.getOrNull(1)) }
    }
}
