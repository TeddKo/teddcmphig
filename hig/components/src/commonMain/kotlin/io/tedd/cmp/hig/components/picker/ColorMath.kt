package io.tedd.cmp.hig.components.picker

import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * 색 공간 메모: 모든 연산은 Compose 기본 sRGB 에서 한다. iOS UIColorWell/UIColorPickerViewController 는 display-P3 색을
 * 다룰 수 있으나, 본 컴포넌트는 sRGB 로 선택·반환하며 광색역 변환·클리핑은 하지 않는다(결정, 범위 밖).
 */

/** 색상 h 0..1(순환), 채도 s, 명도 b, 불투명도 a. */
internal data class Hsb(val h: Float, val s: Float, val b: Float, val a: Float = 1f)

internal fun Color.toHsb(): Hsb {
    val mx = max(red, max(green, blue))
    val mn = min(red, min(green, blue))
    val d = mx - mn
    val h = when {
        d == 0f -> 0f
        mx == red -> ((green - blue) / d).mod(6f) / 6f
        mx == green -> ((blue - red) / d + 2f) / 6f
        else -> ((red - green) / d + 4f) / 6f
    }
    return Hsb(h, if (mx == 0f) 0f else d / mx, mx, alpha)
}

internal fun Hsb.toColor(): Color = hsbColor(h, s, b, a)

internal fun hsbColor(h: Float, s: Float, b: Float, a: Float = 1f): Color {
    val hh = (h - floor(h)) * 6f
    val ss = s.coerceIn(0f, 1f)
    val bb = b.coerceIn(0f, 1f)
    val i = hh.toInt()
    val f = hh - i
    val p = bb * (1f - ss)
    val q = bb * (1f - ss * f)
    val t = bb * (1f - ss * (1f - f))
    val (r, g, bl) = when (i) {
        0 -> Triple(bb, t, p)
        1 -> Triple(q, bb, p)
        2 -> Triple(p, bb, t)
        3 -> Triple(p, q, bb)
        4 -> Triple(t, p, bb)
        else -> Triple(bb, p, q)
    }
    return Color(r, g, bl, a.coerceIn(0f, 1f))
}

private fun Float.byte(): Int = (this * 255f).roundToInt().coerceIn(0, 255)

/** `#RRGGBB`, [withAlpha] 면 `#RRGGBBAA`. */
internal fun Color.toHex(withAlpha: Boolean = false): String {
    val sb = StringBuilder("#")
    for (v in listOf(red, green, blue) + if (withAlpha) listOf(alpha) else emptyList()) {
        sb.append(v.byte().toString(16).padStart(2, '0').uppercase())
    }
    return sb.toString()
}

/** `#` 선택, 길이 3(RGB)/6(RRGGBB)/8(RRGGBBAA). 잘못된 입력은 null. */
internal fun parseHexColor(text: String): Color? {
    var s = text.trim().removePrefix("#")
    if (s.length == 3) s = s.map { "$it$it" }.joinToString("")
    if (s.length != 6 && s.length != 8) return null
    val v = s.chunked(2).map { it.toIntOrNull(16) ?: return null }
    return Color(v[0] / 255f, v[1] / 255f, v[2] / 255f, if (v.size == 4) v[3] / 255f else 1f)
}

internal fun Color.withAlpha(a: Float): Color = copy(alpha = a.coerceIn(0f, 1f))

internal enum class RgbChannel { R, G, B }

internal fun Color.channel(c: RgbChannel): Int = when (c) { RgbChannel.R -> red; RgbChannel.G -> green; RgbChannel.B -> blue }.byte()

internal fun Color.withChannel(c: RgbChannel, v: Float): Color {
    val x = v.coerceIn(0f, 1f)
    return when (c) {
        RgbChannel.R -> copy(red = x)
        RgbChannel.G -> copy(green = x)
        RgbChannel.B -> copy(blue = x)
    }
}

internal const val GridColumns = 12
internal const val GridRows = 10

/**
 * iOS 26.5 UIColorPickerViewController 격자(프로브 `colorpicker` 캡처, 12열 x 10행)의 칸 중심색 실측.
 * 0행 = 회색조(흰 -> 검정), 1..9행 = 어두운 색(위) -> 연한 파스텔(아래), 열은 청록에서 시작해 파랑·보라·분홍·빨강·주황·노랑을 지나 초록으로 끝난다.
 */
