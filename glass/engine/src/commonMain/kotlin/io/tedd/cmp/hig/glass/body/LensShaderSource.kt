package io.tedd.cmp.hig.glass.body

import io.tedd.cmp.hig.glass.math.dispersionWeights
import io.tedd.cmp.hig.glass.model.RadialField

/** 렌즈 셰이더의 유니폼·자식 셰이더 이름. AGSL 과 SkSL 이 같은 소스를 쓴다. */
internal object LensShaderNames {
    const val input = "content"
    val maskShaders = listOf("maskTl", "maskTr", "maskBr", "maskBl")
    val childShaders = listOf(input) + maskShaders
    val floatUniforms = listOf("halfSize", "radii", "lens", "dispersion", "fieldGain", "fieldStep", "fieldScale", "fld", "fpTl", "fpTr", "fpBr", "fpBl", "pad")
}

private val DispersionOffsets = floatArrayOf(1f, 2f / 3f, 1f / 3f, 0f, -1f / 3f, -2f / 3f, -1f)

private val Channels = charArrayOf('r', 'g', 'b', 'a')

private fun dispersionSum(): String {
    val weights = dispersionWeights()
    val sums = Channels.indices.map { ch ->
        weights[ch].indices.filter { weights[ch][it] != 0f }
            .joinToString(" + ") { j -> "${weights[ch][j]}*c$j.${Channels[ch]}" }
    }
    return "half4(${sums.joinToString(", ")})"
}

private fun dispersionSamples(): String = DispersionOffsets.indices.joinToString("\n") { j ->
    val at = if (DispersionOffsets[j] == 0f) "base" else "base + (${DispersionOffsets[j]}) * d * dispersion"
    "        half4 c$j = content.eval($at);"
}

private val Radial = radialSampleSource(TapSyntax("float2", "float3", "half4", "half3", "half", { "content.eval($it)" }))

private val Head = """
uniform shader content;
uniform shader maskTl;
uniform shader maskTr;
uniform shader maskBr;
uniform shader maskBl;
uniform float2 halfSize;
uniform float4 radii;
uniform float3 lens;
uniform float dispersion;
uniform float fieldGain;
uniform float fieldStep;
uniform float2 fieldScale;
uniform float4 fld[${RadialField.Knots}];
uniform float2 fpTl;
uniform float2 fpTr;
uniform float2 fpBr;
uniform float2 fpBl;
uniform float2 pad;

float pickRadius(float2 p) {
    return p.x >= 0.0 ? (p.y <= 0.0 ? radii.y : radii.z) : (p.y <= 0.0 ? radii.x : radii.w);
}

float2 lensNormal(float2 p, float r) {
    float rho = min(1.5 * r, min(halfSize.x, halfSize.y));
    float2 qn = abs(p) - (halfSize - rho);
    float2 n = float2(0.0);
    if (qn.x >= 0.0 || qn.y >= 0.0) {
        float2 m = max(qn, 0.0);
        float len = length(m);
        if (len > 0.0) {
            n = sign(p) * m / len;
        }
    } else {
        float e = qn.x >= qn.y ? 1.0 : 0.0;
        n = sign(p) * float2(e, 1.0 - e);
    }
    return n;
}

float2 lensShift(float2 p) {
    if (lens.x <= 0.0 || lens.y == 0.0) {
        return float2(0.0);
    }
    float r = pickRadius(p);
    float2 q = abs(p) - (halfSize - r);
    float f = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
    if (-f >= lens.x) {
        return float2(0.0);
    }
    float t = 1.0 + min(f, 0.0) / lens.x;
    float s = -lens.y * (1.0 - sqrt(max(1.0 - t * t, 0.0)));
    float2 n = lensNormal(p, r);
    float pl = length(p);
    if (lens.z != 0.0 && pl > 0.0) {
        n += lens.z * p / pl;
    }
    float ul = length(n);
    if (ul <= 0.0) {
        return float2(0.0);
    }
    return s * n / ul;
}

float4 fieldAt(float u) {
    float4 acc = float4(0.0);
    float x = max(u, 0.0) / fieldStep;
    for (int i = 0; i < ${RadialField.Knots}; i++) {
        acc += fld[i] * max(1.0 - abs(x - float(i)), 0.0);
    }
    return acc;
}

void fieldTerms(float2 p, out float2 su, out float2 v, out float sg, out float2 e) {
    float r = pickRadius(p);
    float2 q = abs(p) - (halfSize - r);
    float f = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
    float2 n = lensNormal(p, r);
    float4 t = fieldAt(-f);
    su = fieldGain * (fieldScale * p + t.x * n);
    v = fieldGain * float2(t.y * n.y, t.z * n.x);
    sg = fieldGain * t.w;
    float vl = length(v);
    float nl = length(n);
    e = vl > 0.0001 ? v / vl : (nl > 0.0 ? n / nl : float2(1.0, 0.0));
}

$Radial
float maskAt(float2 coord) {
    float2 size = halfSize * 2.0;
    if (coord.x < 0.0 || coord.y < 0.0 || coord.x > size.x || coord.y > size.y) {
        return 0.0;
    }
    bool left = coord.x < halfSize.x;
    bool top = coord.y < halfSize.y;
    float2 fp = left ? (top ? fpTl : fpBl) : (top ? fpTr : fpBr);
    float u = left ? fp.x - coord.x : coord.x - (size.x - fp.x);
    float v = top ? coord.y : size.y - coord.y;
    if (u <= 0.0 || v >= fp.y) {
        return 1.0;
    }
    float2 uv = float2(u, v);
    float a = 1.0;
    if (left) {
        if (top) {
            a = maskTl.eval(uv).a;
        } else {
            a = maskBl.eval(uv).a;
        }
    } else {
        if (top) {
            a = maskTr.eval(uv).a;
        } else {
            a = maskBr.eval(uv).a;
        }
    }
    return a;
}

half4 main(float2 coord) {
    float2 local = coord - pad;
    float2 p = local - halfSize;
    half4 c;
    if (fieldGain > 0.0) {
        float2 su;
        float2 v;
        float sg;
        float2 e;
        fieldTerms(p, su, v, sg, e);
        c = radialSample(coord + su, v, sg, e);
    } else {
        float2 su = lensShift(p);
        float2 d = su * (p.x * p.y / (halfSize.x * halfSize.y));
        float2 base = coord + su;
        if (dispersion > 0.5) {
"""

private const val Tail = """
        } else {
            c = content.eval(coord + su);
        }
    }
    half mask = half(maskAt(local));
    return c * mask;
}
"""

/** 렌즈(F4·F5) + 코너 마스크 곱 셰이더 소스. 렌즈가 항등이어도 마스크 곱은 항상 끝에 붙는다. */
internal fun lensShaderSource(): String =
    Head.trimStart() + dispersionSamples() + "\n        c = ${dispersionSum()};" + Tail.trimEnd() + "\n"
