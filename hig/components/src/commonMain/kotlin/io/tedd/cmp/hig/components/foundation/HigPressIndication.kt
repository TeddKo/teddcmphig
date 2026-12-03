package io.tedd.cmp.hig.components.foundation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.launch

private const val HighlightFadeMs = 250

/** 눌림 시 아이콘/텍스트 버튼 내용을 흐리게 하는 불투명도(HigButton Plain 과 동일). */
private const val DimmedAlpha = 0.2f

/**
 * iOS 식 눌림 표시. 물결 없이, 눌린 즉시 노드 경계 안 내용 뒤에 `systemGray4` 면을 깔고 뗄 때 페이드 아웃한다.
 * UIKit 셀 하이라이트처럼 글자·아이콘은 면 위에 그대로 보인다.
 * 모양은 상위 `clip(shape)` 가 정하고 바탕색은 그보다 바깥에 둔다 -> `.clip(shape).background(...).clickable(...)` 순서.
 */
object HigPressIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = PressNode(interactionSource)

    override fun equals(other: Any?): Boolean = other === HigPressIndication
    override fun hashCode(): Int = -1

    private class PressNode(private val source: InteractionSource) :
        Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {
        private val alpha = Animatable(0f)

        override fun onAttach() {
            coroutineScope.launch {
                source.interactions.collect {
                    when (it) {
                        is PressInteraction.Press -> launch { alpha.snapTo(1f) }
                        is PressInteraction.Release, is PressInteraction.Cancel ->
                            launch { alpha.animateTo(0f, tween(HighlightFadeMs)) }
                        else -> Unit
                    }
                }
            }
        }

        override fun ContentDrawScope.draw() {
            val a = alpha.value
            if (a > 0f) drawRect(currentValueOf(LocalHigColors).systemGray4, alpha = a)
            drawContent()
        }
    }
}

/**
 * 아이콘/텍스트 버튼용 클릭. 물결 대신 눌린 동안 내용만 흐려진다(iOS Plain 버튼).
 * 내용 모양을 따로 자르지 않으므로 clip 불필요.
 */
fun Modifier.higDimClickable(
    enabled: Boolean = true,
    onClickLabel: String? = null,
    role: Role? = Role.Button,
    debounce: Boolean = false,
    onClick: () -> Unit,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val a by animateFloatAsState(if (pressed && enabled) DimmedAlpha else 1f, tween(if (pressed) 100 else 400), label = "pressDim")
    clickable(source, indication = null, enabled = enabled, onClickLabel = onClickLabel, role = role, onClick = if (debounce) ({ if (HigClickGate.Shared.accept()) onClick() }) else onClick)
        .graphicsLayer { alpha = a }
}
