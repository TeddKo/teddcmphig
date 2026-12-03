package io.tedd.cmp.hig.components.foundation

import androidx.compose.foundation.Indication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * 앱 전체가 공유하는 연속 클릭 차단 게이트. 마지막으로 받아들인 클릭 시각을 단조 시계로 기록하고
 * 그로부터 [interval] 이내의 클릭은 어느 요소에서 왔든 거부한다. 거부된 클릭은 기준 시각을 갱신하지 않는다.
 */
class HigClickGate(private val source: TimeSource = TimeSource.Monotonic) {
    private var last: TimeMark? = null

    fun accept(interval: Duration = DefaultInterval): Boolean {
        val mark = last
        if (mark != null && mark.elapsedNow() < interval) return false
        last = source.markNow()
        return true
    }

    companion object {
        val DefaultInterval: Duration = 300.milliseconds

        /** 모든 [higDebounceClickable] 이 공유하는 앱 전역 게이트. */
        val Shared = HigClickGate()
    }
}

/**
 * 화면 이동·제출·서버 호출·다이얼로그/시트 열기처럼 중복 실행이 문제가 되는 클릭용.
 * 키패드·체크박스·탭 선택처럼 빠른 연속 입력이 필요한 로컬 상태 변경에는 쓰지 않는다.
 */
fun Modifier.higDebounceClickable(
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = null,
    gate: HigClickGate = HigClickGate.Shared,
    onClick: () -> Unit,
): Modifier = clickable(enabled = enabled, onClickLabel = onClickLabel, role = role) { if (gate.accept()) onClick() }

/** 눌림 표시를 직접 그리는 컴포넌트용([indication] 이 null 이면 물결 없음). 차단 정책은 위와 동일. */
fun Modifier.higDebounceClickable(
    interactionSource: MutableInteractionSource?,
    indication: Indication?,
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = null,
    gate: HigClickGate = HigClickGate.Shared,
    onClick: () -> Unit,
): Modifier = clickable(interactionSource, indication, enabled, onClickLabel, role) { if (gate.accept()) onClick() }
