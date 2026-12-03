package io.tedd.cmp.hig.components.picker

import io.tedd.cmp.hig.tokens.date.CivilDate
import io.tedd.cmp.hig.tokens.date.DayOfWeek
import io.tedd.cmp.hig.tokens.date.PlatformCalendar
import io.tedd.cmp.hig.tokens.date.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CalendarMathTest {
    private val nov2026 = YearMonth(2026, 11)

    @Test
    fun weekdayOrderStartsAtFirstDay() {
        assertEquals(DayOfWeek.Sunday, CalendarMath.weekdayOrder(DayOfWeek.Sunday).first())
        assertEquals(DayOfWeek.Saturday, CalendarMath.weekdayOrder(DayOfWeek.Sunday).last())
        assertEquals(DayOfWeek.Saturday, CalendarMath.weekdayOrder(DayOfWeek.Saturday).first())
        assertEquals(7, CalendarMath.weekdayOrder(DayOfWeek.Monday).toSet().size)
    }

    @Test
    fun leadingBlanksPerFirstWeekday() {
        assertEquals(DayOfWeek.Sunday, nov2026.atDay(1).dayOfWeek)
        assertEquals(0, CalendarMath.leadingBlanks(nov2026, DayOfWeek.Sunday))
        assertEquals(6, CalendarMath.leadingBlanks(nov2026, DayOfWeek.Monday))
        assertEquals(1, CalendarMath.leadingBlanks(nov2026, DayOfWeek.Saturday))
        assertEquals(DayOfWeek.Sunday, CivilDate(2026, 11, 1).dayOfWeek)
    }

    @Test
    fun gridShapeAndContent() {
        val w = CalendarMath.weeks(nov2026, DayOfWeek.Sunday)
        assertEquals(5, w.size)
        assertTrue(w.all { it.size == 7 })
        assertEquals(CivilDate(2026, 11, 1), w[0][0])
        assertEquals(CivilDate(2026, 11, 30), w[4][1])
        assertNull(w[4][2])
        assertEquals(30, w.flatten().filterNotNull().size)
    }

    @Test
    fun gridNeedsSixRowsWhenMonthSpansThem() {
        val w = CalendarMath.weeks(YearMonth(2026, 8), DayOfWeek.Sunday)
        assertEquals(6, w.size)
        assertEquals(31, w.flatten().filterNotNull().size)
        assertNull(w[0][0])
        assertEquals(CivilDate(2026, 8, 1), w[0][6])
    }

    @Test
    fun februaryRowsAndLeapYears() {
        val feb2026 = CalendarMath.weeks(YearMonth(2026, 2), DayOfWeek.Sunday)
        assertEquals(4, feb2026.size)
        assertEquals(28, feb2026.flatten().filterNotNull().size)
        val feb2028 = CalendarMath.weeks(YearMonth(2028, 2), DayOfWeek.Sunday)
        assertEquals(29, feb2028.flatten().filterNotNull().size)
        assertEquals(CivilDate(2028, 2, 29), feb2028.flatten().filterNotNull().last())
        assertEquals(28, CalendarMath.weeks(YearMonth(1900, 2), DayOfWeek.Monday).flatten().filterNotNull().size)
        assertEquals(29, CalendarMath.weeks(YearMonth(2000, 2), DayOfWeek.Monday).flatten().filterNotNull().size)
    }

    @Test
    fun everyMonthIsContiguousForEveryFirstDay() {
        for (first in DayOfWeek.entries) for (m in 1..12) {
            val days = CalendarMath.weeks(YearMonth(2024, m), first).flatten()
            val real = days.filterNotNull()
            assertEquals(YearMonth(2024, m).lengthOfMonth, real.size)
            assertEquals(real, real.indices.map { YearMonth(2024, m).atDay(it + 1) })
            assertEquals(CalendarMath.leadingBlanks(YearMonth(2024, m), first), days.indexOfFirst { it != null })
        }
    }

    @Test
    fun rangeEnablesInclusiveBounds() {
        val r = CivilDate(2026, 11, 10)..CivilDate(2026, 11, 20)
        assertTrue(CalendarMath.isEnabled(CivilDate(2026, 11, 10), r))
        assertTrue(CalendarMath.isEnabled(CivilDate(2026, 11, 20), r))
        assertFalse(CalendarMath.isEnabled(CivilDate(2026, 11, 9), r))
        assertFalse(CalendarMath.isEnabled(CivilDate(2026, 11, 21), r))
        assertTrue(CalendarMath.isEnabled(CivilDate(1900, 1, 1), null))
    }

    @Test
    fun clampDateToRange() {
        val r = CivilDate(2026, 11, 10)..CivilDate(2026, 11, 20)
        assertEquals(CivilDate(2026, 11, 10), CalendarMath.clampDate(CivilDate(2026, 1, 1), r))
        assertEquals(CivilDate(2026, 11, 20), CalendarMath.clampDate(CivilDate(2030, 1, 1), r))
        assertEquals(CivilDate(2026, 11, 15), CalendarMath.clampDate(CivilDate(2026, 11, 15), r))
        assertEquals(CivilDate(2026, 11, 15), CalendarMath.clampDate(CivilDate(2026, 11, 15), null))
    }

    @Test
    fun monthNavigationStopsAtRange() {
        val r = CivilDate(2026, 10, 15)..CivilDate(2026, 12, 5)
        assertFalse(CalendarMath.canMove(YearMonth(2026, 10), -1, r))
        assertTrue(CalendarMath.canMove(YearMonth(2026, 10), 1, r))
        assertTrue(CalendarMath.canMove(YearMonth(2026, 12), -1, r))
        assertFalse(CalendarMath.canMove(YearMonth(2026, 12), 1, r))
        assertTrue(CalendarMath.canMove(YearMonth(1999, 12), 1, null))
        assertEquals(YearMonth(2026, 10), CalendarMath.clampMonth(YearMonth(2020, 1), r))
        assertEquals(YearMonth(2026, 12), CalendarMath.clampMonth(YearMonth(2030, 1), r))
        assertEquals(YearMonth(2026, 11), CalendarMath.clampMonth(YearMonth(2026, 11), r))
    }

    @Test
    fun monthStepCrossesYear() {
        assertEquals(YearMonth(2027, 1), nov2026.plusMonths(2))
        assertEquals(YearMonth(2025, 12), YearMonth(2026, 1).plusMonths(-1))
    }

    @Test
    fun localeFirstWeekdayEnKoAr() {
        assertEquals(DayOfWeek.Sunday, PlatformCalendar.firstDayOfWeek("en-US"))
        assertEquals(DayOfWeek.Sunday, PlatformCalendar.firstDayOfWeek("ko-KR"))
        assertEquals(DayOfWeek.Monday, PlatformCalendar.firstDayOfWeek("en-GB"))
        assertEquals(DayOfWeek.Saturday, PlatformCalendar.firstDayOfWeek("ar-EG"))
        val ar = CalendarMath.weeks(nov2026, PlatformCalendar.firstDayOfWeek("ar-EG"))
        assertEquals(CivilDate(2026, 11, 1), ar[0][1])
        assertNull(ar[0][0])
    }

    @Test
    fun selectionCellDescriptionsUseLocale() {
        val d = CivilDate(2026, 11, 16)
        assertEquals("November 16, 2026", CalendarMath.describe(d, "en-US"))
        assertEquals("2026년 11월 16일", CalendarMath.describe(d, "ko-KR"))
        assertEquals("2026. 11. 16.", CalendarMath.format(d, "ko-KR"))
        assertEquals("Nov 16, 2026", CalendarMath.format(d, "en-US"))
        assertEquals("16 Nov 2026", CalendarMath.format(d, "en-GB"))
    }

    @Test
    fun localizedDigitsFollowNumberingSystem() {
        assertEquals("16", CalendarMath.digits(16, "en-US"))
        assertEquals("١٦", CalendarMath.digits(16, "ar-EG-u-nu-arab"))
        assertEquals("٢٠٢٦", CalendarMath.digits(2026, "ar-u-nu-arab"))
        assertEquals("۱۶", CalendarMath.digits(16, "fa-u-nu-arabext"))
    }
}
