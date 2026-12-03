package io.tedd.cmp.hig.glass.body

/** 셰이더 언어별 자료형 이름과 소스 읽기 식. AGSL·SkSL 은 float 계열과 `content.eval`, GLSL ES 는 vec 계열과 `content` 함수. */
internal class TapSyntax(val vec2: String, val vec3: String, val color: String, val color3: String, val color1: String, val read: (String) -> String)

/** 반경 굴절장 채널별 연속 표집의 한 방향 선 위 표본 수. */
internal const val RadialTapCount = 11

/** 선 반쪽 표본 간격 수. */
internal const val RadialTapHalf = RadialTapCount / 2

/** 가우시안 꼬리를 자르는 표준편차 배수. */
internal const val RadialTailSigmas = 2.2f

/** 채널 커널 σ 의 하한 = 채널 변위 반폭 × 이 값. 표본 간격이 σ 의 1.24 배를 넘지 않게 하는 값. */
internal const val RadialSigmaFloor = 0.25f

/** 이보다 선 반폭이 작으면 표본 한 번. 화소 이하 번짐이라 한 번 표집과 구분되지 않는다. */
internal const val RadialMinReach = 0.5f

/**
 * 반경 굴절장 채널별 연속 표집 함수 `radialSample(center, v, sg, e)`.
 * R 은 선 위 +|v|/2, B 는 −|v|/2, G 는 0 에 중심을 두고, 세 채널이 같은 표본 선을 각자의 가우시안 가중으로 읽어 채널마다 합 1 로 정규화한다.
 * σ = max(sg, 0.25·|v|/2) 라 표본 간격이 항상 σ 의 1.24 배 이하이며, 표본 위치는 화소 중심에서 연속이라 잔상·입자가 생기지 않는다.
 * 선 반폭 |v|/2 + 2.2σ 가 0.5 미만이면 표본 한 번으로 돌아가 띠 바깥은 읽기 한 번이다.
 */
internal fun radialSampleSource(s: TapSyntax): String = """
${s.color} radialSample(${s.vec2} center, ${s.vec2} v, float sg, ${s.vec2} e) {
    float a = 0.5 * length(v);
    float sig = max(sg, $RadialSigmaFloor * a);
    float reach = a + $RadialTailSigmas * sig;
    if (reach < $RadialMinReach) {
        return ${s.read("center")};
    }
    float dx = reach / ${RadialTapHalf.toFloat()};
    float inv = 1.0 / max(sig, 0.05);
    ${s.vec3} sum = ${s.vec3}(0.0);
    ${s.vec3} ws = ${s.vec3}(0.0);
    float aa = 0.0;
    for (int k = 0; k < $RadialTapCount; k++) {
        float x = (float(k) - ${RadialTapHalf.toFloat()}) * dx;
        ${s.color} c = ${s.read("center + e * x")};
        ${s.vec3} q = (${s.vec3}(x) - ${s.vec3}(a, 0.0, -a)) * inv;
        ${s.vec3} w = exp(-0.5 * q * q);
        sum += w * ${s.vec3}(c.rgb);
        ws += w;
        aa += w.y * float(c.a);
    }
    return ${s.color}(${s.color3}(sum / ws), ${s.color1}(aa / ws.y));
}
""".trimStart()
