package io.tedd.cmp.hig.glass.body

import io.tedd.cmp.hig.glass.math.dispersionWeights
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LensShaderSourceTest {
    private val source = lensShaderSource()

    @Test
    fun declaresEveryUniformTheEngineSets() {
        for (name in LensShaderNames.floatUniforms) {
            assertTrue(Regex("""uniform\s+(float|float2|float3|float4)\s+$name(\[\d+\])?\s*;""").containsMatchIn(source), name)
        }
        for (name in LensShaderNames.childShaders) {
            assertTrue(Regex("""uniform\s+shader\s+$name\s*;""").containsMatchIn(source), name)
        }
    }

    @Test
    fun declaresNothingElse() {
        val declared = Regex("""uniform\s+\w+\s+(\w+)(?:\[\d+\])?\s*;""").findAll(source).map { it.groupValues[1] }.toSet()
        assertEquals((LensShaderNames.floatUniforms + LensShaderNames.childShaders).toSet(), declared)
    }

    @Test
    fun contentChildIsTheEffectInput() {
        assertEquals("content", LensShaderNames.input)
        assertTrue("content.eval" in source)
    }

    @Test
    fun entryPointAndMaskMultiply() {
        assertTrue("half4 main(float2 coord)" in source)
        assertTrue(Regex("""return\s+\w+\s*\*\s*mask""").containsMatchIn(source))
    }

    @Test
    fun noComments() {
        assertFalse("//" in source)
        assertFalse("/*" in source)
    }

    @Test
    fun dispersionWeightsAreGeneratedFromSharedConstants() {
        for (row in dispersionWeights()) for (v in row) if (v != 0f) assertTrue(v.toString() in source, v.toString())
    }

    @Test
    fun radialSampleIsDeterministicConstantLoopWithSingleReadOutsideBand() {
        assertTrue("for (int k = 0; k < $RadialTapCount; k++)" in source)
        assertTrue("c = radialSample(coord + su, v, sg, e);" in source)
        assertFalse("sin(" in source)
        assertFalse("fract(" in source)
    }

    @Test
    fun fieldLookupIsTriangleWeightedSumOverConstantLoop() {
        assertTrue("uniform float4 fld[49];" in source)
        assertTrue("acc += fld[i] * max(1.0 - abs(x - float(i)), 0.0);" in source)
        assertTrue("if (fieldGain > 0.0) {" in source)
    }

    @Test
    fun dispersionTapsScaleWithDispersionUniform() {
        assertTrue("* d * dispersion" in source)
    }
}
