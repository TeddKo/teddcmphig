package io.tedd.cmp.hig.glass.snapshot

import androidx.compose.ui.graphics.GraphicsContext

/** 플랫폼에 맞는 창 스냅샷 제출기. Android 는 Picture·ImageReader 경로에 블러·색 굽기를 감싸고, Skia 타깃은 층 `toImageBitmap` 경로. */
internal expect fun createWindowSnapshotter(context: GraphicsContext): Snapshotter
