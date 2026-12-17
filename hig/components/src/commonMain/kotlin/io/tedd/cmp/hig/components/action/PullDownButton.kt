package io.tedd.cmp.hig.components.action

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import io.tedd.cmp.hig.components.presentation.HigMenu
import io.tedd.cmp.hig.components.presentation.HigMenuScope
import io.tedd.cmp.hig.components.presentation.higMenuTrigger
import io.tedd.cmp.hig.components.foundation.HigGlassTint
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigGlassTint
import io.tedd.cmp.hig.components.foundation.rememberHigAnchor

/**
 * 풀다운 버튼(A4): 누르면 [menu] 가 트리거를 덮으며 열린다. 누른 채 끌어 항목 위에서 떼면 선택(iOS `Menu`).
 * 항목 3개 이상 권장(B§2.3)은 문서화만 하고 강제하지 않는다. 네이티브: `Menu { } label:`.
 * [glassTint] 는 트리거 버튼 면에 적용되고 [label]·[menu] 를 포함한 하위 트리 전체에 [LocalHigGlassTint] 로 제공된다.
 */
@Composable
fun HigPullDownButton(
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    style: HigButtonStyle = HigButtonStyle.Plain,
    size: HigButtonSize = HigButtonSize.Medium,
    enabled: Boolean = true,
    glassTint: HigGlassTint = HigTheme.glassTint,
    menu: HigMenuScope.() -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val anchor = rememberHigAnchor()
    CompositionLocalProvider(LocalHigGlassTint provides glassTint) {
        Box(modifier.higMenuTrigger(anchor, enabled) { expanded = true }) {
            HigButton({ expanded = true }, style = style, size = size, enabled = enabled) { label() }
        }
        HigMenu(expanded, { expanded = false }, anchor, content = menu)
    }
}

/** 틴트 강도 인자가 없는 0.2.x 바이너리 호환 시그니처. */
@Deprecated("glassTint 인자를 받는 HigPullDownButton 을 사용", level = DeprecationLevel.HIDDEN)
@Composable
fun HigPullDownButton(
    label: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    style: HigButtonStyle = HigButtonStyle.Plain,
    size: HigButtonSize = HigButtonSize.Medium,
    enabled: Boolean = true,
    menu: HigMenuScope.() -> Unit,
) = HigPullDownButton(label, modifier, style, size, enabled, HigTheme.glassTint, menu)
