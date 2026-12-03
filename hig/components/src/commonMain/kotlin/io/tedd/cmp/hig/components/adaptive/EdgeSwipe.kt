package io.tedd.cmp.hig.components.adaptive

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.PredictiveBackHandler
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.coroutines.cancellation.CancellationException

/**
 * 시작 가장자리 20dp(LTR 왼쪽, RTL 오른쪽)에서 시작한 가로 드래그로 뒤로 가기(iOS interactive pop).
 * [onProgress] 는 0..1, [onEnd] 의 commit 은 [shouldCommitBack]. 가장자리 밖에서 시작한 제스처는 건드리지 않는다.
 */
@Composable
fun Modifier.higEdgeSwipeBack(
    enabled: Boolean,
    onProgress: (Float) -> Unit,
    onEnd: (commit: Boolean) -> Unit,
): Modifier {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val edgePx = with(LocalDensity.current) { EdgeSwipeMetrics.EdgeWidth.dp.toPx() }
    if (!enabled) return this
    return pointerInput(rtl, edgePx) {
        awaitEachGesture {
            val width = size.width.toFloat()
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (!inEdgeZone(down.position.x, width, edgePx, rtl)) return@awaitEachGesture
            val first = awaitHorizontalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
            val tracker = VelocityTracker()
            tracker.addPosition(down.uptimeMillis, down.position)
            tracker.addPosition(first.uptimeMillis, first.position)
            var total = backDragDelta(first.position.x - down.position.x, rtl)
            onProgress(edgeSwipeProgress(total, width))
            val finished = horizontalDrag(first.id) { change ->
                total += backDragDelta(change.positionChange().x, rtl)
                tracker.addPosition(change.uptimeMillis, change.position)
                change.consume()
                onProgress(edgeSwipeProgress(total, width))
            }
            val velocity = backDragDelta(tracker.calculateVelocity().x, rtl)
            onEnd(finished && shouldCommitBack(edgeSwipeProgress(total, width), velocity, width))
        }
    }
}

/**
 * 시스템 뒤로 입력(Android 13+ 예측형 뒤로가기, iOS CMP 가장자리 제스처, 버튼 뒤로)의 진행을 받는 얇은 래퍼. 컴포넌트는 직접 부르지 않고 이것만 쓴다.
 * [onProgress] 0..1, 취소되면 [onCancel], 완료되면 [onBack]. 진행 이벤트가 없는 즉시 뒤로(버튼)는 [onBack] 만 호출된다.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun HigPredictiveBack(enabled: Boolean, onProgress: (Float) -> Unit, onCancel: () -> Unit, onBack: () -> Unit) {
    PredictiveBackHandler(enabled) { events ->
        try {
            events.collect { onProgress(it.progress) }
        } catch (e: CancellationException) {
            onCancel()
            throw e
        }
        onBack()
    }
}
