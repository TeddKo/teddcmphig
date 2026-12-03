package io.tedd.cmp.hig.tokens.date

import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarIdentifierGregorian
import platform.Foundation.NSDateComponents
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSDateFormatterNoStyle
import platform.Foundation.NSDateFormatterShortStyle
import platform.Foundation.NSLocale
import platform.Foundation.NSTimeZone
import platform.Foundation.currentLocale
import platform.Foundation.localeIdentifier
import platform.Foundation.timeZoneForSecondsFromGMT

actual object PlatformCalendar {
    private fun calendar(localeTag: String): NSCalendar =
        NSCalendar(calendarIdentifier = NSCalendarIdentifierGregorian).apply {
            locale = NSLocale(localeIdentifier = localeTag)
            timeZone = NSTimeZone.timeZoneForSecondsFromGMT(0)
        }

    private fun formatter(localeTag: String): NSDateFormatter = NSDateFormatter().apply {
        locale = NSLocale(localeIdentifier = localeTag)
        calendar = calendar(localeTag)
        timeZone = NSTimeZone.timeZoneForSecondsFromGMT(0)
    }

    private fun template(localeTag: String, template: String): String =
        NSDateFormatter.dateFormatFromTemplate(template, 0u, NSLocale(localeIdentifier = localeTag)) ?: template

    private fun List<*>.strings(): List<String> = map { it as String }

    actual fun firstDayOfWeek(localeTag: String): DayOfWeek =
        DayOfWeek.ofIso((calendar(localeTag).firstWeekday.toInt() - 2).mod(7) + 1)

    actual fun monthNames(localeTag: String, style: NameStyle, standalone: Boolean): List<String> {
        val f = formatter(localeTag)
        return when (style) {
            NameStyle.Wide -> if (standalone) f.standaloneMonthSymbols else f.monthSymbols
            NameStyle.Short -> if (standalone) f.shortStandaloneMonthSymbols else f.shortMonthSymbols
            NameStyle.Narrow -> if (standalone) f.veryShortStandaloneMonthSymbols else f.veryShortMonthSymbols
        }.strings()
    }

    actual fun weekdayNames(localeTag: String, style: NameStyle, standalone: Boolean): List<String> {
        val f = formatter(localeTag)
        val sundayFirst = when (style) {
            NameStyle.Wide -> if (standalone) f.standaloneWeekdaySymbols else f.weekdaySymbols
            NameStyle.Short -> if (standalone) f.shortStandaloneWeekdaySymbols else f.shortWeekdaySymbols
            NameStyle.Narrow -> if (standalone) f.veryShortStandaloneWeekdaySymbols else f.veryShortWeekdaySymbols
        }.strings()
        return sundayFirst.drop(1) + sundayFirst.first()
    }

    actual fun uses24Hour(localeTag: String): Boolean =
        template(localeTag, "j").let { p -> p.any { it == 'H' || it == 'k' } }

    actual fun amPmSymbols(localeTag: String): Pair<String, String> =
        formatter(localeTag).let { it.AMSymbol to it.PMSymbol }

    actual fun fieldOrder(localeTag: String): List<DateField> = fieldOrderFromPattern(template(localeTag, "yMd"))

    actual fun monthYearTitle(localeTag: String, yearMonth: YearMonth): String {
        val f = formatter(localeTag)
        f.dateFormat = template(localeTag, "yMMMM")
        val parts = NSDateComponents().apply {
            year = yearMonth.year.toLong()
            month = yearMonth.month.toLong()
            day = 1
        }
        return f.stringFromDate(f.calendar.dateFromComponents(parts)!!)
    }

    actual fun currentLocaleTag(): String = NSLocale.currentLocale.localeIdentifier.substringBefore('@').replace('_', '-').ifBlank { "en-US" }

    actual fun shortDate(localeTag: String, year: Int, month: Int, day: Int): String {
        val f = formatter(localeTag)
        f.dateStyle = NSDateFormatterShortStyle
        f.timeStyle = NSDateFormatterNoStyle
        val parts = NSDateComponents().apply {
            this.year = year.toLong()
            this.month = month.toLong()
            this.day = day.toLong()
        }
        return f.stringFromDate(f.calendar.dateFromComponents(parts)!!)
    }
}
