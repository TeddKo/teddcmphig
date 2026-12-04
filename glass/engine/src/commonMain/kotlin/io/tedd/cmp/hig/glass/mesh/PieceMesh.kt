package io.tedd.cmp.hig.glass.mesh

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntRect
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.math.CornerRadii
import kotlin.math.ceil
import kotlin.math.floor

/**
 * 23~28 `drawBitmapMesh` 입력: 메시별·채널별 격자 정점(글래스 로컬 px, 좌상단 원점).
 * 격자점 q(스냅샷 화소 [cell] 간격, 글래스 원점 기준 전역 격자)마다 정방향 F4_c(p) = q 의 해 p 가 정점 위치.
 * 메시 하나 = 굴절 접힘 방향 가지([Branch]: B1 = 접힘 앞 바깥쪽 역방향, B2 = 안쪽) x 가장 가까운 외접 사각형 변 x 충돌 겹이며,
 * 팔 하나(해 있는 정점 경계 상자)와 자기 위치 배열을 가짐. 같은 변 안에서 한 격자점을 서로 다른 위치로 점유하는 해
 * (얇은 형상의 반대쪽 가장자리 해, 모서리 반경이 작은 형상의 반사 해)는 같은 변의 다음 겹 메시로 갈라져
 * 그 형상만 그리기 호출이 늘어남. API 의 `layer` 는 변 + 4 x 충돌 겹의 메시 슬롯 번호.
 * 계산은 [layout] 에서만 하고 프레임당 연산은 [applyTransform]·[cropAt] 의 산술뿐.
 */
@ExperimentalGlassApi
class PieceMesh {
    companion object {
        internal const val MaxArms = 1

        /**
         * 크기가 변하는 동안 워커 재생성 주기(프레임, 60Hz 기준 0.5초).
         * 시트 크기(390x300dp, 3x, 스냅샷 배율 1/2) 재생성이 호스트 JVM 워밍 뒤 약 0.2초라 기기는 그 이상으로 보고
         * 두 배 넘는 간격을 잡아 진행 중인 재생성이 끝나기 전에 다음 재생성이 쌓이지 않게 함.
         * 그 사이에는 이전 메시를 유지해 굴절이 최대 이 프레임 수만큼 늦게 따라옴.
         */
        const val RegenerationIntervalFrames = 30
    }

    private var lens: Array<LensParams> = emptyArray()
    private var base: Array<FloatArray> = emptyArray()
    private var cur: Array<FloatArray> = emptyArray()
    private var flags: Array<BooleanArray> = emptyArray()
    private var windows: Array<IntRect> = emptyArray()
    private var setArms: Array<List<Arm>> = Array(2 * MaxLayers) { emptyList() }
    private var key: DoubleArray? = null
    private var cellSize = 4
    private var snapScale = 1f
    private var appliedS = 1f
    private var appliedPivot = Offset.Zero

    /** 메시 슬롯 수(가장 큰 슬롯 번호 + 1): 그리는 호출은 슬롯·가지별 팔(1개) x 채널. */
    var layerCount: Int = 0
        private set

    /** 같은 조각 안에서 서로 다른 위치가 한 격자점을 점유한 횟수(분해가 충분하면 0). */
    internal var selfConflicts: Int = 0
        private set

    /** 슬롯·가지별 팔 목록(해 있는 정점 경계 상자, 스냅샷 화소 단위 격자선 정렬 사각형, 없으면 빈 목록). 팔마다 크롭도 따로. */
    fun arms(branch: Branch, layer: Int = 0): List<Arm> = setArms.getOrElse(setIndex(branch, layer)) { emptyList() }

    fun armCount(branch: Branch, layer: Int = 0): Int = arms(branch, layer).size

    /** 채널 수: 분산 끔 1, 켬 4(분산 표본). */
    val channels: Int get() = lens.size

    /** 전체 격자 정점 수 = Σ슬롯·가지·팔 (meshW+1)(meshH+1) × 채널. */
    var vertexCount: Int = 0
        private set

    /** [applyTransform] 가 정점을 실제로 다시 쓴 횟수. */
    var transformApplyCount: Int = 0
        internal set

    var cropOriginX: Int = 0
        private set
    var cropOriginY: Int = 0
        private set

