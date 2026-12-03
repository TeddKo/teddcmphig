package io.tedd.cmp.hig.components.picker

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigIcon
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.icons.SymbolWeight
import io.tedd.cmp.hig.tokens.date.CivilDate
import io.tedd.cmp.hig.tokens.date.NameStyle
import io.tedd.cmp.hig.tokens.date.PlatformCalendar
import io.tedd.cmp.hig.tokens.date.YearMonth
import io.tedd.cmp.hig.tokens.motion.MotionToken
import io.tedd.cmp.hig.tokens.type.HigTextStyle
import kotlin.math.abs
import io.tedd.cmp.hig.components.foundation.higDimClickable

internal object CalendarMetrics {
    const val HeaderHeightDp = 38f
    const val WeekdayHeightDp = 16f
    const val TopInsetDp = 16f
    const val HeaderGapDp = 16f
    const val RowHeightDp = 52.7f
    const val Rows = 6
    const val SelectionDiameterDp = 44f
    const val SwipeThresholdDp = 48f
}

/**
 * iOS `.graphical` 날짜 선택기의 월 달력. [month] 가 표시 월, 이동은 [onMonthChange](버튼·가로 스와이프·월 선택 휠).
 * [range] 밖 날짜는 비활성이고 그 밖 월로는 이동하지 않는다. [today] 가 null 이 아니면 그 날짜를 강조한다.
 * 주 시작 요일·월 제목·숫자 체계는 [localeTag] 를 따른다. 높이는 6행 고정이라 월을 넘겨도 변하지 않는다.
 */
@Composable
fun HigCalendar(
    selected: CivilDate?,
    onSelect: (CivilDate) -> Unit,
    month: YearMonth,
    onMonthChange: (YearMonth) -> Unit,
    modifier: Modifier = Modifier,
    range: ClosedRange<CivilDate>? = null,
    today: CivilDate? = null,
    localeTag: String = PlatformCalendar.currentLocaleTag(),
    todayLabel: String = "Today",
) {
    var picking by remember { mutableStateOf(false) }
    Column(modifier.fillMaxWidth().padding(top = CalendarMetrics.TopInsetDp.dp)) {
        CalendarHeader(month, onMonthChange, range, localeTag, picking) { picking = !picking }
        if (picking) {
            MonthYearWheel(month, onMonthChange, range, localeTag)
        } else {
            Box(Modifier.height(CalendarMetrics.HeaderGapDp.dp))
            WeekdayRow(localeTag)
            CalendarGrid(selected, onSelect, month, onMonthChange, range, today, localeTag, todayLabel)
        }
    }
}

@Composable
private fun pinnedStyle(base: HigTextStyle, sizeDp: Float, emphasized: Boolean = false): TextStyle {
    val density = LocalDensity.current
    val t = if (emphasized) HigTheme.typography.emphasized(base) else HigTheme.typography[base]
    return t.copy(fontSize = with(density) { sizeDp.dp.toSp() }, lineHeight = with(density) { (sizeDp * 1.2f).dp.toSp() })
}

@Composable
private fun CalendarHeader(
    month: YearMonth,
    onMonthChange: (YearMonth) -> Unit,
    range: ClosedRange<CivilDate>?,
    localeTag: String,
    picking: Boolean,
    onTogglePicking: () -> Unit,
) {
    val colors = HigTheme.colors
    val title = PlatformCalendar.monthYearTitle(localeTag, month)
    val titleStyle = pinnedStyle(HigTextStyle.Body, 17f, emphasized = true)
    Row(
        Modifier.fillMaxWidth().height(CalendarMetrics.HeaderHeightDp.dp).padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.higDimClickable(onClickLabel = title, role = null) { onTogglePicking() }.semantics { role = Role.Button },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            androidx.compose.foundation.text.BasicText(title, style = titleStyle.copy(color = colors.label), maxLines = 1)
            HigIcon(
                HigIcons.ChevronForward, null, Modifier.padding(start = 6.dp).size(14.dp).rotate(if (picking) 90f else 0f),
                tint = colors.accent, weight = SymbolWeight.Bold,
            )
        }
        Box(Modifier.weight(1f))
        if (!picking) {
            val back = HigIcons.ChevronBackward
            val forward = HigIcons.ChevronForward
            NavChevron(back, "Previous month", CalendarMath.canMove(month, -1, range)) { onMonthChange(month.plusMonths(-1)) }
            NavChevron(forward, "Next month", CalendarMath.canMove(month, 1, range)) { onMonthChange(month.plusMonths(1)) }
        }
    }
}

@Composable
private fun NavChevron(glyph: io.tedd.cmp.hig.icons.HigGlyph, label: String, enabled: Boolean, onClick: () -> Unit) {
    val colors = HigTheme.colors
    Box(
        Modifier.width(43.dp).height(CalendarMetrics.HeaderHeightDp.dp)
            .then(if (enabled) Modifier.clickable { onClick() } else Modifier)
            .semantics { contentDescription = label; role = Role.Button; if (!enabled) disabled() },
        contentAlignment = Alignment.Center,
    ) {
        HigIcon(glyph, null, Modifier.size(22.dp), tint = if (enabled) colors.accent else colors.quaternaryLabel, weight = SymbolWeight.Bold)
    }
}

