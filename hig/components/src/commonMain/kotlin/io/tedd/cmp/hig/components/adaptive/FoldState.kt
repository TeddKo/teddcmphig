package io.tedd.cmp.hig.components.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect

/** 폴더블 기기의 접힘 자세. 레이아웃 분기에는 쓰지 않고(영역으로 판단) 효과·제스처 용도다. */
enum class HigPosture { Flat, HalfOpened, Closed, Unknown }

/**
 * 폴더블 힌지 상태. [occlusions] 는 콘텐츠를 가리는 영역, [divisions] 는 콘텐츠가 둘로 나뉘어야 하는 영역이며 모두 윈도우 좌표(px)다.
 * [angleRadians] 는 iOS 에서만 값이 있고 Android 는 null. 힌지가 없으면 [None].
 */
@Immutable
class HigFoldState(
    val posture: HigPosture,
    val angleRadians: Float? = null,
    val occlusions: List<Rect> = emptyList(),
    val divisions: List<Rect> = emptyList(),
) {
    override fun equals(other: Any?): Boolean =
        other is HigFoldState && posture == other.posture && angleRadians == other.angleRadians &&
            occlusions == other.occlusions && divisions == other.divisions

    override fun hashCode(): Int = ((posture.hashCode() * 31 + angleRadians.hashCode()) * 31 + occlusions.hashCode()) * 31 + divisions.hashCode()

    override fun toString(): String = "HigFoldState($posture, angle=$angleRadians, occlusions=$occlusions, divisions=$divisions)"

    companion object {
        val None = HigFoldState(HigPosture.Unknown)
    }
}

/** [io.tedd.cmp.hig.components.foundation.HigTheme] 가 공급한다. 플랫폼 값 또는 [ProvideHigFoldOverride] 값. */
val LocalHigFold = staticCompositionLocalOf { HigFoldState.None }

internal val LocalHigFoldOverride = staticCompositionLocalOf<HigFoldState?> { null }

/** 하위 [io.tedd.cmp.hig.components.foundation.HigTheme] 의 폴더블 상태를 [state] 로 덮는다(테스트·카탈로그 시뮬레이션용). null 이면 플랫폼 값. */
@Composable
fun ProvideHigFoldOverride(state: HigFoldState?, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalHigFoldOverride provides state, content = content)
}

/**
 * 플랫폼 폴더블 상태. Android: `androidx.window` FoldingFeature(수명주기 STARTED 동안 수집),
 * iOS: 호스트가 주입한 `HigFoldBridge`(없으면 [HigFoldState.None]), 그 외 [HigFoldState.None].
 */
@Composable
expect fun rememberHigFoldState(): HigFoldState
