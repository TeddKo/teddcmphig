package io.tedd.cmp.hig.glass.snapshot

import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class CapabilityProbeTest {
    private val ok = ProbeResult(hardwarePixelsMatch = true, colorFilterAddHonored = true, blurBaked = true, threw = false)

    @Test
    fun allPass_hardwareBitmapAndRenderEffect() {
        assertEquals(CopyVariant.HardwareBitmap, chooseVariant(ok))
        assertEquals(BlurBake.RenderEffect, chooseBlurBake(ok))
    }

    @Test
    fun pixelMismatch_softwareCopy_blurUnaffected() {
        val r = ok.copy(hardwarePixelsMatch = false)
        assertEquals(CopyVariant.SoftwareCopy, chooseVariant(r))
        assertEquals(BlurBake.RenderEffect, chooseBlurBake(r))
    }

    @Test
    fun colorFilterNotHonored_softwareCopy() {
        assertEquals(CopyVariant.SoftwareCopy, chooseVariant(ok.copy(colorFilterAddHonored = false)))
    }

    @Test
    fun blurNotBaked_cpuUnified_copyUnaffected() {
        val r = ok.copy(blurBaked = false)
        assertEquals(BlurBake.Cpu, chooseBlurBake(r))
        assertEquals(CopyVariant.HardwareBitmap, chooseVariant(r))
    }

    @Test
    fun threw_orUnrun_fallsBackToSoftware() {
        val threw = ok.copy(threw = true)
        assertEquals(CopyVariant.SoftwareCopy, chooseVariant(threw))
        assertEquals(BlurBake.Cpu, chooseBlurBake(threw))
        assertEquals(CopyVariant.SoftwareCopy, chooseVariant(ProbeResult.Unrun))
        assertEquals(BlurBake.Cpu, chooseBlurBake(ProbeResult.Unrun))
    }

    @Test
    fun lazyCapability_runsOnlyAtFirstUse_andCachesChoice() = runBlocking {
        var runs = 0
        val lazy = LazyCapability { runs++; ok }
        assertEquals(0, runs)
        val first = lazy.choice()
        val second = lazy.choice()
        assertEquals(1, runs)
        assertEquals(first, second)
        assertEquals(ProbeChoice(CopyVariant.HardwareBitmap, BlurBake.RenderEffect), first)
    }

    @Test
    fun lazyCapability_exceptionBecomesSoftwareChoice_noPropagation() = runBlocking {
        var runs = 0
        val lazy = LazyCapability { runs++; error("탐침 실패") }
        assertEquals(ProbeChoice(CopyVariant.SoftwareCopy, BlurBake.Cpu), lazy.choice())
        lazy.choice()
        assertEquals(1, runs)
    }
}
