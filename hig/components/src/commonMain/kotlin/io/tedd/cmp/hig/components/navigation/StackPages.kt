package io.tedd.cmp.hig.components.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import io.tedd.cmp.hig.components.adaptive.EdgeSwipeMetrics
import io.tedd.cmp.hig.components.adaptive.HigPredictiveBack
import io.tedd.cmp.hig.components.adaptive.dimAlpha
import io.tedd.cmp.hig.components.adaptive.higEdgeSwipeBack
import io.tedd.cmp.hig.components.adaptive.underlyingOffset
import io.tedd.cmp.hig.glass.node.rememberGlassWindowHold
import io.tedd.cmp.hig.glass.source.rememberGlassSource
import io.tedd.cmp.hig.components.foundation.GlassSourceBox
import io.tedd.cmp.hig.components.foundation.HigSurface
import io.tedd.cmp.hig.components.foundation.HigTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * push/pop 진행(0 = 위 페이지 정착, 1 = 위 페이지가 화면 밖)과 정착 스프링을 가진 스택 모션. [HigSplitState] 와 [HigNavigationState] 가 공유한다.
 */
internal class StackMotion(private val scope: CoroutineScope) {
    var progress by mutableFloatStateOf(0f)
        private set
    var reduceMotion = false
    private var job: Job? = null

    /** 정착 중인 pop 의 스택 축소. 애니메이션이 끊겨도 잃지 않도록 따로 보관. */
    private var pendingCommit by mutableStateOf<(() -> Unit)?>(null)

    /** pop 이 정착 중이면 true. */
    val popping: Boolean get() = pendingCommit != null

    /**
     * [apply] 로 새 페이지를 얹고 진행 1 에서 0 으로 정착(위 페이지가 시작 가장자리 반대쪽에서 들어옴). 정착 중인 pop 은 먼저 끝낸다.
     * 새 페이지를 처음 조성·그리는 프레임이 끝난 다음 프레임부터 스프링 시계 시작. 첫 프레임 비용만큼 시계가 앞서 슬라이드 앞부분을 건너뛰는 것을 막는 처리.
     */
    fun push(apply: () -> Unit) {
        finishPendingPop()
        apply()
        progress = 1f
        settle(0f, afterFirstFrame = true)
    }

    /** 진행 1 로 정착한 뒤 [commit] 으로 스택을 줄이고 진행을 0 으로 되돌린다. */
    fun pop(commit: () -> Unit) {
        finishPendingPop()
        pendingCommit = commit
        settle(1f) { pendingCommit = null; commit(); progress = 0f }
    }

    /** 정착 중인 pop 위에서 시작된 새 뒤로 입력은 그 pop 을 먼저 확정하고 다음 페이지에 적용. 되감아 앞선 뒤로가기를 잃는 것을 막는 처리. */
    fun dragTo(p: Float) {
        finishPendingPop()
        job?.cancel()
        progress = p
    }

    private fun finishPendingPop() {
        val commit = pendingCommit ?: return
        pendingCommit = null
        job?.cancel()
        commit()
        progress = 0f
    }

    fun dragEnd(commit: Boolean, onCommit: () -> Unit) {
        if (commit) pop(onCommit) else settle(0f)
    }

    private fun settle(target: Float, afterFirstFrame: Boolean = false, after: () -> Unit = {}) {
        job?.cancel()
        job = scope.launch {
            if (afterFirstFrame && !reduceMotion) withFrameNanos {}
            if (reduceMotion) progress = target
            else Animatable(progress).animateTo(
                target, spring(EdgeSwipeMetrics.SettleDamping, EdgeSwipeMetrics.SettleStiffness, visibilityThreshold = 0.0005f),
            ) { progress = value }
            after()
        }
    }
}

