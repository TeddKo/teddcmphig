package io.tedd.cmp.hig.tokens.date

private const val SEP = "|"

private fun jsMonthNames(tag: String, width: String, standalone: Boolean): String = js(
    "(function(){var o=[];for(var m=0;m<12;m++){var d=new Date(Date.UTC(2021,m,15));" +
        "var f=new Intl.DateTimeFormat(tag,{timeZone:'UTC',calendar:'gregory',month:width,day:standalone?undefined:'numeric'});" +
        "o.push(standalone?f.format(d):f.formatToParts(d).filter(function(p){return p.type==='month'})[0].value)}return o.join('|')})()",
)

private fun jsWeekdayNames(tag: String, width: String): String = js(
    "(function(){var f=new Intl.DateTimeFormat(tag,{timeZone:'UTC',weekday:width});var o=[];" +
        "for(var i=0;i<7;i++)o.push(f.format(new Date(Date.UTC(2021,0,4+i))));return o.join('|')})()",
)

private fun jsFirstDay(tag: String): Int = js(
    "(function(){var l=new Intl.Locale(tag);var w=l.getWeekInfo?l.getWeekInfo():l.weekInfo;return w?w.firstDay:7})()",
)

private fun jsUses24Hour(tag: String): Boolean = js(
    "(function(){var h=new Intl.DateTimeFormat(tag,{hour:'numeric'}).resolvedOptions().hourCycle;return h==='h23'||h==='h24'})()",
)

private fun jsAmPm(tag: String): String = js(
    "(function(){var f=new Intl.DateTimeFormat(tag,{timeZone:'UTC',hour:'numeric',hour12:true});" +
        "function p(h){var x=f.formatToParts(new Date(Date.UTC(2021,0,4,h))).filter(function(q){return q.type==='dayPeriod'})[0];return x?x.value:''}" +
        "return p(1)+'|'+p(13)})()",
)

private fun jsFieldOrder(tag: String): String = js(
    "new Intl.DateTimeFormat(tag,{timeZone:'UTC',calendar:'gregory',year:'numeric',month:'numeric',day:'numeric'})" +
        ".formatToParts(new Date(Date.UTC(2021,10,16))).map(function(p){return p.type})" +
        ".filter(function(t){return t==='year'||t==='month'||t==='day'}).join('|')",
)

private fun jsMonthYear(tag: String, year: Int, month: Int): String = js(
    "new Intl.DateTimeFormat(tag,{timeZone:'UTC',calendar:'gregory',year:'numeric',month:'long'}).format(new Date(Date.UTC(year,month-1,15)))",
)

private fun jsShortDate(tag: String, year: Int, month: Int, day: Int): String = js(
    "new Intl.DateTimeFormat(tag,{timeZone:'UTC',calendar:'gregory',dateStyle:'short'}).format(new Date(Date.UTC(year,month-1,day)))",
)

private fun jsLocaleTag(): String = js("(typeof navigator!=='undefined'&&navigator.language)||'en-US'")

private fun NameStyle.width(): String = when (this) {
    NameStyle.Wide -> "long"
    NameStyle.Short -> "short"
    NameStyle.Narrow -> "narrow"
}

actual object PlatformCalendar {
    actual fun firstDayOfWeek(localeTag: String): DayOfWeek = DayOfWeek.ofIso(jsFirstDay(localeTag))

    actual fun monthNames(localeTag: String, style: NameStyle, standalone: Boolean): List<String> =
        jsMonthNames(localeTag, style.width(), standalone).split(SEP)

    actual fun weekdayNames(localeTag: String, style: NameStyle, standalone: Boolean): List<String> =
        jsWeekdayNames(localeTag, style.width()).split(SEP)

    actual fun uses24Hour(localeTag: String): Boolean = jsUses24Hour(localeTag)

    actual fun amPmSymbols(localeTag: String): Pair<String, String> =
        jsAmPm(localeTag).split(SEP).let { it[0] to it[1] }

    actual fun fieldOrder(localeTag: String): List<DateField> = jsFieldOrder(localeTag).split(SEP).map {
        when (it) {
            "year" -> DateField.Year
            "month" -> DateField.Month
            else -> DateField.Day
        }
    }

    actual fun monthYearTitle(localeTag: String, yearMonth: YearMonth): String =
        jsMonthYear(localeTag, yearMonth.year, yearMonth.month)

    actual fun currentLocaleTag(): String = jsLocaleTag()

    actual fun shortDate(localeTag: String, year: Int, month: Int, day: Int): String = jsShortDate(localeTag, year, month, day)
}
