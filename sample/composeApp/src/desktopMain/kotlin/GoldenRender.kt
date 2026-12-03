package io.tedd.cmp.hig.sample

import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import java.io.File
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.sample.catalog.CatalogApp
import org.jetbrains.skia.EncodedImageFormat

/**
 * 헤드리스 렌더: `GoldenRenderKt <outDir> <density> <variant> [scene...]`(variant = regular|clear|tint|none) -> `<outDir>/<scene>.png`. 창을 열지 않는다.
 * [GOLDEN_SCENES] 에 없는 ID(`home`, `settings`, `page:A1`)와 `.json` 경로는 카탈로그 진입점과 같은 `HigTheme { CatalogApp }` 로 렌더하며 variant 는 그대로 전달(`dark`).
 */
fun main(args: Array<String>) {
    System.setProperty("java.awt.headless", "true")
    val out = File(args[0]).also { it.mkdirs() }
    val density = args[1].toFloat()
    val variant = GoldenVariant.of(args[2])
    val variantArg = args[2]
    val scenes = args.drop(3).ifEmpty { GOLDEN_SCENES }
    for (id in scenes) {
        val scene = ImageComposeScene(
            width = (GOLDEN_WIDTH_DP * density).toInt(),
            height = (GOLDEN_HEIGHT_DP * density).toInt(),
            density = Density(density),
        ) {
            if (id in GOLDEN_SCENES) GoldenScene(id, variant)
            else HigTheme { CatalogApp(if (id.endsWith(".json")) File(id).readText() else id, variantArg) }
        }
        repeat(6) { scene.render() }
        val png = scene.render().encodeToData(EncodedImageFormat.PNG)!!.bytes
        scene.close()
        val name = File(id).nameWithoutExtension.replace(':', '_')
        File(out, "$name.png").writeBytes(png)
        println("rendered $id -> ${File(out, "$name.png")}")
    }
}
