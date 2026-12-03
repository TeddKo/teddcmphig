package io.tedd.cmp.hig.glass.mesh

import androidx.compose.ui.geometry.Offset
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/** 한 가지의 메시 슬롯 수: 가장 가까운 변 4곳 x 같은 변 안 충돌로 갈라진 겹 최대 [MaxGroups]. */
internal const val MaxLayers = 8

private const val MaxGroups = 2
private const val SideCount = 4

/** 같은 격자점을 점유한 두 위치가 이만큼(px) 넘게 다르면 서로 다른 해(충돌)로 봄. */
private const val ConflictDistance = 3f

/** 삼각형 안 판정의 무게중심 좌표 허용 오차. */
private const val InsideTolerance = -1e-5f

/** 정방향 표본 격자를 외접 사각형 바깥으로 이만큼(px) 넓혀 곧은 가장자리에도 외곽선 바깥 삼각형이 있게 함. */
private const val GridPad = 2

/** 해 없는 점이 경계 표본을 찾는 탐색 반경(격자 칸): 맞은편 변의 표본은 제외하고, 그 밖의 표본이 없을 때만 [AnyWindow] 안 맞은편 표본도 허용. */
private const val SnapWindow = 6
private const val AnyWindow = 2

/** 한 조각이 이웃 조각 삼각형을 이만큼(고리 수, 격자 칸이 넓으면 칸 폭 절반) 더 품어 이음선에서 틈 대신 겹침이 생기게 함. */
private const val DilationRings = 2

/** 보간 위치를 뉴턴으로 다듬을 때 허용하는 이동 한계(px). */
private const val RefineLimit = 3f

/** 외곽선 붙임 위치를 여백 [margin] 에 더해 이만큼(px) 더 바깥으로 둬, 모서리 핀치에서 성긴 격자 정점 사이 호 현이 외곽선 안쪽 띠를 못 덮는 일을 막음(바깥은 코너 마스크가 지움). */
private const val OutlineExtra = 2f

/** 안쪽 등고선 붙임 위치를 깊이 D 보다 이만큼 안쪽(px)으로 둬 호 현이 깊이 D 바깥으로 파고들지 않게 함. */
private const val InnerRimInset = 0.8f

/**
 * 한 메시(가지·가장 가까운 변·충돌 겹)의 격자 점 위치 장: 채널별 격자 전체의 화면 위치 p(글래스 중심 기준 px)와 해 존재 여부.
 * [layer] 는 슬롯 = 변 + 4 x 충돌 겹, [minX]~[maxY] 는 해 있는 정점의 격자 경계 상자.
 */
internal class SheetSet(
    val branch: Branch,
    val layer: Int,
    val p: Array<FloatArray>,
    val valid: Array<BooleanArray>,
    val assigned: Array<BooleanArray>,
    val minX: Int,
    val maxX: Int,
    val minY: Int,
    val maxY: Int,
)

/** 격자 범위 [kx0, kx0+nx) x [ky0, ky0+ny) 의 칸 단위 좌표(전역 격자선 번호)와 메시 목록. */
internal class SheetResult(val kx0: Int, val ky0: Int, val nx: Int, val ny: Int, val sets: List<SheetSet>) {
    /** 같은 조각 안에서 서로 다른 화면 위치가 한 격자점을 차지한 횟수(분해가 충분하면 0). */
    var selfConflicts: Int = 0
}

private class FloatList {
    var a = FloatArray(256)
    var n = 0
    fun add(v: Float) {
        if (n == a.size) a = a.copyOf(n * 2)
        a[n++] = v
    }
}

/**
 * 정방향 F4 를 화면 1px 격자로 표본해 삼각형을 굴절 접힘 방향(가지)과 가장 가까운 변으로 조각 내고,
 * 각 삼각형을 소스 격자점(전역 격자, 칸 = [cell] 스냅샷 화소)에 래스터해 점별 역해를 만든 뒤 뉴턴으로 다듬는다(접힘·다중해 안전).
 * 같은 변 안에서 같은 격자점을 다른 위치로 점유하는 연결 성분은 다른 겹으로 분리한다.
 * 해 없는 점은 조각 경계 표본(접힘·이음선·외곽선·안쪽 등고선)의 최근접 위치로 붙이고,
 * 더 깊은 점은 [fillArms] 가 같은 변 쪽 축으로 걸어 이어받는다.
 * 얇은 형상의 반대쪽 가장자리 해와 모서리 반경이 작은 형상의 반사 해는 서로 다른 변 조각이라 서로 다른 메시가 됨.
 */
