package foundation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.InternalComposeApi
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.currentComposer
import androidx.compose.ui.Alignment
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.action.HigButtonStyle
import io.tedd.cmp.hig.components.foundation.HigGlassContainer
import io.tedd.cmp.hig.components.foundation.systemGlassTintReader
import io.tedd.cmp.hig.components.foundation.HigGlassShape
import io.tedd.cmp.hig.components.foundation.HigGlassTint
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.LocalHigGlassTint
import io.tedd.cmp.hig.components.foundation.rememberHigAnchor
import io.tedd.cmp.hig.components.foundation.step
import io.tedd.cmp.hig.components.navigation.HigTabBarScope
import io.tedd.cmp.hig.components.navigation.HigToolbarScope
import io.tedd.cmp.hig.components.presentation.HigAlertScope
import io.tedd.cmp.hig.components.presentation.HigMenuScope
import io.tedd.cmp.hig.components.presentation.PopoverCompactAdaptation
import io.tedd.cmp.hig.components.presentation.rememberHigSheetState
import io.tedd.cmp.hig.icons.HigIcons
import org.jetbrains.skia.EncodedImageFormat
import snapshot.resetGlassZeroLag
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@Composable
private fun Probe(sink: MutableList<Int>) {
    val step = LocalHigGlassTint.current.step
    SideEffect { sink.add(step) }
}

/** 0.2.4 의 JVM 시그니처(Compose 컴파일러가 붙인 Composer·상태 비트 포함)가 0.3.0 클래스에 그대로 남아 0.2.x 바이너리가 링크되는지 확인한다. 기준은 태그 v0.2.4 산출물의 javap 출력이다. */
@OptIn(ExperimentalTestApi::class, InternalComposeApi::class)
class GlassTintBinaryCompatTest {
    private class Sig(val owner: String, val name: String, vararg val params: String)

