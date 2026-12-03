@file:OptIn(io.tedd.cmp.hig.glass.ExperimentalGlassApi::class)

package io.tedd.cmp.hig.components.glassshot

import android.graphics.Bitmap
import android.os.Build
import android.os.ParcelFileDescriptor
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import io.tedd.cmp.hig.glass.debug.Counts
import io.tedd.cmp.hig.glass.debug.GlassDebug
import io.tedd.cmp.hig.glass.debug.NoCounters
import io.tedd.cmp.hig.glass.debug.RecordingGlassCounters
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.tokens.color.HigColors
import org.junit.After
import org.junit.AssumptionViolatedException
import org.junit.Rule
import org.junit.rules.TestRule
import org.junit.runners.model.Statement
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** 호스트(JVM, Robolectric) 실행 여부. Gradle 이 호스트 시험에만 `glassshot.outDir` 을 준다. */
internal val HOST = System.getProperty("glassshot.outDir") != null

/** 호스트에서 스냅샷 준비·정착에 쓰는 고정 프레임 수. 소프트웨어 그리기는 매번 전체 재기록이라 계수가 안정되지 않으므로 계수 안정 대기를 쓰지 않는다. */
internal const val HOST_WARM_FRAMES = 30

/** 글래스 스크린샷 시험 전용 빈 액티비티. */
class GlassShotActivity : ComponentActivity()

/**
 * 화소 판정 임계값. 실기 보정 전 초기값이며 근거를 함께 적는다. 채널 차이는 0..255 최대 채널 거리.
 */
internal object Tol {
    /** 그림자(검정 알파 0.1 = 25.5)와 안티앨리어싱 여유를 더한 값. 이보다 크게 바뀐 화소는 그림자가 아니라 글래스 면·블록이다. */
    const val SHADOW_DELTA = 32

    /** 안 그린 바깥 영역에서 허용하는 변경 화소 수. 디더링·래스터 오차 몇 점만 허용한다. */
    const val LEAK_MAX_PIXELS = 24

    /** 그림자 도달 거리 = 2 x (번짐 반경 24dp + 오프셋 4dp). 이 밖은 배경과 같아야 한다. */
    const val KEEP_OUT_DP = 56f

    /** 라벨·아이콘 색 근접 허용 거리. 안티앨리어싱 가장자리 혼합을 받아들이는 값. */
    const val INK_DISTANCE = 40

    /** 항목 칸에서 라벨·아이콘 색 화소가 차지해야 할 최소 비율. 24dp 아이콘 + 10sp 라벨의 획 면적(칸의 수 %)보다 충분히 작게 잡았다. */
    const val INK_MIN_FRACTION = 0.005f

    /** 캡슐 모서리 탐침 위치 = 반경 x 0.15. 0.3 은 원 둘레(거리 0.99r)라 경계이고 0.15 는 둘레 밖 1.2r 이다. */
    const val CORNER_PROBE = 0.15f

    /** 글래스 안쪽 휘도 표준편차 하한. 평면 채움은 0 에 가깝고 줄무늬가 굴절·블러로 남으면 수 단계 이상이다. */
    const val MIN_STDDEV = 2.0f

    /** 같은 자리 배경 대비 평균 채널 차이 하한. 틴트·블러·림이 배경과 구분되는 최소량. */
    const val MIN_DIFF = 4.0f

    /** ProminentGlass 내부에서 채움색 근접 화소가 차지해야 할 최소 비율. 라벨 잉크(약 20%) 와 림을 제외한 과반 근처. */
    const val FILL_MIN_FRACTION = 0.4f

    /** 채움색 근접 허용 거리. 글래스 블러·림 혼합으로 색이 약간 밀리는 폭. */
    const val FILL_DISTANCE = 56

    /** 흰 슬래브 판정 휘도. 이 이상이 라벨 밖 비흰색 배경 화소의 10% 를 넘으면 불투명 흰 판이 깔린 것이다. */
    const val WHITE_LUMA = 235
    const val WHITE_MAX_FRACTION = 0.1f

    /** 스크림 균일성: 같은 화소의 (그린 값 / 배경 값) 비율 산포 상한. 스크림은 화면 전체에 일정 알파라 비율이 일정해야 한다. */
    const val SCRIM_RATIO_SPREAD = 0.08f

    /** 드래그 위치 판정 허용 오차(px). 정수 반올림과 한 프레임 보간 여유. */
    const val POSITION_PX = 2f

    const val READY_TIMEOUT_MS = 8_000L
    const val STABLE_POLLS = 12
    const val IDLE_WINDOW_MS = 600L
}

