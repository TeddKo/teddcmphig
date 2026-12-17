@file:OptIn(io.tedd.cmp.hig.glass.ExperimentalGlassApi::class)

package io.tedd.cmp.hig.components.engineprobe

import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.StringBuilderPrinter
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.tedd.cmp.hig.components.glassshot.GlassShotActivity
import io.tedd.cmp.hig.glass.math.CornerRadii
import io.tedd.cmp.hig.glass.model.BodyEffects
import io.tedd.cmp.hig.glass.model.GlassSources
import io.tedd.cmp.hig.glass.model.GlassSpec
import io.tedd.cmp.hig.glass.model.Lens
import io.tedd.cmp.hig.glass.model.SourceLayer
import io.tedd.cmp.hig.glass.node.ProvideGlassWindow
import io.tedd.cmp.hig.glass.node.glass
import io.tedd.cmp.hig.glass.node.rememberGlassWindowHold
import io.tedd.cmp.hig.glass.snapshot.GlassWindowHold
import io.tedd.cmp.hig.glass.source.glassSource
import io.tedd.cmp.hig.glass.source.rememberGlassSource
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val Radius = 1024f
private val Base = Color(red = 1f, green = 1f, blue = 1f)

private val insideDrawsField = Class.forName("io.tedd.cmp.hig.glass.gl.GlDrawProbe").getField("insideDraws")

private fun insideDraws(): Int = insideDrawsField.getInt(null)

/**
 * API 23~32 GL 렌더러의 화면 밖 재확인 배선(창 그리기 신호 전달·화면 밖 상태 저장·해제 시 취소)을 실제 창에서 확인한다.
 * 화면 밖에서 첫 그리기를 건너뛴 글래스가 있는 창이 그려지면 위치 재확인이 메인 큐에 예약돼야 하고, 컴포지션이 해제되면 그 예약이 남지 않아야 한다.
 * GL 경로가 아닌 API(33 이상)에서는 건너뛴다.
 */
@RunWith(AndroidJUnit4::class)
class GlOffscreenRecheckDeviceTest {
    @get:Rule val rule = createAndroidComposeRule<GlassShotActivity>()

    private var show by mutableStateOf(false)
    private var shiftX by mutableFloatStateOf(0f)
    private var shiftY by mutableFloatStateOf(0f)
    private var hold: GlassWindowHold? = null
    private val metrics get() = rule.activity.resources.displayMetrics

    private fun dp(v: Int) = (v * metrics.density).toInt()

