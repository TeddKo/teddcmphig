package io.tedd.cmp.hig.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** SF Symbols 굵기에 대응하는 선 두께(24 격자 기준). */
enum class SymbolWeight(val strokeWidth: Float) {
    Regular(1.5f),
    Medium(1.75f),
    Semibold(2f),
    Bold(2.5f),
}

/** SF Symbols 크기 단계에 대응하는 기본 표시 크기. */
enum class SymbolScale(val size: Dp) {
    Small(16.dp),
    Medium(20.dp),
    Large(24.dp),
}

/**
 * 24 격자 선 글리프 데이터. [imageVector] 로 굵기·크기별 [ImageVector] 를 얻는다(캐시됨).
 * 선 색은 검정 고정이며 사용처에서 tint 로 덮는다. [autoMirror] 는 RTL 에서 좌우 반전할 방향성 글리프 표식.
 */
class HigGlyph(
    val name: String,
    private val paths: List<String>,
    val autoMirror: Boolean = false,
    val filled: Boolean = false,
) {
    private val cache = HashMap<Pair<SymbolWeight, SymbolScale>, ImageVector>()

    fun imageVector(weight: SymbolWeight = SymbolWeight.Regular, scale: SymbolScale = SymbolScale.Medium): ImageVector =
        cache.getOrPut(weight to scale) {
            val builder = ImageVector.Builder(
                name = name,
                defaultWidth = scale.size,
                defaultHeight = scale.size,
                viewportWidth = 24f,
                viewportHeight = 24f,
                autoMirror = autoMirror,
            )
            for (d in paths) {
                builder.addPath(
                    pathData = addPathNodes(d),
                    fill = if (filled) SolidColor(Color.Black) else null,
                    stroke = SolidColor(Color.Black),
                    strokeLineWidth = weight.strokeWidth,
                    strokeLineCap = StrokeCap.Round,
                    strokeLineJoin = StrokeJoin.Round,
                )
            }
            builder.build()
        }
}
