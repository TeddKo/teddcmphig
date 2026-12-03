#!/bin/bash
# bounce 오버스크롤 정렬(당김/스프링백) + 일반 fling 정렬. verify_bounce.sh outdir serial...
. "$(dirname "$0")/env.sh"
cd "$TOOLS_DIR"; OUT=$1; shift; mkdir -p "$OUT"
B="${ARGS_SCROLL:-$ARGS} --ez bounce true"
for s in "$@"; do
  export ANDROID_SERIAL=$s; geo; XO=20; XI=$X
  H=$(adb shell wm size | tail -1 | grep -oE '[0-9]+$'); A=$(( H * 25 / 100 )); Z=$(( H * 85 / 100 ))
  adb install -r "$APK" >/dev/null
  for k in 1 2 3; do out=$OUT/$s-pull-$k; mkdir -p $out
    adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard
    adb shell am start -S -W -n $ACT $B >/dev/null; sleep 3
    adb shell input swipe $X $A $X $Z 2500 & for i in 1 2 3 4 5 6 7 8 9 10 11 12; do adb exec-out screencap -p > $out/f$(printf %02d $i).png; done; wait
  done
  echo "$s bounce pull+release align: $(python3 align.py $Y0 $Y1 $XO $XI $OUT/$s-pull-*/f*.png | tail -1)"
  for k in 1 2 3; do out=$OUT/$s-fl-$k; mkdir -p $out
    adb shell am start -S -W -n $ACT $B >/dev/null; sleep 3
    adb shell input swipe $X $Z $X $A 150 & for i in 1 2 3 4 5 6 7 8 9 10; do adb exec-out screencap -p > $out/f$(printf %02d $i).png; done; wait
  done
  echo "$s fling align: $(python3 align.py $Y0 $Y1 $XO $XI $OUT/$s-fl-*/f*.png | tail -1)"
  adb logcat -c
  adb shell am start -S -W -n $ACT $B >/dev/null; sleep 3
  for i in 1 2 3 4 5 6 7 8; do adb shell input swipe $X $Z $X $A 120; sleep 0.6; done
  echo "$s cost: $(adb logcat -d -s $TAG:I | tail -1) crash=$(adb logcat -d | grep -cE 'FATAL|AndroidRuntime: java')"
done
