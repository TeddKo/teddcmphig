@file:OptIn(io.tedd.cmp.hig.glass.ExperimentalGlassApi::class)

package io.tedd.cmp.hig.components.glassshot

import android.os.SystemClock
import android.util.Log
import android.view.Choreographer
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.view.ViewTreeObserver
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.tedd.cmp.hig.glass.debug.Counts
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.navigation.HigSearchTab
import io.tedd.cmp.hig.components.navigation.HigTabBar
import io.tedd.cmp.hig.components.presentation.HigSheet
import io.tedd.cmp.hig.components.presentation.SheetDetent
import io.tedd.cmp.hig.components.presentation.rememberHigSheetState
import io.tedd.cmp.hig.components.selection.HigSegmentedControl
import io.tedd.cmp.hig.components.selection.HigSlider
import io.tedd.cmp.hig.components.selection.HigToggle
import io.tedd.cmp.hig.icons.HigIcons
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 연속 드래그 계수 시험. 메인 시계를 멈추고 단계마다 손가락 이동 1회와 시계 1프레임을 주입한 뒤, 그 단계가 실제 화면에 그려질 때까지
 * 수직동기 2번을 기다려 단계별 구간(`drag<i>`)의 계수를 본다: 글래스 그리기 = 장면의 글래스 노드 수(컨트롤별 [assertHeldDrag] 참조), 소스 재기록 0, 스냅샷 제출 0.
 * 손 놓고 정착한 뒤 `idle` 구간에서는 프레임 콜백과 글래스 그리기가 0 이어야 한다.
 * 호스트(Robolectric) 에서는 소프트웨어 캔버스가 프레임마다 모든 글래스 노드를 다시 그려 RenderNode 캐시 전제가 성립하지 않으므로 계수는 출력만 하고 판정하지 않는다.
 * 손가락이 터치 슬롭을 넘기 전의 첫 [WARM] 단계는 `enter` 구간으로 분리한다.
 *
 * 단계와 실제 그리기 프레임을 맞추는 이유: 시험 루프가 수직동기보다 빠르면 어떤 단계에는 그리기가 0번, 다음 단계에는 2번 몰려 잡히고
 * (시트의 격프레임 0 그리기), 손가락 이동과 시계 진행이 서로 다른 프레임에 걸리면 한 단계에 2프레임이 그려진다(눌림 진입 구간의 글래스 2번 그리기).
 * 둘 다 엔진 결함이 아니라 계측 위상 문제라 단계마다 수직동기 경계에서 시작하고 [frames] 로 그 단계의 실제 프레임 수를 함께 잰다.
 */
@RunWith(AndroidJUnit4::class)
class GlassDragTest : GlassShotBase() {
    private val instr get() = InstrumentationRegistry.getInstrumentation()
    private val realFrames = AtomicInteger()
    private val drawListener = ViewTreeObserver.OnDrawListener { realFrames.incrementAndGet() }
    private val preDraws = AtomicInteger()
    private val preDrawListener = ViewTreeObserver.OnPreDrawListener { preDraws.incrementAndGet(); true }
    private val choreoFrames = AtomicInteger()

