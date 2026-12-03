package io.tedd.cmp.hig.tokens.date

import java.text.DateFormat
import java.text.DateFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

/**
 * Android(API 23)·desktop 공용 구현. java.util/java.text 만 사용하므로 Context 불필요.
 * 요일은 standalone 과 format 형태를 구분하지 않는다(SimpleDateFormat 에 요일 standalone 문자 없음).
 */
actual object PlatformCalendar {
    private val utc: TimeZone = TimeZone.getTimeZone("UTC")

    private fun format(pattern: String, locale: Locale, year: Int, month0: Int, day: Int): String {
        val cal = GregorianCalendar(utc, locale).apply { clear(); set(year, month0, day) }
        return SimpleDateFormat(pattern, locale).apply { calendar = GregorianCalendar(utc, locale) }.format(cal.time)
    }

    actual fun firstDayOfWeek(localeTag: String): DayOfWeek =
        DayOfWeek.ofIso((Calendar.getInstance(Locale.forLanguageTag(localeTag)).firstDayOfWeek - 2).mod(7) + 1)

    actual fun monthNames(localeTag: String, style: NameStyle, standalone: Boolean): List<String> {
        val locale = Locale.forLanguageTag(localeTag)
        val letter = if (standalone) "L" else "M"
        val pattern = if (style == NameStyle.Wide) letter.repeat(4) else letter.repeat(3)
        return List(12) {
            val name = format(pattern, locale, 2021, it, 15)
            if (style == NameStyle.Narrow) narrowOf(name) else name
        }
    }

    actual fun weekdayNames(localeTag: String, style: NameStyle, standalone: Boolean): List<String> {
        val locale = Locale.forLanguageTag(localeTag)
        val pattern = if (style == NameStyle.Wide) "EEEE" else "EEE"
        return List(7) {
            val name = format(pattern, locale, 2021, 0, 4 + it)
            if (style == NameStyle.Narrow) narrowOf(name) else name
        }
    }

    actual fun uses24Hour(localeTag: String): Boolean {
        val pattern = (DateFormat.getTimeInstance(DateFormat.SHORT, Locale.forLanguageTag(localeTag)) as SimpleDateFormat).toPattern()
        return unquoted(pattern).any { it == 'H' || it == 'k' }
    }

    actual fun amPmSymbols(localeTag: String): Pair<String, String> {
        val s = DateFormatSymbols.getInstance(Locale.forLanguageTag(localeTag)).amPmStrings
        return s[0] to s[1]
    }

    actual fun fieldOrder(localeTag: String): List<DateField> =
        fieldOrderFromPattern((DateFormat.getDateInstance(DateFormat.SHORT, Locale.forLanguageTag(localeTag)) as SimpleDateFormat).toPattern())

    actual fun monthYearTitle(localeTag: String, yearMonth: YearMonth): String {
        val locale = Locale.forLanguageTag(localeTag)
        val long = (DateFormat.getDateInstance(DateFormat.LONG, locale) as SimpleDateFormat).toPattern()
        return format(monthYearPattern(long), locale, yearMonth.year, yearMonth.month - 1, 1)
    }

    actual fun currentLocaleTag(): String = Locale.getDefault().toLanguageTag().takeIf { it != "und" } ?: "en-US"

    actual fun shortDate(localeTag: String, year: Int, month: Int, day: Int): String {
        val locale = Locale.forLanguageTag(localeTag)
        val pattern = (DateFormat.getDateInstance(DateFormat.SHORT, locale) as SimpleDateFormat).toPattern()
        return format(pattern, locale, year, month - 1, day)
    }

    private fun unquoted(pattern: String): String {
        val sb = StringBuilder()
        var quoted = false
        for (c in pattern) if (c == '\'') quoted = !quoted else if (!quoted) sb.append(c)
        return sb.toString()
    }

    /** LONG 날짜 패턴에서 일(d)과 그 뒤 리터럴("일", ", " 등)을 제거하고 월을 standalone(L)로 바꾼 "월 연도" 패턴. */
    internal fun monthYearPattern(longPattern: String): String {
        class Tok(val field: Boolean, val text: String)
        val toks = ArrayList<Tok>()
        var i = 0
        while (i < longPattern.length) {
            val c = longPattern[i]
            when {
                c == '\'' -> {
                    val sb = StringBuilder()
                    i++
                    while (i < longPattern.length) {
                        if (longPattern[i] == '\'') {
                            if (i + 1 < longPattern.length && longPattern[i + 1] == '\'') { sb.append('\''); i += 2; continue }
                            break
                        }
                        sb.append(longPattern[i++])
                    }
                    i++
                    toks += Tok(false, sb.toString())
                }
                c in 'a'..'z' || c in 'A'..'Z' -> {
                    var j = i
                    while (j < longPattern.length && longPattern[j] == c) j++
                    toks += Tok(true, longPattern.substring(i, j))
                    i = j
                }
                else -> { toks += Tok(false, c.toString()); i++ }
            }
        }
        val merged = ArrayList<Tok>()
        for (t in toks) {
            if (!t.field && merged.isNotEmpty() && !merged.last().field) merged[merged.lastIndex] = Tok(false, merged.last().text + t.text) else merged += t
        }
        val d = merged.indexOfFirst { it.field && it.text[0] == 'd' }
        if (d >= 0) {
            if (d + 1 < merged.size && !merged[d + 1].field) merged.removeAt(d + 1)
            merged.removeAt(d)
        }
        val edge = { c: Char -> c.isWhitespace() || c in ",./-" }
        if (merged.isNotEmpty() && !merged.last().field) merged[merged.lastIndex] = Tok(false, merged.last().text.trimEnd(edge))
        if (merged.isNotEmpty() && !merged.first().field) merged[0] = Tok(false, merged.first().text.trimStart(edge))
        val out = StringBuilder()
        for (t in merged) {
            when {
                t.field && t.text[0] == 'M' && t.text.length >= 3 -> out.append(t.text.replace('M', 'L'))
                t.field -> out.append(t.text)
                t.text.any { it.isLetter() } -> out.append('\'').append(t.text.replace("'", "''")).append('\'')
                else -> out.append(t.text)
            }
        }
        return out.toString()
    }
}
