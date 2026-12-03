package io.tedd.cmp.hig.tokens.date

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PlatformCalendarTest {
    private val pc = PlatformCalendar

    @Test
    fun englishSymbols() {
        assertEquals("November", pc.monthNames("en-US", NameStyle.Wide, standalone = true)[10])
        assertEquals("Nov", pc.monthNames("en-US", NameStyle.Short, standalone = false)[10])
        assertEquals(12, pc.monthNames("en-US", NameStyle.Narrow, standalone = true).size)
        assertEquals(listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"), pc.weekdayNames("en-US", NameStyle.Wide, standalone = true))
        assertEquals("Mon", pc.weekdayNames("en-US", NameStyle.Short, standalone = true)[0])
        assertEquals("M", pc.weekdayNames("en-US", NameStyle.Narrow, standalone = true)[0])
        assertEquals(DayOfWeek.Sunday, pc.firstDayOfWeek("en-US"))
        assertEquals(DayOfWeek.Monday, pc.firstDayOfWeek("en-GB"))
        assertFalse(pc.uses24Hour("en-US"))
        assertTrue(pc.uses24Hour("en-GB"))
        assertEquals("AM" to "PM", pc.amPmSymbols("en-US"))
        assertEquals(listOf(DateField.Month, DateField.Day, DateField.Year), pc.fieldOrder("en-US"))
        assertEquals(listOf(DateField.Day, DateField.Month, DateField.Year), pc.fieldOrder("en-GB"))
        assertEquals("November 2026", pc.monthYearTitle("en-US", YearMonth(2026, 11)))
    }

    @Test
    fun shortDateFollowsPlatformShortStyle() {
        assertEquals("11/20/26", pc.shortDate("en-US", 2026, 11, 20))
        assertTrue(pc.currentLocaleTag().isNotBlank())
    }

    @Test
    fun koreanSymbols() {
        assertEquals("11월", pc.monthNames("ko-KR", NameStyle.Wide, standalone = true)[10])
        assertEquals("월요일", pc.weekdayNames("ko-KR", NameStyle.Wide, standalone = true)[0])
        assertEquals("월", pc.weekdayNames("ko-KR", NameStyle.Short, standalone = true)[0])
        assertEquals("일", pc.weekdayNames("ko-KR", NameStyle.Narrow, standalone = true)[6])
        assertEquals(DayOfWeek.Sunday, pc.firstDayOfWeek("ko-KR"))
        assertFalse(pc.uses24Hour("ko-KR"))
        assertEquals("오전" to "오후", pc.amPmSymbols("ko-KR"))
        assertEquals(listOf(DateField.Year, DateField.Month, DateField.Day), pc.fieldOrder("ko-KR"))
        assertEquals("2026년 11월", pc.monthYearTitle("ko-KR", YearMonth(2026, 11)))
    }

    @Test
    fun arabicSymbolsAndDigits() {
        val months = pc.monthNames("ar", NameStyle.Wide, standalone = true)
        assertEquals(12, months.size)
        assertTrue(months.all { name -> name.any { it in '؀'..'ۿ' } }, "아랍 문자 월 이름: $months")
        val weekdays = pc.weekdayNames("ar", NameStyle.Wide, standalone = true)
        assertTrue(weekdays.all { name -> name.any { it in '؀'..'ۿ' } }, "아랍 문자 요일 이름: $weekdays")
        assertEquals(DayOfWeek.Saturday, pc.firstDayOfWeek("ar-EG"))
        val title = pc.monthYearTitle("ar-u-nu-arab", YearMonth(2026, 11))
        assertTrue(title.contains(months[10]) || title.any { it in '؀'..'ۿ' }, title)
        assertTrue("٢٠٢٦" in title, "아랍-인도 숫자: $title")
        val latin = pc.monthYearTitle("ar-u-nu-latn", YearMonth(2026, 11))
        assertTrue("2026" in latin, "라틴 숫자: $latin")
    }
}
