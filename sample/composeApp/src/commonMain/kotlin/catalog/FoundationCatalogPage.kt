package io.tedd.cmp.hig.sample.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigDivider
import io.tedd.cmp.hig.components.foundation.HigGlassContainer
import io.tedd.cmp.hig.components.foundation.HigGlassMaterial
import io.tedd.cmp.hig.components.foundation.HigGlassShape
import io.tedd.cmp.hig.components.foundation.HigIcon
import io.tedd.cmp.hig.components.foundation.HigLabel
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LabelStyle
import io.tedd.cmp.hig.components.foundation.higGlass
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.tokens.type.HigTextStyle

/** F1 HigText 페이지: 타이포 계층 전체와 강조. */
@Composable
fun TextCatalogPage() {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        HigTextStyle.entries.forEach { HigText(it.name, style = it) }
        HigText("Headline emphasized", style = HigTextStyle.Headline, emphasized = true)
        HigText("Secondary label", color = HigTheme.colors.secondaryLabel)
    }
}

/** F2 HigIcon 페이지: 글리프 격자와 크기·틴트. */
@Composable
fun IconCatalogPage() {
    val glyphs = listOf(
        HigIcons.Home, HigIcons.Search, HigIcons.Bell, HigIcons.Settings, HigIcons.Share,
        HigIcons.Heart, HigIcons.Star, HigIcons.Person, HigIcons.Calendar, HigIcons.Clock,
    )
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) { glyphs.take(5).forEach { HigIcon(it, it.name, Modifier.size(28.dp)) } }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            glyphs.drop(5).forEach { HigIcon(it, it.name, Modifier.size(28.dp), tint = HigTheme.colors.accent) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(16, 24, 32, 44).forEach { HigIcon(HigIcons.StarFilled, null, size = it.dp, tint = HigTheme.colors.systemYellow) }
        }
    }
}

/** F3 HigLabel 페이지: 세 가지 스타일. */
@Composable
fun LabelCatalogPage() {
    val icon = HigIcons.Heart.imageVector()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        LabelStyle.entries.forEach { HigLabel(it.name, icon, style = it) }
    }
}

/** F4 HigDivider 페이지: 가로·들여쓰기·세로. */
@Composable
fun DividerCatalogPage() {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HigText("Full width")
        HigDivider()
        HigText("Inset 32dp")
        HigDivider(inset = 32.dp)
        Row(Modifier.height(32.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            HigText("Left"); HigDivider(vertical = true); HigText("Right")
        }
    }
}

/** F5 HigGlassContainer 페이지: 그라데이션 배경 위 캡슐·원·둥근사각 글래스(Regular/Clear). */
@Composable
fun GlassContainerCatalogPage() {
    val c = HigTheme.colors
    HigGlassContainer(
        background = { Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(c.systemBlue, c.systemPink, c.systemYellow)))) },
        modifier = Modifier.fillMaxWidth().height(200.dp),
    ) {
        Column(Modifier.align(Alignment.Center), verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            HigText("Regular capsule", Modifier.higGlass(HigGlassShape.Capsule).padding(horizontal = 20.dp, vertical = 10.dp))
            HigText("Clear rounded", Modifier.higGlass(HigGlassShape.Rounded(16.dp), HigGlassMaterial.Clear).padding(horizontal = 20.dp, vertical = 10.dp))
            Box(Modifier.size(52.dp).higGlass(HigGlassShape.Circle), contentAlignment = Alignment.Center) { HigIcon(HigIcons.Heart, "Heart") }
        }
    }
}
