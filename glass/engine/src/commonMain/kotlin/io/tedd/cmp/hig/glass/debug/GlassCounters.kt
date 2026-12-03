package io.tedd.cmp.hig.glass.debug

import io.tedd.cmp.hig.glass.ExperimentalGlassApi

/** 한 구간(버킷)의 누적 계수. */
@ExperimentalGlassApi
data class Counts(
    val sourceDraws: Int = 0,
    val snapshots: Int = 0,
    val coldSnapshots: Int = 0,
    val glassDraws: Int = 0,
    val translationMismatches: Int = 0,
    val maskTiles: Int = 0,
    val decorationTiles: Int = 0,
    val bufferReallocs: Int = 0,
    val frameCallbacks: Int = 0,
    val maxSnapshotsPerFrame: Int = 0,
    val tileFailures: Int = 0,
    val layerRecords: Int = 0,
    val maxLayerRecordsPerFrame: Int = 0,
)

/**
 * 디버그 계수 훅. 기본 구현은 무연산이고 데모 계측이 [GlassDebug.counters] 로 교체한다.
 * 호출은 메인 스레드 전용이며 구현은 호출 안에서 할당하지 않아야 한다.
 */
@ExperimentalGlassApi
interface GlassCounters {
    fun onSourceDraw()

    fun onSnapshotSubmit(cold: Boolean)

    fun onGlassDraw()

    /** 글래스가 그린 G 가 층 이동 값과 어긋나 노드가 보정한 횟수. */
    fun onTranslationMismatch()

    /** 코너 마스크 또는 장식 타일 1장 생성 완료. */
    fun onTile(mask: Boolean)

    /** 정점·효과 체인 같은 렌더러 자원 재생성 [count] 회. */
    fun onBufferRealloc(count: Int)

    /** 스냅샷 큐의 프레임 콜백 1회(프레임 경계). */
    fun onFrameCallback()

    /** 코너 마스크·장식·림 타일 래스터 실패 1회(대기 키는 비워져 다음 요청에서 재시도). */
    fun onTileFailure() = Unit

    /** 글래스 노드 소유 층·렌더러 효과 층 재기록 1회. 프레임 경계는 [onFrameCallback] 이 끊는다. */
    fun onLayerRecord() = Unit

    fun snapshotBuckets(): Map<String, Counts>
}

/** 전역 디버그 훅 보관소. */
@ExperimentalGlassApi
object GlassDebug {
    var counters: GlassCounters = NoCounters
}

/** 기본 무연산 훅. */
@ExperimentalGlassApi
object NoCounters : GlassCounters {
    private val none = emptyMap<String, Counts>()

    override fun onSourceDraw() = Unit

    override fun onSnapshotSubmit(cold: Boolean) = Unit

    override fun onGlassDraw() = Unit

    override fun onTranslationMismatch() = Unit

    override fun onTile(mask: Boolean) = Unit

    override fun onBufferRealloc(count: Int) = Unit

    override fun onFrameCallback() = Unit

    override fun onTileFailure() = Unit

    override fun onLayerRecord() = Unit

    override fun snapshotBuckets(): Map<String, Counts> = none
}

/** 구간 이름 [bucket] 별로 계수를 나누어 집계하는 기록 구현. 구간은 진입·이동·정착·정지 판정·재개·놓기 등 호출 쪽이 정한다. */
@ExperimentalGlassApi
class RecordingGlassCounters : GlassCounters {
    private class Mutable {
        var sourceDraws = 0
        var snapshots = 0
        var coldSnapshots = 0
        var glassDraws = 0
        var translationMismatches = 0
        var maskTiles = 0
        var decorationTiles = 0
        var bufferReallocs = 0
        var frameCallbacks = 0
        var maxSnapshotsPerFrame = 0
        var tileFailures = 0
        var layerRecords = 0
        var maxLayerRecordsPerFrame = 0

        fun freeze() = Counts(
            sourceDraws, snapshots, coldSnapshots, glassDraws, translationMismatches,
            maskTiles, decorationTiles, bufferReallocs, frameCallbacks, maxSnapshotsPerFrame,
            tileFailures, layerRecords, maxLayerRecordsPerFrame,
        )
    }

    private val buckets = LinkedHashMap<String, Mutable>()
    private var frameSnapshots = 0
    private var frameLayerRecords = 0

    var bucket: String = "default"
        set(value) {
            field = value
            current = buckets.getOrPut(value) { Mutable() }
        }

    private var current: Mutable = buckets.getOrPut(bucket) { Mutable() }

    override fun onSourceDraw() {
        current.sourceDraws++
    }

    override fun onSnapshotSubmit(cold: Boolean) {
        current.snapshots++
        if (cold) current.coldSnapshots++
        frameSnapshots++
        if (frameSnapshots > current.maxSnapshotsPerFrame) current.maxSnapshotsPerFrame = frameSnapshots
    }

    override fun onGlassDraw() {
        current.glassDraws++
    }

    override fun onTranslationMismatch() {
        current.translationMismatches++
    }

    override fun onTile(mask: Boolean) {
        if (mask) current.maskTiles++ else current.decorationTiles++
    }

    override fun onBufferRealloc(count: Int) {
        current.bufferReallocs += count
    }

    override fun onFrameCallback() {
        current.frameCallbacks++
        frameSnapshots = 0
        frameLayerRecords = 0
    }

    override fun onTileFailure() {
        current.tileFailures++
    }

    override fun onLayerRecord() {
        current.layerRecords++
        frameLayerRecords++
        if (frameLayerRecords > current.maxLayerRecordsPerFrame) current.maxLayerRecordsPerFrame = frameLayerRecords
    }

    override fun snapshotBuckets(): Map<String, Counts> {
        val out = LinkedHashMap<String, Counts>()
        for ((k, v) in buckets) out[k] = v.freeze()
        return out
    }
}
