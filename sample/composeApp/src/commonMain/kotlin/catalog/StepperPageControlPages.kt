package io.tedd.cmp.hig.sample.catalog

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.selection.HigPageControl
import io.tedd.cmp.hig.components.selection.HigStepper
import io.tedd.cmp.hig.components.selection.PageControlBackground
import io.tedd.cmp.hig.tokens.type.HigTextStyle

/** S6 HigStepper 데모: 범위 0..10, 끝값 비활성, step 5, 길게 누름 자동 반복(0..1000), 비활성. */
@Composable
fun StepperPage() {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        var a by remember { mutableIntStateOf(5) }
        var b by remember { mutableIntStateOf(0) }
        var c by remember { mutableIntStateOf(500) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HigText("Value $a (0..10)"); HigStepper(a, { a = it }, 0..10)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HigText("Step 5: $b"); HigStepper(b, { b = it }, 0..20, step = 5)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HigText("Hold to repeat: $c"); HigStepper(c, { c = it }, 0..1000)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HigText("Disabled"); HigStepper(3, {}, 0..10, enabled = false)
        }
    }
}

/** S8 HigPageControl 데모: 5점, overflow 20점, Prominent/Minimal, 페이저 연동(스냅 스프링). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PageControlPage() {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        var p5 by remember { mutableIntStateOf(2) }
        var p20 by remember { mutableIntStateOf(10) }
        var pm by remember { mutableIntStateOf(1) }
        HigText("5 pages", style = HigTextStyle.Footnote)
        HigPageControl(5, p5, { p5 = it })
        HigText("20 pages (overflow)", style = HigTextStyle.Footnote)
        HigPageControl(20, p20, { p20 = it })
        HigText("Prominent", style = HigTextStyle.Footnote)
        HigPageControl(5, p5, { p5 = it }, background = PageControlBackground.Prominent)
        HigText("Minimal (no scrub)", style = HigTextStyle.Footnote)
        HigPageControl(5, pm, { pm = it }, background = PageControlBackground.Minimal)
        HigText("Pager", style = HigTextStyle.Footnote)
        val pager = rememberPagerState { 6 }
        HorizontalPager(pager, Modifier.fillMaxWidth().height(80.dp)) { page ->
            Box(Modifier.fillMaxWidth().height(80.dp), contentAlignment = Alignment.Center) { HigText("Page ${page + 1}") }
        }
        HigPageControl(pager)
    }
}
