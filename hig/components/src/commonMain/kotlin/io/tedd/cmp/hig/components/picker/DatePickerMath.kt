package io.tedd.cmp.hig.components.picker

import io.tedd.cmp.hig.tokens.date.CivilDate
import io.tedd.cmp.hig.tokens.date.CivilTime
import io.tedd.cmp.hig.tokens.date.NameStyle
import io.tedd.cmp.hig.tokens.date.PlatformCalendar

/** 시간대 없는 지역 날짜·시각. 변환은 호출부 책임. */
data class HigDateTime(val date: CivilDate, val time: CivilTime = CivilTime(0, 0)) : Comparable<HigDateTime> {
    override fun compareTo(other: HigDateTime): Int = compareValuesBy(this, other, HigDateTime::date, HigDateTime::time)
}

enum class DatePickerComponents { Date, HourAndMinute, DateAndTime }

enum class DatePickerStyle { Compact, Graphical, Wheels }

/** 날짜·시각 휠 매핑과 정규화 계산. */
internal object DatePickerMath {
    /** 날짜+요일 휠의 범위 없는 기본 창(값 기준 ±일수). */
    const val DayWindowHalf = 3650
    private const val MaxDayWindow = 40000

    fun hour12(hour: Int): Int = if (hour % 12 == 0) 12 else hour % 12

    fun isPm(hour: Int): Boolean = hour >= 12

    fun hour24(hour12: Int, pm: Boolean): Int = hour12 % 12 + if (pm) 12 else 0

    /** 간격의 배수로 가장 가까운 분. 시를 넘기지 않는다. */
    fun snapMinute(minute: Int, interval: Int): Int {
        require(interval in 1..60 && 60 % interval == 0) { "minuteInterval=$interval" }
        return ((minute + interval / 2) / interval * interval).coerceAtMost(60 - interval)
    }

    fun composeDate(year: Int, month: Int, day: Int, range: ClosedRange<CivilDate>?): CivilDate =
        CalendarMath.clampDate(CivilDate(year, month, minOf(day, CivilDate.lengthOfMonth(year, month))), range)

    fun normalize(value: HigDateTime, range: ClosedRange<CivilDate>?, minuteInterval: Int): HigDateTime =
        HigDateTime(CalendarMath.clampDate(value.date, range), CivilTime(value.time.hour, snapMinute(value.time.minute, minuteInterval)))

    /** 최신 [latest] 가 아직 [normalized] 로 정규화될 때만 true. 그 사이 값이 바뀌었다면 낡은 정규화 값으로 덮어쓰지 않는다. */
    fun shouldNotifyNormalized(latest: HigDateTime, normalized: HigDateTime, range: ClosedRange<CivilDate>?, minuteInterval: Int): Boolean =
        latest != normalized && normalize(latest, range, minuteInterval) == normalized

    fun yearBounds(range: ClosedRange<CivilDate>?, around: Int): IntRange =
        if (range != null) range.start.year..range.endInclusive.year else (around - 100)..(around + 100)

    /** 칩용 시각: "9:41 AM" / "09:41" / "오전 9:41". */
    fun formatTime(time: CivilTime, use24Hour: Boolean, localeTag: String): String {
        val mm = CalendarMath.digits(time.minute, localeTag, 2)
        if (use24Hour) return "${CalendarMath.digits(time.hour, localeTag, 2)}:$mm"
        val (am, pm) = PlatformCalendar.amPmSymbols(localeTag)
        val symbol = if (isPm(time.hour)) pm else am
        val clock = "${CalendarMath.digits(hour12(time.hour), localeTag)}:$mm"
        return if (CalendarMath.usesNumericMonth(localeTag)) "$symbol $clock" else "$clock $symbol"
    }

    /** 요일+날짜 휠 라벨: "Mon Nov 16" / "11. 16. (월)". */
    fun dayLabel(date: CivilDate, weekday: String, localeTag: String): String {
        val d = CalendarMath.digits(date.day, localeTag)
        if (CalendarMath.usesNumericMonth(localeTag)) return "${CalendarMath.digits(date.month, localeTag)}. $d. ($weekday)"
        return "$weekday ${PlatformCalendar.monthNames(localeTag, NameStyle.Short, false)[date.month - 1]} $d"
    }

    /** 요일+날짜 휠의 (첫 날, 일수). */
    fun dayWindow(range: ClosedRange<CivilDate>?, value: CivilDate): Pair<CivilDate, Int> {
        if (range == null) return value.plusDays(-DayWindowHalf) to DayWindowHalf * 2 + 1
        val count = (range.endInclusive.toEpochDay() - range.start.toEpochDay() + 1).toInt().coerceIn(1, MaxDayWindow)
        return range.start to count
    }
}
