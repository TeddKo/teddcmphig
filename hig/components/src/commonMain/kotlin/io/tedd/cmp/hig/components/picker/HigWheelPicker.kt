package io.tedd.cmp.hig.components.picker

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.MutatePriority
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigContentColor
import io.tedd.cmp.hig.components.foundation.LocalHigHaptics
import io.tedd.cmp.hig.components.foundation.LocalHigTextStyle
import io.tedd.cmp.hig.tokens.type.HigTextStyle
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

/**
 * 휠 한 열의 상태. 위치는 행 단위 실수(정지 시 항상 정수), [selectedIndex] 는 가장 가까운 행.
 * 순환 휠은 위치가 무한히 증가·감소하고 인덱스는 항목 수로 접힌다.
 */
@Stable
class HigWheelState(initialIndex: Int = 0) {
    internal var position by mutableFloatStateOf(initialIndex.toFloat())
    internal var itemCount by mutableIntStateOf(0)
    internal var cyclic by mutableStateOf(false)
    internal var rowPx = 1f

    private val selectedIndexState = derivedStateOf { WheelMath.indexAt(position, itemCount, cyclic) }

    /** 행이 바뀔 때만 읽는 쪽이 무효화된다(프레임 단위 position 변화는 전파하지 않음). */
    val selectedIndex: Int get() = selectedIndexState.value

    internal val scrollable = ScrollableState { deltaPx ->
        val next = WheelMath.clampPosition(position - deltaPx / rowPx, itemCount, cyclic)
        val consumed = (position - next) * rowPx
        position = next
        consumed
    }

    suspend fun scrollToIndex(index: Int) {
        val target = position + deltaRowsTo(index)
        scrollable.scroll(MutatePriority.Default) { scrollBy((position - target) * rowPx); settle() }
    }

    suspend fun animateScrollToIndex(index: Int) {
        val target = position + deltaRowsTo(index)
        scrollable.scroll(MutatePriority.Default) { animateTo(target, 0f) }
    }

    /** 위치를 [target] 행으로 임계 감쇠 스프링 이동. [velocityRows] 는 행/초. 매 프레임 절대 위치로 계산해 경계 클램프에 안전. */
    internal suspend fun ScrollScope.animateTo(target: Float, velocityRows: Float) {
        val start = position
        animate(start, target, velocityRows, spring(dampingRatio = 1f, stiffness = 200f)) { v, _ ->
            val want = WheelMath.clampPosition(v, itemCount, cyclic)
            scrollBy((position - want) * rowPx)
        }
        settle()
    }

    internal fun settle() {
        position = position.roundToInt().toFloat()
    }

    private fun deltaRowsTo(index: Int): Float {
        val from = position.roundToInt()
        return if (cyclic) WheelMath.cyclicDelta(WheelMath.wrap(from, itemCount), index, itemCount).toFloat()
        else index.coerceIn(0, (itemCount - 1).coerceAtLeast(0)) - position
    }
}

/** 플링 감속 도착점을 행에 스냅. 속도 0 으로 손을 떼도 가장 가까운 행으로 정착한다. */
private class WheelFling(private val state: HigWheelState) : FlingBehavior {
    override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
        val velocityRows = -initialVelocity / state.rowPx
        val target = WheelMath.snapTarget(state.position, velocityRows, state.itemCount, state.cyclic)
        with(state) { animateTo(target.toFloat(), velocityRows) }
        return 0f
    }
}

@Composable
fun rememberHigWheelState(initialIndex: Int = 0): HigWheelState = remember { HigWheelState(initialIndex) }

private val LocalInWheelRow = compositionLocalOf { false }

/** 여러 열이 선택 밴드 하나를 공유하는 컨테이너. 열은 `HigWheelPicker(Modifier.weight(1f), ...)`. */
@Composable
fun HigWheelPickerRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxWidth().padding(horizontal = WheelMath.BandInsetDp.dp).height(WheelMath.BandHeightDp.dp)
                .background(HigTheme.colors.quaternaryFill, CircleShape),
        )
        CompositionLocalProvider(LocalInWheelRow provides true) { Row(content = content) }
    }
}

/** 행 중앙 정렬 기본 라벨(21pt Regular). 선택·이웃 색은 휠이 레이어 알파로 처리한다. */
@Composable
fun HigWheelText(text: String, modifier: Modifier = Modifier) {
    HigText(text, modifier, maxLines = 1, textAlign = TextAlign.Center)
}

/**
 * iOS `UIPickerView` 스타일 휠 한 열. [item] 은 행 내용(대개 [HigWheelText]).
 * [visibleRows] 로 높이(행 32pt 기준, 7행 = 216pt)를 정하며 [itemDescription] 은 접근성 낭독값.
 * 단독 사용 시 자체 선택 밴드를 그리고, [HigWheelPickerRow] 안에서는 밴드를 공유한다.
 */
