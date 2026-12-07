package io.tedd.cmp.hig.components.presentation

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.tokens.motion.MotionToken

/** 오버레이는 등록 해제가 즉시이므로(퇴장 애니메이션 불가) 닫힘 스프링이 끝날 때까지 [registered] 를 유지한다. [progress] 0..(오버슈트 허용). */
internal class Presence(val registered: Boolean, private val state: State<Float>) {
    /** 오버레이 내용 컴포지션 안에서 읽으면 그 스코프가 진행도 변화로 다시 구성된다(내용 람다 교체 전파에 의존하지 않는다). */
    val progress: Float get() = state.value
}

@Composable
internal fun rememberPresence(visible: Boolean, open: MotionToken, close: MotionToken): Presence {
    val motion = HigTheme.motion
    val p = remember { Animatable(0f) }
    var registered by remember { mutableStateOf(visible) }
    LaunchedEffect(visible) {
        if (visible) {
            registered = true
            p.animateTo(1f, motion.spec(open))
        } else {
            p.animateTo(0f, motion.spec(close))
            registered = false
        }
    }
    return Presence(registered, p.asState())
}