    private val legacy = listOf(
        Sig("io.tedd.cmp.hig.components.action.HigButtonKt", "HigButton-YVnJamc", "kotlin.jvm.functions.Function0", "androidx.compose.ui.Modifier", "io.tedd.cmp.hig.components.action.HigButtonStyle", "io.tedd.cmp.hig.components.action.HigButtonSize", "io.tedd.cmp.hig.components.action.HigButtonRole", "boolean", "androidx.compose.ui.graphics.Color", "io.tedd.cmp.hig.tokens.haptics.HigImpact", "androidx.compose.foundation.interaction.MutableInteractionSource", "kotlin.jvm.functions.Function3", "androidx.compose.runtime.Composer", "int", "int"),
        Sig("io.tedd.cmp.hig.components.action.HigButtonKt", "HigButton-gMokZ80", "java.lang.String", "kotlin.jvm.functions.Function0", "androidx.compose.ui.Modifier", "io.tedd.cmp.hig.components.action.HigButtonStyle", "io.tedd.cmp.hig.components.action.HigButtonSize", "io.tedd.cmp.hig.components.action.HigButtonRole", "boolean", "io.tedd.cmp.hig.icons.HigGlyph", "androidx.compose.ui.graphics.Color", "io.tedd.cmp.hig.tokens.haptics.HigImpact", "androidx.compose.runtime.Composer", "int", "int"),
        Sig("io.tedd.cmp.hig.components.action.HigButtonKt", "HigIconButton-gMokZ80", "kotlin.jvm.functions.Function0", "io.tedd.cmp.hig.icons.HigGlyph", "java.lang.String", "androidx.compose.ui.Modifier", "io.tedd.cmp.hig.components.action.HigButtonStyle", "io.tedd.cmp.hig.components.action.HigButtonSize", "io.tedd.cmp.hig.components.action.HigButtonRole", "boolean", "androidx.compose.ui.graphics.Color", "io.tedd.cmp.hig.tokens.haptics.HigImpact", "androidx.compose.runtime.Composer", "int", "int"),
        Sig("io.tedd.cmp.hig.components.action.HigButtonKt", "HigFloatingButton", "kotlin.jvm.functions.Function0", "io.tedd.cmp.hig.icons.HigGlyph", "java.lang.String", "androidx.compose.ui.Modifier", "io.tedd.cmp.hig.components.action.HigFloatingSize", "boolean", "boolean", "io.tedd.cmp.hig.tokens.haptics.HigImpact", "androidx.compose.runtime.Composer", "int", "int"),
        Sig("io.tedd.cmp.hig.components.action.HigButtonKt", "HigBackButton", "kotlin.jvm.functions.Function0", "androidx.compose.ui.Modifier", "java.lang.String", "java.lang.String", "boolean", "androidx.compose.runtime.Composer", "int", "int"),
        Sig("io.tedd.cmp.hig.components.action.PullDownButtonKt", "HigPullDownButton", "kotlin.jvm.functions.Function2", "androidx.compose.ui.Modifier", "io.tedd.cmp.hig.components.action.HigButtonStyle", "io.tedd.cmp.hig.components.action.HigButtonSize", "boolean", "kotlin.jvm.functions.Function1", "androidx.compose.runtime.Composer", "int", "int"),
        Sig("io.tedd.cmp.hig.components.foundation.GlassLayersKt", "higGlass-xqIIw2o", "androidx.compose.ui.Modifier", "io.tedd.cmp.hig.components.foundation.HigGlassShape", "io.tedd.cmp.hig.components.foundation.HigGlassMaterial", "androidx.compose.ui.graphics.Color", "androidx.compose.runtime.Composer", "int", "int"),
        Sig("io.tedd.cmp.hig.components.foundation.GlassLayersKt", "HigGlassContainer", "kotlin.jvm.functions.Function3", "androidx.compose.ui.Modifier", "kotlin.jvm.functions.Function3", "androidx.compose.runtime.Composer", "int", "int"),
        Sig("io.tedd.cmp.hig.components.foundation.HigThemeKt", "HigTheme", "boolean", "io.tedd.cmp.hig.tokens.color.DynamicColor", "io.tedd.cmp.hig.tokens.a11y.HigAccessibility", "androidx.compose.ui.text.font.FontFamily", "androidx.compose.ui.unit.LayoutDirection", "boolean", "boolean", "kotlin.jvm.functions.Function2", "androidx.compose.runtime.Composer", "int", "int"),
        Sig("io.tedd.cmp.hig.components.foundation.ScaffoldKt", "HigScaffold-1YH7lEI", "androidx.compose.ui.Modifier", "kotlin.jvm.functions.Function2", "kotlin.jvm.functions.Function2", "kotlin.jvm.functions.Function2", "io.tedd.cmp.hig.components.foundation.FabPosition", "long", "androidx.compose.foundation.layout.WindowInsets", "kotlin.jvm.functions.Function3", "androidx.compose.runtime.Composer", "int", "int"),
        Sig("io.tedd.cmp.hig.components.input.SearchFieldKt", "HigSearchField", "androidx.compose.foundation.text.input.TextFieldState", "androidx.compose.ui.Modifier", "java.lang.String", "boolean", "kotlin.jvm.functions.Function1", "kotlin.jvm.functions.Function1", "java.lang.String", "java.lang.String", "io.tedd.cmp.hig.components.input.HigSearchFieldStyle", "androidx.compose.runtime.Composer", "int", "int"),
        Sig("io.tedd.cmp.hig.components.navigation.NavigationBarKt", "HigNavigationBar", "java.lang.String", "androidx.compose.ui.Modifier", "io.tedd.cmp.hig.components.navigation.TitleDisplayMode", "java.lang.String", "kotlin.jvm.functions.Function3", "kotlin.jvm.functions.Function3", "kotlin.jvm.functions.Function2", "androidx.compose.foundation.layout.WindowInsets", "androidx.compose.runtime.Composer", "int", "int"),
        Sig("io.tedd.cmp.hig.components.navigation.NavigationBarKt", "HigNavBarGroup", "androidx.compose.ui.Modifier", "kotlin.jvm.functions.Function3", "androidx.compose.runtime.Composer", "int", "int"),
        Sig("io.tedd.cmp.hig.components.navigation.SplitViewKt", "HigSplitView", "androidx.compose.ui.Modifier", "io.tedd.cmp.hig.components.navigation.HigSplitState", "io.tedd.cmp.hig.components.navigation.SplitVisibility", "androidx.compose.foundation.layout.WindowInsets", "kotlin.jvm.functions.Function2", "kotlin.jvm.functions.Function2", "kotlin.jvm.functions.Function2", "androidx.compose.runtime.Composer", "int", "int"),
        Sig("io.tedd.cmp.hig.components.navigation.TabBarKt", "HigTabBar", "int", "kotlin.jvm.functions.Function1", "androidx.compose.ui.Modifier", "boolean", "kotlin.jvm.functions.Function2", "io.tedd.cmp.hig.components.navigation.HigSearchTab", "androidx.compose.foundation.layout.WindowInsets", "kotlin.jvm.functions.Function1", "androidx.compose.runtime.Composer", "int", "int"),
        Sig("io.tedd.cmp.hig.components.navigation.ToolbarKt", "HigToolbar", "androidx.compose.ui.Modifier", "kotlin.jvm.functions.Function1", "androidx.compose.foundation.layout.WindowInsets", "kotlin.jvm.functions.Function1", "androidx.compose.runtime.Composer", "int", "int"),
        Sig("io.tedd.cmp.hig.components.presentation.HigAlertKt", "HigAlert", "boolean", "kotlin.jvm.functions.Function0", "java.lang.String", "java.lang.String", "androidx.compose.ui.Modifier", "kotlin.jvm.functions.Function2", "kotlin.jvm.functions.Function1", "androidx.compose.runtime.Composer", "int", "int"),
        Sig("io.tedd.cmp.hig.components.presentation.HigConfirmationDialogKt", "HigConfirmationDialog", "boolean", "kotlin.jvm.functions.Function0", "java.lang.String", "java.lang.String", "androidx.compose.ui.Modifier", "io.tedd.cmp.hig.components.foundation.HigAnchor", "kotlin.jvm.functions.Function1", "androidx.compose.runtime.Composer", "int", "int"),
        Sig("io.tedd.cmp.hig.components.presentation.HigPopoverKt", "HigPopover-eHTjO5g", "boolean", "kotlin.jvm.functions.Function0", "io.tedd.cmp.hig.components.foundation.HigAnchor", "androidx.compose.ui.Modifier", "io.tedd.cmp.hig.components.presentation.PopoverEdge", "float", "io.tedd.cmp.hig.components.presentation.PopoverCompactAdaptation", "kotlin.jvm.functions.Function2", "androidx.compose.runtime.Composer", "int", "int"),
        Sig("io.tedd.cmp.hig.components.presentation.HigSheetKt", "HigSheet-MCjU-c8", "io.tedd.cmp.hig.components.presentation.HigSheetState", "kotlin.jvm.functions.Function0", "androidx.compose.ui.Modifier", "boolean", "boolean", "boolean", "kotlin.jvm.functions.Function0", "androidx.compose.ui.unit.Dp", "androidx.compose.foundation.layout.WindowInsets", "java.lang.String", "kotlin.jvm.functions.Function3", "kotlin.jvm.functions.Function2", "androidx.compose.runtime.Composer", "int", "int", "int"),
    )

