package io.tedd.cmp.hig.sample.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigDivider
import io.tedd.cmp.hig.components.foundation.HigIcon
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigSurface
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.ReportScroll
import io.tedd.cmp.hig.components.foundation.higTouchTarget
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.tokens.type.HigTextStyle
import io.tedd.cmp.hig.components.foundation.higDimClickable

/** 상단 제목 줄(뒤로 + 제목). 공용: 페이지·설정. TODO(W5): HigNavigationBar 로 교체. */
@Composable
internal fun CatalogHeader(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.higDimClickable(debounce = true, onClick = onBack).higTouchTarget(), contentAlignment = Alignment.Center) {
            HigIcon(HigIcons.ChevronBackward, "Back", tint = HigTheme.colors.accent)
        }
        HigText(title, Modifier.weight(1f).padding(end = 48.dp), style = HigTextStyle.Headline, textAlign = TextAlign.Center, maxLines = 1)
    }
    HigDivider()
}

/** 레지스트리 페이지 호스트: 제목 줄 + 등록된 페이지(없으면 자리표시자). */
@Composable
fun CatalogPageHost(entry: CatalogEntry, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        CatalogHeader("${entry.id}  ${entry.name}", onBack)
        val page = CatalogRegistry[entry.id]
        if (page != null) page() else CatalogPageLayout(
            demo = { HigText("${entry.name} is not yet implemented", color = HigTheme.colors.secondaryLabel) },
            properties = { PropertyRow("Style") { HigText("-", color = HigTheme.colors.secondaryLabel) } },
        )
    }
}

/**
 * 페이지 공통 골격: 데모 영역([demo]) + 속성 패널([properties], [PropertyRow] 로 행 구성).
 * 등록되는 모든 페이지가 이것을 사용한다.
 */
@Composable
fun CatalogPageLayout(
    demo: @Composable () -> Unit,
    properties: @Composable () -> Unit = {},
) {
    val c = HigTheme.colors
    val scroll = rememberScrollState()
    ReportScroll(scroll)
    Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        HigSurface(c.systemBackground, Modifier.fillMaxWidth().heightIn(min = 220.dp), RoundedCornerShape(12.dp)) {
            Box(Modifier.fillMaxWidth().heightIn(min = 220.dp).padding(16.dp), contentAlignment = Alignment.Center) { demo() }
        }
        HigText("PROPERTIES", Modifier.padding(start = 16.dp, bottom = 0.dp), style = HigTextStyle.Footnote, color = c.secondaryLabel)
        HigSurface(c.secondarySystemGroupedBackground, Modifier.fillMaxWidth(), RoundedCornerShape(12.dp)) { Column(Modifier.fillMaxWidth()) { properties() } }
    }
}

@Composable
fun PropertyRow(label: String, control: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HigText(label, Modifier.padding(end = 12.dp))
        Spacer(Modifier.weight(1f))
        control()
    }
}
