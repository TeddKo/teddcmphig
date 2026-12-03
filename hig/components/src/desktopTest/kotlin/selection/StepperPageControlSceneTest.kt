package selection

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.selection.HigPageControl
import io.tedd.cmp.hig.components.selection.HigStepper
import snapshot.SnapshotInter
import snapshot.snapshot
import kotlin.test.Test

/** tools/ios-probe/scenes/{stepper,pagecontrol}.json 과 같은 402x874 장면(iOS 골든 비교 입력). */
class StepperPageControlSceneTest {
    private val canvas = DpSize(402.dp, 874.dp)

    @Test fun stepperScene() = snapshot("scene-stepper", canvas, warmupFrames = 5) {
        HigTheme(darkTheme = false, fontFamily = SnapshotInter) {
            // 레이아웃 44 높이 안 가운데 32 캡슐: probe frame y=421 => 415
            Box(Modifier.fillMaxSize()) { HigStepper(0, {}, 0..10, Modifier.offset(154.dp, 415.dp)) }
        }
    }

    /** probe 기본 색(흰 계열)이 보이도록 systemGray 배경 장면(scenes/pagecontrol.json 의 배경만 다름). */
    @Test fun pageControlScene() = snapshot("scene-pagecontrol", canvas, warmupFrames = 5) {
        HigTheme(darkTheme = false, fontFamily = SnapshotInter) {
            Box(Modifier.fillMaxSize().background(Color(142, 142, 147))) {
                HigPageControl(
                    5, 2, null, Modifier.offset(146.dp, 421.dp),
                    currentColor = Color.White, dotColor = Color.White.copy(alpha = 0.45f),
                )
            }
        }
    }
}
