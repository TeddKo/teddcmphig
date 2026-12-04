package io.tedd.cmp.hig.glass.mesh

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntRect
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.math.dispersionTapJ
import kotlin.math.min

/** 팔 하나: 스냅샷 화소 단위(글래스 원점 기준) 격자선 정렬 사각형과 고리 두께. */
@ExperimentalGlassApi
data class Arm(val rect: IntRect, val thickness: Int)

internal val DispersionJ: FloatArray = dispersionTapJ()

internal fun lensParamsFor(
    size: Size,
    radii: CornerRadii,
    depth: Float,
    amount: Float,
    bias: Float,
    dispersion: Boolean,
    dispersionGain: Float = 1f,
): Array<LensParams> {
    val hx = size.width / 2f
    val hy = size.height / 2f
    return if (dispersion) Array(DispersionJ.size) { LensParams(hx, hy, radii, depth, amount, bias, DispersionJ[it] * dispersionGain) }
    else arrayOf(LensParams(hx, hy, radii, depth, amount, bias, 0f))
}

/**
 * 한 메시(가지·가장 가까운 변·충돌 겹)의 해 있는 정점 격자 경계 상자(1칸 여유)를 스냅샷 화소 단위 팔 하나로.
 * 조각마다 자기 팔과 자기 위치 배열을 가져 홀(고리 안쪽)과 반대편 가장자리 해가 한 팔에 섞이지 않음.
 * 모든 경계는 글래스 원점 기준 전역 격자선.
 */
internal fun armsOf(set: SheetSet, sheets: SheetResult, cell: Int): List<Arm> {
    val x0 = maxOf(set.minX - 1, sheets.kx0)
    val y0 = maxOf(set.minY - 1, sheets.ky0)
    val x1 = minOf(set.maxX + 1, sheets.kx0 + sheets.nx - 1)
    val y1 = minOf(set.maxY + 1, sheets.ky0 + sheets.ny - 1)
    val rect = IntRect(x0 * cell, y0 * cell, x1 * cell, y1 * cell)
    return listOf(Arm(rect, min(rect.width, rect.height)))
}

/** 한 가지·겹의 팔 목록(시험·단독 조회용으로 메시를 한 번 계산). 퇴화 크기·깊이·세기 0 이하는 빈 목록. */
@ExperimentalGlassApi
fun armLayout(
    size: Size,
    radii: CornerRadii,
    depth: Float,
    amount: Float,
    scale: Float,
    cell: Int,
    bias: Float = 0f,
    dispersion: Boolean = false,
    branch: Branch = Branch.B1,
    layer: Int = 0,
): List<Arm> = PieceMesh().also { it.layout(size, radii, depth, amount, bias, dispersion, scale, cell, 0f) }.arms(branch, layer)
