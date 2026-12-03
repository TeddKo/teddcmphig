package list

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.unit.width
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.list.HigList
import io.tedd.cmp.hig.components.list.HigListRow
import io.tedd.cmp.hig.components.list.HigListStyle
import io.tedd.cmp.hig.components.list.RowAccessory
import io.tedd.cmp.hig.components.list.disclosureGroup
import io.tedd.cmp.hig.components.selection.HigRadioGroup
import io.tedd.cmp.hig.components.selection.radioGroupRows
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class ListTest {
    private fun androidx.compose.ui.test.ComposeUiTest.themed(content: @androidx.compose.runtime.Composable () -> Unit) =
        setContent { HigTheme(darkTheme = false, fontFamily = snapshot.SnapshotInter) { Box(Modifier.size(402.dp, 800.dp)) { content() } } }

    private fun SemanticsNodeInteraction.role() = fetchSemanticsNode().config.getOrNull(SemanticsProperties.Role)

    @Test fun rowIsAtLeast52Tall() = runComposeUiTest {
        themed { HigList { section { row { HigListRow("Row", Modifier.testTag("r")) } } } }
        assertTrue(onNodeWithTag("r").getUnclippedBoundsInRoot().height >= 52.dp)
    }

    @Test fun clickableRowIsButtonAndFires() = runComposeUiTest {
        var n = 0
        themed { HigList { section { row { HigListRow("Go", Modifier.testTag("r"), accessory = RowAccessory.Chevron, onClick = { n++ }) } } } }
        onNodeWithText("Go").performClick()
        assertEquals(1, n)
        assertEquals(Role.Button, onNodeWithText("Go").role())
    }

    @Test fun toggleRowIsMergedAndTogglesFromAccessory() = runComposeUiTest {
        var on by mutableStateOf(false)
        themed {
            HigList { section { row { HigListRow("Wi-Fi", accessory = RowAccessory.Toggle(on) { on = it }, onClick = { error("toggle rows have no row click") }) } } }
        }
        val node = onNodeWithText("Wi-Fi")
        assertNotNull(node.fetchSemanticsNode().config.getOrNull(SemanticsProperties.ToggleableState))
        node.performClick()
        waitForIdle()
        assertEquals(false, on)
        node.performSemanticsAction(SemanticsActions.OnClick)
        waitForIdle()
        assertEquals(true, on)
        node.assertIsOn()
    }

    @Test fun checkmarkRowIsRadioAndShowsMarkOnlyWhenSelected() = runComposeUiTest {
        var sel by mutableStateOf("A")
        themed { HigList { section { radioGroupRows(listOf("A", "B"), sel, { sel = it }) { it } } } }
        assertEquals(Role.RadioButton, onNodeWithText("A").role())
        assertEquals(true, onNodeWithText("A").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected))
        assertEquals(false, onNodeWithText("B").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected))
        onNodeWithText("B").performClick()
        waitForIdle()
        assertEquals("B", sel)
        assertEquals(true, onNodeWithText("B").fetchSemanticsNode().config.getOrNull(SemanticsProperties.Selected))
    }

    @Test fun standaloneRadioGroupSelects() = runComposeUiTest {
        var sel by mutableStateOf(1)
        themed { HigRadioGroup(listOf(0, 1, 2), sel, { sel = it }, { "Item $it" }) }
        onNodeWithText("Item 2").performClick()
        waitForIdle()
        assertEquals(2, sel)
    }

    @Test fun infoAccessoryHasTouchTargetOf44() = runComposeUiTest {
        themed { HigList { section { row { HigListRow("Row", accessory = RowAccessory.Info, onInfoClick = {}) } } } }
        val info = onNode(hasContentDescription("Info"))
        assertTrue(info.getUnclippedBoundsInRoot().height >= 44.dp)
        assertTrue(info.getUnclippedBoundsInRoot().width >= 44.dp)
    }

    @Test fun disclosureExpandsAndExposesState() = runComposeUiTest {
        var open by mutableStateOf(false)
        themed {
            HigList {
                section {
                    disclosureGroup(open, { open = it }, "Group", key = "g") {
                        row("c1") { HigListRow("Child 1") }
                        row("c2") { HigListRow("Child 2") }
                    }
                }
            }
        }
        onNodeWithText("Child 1").assertDoesNotExist()
        assertEquals("Collapsed", onNodeWithText("Group").fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))
        onNodeWithText("Group").performClick()
        waitForIdle()
        onNodeWithText("Child 1").assertExists()
        onNodeWithText("Child 2").assertExists()
        assertEquals("Expanded", onNodeWithText("Group").fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))
    }

    @Test fun lazyListOnlyComposesVisibleRows() = runComposeUiTest {
        themed { HigList(Modifier.testTag("l")) { section { rows(1000) { i -> HigListRow("Row $i") } } } }
        onNodeWithText("Row 0").assertExists()
        onNodeWithText("Row 900").assertDoesNotExist()
        onNode(hasScrollToIndexAction()).performScrollToIndex(900)
        waitForIdle()
        onNodeWithText("Row 900").assertExists()
    }

    @Test fun pressedHighlightTokenIsSystemGray4OfNativeCell() = runComposeUiTest {
        var argb = 0
        themed { argb = HigTheme.colors.systemGray4.toArgb() }
        waitForIdle()
        assertEquals(0xD1D1D6, argb and 0xFFFFFF)
    }

    @Test fun headerIsMarkedAsHeading() = runComposeUiTest {
        themed { HigList { section(header = "Settings") { row { HigListRow("Row") } } } }
        assertEquals(true, onNodeWithText("Settings").fetchSemanticsNode().config.contains(SemanticsProperties.Heading))
    }

    @Test fun allStylesRender() = runComposeUiTest {
        var style by mutableStateOf(HigListStyle.InsetGrouped)
        themed { HigList(style = style) { section("H", "F") { rows(3) { HigListRow("Row $it") } } } }
        for (s in HigListStyle.entries) { style = s; waitForIdle(); onNodeWithText("Row 1").assertExists() }
    }

    @Test fun sameRowKeysInTwoSectionsDoNotCrash() = runComposeUiTest {
        themed {
            HigList {
                section("A") { row(key = "x") { HigListRow("A-x") }; rows(2, key = { it }) { HigListRow("A$it") } }
                section("B") { row(key = "x") { HigListRow("B-x") }; rows(2, key = { it }) { HigListRow("B$it") } }
            }
        }
        onNodeWithText("A-x").assertExists()
        onNodeWithText("B-x").assertExists()
    }
}
