package io.tedd.cmp.hig.components.picker

import io.tedd.cmp.hig.tokens.date.CivilDate
import io.tedd.cmp.hig.tokens.date.DateField
import io.tedd.cmp.hig.tokens.date.DayOfWeek
import io.tedd.cmp.hig.tokens.date.NameStyle
import io.tedd.cmp.hig.tokens.date.PlatformCalendar
import io.tedd.cmp.hig.tokens.date.YearMonth

/** 달력 그리드 생성·범위 클램프·로캘 서식. 컴포저블과 분리된 순수 계산. */
internal object CalendarMath {
    fun weekdayOrder(first: DayOfWeek): List<DayOfWeek> = List(7) { DayOfWeek.ofIso(first.isoNumber + it) }

    /** 월 1일 앞의 빈 칸 수. */
    fun leadingBlanks(ym: YearMonth, first: DayOfWeek): Int = (ym.atDay(1).dayOfWeek.isoNumber - first.isoNumber).mod(7)

    /** 7칸 주 단위 목록. 월 밖 칸은 null. 필요한 주만(4~6행). */
    fun weeks(ym: YearMonth, first: DayOfWeek): List<List<CivilDate?>> {
        val blanks = leadingBlanks(ym, first)
        val cells = List(blanks) { null } + (1..ym.lengthOfMonth).map { ym.atDay(it) }
        return cells.chunked(7).map { it + List(7 - it.size) { null } }
    }

    fun isEnabled(date: CivilDate, range: ClosedRange<CivilDate>?): Boolean = range == null || date in range

    fun clampDate(date: CivilDate, range: ClosedRange<CivilDate>?): CivilDate =
        if (range == null) date else date.coerceIn(range.start, range.endInclusive)

    fun clampMonth(ym: YearMonth, range: ClosedRange<CivilDate>?): YearMonth =
        if (range == null) ym else ym.coerceIn(range.start.yearMonth, range.endInclusive.yearMonth)

    fun canMove(ym: YearMonth, delta: Int, range: ClosedRange<CivilDate>?): Boolean =
        clampMonth(ym.plusMonths(delta), range) == ym.plusMonths(delta)

    private val zeroDigits = mapOf("arab" to '٠', "arabext" to '۰', "deva" to '०', "beng" to '০', "thai" to '๐')

    /** BCP-47 `-u-nu-xxx` 숫자 체계로 변환. 지정이 없으면 ASCII. */
    fun digits(n: Int, localeTag: String, minWidth: Int = 1): String {
        val text = n.toString().padStart(minWidth, '0')
        val zero = zeroDigits[localeTag.substringAfter("-nu-", "").substringBefore('-')] ?: return text
        return text.map { zero + (it - '0') }.joinToString("")
    }

    fun usesNumericMonth(localeTag: String) =
        PlatformCalendar.monthNames(localeTag, NameStyle.Short, false)[0].firstOrNull()?.isDigit() == true

    /** 칩 표기: "Nov 16, 2026" / "16 Nov 2026" / "2026. 11. 16.". */
    fun format(date: CivilDate, localeTag: String): String {
        val order = PlatformCalendar.fieldOrder(localeTag)
        val d = digits(date.day, localeTag)
        val y = digits(date.year, localeTag)
        if (usesNumericMonth(localeTag)) {
            val parts = order.map { when (it) { DateField.Year -> y; DateField.Month -> digits(date.month, localeTag); DateField.Day -> d } }
            return parts.joinToString(". ") + "."
        }
        val m = PlatformCalendar.monthNames(localeTag, NameStyle.Short, false)[date.month - 1]
        return join(order, y, m, d)
    }

    /** 접근성 낭독용 전체 날짜: "November 16, 2026" / "2026년 11월 16일". */
    fun describe(date: CivilDate, localeTag: String): String {
        val d = digits(date.day, localeTag)
        if (usesNumericMonth(localeTag)) {
            val title = PlatformCalendar.monthYearTitle(localeTag, date.yearMonth)
            val suffix = when (title.lastOrNull()) { '월' -> "일"; '月' -> "日"; else -> "" }
            return "$title $d$suffix"
        }
        val m = PlatformCalendar.monthNames(localeTag, NameStyle.Wide, false)[date.month - 1]
        return join(PlatformCalendar.fieldOrder(localeTag), digits(date.year, localeTag), m, d)
    }

    private fun join(order: List<DateField>, year: String, month: String, day: String): String {
        val text = order.joinToString(" ") { when (it) { DateField.Year -> year; DateField.Month -> month; DateField.Day -> day } }
        return if (order.first() == DateField.Month) text.replace("$day $year", "$day, $year") else text
    }
}
