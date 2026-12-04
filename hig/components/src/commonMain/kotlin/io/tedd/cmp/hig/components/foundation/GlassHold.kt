package io.tedd.cmp.hig.components.foundation

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import io.tedd.cmp.hig.glass.snapshot.GlassWindowHold
import io.tedd.cmp.hig.glass.snapshot.HoldToken
import io.tedd.cmp.hig.tokens.motion.MotionToken
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration
import kotlin.time.TimeSource

/** 탭이 빨라도 렌즈 확대가 정점(실측 0.12-0.13s)까지 진행하도록 놓은 뒤 축소를 미루는 최소 유지 시간. */
private val LensMinHold = 130.milliseconds

/**
 * 누름 한 번이 발급받은 토큰의 보관함. 정착 코루틴은 자기가 꺼낸 토큰만 해제하므로
 * 정착 중 재누름이 들어와도 옛 정착의 해제가 새 누름의 홀드를 풀지 않는다.
 */
internal class TokenBox<T : Any> {
    private var token: T? = null

    /** 새 토큰을 보관하고 아직 풀리지 않은 이전 토큰을 돌려준다(호출 측이 새 토큰을 받은 뒤 해제). */
    fun put(next: T?): T? {
        val previous = token
        token = next
        return previous
    }

    /** 보관한 토큰을 꺼내 비운다. */
    fun take(): T? {
        val taken = token
        token = null
        return taken
    }
}

/** 누름 시작: [hold] 가 없으면 아무것도 하지 않고, 있으면 새 토큰을 받은 뒤 이전 토큰을 해제한다. */
internal fun TokenBox<HoldToken>.press(hold: GlassWindowHold?) {
    if (hold != null) put(hold.press())?.release()
}

/** 컴포지션이 사라질 때 보관 중인 토큰을 해제하는 보관함. */
@Composable
internal fun rememberHoldBox(): TokenBox<HoldToken> {
    val box = remember { TokenBox<HoldToken>() }
    DisposableEffect(box) { onDispose { box.take()?.release() } }
    return box
}

/**
 * 렌즈 진행도(0 = 정지 썸, 1 = 글래스 렌즈). 눌리면 확대, 놓으면 [LensMinHold] 이후 축소하고 [settle](위치 정착 등)이 끝난 뒤
 * 그 코루틴이 꺼낸 홀드 토큰을 `finally` 에서 해제한다. 취소·dispose 에서도 해제된다.
 * [minHold] 는 눌림 시작부터 축소 시작까지의 최소 시간이며, 그 안에 놓으면 확대를 끝까지 진행한 뒤 남은 시간을 유지한다.
 * [growDuringHold] 가 거짓이면 최소 유지 동안 확대를 이어 가지 않고 그 시점 값에서 멈춘 채 기다린다(분할 컨트롤의 기존 타이밍).
 * [rawOut] 이 있으면 되튐 포함 원 스프링 값을 그대로 써 준다(크기 넘침·언더슈트용).
 * 스프링은 그대로 돌고 노출 값만 [lensLatch] 로 목표 방향 단조. 넘침 뒤 되튐이 굴절·그림자 세기를 흔들어 렌즈 안이 깜빡이는 것을 막는 처리.
 */
@Composable
internal fun rememberLensProgress(
    pressed: Boolean,
    hold: GlassWindowHold?,
    rawOut: MutableFloatState? = null,
    minHold: Duration = LensMinHold,
    growDuringHold: Boolean = true,
    settle: suspend () -> Unit = {},
): State<Float> {
    val motion = HigTheme.motion
    val raw = remember { Animatable(0f) }
    val lens = remember { mutableFloatStateOf(0f) }
    val box = rememberHoldBox()
    var pressMark by remember { mutableStateOf<TimeSource.Monotonic.ValueTimeMark?>(null) }
    val currentSettle by rememberUpdatedState(settle)
    LaunchedEffect(pressed) {
        if (pressed) {
            pressMark = TimeSource.Monotonic.markNow()
            box.press(hold)
            raw.animateTo(1f, motion.spec(MotionToken.SliderThumbPress)) { lens.floatValue = lensLatch(lens.floatValue, value, true); rawOut?.floatValue = value }
        } else {
            val token = box.take()
            try {
                if (!motion.reduceMotion) pressMark?.let { mark ->
                    val left = minHold - mark.elapsedNow()
                    if (left > Duration.ZERO) {
                        if (growDuringHold) withTimeoutOrNull(left) {
                            raw.animateTo(1f, motion.spec(MotionToken.SliderThumbPress)) { lens.floatValue = lensLatch(lens.floatValue, value, true); rawOut?.floatValue = value }
                        }
                        delay(minHold - mark.elapsedNow())
                    }
                }
                raw.animateTo(0f, motion.spec(MotionToken.SliderThumbRelease)) { lens.floatValue = lensLatch(lens.floatValue, value, false); rawOut?.floatValue = value }
                currentSettle()
            } finally {
                token?.release()
            }
        }
    }
    return lens
}

/** 스프링 값 [raw] 를 0..1 로 자르고 [rising] 이면 올라가는 쪽, 아니면 내려가는 쪽으로만 [shown] 을 움직인 노출 진행도. */
internal fun lensLatch(shown: Float, raw: Float, rising: Boolean): Float =
    if (rising) maxOf(shown, raw.coerceAtMost(1f)) else minOf(shown, raw.coerceAtLeast(0f))