internal fun buildSheets(lps: Array<LensParams>, scale: Float, cell: Int, margin: Float): SheetResult {
    val lp0 = lps[0]
    val hx = lp0.hx
    val hy = lp0.hy
    val depth = lp0.depth
    val cl = cell / scale
    val dilationRings = max(DilationRings, ceil(cl / 2f).toInt())
    val gw = ceil(2f * hx).toInt() + 1 + 2 * GridPad
    val gh = ceil(2f * hy).toInt() + 1 + 2 * GridPad
    val cw = gw - 1
    val ch = gh - 1
    val dep = FloatArray(gw * gh)
    for (j in 0 until gh) for (i in 0 until gw) dep[j * gw + i] = lp0.depthOf(i - GridPad - hx, j - GridPad - hy)

    val rim = ByteArray(gw * gh)
    val triOf = IntArray(2 * cw * ch) { -1 }
    val icx = (floor(hx + 0.5f).toInt() + GridPad).coerceIn(0, cw)
    val icy = (floor(hy + 0.5f).toInt() + GridPad).coerceIn(0, ch)
    fun mainDiagonal(ci: Int, cj: Int): Boolean = (ci < icx) == (cj < icy)
    fun triVertices(ci: Int, cj: Int, t: Int, out: IntArray) {
        val v00 = cj * gw + ci
        val v10 = v00 + 1
        val v01 = v00 + gw
        val v11 = v01 + 1
        if (mainDiagonal(ci, cj)) {
            out[0] = v00
            out[1] = if (t == 0) v10 else v11
            out[2] = if (t == 0) v11 else v01
        } else {
            out[0] = if (t == 0) v00 else v10
            out[1] = if (t == 0) v10 else v11
            out[2] = v01
        }
    }
    val tv = IntArray(3)
    var n = 0
    for (cj in 0 until ch) for (ci in 0 until cw) for (t in 0 until 2) {
        triVertices(ci, cj, t, tv)
        val cd = (dep[tv[0]] + dep[tv[1]] + dep[tv[2]]) / 3f
        if (cd in 0f..depth) {
            triOf[2 * (cj * cw + ci) + t] = n++
        } else {
            val bit = if (cd < 0f) 1 else 2
            for (e in 0 until 3) rim[tv[e]] = (rim[tv[e]].toInt() or bit).toByte()
        }
    }
    val tri = IntArray(n * 3)
    val quad = ByteArray(n)
    for (cj in 0 until ch) for (ci in 0 until cw) for (t in 0 until 2) {
        val k = triOf[2 * (cj * cw + ci) + t]
        if (k < 0) continue
        triVertices(ci, cj, t, tv)
        var gx = 0f
        var gy = 0f
        for (e in 0 until 3) {
            tri[k * 3 + e] = tv[e]
            gx += (tv[e] % gw - GridPad) / 3f
            gy += (tv[e] / gw - GridPad) / 3f
        }
        val toTop = gy
        val toBottom = 2f * hy - gy
        val toLeft = gx
        val toRight = 2f * hx - gx
        val nearest = min(min(toTop, toBottom), min(toLeft, toRight))
        quad[k] = (if (nearest == toTop) 0 else if (nearest == toBottom) 2 else if (nearest == toLeft) 3 else 1).toByte()
    }

    var maxOff = 0f
    for (lp in lps) maxOff = max(maxOff, lp.amount * (1f + abs(lp.j)))
    val m = ceil((maxOff + 2f) / cl).toInt() + 2
    val wc = ceil(2f * hx / cl).toInt()
    val hc = ceil(2f * hy / cl).toInt()
    val kx0 = -m
    val ky0 = -m
    val nx = wc + 2 * m + 1
    val ny = hc + 2 * m + 1
    val cells = nx * ny
    val channels = lps.size

    val qxs = Array(channels) { FloatArray(gw * gh) }
    val qys = Array(channels) { FloatArray(gw * gh) }
    val signs = Array(channels) { ByteArray(n) }
    val compOf = Array(channels) { IntArray(n) }
    val compSign = ArrayList<IntArray>()
    val compLayer = ArrayList<IntArray>()
    val rasters = ArrayList<Array<FloatArray?>>()
    var selfConflicts = 0
    for (c in 0 until channels) {
        val lp = lps[c]
        val qx = qxs[c]
        val qy = qys[c]
        qx.fill(Float.NaN)
        for (t in 0 until n) for (e in 0 until 3) {
            val v = tri[t * 3 + e]
            if (qx[v].isNaN()) {
                val q = lp.forward(v % gw - GridPad - hx, v / gw - GridPad - hy)
                qx[v] = q.x
                qy[v] = q.y
            }
        }
        val sign = signs[c]
        for (t in 0 until n) {
            val a = tri[t * 3]
            val b = tri[t * 3 + 1]
            val cc = tri[t * 3 + 2]
            val ar = (qx[b] - qx[a]) * (qy[cc] - qy[a]) - (qy[b] - qy[a]) * (qx[cc] - qx[a])
            sign[t] = if (ar < 0f) 0 else 1
        }
        val parent = IntArray(n) { it }
        fun find(x: Int): Int {
            var r = x
            while (parent[r] != r) r = parent[r]
            var y = x
            while (parent[y] != r) {
                val nx2 = parent[y]
                parent[y] = r
                y = nx2
            }
            return r
        }
        fun join(a: Int, b: Int) {
            if (a < 0 || b < 0) return
            if (sign[a] != sign[b] || quad[a] != quad[b]) return
            parent[find(a)] = find(b)
        }
        for (cj in 0 until ch) for (ci in 0 until cw) {
            val t0 = triOf[2 * (cj * cw + ci)]
            val t1 = triOf[2 * (cj * cw + ci) + 1]
            join(t0, t1)
            if (cj > 0) join(t0, triOf[2 * ((cj - 1) * cw + ci) + 1])
            if (ci + 1 < cw) {
                val rightOwner = if (mainDiagonal(ci, cj)) t0 else t1
                val leftOwner = if (mainDiagonal(ci + 1, cj)) triOf[2 * (cj * cw + ci + 1) + 1] else triOf[2 * (cj * cw + ci + 1)]
                join(rightOwner, leftOwner)
            }
        }
        val ids = IntArray(n) { -1 }
        var k = 0
        val size = ArrayList<Int>()
        val csign = ArrayList<Int>()
        val cside = ArrayList<Int>()
        for (t in 0 until n) {
            val r = find(t)
            if (ids[r] < 0) {
                ids[r] = k++
                size.add(0)
                csign.add(sign[t].toInt())
                cside.add(quad[t].toInt())
            }
            compOf[c][t] = ids[r]
            size[ids[r]] = size[ids[r]] + 1
        }
        val rs = arrayOfNulls<FloatArray>(k)
        for (t in 0 until n) {
            val comp = compOf[c][t]
            rasterTriangle(lp, qx, qy, tri, t, gw, hx, hy, depth, cl, kx0, ky0, nx, ny) { u, px, py ->
                val r = rs[comp] ?: FloatArray(cells * 2) { Float.NaN }.also { rs[comp] = it }
                val o = u * 2
                if (r[o].isNaN()) {
                    r[o] = px
                    r[o + 1] = py
                } else if (abs(r[o] - px) > ConflictDistance || abs(r[o + 1] - py) > ConflictDistance) {
                    selfConflicts++
                }
            }
        }
        val layer = IntArray(k) { -1 }
        val order = (0 until k).sortedByDescending { size[it] }
        for (comp in order) {
            var l = 0
            while (l < MaxGroups - 1) {
                var clash = false
                for (other in 0 until k) {
                    if (layer[other] == l && csign[other] == csign[comp] && cside[other] == cside[comp] && conflicts(rs[comp], rs[other], cells)) {
                        clash = true
                        break
                    }
                }
                if (!clash) break
                l++
            }
            layer[comp] = cside[comp] + SideCount * l
        }
        compSign.add(csign.toIntArray())
        compLayer.add(layer)
        rasters.add(rs)
    }

    val cnt = IntArray(gw * gh)
    val seen = BooleanArray(gw * gh)
    val sets = ArrayList<SheetSet>()
    for (sign in 0 until 2) for (layer in 0 until MaxLayers) {
        val ps = Array(channels) { FloatArray(cells * 2) { Float.NaN } }
        val valid = Array(channels) { BooleanArray(cells) }
        val assignedAll = Array(channels) { BooleanArray(cells) }
        var bx0 = Int.MAX_VALUE
        var bx1 = Int.MIN_VALUE
        var by0 = Int.MAX_VALUE
        var by1 = Int.MIN_VALUE
        var any = false
        for (c in 0 until channels) {
            val lp = lps[c]
            val pv = ps[c]
            val inSet = BooleanArray(n) { compSign[c][compOf[c][it]] == sign && compLayer[c][compOf[c][it]] == layer }
            if (inSet.none { it }) continue
            any = true
            repeat(dilationRings) {
                val mark = BooleanArray(gw * gh)
                for (t in 0 until n) if (inSet[t]) for (e in 0 until 3) mark[tri[t * 3 + e]] = true
                for (t in 0 until n) {
                    if (!inSet[t] && signs[c][t].toInt() == sign && (mark[tri[t * 3]] || mark[tri[t * 3 + 1]] || mark[tri[t * 3 + 2]])) inSet[t] = true
                }
            }
            for (t in 0 until n) {
                if (!inSet[t]) continue
                rasterTriangle(lp, qxs[c], qys[c], tri, t, gw, hx, hy, depth, cl, kx0, ky0, nx, ny) { u, px, py ->
                    if (pv[u * 2].isNaN()) {
                        pv[u * 2] = px
                        pv[u * 2 + 1] = py
                        valid[c][u] = true
                    }
                }
            }
            for (u in 0 until cells) {
                if (!valid[c][u]) continue
                val q = Offset((kx0 + u % nx) * cl - hx, (ky0 + u / nx) * cl - hy)
                val start = Offset(pv[u * 2], pv[u * 2 + 1])
                val refined = refine(lp, q, start)
                pv[u * 2] = refined.x
                pv[u * 2 + 1] = refined.y
            }
            cnt.fill(0)
            for (t in 0 until n) if (inSet[t]) for (e in 0 until 3) cnt[tri[t * 3 + e]]++
            val sx = FloatList()
            val sy = FloatList()
            val sqx = FloatList()
            val sqy = FloatList()
            for (t in 0 until n) {
                if (!inSet[t]) continue
                for (e in 0 until 3) {
                    val v = tri[t * 3 + e]
                    if (seen[v]) continue
                    seen[v] = true
                    if (cnt[v] >= slotsOf(v % gw, v / gw, cw, ch)) continue
                    var x = v % gw - GridPad - hx
                    var y = v / gw - GridPad - hy
                    val flag = rim[v].toInt()
                    if (flag == 1 || flag == 2) {
                        val target = if (flag == 1) -(margin + OutlineExtra) else depth - InnerRimInset
                        val nrm = outwardNormal(lp, x, y)
                        val moved = dep[v] - target
                        x += nrm.x * moved
                        y += nrm.y * moved
                    }
                    val q = lp.forward(x, y)
                    sx.add(x)
                    sy.add(y)
                    sqx.add(q.x)
                    sqy.add(q.y)
                                    }
            }
            for (t in 0 until n) for (e in 0 until 3) seen[tri[t * 3 + e]] = false

            val bestSame = FloatArray(cells) { Float.MAX_VALUE }
            val bestAny = FloatArray(cells) { Float.MAX_VALUE }
            val anyX = FloatArray(cells)
            val anyY = FloatArray(cells)
            val assigned = assignedAll[c]
            for (u in 0 until cells) assigned[u] = valid[c][u]
            for (s in 0 until sx.n) {
                val sideS = nearestSide(sx.a[s], sy.a[s], hx, hy)
                val fi = floor((sqx.a[s] + hx) / cl).toInt() - kx0
                val fj = floor((sqy.a[s] + hy) / cl).toInt() - ky0
                for (j in (fj - SnapWindow + 1)..(fj + SnapWindow)) {
                    if (j < 0 || j >= ny) continue
                    val qly = (ky0 + j) * cl - hy
                    for (i in (fi - SnapWindow + 1)..(fi + SnapWindow)) {
                        if (i < 0 || i >= nx) continue
                        val u = j * nx + i
                        if (valid[c][u]) continue
                        val qlx = (kx0 + i) * cl - hx
                        val dx = qlx - sqx.a[s]
                        val dy = qly - sqy.a[s]
                        val d2 = dx * dx + dy * dy
                        if ((nearestSide(qlx, qly, hx, hy) + 2) % 4 != sideS) {
                            if (d2 < bestSame[u]) {
                                bestSame[u] = d2
                                pv[u * 2] = sx.a[s]
                                pv[u * 2 + 1] = sy.a[s]
                                assigned[u] = true
                            }
                        } else if (d2 < bestAny[u] && abs(i - fi) <= AnyWindow && abs(j - fj) <= AnyWindow) {
                            bestAny[u] = d2
                            anyX[u] = sx.a[s]
                            anyY[u] = sy.a[s]
                        }
                    }
                }
            }
            for (u in 0 until cells) {
                if (bestSame[u] == Float.MAX_VALUE && bestAny[u] != Float.MAX_VALUE) {
                    pv[u * 2] = anyX[u]
                    pv[u * 2 + 1] = anyY[u]
                    assigned[u] = true
                }
            }
            for (u in 0 until cells) {
                if (!valid[c][u]) continue
                val i = u % nx + kx0
                val j = u / nx + ky0
                bx0 = min(bx0, i)
                bx1 = max(bx1, i)
                by0 = min(by0, j)
                by1 = max(by1, j)
            }
        }
        if (!any || bx0 == Int.MAX_VALUE) continue
        sets.add(SheetSet(if (sign == 0) Branch.B1 else Branch.B2, layer, ps, valid, assignedAll, bx0, bx1, by0, by1))
    }
    return SheetResult(kx0, ky0, nx, ny, sets).also { it.selfConflicts = selfConflicts }
}

