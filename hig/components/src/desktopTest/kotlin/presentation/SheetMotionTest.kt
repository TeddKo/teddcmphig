package presentation

import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import io.tedd.cmp.hig.tokens.motion.MotionToken
import java.io.File
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * 모션 토큰 적합 검증(J §6.3): iOS CA 로그(`goldens/ios-native/sheet-motion.jsonl`)의 position CASpringAnimation (m, k, c) 를
 * 0 -> 1 로 수치 적분한 궤적과, 우리 토큰을 Compose 스프링으로 샘플한 궤적을 비교한다.
 * 수용: RMS <= 이동량의 3%, 정착(2% 이내 유지) 시간 +-10%(또는 +-30ms).
 */
class SheetMotionTest {
    private class Ca(val m: Float, val k: Float, val c: Float)

    private fun log(segment: String): Ca {
        val f = File(System.getProperty("hig.goldenDir"), "../ios-native/sheet-motion.jsonl")
        var seg = ""
        for (line in f.readLines()) {
            Regex("\"marker\":\"([^\"]+)\"").find(line)?.let { seg = it.groupValues[1]; return@let }
            if (seg != segment || "\"keyPath\":\"position\"" !in line || "CASpringAnimation" !in line) continue
            fun n(key: String) = Regex("\"$key\":([0-9.eE+-]+)").find(line)!!.groupValues[1].toFloat()
            return Ca(n("mass"), n("stiffness"), n("damping"))
        }
        error("로그에 $segment position 스프링 없음")
    }

    private fun native(ca: Ca, t: Float): Float {
        var x = 0f
        var v = 0f
        val dt = 0.0005f
        var s = 0f
        while (s < t) { v += (-ca.k * (x - 1f) - ca.c * v) / ca.m * dt; x += v * dt; s += dt }
        return x
    }

    private fun ours(token: MotionToken, t: Float): Float {
        val vec = spring<Float>(token.spring.dampingRatio, token.spring.stiffness, Spring.DefaultDisplacementThreshold)
            .vectorize(Float.VectorConverter)
        return vec.getValueFromNanos((t * 1e9).toLong(), AnimationVector1D(0f), AnimationVector1D(1f), AnimationVector1D(0f)).value
    }

    private fun settle(f: (Float) -> Float): Float {
        var last = 0f
        var t = 0f
        while (t < 3f) { if (abs(f(t) - 1f) > 0.02f) last = t; t += 0.005f }
        return last
    }

    private fun check(segment: String, token: MotionToken, rmsMax: Float = 0.03f) {
        val ca = log(segment)
        var sum = 0f
        var n = 0
        var t = 0f
        while (t <= 1.5f) { val d = native(ca, t) - ours(token, t); sum += d * d; n++; t += 0.01f }
        val rms = sqrt(sum / n)
        val sn = settle { native(ca, it) }
        val so = settle { ours(token, it) }
        println("SHEETMOTION $segment ${token.name} rms=${"%.4f".format(rms)} settleNative=${"%.3f".format(sn)} settleOurs=${"%.3f".format(so)}")
        assertTrue(rms <= rmsMax, "$segment RMS $rms")
        assertTrue(abs(so - sn) <= maxOf(0.1f * sn, 0.03f), "$segment 정착 $sn vs $so")
    }

    @Test fun detentChangeMatchesNative() = check("sheet.medium->large", MotionToken.SheetDetent)
    private fun oursPresent(t: Float): Float {
        val vec = spring<Float>(MotionToken.SheetPresent.spring.dampingRatio, MotionToken.SheetPresent.spring.stiffness, Spring.DefaultDisplacementThreshold)
            .vectorize(Float.VectorConverter)
        return vec.getValueFromNanos((t * 1e9).toLong(), AnimationVector1D(0f), AnimationVector1D(1f), AnimationVector1D(0f)).value
    }

    private fun reach(p: Float, f: (Float) -> Float): Float { var t = 0f; while (f(t) < p && t < 3f) t += 0.005f; return t }

    /** 등장: 프레젠테이션 표본의 유효 거동(98% 도달 0.30s, ω25 ζ1.2). CA 파라미터 직환산(과감쇠)은 1.5s 라 쓰지 않는다. */
    @Test fun presentReachesNinetyEightPercentAtMeasuredTime() {
        val t98 = reach(0.98f) { oursPresent(it) }
        val tCa = reach(0.95f) { native(log("sheet.present"), it) }
        println("SHEETMOTION sheet.present t98 ours=${"%.3f".format(t98)} (측정 0.30) CA직환산 t95=${"%.3f".format(tCa)}")
        assertTrue(abs(t98 - 0.30f) <= 0.05f, "등장 98% 도달 $t98")
    }

    /** 해제: 토큰은 보이는 구간 적합(ω27.5 ζ1.3, 0.23s). 95% 도달이 0.4s 이내. */
    @Test fun dismissReachesOffscreenQuickly() {
        val t95 = reach(0.95f) { ours(MotionToken.SheetDismiss, it) }
        println("SHEETMOTION sheet.dismiss t95 ours=${"%.3f".format(t95)} (측정 0.23)")
        assertTrue(t95 <= 0.4f, "해제 95% 도달 $t95")
    }
}
