package io.tedd.cmp.hig.glass.gl

import io.tedd.cmp.hig.glass.body.TapSyntax
import io.tedd.cmp.hig.glass.body.radialSampleSource
import io.tedd.cmp.hig.glass.math.dispersionWeights
import io.tedd.cmp.hig.glass.model.RadialField

private const val Precision = """
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
"""

private val DispersionOffsets = floatArrayOf(1f, 2f / 3f, 1f / 3f, 0f, -1f / 3f, -2f / 3f, -1f)

private val Channels = charArrayOf('r', 'g', 'b', 'a')

/** GLSL ES 1.00 정점 셰이더. 화면 전체 사각형(클립 좌표)만 그린다. */
internal const val VertexSource = """
attribute vec2 aPos;
void main() {
    gl_Position = vec4(aPos, 0.0, 1.0);
}
"""

/**
 * 합성 패스: 소스 외부 텍스처 하나를 합성 텍스처에 프리멀티 알파로 얹는다.
 * 합성 텍스처 행 0 은 글래스 위쪽이며 [uRow0]·[uRow1] 은 합성 화소 좌표를 소스 층 화소 좌표로 돌리는 아핀 행이다.
 */
internal val ComposeSource = """
#extension GL_OES_EGL_image_external : require
$Precision
uniform samplerExternalOES uSrc;
uniform mat4 uSt;
uniform vec3 uRow0;
uniform vec3 uRow1;
uniform vec2 uSrcSize;
uniform float uAlpha;
void main() {
    vec3 c = vec3(gl_FragCoord.xy, 1.0);
    vec2 q = vec2(dot(uRow0, c), dot(uRow1, c));
    vec2 uv = q / uSrcSize;
    if (!(uv.x >= 0.0 && uv.y >= 0.0 && uv.x <= 1.0 && uv.y <= 1.0)) {
        gl_FragColor = vec4(0.0);
        return;
    }
    vec2 st = (uSt * vec4(uv.x, 1.0 - uv.y, 0.0, 1.0)).xy;
    gl_FragColor = texture2D(uSrc, st) * uAlpha;
}
""".trimStart()

/** 색 조정(F6)과 다운샘플 패스: 비프리멀티 색에 4x5 행렬을 적용하고 다시 프리멀티로 돌린다. */
internal val PrefilterSource = """
$Precision
uniform sampler2D uTex;
uniform vec2 uOutSize;
uniform mat4 uColorM;
uniform vec4 uColorB;
uniform float uHasColor;
void main() {
    vec4 c = texture2D(uTex, gl_FragCoord.xy / uOutSize);
    if (uHasColor > 0.5) {
        vec4 u = vec4(c.a > 0.0 ? c.rgb / c.a : vec3(0.0), c.a);
        vec4 r = clamp(uColorM * u + uColorB, 0.0, 1.0);
        c = vec4(r.rgb * r.a, r.a);
    }
    gl_FragColor = c;
}
""".trimStart()

/** 분리형 가우시안 블러 한 방향. 선형 표집 표([BlurTaps])를 유니폼으로 받아 쌍마다 이중선형 읽기 한 번으로 두 표본을 합친다. */
internal val BlurSource = """
$Precision
uniform sampler2D uTex;
uniform vec2 uOutSize;
uniform vec2 uStep;
uniform vec2 uTap[$MaxBlurTaps];
uniform int uCount;
uniform float uCenter;
void main() {
    vec2 uv = gl_FragCoord.xy / uOutSize;
    vec4 acc = texture2D(uTex, uv) * uCenter;
    for (int i = 0; i < $MaxBlurTaps; i++) {
        if (i >= uCount) {
            break;
        }
        vec2 t = uTap[i];
        vec2 o = uStep * t.x;
        acc += t.y * (texture2D(uTex, uv + o) + texture2D(uTex, uv - o));
    }
    gl_FragColor = acc;
}
""".trimStart()

private fun dispersionSum(): String {
    val weights = dispersionWeights()
    val sums = Channels.indices.map { ch ->
        weights[ch].indices.filter { weights[ch][it] != 0f }
            .joinToString(" + ") { j -> "${weights[ch][j]}*c$j.${Channels[ch]}" }
    }
    return "vec4(${sums.joinToString(", ")})"
}

private fun dispersionSamples(): String = DispersionOffsets.indices.joinToString("\n") { j ->
    val at = if (DispersionOffsets[j] == 0f) "base" else "base + (${DispersionOffsets[j]}) * d * dispersion"
    "        vec4 c$j = content($at);"
}

