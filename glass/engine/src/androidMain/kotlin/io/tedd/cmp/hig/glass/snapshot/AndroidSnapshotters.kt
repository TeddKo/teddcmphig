package io.tedd.cmp.hig.glass.snapshot

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Picture
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.media.Image
import android.media.ImageReader
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import androidx.compose.ui.graphics.Canvas as ComposeCanvas

/** API 에 맞는 스냅샷 제출기: 28+ 는 Picture 동기 경로, 23~27 은 ImageReader 직접 경로. */
internal fun createAndroidSnapshotter(): Snapshotter =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) PictureSnapshotter() else DirectImageReaderSnapshotter()

private fun scaledSize(px: Int, scale: Float): Int = (px * scale + 0.5f).toInt().coerceAtLeast(1)

/** 스냅샷 비트맵 한 장의 화소 수 상한. 힙 상한이 낮은 API 23~27 에서 넓은 트랙 창(슬라이더 등)이 여러 장 쌓여 OOM 이 나지 않게 한다. */
internal const val MaxSnapshotPixels = 300_000

/** 창 [width]x[height] 의 비트맵이 [MaxSnapshotPixels] 를 넘으면 배율을 절반씩 줄인다(최소 1/4). */
internal fun budgetScale(scale: Float, width: Int, height: Int): Float {
    var s = scale
    while (s > 0.25f && width.toLong() * height * s * s > MaxSnapshotPixels) s /= 2f
    return s
}

private fun jobDetail(job: SnapshotJob): String {
    if (!SnapPerf.enabled) return ""
    val w = job.window
    val src = job.sources.layers.joinToString(",") { (System.identityHashCode(it.source) and 0xfff).toString(16) }
    return "${w.left},${w.top},${w.width}x${w.height} s=${job.scale} pi=${job.variant.pi} hid=${job.key.hidden} src=$src base=${job.sources.base.value.toString(16)} blur=${job.variant.key.blur}"
}

private fun drawJob(canvas: Canvas, job: SnapshotJob) {
    CanvasDrawScope().draw(
        Density(1f),
        LayoutDirection.Ltr,
        ComposeCanvas(canvas),
        Size(job.window.width.toFloat(), job.window.height.toFloat()),
    ) { drawSnapshotSources(job) }
}

private class Ready(private val snapshot: Snapshot) : Pending {
    override suspend fun await(): Snapshot = snapshot
}

/**
 * 28+: Picture 를 하드웨어 비트맵으로 그리는 createBitmap 이 메인 동기라 submit 안에서 끝남.
 * 배율은 Picture 크기와 비트맵 크기 차로 적용.
 */
internal class PictureSnapshotter : Snapshotter {
    override fun submit(job: SnapshotJob): Pending = Ready(bake(job))

    override fun bakeNow(job: SnapshotJob): Snapshot = bake(job)

    private fun bake(job: SnapshotJob): Snapshot {
        val w = job.window.width
        val h = job.window.height
        val scale = budgetScale(job.scale, w, h)
        val picture = object : Picture() {
            override fun beginRecording(width: Int, height: Int): Canvas = Canvas()

            override fun endRecording() = Unit

            override fun getWidth(): Int = w

            override fun getHeight(): Int = h

            override fun requiresHardwareAcceleration(): Boolean = true

            override fun draw(canvas: Canvas) = drawJob(canvas, job)
        }
        val t = SnapPerf.begin("snap.bake")
        val bitmap = Bitmap.createBitmap(picture, scaledSize(w, scale), scaledSize(h, scale), Bitmap.Config.HARDWARE)
        SnapPerf.end("snap.bake", t, jobDetail(job))
        return Snapshot(bitmap.asImageBitmap(), Offset(job.window.left.toFloat(), job.window.top.toFloat()), scale)
    }
}

/**
 * 23~27: ImageReader + lockHardwareCanvas 직접 경로. 호출 쪽이 숨김 구간 안에서 submit 만 부르고
 * unlockCanvasAndPost 로 제출이 끝난 뒤 복원하며, 이미지 대기는 await 가 구간 밖에서 맡는다.
 * ImageReader 와 Surface 는 크기 키별로 재사용하고 같은 키의 동시 제출은 거부한다.
 */