/** 보간으로 얻은 위치를 정방향 F 의 뉴턴 보정으로 다듬음(같은 해 근처 [RefineLimit] px 안에서 오차가 줄 때만). */
private fun refine(lp: LensParams, q: Offset, start: Offset): Offset {
    val refined = newton(lp, q, start, -1f, lp.depth + 1f) ?: return start
    val dx = refined.x - start.x
    val dy = refined.y - start.y
    return if (dx * dx + dy * dy <= RefineLimit * RefineLimit) refined else start
}

private fun nearestSide(x: Float, y: Float, hx: Float, hy: Float): Int {
    val top = y + hy
    val bottom = hy - y
    val left = x + hx
    val right = hx - x
    val m = min(min(top, bottom), min(left, right))
    return if (m == top) 0 else if (m == bottom) 2 else if (m == left) 3 else 1
}

private inline fun rasterTriangle(
    lp: LensParams,
    qx: FloatArray,
    qy: FloatArray,
    tri: IntArray,
    t: Int,
    gw: Int,
    hx: Float,
    hy: Float,
    depth: Float,
    cl: Float,
    kx0: Int,
    ky0: Int,
    nx: Int,
    ny: Int,
    claim: (Int, Float, Float) -> Unit,
) {
    val a = tri[t * 3]
    val b = tri[t * 3 + 1]
    val cc = tri[t * 3 + 2]
    val ax = qx[a]
    val ay = qy[a]
    val bx = qx[b]
    val by = qy[b]
    val cx = qx[cc]
    val cy = qy[cc]
    val ar = (bx - ax) * (cy - ay) - (by - ay) * (cx - ax)
    if (abs(ar) < 1e-12f) return
    val i0 = max(ceil((min(ax, min(bx, cx)) + hx) / cl - 1e-4f).toInt() - kx0, 0)
    val i1 = min(floor((max(ax, max(bx, cx)) + hx) / cl + 1e-4f).toInt() - kx0, nx - 1)
    val j0 = max(ceil((min(ay, min(by, cy)) + hy) / cl - 1e-4f).toInt() - ky0, 0)
    val j1 = min(floor((max(ay, max(by, cy)) + hy) / cl + 1e-4f).toInt() - ky0, ny - 1)
    if (i0 > i1 || j0 > j1) return
    val pax = a % gw - GridPad - hx
    val pay = a / gw - GridPad - hy
    val pbx = b % gw - GridPad - hx
    val pby = b / gw - GridPad - hy
    val pcx = cc % gw - GridPad - hx
    val pcy = cc / gw - GridPad - hy
    for (j in j0..j1) {
        val qly = (ky0 + j) * cl - hy
        for (i in i0..i1) {
            val qlx = (kx0 + i) * cl - hx
            val w1 = ((qlx - ax) * (cy - ay) - (qly - ay) * (cx - ax)) / ar
            val w2 = ((bx - ax) * (qly - ay) - (by - ay) * (qlx - ax)) / ar
            val w0 = 1f - w1 - w2
            if (w0 < InsideTolerance || w1 < InsideTolerance || w2 < InsideTolerance) continue
            val px = w0 * pax + w1 * pbx + w2 * pcx
            val py = w0 * pay + w1 * pby + w2 * pcy
            val dd = lp.depthOf(px, py)
            if (dd < 0f || dd > depth) continue
            claim(j * nx + i, px, py)
        }
    }
}

