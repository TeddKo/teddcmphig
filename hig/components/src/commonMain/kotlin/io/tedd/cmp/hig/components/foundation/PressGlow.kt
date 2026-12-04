package io.tedd.cmp.hig.components.foundation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.min

/** 눌림 광 스프링 감쇠비·강성(F16-3). g 와 위치 P 가 같은 값을 쓴다. */
private const val GlowDamping = 0.5f
private const val GlowStiffness = 300f
private const val GlowThreshold = 0.001f

/**
 * 눌림 광(SPEC F16-3) 상태. 진행도 [g] 와 위치 [position] 은 스프링이고, 다운에서 g → 1·위치는 터치점, 업·취소에서 g → 0·위치는 시작점으로 돌아간다.
 */
@Stable
internal class PressGlowState(private val scope: CoroutineScope) {
    private class Springs {
        val progress = Animatable(0f)
        val place = Animatable(Offset.Zero, Offset.VectorConverter)
    }

    private var springs: Springs? = null
    private var origin = Offset.Zero

    /** 스프링 상태를 처음 눌릴 때 만들므로, 만들어진 시점을 그리기가 알아채도록 읽는 쪽이 구독하는 값. */
    private var created by mutableStateOf(false)

    val g: Float get() = if (created) springs?.progress?.value ?: 0f else 0f
    val position: Offset get() = if (created) springs?.place?.value ?: Offset.Zero else Offset.Zero

    private fun ensure(): Springs = springs ?: Springs().also {
        springs = it
        created = true
    }

    fun down(at: Offset) {
        val s = ensure()
        origin = at
        scope.launch { s.place.snapTo(at) }
        scope.launch { s.progress.animateTo(1f, spring(GlowDamping, GlowStiffness, GlowThreshold)) }
    }

    fun move(to: Offset) {
        val s = ensure()
        scope.launch { s.place.snapTo(to) }
    }

    fun up() {
        val s = ensure()
        scope.launch { s.progress.animateTo(0f, spring(GlowDamping, GlowStiffness, GlowThreshold)) }
        scope.launch { s.place.animateTo(origin, spring(GlowDamping, GlowStiffness, Offset.VisibilityThreshold)) }
    }
}

@Composable
internal fun rememberPressGlow(): PressGlowState {
    val scope = rememberCoroutineScope()
    return remember(scope) { PressGlowState(scope) }
}

/** 소비하지 않고 첫 패스에서 눌림·이동·떼기를 [state] 에 전한다. 좌표는 이 한정자 노드의 로컬 좌표. */
internal fun Modifier.trackPressGlow(state: PressGlowState): Modifier = pointerInput(state) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        state.down(down.position)
        try {
            while (true) {
                val change = awaitPointerEvent(PointerEventPass.Initial).changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                state.move(change.position)
            }
        } finally {
            state.up()
        }
    }
}

/** 글래스 눌림 배율: 폭 [widthPx] 가 [growPx] 만큼 늘어나는 균일 배율. [progress] 는 0..1(릴리스 스프링의 언더슈트·오버슈트 허용). */
internal fun glassPressScale(progress: Float, widthPx: Float, growPx: Float): Float =
    if (widthPx <= 0f) 1f else 1f + progress * growPx / widthPx

/** 부드러운 단계 S(x) = x²(3 − 2x). */
internal fun smoothStep(x: Float): Float {
    val t = x.coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/** 눌림 광 원형 세기 I = S((ρ − d)/(0.5ρ)). d ≤ 0.5ρ 에서 1, ρ 이상에서 0. */
internal fun pressGlowIntensity(distance: Float, rho: Float): Float =
    if (rho <= 0f) 0f else smoothStep((rho - distance) / (0.5f * rho))

private const val RectAlpha = 0.08f
private const val RadialAlpha = 0.15f
private const val RadialReach = 1.5f

private val RadialStops = floatArrayOf(0f, 0.5f, 0.625f, 0.75f, 0.875f, 1f)

/**
 * 눌림 광 그리기: 사각형 전체에 흰색 α0.08·g, 이어서 [center](노드 안으로 자름)를 중심으로 반경 1.5·minDim 의 원형 광 흰색 α0.15·g·I 를 Screen 으로 더한다. 가산(Plus)은 밝은 뒷배경에서 포화해 블러된 배경을 지우므로 쓰지 않는다.
 * 글래스 `surface` 의 마지막 항목(자식 내용 아래)에서 호출한다.
 */
internal fun DrawScope.drawPressGlow(g: Float, center: Offset, rectAlpha: Float = RectAlpha) {
    if (g <= 0f) return
    drawRect(GlassWhite.copy(alpha = rectAlpha * g), blendMode = BlendMode.Screen)
    val rho = RadialReach * min(size.width, size.height)
    if (rho <= 0f) return
    val c = Offset(center.x.coerceIn(0f, size.width), center.y.coerceIn(0f, size.height))
    val peak = RadialAlpha * g
    val stops = Array(RadialStops.size) { i ->
        RadialStops[i] to GlassWhite.copy(alpha = peak * pressGlowIntensity(RadialStops[i] * rho, rho))
    }
    drawRect(Brush.radialGradient(colorStops = stops, center = c, radius = rho), blendMode = BlendMode.Screen)
}
