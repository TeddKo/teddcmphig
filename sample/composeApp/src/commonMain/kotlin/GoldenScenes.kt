package io.tedd.cmp.hig.sample

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.remember
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.model.GlassSources
import io.tedd.cmp.hig.glass.model.SourceLayer
import io.tedd.cmp.hig.glass.node.glass
import io.tedd.cmp.hig.glass.source.glassSource
import io.tedd.cmp.hig.glass.source.rememberGlassSource
import io.tedd.cmp.hig.components.glass.GlassPresets

/** iOS App.swift 장면 포트. 모든 치수는 iOS pt == dp. 골든은 402x874dp(3x)로 촬영됨. 글래스는 공개 [glass] API. */
const val GOLDEN_WIDTH_DP = 402
const val GOLDEN_HEIGHT_DP = 874

/** iPhone 17 Pro 세이프에어리어. Big 장면의 글래스는 이 영역 안(Big 은 중앙, main 은 패딩 기준)에 놓인다. */
const val SAFE_TOP_DP = 62
const val SAFE_BOTTOM_DP = 34

/** 골든 변형. [glass] 가 false 면 글래스 없는 장면(백드롭 참값, 골든 `none`). [tint] 가 있으면 버튼 틴트 면을 얹는다. */
enum class GoldenVariant(val id: String, val glass: Boolean, val tint: Color? = null) {
    None("none", false),
    Regular("regular", true),
    Clear("clear", true),
    Tint("tint", true, Color(0f, 133f / 255f, 253f / 255f)),
    ;

    companion object {
        fun of(id: String?): GoldenVariant = entries.firstOrNull { it.id == id } ?: Regular
    }
}

/** `main` = Pattern 스크롤뷰(offset 0) + 하단 캡슐 바 + 우상단 원, `<pat>_<shape>` = Big 장면. */
val GOLDEN_SCENES: List<String> = listOf(
    "main",
    "v_circle", "v_rect", "h_circle", "h_rect", "split_circle", "hsplit_circle",
    "saw_circle", "saw_rect", "sawy_circle", "sawy_rect",
    "rgbx_rect", "rgbx_bar", "rgbx_small", "rgby_rect", "rgby_bar", "rgby_small",
    "rgb3_rect", "grey_circle",
)

private val CapsuleRadii = GlassPresets.capsuleShape()
private val RoundedRadii = CornerRadii(40f, 40f, 40f, 40f)

private val PatternColors = listOf(
    Color(255, 56, 60), Color(52, 199, 89), Color(0, 136, 255), Color(255, 141, 40),
    Color(203, 48, 224), Color(255, 45, 85), Color(0, 195, 208),
)

@Composable
fun GoldenScene(id: String, variant: GoldenVariant = GoldenVariant.Regular) {
    require(id in GOLDEN_SCENES) { "unknown scene '$id', available: $GOLDEN_SCENES" }
    val page = rememberGlassSource(Color(red = 1f, green = 1f, blue = 1f))
    val sources = remember(page) { GlassSources(listOf(SourceLayer(page, null)), Color(red = 1f, green = 1f, blue = 1f)) }
    val glass: (CornerRadii) -> Modifier = { shape ->
        if (variant.glass) {
            val spec = GlassPresets.button().copy(shape = shape)
            val tint = variant.tint
            Modifier.glass(sources, { 0f }, { spec }, surface = tint?.let { t -> { drawRect(t, alpha = 0.75f) } })
        } else Modifier
    }
    val source = Modifier.fillMaxSize().glassSource(page)
    if (id == "main") MainScene(source, glass) else BigScene(id.substringBefore('_'), id.substringAfter('_'), source, glass)
}

