package io.tedd.cmp.hig.components.status

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.tokens.motion.HigDurations
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** 스피너 형상(iOS 26.5 `UIActivityIndicatorView` 실측, dp): 박스, 바깥 반지름, 안쪽 반지름, 스포크 두께. */
enum class HigActivitySize(val box: Dp, internal val outer: Float, internal val inner: Float, internal val thickness: Float) {
    Regular(20.dp, 10f, 3.2f, 2.7f),
    Large(37.dp, 17.5f, 5.5f, 4.7f),
}

/**
 * 8 스포크 활동 표시기. 16 프레임 이산(프레임당 50ms, 0.8s/회전) 시계 방향 회전, 꼬리는 반시계 방향으로 감쇠.
 * 회전은 진행 표시라 Reduce Motion 에서도 유지한다. 기본 색 = systemGray.
 */
@Composable
fun HigActivityIndicator(
    modifier: Modifier = Modifier,
    size: HigActivitySize = HigActivitySize.Regular,
    color: Color = HigTheme.colors.systemGray,
) {
    val t = rememberInfiniteTransition().animateFloat(
        0f, 1f, infiniteRepeatable(tween(HigDurations.ActivityIndicatorRevolution, easing = LinearEasing), RepeatMode.Restart),
    )
    HigActivitySpokes({ activityStep(t.value) }, modifier, size, color)
}

/** 시험용: 프레임 [step] (0..15) 고정. step 0 = 머리가 9시(스포크 6). */
@Composable
internal fun HigActivitySpokes(step: Int, modifier: Modifier, size: HigActivitySize, color: Color) =
    HigActivitySpokes({ step }, modifier, size, color)

/** 프레임을 그리기 단계에서 읽어 매 프레임 리컴포지션 없이 다시 그린다. */
@Composable
internal fun HigActivitySpokes(step: () -> Int, modifier: Modifier, size: HigActivitySize, color: Color) {
    Canvas(modifier.size(size.box).semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate }) {
        val unit = this.size.width / size.box.value
        val c = Offset(size.outer * unit, size.outer * unit)
        rotate(activityStepDegrees(step()), c) {
            for (i in 0 until ACTIVITY_SPOKES) {
                val a = (45.0 * i - 90.0) * PI / 180.0
                val dx = cos(a).toFloat()
                val dy = sin(a).toFloat()
                drawLine(
                    color.copy(alpha = color.alpha * spokeAlpha(i, HEAD_SPOKE)),
                    Offset(c.x + dx * (size.inner + size.thickness / 2) * unit, c.y + dy * (size.inner + size.thickness / 2) * unit),
                    Offset(c.x + dx * (size.outer - size.thickness / 2) * unit, c.y + dy * (size.outer - size.thickness / 2) * unit),
                    strokeWidth = size.thickness * unit, cap = StrokeCap.Round,
                )
            }
        }
    }
}

private const val HEAD_SPOKE = 6
