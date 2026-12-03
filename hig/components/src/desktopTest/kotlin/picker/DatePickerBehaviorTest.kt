package picker

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.LayoutDirection
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.picker.DatePickerComponents
import io.tedd.cmp.hig.components.picker.DatePickerStyle
import io.tedd.cmp.hig.components.picker.HigCalendar
import io.tedd.cmp.hig.components.picker.HigDatePicker
import io.tedd.cmp.hig.components.picker.HigDateTime
import io.tedd.cmp.hig.tokens.date.CivilDate
import io.tedd.cmp.hig.tokens.date.CivilTime
import io.tedd.cmp.hig.tokens.date.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class DatePickerBehaviorTest {
    private val nov20 = HigDateTime(CivilDate(2026, 11, 20), CivilTime(9, 41))

    @Test
    fun calendarTapSelectsAndRangeDisables() = runComposeUiTest {
        var picked: CivilDate? = null
        val range = CivilDate(2026, 11, 10)..CivilDate(2026, 11, 20)
        setContent {
            HigTheme(darkTheme = false) {
                HigCalendar(nov20.date, { picked = it }, YearMonth(2026, 11), {}, range = range, today = CivilDate(2026, 11, 16), localeTag = "en-US")
            }
        }
        onNodeWithContentDescription("November 15, 2026").performClick()
        assertEquals(CivilDate(2026, 11, 15), picked)
        picked = null
        onNodeWithContentDescription("November 25, 2026").performClick()
        assertEquals(null, picked)
        onNodeWithContentDescription("November 25, 2026").assertIsNotEnabled()
        onNodeWithContentDescription("November 16, 2026, Today").assertExists()
        onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.CollectionInfo)).assertCountEquals(1)
    }

    @Test
    fun monthButtonsMoveAndStopAtRange() = runComposeUiTest {
        var month by mutableStateOf(YearMonth(2026, 11))
        val range = CivilDate(2026, 11, 10)..CivilDate(2026, 12, 20)
        setContent { HigTheme(darkTheme = false) { HigCalendar(null, {}, month, { month = it }, range = range, localeTag = "en-US") } }
        onNodeWithContentDescription("Previous month").assertIsNotEnabled()
        onNodeWithContentDescription("Next month").performClick()
        waitForIdle()
        assertEquals(YearMonth(2026, 12), month)
        onNodeWithContentDescription("Next month").assertIsNotEnabled()
        onNodeWithText("December 2026").assertExists()
    }

    @Test
    fun koreanCalendarLabelsAndRtlArabicColumns() = runComposeUiTest {
        setContent { HigTheme(darkTheme = false) { HigCalendar(null, {}, YearMonth(2026, 11), {}, localeTag = "ko-KR") } }
        onNodeWithText("2026년 11월").assertExists()
        onNodeWithContentDescription("2026년 11월 16일").assertExists()
    }

    @Test
    fun arabicRtlPutsFirstWeekdayOnTheRight() = runComposeUiTest {
        setContent {
            HigTheme(darkTheme = false, layoutDirection = LayoutDirection.Rtl) {
                HigCalendar(null, {}, YearMonth(2026, 11), {}, localeTag = "ar-EG")
            }
        }
        val sat = onNode(hasContentDescription("7 نوفمبر 2026"))
        val sun = onNode(hasContentDescription("1 نوفمبر 2026"))
        assertTrue(sat.fetchSemanticsNode().boundsInRoot.left > sun.fetchSemanticsNode().boundsInRoot.left)
    }

    private fun wheels() = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)

    @Test
    fun wheelsClampDayAndRange() = runComposeUiTest {
        var v by mutableStateOf(HigDateTime(CivilDate(2026, 1, 31)))
        val range = CivilDate(2026, 1, 1)..CivilDate(2026, 6, 15)
        setContent {
            HigTheme(darkTheme = false) {
                HigDatePicker(v, { v = it }, components = DatePickerComponents.Date, style = DatePickerStyle.Wheels, range = range, localeTag = "en-US")
            }
        }
        val cols = onAllNodes(wheels())
        cols[0].performSemanticsAction(SemanticsActions.SetProgress) { it(1f) }
        waitUntil(timeoutMillis = 3000) { v.date == CivilDate(2026, 2, 28) }
        cols[0].performSemanticsAction(SemanticsActions.SetProgress) { it(10f) }
        waitUntil(timeoutMillis = 3000) { v.date.month == 6 }
        assertTrue(v.date <= range.endInclusive)
    }

    @Test
    fun wheelsDateAndTimeRoundTripWithMinuteInterval() = runComposeUiTest {
        var v by mutableStateOf(nov20)
        setContent {
            HigTheme(darkTheme = false) {
                HigDatePicker(v, { v = it }, components = DatePickerComponents.DateAndTime, style = DatePickerStyle.Wheels, minuteInterval = 15, use24Hour = true, localeTag = "en-US")
            }
        }
        val cols = onAllNodes(wheels())
        cols[2].performSemanticsAction(SemanticsActions.SetProgress) { it(1f) }
        waitUntil(timeoutMillis = 3000) { v.time.minute == 15 }
        cols[1].performSemanticsAction(SemanticsActions.SetProgress) { it(22f) }
        waitUntil(timeoutMillis = 3000) { v.time.hour == 22 }
        assertEquals(CivilTime(22, 15), v.time)
    }

    @Test
    fun compactChipOpensPopoverAndDayTapClosesIt() = runComposeUiTest {
        var v by mutableStateOf(nov20)
        setContent {
            HigTheme(darkTheme = false) { HigDatePicker(v, { v = it }, style = DatePickerStyle.Compact, localeTag = "en-US") }
        }
        assertNotNull(onNodeWithText("11/20/26").fetchSemanticsNode())
        onNodeWithText("11/20/26").performClick()
        waitUntil(timeoutMillis = 3000) { onAllNodes(hasContentDescription("November 22, 2026")).fetchSemanticsNodes().isNotEmpty() }
        onNodeWithContentDescription("November 22, 2026").performClick()
        waitUntil(timeoutMillis = 3000) { v.date == CivilDate(2026, 11, 22) }
        waitUntil(timeoutMillis = 3000) { onAllNodes(hasContentDescription("November 22, 2026")).fetchSemanticsNodes().isEmpty() }
        onNodeWithText("11/22/26").assertExists()
    }

    @Test
    fun timeChipFormatsPerLocale() = runComposeUiTest {
        setContent {
            HigTheme(darkTheme = false) {
                HigDatePicker(nov20, {}, components = DatePickerComponents.HourAndMinute, style = DatePickerStyle.Compact, localeTag = "ko-KR")
            }
        }
        onNodeWithText("오전 9:41").assertExists()
        assertTrue(hasText("오전 9:41").matches(onNodeWithText("오전 9:41").fetchSemanticsNode()))
    }
}