private const val ComposedInput = """
uniform sampler2D uTex;
uniform vec2 uCSize;

vec4 content(vec2 cpos) {
    return texture2D(uTex, cpos / uCSize);
}
"""

private const val DirectInput = """
uniform samplerExternalOES uSrc;
uniform mat4 uSt;
uniform vec3 uRow0;
uniform vec3 uRow1;
uniform vec2 uSrcSize;
uniform float uAlpha;

vec4 content(vec2 cpos) {
    vec3 c = vec3(cpos, 1.0);
    vec2 uv = vec2(dot(uRow0, c), dot(uRow1, c)) / uSrcSize;
    if (!(uv.x >= 0.0 && uv.y >= 0.0 && uv.x <= 1.0 && uv.y <= 1.0)) {
        return vec4(0.0);
    }
    vec2 st = (uSt * vec4(uv.x, 1.0 - uv.y, 0.0, 1.0)).xy;
    return texture2D(uSrc, st) * uAlpha;
}
"""

/**
 * 렌즈 변위 곡선의 가장자리 기울기 상한(화소당 표본 이동 화소 수).
 * 곡선은 경계에서 기울기가 무한대라 바깥 1~3 화소가 안쪽 전체를 점표집하고, 분산 표본이 더해져 라벨 같은 내용이 얇은 띠 조각으로 비침.
 * 상한을 넘는 구간은 상한 지점의 변위로 고정. [io.tedd.cmp.hig.glass.model.Lens.edgeClamp] 가 켜진 렌즈에만 적용.
 */
internal const val MaxEdgeSlope = 1.5f

private val Radial = radialSampleSource(TapSyntax("vec2", "vec3", "vec4", "vec3", "float", { "content($it)" }))

private val LensFunctions = """
uniform sampler2D uMaskTl;
uniform sampler2D uMaskTr;
uniform sampler2D uMaskBr;
uniform sampler2D uMaskBl;
uniform vec2 halfSize;
uniform vec4 radii;
uniform vec3 lens;
uniform float dispersion;
uniform float edgeClamp;
uniform float fieldGain;
uniform float fieldStep;
uniform vec2 fieldScale;
uniform vec4 fld[${RadialField.Knots}];
uniform vec2 fpTl;
uniform vec2 fpTr;
uniform vec2 fpBr;
uniform vec2 fpBl;
uniform vec2 uMargin;
uniform vec2 uOutSize;
uniform vec2 uDevOff;
uniform vec2 uScale;
uniform vec2 uPivot;

float pickRadius(vec2 p) {
    return p.x >= 0.0 ? (p.y <= 0.0 ? radii.y : radii.z) : (p.y <= 0.0 ? radii.x : radii.w);
}

vec2 lensNormal(vec2 p, float r) {
    float rho = min(1.5 * r, min(halfSize.x, halfSize.y));
    vec2 qn = abs(p) - (halfSize - rho);
    vec2 n = vec2(0.0);
    if (qn.x >= 0.0 || qn.y >= 0.0) {
        vec2 m = max(qn, 0.0);
        float len = length(m);
        if (len > 0.0) {
            n = sign(p) * m / len;
        }
    } else {
        float e = qn.x >= qn.y ? 1.0 : 0.0;
        n = sign(p) * vec2(e, 1.0 - e);
    }
    return n;
}

vec2 lensShift(vec2 p) {
    if (lens.x <= 0.0 || lens.y == 0.0) {
        return vec2(0.0);
    }
    float r = pickRadius(p);
    vec2 q = abs(p) - (halfSize - r);
    float f = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
    if (-f >= lens.x) {
        return vec2(0.0);
    }
    float t = 1.0 + min(f, 0.0) / lens.x;
    if (edgeClamp > 0.5) {
        float c = $MaxEdgeSlope * lens.x / abs(lens.y);
        t = min(t, c * inversesqrt(1.0 + c * c));
    }
    float s = -lens.y * (1.0 - sqrt(max(1.0 - t * t, 0.0)));
    vec2 n = lensNormal(p, r);
    float pl = length(p);
    if (lens.z != 0.0 && pl > 0.0) {
        n += lens.z * p / pl;
    }
    float ul = length(n);
    if (ul <= 0.0) {
        return vec2(0.0);
    }
    return s * n / ul;
}

vec4 fieldAt(float u) {
    vec4 acc = vec4(0.0);
    float x = max(u, 0.0) / fieldStep;
    for (int i = 0; i < ${RadialField.Knots}; i++) {
        acc += fld[i] * max(1.0 - abs(x - float(i)), 0.0);
    }
    return acc;
}

void fieldTerms(vec2 p, out vec2 su, out vec2 v, out float sg, out vec2 e) {
    float r = pickRadius(p);
    vec2 q = abs(p) - (halfSize - r);
    float f = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
    vec2 n = lensNormal(p, r);
    vec4 t = fieldAt(-f);
    su = fieldGain * (fieldScale * p + t.x * n);
    v = fieldGain * vec2(t.y * n.y, t.z * n.x);
    sg = fieldGain * t.w;
    float vl = length(v);
    float nl = length(n);
    e = vl > 0.0001 ? v / vl : (nl > 0.0 ? n / nl : vec2(1.0, 0.0));
}

$Radial
float maskAt(vec2 coord) {
    vec2 size = halfSize * 2.0;
    if (coord.x < 0.0 || coord.y < 0.0 || coord.x > size.x || coord.y > size.y) {
        return 0.0;
    }
    bool left = coord.x < halfSize.x;
    bool top = coord.y < halfSize.y;
    vec2 fp = left ? (top ? fpTl : fpBl) : (top ? fpTr : fpBr);
    float u = left ? fp.x - coord.x : coord.x - (size.x - fp.x);
    float v = top ? coord.y : size.y - coord.y;
    if (u <= 0.0 || v >= fp.y) {
        return 1.0;
    }
    vec2 uv = vec2(u, v) / fp;
    float a = 1.0;
    if (left) {
        if (top) {
            a = texture2D(uMaskTl, uv).a;
        } else {
            a = texture2D(uMaskBl, uv).a;
        }
    } else {
        if (top) {
            a = texture2D(uMaskTr, uv).a;
        } else {
            a = texture2D(uMaskBr, uv).a;
        }
    }
    return a;
}

"""