private fun conflicts(a: FloatArray?, b: FloatArray?, cells: Int): Boolean {
    if (a == null || b == null) return false
    for (u in 0 until cells) {
        if (a[u * 2].isNaN() || b[u * 2].isNaN()) continue
        if (abs(a[u * 2] - b[u * 2]) > ConflictDistance || abs(a[u * 2 + 1] - b[u * 2 + 1]) > ConflictDistance) return true
    }
    return false
}

private fun slotsOf(i: Int, j: Int, cw: Int, ch: Int): Int {
    var s = 0
    if (i < cw && j < ch) s += 2
    if (i >= 1 && j < ch) s += 1
    if (i >= 1 && j >= 1) s += 2
    if (i < cw && j >= 1) s += 1
    return s
}

private const val WalkCells = 64

/** 변 번호(위·오른쪽·아래·왼쪽)별 그 변 쪽 격자 걸음 방향. */
private val SideDx = intArrayOf(0, 1, 0, -1)
private val SideDy = intArrayOf(-1, 0, 1, 0)

/**
 * 해 있음·경계 붙임 모두 아닌 메시 안 깊은 점을 그 메시가 맡은 변 쪽 격자 축으로 걸어 처음 만나는 배정 점의 위치로 채움(못 만나면 반대 방향).
 * 같은 열(행)의 점이 같은 쪽으로 이어받아 이웃 점의 위치가 경계를 따라 연속이고,
 * 홀(고리 안쪽)에서 서로 먼 경계 위치를 이웃 점이 갈라 가지는 일이 없음. 그래도 못 채운 점은 너비 우선으로 이웃 위치를 이어받음.
 */