    private object Def

    private class Probes(val sink: MutableList<Int>) {
        val plain: @Composable () -> Unit = { Probe(sink) }
        val row: @Composable RowScope.() -> Unit = { Probe(sink) }
        val box: @Composable BoxScope.() -> Unit = { Probe(sink) }
        val padded: @Composable (PaddingValues) -> Unit = { Probe(sink) }
    }

    private class Case(val name: String, val probe: Boolean, val args: @Composable Probes.() -> List<Any?>)

    private val none: () -> Unit = {}
    private val ignore: (Any?) -> Unit = {}
    private val menu: HigMenuScope.() -> Unit = { item("One") {} }
    private val tabs: HigTabBarScope.() -> Unit = { item(HigIcons.Plus, "a") }
    private val toolbar: HigToolbarScope.() -> Unit = { group { button(HigIcons.Plus, "p") {} } }
    private val alert: HigAlertScope.() -> Unit = { action("OK") }

    private val cases = listOf(
        Case("HigButton-YVnJamc", true) { listOf(none, Def, Def, Def, Def, Def, Def, Def, Def, row) },
        Case("HigButton-gMokZ80", false) { listOf("t", none, Def, HigButtonStyle.Glass, Def, Def, Def, Def, Def, Def) },
        Case("HigIconButton-gMokZ80", false) { listOf(none, HigIcons.Plus, "p", Def, Def, Def, Def, Def, Def, Def) },
        Case("HigFloatingButton", false) { listOf(none, HigIcons.Plus, "p", Def, Def, Def, Def, Def) },
        Case("HigBackButton", false) { listOf(none, Def, Def, Def, Def) },
        Case("HigPullDownButton", true) { listOf(plain, Def, Def, Def, Def, menu) },
        Case("higGlass-xqIIw2o", false) { listOf(Modifier, HigGlassShape.Capsule, Def, Def) },
        Case("HigGlassContainer", true) { listOf(none3, Def, box) },
        Case("HigTheme", true) { listOf(Def, Def, Def, Def, Def, Def, Def, plain) },
        Case("HigScaffold-1YH7lEI", true) { listOf(Def, Def, Def, Def, Def, Def, Def, padded) },
        Case("HigSearchField", false) { listOf(TextFieldState(), Def, Def, Def, Def, Def, Def, Def, Def) },
        Case("HigNavigationBar", true) { listOf("t", Def, Def, Def, row, Def, Def, Def) },
        Case("HigNavBarGroup", true) { listOf(Def, row) },
        Case("HigSplitView", true) { listOf(Def, Def, Def, Def, plain, Def, none2) },
        Case("HigTabBar", false) { listOf(0, ignore, Def, Def, Def, Def, Def, tabs) },
        Case("HigToolbar", false) { listOf(Def, Def, Def, toolbar) },
        Case("HigAlert", true) { listOf(true, none, "t", Def, Def, plain, alert) },
        Case("HigConfirmationDialog", false) { listOf(true, none, "t", "m", Def, Def, alert) },
        Case("HigPopover-eHTjO5g", true) { listOf(true, none, rememberHigAnchor(), Def, Def, Def, PopoverCompactAdaptation.Popover, plain) },
        Case("HigSheet-MCjU-c8", true) { listOf(rememberHigSheetState(), none, Def, Def, Def, Def, Def, Def, Def, Def, Def, plain) },
    )

