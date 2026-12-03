package io.tedd.cmp.hig.components.foundation

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/** [measured] 는 오프셋이 의미를 갖는 시점(LazyList 첫 측정 이후) 여부. false 인 동안의 오프셋은 불연속 점프를 품는다. */
internal class ScrollSource(
    val offsetPx: () -> Int,
    val canScrollBackward: () -> Boolean,
    val measured: () -> Boolean = { true },
)

/**
 * 스크롤러가 자기 상태를 등록하고, 스캐폴드·바가 읽는 스크롤 에지 상태(큰 제목 접힘, 스크롤 에지 띠 공용).
 * 여러 스크롤러면 처음 등록된 것이 주(primary).
 */
@Stable
class HigScrollReporter {
    private var primary by mutableStateOf<ScrollSource?>(null)

    private var registrations by mutableStateOf(0)

    /** 주 스크롤러가 바뀌거나 첫 측정이 끝날 때마다 늘어나는 값. 탭 전환·복원처럼 오프셋이 스크롤 없이 불연속으로 바뀌는 순간을 가려낸다. */
    val sourceGeneration: Int get() = registrations * 2 + if (primary?.measured?.invoke() == true) 1 else 0

    /** 스크롤러가 없거나 맨 위면 false: 콘텐츠가 위쪽 바 아래로 들어와 있는가. */
    val isScrolledPastTop: Boolean get() = primary?.canScrollBackward?.invoke() ?: false

    /** 콘텐츠가 위로 밀린 양(px). LazyList 는 첫 항목 높이로 근사. 스크롤러가 없으면 0. */
    val offsetPx: Int get() = primary?.offsetPx?.invoke() ?: 0

    internal fun register(source: ScrollSource): () -> Unit {
        if (primary == null) { primary = source; registrations++ }
        return { if (primary === source) { primary = null; registrations++ } }
    }
}

val LocalScrollReporter = staticCompositionLocalOf<HigScrollReporter?> { null }

@Composable
private fun Register(source: ScrollSource) {
    val reporter = LocalScrollReporter.current ?: return
    DisposableEffect(reporter, source) { val unregister = reporter.register(source); onDispose(unregister) }
}

/** 세로 스크롤러([ScrollState])를 [LocalScrollReporter] 에 등록한다. */
@Composable
fun ReportScroll(state: ScrollState) {
    Register(remember(state) { ScrollSource({ state.value }, { state.canScrollBackward }) })
}

@Composable
fun ReportScroll(state: LazyListState) {
    Register(
        remember(state) {
            ScrollSource(
                {
                    val first = state.layoutInfo.visibleItemsInfo.firstOrNull()
                    state.firstVisibleItemScrollOffset + state.firstVisibleItemIndex * (first?.size ?: 0)
                },
                { state.canScrollBackward },
                { state.layoutInfo.visibleItemsInfo.isNotEmpty() },
            )
        },
    )
}
