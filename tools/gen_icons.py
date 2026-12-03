#!/usr/bin/env python3
"""Lucide SVG -> HigIcons.kt 생성기 (표준 라이브러리만).

사용: python3 -I tools/gen_icons.py [--svg-dir hig/icons/lucide] [--out hig/icons/src/commonMain/kotlin/io/tedd/cmp/hig/icons/HigIcons.kt]
갱신: lucide-static 새 버전의 icons/*.svg 를 hig/icons/lucide/ 로 복사(SPECS 에 쓰는 것만), LICENSE 와
hig/icons/lucide/VERSION 을 갱신한 뒤 다시 실행.
"""
import argparse
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

# (Kotlin 이름, lucide 파일명, 방향성 → autoMirror, 채움 변형)
SPECS = [
    ("ChevronBackward", "chevron-left", True, False),
    ("ChevronForward", "chevron-right", True, False),
    ("ChevronUp", "chevron-up", False, False),
    ("ChevronDown", "chevron-down", False, False),
    ("ChevronUpDown", "chevrons-up-down", False, False),
    ("Checkmark", "check", False, False),
    ("Close", "x", False, False),
    ("CloseCircle", "circle-x", False, False),
    ("CheckmarkCircle", "circle-check", False, False),
    ("Plus", "plus", False, False),
    ("PlusCircle", "circle-plus", False, False),
    ("Minus", "minus", False, False),
    ("Search", "search", False, False),
    ("Info", "info", False, False),
    ("Exclamation", "circle-alert", False, False),
    ("Warning", "triangle-alert", False, False),
    ("Help", "circle-question-mark", False, False),
    ("More", "ellipsis", False, False),
    ("MoreVertical", "ellipsis-vertical", False, False),
    ("Delete", "trash-2", False, False),
    ("Share", "share", False, False),
    ("Settings", "settings", False, False),
    ("Calendar", "calendar", False, False),
    ("Clock", "clock", False, False),
    ("Eye", "eye", False, False),
    ("EyeOff", "eye-off", False, False),
    ("Sidebar", "panel-left", True, False),
    ("ArrowUp", "arrow-up", False, False),
    ("ArrowDown", "arrow-down", False, False),
    ("ArrowBackward", "arrow-left", True, False),
    ("ArrowForward", "arrow-right", True, False),
    ("Star", "star", False, True),
    ("Heart", "heart", False, True),
    ("Person", "user", False, True),
    ("PersonCircle", "circle-user", False, False),
    ("Home", "house", False, True),
    ("Bell", "bell", False, True),
    ("Refresh", "rotate-cw", False, False),
    ("Sync", "refresh-cw", False, False),
    ("Play", "play", True, True),
    ("Pause", "pause", False, False),
    ("Grabber", "grip-horizontal", False, False),
    ("Reorder", "menu", False, False),
    ("Circle", "circle", False, True),
    ("Camera", "camera", False, False),
    ("Microphone", "mic", False, False),
    ("Location", "map-pin", False, False),
    ("Edit", "pencil", False, False),
    ("Compose", "square-pen", False, False),
    ("Link", "link", False, False),
    ("Download", "download", False, False),
    ("Upload", "upload", False, False),
    ("Folder", "folder", False, False),
    ("Photo", "image", False, False),
    ("Lock", "lock", False, False),
    ("Copy", "copy", False, False),
    ("Bookmark", "bookmark", False, True),
    ("Send", "send", True, False),
    ("Mail", "mail", False, False),
    ("Phone", "phone", True, False),
    ("Globe", "globe", False, False),
    ("Filter", "list-filter", False, False),
    ("Sliders", "sliders-horizontal", False, False),
    ("ThumbsUp", "thumbs-up", False, False),
    ("Message", "message-circle", True, False),
    ("ExternalLink", "external-link", True, False),
    ("List", "list", True, False),
    ("Grid", "layout-grid", False, False),
]

NUM = r"[-+]?(?:\d*\.\d+|\d+\.?)(?:[eE][-+]?\d+)?"
ARGS = {"M": 2, "L": 2, "H": 1, "V": 1, "C": 6, "S": 4, "Q": 4, "T": 2, "A": 7, "Z": 0}


def f(v):
    s = f"{v:.4f}".rstrip("0").rstrip(".")
    return "0" if s in ("-0", "") else s


