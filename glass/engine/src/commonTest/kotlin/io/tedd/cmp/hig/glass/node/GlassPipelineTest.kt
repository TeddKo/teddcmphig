package io.tedd.cmp.hig.glass.node

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import io.tedd.cmp.hig.glass.body.SourceInput
import io.tedd.cmp.hig.glass.debug.GlassDebug
import io.tedd.cmp.hig.glass.debug.RecordingGlassCounters
import io.tedd.cmp.hig.glass.decoration.DecorationCache
import io.tedd.cmp.hig.glass.decoration.RimCache
import io.tedd.cmp.hig.glass.model.GlassSources
import io.tedd.cmp.hig.glass.model.GlassSpec
import io.tedd.cmp.hig.glass.model.SourceLayer
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.shape.CornerMaskCache
import io.tedd.cmp.hig.glass.snapshot.GlassWindowHold
import io.tedd.cmp.hig.glass.snapshot.GlassWindowState
import io.tedd.cmp.hig.glass.source.GlassSource
import io.tedd.cmp.hig.glass.testing.FakeCanvas
import io.tedd.cmp.hig.glass.testing.FakePaint
import io.tedd.cmp.hig.glass.testing.FakeRasterizer
import io.tedd.cmp.hig.glass.testing.FakeSnapshotter
import io.tedd.cmp.hig.glass.testing.ManualDispatcher
import io.tedd.cmp.hig.glass.testing.ManualFrameClock
import io.tedd.cmp.hig.glass.testing.drainAll
import io.tedd.cmp.hig.glass.testing.withFakeScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private val Size24 = Size(120f, 48f)

private class Env(live: Boolean, minIntervalMs: Long = 0, readsEveryLive: Boolean = false) {
    val log = ArrayList<String>()
    val canvas = FakeCanvas()
    val frames = ManualFrameClock()
    val snapshotter = FakeSnapshotter(frames)
    val scope = CoroutineScope(Dispatchers.Unconfined + frames)
    val window = GlassWindowState(snapshotter, scope, minIntervalMs)
    val main = ManualDispatcher()
    val worker = ManualDispatcher()
    val rasterizer = FakeRasterizer(worker)
    val renderer = FakeRenderer(live, log, readsEveryLive)
    val layers = NodeLayers(
        LoggingLayer("shadow", log, canvas),
        LoggingLayer("under", log, canvas),
        LoggingLayer("content", log, canvas),
        LoggingLayer("over", log, canvas),
        LoggingLayer("body", log, canvas),
        LoggingLayer("decor", log, canvas),
    )
    val masks = CornerMaskCache(rasterizer, CoroutineScope(main), worker, ::FakePaint)
    val decorations = DecorationCache(rasterizer, CoroutineScope(main), worker, ::FakePaint)
    val rims = RimCache(rasterizer, CoroutineScope(main), worker, ::FakePaint)
    val pipeline = GlassPipeline(renderer, layers, window, masks, decorations, rims) { _, _, _ -> Path() }
    val page = GlassSource()
    val exportSource = GlassSource()
    val progress = mutableFloatStateOf(0f)
    val specState = mutableStateOf(sampleSpec())
    val tx = mutableFloatStateOf(0f)
    var contentCalls = 0

    fun layer(name: String) = when (name) {
        "shadow" -> layers.shadow
        "under" -> layers.under
        "content" -> layers.content
        "over" -> layers.over
        "body" -> layers.body
        else -> layers.decor
    } as LoggingLayer

    fun configure(
        staticShadow: Boolean = false,
        sources: GlassSources = GlassSources(listOf(SourceLayer(page, null)), Color.Unspecified),
        spec: ((Float) -> GlassSpec?)? = null,
        layerBlock: (GraphicsLayerScope.() -> Unit)? = { translationX = tx.floatValue },
        reach: (() -> Rect?)? = { Rect(0f, 0f, 400f, 300f) },
        export: GlassSource? = null,
        exportDraw: (DrawScope.(Float) -> Unit)? = null,
        outputReady: MutableState<Boolean>? = null,
        sourceOnly: Boolean = false,
        hideOwnContent: Boolean = false,
    ) {
        pipeline.params = GlassParams(
            sources = sources,
            progress = { progress.floatValue },
            spec = spec ?: { specState.value },
            layerBlock = layerBlock,
            reach = reach,
            export = export,
            exportDraw = exportDraw,
            behind = { log += "behind" },
            surface = {
                log += "surface"
                log += "glow"
            },
            front = { log += "front" },
            staticShadow = staticShadow,
            sourceOnly = sourceOnly,
            outputReady = outputReady,
            hideOwnContent = hideOwnContent,
        )
        pipeline.refresh(Size24, 1f)
    }

    fun draw(size: Size = Size24) {
        withFakeScope(size, canvas) {
            pipeline.draw(this) {
                contentCalls++
                log += "content"
            }
        }
    }

    fun place(x: Float, y: Float = 0f) {
        pipeline.onPositioned(Offset(x, y), Size24, 1f)
    }

    fun tick(n: Int = 1) = repeat(n) { frames.tick() }
}

