package io.tedd.cmp.hig.glass.model

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.source.GlassSource

/** 소스 한 층과 누름 진행도 π 별 추가 변환. */
@ExperimentalGlassApi
@Immutable
class SourceLayer(val source: GlassSource, val transform: (GraphicsLayerScope.(pi: Float) -> Unit)?)

/** 글래스 배경 소스 목록(아래부터)과 스냅샷 불투명화 색. */
@ExperimentalGlassApi
@Immutable
class GlassSources(val layers: List<SourceLayer>, val base: Color)
