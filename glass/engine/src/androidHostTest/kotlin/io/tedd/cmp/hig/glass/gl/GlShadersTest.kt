package io.tedd.cmp.hig.glass.gl

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class GlShadersTest {
    private val source = lensShaderSource()

    @Test
    fun 분산은_7표본_전부를_읽는다() {
        for (j in 0..6) assertTrue(source.contains("vec4 c$j = content("), "표본 c$j 없음")
        assertEquals(7, Regex("vec4 c\\d = content\\(").findAll(source).count())
    }

    @Test
    fun 채널_가중치는_표본_합이_각각_1이다() {
        val weights = io.tedd.cmp.hig.glass.math.dispersionWeights()
        for (ch in 0 until 4) assertEquals(1f, weights[ch].sum(), 1e-5f)
    }

    @Test
    fun 렌즈_셰이더는_ES_1_00_문법만_쓴다() {
        assertTrue(source.startsWith("\n#ifdef GL_FRAGMENT_PRECISION_HIGH") || source.contains("precision highp float"))
        assertTrue(!source.contains("half4") && !source.contains("float2") && !source.contains(".eval("))
        assertTrue(source.contains("gl_FragColor = c * maskAt(local);"))
    }

    /**
     * GL 컴파일 실패는 엔진이 스냅샷 경로로 조용히 되돌아가므로 눈에 안 띈다. 호스트에서는 컴파일할 수 없어,
     * 알려진 타입 불일치 부류(vec2 유니폼 uScale 을 스칼라 변수와 곱하거나 float 자리에 그대로 넘김)만 소스 문자열로 막는다.
     */
    @Test
    fun 렌즈_셰이더는_vec2_배율_유니폼을_스칼라로_쓰지_않는다() {
        val bare = Regex("uScale(?!\\.[xy])")
        val lines = source.lines().filter { bare.containsMatchIn(it) && !it.contains("uniform vec2 uScale") }
        val scalarMix = Regex("\\b(sg|e|f|g|s|t|d)\\s*\\*\\s*uScale(?!\\.[xy])")
        for (line in lines) assertTrue(!scalarMix.containsMatchIn(line), "스칼라 × vec2 uScale: $line")
    }

    @Test
    fun 렌즈_곡선은_가장자리_기울기를_옵트인_상한으로_자른다() {
        assertEquals(1.5f, MaxEdgeSlope)
        assertTrue(source.contains("uniform float edgeClamp;"))
        assertTrue(source.contains("float t = 1.0 + min(f, 0.0) / lens.x;"))
        assertTrue(source.contains("if (edgeClamp > 0.5) {"))
        assertTrue(source.contains("float c = 1.5 * lens.x / abs(lens.y);"))
        assertTrue(source.contains("t = min(t, c * inversesqrt(1.0 + c * c));"))
    }

    @Test
    fun 렌즈_반경_굴절장은_표_유니폼과_삼각_가중_합으로_조회한다() {
        assertTrue(source.contains("uniform float fieldGain;"))
        assertTrue(source.contains("uniform vec4 fld[49];"))
        assertTrue(source.contains("acc += fld[i] * max(1.0 - abs(x - float(i)), 0.0);"))
        assertTrue(source.contains("if (fieldGain > 0.0) {"))
        assertTrue(source.contains("c = radialSample(coord + su * uScale, v * uScale, sg * uScale.x, e);"))
        assertTrue(!source.contains("sin("))
    }

    @OptIn(io.tedd.cmp.hig.glass.ExperimentalGlassApi::class)
    @Test
    fun 렌즈_모델의_옵트인_필드는_기본_꺼짐이다() {
        assertEquals(null, io.tedd.cmp.hig.glass.model.Lens(1f, 1f, 0f, false).field)
        assertEquals(false, io.tedd.cmp.hig.glass.model.Lens(1f, 1f, 0f, false).edgeClamp)
    }

    @Test
    fun 합성_셰이더는_외부_텍스처_확장을_먼저_선언한다() {
        assertTrue(ComposeSource.startsWith("#extension GL_OES_EGL_image_external : require"))
    }

    @Test
    fun 평이_변형은_분산_굴절장_호출이_없고_렌즈와_마스크만_쓴다() {
        for (direct in listOf(false, true)) {
            val plain = lensShaderSource(direct = direct, plain = true)
            assertTrue(!plain.contains("fieldTerms(p,") && !plain.contains("radialSample(coord") && !plain.contains("vec4 c0 = content("))
            assertTrue(plain.contains("vec2 su = lensShift(p) * uScale;"))
            assertTrue(plain.contains("gl_FragColor = content(coord + su) * maskAt(local);"))
        }
    }
}
