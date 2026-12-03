#!/bin/bash
# 카탈로그 52개 페이지 x 플랫폼 스윕. 사용: tools/catalog_sweep.sh <desktop|web|ios|android>... [-o OUT]
# 출력: $OUT/<platform>/<ID>.png + sheet.png(연락 시트) + 이상 탐지 요약. 환경변수: PY(PIL 있는 python), CHROME, ADB_SERIAL.
set -u
ROOT=$(cd "$(dirname "$0")/.." && pwd)
OUT=${OUT:-$ROOT/build/catalog-sweep}
PY=${PY:-python3}
CHROME=${CHROME:-"/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"}
BUNDLE=io.tedd.cmp.hig.sample
IDS=$(grep -oE '"[FASPNLT][0-9]+" to' "$ROOT/sample/composeApp/src/commonMain/kotlin/catalog/CatalogEntries.kt" | grep -oE '[FASPNLT][0-9]+')
PLATFORMS=()
while [ $# -gt 0 ]; do case $1 in -o) OUT=$2; shift;; *) PLATFORMS+=("$1");; esac; shift; done
cd "$ROOT"

desktop() {
  local o=$OUT/desktop; mkdir -p "$o"
  ./gradlew -q :sample:composeApp:renderGoldens -Pout="$o" -Pdensity=2 -Pvariant=regular \
    -Pscenes="$(echo $IDS | sed 's/\([A-Z][0-9]*\)/page:\1/g; s/ /,/g')" 2>&1 | tee "$o/log.txt" | grep -iE "exception|error" 
  for i in $IDS; do mv "$o/page_$i.png" "$o/$i.png" 2>/dev/null; done
}

web() {
  local o=$OUT/web; mkdir -p "$o"
  [ -n "${SKIP_BUILD:-}" ] || ./gradlew -q :sample:composeApp:wasmJsBrowserDistribution || return
  local dist=$ROOT/sample/composeApp/build/dist/wasmJs/productionExecutable port=8765
  (cd "$dist" && python3 -m http.server $port >/dev/null 2>&1) & local srv=$!
  sleep 1
  node "$ROOT/tools/web_shot.mjs" "$CHROME" "http://localhost:$port" "$o" $IDS | grep -i error
  kill $srv
}

ios() {
  local o=$OUT/ios; mkdir -p "$o"
  local dd=$OUT/ios-derived
  [ -n "${SKIP_BUILD:-}" ] || xcodebuild -project sample/iosApp/iosApp.xcodeproj -scheme iosApp -sdk iphonesimulator -configuration Debug \
    -destination 'generic/platform=iOS Simulator' ARCHS=arm64 ONLY_ACTIVE_ARCH=YES -derivedDataPath "$dd" build -quiet || return
  local app; app=$(find "$dd/Build/Products" -name '*.app' -maxdepth 2 | head -1)
  local udid; udid=$(xcrun simctl create w6-sweep "iPhone 17 Pro" com.apple.CoreSimulator.SimRuntime.iOS-26-5)
  xcrun simctl boot "$udid" && xcrun simctl bootstatus "$udid" -b >/dev/null
  xcrun simctl install "$udid" "$app"
  for i in $IDS; do
    xcrun simctl launch --terminate-running-process "$udid" $BUNDLE -scene "page:$i" >"$o/$i.log" 2>&1
    sleep 3
    xcrun simctl io "$udid" screenshot "$o/$i.png" >/dev/null 2>&1
    xcrun simctl spawn "$udid" launchctl list | grep -q "UIKitApplication:$BUNDLE" || echo "CRASH? $i" | tee -a "$o/log.txt"
  done
  xcrun simctl shutdown "$udid"; xcrun simctl delete "$udid"
}

android() {
  local o=$OUT/android; mkdir -p "$o"
  local adb="adb ${ADB_SERIAL:+-s $ADB_SERIAL}"
  for i in $IDS; do
    $adb shell am start -S -W -n "$BUNDLE/.MainActivity" --es scene "page:$i" >/dev/null; sleep 2
    $adb exec-out screencap -p > "$o/$i.png"
  done
  $adb logcat -d -b crash > "$o/crash.txt"
}

for p in "${PLATFORMS[@]}"; do
  echo "== $p"; $p
  "$PY" -I "$ROOT/tools/catalog_check.py" "$OUT/$p" $IDS | tee "$OUT/$p/summary.txt" | grep -v " ok "
done
