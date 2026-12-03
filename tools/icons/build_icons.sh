#!/usr/bin/env bash
# 마스터 SVG(tools/icons/master) -> 전 플랫폼 아이콘 에셋 재생성. macOS 전용(qlmanage, iconutil) + JDK 17+ + python3 (IconTool 은 Kotlin, gradle :tools:icons:run)
set -euo pipefail
here="$(cd "$(dirname "$0")" && pwd)"
root="$(cd "$here/../.." && pwd)"
tmp="$(mktemp -d)"
trap 'rm -rf "$tmp"' EXIT

python3 -I "$here/genF2.py" "$here/master"

for f in full-1024 full-1024-dark bg-1024 bg-1024-dark fg-1024 fg-1024-dark fg-1024-ios mono-1024; do
  qlmanage -t -s 1024 -o "$tmp" "$here/master/$f.svg" >/dev/null 2>&1
  test -f "$tmp/$f.svg.png" || { echo "render failed: $f" >&2; exit 1; }
done

# qlmanage 는 투명 배경을 흰색으로 합성하므로 검정/흰 배경 2장에서 알파를 복원(IconTool.alpha)
for f in fg-1024 fg-1024-dark fg-1024-ios mono-1024; do
  for c in k:000 w:fff; do
    sed "s#</defs>#</defs><rect width=\"1024\" height=\"1024\" fill=\"\\#${c#*:}\"/>#" "$here/master/$f.svg" > "$tmp/$f-${c%%:*}.svg"
    qlmanage -t -s 1024 -o "$tmp" "$tmp/$f-${c%%:*}.svg" >/dev/null 2>&1
  done
done

"$root/gradlew" -q -p "$root" :tools:icons:run --args="$root $tmp $here/master"
iconutil -c icns "$tmp/icon.iconset" -o "$root/sample/composeApp/icons/icon.icns"
echo "icons regenerated"