class GlassPipelineTest {
    private val saved = GlassDebug.counters

    @AfterTest
    fun restore() {
        GlassDebug.counters = saved
    }

    @Test
    fun a_sustainedDrag_oneDrawPerFrame_gEqualsLayerTranslation_noMismatch() {
        val counters = RecordingGlassCounters().also { GlassDebug.counters = it }
        val e = Env(live = true)
        e.page.rootOrigin = Offset(10f, 20f)
        e.configure()
        e.place(110f, 60f)
        e.draw()
        for (i in 0 until 120) {
            e.tx.floatValue = i.toFloat()
            e.place(110f + i, 60f)
            e.draw()
            val g = e.renderer.lastGs.single()
            assertEquals(100f + i, g.first, 1e-3f, "frame $i")
            assertEquals(40f, g.second, 1e-3f)
        }
        val c = counters.snapshotBuckets().getValue("default")
        assertEquals(121, c.glassDraws)
        assertEquals(0, c.translationMismatches)
        assertEquals(121, e.renderer.draws)
    }

    @Test
    fun a2_staleLayerPosition_isCorrectedByTranslationDeltaAndCounted() {
        val counters = RecordingGlassCounters().also { GlassDebug.counters = it }
        val e = Env(live = true)
        e.configure()
        e.place(100f, 0f)
        e.tx.floatValue = 7f
        e.draw()
        assertEquals(107f, e.renderer.lastGs.single().first, 1e-3f)
        assertEquals(1, counters.snapshotBuckets().getValue("default").translationMismatches)
    }

    @Test
    fun a2b_outputReady_followsRendererHasOutputWhileLensDraws() {
        val e = Env(live = true)
        val ready = mutableStateOf(false)
        e.renderer.hasOutput = false
        e.configure(outputReady = ready)
        e.place(100f, 0f)
        e.draw()
        assertFalse(ready.value)
        e.renderer.hasOutput = true
        e.draw()
        assertTrue(ready.value)
        e.renderer.hasOutput = false
        e.draw()
        assertFalse(ready.value)
    }

    @Test
    fun a2g_decoration_skippedUntilOutputReadyWhenOutputReadyBound() {
        val e = Env(live = true)
        e.renderer.hasOutput = false
        e.configure(outputReady = mutableStateOf(false))
        e.place(100f, 0f)
        e.draw()
        assertEquals(0, e.layer("shadow").draws)
        assertEquals(0, e.layer("decor").draws)
        e.renderer.hasOutput = true
        e.draw()
        assertEquals(1, e.layer("shadow").draws)
        assertEquals(1, e.layer("decor").draws)
    }

    @Test
    fun a2i_shadowSkippedThenOutputReady_requestsRedrawOnce() {
        val e = Env(live = true)
        var invalidations = 0
        e.pipeline.onInvalidate = { invalidations++ }
        e.renderer.hasOutput = false
        e.renderer.onDraw = { e.renderer.hasOutput = true }
        e.configure(outputReady = mutableStateOf(false))
        e.place(100f, 0f)
        invalidations = 0
        e.draw()
        assertEquals(0, e.layer("shadow").draws)
        assertEquals(1, invalidations)
        e.draw()
        assertEquals(1, e.layer("shadow").draws)
        assertEquals(1, invalidations)
    }

    @Test
    fun a2h_decoration_drawnWithoutOutputReadyBinding() {
        val e = Env(live = true)
        e.renderer.hasOutput = false
        e.configure()
        e.place(100f, 0f)
        e.draw()
        assertEquals(1, e.layer("shadow").draws)
        assertEquals(1, e.layer("decor").draws)
    }

    @Test
    fun a2c_outputReady_snapshotPathIsReadyAfterDraw() {
        val e = Env(live = false)
        val ready = mutableStateOf(false)
        e.configure(outputReady = ready)
        e.place(100f, 0f)
        e.draw()
        assertTrue(ready.value)
    }

    @Test
    fun a2d_outputReady_keptWhenSpecNullAndResetOnRelease() {
        val e = Env(live = true)
        val ready = mutableStateOf(false)
        e.configure(outputReady = ready)
        e.place(100f, 0f)
        e.draw()
        assertTrue(ready.value)
        e.configure(spec = { null }, outputReady = ready)
        e.renderer.hasOutput = false
        e.draw()
        assertTrue(ready.value)
        e.pipeline.release()
        assertFalse(ready.value)
    }

    @Test
    fun a2e_outputReady_notPublishedWhenSourceOnlyOutputUnconsumed() {
        val e = Env(live = true)
        val ready = mutableStateOf(false)
        e.pipeline.memberSources = { listOf(e.exportSource) }
        e.configure(outputReady = ready, sourceOnly = true)
        e.place(100f, 0f)
        e.draw()
        assertFalse(ready.value)
    }

    @Test
    fun a2f_outputReady_absentStateIsIgnored() {
        val e = Env(live = true)
        e.configure()
        e.place(100f, 0f)
        e.draw()
        assertTrue(e.log.contains("surface"))
    }

