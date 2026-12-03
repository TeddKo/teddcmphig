#!/bin/bash
# 오버스크롤 정렬 6시나리오(상단/하단 hold, pull+release, fling absorb, 하단 fling, 일반 fling). os6.sh serial outdir [Y0 Y1 XO XI]
# 글래스 플랫 영역 y 범위는 장면 레이아웃(상태바 아래 30%~48%)에서 나온 값이 기본. 판정은 align_lines.py(다중 선 중심).
. "$(dirname "$0")/env.sh"
export ANDROID_SERIAL=$1; OUT=$2; mkdir -p "$OUT"
Y0=${3:-968}; Y1=${4:-1458}; XO=${5:-20}; XI=${6:-864}
X=720
adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard; sleep 1
rec() { # name start gesture
  adb shell am start -S -W -n $ACT --es scene overscroll $2 >/dev/null; sleep 3
  adb shell "screenrecord --size 1440x3040 --time-limit 5 --bit-rate 60000000 /data/local/tmp/rec.mp4" & sleep 0.8
  adb shell "$3"; wait
  adb pull /data/local/tmp/rec.mp4 "$OUT/$1.mp4" >/dev/null
}
hold() { # name start moves
  adb shell am start -S -W -n $ACT --es scene overscroll $2 >/dev/null; sleep 3
  adb shell "input motionevent DOWN $X $4; for y in $3; do input motionevent MOVE $X \$y; done"; sleep 1.5
  adb exec-out screencap -p > "$OUT/$1.png"
  adb shell input motionevent UP $X 1300; sleep 1
}
hold top_hold "" "600 700 800 900 1000 1100 1200 1300" 500
hold bottom_hold "--es start bottom" "2000 1900 1800 1700 1600 1500 1400 1300" 2300
rec pull_release "" "input motionevent DOWN $X 500; for y in 600 700 800 900 1000 1100 1200 1300; do input motionevent MOVE $X \$y; done; input motionevent UP $X 1300"
rec fling_absorb "" "input swipe $X 600 $X 2400 120"
rec bottom_fling "--es start bottom" "input swipe $X 2400 $X 600 120"
rec plain_fling "" "input swipe $X 2400 $X 600 120"
for n in top_hold bottom_hold; do echo "$n: $(python3 "$TOOLS_DIR/align_lines.py" $Y0 $Y1 $XO $XI "$OUT/$n.png" | tail -1)"; done
for n in pull_release fling_absorb bottom_fling plain_fling; do echo "$n: $(python3 "$TOOLS_DIR/align_lines.py" $Y0 $Y1 $XO $XI "$OUT/$n.mp4" | tail -1)"; done