internal fun fillArms(set: SheetSet, arms: List<Arm>, sheets: SheetResult, cell: Int) {
    val nx = sheets.nx
    val ny = sheets.ny
    for (c in set.p.indices) {
        val p = set.p[c]
        val assigned = set.assigned[c]
        val known = assigned.copyOf()
        for (arm in arms) {
            val l = arm.rect.left / cell
            val t = arm.rect.top / cell
            val r = arm.rect.right / cell
            val b = arm.rect.bottom / cell
            for (ky in t..b) for (kx in l..r) {
                val u = (ky - sheets.ky0) * nx + (kx - sheets.kx0)
                if (known[u] || assigned[u]) continue
                val side = set.layer % SideCount
                val dx = SideDx[side]
                val dy = SideDy[side]
                var hit = -1
                for (dir in 0 until 2) {
                    val sgn = if (dir == 0) 1 else -1
                    var i = kx - sheets.kx0
                    var j = ky - sheets.ky0
                    for (s in 1..WalkCells) {
                        i += sgn * dx
                        j += sgn * dy
                        if (i < 0 || j < 0 || i >= nx || j >= ny) break
                        if (known[j * nx + i]) {
                            hit = j * nx + i
                            break
                        }
                    }
                    if (hit >= 0) break
                }
                if (hit >= 0) {
                    p[u * 2] = p[hit * 2]
                    p[u * 2 + 1] = p[hit * 2 + 1]
                    assigned[u] = true
                }
            }
        }
        fillRest(p, assigned, nx, ny)
    }
}

private fun fillRest(p: FloatArray, assigned: BooleanArray, nx: Int, ny: Int) {
    val queue = IntArray(assigned.size)
    var head = 0
    var tail = 0
    for (u in assigned.indices) if (assigned[u]) queue[tail++] = u
    if (tail == 0) {
        for (u in assigned.indices) {
            p[u * 2] = 0f
            p[u * 2 + 1] = 0f
        }
        return
    }
    while (head < tail) {
        val u = queue[head++]
        val i = u % nx
        val j = u / nx
        for (dj in -1..1) for (di in -1..1) {
            val ni = i + di
            val nj = j + dj
            if (ni < 0 || nj < 0 || ni >= nx || nj >= ny) continue
            val w = nj * nx + ni
            if (assigned[w]) continue
            assigned[w] = true
            p[w * 2] = p[u * 2]
            p[w * 2 + 1] = p[u * 2 + 1]
            queue[tail++] = w
        }
    }
}