@Composable
fun HigWheelPicker(
    state: HigWheelState,
    itemCount: Int,
    modifier: Modifier = Modifier,
    visibleRows: Int = 7,
    cyclic: Boolean = false,
    itemDescription: (Int) -> String = { (it + 1).toString() },
    item: @Composable BoxScope.(index: Int) -> Unit,
) {
    if (LocalInWheelRow.current) {
        WheelColumn(state, itemCount, modifier, visibleRows, cyclic, itemDescription, item)
    } else {
        HigWheelPickerRow(modifier) {
            WheelColumn(state, itemCount, Modifier.weight(1f), visibleRows, cyclic, itemDescription, item)
        }
    }
}

/** 고정 슬롯 수. 슬롯은 위치 ±Slots/2 를 넘을 때만 반대편(보이지 않는 구간, |d| > 4.3, 슬롯 11 = ±5.5)으로 재배정된다. */
private const val Slots = 11
private const val SelectedAlpha = 0.77f
private const val NeighborAlpha = 0.35f

@Composable
private fun WheelColumn(
    state: HigWheelState,
    itemCount: Int,
    modifier: Modifier,
    visibleRows: Int,
    cyclic: Boolean,
    itemDescription: (Int) -> String,
    item: @Composable BoxScope.(Int) -> Unit,
) {
    val density = LocalDensity.current
    state.itemCount = itemCount
    state.cyclic = cyclic
    state.rowPx = with(density) { WheelMath.RowHeightDp.dp.toPx() }
    val haptics = LocalHigHaptics.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(state, cyclic, itemCount) {
        if (!cyclic && itemCount > 0) state.position = WheelMath.wrap(state.position.roundToInt(), itemCount).toFloat()
    }
    LaunchedEffect(state) {
        snapshotFlow { state.position.roundToInt() }.drop(1).collect { haptics.selection() }
    }
    val textStyle = HigTheme.typography[HigTextStyle.Body]
        .copy(fontSize = with(density) { 21.dp.toSp() }, lineHeight = with(density) { WheelMath.RowHeightDp.dp.toSp() })
    val label = HigTheme.colors.label
    Box(
        modifier
            .height((visibleRows * WheelMath.RowHeightDp - 8).dp)
            .clipToBounds()
            .scrollable(state.scrollable, Orientation.Vertical, flingBehavior = remember(state) { WheelFling(state) }, overscrollEffect = null)
            .semantics {
                val selected = state.selectedIndex
                stateDescription = itemDescription(selected)
                progressBarRangeInfo = ProgressBarRangeInfo(selected.toFloat(), 0f..(itemCount - 1).coerceAtLeast(0).toFloat(), (itemCount - 2).coerceAtLeast(0))
                setProgress { v ->
                    scope.launch { state.animateScrollToIndex(v.roundToInt().coerceIn(0, itemCount - 1)) }
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.fillMaxSize().clearAndSetSemantics {}, contentAlignment = Alignment.Center) {
            for (slot in 0 until Slots) {
                key(slot) { WheelRow(state, slot, cyclic, textStyle, label, item) }
            }
        }
    }
}

/** 슬롯 하나. 배정 행 [raw] 는 슬롯 자신만 읽으므로 스크롤 중 재구성은 재배정되는 슬롯 1개로 한정된다. */
@Composable
private fun WheelRow(
    state: HigWheelState,
    slot: Int,
    cyclic: Boolean,
    textStyle: TextStyle,
    label: Color,
    item: @Composable BoxScope.(Int) -> Unit,
) {
    val raw by remember(state, slot) {
        derivedStateOf { slot + Slots * floor((state.position - slot) / Slots + 0.5f).toInt() }
    }
    val inRange = cyclic || raw in 0 until state.itemCount
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = WheelMath.BandInsetDp.dp)
            .height(WheelMath.RowHeightDp.dp)
            .graphicsLayer {
                val d = raw - state.position
                val p = WheelMath.project(d)
                val sel = (1f - abs(d)).coerceIn(0f, 1f)
                translationY = p.offsetDp * this.density
                scaleY = p.scaleY
                alpha = if (inRange && p.visible) NeighborAlpha + (SelectedAlpha - NeighborAlpha) * sel else 0f
            },
        contentAlignment = Alignment.Center,
    ) {
        if (inRange) {
            val index = if (cyclic) WheelMath.wrap(raw, state.itemCount) else raw
            CompositionLocalProvider(LocalHigContentColor provides label, LocalHigTextStyle provides textStyle) { item(index) }
        }
    }
}