    @Test
    fun a3b_staticShadow_drawsShadowWithInverseNodeScale() {
        val e = Env(live = true)
        e.configure(staticShadow = true, layerBlock = {
            scaleX = 2f
            scaleY = 2f
        })
        e.place(0f)
        e.draw()
        assertEquals(0.5f, e.layer("shadow").lastDrawScaleX, 1e-6f)
        assertEquals(1f, e.canvas.current.a, 1e-6f)
    }

    @Test
    fun a3c_defaultShadow_followsNodeScaleUntouched() {
        val e = Env(live = true)
        e.configure(layerBlock = {
            scaleX = 2f
            scaleY = 2f
        })
        e.place(0f)
        e.draw()
        assertEquals(1f, e.layer("shadow").lastDrawScaleX, 1e-6f)
    }

    @Test
    fun a3_f14ScaleAboutPivot_baseOriginRemovesPivotShift() {
        val e = Env(live = true)
        e.configure(layerBlock = {
            scaleX = 1.5f
            scaleY = 1.5f
        })
        e.place(90f, 44f)
        e.draw()
        val g = e.renderer.lastGs.single()
        assertEquals(1.5f, e.renderer.lastTransform.scaleX)
        assertEquals(60f, e.renderer.lastTransform.pivot.x, 1e-3f)
        assertEquals(24f, e.renderer.lastTransform.pivot.y, 1e-3f)
        assertEquals(90f + 60f * 0.5f, g.first, 1e-3f)
        assertEquals(44f + 24f * 0.5f, g.second, 1e-3f)
    }

    @Test
    fun b_idle30Frames_noDrawNoSnapshotNoFrameRequests() {
        val e = Env(live = false)
        e.configure()
        e.place(0f)
        e.draw()
        e.tick(6)
        val jobs = e.snapshotter.jobs.size
        val requests = e.frames.frameRequests
        val draws = e.renderer.draws
        e.tick(30)
        assertEquals(jobs, e.snapshotter.jobs.size)
        assertEquals(requests, e.frames.frameRequests)
        assertEquals(draws, e.renderer.draws)
        assertEquals(0, e.frames.waiting)
    }

    @Test
    fun d_stablePi_noRegenerationNoSnapshotNoTiles() {
        val counters = RecordingGlassCounters().also { GlassDebug.counters = it }
        val e = Env(live = false)
        e.configure()
        e.place(0f)
        e.draw()
        drainAll(e.main, e.worker)
        e.draw()
        drainAll(e.main, e.worker)
        e.tick(6)
        val before = counters.snapshotBuckets().getValue("default")
        val jobs = e.snapshotter.jobs.size
        for (i in 0 until 120) {
            e.tx.floatValue = i.toFloat()
            e.place(i.toFloat())
            e.draw()
        }
        val after = counters.snapshotBuckets().getValue("default")
        assertEquals(jobs, e.snapshotter.jobs.size)
        assertEquals(before.maskTiles, after.maskTiles)
        assertEquals(before.decorationTiles, after.decorationTiles)
        assertEquals(before.bufferReallocs, after.bufferReallocs)
        assertEquals(1, e.renderer.rebuilds)
    }

    @Test
    fun e_drawReadsOnlyLambdaStates() {
        val e = Env(live = true)
        e.configure()
        e.place(0f)
        val reads = HashSet<Any>()
        val snap = Snapshot.takeSnapshot(readObserver = { reads += it })
        try {
            snap.enter { e.draw() }
        } finally {
            snap.dispose()
        }
        assertTrue(reads.isNotEmpty())
        assertTrue(reads.all { it === e.progress || it === e.specState || it === e.tx }, "reads=$reads")
    }

    @Test
    fun f_nullSpec_opaqueSurfaceOnly_noLayersNoRenderer() {
        val e = Env(live = true)
        e.configure(spec = { null })
        e.draw()
        assertEquals(listOf("behind", "surface", "glow", "content", "front"), e.log)
        assertEquals(0, e.renderer.draws)
    }

    @Test
    fun h_contentRecordedOncePerDraw_notPerBodyReplay() {
        val e = Env(live = false)
        e.configure()
        e.place(0f)
        for (i in 0 until 120) e.draw()
        assertEquals(120, e.contentCalls)
        assertEquals(120, e.layer("content").records)
        assertTrue(e.layer("body").draws > 0)
    }

    @Test
    fun h2_nodeLayersAreRecordedThroughDrawScope_soDrawContentLandsInsideTheLayer() {
        for (live in listOf(false, true)) {
            val e = Env(live = live)
            e.configure()
            e.place(0f)
            e.draw()
            for (name in listOf("content", "under", "over", "body", "shadow", "decor")) {
                assertEquals(0, e.layer(name).densityRecords, "live=$live $name")
            }
            assertEquals(1, e.layer("content").records)
        }
    }

