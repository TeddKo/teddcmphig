# tools

iOS 26 Liquid Glass 골든(`goldens/ios/`, 402x874pt @3x) 대비 검증 도구. Python 은 표준 라이브러리만 사용한다.

## 장면

`GOLDEN_SCENES` (sample/composeApp `GoldenScenes.kt`, iOS `App.swift` 포트, 치수 dp == pt):
`main`(스크롤뷰 패턴 + 하단 캡슐 바 + 우상단 원), `v_circle v_rect h_circle h_rect split_circle hsplit_circle saw_circle saw_rect sawy_circle sawy_rect rgbx_rect rgbx_bar rgbx_small rgby_rect rgby_bar rgby_small rgb3_rect grey_circle` (`<패턴>_<형태>`).
글래스는 공개 `Modifier.glass`. 변형 `GoldenVariant` = `regular|clear|tint|none`(`none` 은 글래스 없는 참값). Big 장면은 iOS 세이프에어리어(상 62/하 34pt) 중앙, `main` 은 같은 세이프에어리어 기준 패딩.

## 1. 데스크톱 헤드리스 렌더 (창 없음)

    ./gradlew :sample:composeApp:renderGoldens -Pout=$PWD/goldens/render/mine -Pdensity=3 -Pvariant=regular [-Pscenes=main,v_rect]

장면별 `<out>/<scene>.png`. 밀도 3 이면 골든과 같은 1206x2622.

## 2. Android 스크린샷 수집 (adb)

    ./gradlew :sample:androidApp:assembleDebug
    adb -s <serial> install -r sample/androidApp/build/outputs/apk/debug/androidApp-debug.apk
    tools/shot.sh <serial> rgbx_bar /tmp/rgbx_bar.png [variant]   # = am start --es scene <id> --es variant <v> + screencap

직접: `adb shell am start -S -W -n io.tedd.cmp.hig.sample/.MainActivity --es scene <id> --es variant <v>`.
골든과 같은 픽셀 격자로 찍으려면 `adb shell wm size 1206x2622; wm density 480` 후 촬영하고 `wm size reset; wm density <원래값>` 으로 복원(골든 장면은 엣지-투-엣지).
데스크톱 실행은 `./gradlew :sample:composeApp:run --args=<scene>`.
패키지/액티비티/APK/태그는 `tools/env.sh` 의 `PKG ACT APK TAG ARGS` 환경변수로 덮어쓴다.

## 3. 비교

    python3 tools/golden_compare.py <scene> <rendered.png> [--density 3] [--variant regular|clear|tint|none] \
        [--mode light] [--report goldens/reports/<name>.md]

출력(마크다운 리포트): 글래스 내부 평균/최대 차이(합격 <= 3/255), 림 밴드 평균, 글래스 외부 평균(장면 기하 정합 확인), `v_*` 장면의 줄무늬 변위 프로파일(림 거리 d vs 변위 Δ), `split_*`/`hsplit_*` 의 에지 σ erf 적합(골든 대비 +-10%).
스크린샷 크기가 골든과 다르면 `--density` 에 기기 px/dp 를 주면 최근접 리샘플한다.
정합 확인: `--variant none` 골든과 글래스 없는 렌더는 내부/외부 차이 ~0 이어야 한다 (예: rgbx_bar 0.03/255).
샘플 리포트: `goldens/reports/v_rect_regular_placeholder.md` (엔진 이전 placeholder 대 regular — 수치는 무의미, 파이프라인 증명용).

### 3b. 장면 json 비교 (컴포넌트, 설계 §8.2)

    python3 tools/golden_compare.py scenes/<id>.json <ours.png> --native <probe.png> [--pad 8] [--bbox-thr 12] \
        [--report goldens/reports/<id>.md]

같은 장면의 우리 렌더 대 SwiftUI 프로브 렌더. 이미지는 `canvas*density` 크기로 최근접 정렬. 예: `tools/examples/scene_main.json`.
**scene json 단일 스키마** (이 절이 정본; golden_compare.py 와 ios-probe 가 같은 파일을 읽는다):

    {"id", "canvas":{"w","h"}(pt), "density", "background"(선택, probe 전용: systemBackground|systemGroupedBackground|white|black|systemGray|grey128(= 128/255 회색)),
     "elements":[{"id", "kind", "frame":[x,y,w,h](pt), "text":bool, "textFrames":[[x,y,w,h]..](선택), "fillPoint":[x,y](선택),
                  "component"(선택, probe 가 렌더할 UIKit 컴포넌트), "params"(선택)}]}

