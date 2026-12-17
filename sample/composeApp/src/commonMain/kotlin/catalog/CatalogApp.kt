package io.tedd.cmp.hig.sample.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.LayoutDirection
import io.tedd.cmp.hig.components.adaptive.HigFoldState
import io.tedd.cmp.hig.components.adaptive.HigPosture
import io.tedd.cmp.hig.components.adaptive.ProvideHigFoldOverride
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.foundation.SystemBars
import io.tedd.cmp.hig.components.navigation.HigNavigationStack
import io.tedd.cmp.hig.components.navigation.rememberHigNavigationState
import io.tedd.cmp.hig.tokens.a11y.HigAccessibility
import io.tedd.cmp.hig.tokens.a11y.rememberHigAccessibility
import io.tedd.cmp.hig.sample.GOLDEN_SCENES
import io.tedd.cmp.hig.sample.GoldenScene
import io.tedd.cmp.hig.sample.GoldenVariant
import io.tedd.cmp.hig.sample.scenes.SceneRenderer

private sealed interface Screen {
    data object Home : Screen
    data object Settings : Screen
    data class Page(val entry: CatalogEntry) : Screen
}

/**
 * 카탈로그 루트. 진입점은 `HigTheme { CatalogApp(scene, variant) }` 로 호출한다.
 * [scene]: null = 홈, 골든 장면 ID(`main` 등) = [GoldenScene], `{` 로 시작 = scene json([SceneRenderer]),
 * `settings` = 설정, `page:<ID>` = 해당 페이지 직행. [variant] 는 골든 변형이거나 `dark`(카탈로그 시작 모드).
 * [darkStore] 가 있으면 설정에서 고른 다크 값을 저장·복원하고, 값이 없는 동안은 시스템 테마를 실시간으로 따른다.
 */
@Composable
fun CatalogApp(scene: String? = null, variant: String? = null, darkStore: DarkOverrideStore? = null) {
    if (scene != null && scene in GOLDEN_SCENES) return GoldenScene(scene, GoldenVariant.of(variant))
    val systemDark = isSystemInDarkTheme()
    val settings = remember { CatalogSettings(darkOverride = if (variant == "dark") true else darkStore?.load(), onDarkOverride = { darkStore?.save(it) }).also { it.systemDark = systemDark } }
    settings.systemDark = systemDark
    val nav = rememberHigNavigationState<Screen>(
        Screen.Home,
        *listOfNotNull(
            when {
                scene == "settings" -> Screen.Settings
                scene?.startsWith("page:") == true -> CatalogEntries.firstOrNull { it.covers(scene.removePrefix("page:")) }?.let { Screen.Page(it) }
                else -> null
            },
        ).toTypedArray(),
    )
    val accessibility = rememberHigAccessibility(settings.overrides)

    val window = LocalWindowInfo.current.containerSize
    val hinge = if (settings.simulateHinge) simulatedHinge(window.width.toFloat(), window.height.toFloat(), LocalDensity.current.density) else null

    // 설정(다크·액센트·접근성·RTL·글래스 틴트 강도)을 반영하려고 진입점 HigTheme 안에서 한 번 더 감싼다.
    ProvideHigFoldOverride(hinge) { CatalogTheme(settings, accessibility) {
        SystemBars(darkIcons = !settings.dark)
        Box(Modifier.fillMaxSize().background(HigTheme.colors.systemGroupedBackground)) {
            if (scene != null && scene.startsWith("{")) {
                SceneRenderer(scene)
            } else {
                // TODO(W5): HigScaffold + HigNavigationBar(큰 제목) + HigTabBar(카탈로그/장면/설정) 로 교체.
                Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))) {
                    HigNavigationStack(nav) { s ->
                        val bottom = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom))
                        when (s) {
                            Screen.Home -> Box(Modifier.fillMaxSize().background(HigTheme.colors.systemGroupedBackground).then(bottom)) {
                                CatalogHome(
                                    onOpen = { nav.push(Screen.Page(it)) }, onSettings = { nav.push(Screen.Settings) },
                                    onPrefetch = { nav.prefetch(Screen.Page(it)) }, onPrefetchCancel = nav::cancelPrefetch,
                                )
                            }
                            Screen.Settings -> Box(bottom) { SettingsScreen(settings, onBack = nav::pop) }
                            is Screen.Page -> Box(bottom) { CatalogPageHost(s.entry, onBack = nav::pop) }
                        }
                    }
                }
            }
        }
    } }
}

/** 설정(다크·액센트·접근성·RTL·글래스 틴트 강도)을 [HigTheme] 에 반영하는 카탈로그 테마. */
@Composable
internal fun CatalogTheme(settings: CatalogSettings, accessibility: HigAccessibility, content: @Composable () -> Unit) {
    HigTheme(
        darkTheme = settings.dark,
        accent = settings.accent,
        accessibility = accessibility,
        layoutDirection = if (settings.rtl) LayoutDirection.Rtl else null,
        glassTint = catalogGlassTint(settings, HigTheme.glassTint),
        content = content,
    )
}

/** 윈도우 중앙에 폭 40dp 세로 힌지 division 을 두는 시뮬레이션 상태(px). */
private fun simulatedHinge(widthPx: Float, heightPx: Float, density: Float): HigFoldState {
    val half = 20f * density
    return HigFoldState(HigPosture.HalfOpened, null, divisions = listOf(Rect(widthPx / 2f - half, 0f, widthPx / 2f + half, heightPx)))
}