    @Test
    fun i_hiddenLayers_allButContentAndBody_alphaZeroOnlyDuringSubmit() {
        val e = Env(live = true)
        e.page.register(e.pipeline)
        val seen = ArrayList<List<Float>>()
        e.snapshotter.onSubmit = { seen += e.pipeline.hiddenLayers.map { (it as FakeHiddenLayer).alpha } }
        e.configure()
        e.place(0f)
        e.tick(4)
        assertEquals(5, e.pipeline.hiddenLayers.size)
        assertTrue(e.pipeline.hiddenLayers.contains(e.renderer.image))
        assertFalse(e.pipeline.hiddenLayers.contains(e.layer("content").hidden))
        assertFalse(e.pipeline.hiddenLayers.contains(e.layer("body").hidden))
        assertEquals(1, seen.size)
        assertTrue(seen.single().all { it == 0f })
        assertTrue(e.pipeline.hiddenLayers.all { (it as FakeHiddenLayer).alpha == 1f })
        assertEquals(1f, e.layer("content").hidden.alpha)
    }

    @Test
    fun i_hideOwnContent_addsContentLayerToHidden_alphaZeroOnlyDuringSubmit() {
        val e = Env(live = true)
        e.page.register(e.pipeline)
        val seen = ArrayList<List<Float>>()
        e.snapshotter.onSubmit = { seen += e.pipeline.hiddenLayers.map { (it as FakeHiddenLayer).alpha } }
        e.configure(hideOwnContent = true)
        e.place(0f)
        e.tick(4)
        assertEquals(6, e.pipeline.hiddenLayers.size)
        assertTrue(e.pipeline.hiddenLayers.contains(e.layer("content").hidden))
        assertFalse(e.pipeline.hiddenLayers.contains(e.layer("body").hidden))
        assertTrue(seen.single().all { it == 0f })
        assertEquals(1f, e.layer("content").hidden.alpha)
    }

    @Test
    fun i_snapshotRenderer_hasFourHiddenLayers() {
        assertEquals(4, Env(live = false).pipeline.hiddenLayers.size)
    }

    @Test
    fun i2_f13Order_snapshotRenderer() {
        val e = Env(live = false)
        e.configure()
        e.place(0f)
        e.draw()
        drainAll(e.main, e.worker)
        e.log.clear()
        e.canvas.reset()
        e.draw()
        val draws = e.log.subList(e.log.lastIndexOf("end:decor") + 1, e.log.size).filter { it.startsWith("draw:") }
        assertEquals("draw:shadow", draws.first())
        assertEquals("draw:decor", draws.last())
        val body = draws.subList(1, draws.size - 1)
        assertTrue(body.isNotEmpty() && body.all { it == "draw:body" })
        assertEquals(1, draws.count { it == "draw:shadow" })
        assertEquals(1, draws.count { it == "draw:decor" })
        assertEquals(1, e.canvas.saveLayerBounds.size)
    }

    @Test
    fun i2_f13Order_shaderRenderer_imageBetweenShadowAndBody() {
        val e = Env(live = true)
        e.configure()
        e.place(0f)
        e.log.clear()
        e.draw()
        val ops = e.log.subList(e.log.lastIndexOf("end:decor") + 1, e.log.size).filter { it.startsWith("draw:") || it == "renderer" }
        assertEquals(listOf("draw:shadow", "renderer"), ops.take(2))
        assertEquals("draw:decor", ops.last())
        assertEquals(1, ops.count { it == "renderer" })
        assertTrue(ops.subList(2, ops.size - 1).all { it == "draw:body" })
    }

    @Test
    fun i2_bodyReplayOrder_underContentOver_glowBelowContentBelowFront() {
        val e = Env(live = true)
        e.configure()
        e.place(0f)
        e.log.clear()
        e.draw()
        val l = e.log
        assertEquals(
            listOf("record:body", "draw:under", "draw:content", "draw:over", "end:body"),
            l.subList(l.indexOf("record:body"), l.indexOf("end:body") + 1),
        )
        val under = l.subList(l.indexOf("record:under"), l.indexOf("end:under") + 1)
        assertEquals(listOf("record:under", "surface", "glow", "end:under"), under)
        val over = l.subList(l.indexOf("record:over"), l.indexOf("end:over") + 1)
        assertEquals(listOf("record:over", "front", "end:over"), over)
        assertEquals(listOf("record:content", "content", "end:content"), l.subList(l.indexOf("record:content"), l.indexOf("end:content") + 1))
    }

    @Test
    fun i2_snapshotRenderer_behindAndImageInsideUnderBeforeSurface() {
        val e = Env(live = false)
        e.configure()
        e.place(0f)
        e.log.clear()
        e.draw()
        val l = e.log
        val under = l.subList(l.indexOf("record:under"), l.indexOf("end:under") + 1)
        assertEquals(listOf("record:under", "renderer", "behind", "surface", "glow", "end:under"), under)
    }

    @Test
    fun j_holdLimitsReaderSubmitsToRefreshInterval_evenWhenExportReRecordedEveryFrame() {
        val e = Env(live = false)
        e.configure(export = e.exportSource)
        e.place(0f)
        e.tick(6)
        val jobs = e.snapshotter.jobs.size
        val token = GlassWindowHold(e.window).press()
        for (i in 0 until 120) {
            e.exportSource.bumpEpoch()
            e.page.bumpEpoch()
            e.pipeline.refresh(Size24, 1f)
            e.tick()
        }
        val during = e.snapshotter.jobs.size - jobs
        assertTrue(during in 1..14, "$during")
        token.release()
    }