- `kind`: 자유 라벨(비교 리포트용). `component`: toggle(`checked`), slider(`value`), stepper, segmented(`items`,`selected`), progress(`value`), button(`style`: glass|prominentGlass|filled, `title`), label(`text`), glass(`style`: regular|clear, `tint`: [r,g,b(,a)] 0..1, `radius` pt — `UIGlassEffect` 를 `UIVisualEffectView` 로 렌더, 연속 곡선 모서리), shape(`radius`,`curve`: continuous|circular, 검정 채움), swiftui-shape(동일 params, SwiftUI RoundedRectangle). `component` 없는 요소는 probe 가 건너뛴다(`skipped`). 첫 요소가 `patches`(무늬 배경, `scenes/*.patches.json`)면 probe 가 UIKit 컨테이너(내비게이션·탭 바 컨트롤러, 루트 뷰, 테이블)의 배경색을 `.clear` 로 바꿔 패치가 글래스 뒤로 비치게 한다(`Probe.swift` 의 전역 `patchesBehind`, `NavBarProbe.swift`·`TabBarProbe.swift` 에서 사용).
- ios-probe `-mode scene -scene <json>` 출력 `frames.json` = 같은 스키마의 부분집합 `{id, canvas, density, elements:[{id, frame:[x,y,w,h], intrinsic:[w,h]}], skipped:[id..]}` (윈도 좌표 pt, 요소 id 기준).
- `golden_compare.py ... --frames frames.json`: 같은 id 요소의 `frame` 을 probe 측정값으로 덮어쓴다.

요소마다 frame+pad 크롭 후:

- 텍스트 마스크: `text:true` 면 `textFrames`(없으면 frame 중앙 80%x60%) 를 통계에서 제외 (Android/desktop 처럼 글꼴이 다른 쌍).
- RGB 평균/최대 차이와 CIEDE2000 ΔE00 mean/p95/max (순수 파이썬, Sharma 2005 벡터로 시험).
- 채움 5x5 평균 ΔE00 (기본 frame 중심, text 요소는 좌측 안쪽; `fillPoint` 로 지정) 기준 <= 1.5.
- bbox: 크롭 가장자리색(배경) 대비 알파/최대채널 차 > `--bbox-thr` 인 픽셀 범위를 양쪽에서 구해 dx,dy,dw,dh(pt) 비교. 허용 비텍스트 0.33pt, 텍스트 1pt. 배경과 대비 없는 컴포넌트(글래스 등)는 bbox 가 안 잡힐 수 있다.

시험: `python3 -m unittest discover -s tools/tests -v` (ΔE00 Sharma 21쌍, bbox 합성 이미지).

## 4. 정렬/오버스크롤 (V6)

기기 필요, 스크롤 장면이 추가된 뒤 사용 (`ARGS_SCROLL` 로 시작 extra 지정, 기본 `ARGS`). 하단 바 밴드 `Y0 Y1 X` 는 `wm size/density` 로 자동 계산, `GEO="Y0 Y1 X"` 로 덮어쓴다.

- `rec.sh <serial> <outdir> <name> "<am extras>" "<input cmds>"` 녹화 + `align.py`
- `align.py y0 y1 x_out x_in files..` 글래스 안/밖 격자선 오프셋, `lines.py x files..`, `crop.py x0,y0,x1,y1[,zoom] out.png in..`, `compare.py ref bar button files..`
- `align_lines.py y0 y1 x_out x_in files..(png|mp4)` 다중 격자선 중심(centroid) 정렬 오차, `--selftest` 로 알려진 오프셋 합성 검증. `os6.sh <serial> <outdir>` = 오버스크롤 6시나리오(hold 2 + 녹화 4) 일괄 측정
- `hold.sh <serial> <outdir> "name|extras"..` 상단 stretch 유지
- `verify_os.sh <serial> <outdir>` stretch/glow, `glow.sh <serial> <outdir>` API<12, `verify_bounce.sh <outdir> <serial>..` bounce
