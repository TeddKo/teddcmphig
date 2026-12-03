@file:OptIn(io.tedd.cmp.hig.glass.ExperimentalGlassApi::class)

package io.tedd.cmp.hig.components.glassshot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.tedd.cmp.hig.components.action.HigButton
import io.tedd.cmp.hig.components.action.HigButtonStyle
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.navigation.HigSearchTab
import io.tedd.cmp.hig.components.navigation.HigTabBar
import io.tedd.cmp.hig.components.navigation.TabBarMetrics
import io.tedd.cmp.hig.components.presentation.HigSheet
import io.tedd.cmp.hig.components.presentation.SheetDetent
import io.tedd.cmp.hig.components.presentation.rememberHigSheetState
import io.tedd.cmp.hig.components.selection.HigSegmentedControl
import io.tedd.cmp.hig.components.selection.HigSlider
import io.tedd.cmp.hig.components.selection.HigToggle
import io.tedd.cmp.hig.icons.HigIcons
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.roundToInt
import kotlin.test.assertTrue

/**
 * 글래스 컴포넌트 스크린샷 시험. 컨트롤 없는 배경 화면([Shot] bare)과 있는 화면을 같은 장면에서 찍어 화소 단위로 대조한다.
 * 임계값과 근거는 [Tol] 참조.
 */
@RunWith(AndroidJUnit4::class)
class GlassShotTest : GlassShotBase() {
    private fun assertNoLeak(shot: Shot, bare: Shot, keepOut: List<PxRect>, what: String) {
        val leak = shot.leakOutside(bare, keepOut, (Tol.KEEP_OUT_DP * density).roundToInt())
        assertTrue(leak.count <= Tol.LEAK_MAX_PIXELS, "$what: 그림자 도달 밖 변경 화소 ${leak.count}개, 외곽 상자 ${leak.box?.let { "(${it.l},${it.t})-(${it.r},${it.b})" }}")
    }

    private fun assertCapsule(shot: Shot, bare: Shot, box: PxRect, what: String) {
        val bad = shot.capsuleCornerFailures(bare, box)
        assertTrue(bad.isEmpty(), "$what: 캡슐 모서리 안쪽 점이 글래스로 채워짐 $bad")
    }

    private fun assertNotFlat(shot: Shot, bare: Shot, box: PxRect, what: String) {
        val probe = capsuleProbe(box)
        val sd = shot.lumaStddev(probe)
        val diff = shot.meanDiff(bare, probe)
        assertTrue(sd >= Tol.MIN_STDDEV, "$what: 글래스 안쪽 휘도 표준편차 $sd < ${Tol.MIN_STDDEV} (평면 채움 의심)")
        assertTrue(diff >= Tol.MIN_DIFF, "$what: 배경 대비 평균 차이 $diff < ${Tol.MIN_DIFF} (글래스 미적용 의심)")
    }

    @Test fun tabBar() {
        var selected by mutableStateOf(0)
        val (bare, shot) = shoot("tabbar") {
            HigTabBar(
                selectedIndex = selected,
                onSelect = { selected = it },
                searchTab = HigSearchTab(),
                windowInsets = WindowInsets(0),
                modifier = Modifier.align(Alignment.BottomCenter).testTag("tab"),
            ) {
                item(HigIcons.Home, HigIcons.HomeFilled, "Home")
                item(HigIcons.Star, HigIcons.StarFilled, "Stars")
                item(HigIcons.Person, HigIcons.PersonFilled, "Profile")
            }
        }
        val bar = bounds("tab")
        val margin = (TabBarMetrics.SideMargin * density).roundToInt()
        val row = PxRect(bar.l + margin, bar.t, bar.r - margin, bar.t + (TabBarMetrics.PlatterHeight * density).roundToInt())
        val platterW = ((bar.w / density - 2 * TabBarMetrics.SideMargin - TabBarMetrics.SearchSize - TabBarMetrics.SearchGap) * density).roundToInt()
        val platter = PxRect(row.l, row.t, row.l + platterW, row.b)

        val labels = listOf("Home", "Stars", "Profile")
        labels.forEach { rule.onAllNodesWithText(it).assertCountEquals(1) }
        val label = colors.label
        labels.forEachIndexed { i, text ->
            val cell = rule.onNodeWithText(text).pxBounds()
            assertTrue(cell.l >= platter.l && cell.r <= platter.r, "플래터 기하 가정 어긋남: $text 칸 ${cell.l}..${cell.r} 가 플래터 ${platter.l}..${platter.r} 밖")
            val ink = if (i == 0) colors.accent else label
            val frac = shot.fractionNear(cell, listOf(ink), Tol.INK_DISTANCE)
            assertTrue(frac >= Tol.INK_MIN_FRACTION, "탭 '$text' 칸에 라벨/아이콘 색 화소 비율 $frac < ${Tol.INK_MIN_FRACTION} (항목 미표시 의심)")
        }
        assertCapsule(shot, bare, platter, "탭 바 플래터")
        assertNotFlat(shot, bare, platter, "탭 바 플래터")
        assertNoLeak(shot, bare, listOf(row), "탭 바")
    }

