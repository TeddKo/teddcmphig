package io.tedd.cmp.hig.components.status

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigTheme

/** 선형 막대 두께(iOS `UIProgressView`/SwiftUI linear 실측 4pt). */
val HigProgressBarHeight: Dp = 4.dp

/** 값 변경 보간 시간: iOS `setProgress(animated:)` 는 선형 1.0s. */
private const val PROGRESS_ANIMATION_MS = 1000
private const val INDETERMINATE_CYCLE_MS = 1600

/**
 * 선형 진행 막대. [progress] null 이면 미정(짧은 막대가 왕복). 트랙 = `fill`, 채움 = accent.
 * 값 변경은 선형 보간(Reduce Motion 이면 즉시).
 */
@Composable
fun HigProgressBar(
    progress: Float?,
    modifier: Modifier = Modifier,
    trackColor: Color = HigTheme.colors.fill,
    color: Color = HigTheme.colors.accent,
) {
    val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current == LayoutDirection.Rtl
    val base = modifier.fillMaxWidth().height(HigProgressBarHeight)
    if (progress == null) {
        val t = rememberInfiniteTransition().animateFloat(
            0f, 1f, infiniteRepeatable(tween(INDETERMINATE_CYCLE_MS, easing = LinearEasing), RepeatMode.Restart),
        )
        HigProgressBarIndeterminate({ t.value }, base, trackColor, color, rtl)
        return
    }
    val target = clampProgress(progress)
    val value by animateFloatAsState(
        target,
        if (HigTheme.motion.reduceMotion) snap() else tween(PROGRESS_ANIMATION_MS, easing = LinearEasing),
    )
    Canvas(base.semantics { progressBarRangeInfo = ProgressBarRangeInfo(target, 0f..1f) }) {
        drawTrack(trackColor)
        if (value > 0f) drawSegment(color, if (rtl) 1f - value else 0f, if (rtl) 1f else value)
    }
}

/** 시험용: 미정 막대를 진행도 [t] 로 고정해 그림. */
@Composable
internal fun HigProgressBarIndeterminate(t: Float, modifier: Modifier, trackColor: Color, color: Color, rtl: Boolean = false) =
    HigProgressBarIndeterminate({ t }, modifier, trackColor, color, rtl)

@Composable
internal fun HigProgressBarIndeterminate(t: () -> Float, modifier: Modifier, trackColor: Color, color: Color, rtl: Boolean = false) {
    Canvas(modifier.semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate }) {
        drawTrack(trackColor)
        val (s, e) = indeterminateSegment(t())
        drawSegment(color, if (rtl) 1f - e else s, if (rtl) 1f - s else e)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTrack(color: Color) =
    drawRoundRect(color, size = size, cornerRadius = CornerRadius(size.height / 2))

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSegment(color: Color, from: Float, to: Float) =
    drawRoundRect(
        color, Offset(size.width * from, 0f), Size(size.width * (to - from), size.height),
        CornerRadius(size.height / 2),
    )

enum class HigProgressSize(val dp: Dp) { Regular(20.dp), Large(37.dp) }

/**
 * 원형 결정형 진행(링). iOS 26.5 의 `ProgressView(value:).progressViewStyle(.circular)` 는 스피너로 그려지므로
 * 네이티브 대응이 없는 형태이며, 링은 HIG 의 결정형 원형 표현이다. 12시에서 시계 방향(RTL 도 동일).
 */
@Composable
fun HigProgressCircle(
    progress: Float,
    modifier: Modifier = Modifier,
    size: HigProgressSize = HigProgressSize.Regular,
    trackColor: Color = HigTheme.colors.fill,
    color: Color = HigTheme.colors.accent,
) {
    val target = clampProgress(progress)
    val value by animateFloatAsState(
        target,
        if (HigTheme.motion.reduceMotion) snap() else tween(PROGRESS_ANIMATION_MS, easing = LinearEasing),
    )
    Canvas(modifier.size(size.dp).semantics { progressBarRangeInfo = ProgressBarRangeInfo(target, 0f..1f) }) {
        val w = this.size.minDimension * 0.14f
        val stroke = Stroke(w, cap = StrokeCap.Round)
        val inset = w / 2
        val arcSize = Size(this.size.width - w, this.size.height - w)
        drawArc(trackColor, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(w))
        if (value > 0f) drawArc(color, -90f, 360f * value, false, Offset(inset, inset), arcSize, style = stroke)
    }
}
