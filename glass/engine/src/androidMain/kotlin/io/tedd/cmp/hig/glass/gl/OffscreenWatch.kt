package io.tedd.cmp.hig.glass.gl

import androidx.compose.ui.unit.IntSize
import io.tedd.cmp.hig.glass.source.GlassSource
import kotlin.math.ceil
import kotlin.math.floor

/** 소스 원점 기준 위치 [rootX], [rootY] 와 변형 [sx], [sy], 피벗으로 놓인 크기 [width]x[height] 글래스가 뷰 영역과 겹치지 않는지. */
internal fun outsideAt(
    rootX: Float, rootY: Float, pivotX: Float, pivotY: Float, sx: Float, sy: Float,
    width: Int, height: Int, viewWidth: Int, viewHeight: Int,
): Boolean = outsideView(
    deviceOrigin(rootX, pivotX, sx), deviceOrigin(rootY, pivotY, sy),
    deviceExtent(rootX, pivotX, sx, width), deviceExtent(rootY, pivotY, sy, height), viewWidth, viewHeight,
)

/** 한 축의 소스 원점 기준 위치 [root], 피벗 [pivot], 배율 [scale] 로 놓인 글래스 왼쪽(위) 끝의 기기 픽셀 좌표(내림). 그리기와 화면 밖 판정이 공유하는 단일 계산. */
internal fun deviceOrigin(root: Float, pivot: Float, scale: Float): Int = floor(root + pivot - scale * pivot).toInt()

/** 한 축의 글래스 크기 [size] 가 차지하는 기기 픽셀 길이([deviceOrigin] 에서 올림한 끝까지). */
internal fun deviceExtent(root: Float, pivot: Float, scale: Float, size: Int): Int =
    ceil(root + pivot - scale * pivot + scale * size).toInt() - deviceOrigin(root, pivot, scale)

/**
 * 화면 밖이라 렌더를 건너뛴 글래스가 화면 안으로 들어오는 순간을 창 그리기 신호만으로 잡는 상태.
 * 층째 움직이는 전환은 소스와의 상대 위치가 안 변해 다시 그리기가 오지 않으므로, 건너뛴 동안 창이 실제로 그릴 때만 위치를 재확인한다.
 * 창이 그리지 않으면 아무 일도 하지 않고, 확인이 다시 그리기를 일으키는 것은 안으로 들어온 단 한 번뿐이라 프레임 루프가 생기지 않는다.
 */
internal class OffscreenWatch {
    var watching = false
        private set
    private var pending = false

    /** 화면 밖이라 렌더를 건너뛰었다. 감시를 시작한다. */
    fun parked() {
        watching = true
    }

    /** 화면 안에서 그렸거나 렌더러가 해제됐다. 감시와 대기 중인 확인을 버린다. */
    fun reset() {
        watching = false
        pending = false
    }

    /** 창이 그렸다. 위치 확인을 예약해야 하면 참이고, 같은 확인이 이미 예약돼 있으면 거짓이다. */
    fun onWindowDraw(): Boolean {
        if (!watching || pending) return false
        pending = true
        return true
    }

    /** 예약한 확인의 결과. 화면 안으로 들어왔을 때만 감시를 끝내고 참을 돌려 다시 그리기를 요청한다. */
    fun check(outside: Boolean): Boolean {
        pending = false
        if (!watching || outside) return false
        watching = false
        return true
    }
}

/**
 * [OffscreenWatch] 를 창 그리기 신호·예약·해제에 배선하는 얇은 어댑터. 핸들러와 뷰 크기, 다시 그리기 요청은 주입받아 JVM 에서 검증한다.
 * 화면 밖 상태 저장, 창 그리기 시 확인 예약, 화면 안 렌더 시 감시 해제, 해제 시 예약 취소를 한곳에 모은다.
 */
internal class OffscreenRecheck(
    private val post: (Runnable) -> Unit,
    private val remove: (Runnable) -> Unit,
    private val viewSize: () -> IntSize?,
    private val glassSize: () -> IntSize,
    private val redraw: () -> Unit,
) {
    private val watch = OffscreenWatch()
    private var source: GlassSource? = null
    private var gx = 0f
    private var gy = 0f
    private var sx = 1f
    private var sy = 1f
    private var pivotX = 0f
    private var pivotY = 0f
    private val check = Runnable {
        val view = viewSize()
        val parked = source
        if (view == null || parked == null) {
            watch.reset()
            return@Runnable
        }
        val glass = glassSize()
        val outside = outsideAt(gx + parked.rootOrigin.x, gy + parked.rootOrigin.y, pivotX, pivotY, sx, sy, glass.width, glass.height, view.width, view.height)
        if (watch.check(outside)) redraw()
    }

    /** 이번 그리기의 화면 밖 여부 [outside] 반영. 밖이면 위치와 변형을 저장하고 감시를 시작하며, 안이면 감시를 버린다. */
    fun observe(outside: Boolean, source: GlassSource, gx: Float, gy: Float, sx: Float, sy: Float, pivotX: Float, pivotY: Float) {
        if (!outside) {
            watch.reset()
            return
        }
        this.source = source
        this.gx = gx
        this.gy = gy
        this.sx = sx
        this.sy = sy
        this.pivotX = pivotX
        this.pivotY = pivotY
        watch.parked()
    }

    /** 창이 그렸다. 감시 중이면 위치 확인을 예약한다. */
    fun onWindowDraw() {
        if (watch.onWindowDraw()) post(check)
    }

    /** 렌더러 해제. 예약된 확인과 저장한 소스를 버린다. */
    fun release() {
        remove(check)
        watch.reset()
        source = null
    }
}
