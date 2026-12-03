package io.tedd.cmp.hig.glass.overscroll

import android.os.Build
import android.view.ViewConfiguration
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.foundation.rememberPlatformOverscrollFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

internal enum class OverscrollKind { Platform, Stretch }

/** 플랫폼 스트레치는 Android 12(API 31) 부터. */
internal fun overscrollKindFor(sdkInt: Int): OverscrollKind =
    if (sdkInt >= Build.VERSION_CODES.S) OverscrollKind.Platform else OverscrollKind.Stretch

@Composable
internal actual fun glassOverscrollFactory(): OverscrollFactory? = when (overscrollKindFor(Build.VERSION.SDK_INT)) {
    OverscrollKind.Platform -> rememberPlatformOverscrollFactory()
    OverscrollKind.Stretch -> remember { StretchOverscrollFactory(ViewConfiguration.getScrollFriction()) }
}