@Composable
private fun MainScene(source: Modifier, glass: (CornerRadii) -> Modifier) {
    Box(Modifier.fillMaxSize()) {
        Canvas(source) { drawMainPattern() }
        Box(
            Modifier.align(Alignment.TopEnd).padding(end = 16.dp, top = (SAFE_TOP_DP + 48).dp).size(64.dp).then(glass(CapsuleRadii)),
        )
        Box(
            Modifier.align(Alignment.BottomCenter).padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = (SAFE_BOTTOM_DP + 16).dp).fillMaxWidth().height(64.dp).then(glass(CapsuleRadii)),
        )
    }
}

private fun DrawScope.drawMainPattern() {
    val d = density
    drawRect(Color.White)
    var x = 0f
    while (x < size.width) { drawRect(Color.Black, Offset(x * d, 0f), Size(d, size.height)); x += 24f }
    var y = 0f
    var k = 0
    while (y * d < size.height) {
        drawRect(Color.Black, Offset(0f, (y + 78) * d), Size(size.width, 2 * d))
        drawCircle(PatternColors[k % PatternColors.size], 28 * d, Offset(44 * d, (y + 40) * d))
        k++; y += 80
    }
}

@Composable
private fun BigScene(pat: String, shape: String, source: Modifier, glass: (CornerRadii) -> Modifier) {
    Box(Modifier.fillMaxSize()) {
        Canvas(source) { drawBigPattern(pat) }
        Box(
            Modifier.fillMaxSize().padding(top = SAFE_TOP_DP.dp, bottom = SAFE_BOTTOM_DP.dp),
            contentAlignment = Alignment.Center,
        ) {
            val (h, s) = when (shape) {
                "bar" -> 64 to CapsuleRadii
                "small" -> 120 to RoundedRadii
                "rect" -> 300 to RoundedRadii
                else -> 300 to CapsuleRadii
            }
            Box(Modifier.width(300.dp).height(h.dp).then(glass(s)))
        }
    }
}

private fun DrawScope.drawBigPattern(pat: String) {
    val d = density
    val w = size.width
    val h = size.height
    drawRect(Color.White)
    /** 줄무늬는 오른쪽/아래 끝까지 덮어 그린다(1/3pt 폭 AA 이음새가 캡처 축소 때 흰 배경을 비치는 것 방지). */
    fun strips(vertical: Boolean, color: (Float) -> Color) {
        val len = if (vertical) w / d else h / d
        var i = 0
        while (i / 3f < len) {
            val p = i / 3f
            val c = color(p)
            if (vertical) drawRect(c, Offset(p * d, 0f), Size(w - p * d, h)) else drawRect(c, Offset(0f, p * d), Size(w, h - p * d))
            i++
        }
    }
    when (pat) {
        "v" -> { var x = 0f; while (x * d < w) { drawRect(Color.Black, Offset(x * d, 0f), Size(4 * d, h)); x += 16f } }
        "h" -> { var y = 0f; while (y * d < h) { drawRect(Color.Black, Offset(0f, y * d), Size(w, 4 * d)); y += 16f } }
        "split" -> drawRect(Color.Black, Offset.Zero, Size(w / 2, h))
        "hsplit" -> drawRect(Color.Black, Offset.Zero, Size(w, h / 2))
        "saw" -> strips(true) { p -> ((p % 40f) / 40f).let { Color(it, it, it) } }
        "sawy" -> strips(false) { p -> ((p % 40f) / 40f).let { Color(it, it, it) } }
        "rgby" -> strips(false) { p -> Color(p * d / h, (p % 40f) / 40f, 0.5f) }
        "rgbx" -> strips(true) { p -> Color(p * d / w, (p % 40f) / 40f, 0.5f) }
        "rgb3" -> {
            val c = listOf(Color(255, 56, 60), Color(52, 199, 89), Color(0f, 0f, 1f), Color(255, 204, 0), Color.Black, Color.White)
            val wd = w / 6
            c.forEachIndexed { i, col -> drawRect(col, Offset(i * wd - 0.5f * d, 0f), Size(wd + d, h)) }
        }
        "grey" -> drawRect(Color(0.5f, 0.5f, 0.5f))
    }
}
