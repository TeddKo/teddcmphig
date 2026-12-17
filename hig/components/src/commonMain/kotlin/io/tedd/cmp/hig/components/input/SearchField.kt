package io.tedd.cmp.hig.components.input

import io.tedd.cmp.hig.components.foundation.higDebounceClickable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigGlassShape
import io.tedd.cmp.hig.components.foundation.HigIcon
import io.tedd.cmp.hig.components.foundation.HigGlassTint
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigGlassTint
import io.tedd.cmp.hig.components.presentation.higPanel
import io.tedd.cmp.hig.tokens.material.HigMaterial
import io.tedd.cmp.hig.icons.HigIcons
import io.tedd.cmp.hig.tokens.motion.HigDurations

/** 검색창 외관. */
enum class HigSearchFieldStyle {
    /** iOS 26 UISearchBar: 글래스 캡슐(높이 44), 취소는 별도 원형 글래스 버튼. */
    Glass,

    /** 글래스 없는 채움 캡슐(높이 36, UISearchTextField 크기). 콘텐츠 안·불투명 배경 위 용. */
    Fill,
}

internal val SearchGlassHeight = 44.dp
internal val SearchFillHeight = 36.dp

/**
 * 검색창(UISearchBar / SwiftUI `.searchable` 의 필드). 필드만 그리며 배치는 내비 바·탭 바 슬롯의 몫.
 *
 * [active] 는 호출부가 소유한다: 필드를 누르면 `onActiveChange(true)`, 활성이 되면 포커스를 요청하고 비활성이 되면 해제한다.
 * 비활성 중 포커스는 크기 0 의 받침 노드가 가진다: API 27 이하는 포커스 해제 직후·시작 시 첫 포커스 가능 노드로 포커스를 되돌리므로, 받침을 첫 노드로 두어 텍스트 필드가 포커스·키보드를 되가져가 재활성되는 것을 막는다.
 * 활성 중에는 오른쪽에서 원형 취소 버튼이 크기를 유지한 채 슬라이드·페이드 인하고 필드가 그만큼 줄며(0.383s ease-in-out, iOS 26.5 실측), 취소는 쿼리를 비우고 비활성화한다.
 * iOS 26 의 취소는 글자가 아닌 xmark 원형 버튼이라 [cancelLabel] 은 접근성 라벨로만 쓴다(지역화는 호출부).
 *
 * @param onSubmit 키보드 검색 동작(현재 쿼리 그대로 전달).
 * @param glassTint 검색창 글래스([HigSearchFieldStyle.Glass])에 적용하고 필드 내부 하위 트리에 [LocalHigGlassTint] 로 제공하는 틴트 강도. 글래스가 없는 [HigSearchFieldStyle.Fill] 은 영향이 없다.
 */
@Composable
fun HigSearchField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    placeholder: String = "Search",
    active: Boolean = false,
    onActiveChange: (Boolean) -> Unit = {},
    onSubmit: (String) -> Unit = {},
    cancelLabel: String = "Cancel",
    clearLabel: String = "Clear text",
    style: HigSearchFieldStyle = HigSearchFieldStyle.Glass,
    glassTint: HigGlassTint = HigTheme.glassTint,
) = CompositionLocalProvider(LocalHigGlassTint provides glassTint) {
    SearchFieldContent(state, modifier, placeholder, active, onActiveChange, onSubmit, cancelLabel, clearLabel, style)
}

/** 틴트 강도 인자가 없는 0.2.x 바이너리 호환 시그니처. */
@Deprecated("glassTint 인자를 받는 HigSearchField 를 사용", level = DeprecationLevel.HIDDEN)
@Composable
fun HigSearchField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    placeholder: String = "Search",
    active: Boolean = false,
    onActiveChange: (Boolean) -> Unit = {},
    onSubmit: (String) -> Unit = {},
    cancelLabel: String = "Cancel",
    clearLabel: String = "Clear text",
    style: HigSearchFieldStyle = HigSearchFieldStyle.Glass,
) = HigSearchField(state, modifier, placeholder, active, onActiveChange, onSubmit, cancelLabel, clearLabel, style, HigTheme.glassTint)