internal class PxRect(val l: Int, val t: Int, val r: Int, val b: Int) {
    val w get() = r - l
    val h get() = b - t
    fun inflate(m: Int) = PxRect(l - m, t - m, r + m, b + m)
}

internal fun Rect.px() = PxRect(left.roundToInt(), top.roundToInt(), right.roundToInt(), bottom.roundToInt())

internal class Shot(val bmp: Bitmap) {
    val w = bmp.width
    val h = bmp.height
    private val px = IntArray(w * h).also { bmp.getPixels(it, 0, w, 0, 0, w, h) }
    fun at(x: Int, y: Int) = px[y.coerceIn(0, h - 1) * w + x.coerceIn(0, w - 1)]
    fun clip(r: PxRect) = PxRect(r.l.coerceIn(0, w), r.t.coerceIn(0, h), r.r.coerceIn(0, w), r.b.coerceIn(0, h))
}

private fun ch(c: Int, s: Int) = (c shr s) and 0xFF

internal fun dist(a: Int, b: Int) = max(abs(ch(a, 16) - ch(b, 16)), max(abs(ch(a, 8) - ch(b, 8)), abs(ch(a, 0) - ch(b, 0))))

internal fun luma(c: Int) = 0.299f * ch(c, 16) + 0.587f * ch(c, 8) + 0.114f * ch(c, 0)

internal fun Shot.lumaStddev(r: PxRect): Float {
    val c = clip(r)
    var n = 0
    var s = 0.0
    var s2 = 0.0
    for (y in c.t until c.b) for (x in c.l until c.r) {
        val l = luma(at(x, y)).toDouble()
        s += l; s2 += l * l; n++
    }
    if (n == 0) return 0f
    val m = s / n
    return sqrt((s2 / n - m * m).coerceAtLeast(0.0)).toFloat()
}

internal fun Shot.meanDiff(other: Shot, r: PxRect): Float {
    val c = clip(r)
    var n = 0
    var s = 0L
    for (y in c.t until c.b) for (x in c.l until c.r) { s += dist(at(x, y), other.at(x, y)); n++ }
    return if (n == 0) 0f else s.toFloat() / n
}

internal fun Shot.fractionNear(r: PxRect, colors: List<Color>, tol: Int): Float {
    val c = clip(r)
    val targets = colors.map { it.toArgb() }
    var n = 0
    var hit = 0
    for (y in c.t until c.b) for (x in c.l until c.r) {
        n++
        val p = at(x, y)
        if (targets.any { dist(p, it) <= tol }) hit++
    }
    return if (n == 0) 0f else hit.toFloat() / n
}

/**
 * [inner] 안에서 [hole] 밖이고 [bare] 에서는 흰색이 아니던 화소 중 지금 흰색인 비율. 라벨 글리프(흰 글자)와 원래 흰 배경을 세지 않아
 * 컨트롤 뒤에 불투명 흰 판이 깔려 줄무늬가 가려진 경우만 잡는다. 대상 화소가 없으면 0.
 */
internal fun Shot.fractionWhiteAdded(bare: Shot, inner: PxRect, hole: PxRect): Float {
    val c = clip(inner)
    var n = 0
    var hit = 0
    for (y in c.t until c.b) for (x in c.l until c.r) {
        if (x in hole.l until hole.r && y in hole.t until hole.b) continue
        if (luma(bare.at(x, y)) >= Tol.WHITE_LUMA) continue
        n++
        if (luma(at(x, y)) >= Tol.WHITE_LUMA) hit++
    }
    return if (n == 0) 0f else hit.toFloat() / n
}

/** 캡슐 [box] 를 반경의 0.35 배 안쪽으로 줄인 영역. 림·그림자 가장자리를 피하고 네 모서리가 원 안에 든다. */
internal fun capsuleInterior(box: PxRect): PxRect {
    val m = (minOf(box.w, box.h) / 2f * 0.35f).roundToInt()
    return PxRect(box.l + m, box.t + m, box.r - m, box.b - m)
}

internal class Leak(val count: Int, val box: PxRect?)

/** [keepOut] 을 [margin] 만큼 부풀린 영역 밖에서 [bare] 와 [Tol.SHADOW_DELTA] 넘게 다른 화소 수와 그 외곽 상자. */
internal fun Shot.leakOutside(bare: Shot, keepOut: List<PxRect>, margin: Int): Leak {
    val zones = keepOut.map { it.inflate(margin) }
    var n = 0
    var l = Int.MAX_VALUE
    var t = Int.MAX_VALUE
    var r = -1
    var b = -1
    for (y in 0 until h) for (x in 0 until w) {
        if (zones.any { x in it.l until it.r && y in it.t until it.b }) continue
        if (dist(at(x, y), bare.at(x, y)) > Tol.SHADOW_DELTA) {
            n++
            l = minOf(l, x); t = minOf(t, y); r = maxOf(r, x); b = maxOf(b, y)
        }
    }
    return Leak(n, if (n == 0) null else PxRect(l, t, r + 1, b + 1))
}

