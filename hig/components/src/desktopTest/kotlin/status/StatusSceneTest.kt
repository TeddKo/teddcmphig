package status

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.status.HigActivitySize
import io.tedd.cmp.hig.components.status.HigActivitySpokes
import io.tedd.cmp.hig.components.status.HigBadge
import io.tedd.cmp.hig.components.status.HigContentUnavailable
import io.tedd.cmp.hig.components.status.HigProgressBar
import io.tedd.cmp.hig.icons.HigIcons
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** iOS 프로브 `scenes/status.json` 과 같은 배치(402x874pt)로 그린 비교용 장면. */
class StatusSceneTest {
    @Composable
    private fun Scene() {
        val colors = HigTheme.colors
        Box(Modifier.size(402.dp, 874.dp).background(colors.systemBackground)) {
            for ((i, v) in listOf(0.5f, 0f, 1f).withIndex()) {
                HigProgressBar(v, Modifier.offset(20.dp, (60 + 30 * i).dp).size(362.dp, 4.dp))
            }
            HigProgressBar(0.5f, Modifier.offset(20.dp, 158.dp).size(362.dp, 4.dp))
            HigActivitySpokes(0, Modifier.offset(20.dp, 300.dp), HigActivitySize.Regular, colors.systemGray)
            HigActivitySpokes(0, Modifier.offset(80.dp, 300.dp), HigActivitySize.Large, colors.systemGray)
            HigBadge("1", Modifier.offset(82.33.dp, 386.dp))
            HigBadge("12", Modifier.offset(167.dp, 386.dp))
            HigBadge("99+", Modifier.offset(251.67.dp, 386.dp))
            HigContentUnavailable("No Results", Modifier.offset(0.dp, 480.dp).size(402.dp, 180.dp), icon = HigIcons.Search, description = "Try a new search.")
            HigContentUnavailable("No Results", Modifier.offset(0.dp, 670.dp).size(402.dp, 200.dp), description = "Try a new search.") {
                HigBadge("Try Again", size = io.tedd.cmp.hig.components.status.HigBadgeSize.Regular)
            }
        }
    }

    @Test fun light() = snapshot("status-scene-light", DpSize(402.dp, 874.dp)) { HigTheme(darkTheme = false, fontFamily = SnapshotInter) { Scene() } }
    @Test fun dark() = snapshot("status-scene-dark", DpSize(402.dp, 874.dp)) { HigTheme(darkTheme = true, fontFamily = SnapshotInter) { Scene() } }
}