    private fun scene(glassX: Int = dp(40), glassY: Int = dp(160)) {
        assumeTrue("GL 경로는 API 23~32 전용", Build.VERSION.SDK_INT in Build.VERSION_CODES.M..Build.VERSION_CODES.S_V2)
        rule.setContent {
            ProvideGlassWindow {
                hold = rememberGlassWindowHold()
                val source = rememberGlassSource(Base)
                val sources = remember(source) { GlassSources(listOf(SourceLayer(source, null)), Base) }
                Box(Modifier.fillMaxSize().offset { IntOffset(shiftX.toInt(), shiftY.toInt()) }) {
                    Box(Modifier.fillMaxSize().glassSource(source))
                    if (show) {
                        Box(Modifier.offset { IntOffset(glassX, glassY) }.size(120.dp, 64.dp).glass(sources = sources, progress = { 1f }, spec = { p -> spec(p) }))
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    private fun spec(p: Float) = GlassSpec(
        CornerRadii(Radius, Radius, Radius, Radius),
        BodyEffects(null, 0f, Lens(10f * p, 14f * p, 0f, true)),
        null,
        null,
        null,
    )

    private fun parkGlass(x: Float = -4000f, y: Float = 0f) {
        rule.runOnUiThread { shiftX = x; shiftY = y }
        rule.waitForIdle()
        rule.runOnUiThread { show = true }
        rule.waitForIdle()
        Thread.sleep(500)
    }

    private fun pendingUnfreezeProbes(): Int {
        val dump = StringBuilder()
        Looper.getMainLooper().dump(StringBuilderPrinter(dump), "")
        return Regex("GlBodyRenderer\\\$unfreezeProbe").findAll(dump).count()
    }

    private fun pendingOffscreenChecks(): Boolean {
        val dump = StringBuilder()
        Looper.getMainLooper().dump(StringBuilderPrinter(dump), "")
        return dump.contains("glass.gl.OffscreenRecheck")
    }

    /** 다음 창 그리기가 끝난 직후 큐 맨 앞에서 [block] 을 실행한다. 렌더러의 그리기 리스너가 이 리스너보다 먼저 등록돼 있어 [block] 시점에는 렌더러가 예약한 확인이 큐에 올라가 있다. */
    private fun afterNextWindowDraw(block: () -> Unit) {
        val done = CountDownLatch(1)
        var error: Throwable? = null
        val view: View = rule.activity.window.decorView
        rule.runOnUiThread {
            val observer = view.viewTreeObserver
            observer.addOnDrawListener(object : ViewTreeObserver.OnDrawListener {
                override fun onDraw() {
                    view.post { observer.takeIf { it.isAlive }?.removeOnDrawListener(this) }
                    Handler(Looper.getMainLooper()).postAtFrontOfQueue {
                        try { block() } catch (t: Throwable) { error = t } finally { done.countDown() }
                    }
                }
            })
            view.invalidate()
        }
        assertTrue(done.await(5, TimeUnit.SECONDS), "창 그리기 대기 시간 초과")
        error?.let { throw it }
    }

    @Test fun releaseLeavesNoScheduledRecheck() {
        scene()
        parkGlass()
        var before = false
        var after = true
        afterNextWindowDraw {
            before = pendingOffscreenChecks()
            (rule.activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ComposeView).disposeComposition()
            after = pendingOffscreenChecks()
        }
        assertTrue(before, "화면 밖 글래스의 창 그리기 시 위치 재확인이 예약되지 않음")
        assertFalse(after, "해제 뒤에도 위치 재확인 예약이 남음")
    }

    private fun assertRedrawnAfterReturn(x: Float, y: Float, label: String) {
        parkGlass(x, y)
        val parked = insideDraws()
        Thread.sleep(300)
        assertEquals(parked, insideDraws(), "$label: 화면 밖인데 렌더 경로에 진입함")
        rule.runOnUiThread { shiftX = 0f; shiftY = 0f }
        rule.waitForIdle()
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3)
        while (insideDraws() == parked && System.nanoTime() < deadline) Thread.sleep(50)
        assertTrue(insideDraws() > parked, "$label: 층이 화면 안으로 돌아왔는데 다시 그려지지 않음")
    }

    /** 세로로만 화면 밖(아래)이던 글래스가 돌아오면 다시 그려진다. 글래스는 왼쪽 위가 아닌 아래쪽에 둬 g.x↔g.y, 뷰 w↔h 교환이 밖으로 판정되게 한다. */
    @Test fun returnsAfterVerticalOffscreen() {
        assumeTrue("GL 경로는 API 23~32 전용", Build.VERSION.SDK_INT in Build.VERSION_CODES.M..Build.VERSION_CODES.S_V2)
        val y = metrics.heightPixels - dp(64) - dp(24)
        assumeTrue("세로 화면 전용", y >= metrics.widthPixels)
        scene(glassY = y)
        assertRedrawnAfterReturn(0f, 6000f, "세로")
    }

    /** 가로로 일부만 겹치는 글래스는 돌아오면 다시 그려진다. 높이로 폭을 대신하면 밖으로 판정되는 배치라 glassSize w↔h 교환을 잡는다. */
    @Test fun returnsAfterPartialHorizontalOverlap() {
        assumeTrue("GL 경로는 API 23~32 전용", Build.VERSION.SDK_INT in Build.VERSION_CODES.M..Build.VERSION_CODES.S_V2)
        scene(glassX = -dp(100))
        assertRedrawnAfterReturn(-4000f, 0f, "가로 일부 겹침")
    }

    private fun waitForWindowDraw() = afterNextWindowDraw { }

    /** 페이지 전환과 같은 방식으로 창 홀드의 고정 토큰을 잡아 둔 채 층을 화면 안으로 옮긴다. 고정 중 창 그리기는 재확인을 예약하지 않고 글래스를 렌더하지 않는다. */
    @Test fun frozenWindowDrawsScheduleNoRecheck() {
        assumeTrue("GL 경로는 API 23~32 전용", Build.VERSION.SDK_INT in Build.VERSION_CODES.M..Build.VERSION_CODES.S_V2)
        scene()
        parkGlass(-4000f, 0f)
        val parked = insideDraws()
        val token = checkNotNull(hold).freeze()
        try {
            waitForWindowDraw()
            rule.runOnUiThread { shiftX = 0f; shiftY = 0f }
            rule.waitForIdle()
            var scheduled = true
            afterNextWindowDraw { scheduled = pendingOffscreenChecks() }
            Thread.sleep(300)
            assertFalse(scheduled, "고정 중 창 그리기가 위치 재확인을 예약함")
            assertEquals(parked, insideDraws(), "고정 중인데 화면 안으로 들어온 글래스가 렌더됨")
        } finally {
            rule.runOnUiThread { token.release() }
        }
    }

    /** 고정 중 창 그리기가 반복돼도 고정 해제 감시는 메인 큐에 하나만 쌓이고, 렌더러가 해제되면 하나도 남지 않는다. */
    @Test fun frozenWindowDrawsKeepSingleUnfreezeProbe() {
        assumeTrue("GL 경로는 API 23~32 전용", Build.VERSION.SDK_INT in Build.VERSION_CODES.M..Build.VERSION_CODES.S_V2)
        scene()
        parkGlass(-4000f, 0f)
        val token = checkNotNull(hold).freeze()
        try {
            repeat(6) { waitForWindowDraw() }
            var during = -1
            var afterRelease = -1
            afterNextWindowDraw {
                during = pendingUnfreezeProbes()
                (rule.activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0) as ComposeView).disposeComposition()
                afterRelease = pendingUnfreezeProbes()
            }
            assertEquals(1, during, "고정 중 창 그리기 뒤 고정 해제 감시가 1개가 아님: $during")
            assertEquals(0, afterRelease, "렌더러 해제 뒤에도 고정 해제 감시가 남음: $afterRelease")
        } finally {
            rule.runOnUiThread { token.release() }
        }
    }

    /** 고정 중 그린 뒤 해제되고, 해제 감시가 돌기 전에 다른 창 그리기가 해제를 처리했으면 감시는 창을 다시 무효화하지 않는다(추가 창 그리기 0회). */
    @Test fun unfreezeProbeSkipsInvalidateAfterWindowDrawSettled() {
        assumeTrue("GL 경로는 API 23~32 전용", Build.VERSION.SDK_INT in Build.VERSION_CODES.M..Build.VERSION_CODES.S_V2)
        scene()
        parkGlass(-4000f, 0f)
        val token = checkNotNull(hold).freeze()
        waitForWindowDraw()
        rule.runOnUiThread { token.release() }
        waitForWindowDraw()
        val extraDraws = AtomicInteger()
        val view: View = rule.activity.window.decorView
        val counter = ViewTreeObserver.OnDrawListener { extraDraws.incrementAndGet() }
        rule.runOnUiThread { view.viewTreeObserver.addOnDrawListener(counter) }
        try {
            Thread.sleep(500)
        } finally {
            rule.runOnUiThread { view.viewTreeObserver.takeIf { it.isAlive }?.removeOnDrawListener(counter) }
        }
        assertEquals(0, extraDraws.get(), "해제가 이미 처리됐는데 해제 감시가 창을 무효화해 추가 창 그리기가 발생함: ${extraDraws.get()}")
    }

    /** 고정 중 화면 안으로 들어온 글래스는 고정이 풀린 뒤 추가 신호 없이도 다시 그려진다. */
    @Test fun redrawsAfterFreezeReleaseWithoutExtraSignal() {
        assumeTrue("GL 경로는 API 23~32 전용", Build.VERSION.SDK_INT in Build.VERSION_CODES.M..Build.VERSION_CODES.S_V2)
        scene()
        parkGlass(-4000f, 0f)
        val parked = insideDraws()
        val token = checkNotNull(hold).freeze()
        waitForWindowDraw()
        rule.runOnUiThread { shiftX = 0f; shiftY = 0f }
        rule.waitForIdle()
        waitForWindowDraw()
        Thread.sleep(300)
        assertEquals(parked, insideDraws(), "고정 중인데 화면 안으로 들어온 글래스가 렌더됨")
        rule.runOnUiThread { token.release() }
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3)
        while (insideDraws() == parked && System.nanoTime() < deadline) Thread.sleep(50)
        assertTrue(insideDraws() > parked, "고정이 풀렸는데 화면 안 글래스가 다시 그려지지 않음")
    }
}
