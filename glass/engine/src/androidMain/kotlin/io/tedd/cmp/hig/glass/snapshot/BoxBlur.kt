package io.tedd.cmp.hig.glass.snapshot

import android.graphics.Bitmap
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.body.androidColorMatrix
import io.tedd.cmp.hig.glass.math.adjustMatrix
import io.tedd.cmp.hig.glass.model.Adjust
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import android.graphics.RenderEffect as AndroidRenderEffect

/** 눌림 중 같은 그리기에서 동기로 블러를 구울 창의 최대 화소 수(배율 적용 후). */
private const val SYNC_BLUR_PIXELS = 120_000L

/**
 * 스냅샷 생성 뒤 색 조정(F6)과 블러(F7)를 한 번 굽는 [Snapshotter] 장식자.
 * 탐침이 [BlurBake.RenderEffect] 를 고르고 31 이상이면 임시 층 `renderEffect` 로, 그 밖에는 메인에서 화소를 되읽어
 * [worker] 에서 CPU 박스 블러를 돌린 뒤 메인에서 비트맵으로 교체한다. 결과는 새 비트맵이고 이전 비트맵은 `recycle()` 하지 않음.
 * 구울 것이 없으면(색 조정 무연산 + 블러 0) 안쪽 결과를 그대로 반환.
 */
@OptIn(ExperimentalGlassApi::class)
internal class BakingSnapshotter(
    private val inner: Snapshotter,
    private val choice: suspend () -> ProbeChoice,
    private val worker: CoroutineDispatcher,
    private val graphicsContext: () -> GraphicsContext?,
) : Snapshotter {
    override fun submit(job: SnapshotJob): Pending {
        val pending = inner.submit(job)
        val adjust = job.variant.key.adjust.takeUnless { it.isNoOp }
        if (adjust == null && !(job.sigmaPx * job.scale > 0f)) return pending
        return object : Pending {
            override suspend fun await(): Snapshot {
                val snap = pending.await()
                val sigma = job.sigmaPx * snap.scale
                val context = graphicsContext()
                return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && context != null && choice().blur == BlurBake.RenderEffect) {
                    bakeWithRenderEffect(snap, adjust, sigma, context)
                } else {
                    bakeOnWorker(snap, adjust, sigma)
                }
            }
        }
    }

    /** 안쪽이 동기로 구울 수 있고 후처리도 작은 창의 CPU 경로일 때만. 31+ 의 RenderEffect 경로와 큰 창은 null. */
    override fun bakeNow(job: SnapshotJob): Snapshot? {
        val adjust = job.variant.key.adjust.takeUnless { it.isNoOp }
        if (adjust == null && !(job.sigmaPx * job.scale > 0f)) return inner.bakeNow(job)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return null
        if (job.window.width.toLong() * job.window.height * job.scale * job.scale > SYNC_BLUR_PIXELS) return null
        val snap = inner.bakeNow(job) ?: return null
        val source = snap.bitmap.asAndroidBitmap()
        val pixels = readPixels(source)
        val baked = bakeCpuInPlace(pixels, source.width, source.height, adjust, job.sigmaPx * snap.scale)
        return Snapshot(argb(source.width, source.height, baked).asImageBitmap(), snap.origin, snap.scale)
    }

    private fun readPixels(source: Bitmap): IntArray {
        val readable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && source.config == Bitmap.Config.HARDWARE) {
            checkNotNull(source.copy(Bitmap.Config.ARGB_8888, false)) { "스냅샷 되읽기 실패" }
        } else {
            source
        }
        val pixels = IntArray(source.width * source.height)
        readable.getPixels(pixels, 0, source.width, 0, 0, source.width, source.height)
        return pixels
    }

    private fun argb(w: Int, h: Int, pixels: IntArray): Bitmap =
        Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { it.setPixels(pixels, 0, w, 0, 0, w, h) }

    private suspend fun bakeOnWorker(snap: Snapshot, adjust: Adjust?, sigma: Float): Snapshot {
        val source = snap.bitmap.asAndroidBitmap()
        val w = source.width
        val h = source.height
        val pixels = readPixels(source)
        val baked = withContext(worker) { bakeCpuInPlace(pixels, w, h, adjust, sigma) }
        return Snapshot(argb(w, h, baked).asImageBitmap(), snap.origin, snap.scale)
    }

    @RequiresApi(Build.VERSION_CODES.S)
    private suspend fun bakeWithRenderEffect(snap: Snapshot, adjust: Adjust?, sigma: Float, context: GraphicsContext): Snapshot {
        val layer = context.createGraphicsLayer()
        try {
            var chain: AndroidRenderEffect? = null
            if (adjust != null) {
                val matrix = androidColorMatrix(adjustMatrix(adjust.brightness, adjust.contrast, adjust.saturation))
                chain = AndroidRenderEffect.createColorFilterEffect(ColorMatrixColorFilter(ColorMatrix(matrix)))
            }
            if (sigma > 0f) {
                val inner = chain
                chain = if (inner == null) {
                    AndroidRenderEffect.createBlurEffect(sigma, sigma, Shader.TileMode.CLAMP)
                } else {
                    AndroidRenderEffect.createBlurEffect(sigma, sigma, inner, Shader.TileMode.CLAMP)
                }
            }
            layer.renderEffect = chain?.asComposeRenderEffect()
            layer.record(Density(1f), LayoutDirection.Ltr, IntSize(snap.bitmap.width, snap.bitmap.height)) {
                drawImage(snap.bitmap)
            }
            return Snapshot(layer.toImageBitmap(), snap.origin, snap.scale)
        } finally {
            context.releaseGraphicsLayer(layer)
        }
    }
}
