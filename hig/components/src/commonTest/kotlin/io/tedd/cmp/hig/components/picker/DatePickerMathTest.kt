package io.tedd.cmp.hig.components.picker

import io.tedd.cmp.hig.tokens.date.CivilDate
import io.tedd.cmp.hig.tokens.date.CivilTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DatePickerMathTest {
    @Test
    fun twelveHourConversion() {
        assertEquals(12, DatePickerMath.hour12(0))
        assertEquals(12, DatePickerMath.hour12(12))
        assertEquals(1, DatePickerMath.hour12(13))
        assertEquals(11, DatePickerMath.hour12(23))
        assertEquals(false, DatePickerMath.isPm(11))
        assertEquals(true, DatePickerMath.isPm(12))
        for (h in 0..23) assertEquals(h, DatePickerMath.hour24(DatePickerMath.hour12(h), DatePickerMath.isPm(h)))
    }

    @Test
    fun minuteIntervalSnapsAndStaysInHour() {
        assertEquals(0, DatePickerMath.snapMinute(7, 15))
        assertEquals(15, DatePickerMath.snapMinute(8, 15))
        assertEquals(45, DatePickerMath.snapMinute(59, 15))
        assertEquals(37, DatePickerMath.snapMinute(37, 1))
        assertEquals(30, DatePickerMath.snapMinute(44, 30))
        assertFailsWith<IllegalArgumentException> { DatePickerMath.snapMinute(10, 7) }
    }

    @Test
    fun composeDateClampsDayToMonthLength() {
        assertEquals(CivilDate(2026, 2, 28), DatePickerMath.composeDate(2026, 2, 31, null))
        assertEquals(CivilDate(2028, 2, 29), DatePickerMath.composeDate(2028, 2, 31, null))
        assertEquals(CivilDate(2027, 2, 28), DatePickerMath.composeDate(2027, 2, 29, null))
        assertEquals(CivilDate(2026, 4, 30), DatePickerMath.composeDate(2026, 4, 31, null))
    }

    @Test
    fun composeDateClampsToRange() {
        val r = CivilDate(2026, 3, 10)..CivilDate(2026, 9, 20)
        assertEquals(CivilDate(2026, 3, 10), DatePickerMath.composeDate(2026, 1, 5, r))
        assertEquals(CivilDate(2026, 9, 20), DatePickerMath.composeDate(2030, 12, 25, r))
        assertEquals(CivilDate(2026, 6, 15), DatePickerMath.composeDate(2026, 6, 15, r))
    }

    @Test
    fun normalizeSnapsMinuteAndClampsDate() {
        val r = CivilDate(2026, 11, 1)..CivilDate(2026, 11, 30)
        val v = HigDateTime(CivilDate(2027, 1, 1), CivilTime(10, 52))
        val n = DatePickerMath.normalize(v, r, 15)
        assertEquals(HigDateTime(CivilDate(2026, 11, 30), CivilTime(10, 45)), n)
        assertEquals(v, DatePickerMath.normalize(v, null, 1))
    }

    @Test
    fun yearBoundsFollowRangeOrWindow() {
        assertEquals(2020..2030, DatePickerMath.yearBounds(CivilDate(2020, 5, 1)..CivilDate(2030, 1, 1), 2026))
        assertEquals(1926..2126, DatePickerMath.yearBounds(null, 2026))
    }

    @Test
    fun dayWindowCoversRangeOrCenter() {
        val value = CivilDate(2026, 11, 16)
        val (base, count) = DatePickerMath.dayWindow(null, value)
        assertEquals(value, base.plusDays(DatePickerMath.DayWindowHalf))
        assertEquals(DatePickerMath.DayWindowHalf * 2 + 1, count)
        val r = CivilDate(2026, 11, 10)..CivilDate(2026, 11, 20)
        val (b2, c2) = DatePickerMath.dayWindow(r, value)
        assertEquals(CivilDate(2026, 11, 10), b2)
        assertEquals(11, c2)
        assertTrue(b2.plusDays(c2 - 1) == r.endInclusive)
    }

    @Test
    fun dateTimeOrdering() {
        assertTrue(HigDateTime(CivilDate(2026, 1, 1), CivilTime(23, 0)) < HigDateTime(CivilDate(2026, 1, 2), CivilTime(0, 0)))
        assertTrue(HigDateTime(CivilDate(2026, 1, 1), CivilTime(9, 0)) < HigDateTime(CivilDate(2026, 1, 1), CivilTime(9, 5)))
    }

    @Test
    fun shouldNotifyNormalized_판정() {
        val r = CivilDate(2026, 11, 10)..CivilDate(2026, 11, 20)
        val out = HigDateTime(CivilDate(2026, 11, 25), CivilTime(9, 0))
        val clamped = DatePickerMath.normalize(out, r, 1)
        assertTrue(DatePickerMath.shouldNotifyNormalized(out, clamped, r, 1))
        assertFalse(DatePickerMath.shouldNotifyNormalized(clamped, clamped, r, 1))
        val newer = HigDateTime(CivilDate(2026, 11, 15), CivilTime(9, 0))
        assertFalse(DatePickerMath.shouldNotifyNormalized(newer, clamped, r, 1))
    }
}
