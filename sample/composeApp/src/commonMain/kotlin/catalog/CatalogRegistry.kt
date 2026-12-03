package io.tedd.cmp.hig.sample.catalog

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import io.tedd.cmp.hig.components.picker.HigColorWell
import io.tedd.cmp.hig.components.action.HigButton
import io.tedd.cmp.hig.components.action.HigButtonSize
import io.tedd.cmp.hig.components.action.HigButtonStyle
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.selection.HigPageControl
import io.tedd.cmp.hig.components.selection.HigSegmentedControl
import io.tedd.cmp.hig.components.selection.HigSlider
import io.tedd.cmp.hig.components.selection.HigStepper
import io.tedd.cmp.hig.components.selection.HigToggle
import io.tedd.cmp.hig.components.status.HigActivityIndicator
import io.tedd.cmp.hig.components.status.HigActivitySize
import io.tedd.cmp.hig.components.status.HigProgressBar
import io.tedd.cmp.hig.sample.scenes.SceneElement

private val ButtonDemo: @Composable () -> Unit = { CatalogPageLayout(demo = { ButtonPage() }, properties = { PropertyRow("Components") { HigText("A1 A2 A3 A6") } }) }
private val NavigationDemo: @Composable () -> Unit = { CatalogPageLayout(demo = { NavigationCatalogPage() }) }
private val SplitViewDemo: @Composable () -> Unit = { CatalogPageLayout(demo = { SplitViewCatalogPage() }) }
private val TextDemo: @Composable () -> Unit = { CatalogPageLayout(demo = { TextInputDemo() }, properties = { PropertyRow("Components") { HigText("S9 S10 S12") } }) }

/**
 * 컴포넌트 ID -> 카탈로그 페이지. 이후 웨이브가 수정하는 유일한 공유 등록 파일.
 * 등록 줄 추가 방식: 아래 맵에 `"A1" to { ButtonPage() },` 한 줄(페이지는 [CatalogPageLayout] 사용).
 * 미등록 ID 는 "not yet implemented" 자리표시자 페이지가 열린다.
 */
val CatalogRegistry: Map<String, @Composable () -> Unit> = mapOf(
    "F1" to { CatalogPageLayout(demo = { TextCatalogPage() }) },
    "F2" to { CatalogPageLayout(demo = { IconCatalogPage() }) },
    "F3" to { CatalogPageLayout(demo = { LabelCatalogPage() }) },
    "F4" to { CatalogPageLayout(demo = { DividerCatalogPage() }) },
    "F5" to { CatalogPageLayout(demo = { GlassContainerCatalogPage() }) },
    "A1" to ButtonDemo, "A2" to ButtonDemo, "A3" to ButtonDemo, "A6" to ButtonDemo,
    "S1" to { CatalogPageLayout(demo = { ToggleCatalogPage() }) },
    "S2" to { CatalogPageLayout(demo = { CheckboxRadioPage() }) },
    "S3" to { CatalogPageLayout(demo = { CheckboxRadioPage() }) },
    "S4" to { CatalogPageLayout(demo = { SliderCatalogPage() }) },
    "S5" to { CatalogPageLayout(demo = { SliderCatalogPage() }) },
    "S6" to { CatalogPageLayout(demo = { StepperPage() }) },
    "S7" to { CatalogPageLayout(demo = { SegmentedCatalogPage() }) },
    "S8" to { CatalogPageLayout(demo = { PageControlPage() }) },
    "S9" to TextDemo, "S10" to TextDemo, "S12" to TextDemo,
    "S13" to { WheelPickerPage() },
    "T1" to { CatalogPageLayout(demo = { StatusCatalogPage() }) },
    "T2" to { CatalogPageLayout(demo = { StatusCatalogPage() }) },
    "T3" to { CatalogPageLayout(demo = { StatusCatalogPage() }) },
    "T4" to { CatalogPageLayout(demo = { StatusCatalogPage() }) },
    "T5" to { CatalogPageLayout(demo = { StatusCatalogPage() }) },
    "L1" to { ListCatalogPage() },
    "L2" to { ListCatalogPage() },
    "L3" to { ListCatalogPage() },
    "L4" to { ListCatalogPage() },
    "P6" to { CatalogPageLayout(demo = { SheetPage() }) },
    "S11" to { CatalogPageLayout(demo = { SearchFieldPage() }) },
    "P3" to { CatalogPageLayout(demo = { PresentationCatalogPage() }) },
    "P4" to { CatalogPageLayout(demo = { PresentationCatalogPage() }) },
    "P5" to { CatalogPageLayout(demo = { PresentationCatalogPage() }) },
    "A4" to { CatalogPageLayout(demo = { MenuCatalogPage() }) },
    "A5" to { CatalogPageLayout(demo = { MenuCatalogPage() }) },
    "P1" to { CatalogPageLayout(demo = { MenuCatalogPage() }) },
    "P2" to { CatalogPageLayout(demo = { MenuCatalogPage() }) },
    "S14" to { DatePickerPage() },
    "S15" to { DatePickerPage() },
    "S16" to { CatalogPageLayout(demo = { ColorPickerCatalogPage() }) },
    "F6" to NavigationDemo, "F7" to NavigationDemo, "F8" to NavigationDemo, "N1" to NavigationDemo,
    "L5" to { RefreshCatalogPage() },
    "N2" to { ToolbarCatalogPage() },
    "N3" to { TabBarCatalogPage() },
    "N4" to SplitViewDemo, "N5" to SplitViewDemo,
    "N6" to { CatalogPageLayout(demo = { AdaptiveTabViewCatalogPage() }) },
)

