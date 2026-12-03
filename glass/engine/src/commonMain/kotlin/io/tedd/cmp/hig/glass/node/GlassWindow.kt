package io.tedd.cmp.hig.glass.node

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import io.tedd.cmp.hig.glass.model.GlassSpec
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.snapshot.GlassWindowHold
import io.tedd.cmp.hig.glass.snapshot.GlassWindowState
import io.tedd.cmp.hig.glass.snapshot.createWindowSnapshotter

/** 창 단위 상태 제공 지점. 제공자가 없으면 글래스는 각자 독립 창으로 동작한다. */
@ExperimentalGlassApi
val LocalGlassWindowState = staticCompositionLocalOf<GlassWindowState?> { null }

/** 창 단위 상태(홀더 수·스냅샷 큐·공유 캐시)를 만들어 기억. */
@ExperimentalGlassApi
@Composable
fun rememberGlassWindowState(): GlassWindowState {
    val context = LocalGraphicsContext.current
    val scope = rememberCoroutineScope()
    return remember(context, scope) { GlassWindowState(createWindowSnapshotter(context), scope) }
}

/** 하위 트리의 글래스들이 하나의 창 상태를 공유하게 한다. 루트에서 한 번 호출. */
@ExperimentalGlassApi
@Composable
fun ProvideGlassWindow(content: @Composable () -> Unit) {
    val window = rememberGlassWindowState()
    CompositionLocalProvider(LocalGlassWindowState provides window, content = content)
}

/**
 * 컨트롤 하나의 홀드 핸들. `Modifier.glass(hold = …)` 로 연결하면 노드가 attach 때 자기 멤버 소스·export 를 등록한다.
 * 누를 때 `press()`, 놓은 뒤 정착 애니가 끝난 뒤(또는 취소·dispose) 받은 토큰의 `release()` 를 부른다.
 */
@ExperimentalGlassApi
@Composable
fun rememberGlassWindowHold(): GlassWindowHold {
    val window = LocalGlassWindowState.current ?: rememberGlassWindowState()
    return remember(window) { GlassWindowHold(window) }
}

/**
 * 형상 범위 사전 생성. [specs] 각각이 [sizes] 에서 쓰는 코너 마스크·그림자·림 키를 한 번 요청한다(래스터는 워커).
 * 연속으로 변하는 형상(시트 반경 등)이 드래그 중 새 키를 만들지 않게 한다. 인자가 바뀔 때만 다시 요청한다.
 */
@ExperimentalGlassApi
@Composable
fun PrewarmGlassShapes(hold: GlassWindowHold?, specs: List<GlassSpec>, sizes: List<Size>) {
    val window = hold?.windowState ?: LocalGlassWindowState.current ?: return
    val density = LocalDensity.current.density
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    LaunchedEffect(window, specs, sizes, density, rtl) {
        for (size in sizes) window.prewarm(specs, size, density, rtl)
    }
}
