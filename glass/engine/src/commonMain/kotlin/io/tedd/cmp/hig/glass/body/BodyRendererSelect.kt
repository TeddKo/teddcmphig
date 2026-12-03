package io.tedd.cmp.hig.glass.body

import androidx.compose.ui.graphics.GraphicsContext
import io.tedd.cmp.hig.glass.shape.CornerMaskCache

/**
 * 노드 attach 때 한 번 부르는 본체 렌더러 선택. Android 33+ 와 Skia 타깃은 R-Shader, 그 미만 Android 는 R-Snapshot(고리·팔).
 * 플랜의 무인자 시그니처와 달리 효과 층 생성에 [context], 코너 마스크 셰이더 입력에 [masks] 가 필요해 둘을 받는다.
 */
internal expect fun selectBodyRenderer(context: GraphicsContext, masks: CornerMaskCache): GlassBodyRenderer

/** 렌즈 출력이 GL·스냅샷 경로(Android API 33 미만)라 놓는 순간 렌즈가 필을 덮는 빈 프레임이 생겨 렌즈 알파 교차 페이드가 필요한지 여부. AGSL·Skia 경로는 false. */
@io.tedd.cmp.hig.glass.ExperimentalGlassApi
expect val glassLensFadeCrossover: Boolean
