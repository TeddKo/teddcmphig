package snapshot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.test.Test
import kotlin.test.assertFailsWith

class SnapshotHarnessTest {
    private val size = DpSize(120.dp, 48.dp)

    @Composable
    private fun Dummy(label: String) {
        Box(Modifier.background(Color(0xFFEEEEEE)).padding(8.dp)) {
            BasicText(label, style = TextStyle(fontFamily = SnapshotInter, color = Color.Black))
        }
    }

    @Test
    fun roundTrip() {
        snapshot("harness-dummy", size) { Dummy("Inter 123") }
    }

    @Test
    fun changedContentFails() {
        if (System.getProperty("hig.recordGoldens") == "true") return
        assertFailsWith<AssertionError> { snapshot("harness-dummy", size) { Dummy("Changed!") } }
    }
}
