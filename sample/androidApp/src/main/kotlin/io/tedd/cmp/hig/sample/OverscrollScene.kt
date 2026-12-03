package io.tedd.cmp.hig.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.remember
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.model.BodyEffects
import io.tedd.cmp.hig.glass.model.GlassSources
import io.tedd.cmp.hig.glass.model.GlassSpec
import io.tedd.cmp.hig.glass.model.SourceLayer
import io.tedd.cmp.hig.glass.node.glass
import io.tedd.cmp.hig.glass.overscroll.GlassHost
import io.tedd.cmp.hig.glass.source.glassSource
import io.tedd.cmp.hig.glass.source.rememberGlassSource

/** 블러·색·굴절·림·그림자 모두 끈 항등 글래스: 소스 정렬만 본다. */
@OptIn(ExperimentalGlassApi::class)
private val PassThrough = GlassSpec(CornerRadii(0f, 0f, 0f, 0f), BodyEffects(null, 0f, null), null, null, null)

/**
 * V6 정렬 시험 장면 (`--es scene overscroll [--es start bottom]`).
 * 50dp 격자선 목록을 glassSource 로 두고, 가로 30%~90%, 세로 30%~48% 띠의 글래스가
 * 소스를 색·굴절·그림자 없이(항등 스펙) 같은 좌표로 그린다. 띠 안팎 격자선 y 차이가 오버스크롤 재현 오차.
 */
@OptIn(ExperimentalGlassApi::class)
@Composable
fun OverscrollScene(start: String?) {
    val state = rememberLazyListState()
    val base = Color(red = 1f, green = 1f, blue = 1f)
    val page = rememberGlassSource(base)
    val sources = remember(page) { GlassSources(listOf(SourceLayer(page, null)), base) }
    GlassHost {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().glassSource(page)) {
                LazyColumn(state = state, modifier = Modifier.fillMaxSize().background(Color.White)) {
                    items(200) { i ->
                        Box(
                            Modifier.fillMaxWidth().height(50.dp).drawBehind {
                                drawRect(Color(0xFF111111), Offset(0f, size.height / 2 - 1.5.dp.toPx()), Size(size.width, 3.dp.toPx()))
                            },
                        ) {
                            BasicText("row $i", Modifier.padding(start = 8.dp, top = 2.dp), style = TextStyle(fontSize = 11.sp, color = Color.DarkGray))
                        }
                    }
                }
            }
            Box(
                Modifier.layout { m, c ->
                    val w = (c.maxWidth * 0.6f).toInt()
                    val h = (c.maxHeight * 0.18f).toInt()
                    val p = m.measure(Constraints.fixed(w, h))
                    layout(c.maxWidth, c.maxHeight) { p.place((c.maxWidth * 0.3f).toInt(), (c.maxHeight * 0.30f).toInt()) }
                }.glass(sources, { 0f }, { PassThrough }),
            )
        }
    }
    LaunchedEffect(start) { if (start == "bottom") state.scrollToItem(199) }
}
