#!/bin/bash
# API<12 glow 오버스크롤: 상단/하단 당김 캡처. glow.sh serial outdir [extra args]
. "$(dirname "$0")/env.sh"
cd "$TOOLS_DIR"; export ANDROID_SERIAL=${1:-emulator-5554}; OUT=$2
adb install -r "$APK" >/dev/null; adb logcat -c
B="${ARGS_SCROLL:-$ARGS} $3"
H=$(adb shell wm size | tail -1 | grep -oE '[0-9]+$'); W=$(adb shell wm size | tail -1 | grep -oE '[0-9]+x' | tr -d x); X=$((W/2)); A=$((H*25/100)); Z=$((H*85/100))
mkdir -p $OUT/top $OUT/bot
adb shell am start -S -W -n $ACT $B >/dev/null; sleep 3
adb shell input swipe $X $A $X $Z 2500 & for i in 1 2 3 4 5 6; do adb exec-out screencap -p > $OUT/top/f$i.png; done; wait
adb shell am start -S -W -n $ACT $B --ez end true >/dev/null; sleep 3
adb shell input swipe $X $Z $X $A 2500 & for i in 1 2 3 4 5 6; do adb exec-out screencap -p > $OUT/bot/f$i.png; done; wait
echo crash=$(adb logcat -d | grep -cE 'FATAL|AndroidRuntime: java')
adb shell wm size
