package io.tedd.cmp.hig.components.picker

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.LocalGlassSource
import io.tedd.cmp.hig.glass.source.glassSourceVolatile
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.selection.HigSegmentedControl
import io.tedd.cmp.hig.components.selection.HigSlider
import io.tedd.cmp.hig.tokens.type.HigTextStyle
import kotlin.math.roundToInt

/** 선택 가능한 색 팔레트 탭. */
internal enum class ColorPickerTab(val label: String) { Grid("Grid"), Spectrum("Spectrum"), Sliders("Sliders") }

private val GridCorner = 16.dp
private val PreviewSize = 77.dp
private val PanelGap = 16.dp

/**
 * iOS `ColorPicker` 시트 본문에 해당하는 색 선택기(J S16): 격자 / 스펙트럼 / 슬라이더 세 탭 + 불투명도 슬라이더 + 현재 색 미리보기.
 * 격자는 12x10 절차 생성(iOS 팔레트 복제 아님). 색은 sRGB 이며 display-P3 변환은 하지 않는다.
 * 내부는 HSB 를 따로 들고 있어 채도·명도가 0 인 색에서도 색상 위치가 튀지 않는다.
 */
@Composable
fun HigColorPicker(
    color: Color,
    onColorChange: (Color) -> Unit,
    modifier: Modifier = Modifier,
    supportsOpacity: Boolean = true,
) = ColorPickerContent(color, onColorChange, modifier, supportsOpacity, ColorPickerTab.Grid)

@Composable
internal fun ColorPickerContent(
    color: Color,
    onColorChange: (Color) -> Unit,
    modifier: Modifier,
    supportsOpacity: Boolean,
    initialTab: ColorPickerTab,
) {
    val colors = HigTheme.colors
    val change by rememberUpdatedState(onColorChange)
    var tab by remember { mutableIntStateOf(initialTab.ordinal) }
    var hsb by remember { mutableStateOf(color.toHsb()) }
    if (hsb.toColor().toHex(true) != color.toHex(true)) hsb = color.toHsb()
    val shown = hsb.toColor()
    val opacityOn = supportsOpacity
    fun commit(next: Hsb) {
        val a = if (opacityOn) next.a else 1f
        hsb = next.copy(a = a)
        change(hsb.toColor())
    }
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(PanelGap)) {
        HigSegmentedControl(tab, { tab = it }) { ColorPickerTab.entries.forEach { segment(it.label) } }
        when (ColorPickerTab.entries[tab]) {
            ColorPickerTab.Grid -> GridPane(shown) { commit(it.toHsb().copy(a = hsb.a)) }
            ColorPickerTab.Spectrum -> SpectrumPane(hsb) { commit(it) }
            ColorPickerTab.Sliders -> SlidersPane(shown) { commit(it.toHsb().let { n -> if (n.s == 0f || n.b == 0f) n.copy(h = hsb.h) else n }.copy(a = hsb.a)) }
        }
        if (opacityOn) OpacityRow(hsb) { commit(hsb.copy(a = it)) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(PreviewSize).clip(RoundedCornerShape(GridCorner)).drawChecker().background(shown))
            HigText(shown.toHex(opacityOn && shown.alpha < 1f), color = colors.secondaryLabel, style = HigTextStyle.Subheadline)
        }
    }
}

internal fun Modifier.drawChecker(): Modifier = drawBehind {
    val cell = 8.dp.toPx()
    drawRect(Color.White)
    var y = 0f
    var row = 0
    while (y < size.height) {
        var x = if (row % 2 == 0) cell else 0f
        while (x < size.width) {
            drawRect(Color(0.8f, 0.8f, 0.8f), Offset(x, y), Size(minOf(cell, size.width - x), minOf(cell, size.height - y)))
            x += 2 * cell
        }
        y += cell
        row++
    }
}

