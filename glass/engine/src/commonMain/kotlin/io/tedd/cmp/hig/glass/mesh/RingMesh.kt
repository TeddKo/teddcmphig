package io.tedd.cmp.hig.glass.mesh

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Matrix
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.math.clampRadii
import io.tedd.cmp.hig.glass.math.dispersionKappa
import io.tedd.cmp.hig.glass.math.dispersionScale
import io.tedd.cmp.hig.glass.math.lensOffset
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

private const val Steps = 12
private const val RowCount = Steps + 2
private const val MaxVertices = 65535
private const val KindA = 0
private const val KindArc = 1
private const val KindB = 2
private const val HalfPi = (PI / 2.0).toFloat()

private fun nonNegative(v: Float): Float = if (v > 0f) v else 0f

private fun sameBits(a: Float, b: Float): Boolean = a.toRawBits() == b.toRawBits()

/**
 * 29~32 용 렌즈 고리 메시(`drawVertices` 입력). 글래스 로컬 좌표(좌상단 원점, px)의 외곽선 띠를
 * 열(외곽선 호길이) x 행(깊이) 격자로 덮고, 정점 texs 는 `LensField` F4(p)(채널별 F5 포함)를 정점에서 직접 계산한 값.
 *
 * 행 깊이: d0 = -margin, d1 = 0(외곽선), 이후 d = D(1 - cos ψ), ψ = (π/2)(k/K)² (외곽선 근처 √ 특이점 보간 오차용 조밀 간격, d = D 에서 끝).
 * 열: 모서리마다 [들어오는 직선 회전 구간, 호, 나가는 직선 회전 구간], 회전 구간은 간격 4px(중심 편향 켬 8px) 이하,
 * 모서리 사이 직선 상수 구간은 양 끝 2열. 정점 인덱스 = 열 * rowCount + 행 이므로 모서리별 정점이 연속 구간.
 * 깊이가 모서리 반경을 넘는 행은 사각 안쪽 등고선, 호 열은 대각선 한 점으로 모임.
 * 배열은 반경 키(요청 반경·여백·간격 모드·채널 수)별 최대 열 수로 사전 할당, 사용량은 vertexCount·indexCount.
 */
@ExperimentalGlassApi
class RingMesh {
    var verts: FloatArray = FloatArray(0)
        private set
    var texs: Array<FloatArray> = emptyArray()
        private set
    var indices: ShortArray = ShortArray(0)
        private set
    var vertexCount: Int = 0
        private set
    var indexCount: Int = 0
        private set
    var columnCount: Int = 0
        private set

    /** 키 변경으로 메시를 다시 만든 횟수. */
    var rebuildCount: Int = 0
        private set

    val rowCount: Int = RowCount
    val rowDepths: FloatArray = FloatArray(RowCount)

    private var valid = false
    private var w = 0f
    private var h = 0f
    private var radii = CornerRadii(0f, 0f, 0f, 0f)
    private var depth = 0f
    private var amount = 0f
    private var bias = 0f
    private var dispersion = false
    private var dispersionGain = 1f
    private var margin = 0f

    private var clamped = CornerRadii(0f, 0f, 0f, 0f)
    private val cornerR = FloatArray(4)
    private val cornerRho = FloatArray(4)
    private val cornerColStart = IntArray(5)
    private val scratchR = FloatArray(4)
    private val scratchRho = FloatArray(4)

    private var capRadii = CornerRadii(-1f, -1f, -1f, -1f)
    private var capMargin = -1f
    private var capWide = false
    private var capChannels = 0

    /**
     * 메시 재계산. 인자가 직전 호출과 같으면 아무것도 하지 않음. 크기 0 이하·비유한·깊이/세기 0 이하는 빈 메시.
     * 반경은 min(w, h)/2 로 자름.
     */
    fun layout(
        size: Size,
        radii: CornerRadii,
        depth: Float,
        amount: Float,
        bias: Float,
        dispersion: Boolean,
        margin: Float,
        dispersionGain: Float = 1f,
    ) {
        if (valid && sameBits(size.width, w) && sameBits(size.height, h) && radii == this.radii &&
            sameBits(depth, this.depth) && sameBits(amount, this.amount) && sameBits(bias, this.bias) &&
            dispersion == this.dispersion && sameBits(margin, this.margin) && sameBits(dispersionGain, this.dispersionGain)
        ) {
            return
        }
        w = size.width
        h = size.height
        this.radii = radii
        this.depth = depth
        this.amount = amount
        this.bias = bias
        this.dispersion = dispersion
        this.dispersionGain = dispersionGain
        this.margin = margin
        valid = true
        rebuildCount++
        build()
    }

