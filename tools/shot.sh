#!/bin/bash
# 장면 스크린샷 수집. shot.sh serial scene out.png [variant=regular|clear|tint|none]   (기기 화면을 402x874dp 기준 장면으로 띄우고 screencap)
. "$(dirname "$0")/env.sh"
export ANDROID_SERIAL=$1
adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard
adb shell am start -S -W -n $ACT --es scene "$2" --es variant "${4:-regular}" >/dev/null; sleep 2
adb exec-out screencap -p > "$3"