    private val none2: @Composable () -> Unit = {}
    private val none3: @Composable BoxScope.() -> Unit = {}

    private fun zero(type: String): Any? = when (type) {
        "boolean" -> false
        "int" -> 0
        "long" -> 0L
        "float" -> 0f
        "double" -> 0.0
        else -> null
    }

    @Composable
    private fun invokeHidden(case: Case, probes: Probes): Any? {
        val sig = legacy.single { it.name == case.name }
        val method = Class.forName(sig.owner).declaredMethods.single { it.name == sig.name && it.parameterTypes.map(Class<*>::getName) == sig.params.toList() }
        val composerAt = sig.params.indexOf("androidx.compose.runtime.Composer")
        val args = case.args(probes)
        assertEquals(composerAt, args.size, "${case.name} 인자 수")
        val receiverSlots = if (case.name.startsWith("higGlass")) 1 else 0
        var mask = 0
        val values = arrayOfNulls<Any?>(sig.params.size)
        for (i in 0 until composerAt) {
            val a = args[i]
            if (a === Def) {
                mask = mask or (1 shl (i - receiverSlots))
                values[i] = zero(sig.params[i])
            } else {
                values[i] = a
            }
        }
        values[composerAt] = currentComposer
        for (i in composerAt + 1 until sig.params.size) values[i] = 0
        values[sig.params.size - 1] = mask
        return method.invoke(null, *values)
    }

