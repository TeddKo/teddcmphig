package io.tedd.cmp.hig.glass.mesh

import androidx.compose.ui.geometry.Size
import io.tedd.cmp.hig.glass.math.CornerRadii
import kotlin.test.Test
import kotlin.test.assertTrue

class PieceMeshHostTimingTest {
    /** CI 러너(환경 변수 CI 설정)는 느린 호스트라 한도를 3배로 완화하고 로컬은 1배 한도를 유지한다. */
    @Test
    fun sheetRegenerationFitsWithinOneIntervalOnHost() {
        val dens = 3f
        val size = Size(390f * dens, 300f * dens)
        val radii = CornerRadii(48f * dens, 48f * dens, 48f * dens, 48f * dens)
        val depth = 16f * dens
        val amount = 32f * dens
        repeat(4) { PieceMesh().layout(size, radii, depth, amount, 0f, false, 0.5f, 4, 2f) }
        val elapsed = kotlin.time.measureTime { repeat(5) { PieceMesh().layout(size, radii, depth, amount, 0f, false, 0.5f, 4, 2f) } }
        val perLayoutMs = elapsed.inWholeMilliseconds / 5.0
        val intervalMs = PieceMesh.RegenerationIntervalFrames * 1000.0 / 60.0
        val limitMs = if (System.getenv("CI").isNullOrEmpty()) intervalMs else intervalMs * 3
        println("LAYOUT sheet-r48 s=0.5 host ${perLayoutMs}ms interval=${intervalMs}ms limit=${limitMs}ms")
        assertTrue(perLayoutMs <= limitMs, "perLayoutMs=$perLayoutMs")
    }
}
