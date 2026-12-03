package io.tedd.cmp.hig.components.picker

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.runtime.withFrameNanos
import io.tedd.cmp.hig.tokens.date.CivilDate
import io.tedd.cmp.hig.tokens.date.CivilTime
import io.tedd.cmp.hig.tokens.date.DateField
import io.tedd.cmp.hig.tokens.date.NameStyle
import io.tedd.cmp.hig.tokens.date.PlatformCalendar
import androidx.compose.foundation.layout.fillMaxWidth

/**
 * 값 [index] 와 휠 위치를 양방향 동기화한 상태. 사용자가 휠을 정지시킨 뒤에만 [onSettled] 를 호출하고,
 * 호출부가 값을 거부(범위 클램프)하면 원래 행으로 되돌린다. 외부에서 [index] 가 바뀌면 그 행으로 스크롤.
 */
@Composable
internal fun rememberSyncedWheel(index: Int, onSettled: (Int) -> Unit): HigWheelState {
    val state = rememberHigWheelState(index)
    val want = rememberUpdatedState(index)
    val callback = rememberUpdatedState(onSettled)
    LaunchedEffect(state) {
        var settled = index
        var lastWant = index
        snapshotFlow { Triple(state.scrollable.isScrollInProgress, state.selectedIndex, want.value) }.collect { (busy, sel, w) ->
            if (busy) return@collect
            val external = w != lastWant
            lastWant = w
            if (!external && sel != settled) {
                settled = sel
                if (sel != w) {
                    callback.value(sel)
                    withFrameNanos { }
                }
            }
            val target = want.value
            lastWant = target
            if (state.selectedIndex != target) {
                settled = target
                state.animateScrollToIndex(target)
            } else {
                settled = target
            }
        }
    }
    return state
}

