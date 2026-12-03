package io.tedd.cmp.hig.components.selection

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import io.tedd.cmp.hig.components.foundation.HigSurface
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.list.HigListRow
import io.tedd.cmp.hig.components.list.HigListStyle
import io.tedd.cmp.hig.components.list.HigRowScope
import io.tedd.cmp.hig.components.list.HigSectionScope
import io.tedd.cmp.hig.components.list.RowAccessory
import io.tedd.cmp.hig.components.list.RowPosition
import io.tedd.cmp.hig.components.list.rowPosition
import io.tedd.cmp.hig.components.list.rowShape
import io.tedd.cmp.hig.components.list.rowSideMargin
import io.tedd.cmp.hig.components.list.rowSurface

/**
 * 단일 선택(S3 목록형): iOS `Picker` `.inline` 관례대로 목록 행 + 선택 항목 트레일링 체크마크.
 * [HigList][io.tedd.cmp.hig.components.list.HigList] 의 섹션 안에서 쓰는 형태.
 */
fun <T> HigSectionScope.radioGroupRows(options: List<T>, selected: T?, onSelect: (T) -> Unit, label: (T) -> String) {
    rows(options.size) { i ->
        val o = options[i]
        HigListRow(label(o), accessory = RowAccessory.Checkmark, selected = o == selected, onClick = { onSelect(o) })
    }
}

/** 목록 밖 단독 사용형: 한 섹션 카드로 [options] 를 그린다. 선택 그룹 시맨틱(`selectableGroup`). */
@Composable
fun <T> HigRadioGroup(
    options: List<T>,
    selected: T?,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    modifier: Modifier = Modifier,
    style: HigListStyle = HigListStyle.InsetGrouped,
) {
    val colors = HigTheme.colors
    Column(modifier.padding(horizontal = rowSideMargin(style)).selectableGroup()) {
        HigSurface(rowSurface(style, colors), Modifier.fillMaxWidth(), rowShape(style, RowPosition.Single)) {
            Column(Modifier.fillMaxWidth()) {
                options.forEachIndexed { i, o ->
                    val scope: HigRowScope = remember(style, i, options.size) { HigRowScope(style, rowPosition(i, options.size)) }
                    scope.HigListRow(label(o), accessory = RowAccessory.Checkmark, selected = o == selected, onClick = { onSelect(o) })
                }
            }
        }
    }
}
