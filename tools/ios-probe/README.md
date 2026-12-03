# ios-probe

iOS 네이티브 정답 측정 프로브(J §6). UIKit 단일 파일 `Probe.swift`, xcodeproj 없음.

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

골든 덤프: `goldens/ios-native/*.json` (iOS 26.5, iPhone 17 Pro 시뮬레이터).

## 내비게이션 바 장면 (W5.1)

`NavBarProbe.swift`: `component: uikit-navbar`(params `title`, `offset` pt(양수=위로 스크롤, 음수=당김), `back`, `trailing`, `sweep`[오프셋 목록]) -> `UINavigationController` 큰 제목. `sweep` 은 `-out` 에 `navbar-sweep.json`(단계별 제목 라벨 프레임·알파) 기록. 장면 `scenes/navbar.*.json`.

## 분할 뷰·사이드바·가장자리 스와이프 장면 (W5.3)

`SplitProbe.swift`: `component: uikit-splitview`(params `columns` 2|3, `mode` auto|beside|over|secondary, `select`) -> `UISplitViewController` + `.sidebar` 목록. `-out` 에 `splitview.json`(크기 클래스, 열 프레임, 행/선택 배경 프레임). `component: uikit-popmotion` -> `UINavigationController` pop(animated) 을 CADisplayLink 로 샘플한 `popmotion.json`(위/아래 페이지 x, 딤 알파). 장면 `scenes/split.*.json`, `scenes/popmotion.json`.
