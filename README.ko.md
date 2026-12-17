<div align="center">

<img src="docs/assets/logo.svg" alt="teddcmphig app icon" width="160">

# teddcmphig

**Compose Multiplatform 용 iOS 26 "Liquid Glass" 엔진과 Apple HIG 스타일 컴포넌트.**

[![License](https://img.shields.io/badge/license-Apache--2.0-blue.svg)](LICENSE)
[![Maven Central](https://img.shields.io/maven-central/v/io.github.teddko/hig-components?label=Maven%20Central)](https://central.sonatype.com/artifact/io.github.teddko/hig-components)
![Platforms](https://img.shields.io/badge/platforms-Android%20%7C%20iOS%20%7C%20Desktop%20%7C%20Web-lightgrey)

[English](README.md) | 한국어

<img src="docs/assets/hero.png" alt="HigTabBar and HigSheet rendered by teddcmphig on Android" width="640">

</div>

> `teddcmphig` 는 독립 오픈소스 프로젝트이며 Apple Inc. 와 제휴·후원·승인 관계가 없습니다. "iOS", "Liquid Glass", "Human Interface Guidelines" 는 재현 대상 시각 스타일을 설명하기 위해서만 언급합니다.

## 특징

- **모든 플랫폼에서 하나의 글래스 엔진.** 굴절·블러·림 라이트가 있는 글래스 면을 하나의 Kotlin 구현으로 제공하며, 네이티브 iOS 26 의 시각 동작을 기준으로 합니다.
- **폭넓은 지원.** Android API 23+, iOS 16+, 데스크톱 JVM, 웹(wasm/js).
- **네이티브 스타일 컴포넌트.** 탭 바, 세그먼티드 컨트롤, 슬라이더, 토글, 시트, 검색 필드, 버튼 등을 누름·드래그·렌즈 애니메이션과 함께 제공합니다.
- **디자인 토큰.** 색(라이트/다크, 대비 높임), 타이포그래피, 모션, 형상, 햅틱을 `hig-tokens` 에서 제공합니다.
- **내장 아이콘 세트** `hig-icons` 를 제공하며 [Lucide](https://lucide.dev) 기반이라 SF Symbols 파일이 필요 없습니다.
- **폴더블 대응.** 분할 뷰, 적응형 탭 뷰, 시트가 힌지와 가림 영역을 고려해 배치됩니다.

## 컴포넌트

샘플 앱(`sample/`)에서 캡처했습니다. 카탈로그 각 페이지는 `--es scene page:<ID>` 로 바로 열 수 있습니다.

**Android** (API 37 에뮬레이터):

| | |
|:--:|:--:|
| <img src="docs/assets/android-tabbar.gif" width="360"><br>`HigTabBar` | <img src="docs/assets/android-segmented.gif" width="360"><br>`HigSegmentedControl` |
| <img src="docs/assets/android-slider.gif" width="360"><br>`HigSlider` / `HigRangeSlider` | <img src="docs/assets/android-toggle.gif" width="360"><br>`HigToggle` |
| <img src="docs/assets/android-sheet.gif" width="260"><br>`HigSheet` | <img src="docs/assets/android-search.gif" width="360"><br>`HigSearchField` |
| <img src="docs/assets/android-list.gif" width="260"><br>`HigList` / `HigSwipeActions` | <img src="docs/assets/android-navigation.gif" width="260"><br>`HigNavigationStack` |

**iOS** (시뮬레이터, iOS 26.5): `HigTabBar`, `HigSegmentedControl`, `HigSlider`, `HigSearchField`.

| | |
|:--:|:--:|
| <img src="docs/assets/ios-tabbar.png" width="280"><br>`HigTabBar` | <img src="docs/assets/ios-segmented.png" width="280"><br>`HigSegmentedControl` |
| <img src="docs/assets/ios-slider.png" width="280"><br>`HigSlider` / `HigRangeSlider` | <img src="docs/assets/ios-search.png" width="280"><br>`HigSearchField` |

`hig-components` 의 그 외 컴포넌트: `HigButton`, `HigIconButton`, `HigFloatingButton`, `HigBackButton`, `HigStepper`, `HigPageControl`, `HigCheckbox`, `HigRadioGroup`, `HigTextField`, `HigSecureField`, `HigTextEditor`, `HigWheelPicker`, date picker, `HigColorPicker`, `HigColorWell`, `HigList`, `HigSwipeActions`, `HigRefreshBox`, `HigAlert`, `HigConfirmationDialog`, `HigPopover`, `HigPullDownButton`, `HigPopUpButton`, `HigProgressBar`, `HigActivityIndicator`, `HigBadge`, 내비게이션 스택, 툴바, 사이드바, 분할 뷰, 적응형 탭 뷰.

## 플랫폼 지원

| 플랫폼 | 최소 버전 | 글래스 렌더링 |
|---|---|---|
| Android | API 23 | AGSL shader on API 33+, OpenGL ES path on API 23-32 |
| iOS | 16.0 | Skia (`skikoMain`) |
| 데스크톱(JVM) | - | Skia |
| 웹 | wasm / js | Skia |

## 설치

아티팩트는 Maven Central 의 `io.github.teddko` 그룹으로 배포됩니다(버전 `0.3.0`, 배포 상태는 [릴리스](#릴리스) 참고).

| 아티팩트 | 내용 | 패키지 |
|---|---|---|
| `glass-engine` | 글래스 렌더링 엔진 | `io.tedd.cmp.hig.glass` |
| `hig-tokens` | 색, 타이포, 모션, 형상 | `io.tedd.cmp.hig.tokens` |
| `hig-icons` | 아이콘 세트 | `io.tedd.cmp.hig.icons` |
| `hig-components` | 컴포넌트(tokens, icons 를 `api` 로 노출) | `io.tedd.cmp.hig.components` |

대부분의 앱은 `hig-components` 하나면 충분합니다.

**버전 카탈로그** (`gradle/libs.versions.toml`):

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

**좌표 직접 지정:**

```kotlin
commonMain.dependencies {
    implementation("io.github.teddko:hig-components:0.3.0")
}
```

## 빠른 시작

UI 를 `HigTheme` 로 감싼 뒤 컴포넌트를 사용합니다.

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

시트:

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

### 글래스 틴트 강도

`HigGlassTint` 는 iOS 27 의 틴트 강도 슬라이더처럼 글래스의 농도를 정합니다. `Clear`(0)는 투명하고 `Default`(0.5)는 기본 모습이며 `Tinted`(1)가 가장 진합니다. `HigTheme` 의 기본값은 iOS 에서 시스템 슬라이더 값(시뮬레이터에서 확인, 실기기 미확인)을, 그 밖의 플랫폼에서는 `Default` 를 따릅니다. `HigTheme` 로 하위 전체에, 컴포넌트의 `glassTint` 파라미터로 개별 컴포넌트에 적용합니다. `HigGlassTint.Amount` 로 0~1 사이 값을 쓸 수 있고, 값은 0.05 단위로 양자화됩니다.

```kotlin
import io.tedd.cmp.hig.components.action.HigButtonStyle
import io.tedd.cmp.hig.components.foundation.HigGlassTint

HigTheme(glassTint = HigGlassTint.Amount(0.8f)) {
    HigButton("Continue", onClick = {}, style = HigButtonStyle.Glass)                             // 0.8
    HigButton("Skip", onClick = {}, style = HigButtonStyle.Glass, glassTint = HigGlassTint.Clear) // 테마 값을 덮어씀
}
```

`sample/` 모듈은 모든 컴포넌트의 카탈로그이며 동작하는 코드 예제로 쓸 수 있습니다(`sample/composeApp/src/commonMain/kotlin/catalog`).

## 글래스 엔진

`glass-engine` 은 단독으로 사용할 수 있습니다. 엔진 API 는 `@ExperimentalGlassApi` 로 표시되어 있으며 안정화 전에 바뀔 수 있습니다.

글래스 면은 하나 이상의 **글래스 소스**(뒤에 있는 콘텐츠)를 샘플링합니다. `Modifier.glassSource` 는 서브트리를 소스로 기록하고, `Modifier.glass` 는 스펙에 따라 글래스 본체를 그립니다.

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

`progress` 는 `spec` 에 전달되는 누름 진행도(0..1)이며, 스펙은 눌린 동안 형상·렌즈 강도·그림자를 바꿀 수 있습니다. `GlassPresets`(`hig-components`)가 컴포넌트에서 쓰는 스펙을 제공하고, 커스텀 면은 직접 `GlassSpec` 을 만들어 사용합니다.

렌더링 경로:

| 플랫폼 | 경로 |
|---|---|
| Android API 33+ | AGSL `RuntimeShader` |
| Android API 23-32 | OpenGL ES |
| iOS, 데스크톱, 웹 | Skia shader (`skikoMain`) |

## 소스에서 빌드

JDK, Android SDK(`ANDROID_HOME` 또는 `local.properties` 의 `sdk.dir`)가 필요하며 iOS 는 Xcode 26+ 와 시뮬레이터 런타임이 필요합니다. 버전은 `gradle/libs.versions.toml` 에서 관리합니다.

| 작업 | 명령 |
|---|---|
| 엔진 전체 타깃 컴파일 | `./gradlew :glass:engine:compileKotlinDesktop :glass:engine:compileAndroidMain :glass:engine:compileKotlinIosSimulatorArm64 :glass:engine:compileKotlinWasmJs :glass:engine:compileKotlinJs` |
| 호스트 테스트 | `./gradlew :glass:engine:testAndroidHostTest :hig:components:testAndroidHostTest` |
| Android 샘플 | `./gradlew :sample:androidApp:installDebug` |
| 데스크톱 샘플 | `./gradlew :sample:composeApp:run` |
| 웹(wasm) 샘플 | `./gradlew :sample:composeApp:wasmJsBrowserDevelopmentRun` |

Android 에서 카탈로그 페이지 바로 열기: `adb shell am start -n io.tedd.cmp.hig.sample/.MainActivity --es scene page:N3`.

**iOS** (배포 타깃 iOS 16.0, 번들 id `io.tedd.cmp.hig.sample`):

```sh
xcodebuild -project sample/iosApp/iosApp.xcodeproj -scheme iosApp -sdk iphonesimulator \
  -destination "platform=iOS Simulator,id=<SIMULATOR_UDID>" build
xcrun simctl boot <SIMULATOR_UDID>
xcrun simctl install <SIMULATOR_UDID> "$(ls -d ~/Library/Developer/Xcode/DerivedData/iosApp-*/Build/Products/Debug-iphonesimulator/iosApp.app)"
xcrun simctl launch <SIMULATOR_UDID> io.tedd.cmp.hig.sample -scene page:N3
```

Xcode Run Script 가 `./gradlew :sample:composeApp:embedAndSignAppleFrameworkForXcode` 로 `ComposeApp` 프레임워크를 빌드합니다. Xcode 에서 `sample/iosApp/iosApp.xcodeproj` 를 직접 열어 실행해도 됩니다.

## 폴더블

`HigTheme` 는 `LocalHigFold`(`HigFoldState`: posture, angle, occlusions, divisions — 윈도우 px)를 제공합니다. 분할 뷰, 적응형 탭 뷰, 시트는 힌지 각도가 아니라 division/occlusion 영역을 기준으로 배치됩니다.

- **Android:** `androidx.window` 로 자동 수집합니다.
- **데스크톱 / 웹:** `HigFoldState.None`.
- **테스트·시뮬레이션:** `ProvideHigFoldOverride(state) { HigTheme { ... } }` (카탈로그 Settings 의 "Simulate hinge").
- **iOS (iPhone Duo, iOS 27.1+):** Kotlin/Native 플랫폼 klib 에 `UIHingeInteraction` / `reservedRegions` 가 없어 호스트 앱이 Swift 브리지를 주입합니다. 앱 프레임워크에서 `hig:components` 를 export 하고, `HigFoldBridge` 를 구현한 뒤(`sample/iosApp/iosApp/FoldBridge.swift` 참고, `#available(iOS 27.1, *)` 로 보호) 첫 composition 이전에 `FoldState_iosKt.setHigFoldBridge(bridge:)` 를 호출합니다(`ContentView.swift` 참고). 브리지가 없으면 `None` 으로 동작합니다.

## 릴리스

Maven Central 배포 절차는 [docs/RELEASING.md](docs/RELEASING.md) 에 있습니다.

## 감사의 말

`hig-icons` 의 아이콘은 [Lucide](https://lucide.dev)(ISC 라이선스, Copyright (c) Lucide Icons and Contributors)에서 생성했습니다. 라이선스 전문은 `hig/icons/lucide/LICENSE` 에 보관합니다.

## 라이선스

[Apache License 2.0](LICENSE) 로 배포됩니다.
