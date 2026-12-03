#!/bin/bash
# 공용 설정. 모든 값은 환경변수로 덮어쓴다.
TOOLS_DIR=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)
ROOT=$(cd "$TOOLS_DIR/.." && pwd)
PKG=${PKG:-io.tedd.cmp.hig.sample}
ACT=${ACT:-$PKG/.MainActivity}
APK=${APK:-$ROOT/sample/androidApp/build/outputs/apk/debug/androidApp-debug.apk}
# 장면 선택 extra. 예: ARGS="--es scene rgbx_bar"
ARGS=${ARGS:---es scene main}
TAG=${TAG:-CmpHig}

# geo: 현재 ANDROID_SERIAL 화면에서 하단 캡슐 바(마진 16dp, 높이 64dp) 중앙 밴드와 중심 x 를 구한다. GEO="Y0 Y1 X" 로 덮어쓰기 가능.
geo() {
  if [ -n "$GEO" ]; then read Y0 Y1 X <<< "$GEO"; return; fi
  local size dens W H
  size=$(adb shell wm size | tail -1 | grep -oE '[0-9]+x[0-9]+'); W=${size%x*}; H=${size#*x}
  dens=$(adb shell wm density | tail -1 | grep -oE '[0-9]+$')
  Y0=$(( H - dens * 64 / 160 )); Y1=$(( H - dens * 32 / 160 )); X=$(( W / 2 ))
}
