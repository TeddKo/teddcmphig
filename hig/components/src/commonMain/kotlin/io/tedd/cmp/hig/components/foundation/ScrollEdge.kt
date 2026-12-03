package io.tedd.cmp.hig.components.foundation

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.glass.node.glass
import io.tedd.cmp.hig.components.glass.GlassPresets
import io.tedd.cmp.hig.tokens.motion.MotionSpring

/** 스크롤 에지 알파 마스크: 바 쪽 가장자리가 불투명이고 콘텐츠 쪽으로 옅어진다. [hard] 면 전 구간 불투명. */
internal fun scrollEdgeMask(top: Boolean, hard: Boolean): Brush {
    val stops = if (hard) arrayOf(0f to Color.Black, 1f to Color.Black)
    else arrayOf(0f to Color.Black, 0.6f to Color.Black.copy(alpha = 0.6f), 1f to Color.Transparent)
    val ordered = if (top) stops else stops.map { (1f - it.first) to it.second }.reversed().toTypedArray()
    return Brush.verticalGradient(colorStops = ordered)
}

/** 부드러운 스크롤 에지가 블러 위에 얹는 배경색 면사 알파. */
internal const val ScrollEdgeSoftVeilAlpha = 0.85f

/**
 * 스크롤 에지 아래 페이지에 실제로 얹히는 가림막(배경색 알파 [ScrollEdgeSoftVeilAlpha] × 마스크)만 그린다.
 * 에지 글래스는 소스 밖에 놓여 소스를 읽는 렌즈가 보지 못하므로, 렌즈가 화면에 보이는 가림막을 겹쳐 읽도록 별도 소스에 기록하는 용도다(블러는 제외).
 */
internal fun Modifier.drawScrollEdgeVeil(bg: Color, top: Boolean): Modifier = drawBehind {
    val a = ScrollEdgeSoftVeilAlpha
    val stops = arrayOf(0f to bg.copy(alpha = a), 0.6f to bg.copy(alpha = 0.6f * a), 1f to bg.copy(alpha = 0f))
    val ordered = if (top) stops else stops.map { (1f - it.first) to it.second }.reversed().toTypedArray()
    drawRect(Brush.verticalGradient(colorStops = ordered))
}

enum class ScrollEdgeStyle { Automatic, Soft, Hard }

enum class VerticalEdge { Top, Bottom }

/** 콘텐츠가 바 아래로 들어왔을 때 바 배경이 불투명해지는 속도(K §11: PocketBlur 불투명도 스프링 987/62.83 진입, 322.3/35.9 이탈). */
internal val ScrollEdgeIn = MotionSpring.fromCa(1f, 987f, 62.83f)
internal val ScrollEdgeOut = MotionSpring.fromCa(1f, 322.3f, 35.9f)

/**
 * iOS 26 스크롤 에지 효과(F6): 바 뒤 콘텐츠를 흐리게+옅게 하는 띠. 이 노드의 영역 전체가 띠이며, 스캐폴드가 바 높이+확장분으로 크기를 정한다.
 * 글래스 소스(G1)가 있으면 굴절 없는 블러 띠에 세로 알파 마스크를, 없거나 투명도 줄이기면 배경색 그라데이션으로 대체한다.
 * [visible] 0..1 은 draw 단계에서 읽는다(스크롤 진입 여부 애니메이션).
 */
@Composable
fun Modifier.higScrollEdgeEffect(
    edge: VerticalEdge,
    style: ScrollEdgeStyle = ScrollEdgeStyle.Automatic,
    visible: () -> Float = { 1f },
): Modifier {
    val sources = rememberLocalGlassSources()
    val bg = LocalHigBackground.current
    val colors = HigTheme.colors
    val resolved = if (style == ScrollEdgeStyle.Automatic) ScrollEdgeStyle.Soft else style
    val hard = resolved == ScrollEdgeStyle.Hard
    val sep = colors.separator
    val top = edge == VerticalEdge.Top
    fun mask(): Brush = scrollEdgeMask(top, hard)
    val line = Modifier.drawBehind {
        if (hard) {
            val h = 1f
            drawRect(sep, topLeft = androidx.compose.ui.geometry.Offset(0f, if (top) size.height - h else 0f), size = androidx.compose.ui.geometry.Size(size.width, h))
        }
    }
    val layer = Modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen; alpha = visible() }
    if (sources == null || HigTheme.accessibility.reduceTransparency) {
        return this.then(layer).then(line).drawBehind { drawRect(mask(), alpha = 1f, blendMode = BlendMode.SrcOver); drawRect(bg.copy(alpha = if (hard) 0.95f else 0.8f), blendMode = BlendMode.SrcIn) }
    }
    val spec = GlassPresets.scrollEdge(hard)
    val own = rememberOwnReach()
    val veil = remember(bg, hard) { bg.copy(alpha = if (hard) 0.95f else ScrollEdgeSoftVeilAlpha) }
    return this.then(layer).then(line)
        .drawWithContent { drawContent(); drawRect(mask(), blendMode = BlendMode.DstIn) }
        .then(own.modifier)
        .glass(sources, ZeroProgress, { spec }, reach = own.reach, surface = { drawRect(veil) })
}
