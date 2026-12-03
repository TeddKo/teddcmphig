package io.tedd.cmp.hig.tokens.date

/** ISO 요일. [isoNumber] 는 월=1 … 일=7. */
enum class DayOfWeek(val isoNumber: Int) {
    Monday(1), Tuesday(2), Wednesday(3), Thursday(4), Friday(5), Saturday(6), Sunday(7);

    companion object {
        fun ofIso(n: Int): DayOfWeek = entries[(n - 1).mod(7)]
    }
}

/** ISO-8601 주차(주 기준 연도 + 1..53). */
data class IsoWeek(val weekBasedYear: Int, val week: Int)

/** 시간대 없는 역일(proleptic Gregorian). 에포크일 1970-01-01 = 0. */
data class CivilDate(val year: Int, val month: Int, val day: Int) : Comparable<CivilDate> {
    init {
        require(month in 1..12) { "month=$month" }
        require(day in 1..lengthOfMonth(year, month)) { "day=$day (year=$year, month=$month)" }
    }

    val yearMonth: YearMonth get() = YearMonth(year, month)

    val dayOfYear: Int get() = (toEpochDay() - CivilDate(year, 1, 1).toEpochDay()).toInt() + 1

    val dayOfWeek: DayOfWeek get() = DayOfWeek.ofIso((toEpochDay() + 3).mod(7L).toInt() + 1)

    val isoWeek: IsoWeek
        get() {
            val week = (dayOfYear - dayOfWeek.isoNumber + 10) / 7
            return when {
                week < 1 -> IsoWeek(year - 1, weeksInIsoYear(year - 1))
                week > weeksInIsoYear(year) -> IsoWeek(year + 1, 1)
                else -> IsoWeek(year, week)
            }
        }

    fun toEpochDay(): Long {
        val y = if (month <= 2) year - 1L else year.toLong()
        val era = y.floorDiv(400L)
        val yoe = y - era * 400
        val doy = (153 * (if (month > 2) month - 3 else month + 9) + 2) / 5 + day - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146097 + doe - 719468
    }

    fun plusDays(days: Long): CivilDate = fromEpochDay(toEpochDay() + days)

    fun plusDays(days: Int): CivilDate = plusDays(days.toLong())

    /** 말일 초과 시 해당 월 말일로 clamp. */
    fun plusMonths(months: Int): CivilDate {
        val ym = yearMonth.plusMonths(months)
        return CivilDate(ym.year, ym.month, minOf(day, ym.lengthOfMonth))
    }

    /** 2/29 → 비윤년이면 2/28 로 clamp. */
    fun plusYears(years: Int): CivilDate = plusMonths(years * 12)

    override fun compareTo(other: CivilDate): Int =
        compareValuesBy(this, other, CivilDate::year, CivilDate::month, CivilDate::day)

    override fun toString(): String = "${year.toString().padStart(4, '0')}-${month.toString().padStart(2, '0')}-${day.toString().padStart(2, '0')}"

    companion object {
        fun isLeapYear(year: Int): Boolean = (year % 4 == 0 && year % 100 != 0) || year % 400 == 0

        fun lengthOfMonth(year: Int, month: Int): Int = when (month) {
            2 -> if (isLeapYear(year)) 29 else 28
            4, 6, 9, 11 -> 30
            else -> 31
        }

        fun fromEpochDay(epochDay: Long): CivilDate {
            val z = epochDay + 719468
            val era = z.floorDiv(146097L)
            val doe = z - era * 146097
            val yoe = (doe - doe / 1460 + doe / 36524 - doe / 146096) / 365
            val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
            val mp = (5 * doy + 2) / 153
            val d = (doy - (153 * mp + 2) / 5 + 1).toInt()
            val m = (if (mp < 10) mp + 3 else mp - 9).toInt()
            val y = (yoe + era * 400 + if (m <= 2) 1 else 0).toInt()
            return CivilDate(y, m, d)
        }

        private fun weeksInIsoYear(year: Int): Int {
            val jan1 = CivilDate(year, 1, 1).dayOfWeek
            return if (jan1 == DayOfWeek.Thursday || (isLeapYear(year) && jan1 == DayOfWeek.Wednesday)) 53 else 52
        }
    }
}

/** 연-월. 달력 헤더·월 이동 단위. */
data class YearMonth(val year: Int, val month: Int) : Comparable<YearMonth> {
    init {
        require(month in 1..12) { "month=$month" }
    }

    val lengthOfMonth: Int get() = CivilDate.lengthOfMonth(year, month)

    fun plusMonths(months: Int): YearMonth {
        val total = year * 12L + (month - 1) + months
        return YearMonth(total.floorDiv(12L).toInt(), total.mod(12L).toInt() + 1)
    }

    fun atDay(day: Int): CivilDate = CivilDate(year, month, day)

    fun atEndOfMonth(): CivilDate = CivilDate(year, month, lengthOfMonth)

    override fun compareTo(other: YearMonth): Int = compareValuesBy(this, other, YearMonth::year, YearMonth::month)
}

/** 날짜 없는 시각(초 단위까지). */
data class CivilTime(val hour: Int, val minute: Int, val second: Int = 0) : Comparable<CivilTime> {
    init {
        require(hour in 0..23) { "hour=$hour" }
        require(minute in 0..59) { "minute=$minute" }
        require(second in 0..59) { "second=$second" }
    }

    val secondOfDay: Int get() = hour * 3600 + minute * 60 + second

    override fun compareTo(other: CivilTime): Int = secondOfDay.compareTo(other.secondOfDay)

    companion object {
        /** 86400 초 단위로 wrap. */
        fun fromSecondOfDay(seconds: Int): CivilTime {
            val s = seconds.mod(86400)
            return CivilTime(s / 3600, s % 3600 / 60, s % 60)
        }
    }
}
