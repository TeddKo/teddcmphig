#!/usr/bin/env bash
# 사용: scripts/glass-shots.sh <adb-serial> [패키지 또는 클래스 FQCN(생략 시 glassshot 패키지 전체)]
set -euo pipefail
serial="${1:?adb serial 필요}"
filter="${2:-io.tedd.cmp.hig.components.glassshot}"
out="${TMPDIR:-/tmp}/glass-shots/$serial"
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
adb="$ANDROID_HOME/platform-tools/adb"

case "$filter" in *.[A-Z]*) key=class ;; *) key=package ;; esac
"$adb" -s "$serial" shell "rm -f /data/local/tmp/glass-shots/*"
mkdir -p "$out"
rc=0
ANDROID_SERIAL="$serial" ./gradlew :hig:components:connectedAndroidDeviceTest \
  "-Pandroid.testInstrumentationRunnerArguments.$key=$filter" || rc=$?
"$adb" -s "$serial" pull /data/local/tmp/glass-shots/. "$out/"
echo "gradle rc=$rc, PNG: $out"
exit "$rc"