    /**
     * 크기 변화 (dw, dh) 를 정점·texs 평행이동만으로 반영. 변경 전후 네 코너 모두 1.5R ≤ min(hx, hy),
     * 반경 불변, 분산 끔, 중심 편향 0 일 때만 true. 아니면 false 이고 상태 불변이라 호출 쪽이 layout 재호출.
     */
    fun resize(dw: Float, dh: Float): Boolean {
        if (!valid || vertexCount == 0 || dispersion || bias != 0f) return false
        val nw = w + dw
        val nh = h + dh
        if (!(nw > 0f && nh > 0f && nw.isFinite() && nh.isFinite())) return false
        val oldHalf = min(w, h) / 2f
        val newHalf = min(nw, nh) / 2f
        val rs = this.radii
        if (!radiusKept(rs.tl, cornerR[0], newHalf) || !radiusKept(rs.tr, cornerR[1], newHalf) ||
            !radiusKept(rs.br, cornerR[2], newHalf) || !radiusKept(rs.bl, cornerR[3], newHalf)
        ) {
            return false
        }
        for (c in 0 until 4) if (1.5f * cornerR[c] > oldHalf || 1.5f * cornerR[c] > newHalf) return false
        val tex = texs[0]
        for (c in 0 until 4) {
            val dx = if (c == 1 || c == 2) dw else 0f
            val dy = if (c == 2 || c == 3) dh else 0f
            if (dx == 0f && dy == 0f) continue
            val from = cornerColStart[c] * RowCount
            val to = cornerColStart[c + 1] * RowCount
            for (i in from until to) {
                verts[2 * i] += dx
                verts[2 * i + 1] += dy
                tex[2 * i] += dx
                tex[2 * i + 1] += dy
            }
        }
        w = nw
        h = nh
        return true
    }

    private fun radiusKept(requested: Float, current: Float, newMax: Float): Boolean =
        sameBits(min(nonNegative(requested), newMax), current)

    private fun cornerColumns(r: Float, rho: Float, sp: Float): Int {
        val ns = if (rho > r) ceil((rho - r) / sp).toInt() else 0
        val arc = max(1, ceil((r + margin) * HalfPi / sp).toInt())
        return 2 * ns + arc + 1
    }

    private fun totalColumns(rs: FloatArray, rhos: FloatArray, sp: Float): Int {
        var t = 0
        for (c in 0 until 4) t += cornerColumns(rs[c], rhos[c], sp)
        return t
    }

    private fun fitSpacing(rs: FloatArray, rhos: FloatArray): Float {
        var sp = if (bias != 0f) 8f else 4f
        while (RowCount * totalColumns(rs, rhos, sp) > MaxVertices) sp *= 1.25f
        return sp
    }

    private fun ensureCapacity() {
        val channels = if (dispersion) DispersionJ.size else 1
        val wide = bias != 0f
        if (radii == capRadii && sameBits(margin, capMargin) && wide == capWide && channels == capChannels) return
        scratchR[0] = nonNegative(radii.tl)
        scratchR[1] = nonNegative(radii.tr)
        scratchR[2] = nonNegative(radii.br)
        scratchR[3] = nonNegative(radii.bl)
        for (c in 0 until 4) scratchRho[c] = 1.5f * scratchR[c]
        val sp = fitSpacing(scratchR, scratchRho)
        allocate(RowCount * totalColumns(scratchR, scratchRho, sp), channels)
        capRadii = radii
        capMargin = margin
        capWide = wide
        capChannels = channels
    }

    private fun allocate(vertices: Int, channels: Int) {
        verts = FloatArray(vertices * 2)
        texs = Array(channels) { FloatArray(vertices * 2) }
        indices = ShortArray(vertices / RowCount * (RowCount - 1) * 6)
    }

    private fun build() {
        vertexCount = 0
        indexCount = 0
        columnCount = 0
        val hx = w / 2f
        val hy = h / 2f
        if (!(w > 0f && h > 0f && w.isFinite() && h.isFinite() && depth > 0f && amount > 0f && margin >= 0f && depth.isFinite() && amount.isFinite())) return
        ensureCapacity()
        val minHalf = min(hx, hy)
        val limit = min(w, h) / 2f
        val tl = min(nonNegative(radii.tl), limit)
        val tr = min(nonNegative(radii.tr), limit)
        val br = min(nonNegative(radii.br), limit)
        val bl = min(nonNegative(radii.bl), limit)
        if (tl != clamped.tl || tr != clamped.tr || br != clamped.br || bl != clamped.bl) clamped = CornerRadii(tl, tr, br, bl)
        cornerR[0] = tl
        cornerR[1] = tr
        cornerR[2] = br
        cornerR[3] = bl
        for (c in 0 until 4) cornerRho[c] = min(1.5f * cornerR[c], minHalf)
        val sp = fitSpacing(cornerR, cornerRho)
        val cols = totalColumns(cornerR, cornerRho, sp)
        val needed = cols * RowCount
        if (needed * 2 > verts.size) allocate(needed, if (dispersion) 3 else 1)
        columnCount = cols
        vertexCount = needed
        rowDepths[0] = -margin
        for (k in 0..Steps) {
            val psi = HalfPi * k * k / (Steps * Steps)
            rowDepths[k + 1] = if (k == Steps) depth else depth * (1f - cos(psi))
        }
        var col = 0
        for (c in 0 until 4) {
            cornerColStart[c] = col
            val r = cornerR[c]
            val rho = cornerRho[c]
            val ns = if (rho > r) ceil((rho - r) / sp).toInt() else 0
            val arc = max(1, ceil((r + margin) * HalfPi / sp).toInt())
            val inKind = if (c == 0 || c == 2) KindA else KindB
            val outKind = if (c == 0 || c == 2) KindB else KindA
            val forward = c == 0 || c == 2
            for (i in ns downTo 1) writeColumn(col++, c, inKind, (rho - r) * i / ns, hx, hy)
            for (i in 0..arc) {
                val phi = HalfPi * (if (forward) i else arc - i) / arc
                writeColumn(col++, c, KindArc, phi, hx, hy)
            }
            for (i in 1..ns) writeColumn(col++, c, outKind, (rho - r) * i / ns, hx, hy)
        }
        cornerColStart[4] = col
        writeTexs(hx, hy)
        writeIndices(cols)
    }