    /** 크롭 원점 소수부 보정: 이 값만큼 `canvas.translate` 한 뒤 정점을 그림(글래스 로컬 px). */
    var cropShiftX: Float = 0f
        private set
    var cropShiftY: Float = 0f
        private set

    fun meshW(arm: Int, branch: Branch, layer: Int = 0): Int = arms(branch, layer)[arm].rect.width / cellSize

    fun meshH(arm: Int, branch: Branch, layer: Int = 0): Int = arms(branch, layer)[arm].rect.height / cellSize

    /** 팔 [arm]·가지·채널·슬롯의 현재(변환 적용) 정점 배열, 점 (i, j) 는 인덱스 (j·(meshW+1)+i)·2. */
    fun verts(arm: Int, branch: Branch, channel: Int, layer: Int = 0): FloatArray = cur[index(arm, branch, channel, layer)]

    internal fun collapsed(arm: Int, branch: Branch, channel: Int, layer: Int = 0): BooleanArray = flags[index(arm, branch, channel, layer)]

    internal fun lensParams(channel: Int): LensParams = lens[channel]

    /** [applyTransform] 뒤 소스 좌표계 크롭 창(스냅샷 화소, 바깥으로 올림). */
    fun cropWindow(arm: Int, branch: Branch, layer: Int = 0): IntRect = windows[setIndex(branch, layer) * MaxArms + arm]

    private fun setIndex(branch: Branch, layer: Int): Int = layer * 2 + branch.ordinal

    private fun index(arm: Int, branch: Branch, channel: Int, layer: Int): Int =
        (setIndex(branch, layer) * MaxArms + arm) * lens.size + channel

    /**
     * 크기·반경·굴절 키가 같으면 아무것도 하지 않음. 바뀌면 전부 다시 계산(워커 또는 키 변경 때만 호출).
     * [margin] 은 가지 B1 이 깊이 0 등고선 바깥으로 붙을 여백(px).
     */
    fun layout(
        size: Size,
        radii: CornerRadii,
        depth: Float,
        amount: Float,
        bias: Float,
        dispersion: Boolean,
        scale: Float,
        cell: Int,
        margin: Float,
        dispersionGain: Float = 1f,
    ) {
        val k = doubleArrayOf(
            size.width.toDouble(), size.height.toDouble(),
            radii.tl.toDouble(), radii.tr.toDouble(), radii.br.toDouble(), radii.bl.toDouble(),
            depth.toDouble(), amount.toDouble(), bias.toDouble(), if (dispersion) 1.0 else 0.0,
            scale.toDouble(), cell.toDouble(), margin.toDouble(), dispersionGain.toDouble(),
        )
        val prev = key
        if (prev != null && prev.contentEquals(k)) return
        key = k
        cellSize = cell.coerceAtLeast(1)
        snapScale = scale
        setArms = Array(2 * MaxLayers) { emptyList() }
        val valid = size.width > 0f && size.height > 0f && depth > 0f && amount > 0f && scale > 0f && cell > 0
        lens = if (valid) lensParamsFor(size, radii, depth, amount, bias, dispersion, dispersionGain) else emptyArray()
        val n = 2 * MaxLayers * MaxArms * lens.size
        base = Array(n) { FloatArray(0) }
        cur = Array(n) { FloatArray(0) }
        flags = Array(n) { BooleanArray(0) }
        windows = Array(2 * MaxLayers * MaxArms) { IntRect.Zero }
        layerCount = 0
        selfConflicts = 0
        var total = 0
        if (lens.isNotEmpty()) {
            val hx = size.width / 2f
            val hy = size.height / 2f
            val sheets = buildSheets(lens, scale, cellSize, margin)
            selfConflicts = sheets.selfConflicts
            for (set in sheets.sets) {
                val arms = armsOf(set, sheets, cellSize)
                fillArms(set, arms, sheets, cellSize)
                val si = setIndex(set.branch, set.layer)
                setArms[si] = arms
                layerCount = maxOf(layerCount, set.layer + 1)
                for (a in arms.indices) {
                    val rect = arms[a].rect
                    windows[si * MaxArms + a] = rect
                    val mw = rect.width / cellSize
                    val mh = rect.height / cellSize
                    val points = (mw + 1) * (mh + 1)
                    for (c in lens.indices) {
                        val idx = index(a, set.branch, c, set.layer)
                        val v = FloatArray(points * 2)
                        val col = BooleanArray(points)
                        val pv = set.p[c]
                        val kx = rect.left / cellSize - sheets.kx0
                        val ky = rect.top / cellSize - sheets.ky0
                        for (j in 0..mh) for (i in 0..mw) {
                            val u = (ky + j) * sheets.nx + kx + i
                            val o = (j * (mw + 1) + i) * 2
                            v[o] = pv[u * 2] + hx
                            v[o + 1] = pv[u * 2 + 1] + hy
                            col[j * (mw + 1) + i] = !set.valid[c][u]
                        }
                        base[idx] = v
                        cur[idx] = v.copyOf()
                        flags[idx] = col
                        total += points
                    }
                }
            }
        }
        vertexCount = total
        val s = appliedS
        val pivot = appliedPivot
        appliedS = 1f
        if (s != 1f) applyTransform(s, pivot)
    }

