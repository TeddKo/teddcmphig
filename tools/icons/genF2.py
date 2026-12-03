"""Concept F without the toggle: isometric 3-tile stack (hue gradient bottom, two glass tiles).
Writes preview layers, iOS opaque foreground, and mono. python3 -I genF2.py <out_dir>"""
import sys, math
OUT = sys.argv[1]
S, R, D = 358, 86, 120
YB, YM, YT = 512 + D, 512, 512 - D
M = "matrix(0.8660254 0.5 -0.8660254 0.5 512 %d)"


def rect(cy, fill, extra="", s=S, r=R):
    return (f'<rect x="{-s/2}" y="{-s/2}" width="{s}" height="{s}" rx="{r}" fill="{fill}" {extra} '
            f'transform="{M % cy}"/>')


def defs(dark):
    stops = ([("0", "#14C8D8"), ("0.35", "#7BE04A"), ("0.65", "#FFB627"), ("1", "#FF4F7B")] if not dark else
             [("0", "#0FA3B1"), ("0.35", "#5DB83A"), ("0.65", "#E09A1A"), ("1", "#E03A66")])
    g = "".join(f'<stop offset="{o}" stop-color="{c}"/>' for o, c in stops)
    return (f'<linearGradient id="hue" gradientUnits="userSpaceOnUse" x1="-{S/2}" y1="{S/2}" x2="{S/2}" y2="-{S/2}">{g}</linearGradient>'
            '<linearGradient id="rim" gradientUnits="userSpaceOnUse" x1="-180" y1="-180" x2="180" y2="180">'
            '<stop offset="0" stop-color="#fff" stop-opacity="0.95"/><stop offset="0.5" stop-color="#fff" stop-opacity="0.25"/>'
            '<stop offset="1" stop-color="#fff" stop-opacity="0.7"/></linearGradient>')


def glass(cy, op):
    return rect(cy + 18, "#fff", 'fill-opacity="0.12"') + rect(cy, "#fff", f'fill-opacity="{op}" stroke="url(#rim)" stroke-width="7"')


def fg(dark):
    fm, ft = (0.22, 0.30) if not dark else (0.16, 0.22)
    bottom = rect(YB + 22, "#000", 'fill-opacity="0.25"') + rect(YB, "url(#hue)")
    return bottom + glass(YM, fm) + glass(YT, ft)


def poly(cy, hw, hh, r):
    pts = []
    for cx, cyy, a0 in [(hw - r, -hh + r, -90), (hw - r, hh - r, 0), (-hw + r, hh - r, 90), (-hw + r, -hh + r, 180)]:
        for i in range(11):
            a = math.radians(a0 + 9 * i)
            x, y = cx + r * math.cos(a), cyy + r * math.sin(a)
            pts.append((0.8660254 * (x - y) + 512, 0.5 * (x + y) + cy))
    return "M" + "L".join(f"{x:.1f} {y:.1f}" for x, y in pts) + "Z"


def gaps(G=28):
    full = "M0 0H1024V1024H0Z"
    return (f'<clipPath id="a"><path clip-rule="evenodd" d="{full}{poly(YM, S/2+G/2, S/2+G/2, R+G/2)}"/></clipPath>'
            f'<clipPath id="b"><path clip-rule="evenodd" d="{full}{poly(YT, S/2+G/2, S/2+G/2, R+G/2)}"/></clipPath>')


def stack(fb, fm, ft):
    """three opaque tiles, lower ones cut by a gap around the tile above"""
    return (f'<g clip-path="url(#a)">{rect(YB, fb)}</g><g clip-path="url(#b)">{rect(YM, fm)}</g>{rect(YT, ft)}')


def svg(vb, inner, d="", scale=None):
    g = f'<g transform="scale({scale})">{inner}</g>' if scale else inner
    return f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {vb} {vb}" width="{vb}" height="{vb}"><defs>{d}</defs>{g}</svg>'


def bg(dark):
    c = ("#2A55D6", "#0C1A55") if not dark else ("#0B1638", "#03050D")
    d = f'<linearGradient id="bg" x1="0.2" y1="0" x2="0.8" y2="1"><stop offset="0" stop-color="{c[0]}"/><stop offset="1" stop-color="{c[1]}"/></linearGradient>'
    return d, '<rect width="1024" height="1024" fill="url(#bg)"/>'


def w(n, s):
    open(f"{OUT}/{n}", "w").write(s)


for dark in (False, True):
    sfx = "-dark" if dark else ""
    bd, bi = bg(dark)
    w(f"bg-1024{sfx}.svg", svg(1024, bi, bd))
    w(f"fg-1024{sfx}.svg", svg(1024, fg(dark), defs(dark)))
    w(f"full-1024{sfx}.svg", svg(1024, bi + fg(dark), bd + defs(dark)))
w("fg-1024-ios.svg", svg(1024, stack("url(#hue)", "#DCE6FF", "#FFFFFF"), defs(False) + gaps()))
bd, bi = bg(False)
w("bg-108.svg", svg(108, bi, bd, scale=108 / 1024))
w("fg-108.svg", svg(108, fg(False), defs(False), scale=108 / 1024))
w("mono-108.svg", svg(108, stack("#000", "#000", "#000"), gaps(), scale=108 / 1024))
w("mono-1024.svg", svg(1024, stack("#000", "#000", "#000"), gaps()))