    @Test
    fun l_glRenderer_memberSourceIsReadLiveAndEpochInvalidatesDraw() {
        val e = Env(live = true, readsEveryLive = true)
        e.page.register(e.pipeline)
        var invalidations = 0
        e.pipeline.onInvalidate = { invalidations++ }
        e.configure()
        e.place(10f)
        e.draw()
        val input = e.renderer.lastInputs.single()
        assertIs<SourceInput.Live>(input)
        assertTrue(input.member)
        assertEquals(0, e.snapshotter.jobs.size)
        e.page.bumpEpoch()
        val before = invalidations
        e.pipeline.syncEpoch()
        assertEquals(before + 1, invalidations)
    }

    @Test
    fun i3_holdRegistration_pipelineIsMember_lastNodeDetachReleasesAndBumpsEpochs() {
        val e = Env(live = false)
        val hold = GlassWindowHold(e.window)
        hold.register(e.pipeline, e.page, e.exportSource)
        val page0 = e.page.epoch
        val export0 = e.exportSource.epoch
        val token = hold.press()
        assertEquals(1, e.window.holders)
        token.release()
        assertEquals(0, e.window.holders)
        assertEquals(page0 + 1, e.page.epoch)
        assertEquals(export0 + 1, e.exportSource.epoch)
        val second = hold.press()
        hold.unregister(e.pipeline)
        assertEquals(0, e.window.holders)
        assertTrue(second.released)
    }

    @Test
    fun k_sheetHeightSweep_saveLayerAtMostFour_tilesBoundedByKeys() {
        val counters = RecordingGlassCounters().also { GlassDebug.counters = it }
        val e = Env(live = false)
        e.specState.value = sampleSpec(radius = 48f, rim = true)
        e.configure()
        for (i in 0 until 120) {
            e.place(0f)
            e.canvas.reset()
            e.draw(Size(360f, 600f - i))
            assertTrue(e.canvas.saveLayerBounds.size <= 4, "frame $i")
            drainAll(e.main, e.worker)
        }
        val c = counters.snapshotBuckets().getValue("default")
        assertTrue(c.maskTiles <= 4, "mask=${c.maskTiles}")
        assertTrue(c.decorationTiles <= 8, "decor=${c.decorationTiles}")
    }

    @Test
    fun l_readerSideDecision_memberSnapshotHidden_nonMemberLive() {
        val member = Env(live = true)
        member.page.register(member.pipeline)
        member.configure()
        member.place(0f)
        member.draw()
        assertTrue(member.renderer.lastInputs.isEmpty())
        member.tick(4)
        member.draw()
        assertIs<SourceInput.Snapshot>(member.renderer.lastInputs.single())
        assertEquals(1, member.snapshotter.jobs.size)
        assertNotNull(member.snapshotter.jobs.single().hideSource)

        val outsider = Env(live = true)
        outsider.configure()
        outsider.place(0f)
        outsider.draw()
        assertIs<SourceInput.Live>(outsider.renderer.lastInputs.single())
        outsider.tick(6)
        assertEquals(0, outsider.snapshotter.jobs.size)
    }

    @Test
    fun l2_snapshotRenderer_nonMemberStillPlainSnapshot() {
        val e = Env(live = false)
        e.configure()
        e.place(0f)
        e.tick(4)
        assertEquals(1, e.snapshotter.jobs.size)
        assertNull(e.snapshotter.jobs.single().hideSource)
    }

    @Test
    fun m_settleThenRelease_atMostOneSnapshotPerFrame_thenIdle() {
        val counters = RecordingGlassCounters().also { GlassDebug.counters = it }
        val e = Env(live = false)
        e.configure()
        e.place(0f)
        e.tick(6)
        val token = GlassWindowHold(e.window).press()
        e.page.bumpEpoch()
        e.pipeline.refresh(Size24, 1f)
        e.tick(30)
        counters.bucket = "release"
        token.release()
        e.tick(10)
        assertTrue(counters.snapshotBuckets().getValue("release").maxSnapshotsPerFrame <= 1)
        e.tick(10)
        val idle = e.frames.frameRequests
        e.tick(30)
        assertEquals(idle, e.frames.frameRequests)
    }

    @Test
    fun multiSource_pageAndExport_eachWithOwnOrigin_inLayerOrder() {
        val e = Env(live = true)
        e.page.rootOrigin = Offset(0f, 0f)
        e.exportSource.rootOrigin = Offset(100f, 200f)
        e.configure(sources = GlassSources(listOf(SourceLayer(e.page, null), SourceLayer(e.exportSource, null)), Color.Unspecified))
        e.place(150f, 260f)
        e.draw()
        val gs = e.renderer.lastGs
        assertEquals(2, gs.size)
        assertEquals(150f to 260f, gs[0])
        assertEquals(50f to 60f, gs[1])
        assertIs<SourceInput.Live>(e.renderer.lastInputs[0])
        assertIs<SourceInput.Live>(e.renderer.lastInputs[1])
    }