/** 구성에 맞는 휠 열 묶음. 날짜 열 순서·AM/PM 은 로캘. */
@Composable
internal fun DateWheels(
    value: HigDateTime,
    onValueChange: (HigDateTime) -> Unit,
    components: DatePickerComponents,
    range: ClosedRange<CivilDate>?,
    minuteInterval: Int,
    use24Hour: Boolean,
    localeTag: String,
    modifier: Modifier = Modifier,
) {
    fun emit(next: HigDateTime) {
        val n = DatePickerMath.normalize(next, range, minuteInterval)
        if (n != value) onValueChange(n)
    }
    HigWheelPickerRow(modifier.fillMaxWidth()) {
        when (components) {
            DatePickerComponents.Date -> DateColumns(value.date, range, localeTag) { emit(value.copy(date = it)) }
            DatePickerComponents.HourAndMinute -> TimeColumns(value.time, minuteInterval, use24Hour, localeTag, 1f, 1f, 1f) { emit(value.copy(time = it)) }
            DatePickerComponents.DateAndTime -> {
                DayColumn(value.date, range, localeTag, 185f) { emit(value.copy(date = it)) }
                TimeColumns(value.time, minuteInterval, use24Hour, localeTag, 57f, 57f, 69f) { emit(value.copy(time = it)) }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.DateColumns(
    date: CivilDate,
    range: ClosedRange<CivilDate>?,
    localeTag: String,
    onDate: (CivilDate) -> Unit,
) {
    val months = PlatformCalendar.monthNames(localeTag, NameStyle.Wide, standalone = true)
    val years = DatePickerMath.yearBounds(range, remember { date.year })
    for (field in PlatformCalendar.fieldOrder(localeTag)) when (field) {
        DateField.Month -> HigWheelPicker(
            rememberSyncedWheel(date.month - 1) { onDate(DatePickerMath.composeDate(date.year, it + 1, date.day, range)) },
            12, Modifier.weight(1.5f), cyclic = true, itemDescription = { months[it] },
        ) { HigWheelText(months[it]) }
        DateField.Day -> HigWheelPicker(
            rememberSyncedWheel(date.day - 1) { onDate(DatePickerMath.composeDate(date.year, date.month, it + 1, range)) },
            date.yearMonth.lengthOfMonth, Modifier.weight(1f), cyclic = true,
            itemDescription = { CalendarMath.digits(it + 1, localeTag) },
        ) { HigWheelText(CalendarMath.digits(it + 1, localeTag)) }
        DateField.Year -> HigWheelPicker(
            rememberSyncedWheel(date.year - years.first) { onDate(DatePickerMath.composeDate(years.first + it, date.month, date.day, range)) },
            years.last - years.first + 1, Modifier.weight(1.2f),
            itemDescription = { CalendarMath.digits(years.first + it, localeTag) },
        ) { HigWheelText(CalendarMath.digits(years.first + it, localeTag)) }
    }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.DayColumn(
    date: CivilDate,
    range: ClosedRange<CivilDate>?,
    localeTag: String,
    weight: Float,
    onDate: (CivilDate) -> Unit,
) {
    val window = remember(range) { DatePickerMath.dayWindow(range, date) }
    val (base, count) = window
    val weekdays = remember(localeTag) { PlatformCalendar.weekdayNames(localeTag, NameStyle.Short, standalone = false) }
    fun label(i: Int): String {
        val d = base.plusDays(i)
        return DatePickerMath.dayLabel(d, weekdays[d.dayOfWeek.isoNumber - 1], localeTag)
    }
    val index = (date.toEpochDay() - base.toEpochDay()).toInt().coerceIn(0, count - 1)
    HigWheelPicker(
        rememberSyncedWheel(index) { onDate(CalendarMath.clampDate(base.plusDays(it), range)) },
        count, Modifier.weight(weight), itemDescription = { CalendarMath.describe(base.plusDays(it), localeTag) },
    ) { HigWheelText(label(it)) }
}

@Composable
private fun androidx.compose.foundation.layout.RowScope.TimeColumns(
    time: CivilTime,
    minuteInterval: Int,
    use24Hour: Boolean,
    localeTag: String,
    hourWeight: Float,
    minuteWeight: Float,
    ampmWeight: Float,
    onTime: (CivilTime) -> Unit,
) {
    val pm = DatePickerMath.isPm(time.hour)
    val hourIndex = if (use24Hour) time.hour else DatePickerMath.hour12(time.hour) - 1
    val hourCount = if (use24Hour) 24 else 12
    fun hourFrom(i: Int) = if (use24Hour) i else DatePickerMath.hour24(i + 1, pm)
    HigWheelPicker(
        rememberSyncedWheel(hourIndex) { onTime(CivilTime(hourFrom(it), time.minute)) },
        hourCount, Modifier.weight(hourWeight), cyclic = true,
        itemDescription = { CalendarMath.digits(if (use24Hour) it else it + 1, localeTag) },
    ) { HigWheelText(CalendarMath.digits(if (use24Hour) it else it + 1, localeTag, if (use24Hour) 2 else 1)) }
    val minuteCount = 60 / minuteInterval
    HigWheelPicker(
        rememberSyncedWheel(time.minute / minuteInterval) { onTime(CivilTime(time.hour, it * minuteInterval)) },
        minuteCount, Modifier.weight(minuteWeight), cyclic = true,
        itemDescription = { CalendarMath.digits(it * minuteInterval, localeTag, 2) },
    ) { HigWheelText(CalendarMath.digits(it * minuteInterval, localeTag, 2)) }
    if (!use24Hour) {
        val (am, pmSymbol) = remember(localeTag) { PlatformCalendar.amPmSymbols(localeTag) }
        HigWheelPicker(
            rememberSyncedWheel(if (pm) 1 else 0) { onTime(CivilTime(DatePickerMath.hour24(DatePickerMath.hour12(time.hour), it == 1), time.minute)) },
            2, Modifier.weight(ampmWeight), itemDescription = { if (it == 0) am else pmSymbol },
        ) { HigWheelText(if (it == 0) am else pmSymbol) }
    }
}
