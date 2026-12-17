# ios-probe

iOS 네이티브 정답 측정 프로브(J §6). UIKit Swift 소스 여러 개(`Probe.swift` 본체, `NavBarProbe.swift`·`TabBarProbe.swift` 등 항목별 프로브), xcodeproj 없음. `build.sh` 가 `*.swift` 전부를 한 번에 컴파일한다. iOS 27 은 씬 수명주기를 채택하지 않은 앱의 실행을 중단하므로 창은 `SceneDelegate`(`Probe.swift`)에서 만들고, `build.sh` 가 생성하는 `Info.plist` 의 `UIApplicationSceneManifest` 가 이 클래스를 가리킨다(둘 다 필요).

## 빌드

    tools/ios-probe/build.sh        # swiftc + ad-hoc codesign -> tools/ios-probe/build/Probe.app (io.tedd.cmp.hig.probe, iOS 26+ 시뮬레이터 arm64)

## 실행

    D=$(xcrun simctl create cmphig-probe com.apple.CoreSimulator.SimDeviceType.iPhone-17-Pro com.apple.CoreSimulator.SimRuntime.iOS-26-5)
    xcrun simctl boot $D && xcrun simctl install $D tools/ios-probe/build/Probe.app
    xcrun simctl launch --terminate-running-process $D io.tedd.cmp.hig.probe -mode <mode> -out <절대경로 디렉터리> [-scene <장면.json>]
    xcrun simctl delete $D          # 끝나면 삭제

시뮬레이터 프로세스는 호스트 파일시스템에 직접 쓰므로 `-out` 은 호스트 절대경로. 모드별 종료(dump-*, motion 은 자동 `exit(0)`), scene 은 종료하지 않음(캡처용).

| 모드 | 산출물 | 내용 |
|---|---|---|
| `dump-colors` | `colors.json` | 시스템·시맨틱 색 40종 × {light,dark}×{normal,high 대비}×{base,elevated} 8조합, extended sRGB `[r,g,b,a]` |
| `dump-type` | `type.json` | 11 텍스트 스타일 × 12 카테고리(xSmall..AX5): size, weight, lineHeight, leading, tracking(폰트 `trak` 테이블 보간), emphasized(bold) |
| `dump-metrics` | `metrics.json` | UISwitch/Slider/Stepper/Segmented/Progress/Indicator/PageControl/TextField/DatePicker, UIButton 6 스타일×3 크기×3 모서리, 바 높이, insetGrouped 셀 프레임, layoutMargins, safeArea |
| `scene` | `frames.json` | 장면 json 의 요소를 렌더하고 요소 id 별 윈도 좌표 프레임 기록. 스크린샷은 `xcrun simctl io $D screenshot` |
| `motion-presentation` | `motion-presentation.jsonl` | UIAlertController 표시·해제, SwiftUI 팝오버 표시·해제 CA 기록 (W4.7) |
| `motion-tabbar` | `motion-tabbar.jsonl` | UITabBarController 선택 전환·검색 탭·스크롤 최소화 시 CA 로그(`TabBarProbe.swift`). `scene` 의 `uikit-tabbar`/`uikit-toolbar` 는 뷰 트리를 `tabbar-tree.json`/`toolbar-tree.json` 으로 기록 |
| `motion` | `motion.jsonl` | `CALayer.add(_:forKey:)` swizzle(공개 CA API 관찰) 로 CABasicAnimation/CASpringAnimation/CAKeyframeAnimation 기록. 구동기: UISwitch on/off, UISlider, UISegmentedControl, UIView spring/ease, glass 버튼 press/release. `{"marker":..}` 줄이 구간 구분 |

장면 변형은 시뮬레이터 설정으로: `xcrun simctl ui $D appearance dark`, `increase_contrast enabled`, `content_size <category>`.

## 장면 json

스키마 정본은 `tools/README.md` 3b (golden_compare.py 와 공용). 요소별 `component`/`params` 를 렌더하고 출력 `frames.json` 은 같은 스키마(`elements[].frame=[x,y,w,h]`, `intrinsic`)이다. 예: `scenes/toggle.on.json`.

## 생성기 (`tools/`)

    python3 tools/gen_palette.py   goldens/ios-native/colors.json <out/HigPalette.kt>
    python3 tools/gen_typetable.py goldens/ios-native/type.json   <out/DynamicTypeTable.kt>
    python3 tools/fit_motion.py    goldens/ios-native/motion.jsonl [out.json]