    private fun writeColumn(col: Int, corner: Int, kind: Int, v: Float, hx: Float, hy: Float) {
        val r = cornerR[corner]
        val cv = if (kind == KindArc) cos(v) else 0f
        val sv = if (kind == KindArc) sin(v) else 0f
        for (row in 0 until RowCount) {
            val d = rowDepths[row]
            val lx: Float
            val ly: Float
            when (kind) {
                KindA -> {
                    lx = d
                    ly = max(r + v, d)
                }
                KindB -> {
                    lx = max(r + v, d)
                    ly = d
                }
                else -> if (d <= r) {
                    lx = r - (r - d) * cv
                    ly = r - (r - d) * sv
                } else {
                    lx = d
                    ly = d
                }
            }
            val i = col * RowCount + row
            verts[2 * i] = if (corner == 0 || corner == 3) lx else 2f * hx - lx
            verts[2 * i + 1] = if (corner == 0 || corner == 1) ly else 2f * hy - ly
        }
    }

    private fun writeTexs(hx: Float, hy: Float) {
        val channels = if (dispersion) DispersionJ.size else 1
        for (i in 0 until vertexCount) {
            val vx = verts[2 * i]
            val vy = verts[2 * i + 1]
            val px = vx - hx
            val py = vy - hy
            val o = lensOffset(px, py, hx, hy, clamped, depth, amount, bias)
            if (channels == 1) {
                texs[0][2 * i] = vx + o.x
                texs[0][2 * i + 1] = vy + o.y
            } else {
                val kappa = dispersionKappa(px, py, hx, hy)
                for (ch in 0 until channels) {
                    val k = dispersionScale(kappa, DispersionJ[ch], dispersionGain)
                    texs[ch][2 * i] = vx + o.x * k
                    texs[ch][2 * i + 1] = vy + o.y * k
                }
            }
        }
    }

    private fun writeIndices(cols: Int) {
        var n = 0
        for (col in 0 until cols) {
            val next = if (col + 1 == cols) 0 else col + 1
            for (row in 0 until RowCount - 1) {
                val a = col * RowCount + row
                val b = next * RowCount + row
                indices[n++] = a.toShort()
                indices[n++] = b.toShort()
                indices[n++] = (a + 1).toShort()
                indices[n++] = b.toShort()
                indices[n++] = (b + 1).toShort()
                indices[n++] = (a + 1).toShort()
            }
        }
        indexCount = n
    }
}

/**
 * 비트맵 → 글래스 로컬 셰이더 행렬 L = ScaleAbout(c, 1/S) ∘ Translate(O − G) ∘ Scale(1/s) (SPEC F14).
 * g = 글래스 원점의 소스 층 좌표 G, windowOrigin = 스냅샷 창 원점 O, scale = 스냅샷 배율 s, s14 = 변환 배율 S,
 * pivot = 글래스 로컬 피벗 c. S 가 0 이하·NaN 이면 S = 1. out 을 주면 재사용(프레임당 할당 0).
 * [s14y] 는 세로 변환 배율이며 기본은 [s14] 와 같은 균일 배율, 가로·세로 배율이 다른 층 변환은 두 값을 따로 준다.
 */
@ExperimentalGlassApi
fun shaderMatrix(
    g: Offset,
    windowOrigin: Offset,
    scale: Float,
    s14: Float,
    pivot: Offset,
    out: Matrix = Matrix(),
    s14y: Float = s14,
): Matrix {
    val bigX = if (s14 > 0f) s14 else 1f
    val bigY = if (s14y > 0f) s14y else 1f
    val invX = 1f / bigX
    val invY = 1f / bigY
    val v = out.values
    v.fill(0f)
    v[0] = 1f / (scale * bigX)
    v[5] = 1f / (scale * bigY)
    v[10] = 1f
    v[15] = 1f
    v[12] = pivot.x * (1f - invX) + (windowOrigin.x - g.x) * invX
    v[13] = pivot.y * (1f - invY) + (windowOrigin.y - g.y) * invY
    return out
}
