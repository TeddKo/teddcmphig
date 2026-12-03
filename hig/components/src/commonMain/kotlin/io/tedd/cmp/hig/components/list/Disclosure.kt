package io.tedd.cmp.hig.components.list

import androidx.compose.runtime.Composable

/**
 * iOS `DisclosureGroup`(목록). 머리 행 트레일링 셰브론이 닫힘(오른쪽) -> 열림(아래) 90도 회전하고, 자식 행은 들여쓰기 없이 머리 행 아래에
 * 같은 섹션의 연속 행으로 삽입된다(위치 모서리·구분선은 자식을 포함해 다시 계산). 행에는 `animateItem` 이 붙어 키가 있으면 삽입·삭제가 애니메이션된다.
 * 접근성: 머리 행 `stateDescription` 이 펼침/접힘, 역할은 버튼.
 */
fun HigSectionScope.disclosureGroup(
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    title: String,
    key: Any? = null,
    subtitle: String? = null,
    icon: (@Composable () -> Unit)? = null,
    content: HigSectionScope.() -> Unit,
) {
    row(key) {
        HigListRow(
            title, subtitle = subtitle, icon = icon,
            accessory = RowAccessory.Disclosure(expanded), onClick = { onExpandedChange(!expanded) },
            stateDescription = if (expanded) "Expanded" else "Collapsed",
        )
    }
    if (expanded) content()
}
