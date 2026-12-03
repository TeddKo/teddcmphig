package io.tedd.cmp.hig.components.foundation

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp

/** HIG 최소 터치 영역(44pt). */
val HigMinTouchTarget: Dp = 44.dp

/**
 * 측정 크기가 [minSize] 에 못 미치면 그 크기까지 키우고 내용을 가운데 둔다.
 * 클릭 영역이 함께 커지도록 `clickable`/`toggleable` 뒤에 붙인다: `Modifier.clickable { }.higTouchTarget()`.
 */
fun Modifier.higTouchTarget(minSize: Dp = HigMinTouchTarget): Modifier = layout { measurable, constraints ->
    val p = measurable.measure(constraints)
    val min = minSize.roundToPx()
    val w = constraints.constrainWidth(maxOf(p.width, min))
    val h = constraints.constrainHeight(maxOf(p.height, min))
    layout(w, h) { p.place((w - p.width) / 2, (h - p.height) / 2) }
}