@Composable
private fun GridPane(color: Color, onPick: (Color) -> Unit) {
    val haptics = HigTheme.haptics
    val pick by rememberUpdatedState(onPick)
    val selected = gridSelection(color)
    val cur by rememberUpdatedState(selected)
    fun select(r: Int, c: Int) {
        val rr = r.coerceIn(0, GridRows - 1)
        val cc = c.mod(GridColumns)
        if (cur != rr to cc) haptics.selection()
        pick(ColorGrid[rr][cc])
    }
    val shape = RoundedCornerShape(GridCorner)
    Canvas(
        Modifier.fillMaxWidth().aspectRatio(GridColumns.toFloat() / GridRows).clip(shape)
            .semantics {
                role = Role.Button
                contentDescription = "Color grid"
                stateDescription = color.toHex()
                customActions = listOf(
                    CustomAccessibilityAction("Next hue") { val (r, c) = cur ?: (1 to -1); select(maxOf(r, 1), c + 1); true },
                    CustomAccessibilityAction("Previous hue") { val (r, c) = cur ?: (1 to 1); select(maxOf(r, 1), c - 1); true },
                    CustomAccessibilityAction("Lighter") { val (r, c) = cur ?: (1 to 0); select(r + 1, c); true },
                    CustomAccessibilityAction("Darker") { val (r, c) = cur ?: (2 to 0); select(r - 1, c); true },
                )
            }
            .onKeyEvent { e ->
                if (e.type != KeyEventType.KeyDown) return@onKeyEvent false
                val (r, c) = cur ?: (0 to 0)
                when (e.key) {
                    Key.DirectionRight -> select(r, c + 1)
                    Key.DirectionLeft -> select(r, c - 1)
                    Key.DirectionDown -> select(r + 1, c)
                    Key.DirectionUp -> select(r - 1, c)
                    else -> return@onKeyEvent false
                }
                true
            }
            .focusable()
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var last: Pair<Int, Int>? = null
                    fun at(p: Offset) {
                        val cell = gridCellAt(p.x, p.y, size.width.toFloat(), size.height.toFloat())
                        if (cell != last) { last = cell; select(cell.first, cell.second) }
                    }
                    at(down.position)
                    drag(down.id) { c -> at(c.position); c.consume() }
                }
            },
    ) {
        val cw = size.width / GridColumns
        val ch = size.height / GridRows
        for (r in 0 until GridRows) for (c in 0 until GridColumns) {
            drawRect(ColorGrid[r][c], Offset(c * cw, r * ch), Size(cw + 0.5f, ch + 0.5f))
        }
        selected?.let { (r, c) ->
            val inset = 1.5.dp.toPx()
            drawRoundRect(Color.White, Offset(c * cw + inset, r * ch + inset), Size(cw - 2 * inset, ch - 2 * inset), CornerRadius(4.dp.toPx()), Stroke(2.5.dp.toPx()))
            drawRoundRect(Color.Black.copy(alpha = 0.25f), Offset(c * cw + inset, r * ch + inset), Size(cw - 2 * inset, ch - 2 * inset), CornerRadius(4.dp.toPx()), Stroke(0.5.dp.toPx()))
        }
    }
}

@Composable
private fun SpectrumPane(hsb: Hsb, onChange: (Hsb) -> Unit) {
    val change by rememberUpdatedState(onChange)
    val cur by rememberUpdatedState(hsb)
    val shape = RoundedCornerShape(GridCorner)
    val hues = remember { List(13) { hsbColor(it / 12f, 1f, 1f) } }
    Column(verticalArrangement = Arrangement.spacedBy(PanelGap)) {
        Canvas(
            Modifier.fillMaxWidth().aspectRatio(1.2f).clip(shape)
                .semantics { role = Role.Button; contentDescription = "Hue and saturation"; stateDescription = hsb.toColor().toHex() }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        fun at(p: Offset) {
                            val (h, s) = spectrumAt(p.x, p.y, size.width.toFloat(), size.height.toFloat())
                            change(cur.copy(h = h, s = s))
                        }
                        at(down.position)
                        drag(down.id) { c -> at(c.position); c.consume() }
                    }
                },
        ) {
            drawRect(Brush.horizontalGradient(hues))
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.White)))
            drawRect(Color.Black.copy(alpha = 1f - hsb.b))
            val (fx, fy) = spectrumPosition(hsb.h, hsb.s)
            val c = Offset(fx * size.width, fy * size.height)
            drawCircle(hsb.copy(a = 1f).toColor(), 11.dp.toPx(), c)
            drawCircle(Color.White, 11.dp.toPx(), c, style = Stroke(3.dp.toPx()))
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HigText("Brightness", style = HigTextStyle.Subheadline, color = HigTheme.colors.secondaryLabel, modifier = Modifier.widthIn(min = 72.dp))
            HigSlider(hsb.b, { change(cur.copy(b = it)) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun SlidersPane(color: Color, onChange: (Color) -> Unit) {
    val change by rememberUpdatedState(onChange)
    val cur by rememberUpdatedState(color)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        for (ch in RgbChannel.entries) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HigText(ch.name, emphasized = true, modifier = Modifier.width(16.dp))
                val tint = when (ch) { RgbChannel.R -> HigTheme.colors.systemRed; RgbChannel.G -> HigTheme.colors.systemGreen; RgbChannel.B -> HigTheme.colors.systemBlue }
                HigSlider(
                    color.channel(ch) / 255f,
                    { change(cur.withChannel(ch, it)) },
                    Modifier.weight(1f).semantics { contentDescription = ch.name },
                    tint = tint,
                )
                HigText(color.channel(ch).toString(), textAlign = TextAlign.End, modifier = Modifier.width(36.dp), style = HigTextStyle.Subheadline)
            }
        }
    }
}

@Composable
private fun OpacityRow(hsb: Hsb, onChange: (Float) -> Unit) {
    val colors = HigTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        HigText("Opacity", style = HigTextStyle.Subheadline, color = colors.secondaryLabel)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f).height(34.dp), contentAlignment = Alignment.Center) {
                val base = hsb.copy(a = 1f).toColor()
                val page = LocalGlassSource.current
                Box(
                    Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(50)).then(if (page != null) Modifier.glassSourceVolatile(page) else Modifier).drawChecker()
                        .background(Brush.horizontalGradient(listOf(base.copy(alpha = 0f), base))),
                )
                HigSlider(hsb.a, onChange, Modifier.semantics { contentDescription = "Opacity" }, tint = Color.Transparent)
            }
            Box(Modifier.width(76.dp).height(34.dp).clip(RoundedCornerShape(10.dp)).background(colors.secondarySystemGroupedBackground), contentAlignment = Alignment.Center) {
                HigText("${(hsb.a * 100).roundToInt()}%", emphasized = true)
            }
        }
    }
}
