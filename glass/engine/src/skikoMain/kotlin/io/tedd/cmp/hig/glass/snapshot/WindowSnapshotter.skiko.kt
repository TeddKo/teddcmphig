package io.tedd.cmp.hig.glass.snapshot

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection

internal actual fun createWindowSnapshotter(context: GraphicsContext): Snapshotter = LayerImageSnapshotter(context)

/**
 * Skia 타깃: 임시 층에 소스를 메인 동기 구간에서 기록하고(숨김 alpha 가 기록에 반영) 이미지 변환만 [Pending.await] 로 미룬다.
 * 층은 결과를 받은 뒤 반납하며 비트맵에 `recycle()` 은 부르지 않는다.
 */
internal class LayerImageSnapshotter(private val context: GraphicsContext) : Snapshotter {
    override fun submit(job: SnapshotJob): Pending {
        val w = (job.window.width * job.scale + 0.5f).toInt().coerceAtLeast(1)
        val h = (job.window.height * job.scale + 0.5f).toInt().coerceAtLeast(1)
        val layer = context.createGraphicsLayer()
        val scale = job.scale
        try {
            layer.record(Density(1f), LayoutDirection.Ltr, IntSize(w, h)) {
                scale(scale, scale, Offset.Zero) { drawSnapshotSources(job) }
            }
        } catch (e: Throwable) {
            context.releaseGraphicsLayer(layer)
            throw e
        }
        val origin = Offset(job.window.left.toFloat(), job.window.top.toFloat())
        return object : Pending {
            override suspend fun await(): Snapshot {
                try {
                    return Snapshot(layer.toImageBitmap(), origin, scale)
                } finally {
                    context.releaseGraphicsLayer(layer)
                }
            }
        }
    }
}