/** 캡슐 [box] 네 모서리의 반경 x [Tol.CORNER_PROBE] 안쪽 점이 [bare] 와 그림자 폭 이내로만 다른지. 어긋난 모서리 목록을 돌려준다. */
internal fun Shot.capsuleCornerFailures(bare: Shot, box: PxRect): List<String> {
    val r = minOf(box.w, box.h) / 2f
    val o = (r * Tol.CORNER_PROBE).roundToInt()
    val pts = listOf(
        "좌상" to (box.l + o to box.t + o),
        "우상" to (box.r - 1 - o to box.t + o),
        "좌하" to (box.l + o to box.b - 1 - o),
        "우하" to (box.r - 1 - o to box.b - 1 - o),
    )
    return pts.mapNotNull { (name, p) ->
        val d = dist(at(p.first, p.second), bare.at(p.first, p.second))
        if (d > Tol.SHADOW_DELTA) "$name d=$d" else null
    }
}

/** 캡슐 끝 둥근 부분에서 글자·아이콘을 피해 잡은 탐침 영역(왼쪽 끝, 반경 0.35~0.8, 세로 중앙 +-0.45r). */
internal fun capsuleProbe(box: PxRect): PxRect {
    val r = minOf(box.w, box.h) / 2f
    val cy = (box.t + box.b) / 2f
    return PxRect((box.l + 0.35f * r).roundToInt(), (cy - 0.45f * r).roundToInt(), (box.l + 0.8f * r).roundToInt(), (cy + 0.45f * r).roundToInt())
}

/** 줄무늬·글씨 행이 있는 배경. 라벨색(검정 계열)과 강조색(파랑 계열)을 쓰지 않아 라벨 판정과 섞이지 않는다. */
@Composable
internal fun TexturedBackdrop(c: HigColors, modifier: Modifier = Modifier) {
    val stripes = listOf(c.systemRed, c.systemOrange, c.systemGreen, c.systemPurple, c.systemPink, c.systemYellow)
    Column(modifier.background(c.systemBackground)) {
        repeat(40) { i ->
            Box(Modifier.fillMaxWidth().height(12.dp).background(stripes[i % stripes.size]))
            HigText("Row $i  lorem ipsum dolor sit amet consectetur", color = c.systemGray, maxLines = 1, modifier = Modifier.fillMaxWidth().height(20.dp))
        }
    }
}

abstract class GlassShotBase {
    @get:Rule(order = 0) val hostSkip = TestRule { base, _ ->
        object : Statement() {
            override fun evaluate() {
                try {
                    base.evaluate()
                } catch (e: Throwable) {
                    val unsupported = generateSequence(e) { it.cause }.any { HOST && it.message?.contains("cannot swizzle value of type 'shader'") == true }
                    if (unsupported) throw AssumptionViolatedException("Robolectric 네이티브 Skia 가 RuntimeShader(AGSL) 의 shader 유니폼 스위즐을 컴파일하지 못해 API 33+ R-Shader 경로는 호스트에서 평가 불가", e)
                    throw e
                }
            }
        }
    }

    @get:Rule(order = 1) val rule = createAndroidComposeRule<GlassShotActivity>()

    internal val counters = RecordingGlassCounters()
    internal lateinit var colors: HigColors
    internal var showControl by mutableStateOf(false)
    private val instr get() = InstrumentationRegistry.getInstrumentation()

    /** 테마·오버레이 층까지 감싸는 장면 최상위에서 센 포인터 이벤트 수(시트는 테마 안의 오버레이 층에 그려져 장면 상자 안에 없다). 한 이벤트당 한 번만 기다리는 단일 패스 루프라 한 이벤트가 두 번 세어지거나 빠지지 않는다. */
    internal val pointerEvents = AtomicInteger()

    internal val density get() = rule.activity.resources.displayMetrics.density

    @After fun restoreCounters() { GlassDebug.counters = NoCounters }

    internal fun bucket(name: String) = rule.runOnUiThread { counters.bucket = name }

    internal fun buckets(): Map<String, Counts> {
        var m: Map<String, Counts> = emptyMap()
        rule.runOnUiThread { m = counters.snapshotBuckets() }
        return m
    }

