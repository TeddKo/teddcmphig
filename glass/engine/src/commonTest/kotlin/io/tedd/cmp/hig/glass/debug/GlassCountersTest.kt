package io.tedd.cmp.hig.glass.debug

import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

class GlassCountersTest {
    private val saved = GlassDebug.counters

    @AfterTest
    fun restore() {
        GlassDebug.counters = saved
    }

    @Test
    fun default_isNoOp_noBuckets() {
        assertSame(NoCounters, GlassDebug.counters)
        GlassDebug.counters.onGlassDraw()
        GlassDebug.counters.onSnapshotSubmit(true)
        assertTrue(GlassDebug.counters.snapshotBuckets().isEmpty())
    }

    @Test
    fun recording_countsExactlyAndSeparatesBuckets() {
        val c = RecordingGlassCounters()
        GlassDebug.counters = c
        c.bucket = "enter"
        repeat(3) { GlassDebug.counters.onGlassDraw() }
        GlassDebug.counters.onSourceDraw()
        GlassDebug.counters.onTile(true)
        GlassDebug.counters.onTile(false)
        GlassDebug.counters.onBufferRealloc(2)
        c.bucket = "drag"
        repeat(120) { GlassDebug.counters.onGlassDraw() }
        GlassDebug.counters.onTranslationMismatch()
        c.bucket = "release"
        GlassDebug.counters.onSnapshotSubmit(true)
        GlassDebug.counters.onSnapshotSubmit(false)
        GlassDebug.counters.onFrameCallback()
        GlassDebug.counters.onSnapshotSubmit(false)
        GlassDebug.counters.onFrameCallback()
        val b = c.snapshotBuckets()
        assertEquals(listOf("default", "enter", "drag", "release"), b.keys.toList())
        assertEquals(3, b.getValue("enter").glassDraws)
        assertEquals(1, b.getValue("enter").sourceDraws)
        assertEquals(1, b.getValue("enter").maskTiles)
        assertEquals(1, b.getValue("enter").decorationTiles)
        assertEquals(2, b.getValue("enter").bufferReallocs)
        assertEquals(120, b.getValue("drag").glassDraws)
        assertEquals(1, b.getValue("drag").translationMismatches)
        val r = b.getValue("release")
        assertEquals(3, r.snapshots)
        assertEquals(1, r.coldSnapshots)
        assertEquals(2, r.frameCallbacks)
        assertEquals(2, r.maxSnapshotsPerFrame)
    }

    @Test
    fun sameBucketReentered_accumulates() {
        val c = RecordingGlassCounters()
        c.bucket = "a"
        c.onGlassDraw()
        c.bucket = "b"
        c.onGlassDraw()
        c.bucket = "a"
        c.onGlassDraw()
        assertEquals(2, c.snapshotBuckets().getValue("a").glassDraws)
        assertEquals(1, c.snapshotBuckets().getValue("b").glassDraws)
    }

    @Test
    fun layerRecords_프레임별_최대와_누적을_센다() {
        val c = RecordingGlassCounters()
        GlassDebug.counters = c
        repeat(6) { c.onLayerRecord() }
        c.onFrameCallback()
        repeat(2) { c.onLayerRecord() }
        c.onTileFailure()
        val counts = c.snapshotBuckets().getValue("default")
        assertEquals(8, counts.layerRecords)
        assertEquals(6, counts.maxLayerRecordsPerFrame)
        assertEquals(1, counts.tileFailures)
    }
}
