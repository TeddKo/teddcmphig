#!/usr/bin/env python3
"""colors.json (ios-probe dump-colors) -> HigPalette.kt (생성물, 손편집 금지).

사용: python3 tools/gen_palette.py goldens/ios-native/colors.json <out.kt> [--package io.tedd.cmp.hig.tokens.color]
`DynamicColor` 는 W1 이 정의(light, dark, lightHighContrast, darkHighContrast, darkElevated, darkElevatedHighContrast).
extended sRGB 값은 8비트 sRGB 로 클램프, 알파는 0..255 로 반올림. light 의 elevated 는 base 와 달라지면 경고.
"""
import argparse, json, sys


def argb(c):
    r, g, b, a = (max(0, min(255, round(v * 255))) for v in c)
    return f"0x{a:02X}{r:02X}{g:02X}{b:02X}"


def pascal(n):
    return n[0].upper() + n[1:]


def main():
    p = argparse.ArgumentParser()
    p.add_argument("colors_json")
    p.add_argument("out")
    p.add_argument("--package", default="io.tedd.cmp.hig.tokens.color")
    o = p.parse_args()
    d = json.load(open(o.colors_json))
    cb = d["combinations"]
    names = list(cb["light_normal_base"].keys())
    L = [
        "// 생성물: tools/gen_palette.py (입력 colors.json, iOS %s). 손편집 금지." % d.get("os", "?"),
        f"package {o.package}",
        "",
        "import androidx.compose.ui.graphics.Color",
        "",
        "object HigPalette {",
    ]
    for n in names:
        if cb["light_normal_elevated"][n] != cb["light_normal_base"][n] or cb["light_high_elevated"][n] != cb["light_high_base"][n]:
            print(f"warn: {n} light elevated != base (DynamicColor 에 lightElevated 필드 없음)", file=sys.stderr)
        f = lambda k: f"Color({argb(cb[k][n])})"
        L.append(f"    val {pascal(n)} = DynamicColor(")
        L.append(f"        light = {f('light_normal_base')}, dark = {f('dark_normal_base')},")
        L.append(f"        lightHighContrast = {f('light_high_base')}, darkHighContrast = {f('dark_high_base')},")
        L.append(f"        darkElevated = {f('dark_normal_elevated')}, darkElevatedHighContrast = {f('dark_high_elevated')},")
        L.append("    )")
    L.append("}")
    open(o.out, "w").write("\n".join(L) + "\n")
    print(f"wrote {o.out} ({len(names)} colors)")


if __name__ == "__main__":
    main()
