@file:OptIn(io.tedd.cmp.hig.glass.ExperimentalGlassApi::class)

package io.tedd.cmp.hig.components.glassshot

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.navigation.HigTabBar
import io.tedd.cmp.hig.components.selection.HigSegmentedControl
import io.tedd.cmp.hig.icons.HigIcons
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.assertEquals

/** 두 손가락 주입 시험. [HigTheme] 루트의 멀티터치 차단이 서로 다른 컴포넌트·같은 컴포넌트 모두에서 두 번째 손가락을 막는지 본다. */
@RunWith(AndroidJUnit4::class)
class MultiTouchTest : GlassShotBase() {
    private var downTime = 0L
    private val pos = HashMap<Int, Offset>()

    private fun send(action: Int, index: Int = 0) {
        val now = SystemClock.uptimeMillis()
        if (action == MotionEvent.ACTION_DOWN) downTime = now
        val ids = pos.keys.sorted()
        val props = Array(ids.size) { MotionEvent.PointerProperties().apply { id = ids[it]; toolType = MotionEvent.TOOL_TYPE_FINGER } }
        val coords = Array(ids.size) { MotionEvent.PointerCoords().apply { x = pos.getValue(ids[it]).x; y = pos.getValue(ids[it]).y; pressure = 1f; size = 1f } }
        val a = if (action == MotionEvent.ACTION_POINTER_DOWN || action == MotionEvent.ACTION_POINTER_UP) action or (index shl MotionEvent.ACTION_POINTER_INDEX_SHIFT) else action
        val e = MotionEvent.obtain(downTime, now, a, ids.size, props, coords, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_TOUCHSCREEN, 0)
        rule.runOnUiThread {
            val content = rule.activity.findViewById<ViewGroup>(android.R.id.content)
            ((content.getChildAt(0) as ViewGroup).getChildAt(0) as View).dispatchTouchEvent(e)
        }
        e.recycle()
        rule.waitForIdle()
    }

    private fun down(id: Int, at: Offset) {
        val first = pos.isEmpty()
        pos[id] = at
        send(if (first) MotionEvent.ACTION_DOWN else MotionEvent.ACTION_POINTER_DOWN, pos.keys.sorted().indexOf(id))
    }

    private fun up(id: Int) {
        val idx = pos.keys.sorted().indexOf(id)
        send(if (pos.size == 1) MotionEvent.ACTION_UP else MotionEvent.ACTION_POINTER_UP, idx)
        pos.remove(id)
    }

    private fun move(id: Int, to: Offset) {
        pos[id] = to
        send(MotionEvent.ACTION_MOVE)
    }

    private fun tap(at: Offset) { down(0, at); up(0) }

    private fun center(text: String): Offset {
        val r = rule.onNodeWithText(text).pxBounds()
        return Offset((r.l + r.r) / 2f, (r.t + r.b) / 2f)
    }

    private fun scene(block: Boolean, content: @androidx.compose.runtime.Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) {
        rule.setContent { HigTheme(darkTheme = false, blockMultiTouch = block) { Box(Modifier.fillMaxSize()) { content() } } }
        rule.waitForIdle()
    }

    @Test fun twoComponentsSecondFingerPassesWithoutBlock() = twoComponents(false)

    @Test fun twoComponentsBlockedAtRootNeedsNoSharedLock() = twoComponents(true)

    private fun twoComponents(block: Boolean) {
        run {
            val a = AtomicInteger()
            val b = AtomicInteger()
            scene(block) {
                Box(Modifier.size(100.dp).pointerInput(Unit) { detectTapGestures { a.incrementAndGet() } })
                Box(Modifier.offset(150.dp).size(100.dp).pointerInput(Unit) { detectTapGestures { b.incrementAndGet() } })
            }
            val d = density
            down(0, Offset(50 * d, 50 * d))
            down(1, Offset(200 * d, 50 * d))
            up(1)
            up(0)
            assertEquals(1, a.get(), "block=$block 첫 손가락 탭")
            assertEquals(if (block) 0 else 1, b.get(), "block=$block 두 번째 손가락 탭")
        }
    }

    @Test fun tabBarIgnoresSecondFingerEvenAfterFirstLifts() {
        var sel by mutableStateOf(0)
        scene(true) {
            HigTabBar(sel, { sel = it }, Modifier.align(Alignment.BottomCenter), windowInsets = WindowInsets(0)) {
                item(HigIcons.Home, HigIcons.HomeFilled, "Home")
                item(HigIcons.Star, HigIcons.StarFilled, "Stars")
                item(HigIcons.Person, HigIcons.PersonFilled, "Profile")
            }
        }
        val home = center("Home")
        val profile = center("Profile")
        down(0, home)
        down(1, profile)
        up(0)
        move(1, profile + Offset(4f, 0f))
        up(1)
        assertEquals(0, rule.runOnUiThread { sel }, "두 번째 손가락이 탭을 바꿈")
        tap(profile)
        assertEquals(2, rule.runOnUiThread { sel }, "한 손가락 탭 동작이 달라짐")
    }

    @Test fun segmentedControlIgnoresSecondFinger() {
        var sel by mutableStateOf(0)
        scene(true) {
            HigSegmentedControl(sel, { sel = it }, Modifier.align(Alignment.Center)) {
                segment("One"); segment("Two"); segment("Three")
            }
        }
        down(0, center("One"))
        down(1, center("Three"))
        up(1)
        up(0)
        assertEquals(0, rule.runOnUiThread { sel }, "두 번째 손가락이 세그먼트를 바꿈")
        tap(center("Three"))
        assertEquals(2, rule.runOnUiThread { sel }, "한 손가락 탭 동작이 달라짐")
    }
}
