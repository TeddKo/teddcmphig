package io.tedd.cmp.hig.components.adaptive

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/** iOS `UserInterfaceSizeClass`(가로) 대응. */
enum class HigSizeClass { Compact, Regular }

object HigSizeClassMetrics {
    /** 가로 600dp 이상 Regular. iPad 전체 화면(820 이상)은 Regular, iPhone 세로(402)는 Compact 로 실측 확인, 경계값은 미실측(Material 관례). */
    const val RegularMinWidth = 600f
}

fun higSizeClass(widthDp: Float): HigSizeClass =
    if (widthDp >= HigSizeClassMetrics.RegularMinWidth) HigSizeClass.Regular else HigSizeClass.Compact

val LocalHigSizeClass = staticCompositionLocalOf { HigSizeClass.Compact }

/** 이 컨테이너 폭으로 [LocalHigSizeClass] 를 계산해 [content] 에 공급한다. */
@Composable
fun ProvideHigSizeClass(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    BoxWithConstraints(modifier) {
        CompositionLocalProvider(LocalHigSizeClass provides higSizeClass(maxWidth.value), content = content)
    }
}