def norm_path(d):
    """플래그가 붙은 호(a1 1 0 011-1)를 풀어 쓰는 정규화. Compose PathParser 호환 보장."""
    out = []
    for cmd, body in re.findall(r"([MmLlHhVvCcSsQqTtAaZz])([^MmLlHhVvCcSsQqTtAaZz]*)", d):
        n = ARGS[cmd.upper()]
        if n == 0:
            out.append(cmd)
            continue
        s = body.strip()
        pos = 0
        vals = []
        while True:
            m = re.compile(r"[\s,]*").match(s, pos)
            pos = m.end()
            if pos >= len(s):
                break
            if cmd.upper() == "A" and len(vals) % 7 in (3, 4):
                vals.append(s[pos])
                pos += 1
                continue
            m = re.compile(NUM).match(s, pos)
            if not m:
                sys.exit(f"path 파싱 실패: {d!r} @ {pos}")
            vals.append(m.group(0))
            pos = m.end()
        if len(vals) % n:
            sys.exit(f"인자 개수 불일치: {cmd}{body!r}")
        out.append(cmd + " " + " ".join(vals))
    return " ".join(out)


def ell(cx, cy, rx, ry):
    return (f"M {f(cx - rx)} {f(cy)} A {f(rx)} {f(ry)} 0 1 0 {f(cx + rx)} {f(cy)} "
            f"A {f(rx)} {f(ry)} 0 1 0 {f(cx - rx)} {f(cy)} Z")


def rect(x, y, w, h, rx, ry):
    if not rx and not ry:
        return f"M {f(x)} {f(y)} H {f(x + w)} V {f(y + h)} H {f(x)} Z"
    rx = rx or ry
    ry = ry or rx
    rx, ry = min(rx, w / 2), min(ry, h / 2)
    return (f"M {f(x + rx)} {f(y)} H {f(x + w - rx)} A {f(rx)} {f(ry)} 0 0 1 {f(x + w)} {f(y + ry)} "
            f"V {f(y + h - ry)} A {f(rx)} {f(ry)} 0 0 1 {f(x + w - rx)} {f(y + h)} "
            f"H {f(x + rx)} A {f(rx)} {f(ry)} 0 0 1 {f(x)} {f(y + h - ry)} "
            f"V {f(y + ry)} A {f(rx)} {f(ry)} 0 0 1 {f(x + rx)} {f(y)} Z")


def shapes(svg_file):
    root = ET.parse(svg_file).getroot()
    paths = []
    for el in root:
        tag = el.tag.split("}")[-1]
        a = {k: float(v) for k, v in el.attrib.items() if re.fullmatch(NUM, v)}
        if tag == "path":
            paths.append(norm_path(el.attrib["d"]))
        elif tag == "circle":
            paths.append(ell(a["cx"], a["cy"], a["r"], a["r"]))
        elif tag == "ellipse":
            paths.append(ell(a["cx"], a["cy"], a["rx"], a["ry"]))
        elif tag == "rect":
            paths.append(rect(a.get("x", 0), a.get("y", 0), a["width"], a["height"], a.get("rx", 0), a.get("ry", 0)))
        elif tag == "line":
            paths.append(f"M {f(a['x1'])} {f(a['y1'])} L {f(a['x2'])} {f(a['y2'])}")
        elif tag in ("polyline", "polygon"):
            p = [float(x) for x in re.findall(NUM, el.attrib["points"])]
            pts = [f"{f(p[i])} {f(p[i + 1])}" for i in range(0, len(p), 2)]
            paths.append("M " + " L ".join(pts) + (" Z" if tag == "polygon" else ""))
        else:
            sys.exit(f"{svg_file.name}: 미지원 요소 <{tag}>")
    return paths


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--svg-dir", default=str(ROOT / "hig/icons/lucide"))
    ap.add_argument("--out", default=str(ROOT / "hig/icons/src/commonMain/kotlin/io/tedd/cmp/hig/icons/HigIcons.kt"))
    args = ap.parse_args()
    svg_dir = Path(args.svg_dir)
    version = (svg_dir / "VERSION").read_text().strip()
    lines = [
        "package io.tedd.cmp.hig.icons",
        "",
        f"// GENERATED by tools/gen_icons.py from Lucide {version} (ISC). 직접 수정 금지.",
        "",
        "/** Lucide 원본 버전. */",
        f'const val LUCIDE_VERSION: String = "{version}"',
        "",
        "object HigIcons {",
    ]
    names = []
    for kt, src, mirror, filled in SPECS:
        ps = shapes(svg_dir / f"{src}.svg")
        body = ", ".join(f'"{p}"' for p in ps)
        lines.append(f'    val {kt}: HigGlyph = HigGlyph("{kt}", listOf({body}), autoMirror = {str(mirror).lower()})')
        names.append(kt)
        if filled:
            lines.append(f'    val {kt}Filled: HigGlyph = HigGlyph("{kt}Filled", listOf({body}), autoMirror = {str(mirror).lower()}, filled = true)')
            names.append(kt + "Filled")
    lines.append("")
    lines.append("    val all: List<HigGlyph> = listOf(" + ", ".join(names) + ")")
    lines.append("}")
    Path(args.out).write_text("\n".join(lines) + "\n")
    print(f"{len(names)} glyphs -> {args.out}")


if __name__ == "__main__":
    main()
