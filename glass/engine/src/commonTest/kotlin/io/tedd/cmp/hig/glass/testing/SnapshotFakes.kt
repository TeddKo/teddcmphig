package io.tedd.cmp.hig.glass.testing

import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.ui.geometry.Offset
import io.tedd.cmp.hig.glass.snapshot.Pending
import io.tedd.cmp.hig.glass.snapshot.Snapshot
import io.tedd.cmp.hig.glass.snapshot.SnapshotJob
import io.tedd.cmp.hig.glass.snapshot.Snapshotter
import kotlinx.coroutines.CompletableDeferred

const val FRAME_NANOS = 16_700_000L

class ManualFrameClock : MonotonicFrameClock {
    private val waiters = ArrayList<CompletableDeferred<Long>>()
    var frameRequests = 0
        private set
    var nowNanos = 0L
        private set
    val waiting: Int get() = waiters.size

    override suspend fun <R> withFrameNanos(onFrame: (Long) -> R): R {
        frameRequests++
        val gate = CompletableDeferred<Long>()
        waiters += gate
        return onFrame(gate.await())
    }

    fun tick(dt: Long = FRAME_NANOS) {
        nowNanos += dt
        val ready = ArrayList(waiters)
        waiters.clear()
        for (w in ready) w.complete(nowNanos)
    }
}

internal class FakeSnapshotter(private val frames: ManualFrameClock) : Snapshotter {
    val jobs = ArrayList<SnapshotJob>()
    val submitTimes = ArrayList<Long>()
    var auto = true
    var fails: (SnapshotJob) -> Boolean = { false }
    var onSubmit: (SnapshotJob) -> Unit = {}
    var onAwait: () -> Unit = {}
    private val open = ArrayList<Pair<SnapshotJob, CompletableDeferred<Snapshot>>>()

    override fun submit(job: SnapshotJob): Pending {
        jobs += job
        submitTimes += frames.nowNanos
        onSubmit(job)
        if (fails(job)) error("제출 실패")
        val result = CompletableDeferred<Snapshot>()
        val snap = Snapshot(
            FakeImageBitmap(job.window.width, job.window.height),
            Offset(job.window.left.toFloat(), job.window.top.toFloat()),
            job.scale,
        )
        if (auto) result.complete(snap) else open += job to result
        return object : Pending {
            override suspend fun await(): Snapshot {
                onAwait()
                return result.await()
            }
        }
    }

    fun complete(match: (SnapshotJob) -> Boolean = { true }) {
        val done = open.filter { match(it.first) }
        open.removeAll(done)
        for ((job, d) in done) {
            d.complete(
                Snapshot(
                    FakeImageBitmap(job.window.width, job.window.height),
                    Offset(job.window.left.toFloat(), job.window.top.toFloat()),
                    job.scale,
                ),
            )
        }
    }

    val openCount: Int get() = open.size
}
