package io.tedd.cmp.hig.sample.scenes

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.tokens.type.HigTextStyle
import io.tedd.cmp.hig.sample.catalog.SceneComponentRegistry

/** scene json 요소(tools/README.md 스키마). [frame] 은 (x, y, w, h) pt == dp. */
class SceneElement(
    val id: String,
    val kind: String,
    val component: String?,
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val params: Map<String, Any?>,
)

class SceneSpec(val id: String, val width: Float, val height: Float, val background: String?, val elements: List<SceneElement>) {
    companion object {
        @Suppress("UNCHECKED_CAST")
        fun parse(json: String): SceneSpec {
            val root = MiniJson(json).parse() as Map<String, Any?>
            val canvas = root["canvas"] as Map<String, Any?>
            val elements = (root["elements"] as? List<Map<String, Any?>>).orEmpty().map { e ->
                val f = (e["frame"] as List<Any?>).map { (it as Double).toFloat() }
                SceneElement(
                    id = e["id"] as String,
                    kind = e["kind"] as? String ?: "",
                    component = e["component"] as? String,
                    x = f[0], y = f[1], w = f[2], h = f[3],
                    params = e["params"] as? Map<String, Any?> ?: emptyMap(),
                )
            }
            return SceneSpec(
                root["id"] as? String ?: "scene",
                (canvas["w"] as Double).toFloat(), (canvas["h"] as Double).toFloat(),
                root["background"] as? String, elements,
            )
        }
    }
}

/**
 * scene json 을 골든 비교용으로 그린다: 캔버스(pt == dp) 좌상단에 [SceneElement.frame] 위치로 요소를 배치.
 * 요소의 `component` 는 [SceneComponentRegistry] 로 렌더(미등록은 frame 테두리 자리표시자).
 * 호스트는 캔버스 크기 창에서 실행하는 것을 전제로 한다(desktop 헤드리스, 시뮬레이터 402x874).
 */
@Composable
fun SceneRenderer(json: String) {
    val spec = remember(json) { SceneSpec.parse(json) }
    val c = HigTheme.colors
    val bg = when (spec.background) {
        "systemGroupedBackground" -> c.systemGroupedBackground
        "white" -> Color.White
        "black" -> Color.Black
        "systemGray" -> c.systemGray
        else -> c.systemBackground
    }
    Box(Modifier.fillMaxSize().background(bg)) {
        for (e in spec.elements) {
            Box(Modifier.offset(e.x.dp, e.y.dp).size(e.w.dp, e.h.dp), contentAlignment = Alignment.Center) {
                val render = e.component?.let { SceneComponentRegistry[it] }
                if (render != null) render(e) else ScenePlaceholder(e)
            }
        }
    }
}

@Composable
private fun ScenePlaceholder(e: SceneElement) {
    val radius = (e.params["radius"] as? Double)?.toFloat()
    if (e.component == "shape" && radius != null) {
        Box(Modifier.fillMaxSize().background(Color.Black, RoundedCornerShape(radius.dp)))
    } else {
        Box(
            Modifier.fillMaxSize().border(1.dp, HigTheme.colors.secondaryLabel, RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center,
        ) { HigText(e.component ?: e.kind, style = HigTextStyle.Caption2, color = HigTheme.colors.secondaryLabel, maxLines = 1) }
    }
}
