package io.tedd.cmp.hig.tokens.date

/** 이름 길이 단계. Narrow 는 한 글자 수준(CLDR narrow). */
enum class NameStyle { Wide, Short, Narrow }

/** 날짜 입력 필드. 순서는 [PlatformCalendar.fieldOrder]. */
enum class DateField { Year, Month, Day }

/**
 * 로캘 의존 달력 데이터. 로캘은 BCP-47 태그 문자열("en-US", "ar-u-nu-arab").
 * 월 목록은 1월부터 12개, 요일 목록은 월요일부터 7개(ISO 순서).
 */
expect object PlatformCalendar {
    fun firstDayOfWeek(localeTag: String): DayOfWeek
    fun monthNames(localeTag: String, style: NameStyle, standalone: Boolean): List<String>
    fun weekdayNames(localeTag: String, style: NameStyle, standalone: Boolean): List<String>
    fun uses24Hour(localeTag: String): Boolean
    fun amPmSymbols(localeTag: String): Pair<String, String>
    fun fieldOrder(localeTag: String): List<DateField>

    /** 연호 없는 "월 연도" 제목(예: "November 2026", "2026년 11월"). 숫자는 로캘 숫자 체계. */
    fun monthYearTitle(localeTag: String, yearMonth: YearMonth): String

    /** 플랫폼 로캘의 BCP-47 태그("ko-KR"). 알 수 없으면 "en-US". */
    fun currentLocaleTag(): String

    /** 플랫폼 짧은 날짜 스타일(en-US "11/20/26", ko-KR "26. 11. 20."). */
    fun shortDate(localeTag: String, year: Int, month: Int, day: Int): String
}

/** 날짜 패턴(CLDR/ICU/SimpleDateFormat 문자 y·M·d)에서 필드 등장 순서 추출. 따옴표 구간은 무시. */
internal fun fieldOrderFromPattern(pattern: String): List<DateField> {
    val out = ArrayList<DateField>(3)
    var quoted = false
    for (c in pattern) {
        if (c == '\'') {
            quoted = !quoted
            continue
        }
        if (quoted) continue
        val field = when (c) {
            'y', 'Y', 'u', 'r' -> DateField.Year
            'M', 'L' -> DateField.Month
            'd' -> DateField.Day
            else -> continue
        }
        if (field !in out) out += field
    }
    return out
}

/** 한 글자 수준 이름 도출: 숫자로 시작하면(예: "11월") 원문 유지, 아니면 첫 글자. */
internal fun narrowOf(name: String): String =
    if (name.firstOrNull()?.isDigit() == true || name.isEmpty()) name else name.take(1).uppercase()
