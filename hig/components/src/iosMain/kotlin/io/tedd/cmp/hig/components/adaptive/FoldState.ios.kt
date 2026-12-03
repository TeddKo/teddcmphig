package io.tedd.cmp.hig.components.adaptive

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity

/**
 * Kotlin/Native 플랫폼 klib 에 `UIHingeInteraction`·`reservedRegions` 가 없어(Xcode 27 SDK 이후 API) 호스트 앱(Swift)이 구현해 주입하는 브리지.
 * 좌표는 Compose 루트 뷰 기준 포인트(left, top, right, bottom), 호스트 앱은 [setHigFoldBridge] 로 등록한다.
 */
interface HigFoldBridge {
    /** [sink] 로 현재 상태를 즉시 한 번 보내고 이후 힌지·지오메트리 변경마다 다시 보낸다. */
    fun attach(sink: HigFoldSink)

    /** [attach] 로 받은 sink 사용을 중단한다. */
    fun detach()
}

interface HigFoldSink {
    /**
     * @param posture `UIHingeStatus` 원시값(0 Unknown, 1 Closed, 2 PartiallyOpen, 3 FullyOpen).
     * @param angle 라디안, 모르면 NaN.
     * @param occlusions occlusion 영역을 left, top, right, bottom 포인트 순으로 이어 붙인 목록.
     * @param divisions division 영역, 형식은 [occlusions] 와 같다.
     */
    fun update(posture: Int, angle: Double, occlusions: List<Double>, divisions: List<Double>)
}

private val installed = mutableStateOf<HigFoldBridge?>(null)

/** 폴더블 브리지 등록(null 이면 해제). 첫 composition 이전에 호출한다. */
fun setHigFoldBridge(bridge: HigFoldBridge?) {
    installed.value = bridge
}

@Composable
actual fun rememberHigFoldState(): HigFoldState {
    val bridge = installed.value ?: return HigFoldState.None
    val scale = LocalDensity.current.density
    var state by remember(bridge) { mutableStateOf(HigFoldState.None) }
    DisposableEffect(bridge, scale) {
        bridge.attach(object : HigFoldSink {
            override fun update(posture: Int, angle: Double, occlusions: List<Double>, divisions: List<Double>) {
                state = foldStateFromBridge(posture, angle, occlusions, divisions, scale)
            }
        })
        onDispose { bridge.detach() }
    }
    return state
}