    @Composable
    private fun Hidden(case: Case, probes: Probes) {
        val result = invokeHidden(case, probes)
        if (result is Modifier) Box(Modifier.size(120.dp).then(result))
    }

    private fun renderPixels(themeTint: HigGlassTint, content: @Composable () -> Unit): ByteArray {
        System.setProperty("java.awt.headless", "true")
        val frames = LongArray(40) { 16_666_667L * (it + 1) }
        val scene = ImageComposeScene(width = 600, height = 360, density = Density(3f)) {
            HigTheme(darkTheme = false, hapticsEnabled = false, glassTint = themeTint) {
                HigGlassContainer({ Box(Modifier.fillMaxSize().background(Color.Red)) { Box(Modifier.fillMaxSize(0.5f).background(Color.Blue)) } }, Modifier.fillMaxSize()) {
                    Box(Modifier.align(Alignment.Center)) { content() }
                }
            }
        }
        return try {
            frames.dropLast(1).forEach { scene.render(it) }
            checkNotNull(scene.render(frames.last()).encodeToData(EncodedImageFormat.PNG)).bytes
        } finally {
            scene.close()
            resetGlassZeroLag()
        }
    }

    /** 0.2.x HIDDEN 오버로드 전부를 리플렉션으로 호출해, 강도 인자 생략 시 호출 측 테마 강도(Clear)가 글래스 렌더나 하위 [LocalHigGlassTint] 에 전달되는지 확인한다. HigTheme 오버로드만 강도 인자를 받는 시그니처의 기본 강도인 시스템 강도([rememberSystemGlassTint])를 따르므로, 시스템 강도를 Tinted 로 바꿔 확인한다. */
    @Test fun hiddenOverloadsDelegateThemeTint() {
        assertEquals(legacy.map { it.name }, cases.map { it.name }, "HIDDEN 오버로드 목록과 사례 불일치")
        val failures = mutableListOf<String>()
        for (case in cases) {
            if (case.probe) {
                val sink = mutableListOf<Int>()
                val expected = if (case.name == "HigTheme") 20 else 0
                val reader = systemGlassTintReader
                systemGlassTintReader = { HigGlassTint.Tinted }
                runCatching {
                    runComposeUiTest {
                        val probes = Probes(sink)
                        setContent { HigTheme(glassTint = HigGlassTint.Clear) { Hidden(case, probes) } }
                        waitForIdle()
                    }
                }.onFailure { failures += "${case.name}: 호출 실패 ${it.cause ?: it}" }
                systemGlassTintReader = reader
                if (sink.isEmpty() || sink.any { it != expected }) failures += "${case.name}: 본 단계 $sink, 기대 $expected"
            } else {
                runCatching {
                    val clear = renderPixels(HigGlassTint.Clear) { Hidden(case, Probes(mutableListOf())) }
                    val tinted = renderPixels(HigGlassTint.Tinted) { Hidden(case, Probes(mutableListOf())) }
                    if (clear.contentEquals(tinted)) failures += "${case.name}: 테마 강도가 렌더에 반영되지 않음"
                }.onFailure { failures += "${case.name}: 호출 실패 ${it.cause ?: it}" }
            }
        }
        assertTrue(failures.isEmpty(), failures.joinToString("\n"))
    }

    @Test fun everyZeroTwoSignatureStillExists() {
        val missing = legacy.filter { sig ->
            Class.forName(sig.owner).declaredMethods.none { it.name == sig.name && it.parameterTypes.map(Class<*>::getName) == sig.params.toList() }
        }
        assertTrue(missing.isEmpty(), "0.2.x 시그니처 누락: " + missing.joinToString { it.owner.substringAfterLast('.') + "." + it.name })
    }
}