/**
 * [ids] 중 [topId] 와 [underId] 만 조성해 iOS UINavigationController 팝 모션으로 그린다: 위 페이지는 손가락(진행)을 따라 0..W,
 * 아래 페이지는 시차 -0.3W·(1-진행) 와 딤. 가장자리 스와이프([higEdgeSwipeBack])와 예측형/시스템 뒤로([HigPredictiveBack])를 모두 [motion] 에 잇는다.
 * 위 페이지가 바뀔 때 포커스를 위 페이지의 포커스 대상으로 옮겨(iOS first responder 해제) 아래 페이지 커서 점멸이 창 재그리기와 글래스 재렌더를 일으키지 않게 한다.
 * 포커스 해제가 아닌 이동인 이유: API 27 이하는 해제 직후 창의 첫 포커스 대상(아래 페이지 텍스트 필드 등)에 포커스를 되돌려 키보드가 뜸.
 * [prefetchId] 는 아직 push 되지 않은 다음 페이지를 화면 밖(진행 1 위치)에 투명하게 미리 조성·측정·그려 두는 대상이다. push 되면 같은 [key] 로 이어져 조성이 그대로 쓰인다.
 * [canPop] 이면 뒤로 입력이 활성이며 완료되면 [onCommit] 으로 스택을 줄인다. 루트로 돌아가는 pop 이 정착 중이면 다음 뒤로 입력은 시스템에 넘긴다. 모든 [ids] 를 [key] 로 감싸 페이지 상태를 유지한다.
 */
@Composable
internal fun <I : Any> StackPages(
    motion: StackMotion,
    ids: List<I>,
    topId: I,
    underId: I?,
    canPop: Boolean,
    onCommit: () -> Unit,
    modifier: Modifier = Modifier,
    prefetchId: I? = null,
    page: @Composable (I) -> Unit,
) {
    val hold = rememberGlassWindowHold()
    val moving by remember(motion, underId) { derivedStateOf { underId != null && motion.progress > 0f } }
    DisposableEffect(hold, moving) {
        val token = if (moving) hold.freeze() else null
        onDispose { token?.release() }
    }
    val sign = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    val backEnabled = canPop && !(motion.popping && ids.size <= 2)
    HigPredictiveBack(backEnabled, onProgress = { motion.dragTo(it) }, onCancel = { motion.dragEnd(false, onCommit) }, onBack = { motion.dragEnd(true, onCommit) })
    Box(modifier.fillMaxSize().higEdgeSwipeBack(backEnabled, onProgress = { motion.dragTo(it) }, onEnd = { motion.dragEnd(it, onCommit) })) {
        val hosted = if (prefetchId != null && prefetchId !in ids) ids + prefetchId else ids
        for (id in hosted) key(id) {
            val isTop = id == topId
            val isUnder = id == underId
            val isPrefetch = id == prefetchId && !isTop && !isUnder
            if (isTop && underId != null) {
                Box(Modifier.fillMaxSize().drawBehind { drawRect(Color.Black, alpha = dimAlpha(motion.progress)) })
            }
            if (isTop || isUnder || isPrefetch) {
                val pageFocus = remember { FocusRequester() }
                if (isTop) LaunchedEffect(Unit) { if (underId != null) pageFocus.requestFocus() }
                Box(
                    Modifier.fillMaxSize().focusRequester(pageFocus).focusProperties { canFocus = !isPrefetch }.focusTarget()
                        .then(if (isPrefetch) Modifier.clearAndSetSemantics {} else Modifier)
                        .graphicsLayer {
                            translationX = when {
                                isPrefetch -> sign * size.width
                                isTop -> if (underId != null) sign * motion.progress * size.width else 0f
                                else -> sign * underlyingOffset(motion.progress, size.width)
                            }
                            alpha = if (isPrefetch) 0f else 1f
                        },
                ) {
                    val pageSource = rememberGlassSource(HigTheme.colors.systemBackground)
                    GlassSourceBox(pageSource, background = HigTheme.colors.systemBackground, modifier = Modifier.fillMaxSize()) {
                        CompositionLocalProvider(LocalHigPrefetching provides isPrefetch) {
                            HigSurface(HigTheme.colors.systemBackground, Modifier.fillMaxSize()) { page(id) }
                        }
                    }
                }
            }
        }
    }
}
