package io.tedd.cmp.hig.components.foundation

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.NonSkippableComposable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.semantics
import io.tedd.cmp.hig.glass.source.GlassSource
import io.tedd.cmp.hig.tokens.color.higColors

/** 스크림 불투명도. Alert/ConfirmationDialog 는 라이트 20% · 다크 40%. */
data class ScrimSpec(val lightAlpha: Float, val darkAlpha: Float) {
    companion object {
        val Dialog = ScrimSpec(0.20f, 0.40f)
    }
}

/** 오버레이 콘텐츠 수신자. [isTopmost] 가 false 면 그 위에 다른 오버레이가 떠 있다. */
@Stable
interface OverlayScope : BoxScope {
    val isTopmost: Boolean
}

private class OverlayScopeImpl(box: BoxScope, override val isTopmost: Boolean) : OverlayScope, BoxScope by box

internal class OverlayEntry {
    var scrim by mutableStateOf<ScrimSpec?>(null)
    var dismissOnScrimTap by mutableStateOf(true)
    var imePadding by mutableStateOf(true)
    var glassTint by mutableStateOf<HigGlassTint>(HigGlassTint.Default)
    var onDismissRequest by mutableStateOf({})
    var content by mutableStateOf<@Composable OverlayScope.() -> Unit>({})
}

/**
 * [HigTheme] 루트에 놓이는 같은 창 오버레이 레이어(Alert/Menu/Sheet/Popover 용). z 순서 = 등록 순서.
 * 오버레이가 하나라도 있으면 아래 앱 콘텐츠는 접근성·포커스에서 빠진다(모달). 컴포넌트는 [HigOverlay] 로 등록한다.
 */
@Stable
class HigOverlayHost internal constructor() {
    internal val entries: SnapshotStateList<OverlayEntry> = androidx.compose.runtime.mutableStateListOf()
    val hasOverlay: Boolean get() = entries.isNotEmpty()

    /** 최상단 스크림 오버레이의 불투명도. 글래스가 읽는 백드롭에 스크림이 포함되도록 [HigTheme] 이 소스 안에 그린다. */
    internal fun scrimAlpha(dark: Boolean): Float =
        maxOf(entries.lastOrNull { it.scrim != null }?.scrim?.let { if (dark) it.darkAlpha else it.lightAlpha } ?: 0f, externalScrims.lastOrNull()?.invoke() ?: 0f)

    /** 시트처럼 높이에 따라 스크림이 변하는 오버레이가 등록하는 불투명도 공급자(그리기 단계에서 읽어 지연이 없다). */
    internal val layers: SnapshotStateList<RootLayerEntry> = androidx.compose.runtime.mutableStateListOf()

    internal val externalScrims: SnapshotStateList<() -> Float> = androidx.compose.runtime.mutableStateListOf()
}

internal class RootLayerEntry {
    var glassTint by mutableStateOf<HigGlassTint>(HigGlassTint.Default)
    var content by mutableStateOf<@Composable () -> Unit>({})
    var refresh by mutableIntStateOf(0)
}

/**
 * 루트 레이어 콘텐츠의 재구성 신호. 값이 바뀌면 정적 로컬이라 하위 전체가 건너뜀 없이 다시 실행되며 상태는 유지된다.
 * 호출부가 넘긴 람다는 같은 인스턴스로 재사용되어 다른 컴포지션에서는 갱신이 전달되지 않기 때문에 바 재구성마다 올린다.
 */
private val LocalRootLayerRefresh = staticCompositionLocalOf { 0 }

val LocalOverlayHost = staticCompositionLocalOf<HigOverlayHost?> { null }

/**
 * [visible] 동안 오버레이를 등록한다. 스크림 탭/뒤로가기/Esc 는 최상단 항목의 [onDismissRequest] 만 호출.
 * 등록 해제는 즉시이므로 퇴장 애니메이션이 필요한 컴포넌트는 애니메이션이 끝난 뒤 [visible] 을 내린다.
 * 내용은 [HigTheme] 의 엘리베이티드 색과 오버레이 백드롭을 받고, 호출 측의 [LocalHigGlassTint] 를 단계로 정규화해 이어받는다(호스트가 값을 잡아 다시 제공하며, 같은 단계 안의 값 변화는 재구성을 일으키지 않는다).
 */