@Composable
private fun SearchFieldContent(
    state: TextFieldState,
    modifier: Modifier,
    placeholder: String,
    active: Boolean,
    onActiveChange: (Boolean) -> Unit,
    onSubmit: (String) -> Unit,
    cancelLabel: String,
    clearLabel: String,
    style: HigSearchFieldStyle,
) {
    val colors = HigTheme.colors
    val motion = HigTheme.motion
    val focus = remember { FocusRequester() }
    val sink = remember { FocusRequester() }
    val currentActive by rememberUpdatedState(active)
    val currentOnActive by rememberUpdatedState(onActiveChange)

    LaunchedEffect(active) { if (active) runCatching { focus.requestFocus() } else sink.requestFocus() }

    val slotState = animateFloatAsState(
        if (active) 1f else 0f,
        if (motion.reduceMotion) snap() else tween(SearchCancelMillis, easing = HigDurations.EaseInOutEasing),
        label = "searchCancelSlot",
    )
    val slot by slotState
    val activeState = rememberUpdatedState(active)
    val cancelFade = remember(slotState, activeState) { val block: GraphicsLayerScope.() -> Unit = { alpha = searchCancelNodeAlpha(activeState.value, slotState.value) }; block }
    val cancelSource = remember { MutableInteractionSource() }
    val cancelPressed by cancelSource.collectIsPressedAsState()
    val height = if (style == HigSearchFieldStyle.Glass) SearchGlassHeight else SearchFillHeight
    val cancelSize = minOf(SearchCancelSizeDp.dp, height)
    val fieldModifier = when (style) {
        HigSearchFieldStyle.Glass -> Modifier.higPanel(HigGlassShape.Capsule, HigMaterial.GlassSearch, hideOwnContent = true)
        HigSearchFieldStyle.Fill -> Modifier.background(colors.secondaryFill, RoundedCornerShape(percent = 50))
    }

    Row(modifier.fillMaxWidth().height(height), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(0.dp).focusRequester(sink).focusable())
        Box(Modifier.weight(1f).height(height).then(fieldModifier).padding(start = 14.dp, end = 6.dp), contentAlignment = Alignment.CenterStart) {
            HigTextField(
                state,
                Modifier.focusRequester(focus).pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        if (!currentActive) currentOnActive(true)
                    }
                },
                placeholder = placeholder,
                style = HigTextFieldStyle.Plain,
                clearButton = ClearButtonMode.Never,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                onSubmit = { searchSubmit(state, onSubmit); sink.requestFocus() },
                leading = { HigIcon(HigIcons.Search, contentDescription = null, size = 17.dp, tint = colors.label) },
                trailing = { SearchClearButton(clearLabel, searchClearVisible(state.text.isNotEmpty()), motion.reduceMotion) { searchClear(state) } },
            )
        }
        if (slot > 0.001f) {
            Box(Modifier.width((cancelSize + SearchCancelGapDp.dp) * slot)) {
                Box(
                    Modifier.align(Alignment.CenterStart).wrapContentWidth(Alignment.Start, unbounded = true)
                        .offset { IntOffset(searchCancelOffsetDp(slot).dp.roundToPx(), 0) }
                        .padding(start = SearchCancelGapDp.dp).size(cancelSize)
                        .higPanel(HigGlassShape.Circle, HigMaterial.GlassSearch, cancelFade, hideOwnContent = true)
                        .higDebounceClickable(cancelSource, indication = null, role = Role.Button) {
                            searchCancel(state, onActiveChange)
                        }
                        .semantics { contentDescription = cancelLabel },
                    contentAlignment = Alignment.Center,
                ) { HigIcon(HigIcons.Close, contentDescription = null, size = cancelSize * SearchCancelIconRatio, tint = colors.label.copy(alpha = searchCancelGlyphAlpha(active, cancelPressed))) }
            }
        }
    }
}

private const val SearchCancelMillis = 383

/** 취소 원 지름 대비 xmark 크기(44 원에 30). 원 지름은 검색창 높이를 넘지 않아 Fill(36) 에서도 정원. */
private const val SearchCancelIconRatio = 30f / 44f

/**
 * xmark.circle.fill 지우기 버튼(label 색 원 17pt, x 는 원을 뚫은 투명 형태 — iOS 26.5 실측 검정 원 + 흰 x). 터치 영역 34 x 44 를 항상 차지하고 [visible] 에 따라 페이드·스케일로 나타나 레이아웃이 움직이지 않는다.
 */
@Composable
private fun SearchClearButton(description: String, visible: Boolean, reduceMotion: Boolean, onClick: () -> Unit) {
    val disc = HigTheme.colors.label
    val show by animateFloatAsState(
        if (visible) 1f else 0f,
        if (reduceMotion) snap() else tween(HigDurations.Default, easing = HigDurations.DefaultEasing),
        label = "searchClearShow",
    )
    Box(
        Modifier.size(34.dp, 44.dp)
            .clickable(remember { MutableInteractionSource() }, indication = null, enabled = visible, role = Role.Button, onClick = onClick)
            .semantics { if (visible) contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(17.dp)
                .graphicsLayer {
                    compositingStrategy = CompositingStrategy.Offscreen
                    alpha = show
                    scaleX = 0.8f + 0.2f * show
                    scaleY = 0.8f + 0.2f * show
                }
                .drawBehind {
                    val r = size.minDimension / 2
                    val c = Offset(size.width / 2, size.height / 2)
                    drawCircle(disc, r, c)
                    val k = r * 0.36f
                    val w = r * 0.2f
                    drawLine(disc, c + Offset(-k, -k), c + Offset(k, k), w, StrokeCap.Round, blendMode = BlendMode.Clear)
                    drawLine(disc, c + Offset(-k, k), c + Offset(k, -k), w, StrokeCap.Round, blendMode = BlendMode.Clear)
                },
        )
    }
}
