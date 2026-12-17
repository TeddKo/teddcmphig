<div align="center">

<img src="docs/assets/logo.svg" alt="teddcmphig app icon" width="160">

# teddcmphig

**iOS 26 "Liquid Glass" engine and Apple HIG-style components for Compose Multiplatform.**

[![License](https://img.shields.io/badge/license-Apache--2.0-blue.svg)](LICENSE)
[![Maven Central](https://img.shields.io/maven-central/v/io.github.teddko/hig-components?label=Maven%20Central)](https://central.sonatype.com/artifact/io.github.teddko/hig-components)
![Platforms](https://img.shields.io/badge/platforms-Android%20%7C%20iOS%20%7C%20Desktop%20%7C%20Web-lightgrey)

English | [한국어](README.ko.md)

<img src="docs/assets/hero.png" alt="HigTabBar and HigSheet rendered by teddcmphig on Android" width="640">

</div>

> `teddcmphig` is an independent open-source project. It is not affiliated with, endorsed by, or sponsored by Apple Inc. "iOS", "Liquid Glass" and "Human Interface Guidelines" are referenced only to describe the visual style being reproduced.

## Features

- **One glass engine for every platform.** A single Kotlin implementation of the refracting, blurring, rim-lit glass surface, using the visual behavior of native iOS 26 as the reference.
- **Wide reach.** Android API 23+, iOS 16+, desktop JVM, web (wasm/js).
- **Native-style components.** Tab bar, segmented control, slider, toggle, sheet, search field, buttons and more, with press, drag and lens animations.
- **Design tokens.** Colors (light/dark, increased contrast), typography, motion, shapes and haptics in `hig-tokens`.
- **Built-in icon set** in `hig-icons`, based on [Lucide](https://lucide.dev); no SF Symbols files required.
- **Foldable aware.** Split view, adaptive tab view and sheet lay out around hinges and occlusions.

## Components

Captured from the sample app (`sample/`). Each page of the catalog is opened directly with `--es scene page:<ID>`.

**Android** (API 37 emulator):

| | |
|:--:|:--:|
| <img src="docs/assets/android-tabbar.gif" width="360"><br>`HigTabBar` | <img src="docs/assets/android-segmented.gif" width="360"><br>`HigSegmentedControl` |
| <img src="docs/assets/android-slider.gif" width="360"><br>`HigSlider` / `HigRangeSlider` | <img src="docs/assets/android-toggle.gif" width="360"><br>`HigToggle` |
| <img src="docs/assets/android-sheet.gif" width="260"><br>`HigSheet` | <img src="docs/assets/android-search.gif" width="360"><br>`HigSearchField` |
| <img src="docs/assets/android-list.gif" width="260"><br>`HigList` / `HigSwipeActions` | <img src="docs/assets/android-navigation.gif" width="260"><br>`HigNavigationStack` |

**iOS** (simulator, iOS 26.5): `HigTabBar`, `HigSegmentedControl`, `HigSlider`, `HigSearchField`.

| | |
|:--:|:--:|
| <img src="docs/assets/ios-tabbar.png" width="280"><br>`HigTabBar` | <img src="docs/assets/ios-segmented.png" width="280"><br>`HigSegmentedControl` |
| <img src="docs/assets/ios-slider.png" width="280"><br>`HigSlider` / `HigRangeSlider` | <img src="docs/assets/ios-search.png" width="280"><br>`HigSearchField` |

Other components in `hig-components`: `HigButton`, `HigIconButton`, `HigFloatingButton`, `HigBackButton`, `HigStepper`, `HigPageControl`, `HigCheckbox`, `HigRadioGroup`, `HigTextField`, `HigSecureField`, `HigTextEditor`, `HigWheelPicker`, date picker, `HigColorPicker`, `HigColorWell`, `HigList`, `HigSwipeActions`, `HigRefreshBox`, `HigAlert`, `HigConfirmationDialog`, `HigPopover`, `HigPullDownButton`, `HigPopUpButton`, `HigProgressBar`, `HigActivityIndicator`, `HigBadge`, navigation stack, toolbar, sidebar, split view and adaptive tab view.

## Platform support

| Platform | Minimum | Glass rendering |
|---|---|---|
| Android | API 23 | AGSL shader on API 33+, OpenGL ES path on API 23-32 |
| iOS | 16.0 | Skia (`skikoMain`) |
| Desktop (JVM) | - | Skia |
| Web | wasm / js | Skia |

## Installation

Artifacts are published to Maven Central under `io.github.teddko` (version `0.3.0`; see [Releasing](#releasing) for publication status).

| Artifact | Contents | Package |
|---|---|---|
| `glass-engine` | glass rendering engine | `io.tedd.cmp.hig.glass` |
| `hig-tokens` | colors, type, motion, shapes | `io.tedd.cmp.hig.tokens` |
| `hig-icons` | icon set | `io.tedd.cmp.hig.icons` |
| `hig-components` | components (exposes tokens and icons via `api`) | `io.tedd.cmp.hig.components` |

Most apps only need `hig-components`.

**Version catalog** (`gradle/libs.versions.toml`):

```toml
[versions]
teddcmphig = "0.3.0"

[libraries]
teddcmphig-components = { module = "io.github.teddko:hig-components", version.ref = "teddcmphig" }
teddcmphig-glass = { module = "io.github.teddko:glass-engine", version.ref = "teddcmphig" }
```

```kotlin
// shared/build.gradle.kts
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.teddcmphig.components)
        }
    }
}
```

**Plain coordinates:**

```kotlin
commonMain.dependencies {
    implementation("io.github.teddko:hig-components:0.3.0")
}
```

## Quick start

Wrap your UI in `HigTheme`, then use the components.

```kotlin
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.action.HigButton
import io.tedd.cmp.hig.components.foundation.HigScaffold
import io.tedd.cmp.hig.components.foundation.HigText
import io.tedd.cmp.hig.components.foundation.HigTheme
import io.tedd.cmp.hig.components.navigation.HigTabBar
import io.tedd.cmp.hig.components.selection.HigSegmentedControl
import io.tedd.cmp.hig.components.selection.HigSlider
import io.tedd.cmp.hig.components.selection.HigToggle
import io.tedd.cmp.hig.icons.HigIcons

@Composable
fun App() {
    HigTheme {
        var tab by remember { mutableIntStateOf(0) }
        var period by remember { mutableIntStateOf(0) }
        var enabled by remember { mutableStateOf(true) }
        var volume by remember { mutableFloatStateOf(0.4f) }

        HigScaffold(
            bottomBar = {
                HigTabBar(tab, { tab = it }) {
                    item(HigIcons.Home, HigIcons.HomeFilled, "Home")
                    item(HigIcons.Search, "Explore", badge = "3")
                    item(HigIcons.Bell, HigIcons.BellFilled, "Alerts")
                }
            },
        ) { padding ->
            Column(Modifier.padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                HigSegmentedControl(period, { period = it }) {
                    segment("Day"); segment("Week"); segment("Month")
                }
                HigSlider(volume, { volume = it })
                HigToggle(enabled, { enabled = it })
                HigButton("Continue", onClick = {})
                HigText("Selected tab: $tab")
            }
        }
    }
}
```

A sheet:

```kotlin
import io.tedd.cmp.hig.components.presentation.HigSheet
import io.tedd.cmp.hig.components.presentation.SheetDetent
import io.tedd.cmp.hig.components.presentation.rememberHigSheetState

var shown by remember { mutableStateOf(false) }
HigButton("Show sheet", { shown = true })
if (shown) {
    val state = rememberHigSheetState(SheetDetent.Medium, listOf(SheetDetent.Medium, SheetDetent.Large))
    HigSheet(state, onDismissRequest = { shown = false }) {
        HigText("Sheet content")
    }
}
```

### Glass tint strength

`HigGlassTint` controls how dense the glass looks, like the iOS 27 tint strength slider: `Clear` (0) is see-through, `Default` (0.5) is the usual look, `Tinted` (1) is the densest. By default `HigTheme` follows the system slider on iOS (checked on the simulator, not yet on a device) and uses `Default` elsewhere. Set it for a tree with `HigTheme`, or per component with the `glassTint` parameter; any value from 0 to 1 works with `HigGlassTint.Amount` (quantized to steps of 0.05).

```kotlin
import io.tedd.cmp.hig.components.action.HigButtonStyle
import io.tedd.cmp.hig.components.foundation.HigGlassTint

HigTheme(glassTint = HigGlassTint.Amount(0.8f)) {
    HigButton("Continue", onClick = {}, style = HigButtonStyle.Glass)                             // 0.8
    HigButton("Skip", onClick = {}, style = HigButtonStyle.Glass, glassTint = HigGlassTint.Clear) // overrides the theme
}
```

The `sample/` module is a full catalog of every component and a good source of working code (`sample/composeApp/src/commonMain/kotlin/catalog`).

## Glass engine

`glass-engine` can be used on its own. The engine API is marked `@ExperimentalGlassApi` and may change before it stabilizes.

A glass surface samples one or more **glass sources** (the content behind it). `Modifier.glassSource` records a subtree into a source, and `Modifier.glass` draws the glass body from a spec:

```kotlin
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import io.tedd.cmp.hig.components.glass.GlassPresets
import io.tedd.cmp.hig.glass.ExperimentalGlassApi
import io.tedd.cmp.hig.glass.model.GlassSources
import io.tedd.cmp.hig.glass.model.SourceLayer
import io.tedd.cmp.hig.glass.node.glass
import io.tedd.cmp.hig.glass.source.glassSource
import io.tedd.cmp.hig.glass.source.rememberGlassSource

@OptIn(ExperimentalGlassApi::class)
@Composable
fun GlassOverContent() {
    val source = rememberGlassSource(Color.White)
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().glassSource(source)) { /* content to refract */ }
        Box(
            Modifier.size(200.dp, 64.dp).glass(
                sources = GlassSources(listOf(SourceLayer(source, null)), Color.White),
                progress = { 0f },
                spec = { GlassPresets.button() },
            ),
        )
    }
}
```

`progress` is the press progress (0..1) that is passed to `spec`, so a spec can change shape, lens strength or shadow while the surface is pressed. `GlassPresets` (in `hig-components`) supplies the specs used by the components; build your own `GlassSpec` for custom surfaces.

Rendering paths:

| Platform | Path |
|---|---|
| Android API 33+ | AGSL `RuntimeShader` |
| Android API 23-32 | OpenGL ES |
| iOS, desktop, web | Skia shader (`skikoMain`) |

## Building from source

Requires a JDK, the Android SDK (`ANDROID_HOME` or `sdk.dir` in `local.properties`) and, for iOS, Xcode 26+ with a simulator runtime. Versions are managed in `gradle/libs.versions.toml`.

| Task | Command |
|---|---|
| Compile the engine for all targets | `./gradlew :glass:engine:compileKotlinDesktop :glass:engine:compileAndroidMain :glass:engine:compileKotlinIosSimulatorArm64 :glass:engine:compileKotlinWasmJs :glass:engine:compileKotlinJs` |
| Host tests | `./gradlew :glass:engine:testAndroidHostTest :hig:components:testAndroidHostTest` |
| Android sample | `./gradlew :sample:androidApp:installDebug` |
| Desktop sample | `./gradlew :sample:composeApp:run` |
| Web (wasm) sample | `./gradlew :sample:composeApp:wasmJsBrowserDevelopmentRun` |

Open one catalog page directly on Android: `adb shell am start -n io.tedd.cmp.hig.sample/.MainActivity --es scene page:N3`.

**iOS** (deployment target iOS 16.0, bundle id `io.tedd.cmp.hig.sample`):

```sh
xcodebuild -project sample/iosApp/iosApp.xcodeproj -scheme iosApp -sdk iphonesimulator \
  -destination "platform=iOS Simulator,id=<SIMULATOR_UDID>" build
xcrun simctl boot <SIMULATOR_UDID>
xcrun simctl install <SIMULATOR_UDID> "$(ls -d ~/Library/Developer/Xcode/DerivedData/iosApp-*/Build/Products/Debug-iphonesimulator/iosApp.app)"
xcrun simctl launch <SIMULATOR_UDID> io.tedd.cmp.hig.sample -scene page:N3
```

The Xcode Run Script builds the `ComposeApp` framework with `./gradlew :sample:composeApp:embedAndSignAppleFrameworkForXcode`. You can also open `sample/iosApp/iosApp.xcodeproj` in Xcode.

## Foldables

`HigTheme` provides `LocalHigFold` (`HigFoldState`: posture, angle, occlusions, divisions in window px). Split view, adaptive tab view and sheet lay out by the division/occlusion regions, never by the hinge angle.

- **Android:** collected automatically through `androidx.window`.
- **Desktop / web:** `HigFoldState.None`.
- **Tests and simulation:** `ProvideHigFoldOverride(state) { HigTheme { ... } }` (the catalog Settings page has "Simulate hinge").
- **iOS (iPhone Duo, iOS 27.1+):** Kotlin/Native does not expose `UIHingeInteraction` / `reservedRegions`, so the host app injects a Swift bridge. Export `hig:components` from the app framework, implement `HigFoldBridge` (see `sample/iosApp/iosApp/FoldBridge.swift`, guarded by `#available(iOS 27.1, *)`) and call `FoldState_iosKt.setHigFoldBridge(bridge:)` before the first composition (see `ContentView.swift`). Without a bridge the library behaves as `None`.

## Releasing

Publishing to Maven Central is described in [docs/RELEASING.md](docs/RELEASING.md).

## Acknowledgements

The icons in `hig-icons` are generated from [Lucide](https://lucide.dev) (ISC License, Copyright (c) Lucide Icons and Contributors). The license text is kept in `hig/icons/lucide/LICENSE`.

## License

Licensed under the [Apache License 2.0](LICENSE).
