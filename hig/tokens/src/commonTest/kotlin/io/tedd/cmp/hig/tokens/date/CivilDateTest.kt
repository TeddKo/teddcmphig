package io.tedd.cmp.hig.tokens.date

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class CivilDateTest {
    @Test
    fun epochDayKnownValues() {
        assertEquals(0L, CivilDate(1970, 1, 1).toEpochDay())
        assertEquals(-1L, CivilDate(1969, 12, 31).toEpochDay())
        assertEquals(10957L, CivilDate(2000, 1, 1).toEpochDay())
        assertEquals(20773L, CivilDate(2026, 11, 16).toEpochDay())
        assertEquals(CivilDate(2026, 11, 16), CivilDate.fromEpochDay(20773))
    }

    @Test
    fun roundTripFourHundredYears() {
        var expected = CivilDate(1600, 1, 1).toEpochDay()
        for (y in 1600..1999) for (m in 1..12) for (d in 1..CivilDate.lengthOfMonth(y, m)) {
            val date = CivilDate(y, m, d)
            assertEquals(expected, date.toEpochDay(), "$date")
            assertEquals(date, CivilDate.fromEpochDay(expected))
            expected++
        }
        assertEquals(CivilDate(2000, 1, 1).toEpochDay(), expected)
    }

    @Test
    fun leapRules() {
        assertTrue(CivilDate.isLeapYear(2000))
        assertFalse(CivilDate.isLeapYear(1900))
        assertTrue(CivilDate.isLeapYear(2024))
        assertFalse(CivilDate.isLeapYear(2023))
        assertEquals(29, CivilDate.lengthOfMonth(2024, 2))
        assertEquals(28, CivilDate.lengthOfMonth(1900, 2))
        assertEquals(30, CivilDate.lengthOfMonth(2026, 11))
        assertFailsWith<IllegalArgumentException> { CivilDate(2023, 2, 29) }
        assertFailsWith<IllegalArgumentException> { CivilDate(2023, 13, 1) }
    }

    @Test
    fun plusDaysCrossesBoundaries() {
        assertEquals(CivilDate(2024, 3, 1), CivilDate(2024, 2, 29).plusDays(1))
        assertEquals(CivilDate(2025, 1, 1), CivilDate(2024, 12, 31).plusDays(1))
        assertEquals(CivilDate(2023, 12, 31), CivilDate(2024, 1, 1).plusDays(-1))
        assertEquals(CivilDate(2025, 1, 1), CivilDate(2024, 1, 1).plusDays(366))
    }

    @Test
    fun plusMonthsClamps() {
        assertEquals(CivilDate(2023, 2, 28), CivilDate(2023, 1, 31).plusMonths(1))
        assertEquals(CivilDate(2024, 2, 29), CivilDate(2024, 1, 31).plusMonths(1))
        assertEquals(CivilDate(2023, 11, 30), CivilDate(2023, 12, 31).plusMonths(-1))
        assertEquals(CivilDate(2025, 1, 15), CivilDate(2024, 11, 15).plusMonths(2))
        assertEquals(CivilDate(2023, 12, 15), CivilDate(2024, 1, 15).plusMonths(-1))
        assertEquals(CivilDate(2020, 1, 15), CivilDate(2024, 1, 15).plusMonths(-48))
    }

    @Test
    fun plusYearsClamps() {
        assertEquals(CivilDate(2025, 2, 28), CivilDate(2024, 2, 29).plusYears(1))
        assertEquals(CivilDate(2028, 2, 29), CivilDate(2024, 2, 29).plusYears(4))
        assertEquals(CivilDate(1999, 6, 1), CivilDate(2024, 6, 1).plusYears(-25))
    }

    @Test
    fun dayOfWeekKnownDates() {
        assertEquals(DayOfWeek.Thursday, CivilDate(1970, 1, 1).dayOfWeek)
        assertEquals(DayOfWeek.Saturday, CivilDate(2000, 1, 1).dayOfWeek)
        assertEquals(DayOfWeek.Monday, CivilDate(2026, 11, 16).dayOfWeek)
        assertEquals(DayOfWeek.Thursday, CivilDate(2024, 2, 29).dayOfWeek)
        assertEquals(DayOfWeek.Wednesday, CivilDate(1969, 12, 31).dayOfWeek)
        assertEquals(1, DayOfWeek.Monday.isoNumber)
        assertEquals(7, DayOfWeek.Sunday.isoNumber)
    }

    @Test
    fun isoWeek() {
        assertEquals(IsoWeek(2020, 53), CivilDate(2021, 1, 3).isoWeek)
        assertEquals(IsoWeek(2021, 1), CivilDate(2021, 1, 4).isoWeek)
        assertEquals(IsoWeek(2026, 47), CivilDate(2026, 11, 16).isoWeek)
        assertEquals(IsoWeek(2025, 1), CivilDate(2024, 12, 30).isoWeek)
        assertEquals(IsoWeek(2026, 53), CivilDate(2026, 12, 31).isoWeek)
    }

    @Test
    fun dayOfYearAndOrdering() {
        assertEquals(60, CivilDate(2024, 2, 29).dayOfYear)
        assertEquals(366, CivilDate(2024, 12, 31).dayOfYear)
        assertTrue(CivilDate(2024, 2, 29) < CivilDate(2024, 3, 1))
        assertTrue(CivilDate(2025, 1, 1) > CivilDate(2024, 12, 31))
    }

    @Test
    fun yearMonthAndTime() {
        assertEquals(YearMonth(2025, 1), YearMonth(2024, 12).plusMonths(1))
        assertEquals(YearMonth(2023, 12), YearMonth(2024, 1).plusMonths(-1))
        assertEquals(30, YearMonth(2026, 11).lengthOfMonth)
        assertEquals(CivilDate(2026, 11, 30), YearMonth(2026, 11).atEndOfMonth())
        assertEquals(YearMonth(2026, 11), CivilDate(2026, 11, 16).yearMonth)
        assertEquals(13 * 3600 + 5 * 60 + 9, CivilTime(13, 5, 9).secondOfDay)
        assertEquals(CivilTime(0, 0), CivilTime.fromSecondOfDay(86400))
        assertTrue(CivilTime(9, 59) < CivilTime(10, 0))
        assertFailsWith<IllegalArgumentException> { CivilTime(24, 0) }
    }
}