    @Test
    fun export_recordedEveryDraw_epochBumpsOnlyWhenInputsChange() {
        val e = Env(live = true)
        val exportLayer = LoggingLayer("export", e.log, e.canvas)
        e.pipeline.exportLayer = exportLayer
        val seen = ArrayList<Float>()
        e.configure(export = e.exportSource, exportDraw = { pi -> seen += pi })
        e.place(0f)
        val start = e.exportSource.epoch
        e.progress.floatValue = 0.25f
        e.draw()
        e.draw()
        assertEquals(2, exportLayer.records)
        assertEquals(listOf(0.25f, 0.25f), seen)
        assertEquals(start + 1, e.exportSource.epoch)
    }

    @Test
    fun exportPress_recordedOnDemandAtPiOne() {
        val e = Env(live = false)
        val press = LoggingLayer("press", e.log, e.canvas)
        e.pipeline.exportPressLayer = press
        val seen = ArrayList<Float>()
        e.configure(export = e.exportSource, exportDraw = { pi -> seen += pi })
        e.place(0f)
        e.draw()
        assertEquals(0, press.records)
        e.exportSource.pressRecorder?.invoke()
        assertEquals(1, press.records)
        assertEquals(1f, seen.last())
    }

    @Test
    fun 소스_통지가_먼저여도_멤버가_함께_움직이면_변화_없음() {
        val e = Env(live = true)
        e.configure()
        e.page.moveTo(Offset(0f, 0f))
        e.place(100f, 60f)
        var live = Offset(100f, 60f)
        e.pipeline.currentRoot = { live }
        var invalidations = 0
        e.pipeline.onInvalidate = { invalidations++ }
        live = Offset(130f, 60f)
        e.page.moveTo(Offset(30f, 0f))
        assertEquals(0, invalidations)
        assertFalse(e.pipeline.onPositioned(Offset(130f, 60f), Size24, 1f))
        assertEquals(0, invalidations)
    }

    @Test
    fun 소스가_둘이어도_하나씩_순서대로_통지되는_동안_변화_없음() {
        val e = Env(live = true)
        val track = GlassSource()
        e.configure(sources = GlassSources(listOf(SourceLayer(e.page, null), SourceLayer(track, null)), Color.Unspecified))
        e.page.moveTo(Offset(0f, 0f))
        track.moveTo(Offset(-10f, -10f))
        e.place(100f, 60f)
        var live = Offset(100f, 60f)
        e.pipeline.currentRoot = { live }
        var invalidations = 0
        e.pipeline.onInvalidate = { invalidations++ }
        live = Offset(130f, 60f)
        e.page.moveTo(Offset(30f, 0f))
        track.moveTo(Offset(20f, -10f))
        assertEquals(0, invalidations)
        assertFalse(e.pipeline.onPositioned(Offset(130f, 60f), Size24, 1f))
    }

    @Test
    fun 소스만_움직이고_멤버는_제자리면_다시_그린다() {
        val e = Env(live = true)
        e.configure()
        e.page.moveTo(Offset(0f, 0f))
        e.place(100f, 60f)
        e.pipeline.currentRoot = { Offset(100f, 60f) }
        var invalidations = 0
        e.pipeline.onInvalidate = { invalidations++ }
        e.page.moveTo(Offset(30f, 0f))
        assertEquals(1, invalidations)
    }

    @Test
    fun 함께_움직인_뒤_G는_소스_기준_그대로다() {
        val e = Env(live = true)
        e.configure()
        e.page.moveTo(Offset(0f, 0f))
        e.place(100f, 60f)
        e.pipeline.currentRoot = { Offset(130f, 60f) }
        e.page.moveTo(Offset(30f, 0f))
        e.place(130f, 60f)
        e.draw()
        val g = e.renderer.lastGs.single()
        assertEquals(100f, g.first, 1e-3f)
        assertEquals(60f, g.second, 1e-3f)
    }

    @Test
    fun 소스만_움직여도_읽는_글래스_다시_그리기_훅이_즉시_불린다() {
        val e = Env(live = true)
        e.configure()
        var invalidations = 0
        e.pipeline.onInvalidate = { invalidations++ }
        e.page.moveTo(Offset(30f, 0f))
        assertEquals(1, invalidations)
        e.page.moveTo(Offset(30f, 0f))
        assertEquals(1, invalidations)
        e.pipeline.release()
        assertEquals(0, e.page.readerCount)
        e.page.moveTo(Offset(0f, 0f))
        assertEquals(1, invalidations)
    }

    @Test
    fun 소스_이동_뒤_G가_갱신된다() {
        val e = Env(live = true)
        e.configure()
        e.place(110f, 60f)
        e.page.moveTo(Offset(10f, 20f))
        e.draw()
        val g = e.renderer.lastGs.single()
        assertEquals(100f, g.first, 1e-3f)
        assertEquals(40f, g.second, 1e-3f)
    }

