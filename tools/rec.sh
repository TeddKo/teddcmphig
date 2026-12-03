#!/bin/bash
# 제스처 1회를 화면 녹화하고 모든 프레임에 정렬 검사를 돌린다. rec.sh serial outdir name "start args" "gesture cmds"
. "$(dirname "$0")/env.sh"
cd "$TOOLS_DIR"; export ANDROID_SERIAL=$1; OUT=$2/$3; mkdir -p $OUT
geo
adb shell am start -S -W -n $ACT ${4:-$ARGS} >/dev/null; sleep 3
adb shell "screenrecord ${RECSIZE:+--size $RECSIZE} --time-limit 4 --bit-rate 60000000 /data/local/tmp/rec.mp4" & sleep 0.8
adb shell "$5"; wait
adb pull /data/local/tmp/rec.mp4 $OUT/rec.mp4 >/dev/null
ffmpeg -loglevel error -y -i $OUT/rec.mp4 $OUT/v%03d.png
echo "$3: $(python3 align.py $Y0 $Y1 20 $X $OUT/v*.png | tail -1)  moving=$(python3 lines.py 20 $OUT/v*.png | awk '{print $NF}' | sort -u | wc -l)"