@Composable
private fun WeekdayRow(localeTag: String) {
    val names = remember(localeTag) { PlatformCalendar.weekdayNames(localeTag, NameStyle.Short, standalone = true) }
    val order = CalendarMath.weekdayOrder(PlatformCalendar.firstDayOfWeek(localeTag))
    val style = pinnedStyle(HigTextStyle.Footnote, 13f, emphasized = true).copy(
        color = HigTheme.colors.secondaryLabel, textAlign = TextAlign.Center,
    )
    Row(Modifier.fillMaxWidth().height(CalendarMetrics.WeekdayHeightDp.dp).clearAndSetSemantics { }, verticalAlignment = Alignment.CenterVertically) {
        for (d in order) {
            androidx.compose.foundation.text.BasicText(names[d.isoNumber - 1].uppercase(), Modifier.weight(1f), style = style, maxLines = 1)
        }
    }
}

@Composable
private fun CalendarGrid(
    selected: CivilDate?,
    onSelect: (CivilDate) -> Unit,
    month: YearMonth,
    onMonthChange: (YearMonth) -> Unit,
    range: ClosedRange<CivilDate>?,
    today: CivilDate?,
    localeTag: String,
    todayLabel: String,
) {
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val motion = HigTheme.motion
    val threshold = with(density) { CalendarMetrics.SwipeThresholdDp.dp.toPx() }
    val first = PlatformCalendar.firstDayOfWeek(localeTag)
    val dayStyle = pinnedStyle(HigTextStyle.Title3, 20f)
    Box(
        Modifier.fillMaxWidth().height((CalendarMetrics.RowHeightDp * CalendarMetrics.Rows).dp).clipToBounds()
            .pointerInput(month, range, rtl) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = 0f },
                    onDragCancel = { total = 0f },
                    onDragEnd = {
                        if (abs(total) >= threshold) {
                            val delta = if ((total < 0) != rtl) 1 else -1
                            if (CalendarMath.canMove(month, delta, range)) onMonthChange(month.plusMonths(delta))
                        }
                    },
                ) { _, dx -> total += dx }
            },
    ) {
        AnimatedContent(
            targetState = month,
            transitionSpec = {
                val forward = targetState > initialState
                val sign = if (forward != rtl) 1 else -1
                val spec = motion.spec<IntOffset>(MotionToken.PageSnap) as FiniteAnimationSpec<IntOffset>
                ContentTransform(
                    slideInHorizontally(spec) { sign * it },
                    slideOutHorizontally(spec) { -sign * it },
                    sizeTransform = SizeTransform(clip = false),
                )
            },
            label = "month",
        ) { ym ->
            val weeks = remember(ym, first) { CalendarMath.weeks(ym, first) }
            Column(
                Modifier.fillMaxWidth().semantics { collectionInfo = CollectionInfo(weeks.size, 7) },
                verticalArrangement = Arrangement.Top,
            ) {
                weeks.forEachIndexed { r, week ->
                    Row(Modifier.fillMaxWidth().height(CalendarMetrics.RowHeightDp.dp)) {
                        week.forEachIndexed { c, date ->
                            if (date == null) Box(Modifier.weight(1f)) else DayCell(
                                date, r, c, date == selected, date == today, CalendarMath.isEnabled(date, range),
                                dayStyle, localeTag, todayLabel,
                            ) { onSelect(date) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowScope.DayCell(
    date: CivilDate,
    row: Int,
    col: Int,
    isSelected: Boolean,
    isToday: Boolean,
    enabled: Boolean,
    style: TextStyle,
    localeTag: String,
    todayLabel: String,
    onClick: () -> Unit,
) {
    val colors = HigTheme.colors
    val haptics = HigTheme.haptics
    val description = CalendarMath.describe(date, localeTag) + if (isToday) ", $todayLabel" else ""
    val textColor = when {
        !enabled -> colors.quaternaryLabel
        isSelected || isToday -> colors.accent
        else -> colors.label
    }
    Box(
        Modifier.weight(1f).fillMaxWidth().height(CalendarMetrics.RowHeightDp.dp)
            .then(if (enabled) Modifier.clickable(indication = null, interactionSource = null) { haptics.selection(); onClick() } else Modifier)
            .semantics {
                contentDescription = description
                role = Role.Button
                this.selected = isSelected
                collectionItemInfo = CollectionItemInfo(row, 1, col, 1)
                if (!enabled) disabled()
            },
        contentAlignment = Alignment.Center,
    ) {
        if (isSelected) Box(Modifier.size(CalendarMetrics.SelectionDiameterDp.dp).background(colors.accent.copy(alpha = 0.16f), CircleShape))
        androidx.compose.foundation.text.BasicText(
            CalendarMath.digits(date.day, localeTag),
            style = style.copy(color = textColor, fontWeight = if (isSelected) FontWeight.SemiBold else style.fontWeight, textAlign = TextAlign.Center),
            maxLines = 1,
        )
    }
}

@Composable
private fun MonthYearWheel(month: YearMonth, onMonthChange: (YearMonth) -> Unit, range: ClosedRange<CivilDate>?, localeTag: String) {
    val months = PlatformCalendar.monthNames(localeTag, NameStyle.Wide, standalone = true)
    val years = DatePickerMath.yearBounds(range, remember { month.year })
    fun emit(y: Int, m: Int) = onMonthChange(CalendarMath.clampMonth(YearMonth(y, m), range))
    HigWheelPickerRow(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        HigWheelPicker(
            rememberSyncedWheel(month.month - 1) { emit(month.year, it + 1) }, 12, Modifier.weight(1.5f), cyclic = true,
            itemDescription = { months[it] },
        ) { HigWheelText(months[it]) }
        HigWheelPicker(
            rememberSyncedWheel(month.year - years.first) { emit(years.first + it, month.month) },
            years.last - years.first + 1, Modifier.weight(1f), itemDescription = { CalendarMath.digits(years.first + it, localeTag) },
        ) { HigWheelText(CalendarMath.digits(years.first + it, localeTag)) }
    }
}