    @Test fun glassButtons() {
        val (bare, shot) = shoot("buttons") {
            Column(Modifier.align(Alignment.Center), verticalArrangement = Arrangement.spacedBy(72.dp)) {
                HigButton("Glass", onClick = {}, style = HigButtonStyle.Glass, modifier = Modifier.testTag("glass"))
                HigButton("Prominent", onClick = {}, style = HigButtonStyle.ProminentGlass, modifier = Modifier.testTag("prominent"))
            }
        }
        val glass = bounds("glass")
        val prominent = bounds("prominent")
        assertCapsule(shot, bare, glass, "Glass 버튼")
        assertNotFlat(shot, bare, glass, "Glass 버튼")
        assertCapsule(shot, bare, prominent, "ProminentGlass 버튼")
        val interior = capsuleProbe(prominent)
        val fill = shot.fractionNear(interior, listOf(colors.accent), Tol.FILL_DISTANCE)
        assertTrue(fill >= Tol.FILL_MIN_FRACTION, "ProminentGlass 내부에서 채움색 근접 비율 $fill < ${Tol.FILL_MIN_FRACTION}")
        val labelBox = rule.onNodeWithText("Prominent").pxBounds().inflate((2 * density).roundToInt())
        val white = shot.fractionWhiteAdded(bare, capsuleInterior(prominent), labelBox)
        assertTrue(white <= Tol.WHITE_MAX_FRACTION, "ProminentGlass 뒤 흰 슬래브 의심: 라벨 밖에서 배경 줄무늬를 덮은 흰 화소 비율 $white")
        assertNoLeak(shot, bare, listOf(glass, prominent), "버튼")
    }

    @Test fun toggles() {
        val (bare, shot) = shoot("toggles") {
            Column(Modifier.align(Alignment.Center), verticalArrangement = Arrangement.spacedBy(72.dp)) {
                HigToggle(checked = false, onCheckedChange = {}, modifier = Modifier.testTag("off"))
                HigToggle(checked = true, onCheckedChange = {}, modifier = Modifier.testTag("on"))
            }
        }
        val off = bounds("off")
        val on = bounds("on")
        val onFill = shot.fractionNear(on, listOf(colors.systemGreen), Tol.FILL_DISTANCE)
        assertTrue(onFill >= 0.2f, "켜진 토글 트랙의 초록 채움 비율 $onFill < 0.2")
        assertTrue(shot.meanDiff(bare, off) >= Tol.MIN_DIFF, "꺼진 토글이 배경과 구분되지 않음")
        assertNoLeak(shot, bare, listOf(off, on), "토글")
    }

    @Test fun slider() {
        val (bare, shot) = shoot("slider") {
            HigSlider(value = 0.5f, onValueChange = {}, modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp).testTag("slider"))
        }
        val box = bounds("slider")
        assertTrue(shot.meanDiff(bare, box) >= Tol.MIN_DIFF, "슬라이더가 배경과 구분되지 않음")
        assertNoLeak(shot, bare, listOf(box), "슬라이더")
    }

    @Test fun segmented() {
        val (bare, shot) = shoot("segmented") {
            HigSegmentedControl(
                selectedIndex = 1, onSelect = {},
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 24.dp).testTag("seg"),
            ) {
                segment("Day"); segment("Week"); segment("Month")
            }
        }
        val box = bounds("seg")
        assertTrue(shot.meanDiff(bare, box) >= Tol.MIN_DIFF, "세그먼트가 배경과 구분되지 않음")
        assertNoLeak(shot, bare, listOf(box), "세그먼트")
    }

    @Test fun sheetMedium() {
        val (bare, shot) = shoot("sheet", fullScreen = true) {
            val state = rememberHigSheetState(SheetDetent.Medium)
            HigSheet(state, onDismissRequest = {}) {
                HigText("Sheet content", color = Color.Unspecified, modifier = Modifier.testTag("sheetText"))
            }
        }
        val text = bounds("sheetText")
        val above = PxRect(0, 0, shot.w, text.t - (80 * density).roundToInt())
        var lo = Float.MAX_VALUE
        var hi = Float.MIN_VALUE
        for (y in above.t until above.b step 5) for (x in 0 until shot.w step 5) {
            val b = luma(bare.at(x, y))
            if (b < 60f) continue
            val q = luma(shot.at(x, y)) / b
            lo = minOf(lo, q); hi = maxOf(hi, q)
        }
        assertTrue(hi - lo <= Tol.SCRIM_RATIO_SPREAD, "스크림 비율 산포 ${hi - lo} > ${Tol.SCRIM_RATIO_SPREAD} (시트 위 영역에 블록·줄무늬 의심)")
        val body = PxRect(shot.w / 4, text.t, shot.w * 3 / 4, text.t + (120 * density).roundToInt())
        assertTrue(shot.meanDiff(bare, body) >= Tol.MIN_DIFF, "시트 면이 배경과 구분되지 않음")
    }
}
