package io.tedd.cmp.hig.glass.snapshot

import androidx.compose.ui.unit.IntRect
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.model.GlassSources
import io.tedd.cmp.hig.glass.model.SnapshotVariant
import io.tedd.cmp.hig.glass.source.GlassSource

/**
 * 글래스 하나의 스냅샷 요청 내용. variants 는 Rest(0)·Press(1) 순서이고 하나일 수 있음.
 * hideSource 가 있으면 숨김 스냅샷(멤버), pressRecorder 는 Press 준비 때 export 를 pi=1 로 기록.
 */
@OptIn(ExperimentalGlassApi::class)
internal class SnapshotTarget(
    val variants: List<SnapshotVariant>,
    val sources: GlassSources,
    val hideSource: GlassSource?,
    val sigmaPx: Float = 0f,
    val pressRecorder: ((pi: Float) -> Unit)? = null,
)

/** 0 < pi < 1 에서 그릴 변형 선택 결과. */
internal enum class Blend { None, Rest, Press, Both }

/**
 * 글래스 하나의 스냅샷 생명주기. 에포크·크기 변화를 창 단위 큐에 알리고 결과를 변형별로 보관.
 * 제출은 큐가 프레임당 1건으로 처리하며, 메인 스레드 전용.
 */
@OptIn(ExperimentalGlassApi::class)
internal class SnapshotLifecycle(private val window: GlassWindowState) {
    enum class State { Idle, Stale, Preparing, Ready, Frozen }

    private lateinit var target: SnapshotTarget
    private val subs = ArrayList<SnapshotSub>(2)
    private var rect = IntRect.Zero
    private var sourceEpoch = 0
    private var exportEpoch = 0
    private var pressRecordedAt = Int.MIN_VALUE

    /** 누름 진행도가 0 과 1 사이에서 변하는 중인지. 노드가 그릴 때마다 갱신하고, 이 동안 소스가 바뀌면 큐가 곧바로 다시 굽는다. */
    var animating = false

    /** 새 스냅샷이 도착할 때 노드가 다시 그리도록 하는 훅. */
    var onReady: (() -> Unit)? = null

    val sources: GlassSources get() = target.sources
    val hideSource: GlassSource? get() = target.hideSource
    val sigmaPx: Float get() = target.sigmaPx

    fun variantAt(index: Int): SnapshotVariant = target.variants[index]

    val state: State
        get() {
            if (subs.isEmpty()) return State.Idle
            var stale = false
            var cold = false
            for (i in 0 until subs.size) {
                val s = subs[i]
                if (s.pool.inFlight > 0) return State.Preparing
                if (s.snapshot == null) cold = true
                if (s.pool.hasWork) stale = true
            }
            if (window.holders > 0 && !cold) return State.Frozen
            return if (stale || cold) State.Stale else State.Ready
        }

    fun bind(target: SnapshotTarget, rect: IntRect) {
        val same = subs.isNotEmpty() && this.target.variants == target.variants &&
            this.target.hideSource === target.hideSource
        this.target = target
        if (same) {
            onSize(rect)
            return
        }
        release()
        this.rect = rect
        val hidden = target.hideSource != null
        for (i in 0 until target.variants.size) {
            subs.add(window.queue.join(ShareKey(target.variants[i].key, hidden), this, i, rect, sourceEpoch + exportEpoch))
        }
    }

    /** 소스 에포크와 export 에포크 변경 통지. 홀드 중에는 큐가 제출을 미룬다. */
    fun onEpoch(source: Int, export: Int = 0, bake: Boolean = false) {
        val changed = source != sourceEpoch || export != exportEpoch
        sourceEpoch = source
        exportEpoch = export
        for (i in 0 until subs.size) {
            window.queue.onEpoch(subs[i].pool, source + export)
            if (animating && changed) window.queue.onAnimated(subs[i].pool, bake)
        }
    }

    /** 스냅샷 창(소스 층 좌표 reach + 표본 마진) 변경 통지. */
    fun onSize(rect: IntRect) {
        if (rect == this.rect) return
        this.rect = rect
        for (i in 0 until subs.size) {
            subs[i].rect = rect
            window.queue.onMoved(subs[i].pool)
        }
    }

    /**
     * 이번 그리기에서 어떤 변형이 화면에 쓰이는지 알림. 글래스가 그려지면([displayed]) Rest 변형(또는 유일한 변형)이,
     * 누름 진행도가 0 보다 크면([pressing]) Press 변형이 쓰인다. 쓰이지 않는 변형은 창 그리기 신호로 다시 찍지 않고, 쓰이기 시작하는 순간 구운 결과가 없을 때만 낡음 처리하고, 있으면 눌림 도중 변형이 바뀌지 않도록 그대로 쓴다.
     */
    fun setWanted(displayed: Boolean, pressing: Boolean) {
        for (i in 0 until subs.size) {
            val sub = subs[i]
            val now = if (subs.size < 2 || i == 0) displayed else pressing
            if (now && !sub.wanted && sub.snapshot == null) window.queue.onResized(sub.pool)
            else if (now && !sub.wanted && i > 0 && subs.size >= 2) window.queue.onPressWanted(sub.pool)
            if (now && !sub.wanted && i > 0 && subs.size >= 2) window.queue.onPressRestStale(subs[0].pool)
            sub.wanted = now
        }
    }

    fun current(variant: SnapshotVariant): Snapshot? {
        for (i in 0 until subs.size) if (target.variants[i] === variant) return shown(i)
        for (i in 0 until subs.size) if (target.variants[i] == variant) return shown(i)
        return null
    }

    /** 눌림이 시작될 때 낡아 다시 굽는 중인 사본은 내보내지 않는다(렌즈가 직전 내용을 비추지 않고, 도착할 때까지 일반 썸으로 남는다). */
    private fun shown(i: Int): Snapshot? = if (subs[i].pool.pressWaiting) null else subs[i].snapshot

    fun blend(pi: Float): Blend {
        val rest = subs.isNotEmpty() && subs[0].snapshot != null
        if (subs.size < 2) return if (rest) Blend.Rest else Blend.None
        val press = subs[1].snapshot != null
        return when {
            pi <= 0f -> if (rest) Blend.Rest else Blend.None
            pi >= 1f -> if (press) Blend.Press else Blend.None
            rest && press -> Blend.Both
            rest -> Blend.Rest
            press -> Blend.Press
            else -> Blend.None
        }
    }

    /** 큐가 Press 변형 제출 직전에 호출: export 에포크가 바뀌었을 때만 pi=1 로 1회 기록. */
    fun beforeJob(index: Int) {
        val recorder = target.pressRecorder ?: return
        if (target.variants.size < 2 || index != 1 || exportEpoch == pressRecordedAt) return
        pressRecordedAt = exportEpoch
        recorder(1f)
    }

    fun onDelivered() {
        onReady?.invoke()
    }

    /** detach. 진행 중 결과는 큐가 폐기하고 비트맵 참조만 끊는다. */
    fun release() {
        for (i in 0 until subs.size) window.queue.leave(subs[i])
        subs.clear()
    }
}
