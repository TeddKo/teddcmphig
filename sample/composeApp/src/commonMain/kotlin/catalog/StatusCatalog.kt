package io.tedd.cmp.hig.sample.catalog

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.status.HigActivityIndicator
import io.tedd.cmp.hig.components.status.HigActivitySize
import io.tedd.cmp.hig.components.status.HigBadge
import io.tedd.cmp.hig.components.status.HigBadgeSize
import io.tedd.cmp.hig.components.status.HigContentUnavailable
import io.tedd.cmp.hig.components.status.HigProgressBar
import io.tedd.cmp.hig.components.status.HigProgressCircle
import io.tedd.cmp.hig.components.status.HigProgressSize
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.tokens.type.HigTextStyle

/** 상태 컴포넌트 카탈로그 페이지(T1-T5). 등록: `CatalogRegistry` 에 `"status" to { StatusCatalogPage() }`. */
@Composable
fun StatusCatalogPage() {
    val value = 0.3f
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        HigText("ProgressView", style = HigTextStyle.Headline)
        HigProgressBar(value)
        HigProgressBar(null)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            HigProgressCircle(value)
            HigProgressCircle(value, size = HigProgressSize.Large)
        }
        HigText("ActivityIndicator", style = HigTextStyle.Headline)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            HigActivityIndicator()
            HigActivityIndicator(size = HigActivitySize.Large)
        }
        HigText("Badge", style = HigTextStyle.Headline)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            HigBadge(1); HigBadge(12); HigBadge(120); HigBadge(null)
            HigBadge("New", size = HigBadgeSize.Regular)
        }
        HigText("ContentUnavailable", style = HigTextStyle.Headline)
        HigContentUnavailable("No Results", icon = HigIcons.Search, description = "Try a new search.")
    }
}
