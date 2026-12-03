package io.tedd.cmp.hig.components.picker

import io.tedd.cmp.hig.components.foundation.rememberHigAnchor
import io.tedd.cmp.hig.components.foundation.higAnchor
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import io.tedd.cmp.hig.components.foundation.higElevationShadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigOverlay
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.tokens.date.CivilDate
import io.tedd.cmp.hig.tokens.date.PlatformCalendar
import io.tedd.cmp.hig.tokens.date.YearMonth
import io.tedd.cmp.hig.tokens.motion.MotionToken
import io.tedd.cmp.hig.tokens.type.HigTextStyle
import io.tedd.cmp.hig.components.foundation.higDimClickable
import androidx.compose.ui.draw.clip

private const val GraphicalWidthDp = 370f
private const val ChipHeightDp = 36f
private const val PopoverGapDp = 8f
private const val PopoverMarginDp = 16f
private const val PopoverHeightDp = 440f

/**
 * iOS `UIDatePicker`. [style] 는 Wheels(휠), Graphical(달력 + 시간 행), Compact(칩 + 팝오버).
 * [range] 는 날짜 범위, [minuteInterval] 은 60 의 약수. [use24Hour] 가 null 이면 [localeTag] 를 따른다.
 * [today] 를 주면 달력에서 오늘을 강조한다.
 */
@Composable
fun HigDatePicker(
    value: HigDateTime,
    onValueChange: (HigDateTime) -> Unit,
    modifier: Modifier = Modifier,
    components: DatePickerComponents = DatePickerComponents.Date,
    style: DatePickerStyle = DatePickerStyle.Compact,
    range: ClosedRange<CivilDate>? = null,
    minuteInterval: Int = 1,
    use24Hour: Boolean? = null,
    localeTag: String = PlatformCalendar.currentLocaleTag(),
    today: CivilDate? = null,
) {
    val is24 = use24Hour ?: PlatformCalendar.uses24Hour(localeTag)
    val current = remember(value, range, minuteInterval) { DatePickerMath.normalize(value, range, minuteInterval) }
    val latestChange = rememberUpdatedState(onValueChange)
    val latestValue = rememberUpdatedState(value)
    LaunchedEffect(value, current) {
        if (DatePickerMath.shouldNotifyNormalized(latestValue.value, current, range, minuteInterval)) latestChange.value(current)
    }
    when (style) {
        DatePickerStyle.Wheels -> DateWheels(current, onValueChange, components, range, minuteInterval, is24, localeTag, modifier)
        DatePickerStyle.Graphical -> GraphicalDatePicker(current, onValueChange, components, range, minuteInterval, is24, localeTag, today, modifier)
        DatePickerStyle.Compact -> CompactDatePicker(current, onValueChange, components, range, minuteInterval, is24, localeTag, today, modifier)
    }
}

@Composable
private fun GraphicalDatePicker(
    value: HigDateTime,
    onValueChange: (HigDateTime) -> Unit,
    components: DatePickerComponents,
    range: ClosedRange<CivilDate>?,
    minuteInterval: Int,
    use24Hour: Boolean,
    localeTag: String,
    today: CivilDate?,
    modifier: Modifier,
) {
    if (components == DatePickerComponents.HourAndMinute) {
        DateWheels(value, onValueChange, components, range, minuteInterval, use24Hour, localeTag, modifier)
        return
    }
    var month by remember { mutableStateOf(value.date.yearMonth) }
    LaunchedEffect(value.date.yearMonth) { month = value.date.yearMonth }
    Column(modifier.widthIn(max = GraphicalWidthDp.dp)) {
        HigCalendar(
            value.date, { onValueChange(value.copy(date = it)) }, month, { month = it },
            range = range, today = today, localeTag = localeTag,
        )
        if (components == DatePickerComponents.DateAndTime) {
            var timeOpen by remember { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                HigText("Time")
                DateChip(DatePickerMath.formatTime(value.time, use24Hour, localeTag), Modifier) { timeOpen = !timeOpen }
            }
            if (timeOpen) {
                DateWheels(value, onValueChange, DatePickerComponents.HourAndMinute, range, minuteInterval, use24Hour, localeTag)
            }
        }
    }
}

private enum class PopoverKind { None, Date, Time }

