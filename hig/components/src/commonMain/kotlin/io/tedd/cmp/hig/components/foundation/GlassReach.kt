package io.tedd.cmp.hig.components.foundation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.layout.onGloballyPositioned

/**
 * 루트 좌표 경계 보관. 위치 콜백은 좌표 객체만 저장하고 경계는 읽을 때 계산하므로 콜백 순서와 무관하게 최신 값이다.
 * 경계는 조상 클립을 적용하지 않은 위치·크기 그대로다. 화면 밖(전환·스크롤 중)에서 클립 경계가 빈 사각형이 되면 엔진 창이 원점까지 늘어나 전체 페이지 스냅샷이 만들어진다.
 */
internal class RootBounds {
    private var coordinates: LayoutCoordinates? = null

    fun set(value: LayoutCoordinates) {
        coordinates = value
    }

    fun get(): Rect? = coordinates?.takeIf { it.isAttached }?.let { Rect(it.positionInRoot(), it.size.toSize()) }
}

internal fun Modifier.trackRootBounds(bounds: RootBounds): Modifier = onGloballyPositioned { bounds.set(it) }

/** 글래스 자기 경계가 곧 이동 범위인 면용 reach. [modifier] 를 글래스 앞에 연결하고 [reach] 를 글래스에 넘긴다. */
internal class OwnReach {
    private val bounds = RootBounds()
    val modifier: Modifier = Modifier.trackRootBounds(bounds)
    val reach: () -> Rect? = { bounds.get() }
}

@Composable
internal fun rememberOwnReach(): OwnReach = remember { OwnReach() }

/** 토글·슬라이더 썸: 트랙 경계를 눌린 썸 절반 크기만큼 사방으로 넓힌 범위(px). */
internal fun thumbReach(track: Rect, pressedWidth: Float, pressedHeight: Float): Rect =
    Rect(track.left - pressedWidth / 2f, track.top - pressedHeight / 2f, track.right + pressedWidth / 2f, track.bottom + pressedHeight / 2f)

/** 분할 컨트롤·탭 칩: 컨트롤·바 경계 그대로. 눌림 배율이 키우는 만큼은 엔진 창이 더한다. */
internal fun chipReach(bar: Rect): Rect = bar

/** 시트: 컨테이너 바닥 정렬로 가장 큰 detent 높이까지 올라오는 드래그 범위(px). */
internal fun sheetReach(container: Rect, maxHeight: Float): Rect =
    Rect(container.left, container.bottom - maxHeight, container.right, container.bottom)
