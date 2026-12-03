package io.tedd.cmp.hig.components.input

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filter
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.tokens.shape.HigShapes
import io.tedd.cmp.hig.tokens.type.HigTextStyle
import io.tedd.cmp.hig.components.foundation.higDimClickable

/** 텍스트 필드 외관. */
enum class HigTextFieldStyle {
    /** 크롬 없음(목록 행 안에서 사용). */
    Plain,

    /** 헤어라인 테두리의 34pt 둥근 필드(SwiftUI `.roundedBorder`). */
    RoundedBorder,

    /** 인셋 그룹 목록 행(52pt, 그룹 배경, 카드 모양). */
    Grouped,
}

/** 지우기 버튼 노출 시점(UIKit `clearButtonMode`). */
enum class ClearButtonMode { Never, WhileEditing, Always }

internal fun clearButtonVisible(mode: ClearButtonMode, hasText: Boolean, focused: Boolean): Boolean =
    hasText && when (mode) {
        ClearButtonMode.Never -> false
        ClearButtonMode.WhileEditing -> focused
        ClearButtonMode.Always -> true
    }

internal val RoundedFieldHeight = 34.dp
internal val RoundedFieldRadius = 5.dp
internal val RoundedFieldInset = 7.dp
internal val GroupedFieldHeight = 52.dp
internal val GroupedFieldInset = 16.dp

@Composable
internal fun fieldTextStyle(enabled: Boolean, isError: Boolean): TextStyle {
    val colors = HigTheme.colors
    val base = HigTheme.typography[HigTextStyle.Body]
    val c = when {
        !enabled -> colors.tertiaryLabel
        isError -> colors.systemRed
        else -> colors.label
    }
    return base.copy(color = c)
}

@Composable
internal fun fieldSelectionColors(): TextSelectionColors {
    val accent = HigTheme.colors.accent
    return remember(accent) { TextSelectionColors(handleColor = accent, backgroundColor = accent.copy(alpha = 0.3f)) }
}

@Composable
internal fun fieldCursorBrush(): SolidColor {
    val accent = HigTheme.colors.accent
    return remember(accent) { SolidColor(accent) }
}

private fun shapeOf(style: HigTextFieldStyle): Shape =
    if (style == HigTextFieldStyle.Grouped) HigShapes.Card else RoundedCornerShape(RoundedFieldRadius)

/** 필드 외곽: 스타일별 높이·배경·테두리. 오류면 systemRed 1dp 테두리. */
@Composable
internal fun FieldSurface(
    style: HigTextFieldStyle,
    isError: Boolean,
    modifier: Modifier = Modifier,
    multiline: Boolean = false,
    focused: Boolean = false,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = HigTheme.colors
    val hairline = with(LocalDensity.current) { 1f.toDp() }
    val shape = shapeOf(style)
    val error = if (isError && style != HigTextFieldStyle.Plain) Modifier.border(1.dp, colors.systemRed, shape) else Modifier
    val m = when (style) {
        HigTextFieldStyle.Plain -> Modifier
        HigTextFieldStyle.RoundedBorder -> Modifier
            .defaultMinSize(minHeight = RoundedFieldHeight)
            .border(hairline, colors.label.copy(alpha = 0.2f), shape)
            .then(error)
            .padding(horizontal = RoundedFieldInset)
        HigTextFieldStyle.Grouped -> Modifier
            .defaultMinSize(minHeight = GroupedFieldHeight)
            .clip(shape)
            .background(colors.secondarySystemGroupedBackground)
            .then(error)
            .padding(horizontal = GroupedFieldInset)
    }
    Row(
        modifier.then(m).bringIntoViewWhileImeMoves(focused),
        verticalAlignment = if (multiline) Alignment.Top else Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        content = content,
    )
}

/** 입력 + placeholder 박스. */
@Composable
internal fun RowScope.FieldBody(
    showPlaceholder: Boolean,
    placeholder: String?,
    multiline: Boolean = false,
    inner: @Composable () -> Unit,
) {
    Box(Modifier.weight(1f), contentAlignment = if (multiline) Alignment.TopStart else Alignment.CenterStart) {
        if (showPlaceholder && placeholder != null) {
            HigText(
                placeholder,
                color = HigTheme.colors.placeholderText,
                maxLines = if (multiline) Int.MAX_VALUE else 1,
            )
        }
        inner()
    }
}

/** xmark.circle.fill 형태의 지우기 버튼. 터치 영역 36 x 34. */
@Composable
internal fun ClearButton(description: String, onClick: () -> Unit) {
    val disc = HigTheme.colors.tertiaryLabel
    val mark = HigTheme.colors.systemBackground
    Box(
        Modifier
            .size(36.dp, RoundedFieldHeight)
            .higDimClickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(17.dp).drawBehind {
                val r = size.minDimension / 2
                val c = Offset(size.width / 2, size.height / 2)
                drawCircle(disc, r, c)
                val k = r * 0.36f
                val w = r * 0.2f
                drawLine(mark, c + Offset(-k, -k), c + Offset(k, k), w, StrokeCap.Round)
                drawLine(mark, c + Offset(-k, k), c + Offset(k, -k), w, StrokeCap.Round)
            },
        )
    }
}

/**
 * 포커스 중 IME 높이가 바뀔 때마다 테두리·패딩을 포함한 필드 전체를 뷰포트로 끌어온다.
 * 기본 동작은 커서 사각형만 요청하고 IME 애니메이션 전 뷰포트 기준이라 필드 하단 장식이 키보드에 가려진다.
 */
@Composable
private fun Modifier.bringIntoViewWhileImeMoves(focused: Boolean): Modifier {
    val requester = remember { BringIntoViewRequester() }
    val density = LocalDensity.current
    val ime = WindowInsets.ime
    if (focused) {
        LaunchedEffect(Unit) {
            snapshotFlow { ime.getBottom(density) }.filter { it > 0 }.collectLatest { requester.bringIntoView() }
        }
    }
    return bringIntoViewRequester(requester)
}