`hig/tokens` 에 직접 쓰지 않음(W1 이 출력 경로를 지정). `--package` 로 패키지 변경. `DynamicColor`, `HigContentSize`, `HigTextStyle` 은 W1 이 정의. `fit_motion.py`: dampingRatio=c/(2√(km)), Compose stiffness=k/m, SwiftUI response=2π√(m/k).

    python3 tools/fit_tint.py      [--write | --md | --probe-inputs DIR]   # 틴트 강도 표(GlassTintTables.kt) 적합·생성
    ./gradlew :hig:components:desktopTest --tests 'fit.GlassTintFitProbeTest' -PfitTint=DIR   # 렌더 직접 최소화 재적합 하네스(DIR/opt_out.csv)

`fit_tint.py` 는 `goldens/ios-native/glass_tint_272_fit.json`·`glass_tint_272_detail.json` 을 읽어 `hig/components/.../glass/GlassTintTables.kt` 를 생성한다(`--write`). `--probe-inputs DIR` 가 만든 CSV 를 `-PfitTint=DIR` 하네스에 넘기면 흰·검정 고정점 제약 아래 앵커별 밝기 아핀 k 를 우리 렌더에서 다시 구한다. 하네스는 `-PfitTint` 없이는 건너뛴다. 입력 스키마·적합 방법은 `tools/fit_tint.py` 머리말.

골든 덤프: `goldens/ios-native/*.json` (iOS 26.5, iPhone 17 Pro 시뮬레이터). 예외: `goldens/ios-native/glass_tint_272*.json`(`glass_tint_272.json`·`_detail.json`·`_fit.json`, `_rects.txt`, `glass_tint_272.md`)은 iOS 27.2(24B8117) 시뮬레이터 실측이다.

## 틴트 강도 캡처 (iOS 27.2)

Liquid Glass 틴트 강도 슬라이더는 사용자 기본값 `com.apple.UIKit UIViewGlassTintAmount`(0..1, 기본 0.5)다. 시뮬레이터에 쓰고 앱을 다시 띄워 캡처한다.

    xcrun simctl spawn $D defaults write com.apple.UIKit UIViewGlassTintAmount -float 0.25     # 0, 0.25, 0.5, 0.75, 1
    xcrun simctl ui $D appearance light                                                         # light|dark
    xcrun simctl launch --terminate-running-process $D io.tedd.cmp.hig.probe -mode scene -out <절대경로> -scene tools/ios-probe/scenes/glass.tint.light.json
    sleep 3.5; xcrun simctl io $D screenshot <out>.png                                          # 3x

- 장면: 첫 요소가 `patches`(402x874 무늬 배경, 4행 패치 3/3/2/3열)인 `scenes/*.patches.json`, 글래스 장면 `glass.{regular,clear,tint}.{light,dark}.json`·`glass.disc.*`(단색 black/grey128/white 배경). `glass` 컴포넌트는 `style`·`tint`·`radius` 를 받는다.
- 패치 장면은 UIKit 컨테이너 배경을 투명하게 해 패치가 글래스 뒤에 비친다.
- 캡처가 끝나면 `defaults write ... UIViewGlassTintAmount -float 0.5` 로 복원한다(접근성 설정을 바꿨다면 함께).

## 내비게이션 바 장면 (W5.1)

`NavBarProbe.swift`: `component: uikit-navbar`(params `title`, `offset` pt(양수=위로 스크롤, 음수=당김), `back`, `trailing`, `sweep`[오프셋 목록]) -> `UINavigationController` 큰 제목. `sweep` 은 `-out` 에 `navbar-sweep.json`(단계별 제목 라벨 프레임·알파) 기록. 장면 `scenes/navbar.*.json`.

## 분할 뷰·사이드바·가장자리 스와이프 장면 (W5.3)

`SplitProbe.swift`: `component: uikit-splitview`(params `columns` 2|3, `mode` auto|beside|over|secondary, `select`) -> `UISplitViewController` + `.sidebar` 목록. `-out` 에 `splitview.json`(크기 클래스, 열 프레임, 행/선택 배경 프레임). `component: uikit-popmotion` -> `UINavigationController` pop(animated) 을 CADisplayLink 로 샘플한 `popmotion.json`(위/아래 페이지 x, 딤 알파). 장면 `scenes/split.*.json`, `scenes/popmotion.json`.
