package io.tedd.cmp.hig.glass.gl

import kotlin.math.cos
import kotlin.math.sin

private const val DegToRad = 0.017453292519943295

/**
 * 합성 텍스처 화소 좌표 (X, Y) 를 소스 층 화소 좌표 q 로 되돌리는 아핀 6값을 [out] 에 채움.
 * q.x = out[0]·X + out[1]·Y + out[2], q.y = out[3]·X + out[4]·Y + out[5].
 * 합성 좌표는 글래스 좌상단에서 [margin] 만큼 바깥이 원점이고, ([gx], [gy]) 는 소스 층 좌표의 글래스 좌상단,
 * ([fx], [fy]) 는 F14 배율과 ([pivotX], [pivotY]) 는 그 피벗(글래스 로컬)이며, 나머지는 소스 층 중심 ([cx], [cy]) 기준 층 변환이다.
 */
internal fun inputMapping(
    out: FloatArray,
    gx: Float,
    gy: Float,
    pivotX: Float,
    pivotY: Float,
    fx: Float,
    fy: Float,
    margin: Float,
    tx: Float,
    ty: Float,
    rotationDegrees: Float,
    layerScaleX: Float,
    layerScaleY: Float,
    cx: Float,
    cy: Float,
) {
    val pbx = gx + pivotX - margin * fx - pivotX * fx
    val pby = gy + pivotY - margin * fy - pivotY * fy
    val rad = rotationDegrees * DegToRad
    val cs = cos(rad).toFloat()
    val sn = sin(rad).toFloat()
    val a00 = cs / layerScaleX
    val a01 = sn / layerScaleX
    val a10 = -sn / layerScaleY
    val a11 = cs / layerScaleY
    val ox = tx + cx
    val oy = ty + cy
    out[0] = a00 * fx
    out[1] = a01 * fy
    out[2] = a00 * pbx + a01 * pby + cx - (a00 * ox + a01 * oy)
    out[3] = a10 * fx
    out[4] = a11 * fy
    out[5] = a10 * pbx + a11 * pby + cy - (a10 * ox + a11 * oy)
}
