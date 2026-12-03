#!/bin/bash
# 상단 당김(stretch) 유지 후 스크린샷, 글래스 상태 로그. hold.sh serial outdir "name|args"...
. "$(dirname "$0")/env.sh"
cd "$TOOLS_DIR"
export ANDROID_SERIAL=$1; OUT=$2; shift 2
geo
mkdir -p "$OUT"
adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard; sleep 1
for spec in "$@"; do
  name=${spec%%|*}; args=${spec#*|}
  adb logcat -c
  adb shell am start -S -W -n $ACT $args >/dev/null; sleep 3
  adb exec-out screencap -p > "$OUT/$name-rest.png"
  adb shell "input motionevent DOWN $X 500; for y in 600 700 800 900 1000 1100 1200 1300; do input motionevent MOVE $X \$y; done"
  sleep 1.5
  adb logcat -d -s $TAG:I | grep STRETCH | tail -1
  adb exec-out screencap -p > "$OUT/$name-hold.png"
  adb logcat -d -s $TAG:I | grep STRETCH | tail -1
  adb shell input motionevent UP $X 1300; sleep 1
  echo "$name: $(python3 align.py $Y0 $Y1 20 $X "$OUT/$name-hold.png" | head -1)"
done
