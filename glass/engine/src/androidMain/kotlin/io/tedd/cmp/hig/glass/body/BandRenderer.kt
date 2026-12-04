package io.tedd.cmp.hig.glass.body

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.drawscope.DrawScope
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.model.RadialField

/** 고리 패스. 분산 끔은 [Whole], 켬은 표본 [Tap0]~[Tap3] 순(표본 가중치 대각 색 행렬). 첫 표본은 덮어쓰기, 나머지는 ADD 합성. */
internal enum class BandChannel(val tap: Int, val add: Boolean) {
    Whole(-1, false),
    Tap0(0, false),
    Tap1(1, true),
    Tap2(2, true),
    Tap3(3, true),
}

/**
 * 렌더러가 부르는 안드로이드 캔버스 연산 시임. `android.graphics` 타입을 노출하지 않아 호스트에서 기록·계수가 가능.
 * 구현은 호출 사이에 셰이더·페인트·비트맵을 재사용해 프레임당 할당이 없어야 함.
 */
internal interface NativeCanvasPort {
    fun begin(scope: DrawScope)

    fun end()

    /** 스냅샷을 [matrix](비트맵 → 글래스 로컬) 로컬 행렬의 셰이더로 (0, 0)~([width], [height]) 사각형에 알파 [alpha] 로 채움. */
    fun drawShaderRect(snap: SourceInput.Snapshot, matrix: Matrix, width: Float, height: Float, alpha: Float)

    /** 정점 [verts]·표본 좌표 [texs]·[indices] 삼각형을 같은 셰이더 행렬 [matrix] 로 [channel] 채널만 그림. */
    fun drawVertices(
        snap: SourceInput.Snapshot,
        matrix: Matrix,
        channel: BandChannel,
        vertexCount: Int,
        verts: FloatArray,
        texs: FloatArray,
        indexCount: Int,
        indices: ShortArray,
    )

    /** 스냅샷 비트맵의 화소를 소프트웨어 배열로 되읽음. 스냅샷 하나당 한 번만 부름. */
    fun readPixels(snap: SourceInput.Snapshot): IntArray

    /** 팔 [arm] 의 현재 크롭 비트맵 슬롯(3중 순환)에 [pixels] 를 쓰고 업로드를 시작. */
    fun writeCrop(arm: Int, pixels: IntArray, width: Int, height: Int)

    /** 팔 [arm] 의 가장 최근 크롭 비트맵으로 격자 메시를 그림. */
    fun drawBitmapMesh(arm: Int, meshW: Int, meshH: Int, verts: FloatArray, channel: BandChannel)

    /** 스냅샷 비트맵의 (x, y, w, h) 사각형 화소를 [out] 앞쪽에 비프리멀티 ARGB 로 되읽음. */
    fun readRegion(snap: SourceInput.Snapshot, x: Int, y: Int, w: Int, h: Int, out: IntArray) {}

    /** 글래스 로컬 (0, 0) 에 [w]x[h] 화소 [pixels] 를 그림. [fresh] 가 거짓이면 직전 화소를 다시 그리기만 함. */
    fun drawLensPixels(pixels: IntArray, w: Int, h: Int, fresh: Boolean) {}

    fun save()

    fun translate(dx: Float, dy: Float)

    fun restore()
}

/** 렌더러가 메시 키를 정하는 데 쓰는 해결된 값(px). 반경 2px·깊이·세기 0.5px 단위로 양자화되어 있음. */
@ExperimentalGlassApi
internal data class BandParams(
    val size: Size,
    val radii: CornerRadii,
    val depth: Float,
    val amount: Float,
    val bias: Float,
    val dispersion: Boolean,
    val dispersionGain: Float = 1f,
    val field: RadialField? = null,
    val fieldGain: Float = 0f,
    val density: Float = 1f,
) {
    fun sameLens(o: BandParams): Boolean =
        radii == o.radii && depth == o.depth && amount == o.amount && bias == o.bias && dispersion == o.dispersion && dispersionGain == o.dispersionGain
}

/** 그리기 호출·재생성 계수기(디버그 훅, 호스트 시험 단언용). */
internal class BandCounters {
    var rects = 0
    var verticesCalls = 0
    var meshCalls = 0
    var meshRebuilds = 0
    var pixelReads = 0
    var cropWrites = 0
    var cropBytes = 0L
}

/**
 * 안쪽 항등 + 렌즈 고리를 스냅샷에서 그리는 R-Snapshot 의 유일한 분기점(V: `drawVertices` 29~32, M: `drawBitmapMesh` 23~28).
 * 둘 다 안쪽은 같은 셰이더 행렬 L 의 `drawRect` 1회이고 프레임마다 바뀌는 것은 L 뿐.
 */
internal interface BandRenderer {
    val counters: BandCounters

    /** 키가 바뀐 값만 반영. 같으면 아무것도 하지 않음. */
    fun update(params: BandParams)

    /**
     * [g] 는 소스 층 좌표의 글래스 좌상단, [s14]·[pivot] 은 F14 배율·글래스 로컬 피벗.
     * [amplitude] 는 렌즈 진폭 비율(0 이면 항등만), [alpha] 는 안쪽 항등 이미지 알파(1 미만이면 고리 생략).
     * [s14y] 는 세로 변환 배율로, 가로·세로 배율이 다른 층 변환을 구분하는 렌더러(CPU 렌즈)만 쓰고 나머지는 [s14] 균일 배율로 근사한다.
     */
    fun draw(port: NativeCanvasPort, snap: SourceInput.Snapshot, g: Offset, s14: Float, pivot: Offset, amplitude: Float, alpha: Float, s14y: Float = s14)
}

internal const val PiSteps = 8

internal fun quantizePi(pi: Float): Int = (pi.coerceIn(0f, 1f) * PiSteps + 0.5f).toInt()

internal const val MeshMargin = 2f

internal val ChannelOrder = arrayOf(BandChannel.Tap0, BandChannel.Tap1, BandChannel.Tap2, BandChannel.Tap3)
