#!/bin/bash
# OS 오버스크롤(stretch 12+ / glow <12) 유지 + 글래스 추종: 상단 당김+해제, 하단 당김+해제, 상단 fling 흡수 정렬. verify_os.sh serial outdir
. "$(dirname "$0")/env.sh"
cd "$TOOLS_DIR"
export ANDROID_SERIAL=$1; OUT=$2
B=${ARGS_SCROLL:-$ARGS}
geo
H=$(adb shell wm size | tail -1 | grep -oE '[0-9]+$'); A=$(( H * 25 / 100 )); Z=$(( H * 85 / 100 ))
adb install -r "$APK" >/dev/null
adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard; adb logcat -c
shots() { for i in $(seq -w 1 $1); do adb exec-out screencap -p > $2/f$i.png; done; }
for k in 1 2 3; do o=$OUT/top-$k; mkdir -p $o
  adb shell am start -S -W -n $ACT $B >/dev/null; sleep 3
  adb shell input swipe $X $A $X $Z 2500 & shots 12 $o; wait
done
echo "top pull+release: $(python3 align.py $Y0 $Y1 20 $X $OUT/top-*/f*.png | tail -1)"
for k in 1 2 3; do o=$OUT/bot-$k; mkdir -p $o
  adb shell am start -S -W -n $ACT $B --ez end true >/dev/null; sleep 3
  adb shell input swipe $X $Z $X $A 2500 & shots 12 $o; wait
done
echo "bottom pull+release: $(python3 align.py $Y0 $Y1 20 $X $OUT/bot-*/f*.png | tail -1)"
for k in 1 2 3; do o=$OUT/abs-$k; mkdir -p $o
  adb shell am start -S -W -n $ACT $B >/dev/null; sleep 3
  adb shell input swipe $X $Z $X $A 400; sleep 1.5
  adb shell input swipe $X $A $X $Z 80 & shots 10 $o; wait
done
echo "fling absorb at top: $(python3 align.py $Y0 $Y1 20 $X $OUT/abs-*/f*.png | tail -1)"
echo "cost: $(adb logcat -d -s $TAG:I | tail -1) crash=$(adb logcat -d | grep -cE 'FATAL|AndroidRuntime: java')"
