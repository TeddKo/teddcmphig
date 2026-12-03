package io.tedd.cmp.hig.glass.snapshot

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.GraphicsContext
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection

internal actual fun createWindowSnapshotter(context: GraphicsContext): Snapshotter = LayerImageSnapshotter(context)

/**
 * Skia 타깃: 임시 층에 소스를 메인 동기 구간에서 기록하고 이미지 변환만 [Pending.await] 로 미룬다.
 * 중첩 층의 알파·효과는 기록 시점이 아니라 변환(래스터) 시점 값으로 그려지므로, 멤버 숨김은 변환 동안에도 유지한다. 숨기지 않으면 멤버 렌즈 셰이더가 CPU 로 한 번 더 돌아 메인 스레드를 수백 ms 점유한다. 변환은 중단 지점 없이 끝나는 동기 래스터라 숨김이 프레임 그리기로 새지 않는다.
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
                    val hide = job.hideSource
                    val bitmap = if (hide != null) hide.hideMembers(suppressEffects = true) { layer.toImageBitmap() } else layer.toImageBitmap()
                    return Snapshot(bitmap, origin, scale)
                } finally {
                    context.releaseGraphicsLayer(layer)
                }
            }
        }
    }
}
