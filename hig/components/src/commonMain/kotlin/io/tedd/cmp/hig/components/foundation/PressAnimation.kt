package io.tedd.cmp.hig.components.foundation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue

private val RestPressProgress: State<Float> = object : State<Float> {
    override val value: Float get() = 0f
}

/**
 * 눌림 진행도 [target](0 = 뗌, 1 = 눌림) 을 [spec] 으로 따라가는 값. 처음 눌릴 때까지는 애니메이션 상태를 만들지 않고 0 을 돌려줘
 * 첫 조성 비용(목록·버튼처럼 많이 놓이는 컨트롤)을 줄이고, 처음 눌리면 0 에서 시작해 눌림 연출을 그대로 낸다.
 */
@Composable
internal fun rememberLazyPressProgress(target: Float, spec: AnimationSpec<Float>): State<Float> {
    var started by remember { mutableStateOf(false) }
    if (!started && target != 0f) started = true
    if (!started) return RestPressProgress
    val animatable = remember { Animatable(0f) }
    val currentSpec by rememberUpdatedState(spec)
    LaunchedEffect(target) { animatable.animateTo(target, currentSpec) }
    return animatable.asState()
}
