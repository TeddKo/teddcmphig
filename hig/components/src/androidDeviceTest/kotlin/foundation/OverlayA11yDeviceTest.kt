package io.tedd.cmp.hig.components.foundation

import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class OverlayTestActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            HigTheme(darkTheme = false) {
                BasicText("behind")
                HigOverlay(sheet, onDismissRequest = { sheet = false }) { BasicText("sheet") }
                HigOverlay(alert, onDismissRequest = { alert = false }) { BasicText("alert") }
            }
        }
    }

    companion object {
        var sheet by mutableStateOf(false)
        var alert by mutableStateOf(false)
    }
}

/** 프로덕션 오버레이 호스트의 Android 접근성 모달(스파이크 K2): 접근성 프로바이더 트리(TalkBack 소스)에서 아래 콘텐츠가 사라지고 닫으면 복원된다. */
@RunWith(AndroidJUnit4::class)
class OverlayA11yDeviceTest {
    private var scenario: ActivityScenario<OverlayTestActivity>? = null
    private var act: OverlayTestActivity? = null

    @Before fun setUp() {
        OverlayTestActivity.sheet = false; OverlayTestActivity.alert = false
        scenario = ActivityScenario.launch(OverlayTestActivity::class.java)
        scenario!!.onActivity { act = it }
        Thread.sleep(800)
    }

    @After fun tearDown() { scenario?.close() }

    private fun onMain(block: () -> Unit) {
        val l = CountDownLatch(1)
        Handler(Looper.getMainLooper()).post { block(); l.countDown() }
        l.await(5, TimeUnit.SECONDS)
    }

    /** 접근성 프로바이더의 가상 노드 중 TalkBack 이 탐색 대상으로 삼는(중요 + 보임) 텍스트. 숨김 API 를 피해 가상 id 0..400 을 탐사한다. */
    private fun texts(): List<String> {
        val v = arrayOfNulls<android.view.View>(1)
        onMain { v[0] = ((act!!.findViewById<ViewGroup>(android.R.id.content)).getChildAt(0) as ViewGroup).getChildAt(0) }
        val provider = v[0]!!.accessibilityNodeProvider ?: error("프로바이더 없음")
        val out = ArrayList<String>()
        for (id in 0..400) {
            val box = arrayOfNulls<AccessibilityNodeInfo>(1)
            onMain { box[0] = provider.createAccessibilityNodeInfo(id) }
            val n = box[0] ?: continue
            val t = (n.text ?: n.contentDescription ?: "").toString()
            if (t.isNotEmpty() && n.isImportantForAccessibility && n.isVisibleToUser) out += t
        }
        return out
    }

    @Test fun underlyingContentHiddenWhileModalAndRestored() {
        assertTrue("behind" in texts())
        onMain { OverlayTestActivity.sheet = true }; Thread.sleep(700)
        val open = texts()
        assertFalse("behind" in open, "시트 중 아래 콘텐츠 누출: $open")
        assertTrue("sheet" in open)
        onMain { OverlayTestActivity.alert = true }; Thread.sleep(700)
        val two = texts()
        assertFalse("sheet" in two, "알림 아래 시트 누출: $two")
        assertEquals(listOf("alert"), two.filter { it == "alert" })
        onMain { OverlayTestActivity.alert = false; OverlayTestActivity.sheet = false }; Thread.sleep(700)
        assertTrue("behind" in texts())
    }
}