@Composable
private fun CompactDatePicker(
    value: HigDateTime,
    onValueChange: (HigDateTime) -> Unit,
    components: DatePickerComponents,
    range: ClosedRange<CivilDate>?,
    minuteInterval: Int,
    use24Hour: Boolean,
    localeTag: String,
    today: CivilDate?,
    modifier: Modifier,
) {
    var requested by remember { mutableStateOf(PopoverKind.None) }
    var shown by remember { mutableStateOf(PopoverKind.None) }
    val anchorState = rememberHigAnchor()
    var origin by remember { mutableStateOf(Offset.Zero) }
    val progress = remember { Animatable(0f) }
    val motion = HigTheme.motion
    LaunchedEffect(requested) {
        if (requested != PopoverKind.None) {
            shown = requested
            progress.animateTo(1f, motion.spec<Float>(MotionToken.PopoverOpen) as AnimationSpec<Float>)
        } else {
            progress.animateTo(0f, motion.spec<Float>(MotionToken.PopoverClose) as AnimationSpec<Float>)
            shown = PopoverKind.None
        }
    }
    Row(modifier.higAnchor(anchorState), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (components != DatePickerComponents.HourAndMinute) {
            DateChip(PlatformCalendar.shortDate(localeTag, value.date.year, value.date.month, value.date.day), Modifier) { requested = PopoverKind.Date }
        }
        if (components != DatePickerComponents.Date) {
            DateChip(DatePickerMath.formatTime(value.time, use24Hour, localeTag), Modifier) { requested = PopoverKind.Time }
        }
    }
    val density = LocalDensity.current
    val window = LocalWindowInfo.current.containerSize
    HigOverlay(visible = shown != PopoverKind.None, onDismissRequest = { requested = PopoverKind.None }, scrim = null) {
        Box(Modifier.fillMaxSize().onGloballyPositioned { origin = it.positionInWindow() })
        val anchor = anchorState.bounds.translate(-origin)
        val marginPx = with(density) { PopoverMarginDp.dp.toPx() }
        val widthPx = minOf(with(density) { GraphicalWidthDp.dp.toPx() }, window.width - 2 * marginPx)
        val heightPx = with(density) { PopoverHeightDp.dp.toPx() }
        val gapPx = with(density) { PopoverGapDp.dp.toPx() }
        val x = anchor.left.coerceIn(marginPx, (window.width - widthPx - marginPx).coerceAtLeast(marginPx))
        val below = anchor.bottom + gapPx
        val y = if (below + heightPx <= window.height) below else (anchor.top - gapPx - heightPx).coerceAtLeast(marginPx)
        val pivotY = if (y >= anchor.bottom) 0f else 1f
        Box(
            Modifier
                .offset { IntOffset(x.toInt(), y.toInt()) }
                .graphicsLayer {
                    val s = 0.9f + 0.1f * progress.value
                    scaleX = s
                    scaleY = s
                    alpha = progress.value.coerceIn(0f, 1f)
                    transformOrigin = TransformOrigin(((anchor.left - x + anchor.width / 2) / widthPx).coerceIn(0f, 1f), pivotY)
                }
                .widthIn(max = with(density) { widthPx.toDp() })
                .higElevationShadow(24.dp, RoundedCornerShape(26.dp), Color.Black.copy(alpha = 0.10f), Color.Black.copy(alpha = 0.18f))
                .background(HigTheme.colors.systemBackground, RoundedCornerShape(26.dp))
                .padding(12.dp),
        ) {
            val close = { requested = PopoverKind.None }
            if (shown == PopoverKind.Time) {
                DateWheels(value, onValueChange, DatePickerComponents.HourAndMinute, range, minuteInterval, use24Hour, localeTag)
            } else {
                GraphicalDatePicker(
                    value,
                    { onValueChange(it); if (components == DatePickerComponents.Date && it.date != value.date) close() },
                    components, range, minuteInterval, use24Hour, localeTag, today, Modifier,
                )
            }
        }
    }
}

@Composable
private fun DateChip(text: String, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .heightIn(min = ChipHeightDp.dp)
            .clip(CircleShape)
            .background(HigTheme.colors.tertiaryFill)
            .clickable(onClickLabel = text) { onClick() }
            .semantics { role = Role.Button }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        HigText(text, style = HigTextStyle.Body, maxLines = 1)
    }
}
