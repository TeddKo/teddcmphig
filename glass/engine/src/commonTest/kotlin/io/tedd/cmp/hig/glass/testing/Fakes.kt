package io.tedd.cmp.hig.glass.testing

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.Vertices
import androidx.compose.ui.graphics.colorspace.ColorSpace
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import io.tedd.cmp.hig.glass.shape.TileRasterizer
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable

class FakePaint : Paint {
    override var alpha: Float = 1f
    override var isAntiAlias: Boolean = false
    override var color: Color = Color.Unspecified
    override var blendMode: BlendMode = BlendMode.SrcOver
    override var style: PaintingStyle = PaintingStyle.Fill
    override var strokeWidth: Float = 0f
    override var strokeCap: StrokeCap = StrokeCap.Butt
    override var strokeJoin: StrokeJoin = StrokeJoin.Miter
    override var strokeMiterLimit: Float = 4f
    override var filterQuality: FilterQuality = FilterQuality.Low
    override var shader: Shader? = null
    override var colorFilter: ColorFilter? = null
    override var pathEffect: PathEffect? = null
}

class FakeImageBitmap(
    override val width: Int,
    override val height: Int,
    override val config: ImageBitmapConfig = ImageBitmapConfig.Alpha8,
) : ImageBitmap {
    override val colorSpace: ColorSpace get() = ColorSpaces.Srgb
    override val hasAlpha: Boolean get() = true
    override fun readPixels(buffer: IntArray, startX: Int, startY: Int, width: Int, height: Int, bufferOffset: Int, stride: Int) = Unit
    override fun prepareToDraw() = Unit
}

class Affine(var a: Float = 1f, var b: Float = 0f, var c: Float = 0f, var d: Float = 1f, var e: Float = 0f, var f: Float = 0f) {
    fun copy() = Affine(a, b, c, d, e, f)

    fun map(x: Float, y: Float) = Offset(a * x + c * y + e, b * x + d * y + f)

    fun translate(dx: Float, dy: Float) {
        e += a * dx + c * dy
        f += b * dx + d * dy
    }

    fun scale(sx: Float, sy: Float) {
        a *= sx
        b *= sx
        c *= sy
        d *= sy
    }
}

class ImageDraw(
    val image: ImageBitmap,
    val src: IntSize,
    val dstOffset: IntOffset,
    val dstSize: IntSize,
    val paint: Paint,
    val blendMode: BlendMode,
    val color: Color,
    val alpha: Float,
    val transform: Affine = Affine(),
)

class FakeCanvas : Canvas {
    var current = Affine()
    private val stack = ArrayList<Affine>()

    val saveLayerBounds = ArrayList<Rect>()
    val clipRects = ArrayList<Rect>()
    val imageDraws = ArrayList<ImageDraw>()
    var clipPathCount = 0
    var drawPathCount = 0
    var depth = 0
    var maxDepth = 0

    fun reset() {
        saveLayerBounds.clear()
        clipRects.clear()
        imageDraws.clear()
        clipPathCount = 0
        drawPathCount = 0
    }

    override fun save() {
        stack.add(current.copy())
        depth++
        maxDepth = maxOf(maxDepth, depth)
    }

    override fun restore() {
        if (stack.isNotEmpty()) current = stack.removeAt(stack.size - 1)
        depth--
    }

    override fun saveLayer(bounds: Rect, paint: Paint) {
        saveLayerBounds += bounds
        save()
    }

    override fun translate(dx: Float, dy: Float) = current.translate(dx, dy)
    override fun scale(sx: Float, sy: Float) = current.scale(sx, sy)
    override fun rotate(degrees: Float) = Unit
    override fun skew(sx: Float, sy: Float) = Unit
    override fun concat(matrix: Matrix) = Unit

    override fun clipRect(left: Float, top: Float, right: Float, bottom: Float, clipOp: ClipOp) {
        clipRects += Rect(left, top, right, bottom)
    }

    override fun clipPath(path: Path, clipOp: ClipOp) {
        clipPathCount++
    }

    override fun drawLine(p1: Offset, p2: Offset, paint: Paint) = Unit
    override fun drawRect(left: Float, top: Float, right: Float, bottom: Float, paint: Paint) = Unit
    override fun drawRoundRect(left: Float, top: Float, right: Float, bottom: Float, radiusX: Float, radiusY: Float, paint: Paint) = Unit
    override fun drawOval(left: Float, top: Float, right: Float, bottom: Float, paint: Paint) = Unit
    override fun drawCircle(center: Offset, radius: Float, paint: Paint) = Unit
    override fun drawArc(left: Float, top: Float, right: Float, bottom: Float, startAngle: Float, sweepAngle: Float, useCenter: Boolean, paint: Paint) = Unit

    override fun drawPath(path: Path, paint: Paint) {
        drawPathCount++
    }

    override fun drawImage(image: ImageBitmap, topLeftOffset: Offset, paint: Paint) = Unit

    override fun drawImageRect(image: ImageBitmap, srcOffset: IntOffset, srcSize: IntSize, dstOffset: IntOffset, dstSize: IntSize, paint: Paint) {
        imageDraws += ImageDraw(image, srcSize, dstOffset, dstSize, paint, paint.blendMode, paint.color, paint.alpha, current.copy())
    }

    override fun drawPoints(pointMode: PointMode, points: List<Offset>, paint: Paint) = Unit
    override fun drawRawPoints(pointMode: PointMode, points: FloatArray, paint: Paint) = Unit
    override fun drawVertices(vertices: Vertices, blendMode: BlendMode, paint: Paint) = Unit
    override fun enableZ() = Unit
    override fun disableZ() = Unit
}

class ManualDispatcher : CoroutineDispatcher() {
    private val queue = ArrayDeque<Runnable>()
    var running = false
        private set

    val pending: Int get() = queue.size

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        queue.addLast(block)
    }

    fun runOne(): Boolean {
        val task = queue.removeFirstOrNull() ?: return false
        running = true
        try {
            task.run()
        } finally {
            running = false
        }
        return true
    }
}

fun drainAll(vararg dispatchers: ManualDispatcher) {
    var progressed = true
    while (progressed) {
        progressed = false
        for (d in dispatchers) {
            while (d.runOne()) progressed = true
        }
    }
}

class FakeRasterizer(private val worker: ManualDispatcher) : TileRasterizer {
    val sizes = ArrayList<IntSize>()
    var offWorkerCalls = 0
    val calls: Int get() = sizes.size
    var failures = 0

    override fun alpha8(w: Int, h: Int, draw: Canvas.() -> Unit): ImageBitmap {
        if (!worker.running) offWorkerCalls++
        sizes += IntSize(w, h)
        if (failures > 0) {
            failures--
            error("래스터 실패")
        }
        return FakeImageBitmap(w, h)
    }
}

fun withFakeScope(size: Size, canvas: FakeCanvas, block: DrawScope.() -> Unit) {
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, canvas, size, block)
}