    /**
     * 변경 전후 모두 같은 크기일 때만 true. 팔은 균일 격자 비트맵이라 직선 구간을 평행이동만으로 늘일 수 없어
     * 크기가 달라지면 false(호출 쪽이 워커에서 [layout] 재생성하고 완료 전까지 이전 메시 유지).
     */
    @Suppress("UNUSED_PARAMETER")
    fun resize(dw: Float, dh: Float): Boolean = dw == 0f && dh == 0f

    /**
     * 크기가 변하는 중 워커 재생성을 시작할 때인지: 크기가 바뀌었고 직전 재생성 뒤 [RegenerationIntervalFrames] 프레임 이상 지났을 때만 참.
     * 그 사이에는 이전 메시를 그대로 그림.
     */
    fun regenerationDue(sizeChanged: Boolean, framesSinceBuild: Int): Boolean =
        sizeChanged && framesSinceBuild >= RegenerationIntervalFrames

    /**
     * F14 배율 [s14] 를 피벗 [pivot](글래스 로컬 px) 기준으로 정점과 크롭 창에 적용. S·피벗이 그대로면 재적용하지 않음.
     * 소스 좌표 이동(글래스 원점의 소스 위치)은 그리는 쪽이 더함.
     */
    fun applyTransform(s14: Float, pivot: Offset) {
        if (lens.isEmpty()) return
        if (s14 == appliedS && (s14 == 1f || pivot == appliedPivot)) return
        appliedS = s14
        appliedPivot = pivot
        for (idx in cur.indices) {
            val b = base[idx]
            val c = cur[idx]
            var k = 0
            while (k < b.size) {
                c[k] = pivot.x + s14 * (b[k] - pivot.x)
                c[k + 1] = pivot.y + s14 * (b[k + 1] - pivot.y)
                k += 2
            }
        }
        val cx = pivot.x * snapScale
        val cy = pivot.y * snapScale
        windows = Array(2 * MaxLayers * MaxArms) { i ->
            val r = setArms[i / MaxArms].getOrNull(i % MaxArms)?.rect ?: IntRect.Zero
            IntRect(
                floor(cx + s14 * (r.left - cx)).toInt(),
                floor(cy + s14 * (r.top - cy)).toInt(),
                ceil(cx + s14 * (r.right - cx)).toInt(),
                ceil(cy + s14 * (r.bottom - cy)).toInt(),
            )
        }
        transformApplyCount++
    }

    /**
     * 글래스 원점의 소스 층 좌표 [g], 스냅샷 창 원점 [windowOrigin](소스 층 좌표)에서 크롭 정수 원점과 translate 보정을 계산.
     * 배율 1 의 크롭 복사([CropBuffers.cropInto])용이며 보정은 항상 −(소수부)/scale.
     */
    fun cropAt(g: Offset, windowOrigin: Offset) {
        val bx = snapScale * (g.x - windowOrigin.x)
        val by = snapScale * (g.y - windowOrigin.y)
        val fx = floor(bx)
        val fy = floor(by)
        cropOriginX = fx.toInt()
        cropOriginY = fy.toInt()
        cropShiftX = -(bx - fx) / snapScale
        cropShiftY = -(by - fy) / snapScale
    }
}
