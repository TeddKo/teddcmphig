package io.tedd.cmp.hig.components.foundation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 두께 1px(헤어라인), 색 `separator`. [inset] 은 시작(RTL 반영) 쪽 여백. */
@Composable
fun HigDivider(modifier: Modifier = Modifier, inset: Dp = 0.dp, vertical: Boolean = false) {
    val hairline = with(LocalDensity.current) { 1f.toDp() }
    val line = if (vertical) Modifier.fillMaxHeight().width(hairline).padding(top = inset)
    else Modifier.fillMaxWidth().height(hairline).padding(start = inset)
    Box(modifier.then(line).background(HigTheme.colors.separator))
}
