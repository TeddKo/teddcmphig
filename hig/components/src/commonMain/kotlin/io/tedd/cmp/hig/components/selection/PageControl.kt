package io.tedd.cmp.hig.components.selection

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigMinTouchTarget
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.tokens.motion.MotionToken
import kotlinx.coroutines.launch

/** 페이지 컨트롤 배경(UIPageControl.BackgroundStyle). Automatic 은 조작 중에만 캡슐, Prominent 는 항상, Minimal 은 없음(스크럽도 없음). */
enum class PageControlBackground { Automatic, Prominent, Minimal }

private val DotSize = 7.667.dp
private val DotPitch = 17.667.dp
private val EdgePadding = 10.dp
private val ControlHeight = 25.667.dp
private const val MaxVisibleDots = 7
private val DotColorEasing = CubicBezierEasing(0f, 0f, 0.58f, 1f)

/**
 * 가로 점 인디케이터(UIPageControl: 점 지름 7.667, 피치 17.667, 좌우 여백 10, 높이 25.667; iOS 기본 색은 흰색 계열이라 흰 배경에서 안 보이므로 기본은 label 계열). 점이 7개를 넘으면 창이 현재 페이지를 따라가고 숨은 쪽 가장자리 점이 작아진다.
 * [onPageChange] 가 null 이면 표시 전용. 탭은 누른 쪽으로 한 칸, 가로 드래그는 연속 이동. 상호작용 가능하면 레이아웃 높이는 터치 영역 44.
 */
@Composable
fun HigPageControl(
    pageCount: Int,
    currentPage: Int,
    onPageChange: ((Int) -> Unit)?,
    modifier: Modifier = Modifier,
    background: PageControlBackground = PageControlBackground.Automatic,
    currentColor: Color = HigTheme.colors.label,
    dotColor: Color = HigTheme.colors.label.copy(alpha = 0.25f),
) {
    if (pageCount <= 0) return
    val colors = HigTheme.colors
    val haptics = HigTheme.haptics
    val reduceMotion = HigTheme.accessibility.reduceMotion
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val current = currentPage.coerceIn(0, pageCount - 1)
    val latestCurrent by rememberUpdatedState(current)
    val onChange by rememberUpdatedState(onPageChange)
    var interacting by remember { mutableStateOf(false) }

    val visible = pageVisibleCount(pageCount, MaxVisibleDots)
    val first = pageWindowStart(pageCount, current, MaxVisibleDots)
    val firstNow by rememberUpdatedState(first)
    val interactive = onPageChange != null
    val scrub = interactive && background != PageControlBackground.Minimal
    val pill = when (background) {
        PageControlBackground.Prominent -> true
        PageControlBackground.Automatic -> interacting
        PageControlBackground.Minimal -> false
    }

    fun move(page: Int) {
        if (page != latestCurrent) { onChange?.invoke(page); haptics.selection() }
    }

    val gesture = if (!interactive) Modifier else Modifier.pointerInput(visible, rtl, scrub) {
        val pitch = DotPitch.toPx()
        fun slotOf(x: Float): Int {
            val fromStart = if (rtl) size.width - x else x
            return pageAtOffset(fromStart, pitch, (size.width - visible * pitch) / 2, visible, 0)
        }
        awaitEachGesture {
            val down = awaitFirstDown()
            interacting = true
            try {
                val drag = if (scrub) awaitHorizontalTouchSlopOrCancellation(down.id) { c, _ -> c.consume() } else null
                if (drag == null) {
                    move(pageAfterTap(slotOf(down.position.x), latestCurrent - firstNow, latestCurrent, pageCount))
                } else {
                    move(firstNow + slotOf(drag.position.x))
                    horizontalDrag(drag.id) { c -> move(firstNow + slotOf(c.position.x)); c.consume() }
                }
            } finally {
                interacting = false
            }
        }
    }

    Box(
        modifier
            .height(if (interactive) HigMinTouchTarget else ControlHeight)
            .then(gesture)
            .semantics {
                contentDescription = "Page control"
                stateDescription = "Page ${current + 1} of $pageCount"
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current.toFloat(), 0f..(pageCount - 1).toFloat(), (pageCount - 2).coerceAtLeast(0),
                )
                if (interactive) setProgress { target ->
                    val page = target.toInt().coerceIn(0, pageCount - 1)
                    if (page != latestCurrent) { onChange?.invoke(page); true } else false
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.height(ControlHeight)
                .then(if (pill) Modifier.background(colors.tertiaryFill, CircleShape) else Modifier)
                .padding(horizontal = EdgePadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (slot in 0 until visible) {
                val page = first + slot
                val target = if (page == current) currentColor else dotColor
                val color by animateColorAsState(
                    target,
                    if (reduceMotion) tween(0) else tween(250, easing = DotColorEasing),
                )
                Box(Modifier.width(DotPitch).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(DotSize * pageDotScale(slot, visible, first, pageCount)).background(color, CircleShape))
                }
            }
        }
    }
}

/** [PagerState] 와 묶은 페이지 컨트롤. 이동은 [higPageSnapSpec] 스프링으로 스냅한다. */
@Composable
fun HigPageControl(
    pagerState: PagerState,
    modifier: Modifier = Modifier,
    background: PageControlBackground = PageControlBackground.Automatic,
    currentColor: Color = HigTheme.colors.label,
) {
    val scope = rememberCoroutineScope()
    val spec = higPageSnapSpec()
    HigPageControl(
        pageCount = pagerState.pageCount,
        currentPage = pagerState.currentPage,
        onPageChange = { page -> scope.launch { pagerState.animateScrollToPage(page, animationSpec = spec) } },
        modifier = modifier,
        background = background,
        currentColor = currentColor,
    )
}

/** 페이저 스냅용 스프링(ω16 ζ0.875, Reduce Motion 이면 즉시). `PagerState.animateScrollToPage(page, animationSpec = ...)` 에 쓴다. */
@Composable
fun higPageSnapSpec(): AnimationSpec<Float> = HigTheme.motion.spec(MotionToken.PageSnap)