    @Test
    fun 위치와_층_이동이_그대로면_onPositioned는_변화_없음() {
        val e = Env(live = true)
        e.configure()
        assertTrue(e.pipeline.onPositioned(Offset(5f, 5f), Size24, 1f))
        assertFalse(e.pipeline.onPositioned(Offset(5f, 5f), Size24, 1f))
        assertTrue(e.pipeline.onPositioned(Offset(6f, 5f), Size24, 1f))
        e.tx.floatValue = 3f
        assertTrue(e.pipeline.onPositioned(Offset(6f, 5f), Size24, 1f))
    }

    @Test
    fun 스탬프_배율이_1이고_지금_배율이_1점5면_G는_루트_그대로() {
        val e = Env(live = true)
        val sc = mutableFloatStateOf(1f)
        e.configure(layerBlock = {
            scaleX = sc.floatValue
            scaleY = sc.floatValue
        })
        e.place(90f, 44f)
        sc.floatValue = 1.5f
        e.draw()
        val g = e.renderer.lastGs.single()
        assertEquals(90f, g.first, 1e-3f)
        assertEquals(44f, g.second, 1e-3f)
    }

    @Test
    fun 스탬프_배율이_1점5이고_지금_배율이_1이면_스탬프_피벗_이동이_보정된다() {
        val e = Env(live = true)
        val sc = mutableFloatStateOf(1.5f)
        e.configure(layerBlock = {
            scaleX = sc.floatValue
            scaleY = sc.floatValue
        })
        e.place(90f, 44f)
        sc.floatValue = 1f
        e.draw()
        val g = e.renderer.lastGs.single()
        assertEquals(120f, g.first, 1e-3f)
        assertEquals(56f, g.second, 1e-3f)
    }

    @Test
    fun 배율이_커지면_스냅샷_창_마진이_배율분만큼_커진다() {
        val e = Env(live = true)
        e.page.register(e.pipeline)
        val sc = mutableFloatStateOf(1f)
        e.configure(layerBlock = {
            scaleX = sc.floatValue
            scaleY = sc.floatValue
        })
        e.place(0f)
        e.tick(4)
        val before = e.snapshotter.jobs.last().window
        sc.floatValue = 1.5f
        e.draw()
        e.tick(4)
        val after = e.snapshotter.jobs.last().window
        assertTrue(after.width > before.width, "w ${before.width} -> ${after.width}")
        assertTrue(after.height > before.height)
        assertTrue(after.left < before.left && after.top < before.top)
    }

    @Test
    fun 루트_reach는_소스_원점만큼_빼서_소스_좌표_창이_된다() {
        val e = Env(live = true)
        e.page.rootOrigin = Offset(100f, 50f)
        e.page.register(e.pipeline)
        e.configure(reach = { Rect(120f, 70f, 260f, 130f) })
        e.place(130f, 80f)
        e.tick(4)
        val w = e.snapshotter.jobs.last().window
        val m = 20 - w.left
        assertTrue(m in 0..40, "$w")
        assertEquals(20 - m, w.top)
        assertEquals(160 + m, w.right)
        assertEquals(80 + m, w.bottom)
    }

    @Test
    fun 창은_reach_더하기_마진을_넘지_않는다() {
        val e = Env(live = true)
        e.page.register(e.pipeline)
        e.configure(reach = { Rect(10f, 10f, 130f, 58f) })
        e.place(10f, 10f)
        e.tick(4)
        val w = e.snapshotter.jobs.last().window
        val m = 10 - w.left
        assertTrue(m in 0..40, "$w")
        assertEquals(10 - m, w.top)
        assertEquals(130 + m, w.right)
        assertEquals(58 + m, w.bottom)
    }

    @Test
    fun 소스가_뒤늦게_움직이면_창이_새_원점으로_다시_계산된다() {
        val e = Env(live = true)
        e.page.register(e.pipeline)
        e.configure(reach = { Rect(100f, 100f, 200f, 160f) })
        e.place(100f, 100f)
        e.tick(4)
        val before = e.snapshotter.jobs.last().window
        e.page.moveTo(Offset(40f, 0f))
        e.tick(4)
        val after = e.snapshotter.jobs.last().window
        assertEquals(before.left - 40, after.left)
    }

    @Test
    fun 형상_범위_사전생성_뒤_범위_안_드래그는_새_키를_만들지_않는다() {
        val e = Env(live = true)
        val radii = (8..24 step 2).map { it.toFloat() }
        val specs = radii.map { sampleSpec(radius = it) }
        prewarmShapes(e.masks, e.decorations, e.rims, specs, Size24, 1f, false)
        assertEquals(0, e.rasterizer.calls)
        drainAll(e.main, e.worker)
        val warmed = e.rasterizer.calls
        assertTrue(warmed > 0)
        assertEquals(0, e.rasterizer.offWorkerCalls)
        e.configure(spec = { e.specState.value })
        e.place(0f)
        for (r in radii) {
            e.specState.value = sampleSpec(radius = r)
            e.draw()
            withFakeScope(Size24, e.canvas) { e.masks.drawMasked(this, Size24, CornerRadii(r, r, r, r)) {} }
        }
        drainAll(e.main, e.worker)
        assertEquals(warmed, e.rasterizer.calls)
    }

