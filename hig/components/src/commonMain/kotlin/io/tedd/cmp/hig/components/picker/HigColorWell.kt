package io.tedd.cmp.hig.components.picker

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.higTouchTarget
import io.tedd.cmp.hig.components.presentation.HigSheet
import io.tedd.cmp.hig.components.presentation.SheetDetent
import io.tedd.cmp.hig.components.presentation.rememberHigSheetState
import io.tedd.cmp.hig.tokens.type.HigTextStyle
import kotlinx.coroutines.launch

/** iOS 26.5 UIColorWell 실측(goldens/reports/colorpicker.md): 지름 28 = 색상환 3 + 틈 2 + 채움 18(지름). */
internal object ColorWellMetrics {
    const val DiameterDp = 28f
    const val RingDp = 3f
    const val GapDp = 2f
}

/**
 * 색상환 스윕(3시 방향부터 시계 방향 15도 간격 24점 + 닫힘). 값은 iOS 26.5 UIColorWell 링 반경 중앙을 라이트·다크에서 실측한 것(동일)이며,
 * 순수 HSB 스윕이 아니라 채도가 낮고 색상 진행이 비선형이다.
 */
private val RingStops = longArrayOf(
    0xE84948, 0xD94773, 0xCA47A3, 0xBA45D0, 0xA147DA, 0x8848E1,
    0x6E4AE7, 0x6275E8, 0x559CE7, 0x47C3E6, 0x4AD0C9, 0x4ADBAB,
    0x4CE78D, 0x62E775, 0x78E85F, 0x8EE74A, 0xABE54C, 0xC6E44D,
    0xE3E34A, 0xE8D14B, 0xE8BB4A, 0xE8A548, 0xE88849, 0xE86948,
)
private val RingBrush = Brush.sweepGradient((RingStops.toList() + RingStops.first()).map { Color(0xFF000000 or it) })

/**
 * iOS `ColorPicker` 의 우물(UIColorWell): 지름 28 색상환 + 현재 색 원. 탭하면 [HigSheet](detent medium/large)로 [HigColorPicker] 를 연다.
 * 스크림 탭·뒤로가기·아래로 끌기·닫기 버튼으로 해제.
 *
 * @param title 접근성 라벨과 시트 제목.
 */
@Composable
fun HigColorWell(
    color: Color,
    onColorChange: (Color) -> Unit,
    modifier: Modifier = Modifier,
    supportsOpacity: Boolean = true,
    enabled: Boolean = true,
    title: String = "Color",
) {
    var open by remember { mutableStateOf(false) }
    ColorWellBody(
        color,
        modifier.semantics {
            role = Role.Button
            contentDescription = title
            stateDescription = color.toHex(supportsOpacity && color.alpha < 1f)
            if (!enabled) disabled()
        }.then(if (enabled) Modifier.clickable { open = true } else Modifier).higTouchTarget(),
        enabled,
    )
    if (open) {
        val state = rememberHigSheetState(SheetDetent.Medium, listOf(SheetDetent.Medium, SheetDetent.Large))
        val scope = rememberCoroutineScope()
        HigSheet(state, onDismissRequest = { open = false }, Modifier.semantics { contentDescription = title }) {
            ColorSheetBody(title, color, onColorChange, supportsOpacity) { scope.launch { state.hide() } }
        }
    }
}

/** 상태 없는 그리기부. */
@Composable
internal fun ColorWellBody(color: Color, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = HigTheme.colors
    val gap = colors.systemBackground
    Canvas(modifier.size(ColorWellMetrics.DiameterDp.dp).graphicsLayer { alpha = if (enabled) 1f else 0.33f }) {
        val d = size.minDimension
        val ring = ColorWellMetrics.RingDp.dp.toPx()
        val inner = ring + ColorWellMetrics.GapDp.dp.toPx()
        drawCircle(RingBrush, d / 2)
        drawCircle(gap, d / 2 - ring)
        if (color.alpha < 1f) {
            val r = d / 2 - inner
            drawCircle(Color.White, r)
            drawArc(Color(0.8f, 0.8f, 0.8f), 135f, 180f, true, Offset(center.x - r, center.y - r), androidx.compose.ui.geometry.Size(2 * r, 2 * r))
        }
        drawCircle(color, d / 2 - inner)
    }
}

@Composable
private fun ColorSheetBody(
    title: String,
    color: Color,
    onColorChange: (Color) -> Unit,
    supportsOpacity: Boolean,
    onClose: () -> Unit,
) {
    val colors = HigTheme.colors
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
        Box(Modifier.fillMaxWidth().heightIn(min = 60.dp), contentAlignment = Alignment.Center) {
            HigText(title, style = HigTextStyle.Headline, emphasized = true)
            Box(
                Modifier.align(Alignment.CenterEnd).size(44.dp)
                    .semantics { role = Role.Button; contentDescription = "Close" }
                    .clickable { onClose() },
                contentAlignment = Alignment.Center,
            ) {
                val c = colors.label
                Canvas(Modifier.size(14.dp)) {
                    val w = 2.dp.toPx()
                    drawLine(c, Offset.Zero, Offset(size.width, size.height), w)
                    drawLine(c, Offset(size.width, 0f), Offset(0f, size.height), w)
                }
            }
        }
        HigColorPicker(color, onColorChange, supportsOpacity = supportsOpacity)
    }
}