    @Volatile private var choreoOn = false
    private val choreoCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            choreoFrames.incrementAndGet()
            if (choreoOn) Choreographer.getInstance().postFrameCallback(this)
        }
    }
    private val stepPreDraws = ArrayList<Int>()
    private val stepChoreo = ArrayList<Int>()

    private fun awaitVsync() {
        if (HOST) return pumpFrame(rule.activity)
        val latch = CountDownLatch(1)
        instr.runOnMainSync { Choreographer.getInstance().postFrameCallback { latch.countDown() } }
        check(latch.await(2, TimeUnit.SECONDS)) { "수직동기 콜백 대기 시간 초과" }
    }

    private var finger = Offset.Zero
    private var downTime = 0L

    /**
     * 컴포즈 뷰에 터치 이벤트 1개를 직접 주입한다. 시험 라이브러리의 입력 주입기는 호출마다 주입기를 새로 만들고 flush 안에서 시계를 이벤트 간격만큼 먼저 돌려
     * 단계당 시계 진행이 2번 겹치고 주입 횟수를 호출자가 확인할 수 없어, 이벤트 1개 = 주입 1회 = 시계 1프레임을 호출자가 정하도록 직접 만든다.
     */
    private fun inject(action: Int, at: Offset) {
        val now = SystemClock.uptimeMillis()
        if (action == MotionEvent.ACTION_DOWN) downTime = now
        val event = MotionEvent.obtain(downTime, now, action, at.x, at.y, 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        rule.runOnUiThread {
            val content = rule.activity.findViewById<ViewGroup>(android.R.id.content)
            ((content.getChildAt(0) as ViewGroup).getChildAt(0) as View).dispatchTouchEvent(event)
        }
        event.recycle()
    }

    /** 손가락 이동 [step] 1회와 시계 1프레임을 같은 수직동기 구간에 넣고, 그 그리기가 끝나도록 수직동기 2번을 기다린다. 이동 이벤트가 정확히 1개 도달했는지 확인한다. */
    private fun frame(step: Offset) {
        finger += step
        val before = pointerEvents.get()
        inject(MotionEvent.ACTION_MOVE, finger)
        rule.mainClock.advanceTimeByFrame()
        instr.waitForIdleSync()
        assertEquals(before + 1, pointerEvents.get(), "단계당 포인터 이벤트 도달 수(누적 ${pointerEvents.get()}, 손가락 $finger)")
        awaitVsync()
        awaitVsync()
    }

    /**
     * [start] 에서 눌러 [slopJump] 로 터치 슬롭을 넘긴 뒤 단계마다 [stepAt] 만큼 [WARM] + [FRAMES] 번 끌고 놓아 정착·유휴까지의 구간별 계수를 돌려준다.
     * [probe] 는 측정 단계마다 호출. 측정 단계별 실제 그리기 프레임 수는 [frames] 에 담긴다.
     */
    private fun drag(start: Offset, slopJump: Offset = Offset.Zero, stepAt: (Int) -> Offset, probe: (Int) -> Unit = {}): Map<String, Counts> {
        frames.clear()
        stepPreDraws.clear()
        stepChoreo.clear()
        rule.mainClock.autoAdvance = false
        rule.runOnUiThread {
            val vto = rule.activity.window.decorView.viewTreeObserver
            vto.addOnDrawListener(drawListener)
            vto.addOnPreDrawListener(preDrawListener)
            choreoOn = !HOST
            if (!HOST) Choreographer.getInstance().postFrameCallback(choreoCallback)
        }
        try {
            bucket("enter")
            finger = start
            inject(MotionEvent.ACTION_DOWN, finger)
            rule.mainClock.advanceTimeByFrame()
            if (slopJump != Offset.Zero) {
                finger += slopJump
                inject(MotionEvent.ACTION_MOVE, finger)
            }
            awaitVsync()
            awaitVsync()
            repeat(WARM) { frame(stepAt(it)) }
            for (i in 0 until FRAMES) {
                bucket("drag$i")
                val before = realFrames.get()
                val beforePre = preDraws.get()
                val beforeChoreo = choreoFrames.get()
                frame(stepAt(WARM + i))
                frames += realFrames.get() - before
                stepPreDraws += preDraws.get() - beforePre
                stepChoreo += choreoFrames.get() - beforeChoreo
                probe(i)
            }
            bucket("tail")
            awaitVsync()
            awaitVsync()
            bucket("release")
            inject(MotionEvent.ACTION_UP, finger)
            rule.mainClock.autoAdvance = true
            rule.waitForIdle()
            awaitQuiescent(requireDraw = false)
            bucket("idle")
            idleWindow(rule.activity)
            return buckets()
        } finally {
            choreoOn = false
            rule.runOnUiThread {
                val vto = rule.activity.window.decorView.viewTreeObserver
                vto.removeOnDrawListener(drawListener)
                vto.removeOnPreDrawListener(preDrawListener)
            }
        }
    }

    private val frames = ArrayList<Int>()

    private fun constant(step: Offset): (Int) -> Offset = { step }

    /**
     * [glassPerFrame] 은 장면의 프레임당 그리기 글래스 노드 수. 토글·슬라이더·세그먼트는 썸·칩 렌즈 1개, 탭 바는 플래터 + 칩 2개
     * (트레일링 검색 원은 정적이라 그리지 않음), 시트는 1개다. 단계 [i] 의 기대 그리기 수는 하한 [glassPerFrame](손가락이 움직인 단계라 매번 다시 그려야 함)과
     * 상한 [glassPerFrame] x 그 단계의 실제 프레임 수([frames], 한 프레임에 한 노드는 한 번만 그림)다. 눌림 진입 단계에서 시계 진행이 같은 프레임에 합쳐지므로 별도 구간은 두지 않는다.
     * 전 단계의 어긋남을 모아 한 번에 보고해 분포를 드러낸다.
     */
    private fun assertHeldDrag(b: Map<String, Counts>, what: String, glassPerFrame: Int = 1, tops: List<Int> = emptyList()) {
        val bad = ArrayList<String>()
        val diag = diagLines(b, what, tops)
        diag.forEach { Log.d("SHEETDIAG", it) }
        if (HOST) {
            diag.forEach { println("DRAGCOUNT $it") }
            return
        }
        for (i in 0 until FRAMES) {
            val c = b.getValue("drag$i")
            val maxDraws = glassPerFrame * frames[i]
            if (c.glassDraws < glassPerFrame || c.glassDraws > maxDraws) bad += "단계 $i 글래스 그리기 ${c.glassDraws} (기대 $glassPerFrame..$maxDraws, 실제 프레임 ${frames[i]})"
            if (c.sourceDraws != 0) bad += "단계 $i 소스 재기록 ${c.sourceDraws}"
            if (c.snapshots != 0) bad += "단계 $i 스냅샷 제출 ${c.snapshots}"
        }
        assertTrue(bad.isEmpty(), "$what: ${bad.joinToString("; ")}\n${diag.joinToString("\n")}")
        val idle = b.getValue("idle")
        assertEquals(0, idle.frameCallbacks, "$what 정착 후 프레임 콜백")
        assertEquals(0, idle.glassDraws, "$what 정착 후 글래스 그리기")
    }

    /**
     * 단계별 진단 줄(접두어 `SHEETDIAG`). 단계 i 의 열: 데코 뷰 그리기 리스너 수(draws), 선그리기 수(pre), 코레오그래퍼 프레임 수(choreo),
     * 글래스 그리기(glass), 소스 재기록(src), 시트 상단 px(top, 시트만), 직전 단계 대비 이동(moved).
     * 판정: 모든 단계의 glass 합이 이동 단계 수 이상이고 0 단계 바로 뒤 단계가 2 이상이면 계측 위상 문제(한 프레임이 다음 구간으로 넘어감),
     * 합이 이동 단계 수에 못 미치면 이동했는데 그려지지 않은 프레임이 있는 실제 결함이다. tail 은 마지막 단계 뒤 수직동기 2번 동안의 그리기다.
     */
    private fun diagLines(b: Map<String, Counts>, what: String, tops: List<Int>): List<String> {
        val out = ArrayList<String>()
        var glassSum = 0
        var moved = 0
        for (i in 0 until FRAMES) {
            val c = b.getValue("drag$i")
            val top = tops.getOrNull(i)
            val mv = if (top != null && i > 0) top - tops[i - 1] else null
            if (mv != null && mv != 0) moved++
            glassSum += c.glassDraws
            out += "SHEETDIAG $what step=$i draws=${frames[i]} pre=${stepPreDraws[i]} choreo=${stepChoreo[i]} glass=${c.glassDraws} src=${c.sourceDraws} top=${top ?: "-"} moved=${mv ?: "-"}"
        }
        val tail = b.getValue("tail")
        out += "SHEETDIAG $what total glassSum=$glassSum movedSteps=$moved tailGlass=${tail.glassDraws} tailSrc=${tail.sourceDraws} sumDraws=${frames.sum()} sumPre=${stepPreDraws.sum()} sumChoreo=${stepChoreo.sum()}"
        return out
    }

    private fun center(r: PxRect) = Offset((r.l + r.r) / 2f, (r.t + r.b) / 2f)

    @Test fun toggleThumb() {
        var checked by mutableStateOf(false)
        setScene { HigToggle(checked, { checked = it }, Modifier.align(Alignment.Center).testTag("tg")) }
        reveal()
        val b = bounds("tg")
        val d = density
        val start = Offset(b.l + b.w / 2f - 63f * d / 2f + 21f * d, (b.t + b.b) / 2f)
        val slop = ViewConfiguration.get(rule.activity).scaledTouchSlop.toFloat()
        val leg = TOGGLE_AMPLITUDE_DP * d / TOGGLE_LEG
        val res = drag(start, slopJump = Offset(2f * slop, 0f), stepAt = { Offset(if ((it / TOGGLE_LEG) % 2 == 0) leg else -leg, 0f) })
        assertHeldDrag(res, "토글")
        assertTrue(rule.runOnUiThread { checked }, "끌어 놓은 뒤 토글이 켜지지 않음")
    }

    @Test fun sliderThumb() {
        val matcher = SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)
        var v by mutableStateOf(0.5f)
        setScene { HigSlider(v, { v = it }, Modifier.align(Alignment.Center).padding(horizontal = 24.dp)) }
        reveal()
        val node = rule.onNode(matcher)
        val b = node.pxBounds()
        val d = density
        val step = b.w * 0.4f / (WARM + FRAMES)
        val values = ArrayList<Float>()
        val res = drag(center(b), stepAt = constant(Offset(step, 0f))) { values += sliderValue(node) }
        assertHeldDrag(res, "슬라이더")
        val lo = 1f / b.w * (1f - SLIDER_GAIN_SLACK)
        val hi = 1f / (b.w - 2 * THUMB_MAX_DP * d) * (1f + SLOPE_SLACK)
        val first = values.indexOfFirst { it != values[0] }
        assertTrue(first > 0, "슬라이더 값이 움직이지 않음")
        for (i in first + 1 until values.size) {
            val slope = (values[i] - values[first]) / (step * (i - first))
            assertTrue(slope in lo..hi, "슬라이더 프레임 $i: 값 증가율 $slope 가 손가락 추종 범위 $lo..$hi 밖")
        }
    }

    private fun sliderValue(node: SemanticsNodeInteraction): Float =
        node.fetchSemanticsNode().config[SemanticsProperties.ProgressBarRangeInfo].current

    @Test fun segmentedChip() {
        var sel by mutableStateOf(0)
        setScene {
            HigSegmentedControl(sel, { sel = it }, Modifier.align(Alignment.Center).padding(horizontal = 24.dp).testTag("seg")) {
                segment("Day"); segment("Week"); segment("Month")
            }
        }
        reveal()
        val b = bounds("seg")
        val y = (b.t + b.b) / 2f
        val from = Offset(b.l + b.w / 6f, y)
        val to = Offset(b.l + b.w * 5f / 6f, y)
        val res = drag(from, stepAt = constant((to - from) / (WARM + FRAMES).toFloat()))
        assertHeldDrag(res, "세그먼트")
        assertEquals(2, rule.runOnUiThread { sel }, "끌어 놓은 위치의 세그먼트가 선택되지 않음")
    }

    @Test fun tabChip() {
        var sel by mutableStateOf(0)
        setScene {
            HigTabBar(sel, { sel = it }, Modifier.align(Alignment.BottomCenter), searchTab = HigSearchTab(), windowInsets = WindowInsets(0)) {
                item(HigIcons.Home, HigIcons.HomeFilled, "Home")
                item(HigIcons.Star, HigIcons.StarFilled, "Stars")
                item(HigIcons.Person, HigIcons.PersonFilled, "Profile")
            }
        }
        reveal()
        rule.onAllNodesWithText("Home").assertCountEquals(1)
        val from = center(rule.onNodeWithText("Home").pxBounds())
        val to = center(rule.onNodeWithText("Profile").pxBounds())
        val res = drag(from, stepAt = constant((to - from) / (WARM + FRAMES).toFloat()))
        assertHeldDrag(res, "탭 바", glassPerFrame = 2)
        assertEquals(2, rule.runOnUiThread { sel }, "끌어 놓은 위치의 탭이 선택되지 않음")
    }

    @Test fun sheetDetent() {
        setScene(fullScreen = true) {
            val state = rememberHigSheetState(SheetDetent.Medium)
            HigSheet(state, onDismissRequest = {}) { HigText("Sheet content", modifier = Modifier.testTag("sheetText")) }
        }
        reveal()
        val grab = center(rule.onNodeWithContentDescription("Resize sheet").pxBounds())
        val step = Offset(0f, -2f * density)
        val tops = ArrayList<Int>()
        val res = drag(grab, stepAt = constant(step)) { tops += bounds("sheetText").t }
        assertHeldDrag(res, "시트", tops = tops)
        for (i in 1 until tops.size) {
            val expected = step.y * i
            val moved = (tops[i] - tops[0]).toFloat()
            assertTrue(abs(moved - expected) <= Tol.POSITION_PX, "시트 프레임 $i: 상단 이동 $moved 가 손가락 목표 $expected 와 ${Tol.POSITION_PX}px 이상 어긋남")
        }
    }

    private companion object {
        const val WARM = 6
        const val FRAMES = 24

        /** 토글 썸 왕복 구간 길이(단계)와 진폭(dp). 이동 거리 22dp 안에서 터치 슬롭 보정 8dp 를 더해도 끝에 닿지 않아 모든 단계에서 썸이 움직인다. 5구간(우 좌 우 좌 우)이라 끝은 켜짐 쪽이다. */
        const val TOGGLE_LEG = 6
        const val TOGGLE_AMPLITUDE_DP = 10f
        const val SLOPE_SLACK = 0.02f
        const val SLIDER_GAIN_SLACK = 0.1f
        const val THUMB_MAX_DP = 60f
    }
}
