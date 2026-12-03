package io.tedd.cmp.hig.glass.snapshot

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.model.RecordingLayerScope

/**
 * 소스 층 [recorded] 를 층 중심 기준 이동·회전·배율·알파 변환으로 재생. 알파가 1 미만일 때만 `saveLayer` 1장.
 * 스냅샷 내용과 33+ 소스 직접 참조가 같은 변환 규약을 쓰도록 한 곳에 둔다.
 */
internal fun DrawScope.drawSourceLayer(recorded: GraphicsLayer, tx: Float, ty: Float, rotationZ: Float, sx: Float, sy: Float, alpha: Float) {
    val size = Size(recorded.size.width.toFloat(), recorded.size.height.toFloat())
    val pivot = Offset(size.width / 2f, size.height / 2f)
    translate(tx, ty) {
        rotate(rotationZ, pivot) {
            scale(sx, sy, pivot) {
                if (alpha >= 1f) {
                    drawLayer(recorded)
                } else {
                    drawIntoCanvas { canvas ->
                        val paint = Paint().apply { this.alpha = alpha }
                        canvas.saveLayer(Rect(Offset.Zero, size), paint)
                        drawLayer(recorded)
                        canvas.restore()
                    }
                }
            }
        }
    }
}

/**
 * 스냅샷 내용 그리기: 창 좌상단을 원점으로 맞추고 base 색 불투명화 뒤 소스 층을 아래부터
 * 누름 진행도 pi 의 층 변환을 적용해 재생. 첫 소스 좌표계를 기준으로 다른 소스는 루트 원점 차이만큼 옮겨 그린다.
 * Press 변형은 소스에 Press 전용 층이 있으면 그 층을 쓴다. 배율 s 는 호출 쪽 캔버스 변환이 담당.
 */
@OptIn(ExperimentalGlassApi::class)
internal fun DrawScope.drawSnapshotSources(job: SnapshotJob) {
    val window = job.window
    translate(-window.left.toFloat(), -window.top.toFloat()) {
        drawRect(job.sources.base, Offset(window.left.toFloat(), window.top.toFloat()), Size(window.width.toFloat(), window.height.toFloat()))
        val layerScope = RecordingLayerScope()
        val layers = job.sources.layers
        val frame = layers.firstOrNull()?.source
        for (layer in layers) {
            layerScope.reset()
            layer.transform?.invoke(layerScope, job.variant.pi)
            val source = layer.source
            val shift = source.offsetFrom(frame)
            translate(shift.x, shift.y) {
                drawSourceLayer(
                    source.layerFor(job.variant.pi >= 1f),
                    layerScope.translationX, layerScope.translationY, layerScope.rotationZ,
                    layerScope.scaleX, layerScope.scaleY, layerScope.alpha,
                )
            }
        }
    }
}