@Composable
fun HigOverlay(
    visible: Boolean,
    onDismissRequest: () -> Unit,
    scrim: ScrimSpec? = ScrimSpec.Dialog,
    dismissOnScrimTap: Boolean = true,
    imePadding: Boolean = true,
    content: @Composable OverlayScope.() -> Unit,
) {
    val host = checkNotNull(LocalOverlayHost.current) { "HigOverlay 는 HigTheme 안에서만 쓸 수 있다" }
    val entry = remember { OverlayEntry() }
    val glassTint = HigGlassTint.Amount(LocalHigGlassTint.current.step / GlassTintSteps.toFloat())
    SideEffect {
        entry.glassTint = glassTint
        entry.scrim = scrim
        entry.dismissOnScrimTap = dismissOnScrimTap
        entry.imePadding = imePadding
        entry.onDismissRequest = onDismissRequest
        entry.content = content
    }
    DisposableEffect(visible, host) {
        if (visible) host.entries += entry
        onDispose { host.entries -= entry }
    }
}

/**
 * [visible] 동안 창 전체 크기의 비모달 레이어에 [content] 를 그린다(스크림·접근성 차단·터치 가로채기 없음).
 * 호출 측의 [LocalHigGlassTint] 는 [HigOverlay] 와 같이 단계로 정규화해 이어받으며, 호스트 수준에서 그려지는 [content] 에 다시 제공한다.
 * 레이어 노드가 창 전체를 덮으므로 앱 패딩 밖(시스템 인셋 영역)의 콘텐츠도 터치를 받는다. [HigTheme] 밖이면 아무것도 하지 않는다.
 */
@Composable
@NonSkippableComposable
internal fun HigRootLayer(visible: Boolean, content: @Composable () -> Unit) {
    val host = LocalOverlayHost.current ?: return
    val entry = remember { RootLayerEntry() }
    val glassTint = HigGlassTint.Amount(LocalHigGlassTint.current.step / GlassTintSteps.toFloat())
    SideEffect { entry.glassTint = glassTint; entry.content = content; entry.refresh++ }
    DisposableEffect(visible, host) {
        if (visible) host.layers += entry
        onDispose { host.layers -= entry }
    }
}

@Composable
internal fun RootLayers(host: HigOverlayHost, source: GlassSource) {
    CompositionLocalProvider(LocalGlassSource provides source) {
        for (entry in host.layers.toList()) key(entry) { Box(Modifier.fillMaxSize()) { CompositionLocalProvider(LocalRootLayerRefresh provides entry.refresh, LocalHigGlassTint provides entry.glassTint) { entry.content() } } }
    }
}

@Composable
internal fun OverlayLayer(host: HigOverlayHost, source: GlassSource) {
    val entries = host.entries
    HigBackHandler(enabled = entries.isNotEmpty()) { entries.lastOrNull()?.onDismissRequest?.invoke() }

    val base = HigTheme.colors
    val accent = LocalHigAccent.current
    val acc = HigTheme.accessibility
    val elevated = remember(base.isDark, acc.increaseContrast, accent) {
        higColors(base.isDark, acc.increaseContrast, elevated = true, accent = accent)
    }
    CompositionLocalProvider(
        LocalHigColors provides elevated,
        LocalHigElevated provides true,
        LocalHigBackground provides elevated.systemBackground,
        LocalHigContentColor provides elevated.label,
        LocalGlassSource provides source,
    ) {
        for (entry in entries.toList()) key(entry) {
            val top = entry === entries.lastOrNull()
            val focus = remember { FocusRequester() }
            LaunchedEffect(top) { if (top) runCatching { focus.requestFocus() } }
            Box(
                Modifier.fillMaxSize()
                    .higEscapeBack(top) { entry.onDismissRequest() }
                    .then(if (top) Modifier.semantics { isTraversalGroup = true } else Modifier.clearAndSetSemantics { })
                    .focusProperties { canFocus = top; onEnter = { if (!top) cancelFocusChange() } }
                    .focusRequester(focus)
                    .focusGroup()
                    .then(if (entry.imePadding) Modifier.imePadding() else Modifier),
            ) {
                Box(
                    Modifier.fillMaxSize()
                        .pointerInput(top, entry.dismissOnScrimTap) {
                            detectTapGestures { if (top && entry.dismissOnScrimTap) entry.onDismissRequest() }
                        },
                )
                CompositionLocalProvider(LocalHigGlassTint provides entry.glassTint) { entry.content(OverlayScopeImpl(this, top)) }
            }
        }
    }
}