private val LensMainHead = """
void main() {
    vec2 dev = vec2(gl_FragCoord.x, uOutSize.y - gl_FragCoord.y);
    vec2 local = uPivot + (dev + uDevOff) / uScale;
    vec2 p = local - halfSize;
    vec2 coord = dev + uMargin;
    vec4 c;
    if (fieldGain > 0.0) {
        vec2 su;
        vec2 v;
        float sg;
        vec2 e;
        fieldTerms(p, su, v, sg, e);
        c = radialSample(coord + su * uScale, v * uScale, sg * uScale.x, e);
    } else {
        vec2 su = lensShift(p) * uScale;
        vec2 d = su * (p.x * p.y / (halfSize.x * halfSize.y));
        vec2 base = coord + su;
        if (dispersion > 0.5) {
"""

private const val LensTail = """
        } else {
            c = content(coord + su);
        }
    }
    gl_FragColor = c * maskAt(local);
}
"""

/** 분산·반경 굴절장이 꺼진 글래스용 본문. 두 분기의 호출이 없어 해당 함수와 7표본·11표본 읽기가 셰이더에서 빠진다. */
private val LensMainPlain = """
void main() {
    vec2 dev = vec2(gl_FragCoord.x, uOutSize.y - gl_FragCoord.y);
    vec2 local = uPivot + (dev + uDevOff) / uScale;
    vec2 p = local - halfSize;
    vec2 coord = dev + uMargin;
    vec2 su = lensShift(p) * uScale;
    gl_FragColor = content(coord + su) * maskAt(local);
}
"""

/**
 * 렌즈(F4)·분산(F5 7표본)·연속 곡률 코너 마스크(F2) 화소 셰이더. AGSL 정본과 같은 수식이며 좌표만 GL 규약으로 옮겼다.
 * 출력 창 표면은 행 0 이 아래라 로컬 y 를 뒤집고, 합성 텍스처는 행 0 이 위쪽이라 그대로 읽는다. 출력은 프리멀티 알파.
 */
internal fun lensShaderSource(direct: Boolean = false, plain: Boolean = false): String =
    (if (direct) "#extension GL_OES_EGL_image_external : require\n" else "") + Precision.trimStart() +
        (if (direct) DirectInput else ComposedInput) + LensFunctions +
        if (plain) LensMainPlain else LensMainHead + dispersionSamples() + "\n        c = ${dispersionSum()};" + LensTail.trimEnd() + "\n"
