package io.tedd.cmp.hig.components.presentation

import androidx.compose.runtime.Immutable
import io.tedd.cmp.hig.components.action.HigButtonRole

/** iOS 26.5 실측(tools/ios-probe `swiftui-alert`/`swiftui-confirmation`, goldens/reports/alert.md). 단위 dp. */
internal object AlertMetrics {
    const val Width = 320f
    const val Radius = 34f
    const val HeaderInset = 30f
    const val HeaderTop = 22f
    const val TitleMessageGap = 7.5f
    const val HeaderBottomWithMessage = 4.3f
    const val HeaderBottomTitleOnly = 10f
    const val ButtonInset = 16f
    const val ButtonGap = 8f
    const val ButtonHeight = 48f
    const val MaxActions = 3
    const val ConfirmationWidth = 240f
    const val ConfirmationSheetWidth = 298.5f
    const val ConfirmationSheetMargin = 8.5f
}

@Immutable
class AlertAction(val title: String, val role: HigButtonRole, val enabled: Boolean, val onClick: () -> Unit)

enum class AlertButtonLayout { Horizontal, Vertical }

/** 2개 = 가로, 1개·3개 이상 = 세로. 가로에서 가장 긴 라벨이 버튼 폭에 안 들어가면(좌우 여백 포함 [buttonWidth] 이내) 세로로 쌓는다. */
internal fun alertButtonLayout(count: Int, widestLabel: Float, buttonWidth: Float, labelInset: Float = 12f): AlertButtonLayout =
    if (count == 2 && widestLabel + 2 * labelInset <= buttonWidth) AlertButtonLayout.Horizontal else AlertButtonLayout.Vertical

/** Cancel 위치: 가로 = 맨 앞(왼쪽), 세로 = 맨 뒤(아래). 나머지는 선언 순서 유지. */
internal fun orderAlertActions(actions: List<AlertAction>, layout: AlertButtonLayout): List<AlertAction> {
    val (cancel, rest) = actions.partition { it.role == HigButtonRole.Cancel }
    return if (layout == AlertButtonLayout.Horizontal) cancel + rest else rest + cancel
}

internal fun requireAlertActionCount(count: Int) =
    require(count <= AlertMetrics.MaxActions) { "HigAlert 버튼은 최대 ${AlertMetrics.MaxActions}개(HIG). 더 필요하면 HigConfirmationDialog 를 쓴다: $count" }

/** 확인 대화상자: 본 카드 행동들과 아래 별도 Cancel. */
internal fun splitConfirmationActions(actions: List<AlertAction>): Pair<List<AlertAction>, AlertAction?> {
    val cancel = actions.lastOrNull { it.role == HigButtonRole.Cancel }
    return actions.filter { it.role != HigButtonRole.Cancel } to cancel
}

/** HIG: 액션 시트는 스크롤하지 않는다. 화면을 넘칠 때만 스크롤을 허용(정보 손실 방지). */
internal fun confirmationNeedsScroll(contentHeight: Float, available: Float): Boolean = contentHeight > available
