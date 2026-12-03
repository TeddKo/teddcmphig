package snapshot

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.icons.SymbolScale
import io.tedd.cmp.hig.icons.SymbolWeight
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class IconsContactSheetTest {
    private val label = TextStyle(fontFamily = SnapshotInter, color = Color.Black, fontSize = 9.sp)

    @Test
    fun registry() {
        assertEquals(HigIcons.all.size, HigIcons.all.map { it.name }.toSet().size)
        assertTrue(HigIcons.all.size >= 60)
        assertTrue(HigIcons.ChevronBackward.autoMirror && HigIcons.ChevronForward.autoMirror)
        assertTrue(!HigIcons.Close.autoMirror)
        val regular = HigIcons.Close.imageVector(SymbolWeight.Regular, SymbolScale.Small)
        assertEquals(16f, regular.defaultWidth.value)
        assertTrue(regular === HigIcons.Close.imageVector(SymbolWeight.Regular, SymbolScale.Small))
    }

    @OptIn(ExperimentalLayoutApi::class)
    @Test
    fun contactSheet() {
        snapshot("icons-contact-sheet", DpSize(520.dp, 680.dp)) {
            Box(Modifier.background(Color.White).padding(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (g in HigIcons.all) {
                        Column(Modifier.size(width = 60.dp, height = 56.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Image(g.imageVector(SymbolWeight.Medium, SymbolScale.Large), contentDescription = null)
                            BasicText(g.name.take(11), style = label)
                        }
                    }
                }
            }
        }
    }
}