    /** 누적 계수가 [Tol.STABLE_POLLS] 번 연속 변하지 않을 때까지(= 스냅샷 준비·정착 끝) 조건 대기. 임의 슬립 대신 계수 안정을 본다. */
    internal fun awaitQuiescent(requireDraw: Boolean) {
        if (HOST) {
            repeat(HOST_WARM_FRAMES) { pumpFrame(rule.activity); rule.mainClock.advanceTimeByFrame() }
            return
        }
        var prev: Map<String, Counts>? = null
        var stable = 0
        rule.waitUntil(Tol.READY_TIMEOUT_MS) {
            pumpFrame(rule.activity)
            val now = buckets()
            stable = if (now == prev) stable + 1 else 0
            prev = now
            stable >= Tol.STABLE_POLLS && (!requireDraw || now.values.sumOf { it.glassDraws } > 0)
        }
    }

    /** 컨트롤을 숨긴 채 장면을 올린다. [fullScreen] 이 false 면 360x640dp 고정 장면. */
    internal fun setScene(fullScreen: Boolean = false, controls: @Composable BoxScope.() -> Unit) {
        GlassDebug.counters = counters
        rule.setContent {
            Box(Modifier.fillMaxSize().pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                        pointerEvents.incrementAndGet()
                    }
                }
            }) {
                HigTheme(darkTheme = false) {
                    val c = HigTheme.colors
                    SideEffect { colors = c }
                    Box(if (fullScreen) Modifier.fillMaxSize() else Modifier.size(360.dp, 640.dp)) {
                        TexturedBackdrop(c, Modifier.fillMaxSize())
                        if (showControl) controls()
                    }
                }
            }
        }
        rule.waitForIdle()
    }

    /** 컨트롤을 보이고 글래스 스냅샷이 준비돼 계수가 안정될 때까지 기다린다. */
    internal fun reveal() {
        rule.runOnUiThread { showControl = true }
        awaitQuiescent(requireDraw = true)
    }

    /** 장면을 [Shot] 쌍(컨트롤 없는 배경, 컨트롤 있는 화면)으로 찍고 PNG 로 저장한다. */
    internal fun shoot(name: String, fullScreen: Boolean = false, controls: @Composable BoxScope.() -> Unit): Pair<Shot, Shot> {
        setScene(fullScreen, controls)
        val bare = capture()
        save("${name}_bare", bare)
        reveal()
        val shot = capture()
        save(name, shot)
        return bare to shot
    }

    internal fun capture(): Shot {
        rule.waitForIdle()
        if (Build.VERSION.SDK_INT >= 26) return Shot(rule.onRoot().captureToImage().asAndroidBitmap())
        val loc = IntArray(2)
        var size = 0 to 0
        rule.runOnUiThread {
            val v = rule.activity.findViewById<View>(android.R.id.content)
            v.getLocationOnScreen(loc)
            size = v.width to v.height
        }
        val full = instr.uiAutomation.takeScreenshot()
        return Shot(Bitmap.createBitmap(full, loc[0], loc[1], size.first, size.second))
    }

    internal fun bounds(tag: String): PxRect = rule.onNodeWithTag(tag).fetchSemanticsNode().boundsInRoot.px()

    internal fun SemanticsNodeInteraction.pxBounds(): PxRect = fetchSemanticsNode().boundsInRoot.px()

    /** 호스트(JVM) 시험이면 `glassshot.outDir` 아래, 실기면 `<scene>_api<SDK>.png` 로 앱 외부 파일 디렉터리에 저장하고, 제거 뒤에도 남도록 /data/local/tmp/glass-shots 로 복사한다. */
    private fun save(name: String, shot: Shot) {
        val hostDir = System.getProperty("glassshot.outDir")
        if (hostDir != null) {
            val file = File(hostDir).also { it.mkdirs() }.resolve("${name}_api${Build.VERSION.SDK_INT}.png")
            file.outputStream().use { shot.bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            println("GLASS_SHOT ${file.absolutePath}")
            return
        }
        val dir = instr.targetContext.getExternalFilesDir("glass-shots") ?: return
        val file = File(dir, "${name}_api${Build.VERSION.SDK_INT}.png")
        file.outputStream().use { shot.bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        runCatching {
            shell("mkdir -p /data/local/tmp/glass-shots")
            shell("cp ${file.absolutePath} /data/local/tmp/glass-shots/")
        }
    }

    private fun shell(cmd: String) {
        ParcelFileDescriptor.AutoCloseInputStream(instr.uiAutomation.executeShellCommand(cmd)).use { it.readBytes() }
    }
}
