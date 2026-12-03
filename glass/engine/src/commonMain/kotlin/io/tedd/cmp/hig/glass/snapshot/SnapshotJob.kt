package io.tedd.cmp.hig.glass.snapshot

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.unit.IntRect
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.model.GlassSources
import io.tedd.cmp.hig.glass.model.SnapshotKey
import io.tedd.cmp.hig.glass.model.SnapshotVariant
import io.tedd.cmp.hig.glass.source.GlassSource

/** 스냅샷 결과. origin 은 소스 층 좌표의 창 좌상단, scale 은 창 대비 비트맵 배율. 불변. */
internal class Snapshot(val bitmap: ImageBitmap, val origin: Offset, val scale: Float)

/** 멤버들이 비트맵 1장을 공유하는 단위: 내용 키와 멤버 숨김 여부. */
@OptIn(ExperimentalGlassApi::class)
internal data class ShareKey(val content: SnapshotKey, val hidden: Boolean)

/** 제출 1건. window 는 소스 층 좌표(px)의 합집합 창, hideSource 가 있으면 제출 동안 그 소스 멤버를 숨김, sigmaPx 는 창 해상도 기준 블러 σ. */
@OptIn(ExperimentalGlassApi::class)
internal class SnapshotJob(
    val key: ShareKey,
    val variant: SnapshotVariant,
    val sources: GlassSources,
    val hideSource: GlassSource?,
    val window: IntRect,
    val scale: Float,
    val sigmaPx: Float = 0f,
)

/** 제출 뒤 결과 대기. 숨김 구간 밖에서 호출. 실패는 예외. */
internal interface Pending {
    suspend fun await(): Snapshot
}

/** submit = 메인 동기 구간(기록·제출까지), await = 구간 밖 대기. */
internal interface Snapshotter {
    fun submit(job: SnapshotJob): Pending

    /** 호출한 그리기 안에서 끝나는 동기 구움. 싸게 구울 수 없으면 null 이고 호출 쪽이 [submit] 경로를 쓴다. */
    fun bakeNow(job: SnapshotJob): Snapshot? = null
}

/** 큐 동작 계수기. */
internal class SnapshotCounters {
    var submits = 0
    var coldSubmits = 0
    var failures = 0
    var giveUps = 0
    var discarded = 0
}

/** 블러 σ(px)에서 스냅샷 배율 {1, 1/2, 1/4} 선택: s = 1 / 2^floor(log2(σ/2)) 를 0..2 로 자름. */
internal fun snapshotScale(sigmaPx: Float): Float {
    var v = sigmaPx / 2f
    var e = 0
    while (v >= 2f && e < 2) {
        v /= 2f
        e++
    }
    return 1f / (1 shl e)
}

/** 같은 키 멤버 창의 합집합 면적이 개별 면적 합의 2배를 넘으면 가장 넓은 간격에서 위치순 이분할을 되풀이. */
internal fun <T> splitByUnion(items: List<T>, rectOf: (T) -> IntRect): List<List<T>> {
    val out = ArrayList<List<T>>()
    fun go(group: List<T>) {
        if (group.size <= 1) {
            out.add(group)
            return
        }
        var l = Int.MAX_VALUE
        var t = Int.MAX_VALUE
        var r = Int.MIN_VALUE
        var b = Int.MIN_VALUE
        var sum = 0L
        for (item in group) {
            val rc = rectOf(item)
            l = minOf(l, rc.left)
            t = minOf(t, rc.top)
            r = maxOf(r, rc.right)
            b = maxOf(b, rc.bottom)
            sum += rc.width.toLong() * rc.height
        }
        if ((r - l).toLong() * (b - t) <= 2L * sum) {
            out.add(group)
            return
        }
        val byX = (r - l) >= (b - t)
        fun center(item: T): Int { val rc = rectOf(item); return if (byX) rc.left + rc.right else rc.top + rc.bottom }
        val sorted = group.sortedBy { center(it) }
        var cut = 1
        var widest = -1
        for (i in 1 until sorted.size) {
            val gap = center(sorted[i]) - center(sorted[i - 1])
            if (gap > widest) {
                widest = gap
                cut = i
            }
        }
        go(sorted.subList(0, cut))
        go(sorted.subList(cut, sorted.size))
    }
    go(items)
    return out
}

/** 크기 키별 자원 재사용 캐시. 키가 바뀔 때만 생성하고 가장 오래 안 쓴 항목부터 capacity 초과분을 폐기. */
internal class SizeKeyedCache<T : Any>(
    private val capacity: Int,
    private val create: (w: Int, h: Int) -> T,
    private val dispose: (T) -> Unit,
) {
    private class Entry<T>(val w: Int, val h: Int, val value: T)

    private val entries = ArrayList<Entry<T>>()

    fun get(w: Int, h: Int): T {
        for (i in 0 until entries.size) {
            val e = entries[i]
            if (e.w == w && e.h == h) {
                if (i != entries.size - 1) {
                    entries.removeAt(i)
                    entries.add(e)
                }
                return e.value
            }
        }
        val made = Entry(w, h, create(w, h))
        entries.add(made)
        while (entries.size > capacity) dispose(entries.removeAt(0).value)
        return made.value
    }

    fun clear() {
        for (e in entries) dispose(e.value)
        entries.clear()
    }
}