private fun SceneElement.str(key: String): String? = params[key] as? String

/**
 * scene json 의 `component` 값 -> 렌더러(골든 비교용). 등록 줄 예: `"toggle" to { Toggle(it) },`.
 * 미등록 component 는 요소 frame 만 테두리 상자로 그린다.
 */
val SceneComponentRegistry: Map<String, @Composable (SceneElement) -> Unit> = mapOf(
    "button" to { e ->
        HigButton(
            e.str("title") ?: "Button", {},
            style = HigButtonStyle.entries.firstOrNull { it.name.equals(e.str("style"), true) } ?: HigButtonStyle.Filled,
            size = HigButtonSize.entries.firstOrNull { it.name.equals(e.str("size"), true) } ?: HigButtonSize.Medium,
        )
    },
    "toggle" to { e -> HigToggle(e.params["checked"] as? Boolean ?: false, {}) },
    "slider" to { e -> HigSlider((e.params["value"] as? Double)?.toFloat() ?: 0f, {}) },
    "segmented" to { e ->
        val items = (e.params["items"] as? List<*>)?.map { it.toString() } ?: listOf("One", "Two", "Three")
        HigSegmentedControl((e.params["selected"] as? Double)?.toInt() ?: 0, {}) { items.forEach { segment(it) } }
    },
    "stepper" to { HigStepper(5, {}, 0..10) },
    "pagecontrol" to { e ->
        HigPageControl((e.params["pages"] as? Double)?.toInt() ?: 5, (e.params["current"] as? Double)?.toInt() ?: 0, null)
    },
    "progress" to { e -> HigProgressBar((e.params["value"] as? Double)?.toFloat(), Modifier.fillMaxWidth()) },
    "colorwell" to { e ->
        val c = (e.params["color"] as? List<*>)?.mapNotNull { (it as? Double)?.toFloat() } ?: listOf(0.2f, 0.78f, 0.35f, 1f)
        HigColorWell(Color(c[0], c[1], c[2], c.getOrElse(3) { 1f }), {}, supportsOpacity = e.params["supportsAlpha"] as? Boolean ?: true)
    },
    "indicator" to { e -> HigActivityIndicator(size = if (e.str("size") == "large") HigActivitySize.Large else HigActivitySize.Regular) },
)