    @Test
    fun 사전생성은_범위_키만_요청한다() {
        val e = Env(live = true)
        val specs = listOf(8f, 10f, 12f).map { sampleSpec(radius = it) }
        prewarmShapes(e.masks, e.decorations, e.rims, specs, Size24, 1f, false)
        drainAll(e.main, e.worker)
        val shadowOnly = specs.map { sampleSpec(radius = it.shape.tl, rim = false) }
        val e2 = Env(live = true)
        prewarmShapes(e2.masks, e2.decorations, e2.rims, shadowOnly, Size24, 1f, false)
        drainAll(e2.main, e2.worker)
        assertTrue(e2.rasterizer.calls < e.rasterizer.calls)
        assertEquals(3 * 3, e.rasterizer.calls)
    }

    @Test
    fun 배치_전에_reach_경계를_모르면_전체_페이지_스냅샷을_제출하지_않는다() {
        val e = Env(live = true)
        e.page.register(e.pipeline)
        var known: Rect? = null
        e.configure(reach = { known })
        e.tick(4)
        assertTrue(e.snapshotter.jobs.isEmpty())
        known = Rect(0f, 0f, 200f, 100f)
        e.place(0f)
        e.tick(4)
        assertTrue(e.snapshotter.jobs.last().window.width < 400)
    }

    @Test
    fun 위치가_바뀔_때_reach_람다를_다시_읽어_창을_갱신한다() {
        val e = Env(live = true)
        e.page.register(e.pipeline)
        var reach = Rect(0f, 0f, 200f, 100f)
        e.configure(reach = { reach })
        e.place(0f)
        e.tick(4)
        val before = e.snapshotter.jobs.last().window
        reach = Rect(0f, 0f, 400f, 100f)
        e.place(1f)
        e.tick(4)
        val after = e.snapshotter.jobs.last().window
        assertEquals(before.width + 200, after.width)
    }

    private fun pressEnv(): Env {
        val e = Env(live = true)
        e.page.register(e.pipeline)
        e.configure(sources = GlassSources(listOf(SourceLayer(e.page) { pi -> scaleX = 1f + pi }), Color.Unspecified))
        e.place(0f)
        e.tick(8)
        return e
    }

    @Test
    fun 셰이더_스냅샷_입력은_Rest_위에_Press_를_파이_알파로_교차하고_점프가_없다() {
        val e = pressEnv()
        e.progress.floatValue = 0f
        e.draw()
        val atZero = e.renderer.lastInputs
        assertEquals(1, atZero.size)
        assertFalse((atZero.single() as SourceInput.Snapshot).press)
        e.progress.floatValue = 0.001f
        e.draw()
        assertEquals(1, e.renderer.lastInputs.size)
        e.tick(4)
        e.draw()
        val low = e.renderer.lastInputs.map { it as SourceInput.Snapshot }
        assertEquals(2, low.size)
        assertFalse(low[0].press)
        assertEquals(1f, low[0].alpha)
        assertTrue(low[1].press)
        assertEquals(0.001f, low[1].alpha, 1e-6f)
        e.progress.floatValue = 0.5f
        e.draw()
        assertEquals(0.5f, (e.renderer.lastInputs[1] as SourceInput.Snapshot).alpha, 1e-6f)
        e.progress.floatValue = 0.999f
        e.draw()
        assertEquals(0.999f, (e.renderer.lastInputs[1] as SourceInput.Snapshot).alpha, 1e-6f)
        e.progress.floatValue = 1f
        e.draw()
        val one = e.renderer.lastInputs.single() as SourceInput.Snapshot
        assertTrue(one.press)
        assertEquals(1f, one.alpha)
    }

    @Test
    fun export_읽은_상태가_바뀌면_에포크가_오르고_그대로면_오르지_않는다() {
        val e = Env(live = true)
        e.pipeline.exportLayer = LoggingLayer("export", e.log, e.canvas)
        val glow = mutableFloatStateOf(0f)
        e.configure(export = e.exportSource, exportDraw = { _ -> glow.floatValue })
        e.place(0f)
        e.draw()
        val first = e.exportSource.epoch
        repeat(10) { e.draw() }
        assertEquals(first, e.exportSource.epoch)
        glow.floatValue = 1f
        Snapshot.sendApplyNotifications()
        e.draw()
        assertEquals(first + 1, e.exportSource.epoch)
        e.draw()
        assertEquals(first + 1, e.exportSource.epoch)
        e.progress.floatValue = 0.5f
        e.draw()
        assertEquals(first + 2, e.exportSource.epoch)
        e.pipeline.release()
    }

    @Test
    fun 에포크_변경은_구조_갱신_없이_수명주기에만_전달된다() {
        val e = Env(live = true)
        e.page.register(e.pipeline)
        e.configure()
        e.place(0f)
        e.tick(4)
        val jobs = e.snapshotter.jobs.size
        e.page.onRecorded()
        e.pipeline.syncEpoch()
        e.tick(4)
        assertEquals(jobs + 1, e.snapshotter.jobs.size)
    }
}