private val GridHex = intArrayOf(
    0xFFFFFF, 0xEBEBEB, 0xD6D6D6, 0xC2C2C2, 0xADADAD, 0x999999, 0x858585, 0x707070, 0x5C5C5C, 0x474747, 0x333333, 0x000000,
    0x00374A, 0x011D57, 0x11053B, 0x2E063D, 0x3C071B, 0x5C0701, 0x5A1C00, 0x583300, 0x563D00, 0x666100, 0x4F5504, 0x263E0F,
    0x004D65, 0x012F7B, 0x1A0A52, 0x450D59, 0x551029, 0x831100, 0x7B2900, 0x7A4A00, 0x785800, 0x8D8602, 0x6F760A, 0x38571A,
    0x016E8F, 0x0042A9, 0x2C0977, 0x61187C, 0x791A3D, 0xB51A00, 0xAD3E00, 0xA96800, 0xA67B01, 0xC4BC00, 0x9BA50E, 0x4E7A27,
    0x008CB4, 0x0056D6, 0x371A94, 0x7A219E, 0x99244F, 0xE22400, 0xDA5100, 0xD38301, 0xD19D01, 0xF5EC00, 0xC3D117, 0x669D34,
    0x00A1D8, 0x0061FE, 0x4D22B2, 0x982ABC, 0xB92D5D, 0xFF4015, 0xFF6A00, 0xFFAB01, 0xFDC700, 0xFEFB41, 0xD9EC37, 0x76BB40,
    0x01C7FC, 0x3A87FE, 0x5E30EB, 0xBE38F3, 0xE63B7A, 0xFF6250, 0xFF8648, 0xFEB43F, 0xFECB3E, 0xFFF76B, 0xE4EF65, 0x96D35F,
    0x52D6FC, 0x74A7FF, 0x864FFE, 0xD357FE, 0xEE719E, 0xFF8C82, 0xFFA57D, 0xFFC777, 0xFFD977, 0xFFF994, 0xEAF28F, 0xB1DD8B,
    0x93E3FD, 0xA7C6FF, 0xB18CFE, 0xE292FE, 0xF4A4C0, 0xFFB5AF, 0xFFC5AB, 0xFFD9A8, 0xFEE4A8, 0xFFFBB9, 0xF2F7B7, 0xCDE8B5,
    0xCBF0FF, 0xD3E2FF, 0xD9C9FE, 0xEFCAFF, 0xF9D3E0, 0xFFDBD8, 0xFFE2D6, 0xFFECD4, 0xFFF2D5, 0xFEFCDD, 0xF7FADB, 0xDFEED4,
)

internal val ColorGrid: List<List<Color>> = List(GridRows) { r -> List(GridColumns) { c -> Color(0xFF000000.toInt() or GridHex[r * GridColumns + c]) } }

/** 격자 영역 안 포인터 좌표 -> (행, 열). 영역 밖은 가장자리로 고정. */
internal fun gridCellAt(x: Float, y: Float, width: Float, height: Float): Pair<Int, Int> {
    val c = (x / width * GridColumns).toInt().coerceIn(0, GridColumns - 1)
    val r = (y / height * GridRows).toInt().coerceIn(0, GridRows - 1)
    return r to c
}

/** 현재 색(불투명도 무시)이 격자 칸과 같으면 그 (행, 열), 아니면 null. 8비트 채널 기준. */
internal fun gridSelection(color: Color): Pair<Int, Int>? {
    for (r in 0 until GridRows) for (c in 0 until GridColumns) {
        val g = ColorGrid[r][c]
        if (abs(g.red - color.red) < 0.5f / 255f && abs(g.green - color.green) < 0.5f / 255f && abs(g.blue - color.blue) < 0.5f / 255f) return r to c
    }
    return null
}

/** 스펙트럼 패드: x -> 색상(0..1), y -> 채도(위 1, 아래 0). 범위 밖은 고정. */
internal fun spectrumAt(x: Float, y: Float, width: Float, height: Float): Pair<Float, Float> =
    (x / width).coerceIn(0f, 1f) to (1f - y / height).coerceIn(0f, 1f)

/** [spectrumAt] 의 역: (색상, 채도) -> (x 비율, y 비율). */
internal fun spectrumPosition(h: Float, s: Float): Pair<Float, Float> = h.coerceIn(0f, 1f) to (1f - s.coerceIn(0f, 1f))
