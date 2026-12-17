package io.tedd.cmp.hig.sample.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigGlassTint
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.list.HigList
import io.tedd.cmp.hig.components.list.HigListRow
import io.tedd.cmp.hig.components.list.HigSectionScope
import io.tedd.cmp.hig.components.list.RowAccessory
import io.tedd.cmp.hig.components.selection.HigSegmentedControl
import io.tedd.cmp.hig.components.selection.HigSlider
import kotlin.math.roundToInt
import io.tedd.cmp.hig.tokens.a11y.HigContentSize
import io.tedd.cmp.hig.tokens.type.HigTextStyle

/** 전역 설정: 다크, RTL, Dynamic Type 12단, 액센트 5색, Liquid Glass 틴트 강도, 투명도·모션·대비 강제. 홈과 같은 [HigList] 섹션 형식. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(settings: CatalogSettings, onBack: () -> Unit) {
    val c = HigTheme.colors
    val tintAmount = settings.glassTintAmount ?: when (val t = HigTheme.glassTint) { is HigGlassTint.Amount -> t.value }
    Column(Modifier.fillMaxSize()) {
        CatalogHeader("Settings", onBack)
        HigList(Modifier.fillMaxWidth().weight(1f)) {
            section("Appearance") {
                row {
                    HigSegmentedControl(settings.themeMode, { settings.themeMode = it }, Modifier.fillMaxWidth().padding(12.dp)) {
                        segment("System"); segment("Light"); segment("Dark")
                    }
                }
                switchRow("Right to left", settings.rtl) { settings.rtl = it }
            }
            section("Dynamic Type") {
                row {
                    FlowRow(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip("System", settings.contentSize == null) { settings.contentSize = null }
                        for (size in HigContentSize.entries) Chip(size.name, settings.contentSize == size) { settings.contentSize = size }
                    }
                }
            }
            section("Accent") {
                row {
                    FlowRow(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CatalogSettings.Accents.forEachIndexed { i, (name, color) ->
                            val selected = settings.accentIndex == i
                            Box(
                                Modifier.size(44.dp).clip(CircleShape).selectable(selected, role = Role.RadioButton) { settings.accentIndex = i }.padding(6.dp)
                                    .then(if (selected) Modifier.border(2.dp, c.label, CircleShape) else Modifier)
                                    .padding(4.dp).background(color.resolve(c.isDark, false), CircleShape).semantics { contentDescription = name },
                            )
                        }
                    }
                }
            }
            section("Liquid Glass tint ${glassTintPercent(tintAmount)}%") {
                row { HigSlider(tintAmount, { settings.glassTintAmount = it }, Modifier.fillMaxWidth().padding(12.dp), steps = GlassTintSliderSteps) }
            }
            section("Foldable") {
                switchRow("Simulate hinge", settings.simulateHinge) { settings.simulateHinge = it }
            }
            section("Accessibility (forced)") {
                switchRow("Reduce transparency", settings.forceReduceTransparency) { settings.forceReduceTransparency = it }
                switchRow("Reduce motion", settings.forceReduceMotion) { settings.forceReduceMotion = it }
                switchRow("Increase contrast", settings.forceIncreaseContrast) { settings.forceIncreaseContrast = it }
            }
        }
    }
}

private fun HigSectionScope.switchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) =
    row { HigListRow(label, accessory = RowAccessory.Toggle(checked, onChange)) }

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    val c = HigTheme.colors
    Box(
        Modifier.heightIn(min = 32.dp).clip(RoundedCornerShape(16.dp)).background(if (selected) c.accent else c.tertiaryFill)
            .selectable(selected, role = Role.RadioButton, onClick = onClick).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) { HigText(label, style = HigTextStyle.Subheadline, color = if (selected) Color.White else c.label, maxLines = 1) }
}

/** 틴트 슬라이더 내부 정지점 수(0~1 을 0.05 단위 21점으로 나누는 값). */
internal const val GlassTintSliderSteps = 19

/** 실제 적용되는 0.05 단위 강도의 백분율 표기. */
internal fun glassTintPercent(amount: Float): Int = (amount * 20).roundToInt() * 5