internal class DirectImageReaderSnapshotter : Snapshotter {
    private class Entry(val reader: ImageReader) {
        var waiter: CancellableContinuation<Image?>? = null
        var busy = false
        var closeWhenDone = false

        fun dispose() {
            if (busy) closeWhenDone = true else reader.close()
        }

        fun finish() {
            busy = false
            if (closeWhenDone) reader.close()
        }
    }

    private val handler = Handler(Looper.getMainLooper())

    private val cache = SizeKeyedCache<Entry>(CACHE_SIZE, { w, h ->
        val reader = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 1)
        val entry = Entry(reader)
        reader.setOnImageAvailableListener({ r ->
            val waiting = entry.waiter
            if (waiting != null) {
                entry.waiter = null
                waiting.resume(r.acquireLatestImage())
            }
        }, handler)
        entry
    }, Entry::dispose)

    /** 소프트웨어 캔버스로 메인에서 곧바로 굽는다. 큐의 ImageReader 제출과 달리 한 프레임을 기다리지 않는다. */
    override fun bakeNow(job: SnapshotJob): Snapshot {
        val scale = budgetScale(job.scale, job.window.width, job.window.height)
        val w = scaledSize(job.window.width, scale)
        val h = scaledSize(job.window.height, scale)
        val t = SnapPerf.begin("snap.bake")
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(w.toFloat() / job.window.width, h.toFloat() / job.window.height)
        drawJob(canvas, job)
        SnapPerf.end("snap.bake", t, "sync " + jobDetail(job))
        return Snapshot(bitmap.asImageBitmap(), Offset(job.window.left.toFloat(), job.window.top.toFloat()), scale)
    }

    override fun submit(job: SnapshotJob): Pending {
        val scale = budgetScale(job.scale, job.window.width, job.window.height)
        val w = scaledSize(job.window.width, scale)
        val h = scaledSize(job.window.height, scale)
        val entry = cache.get(w, h)
        check(!entry.busy) { "같은 크기 키 제출 진행 중" }
        val surface = entry.reader.surface
        val t = SnapPerf.begin("snap.bake")
        val canvas = surface.lockHardwareCanvas()
        try {
            SnapPerf.end("snap.lock", t)
            val td = SnapPerf.begin("snap.draw")
            canvas.drawColor(0, PorterDuff.Mode.CLEAR)
            canvas.scale(w.toFloat() / job.window.width, h.toFloat() / job.window.height)
            drawJob(canvas, job)
            SnapPerf.end("snap.draw", td)
        } finally {
            val tu = SnapPerf.begin("snap.unlock")
            surface.unlockCanvasAndPost(canvas)
            SnapPerf.end("snap.unlock", tu)
            SnapPerf.end("snap.bake", t, jobDetail(job))
        }
        entry.busy = true
        val origin = Offset(job.window.left.toFloat(), job.window.top.toFloat())
        return object : Pending {
            override suspend fun await(): Snapshot {
                val t = SnapPerf.begin("snap.await")
                try {
                    val ready = entry.reader.acquireLatestImage()
                    val image = ready ?: suspendCancellableCoroutine<Image?> { cont ->
                        entry.waiter = cont
                        cont.invokeOnCancellation { entry.waiter = null }
                    }
                    SnapPerf.end("snap.await", t, "wait")
                    val t2 = SnapPerf.begin("snap.toBitmap")
                    val bmp = toBitmap(checkNotNull(image) { "이미지 없음" })
                    SnapPerf.end("snap.toBitmap", t2, "${w}x$h")
                    return Snapshot(bmp.asImageBitmap(), origin, scale)
                } finally {
                    entry.finish()
                }
            }
        }
    }

    private fun toBitmap(image: Image): Bitmap {
        try {
            val plane = image.planes[0]
            val padded = plane.rowStride / PIXEL_BYTES
            val full = Bitmap.createBitmap(padded, image.height, Bitmap.Config.ARGB_8888)
            full.copyPixelsFromBuffer(plane.buffer)
            return if (padded == image.width) full else Bitmap.createBitmap(full, 0, 0, image.width, image.height)
        } finally {
            image.close()
        }
    }

    private companion object {
        const val CACHE_SIZE = 4
        const val PIXEL_BYTES = 4
    }
}
