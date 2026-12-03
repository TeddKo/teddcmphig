#!/usr/bin/env python3
"""렌더 PNG vs iOS 골든 비교 (설계 문서 §6 V3 지표). 표준 라이브러리만 사용.

golden_compare.py <scene> <rendered.png> [--density 3] [--variant regular] [--mode light]
                  [--golden-dir <dir>] [--report out.md]

장면 json 모드(컴포넌트 비교, 설계 §8.2):
golden_compare.py <scenes/id.json> <ours.png> --native <probe.png> [--pad 8] [--bbox-thr 12] [--report goldens/reports/<id>.md]
  json: {"id","canvas":{"w","h"},"density", "elements":[{"id","kind","frame":[x,y,w,h](pt),"text":bool,
         "textFrames":[[x,y,w,h]...](선택, 없으면 frame 중앙 영역),"fillPoint":[x,y](선택)}]}
  요소별 frame+pad 크롭 -> 텍스트 마스크 제외 RGB/ΔE00(mean/p95/max), 채움 5x5 ΔE00, bbox(알파/대비) 비교.

rendered 의 밀도가 3 이 아니면 최근접 리샘플로 골든 크기(1206x2622 = 402x874pt @3x)에 맞춘다.
Android 스크린샷처럼 크기가 다르면 --density 대신 해당 기기 density(px/dp)를 준다.
"""
import argparse, math, os, sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from compare import load

GW, GH, GD = 402, 874, 3
HERE = os.path.dirname(os.path.abspath(__file__))
DEFAULT_GOLDEN_DIR = os.path.normpath(os.path.join(HERE, '..', 'goldens', 'ios'))


def golden_name(scene, variant, mode):
    if scene == 'main':
        return f's265_{variant}_{mode}.png'
    pat, shape = scene.split('_')
    return f'b265_{variant}_{pat}_{mode}_{shape}.png'


def glass_regions(scene):
    """(이름, cx, cy, w, h, 반지름) pt 단위. 반지름은 둥근 사각 SDF 의 코너 반경."""
    if scene == 'main':
        return [('bar', GW / 2, GH - 34 - 16 - 32, GW - 32, 64, 32), ('button', GW - 16 - 32, 62 + 48 + 32, 64, 64, 32)]
    shape = scene.split('_')[1]
    c = (GW / 2, (62 + GH - 34) / 2)  # 세이프에어리어 중앙
    return [('glass',) + c + {'circle': (300, 300, 150), 'bar': (300, 64, 32),
                              'rect': (300, 300, 40), 'small': (300, 120, 40)}[shape]]


def sdf(x, y, cx, cy, w, h, r):
    qx, qy = abs(x - cx) - (w / 2 - r), abs(y - cy) - (h / 2 - r)
    return math.hypot(max(qx, 0), max(qy, 0)) + min(max(qx, qy), 0) - r


def resample(img, density):
    w, h, bpp, rows = img
    if abs(density - GD) < 1e-6 and w == GW * GD:
        return img
    nw, nh = GW * GD, GH * GD
    out = []
    for y in range(nh):
        src = rows[min(h - 1, int(y * h / nh))]
        out.append(bytearray(b''.join(bytes(src[min(w - 1, int(x * w / nw)) * bpp:][:bpp]) for x in range(nw))))
    return nw, nh, bpp, out


def lum(img, x, y):
    _, _, bpp, rows = img
    r = rows[y]
    return 0.299 * r[x * bpp] + 0.587 * r[x * bpp + 1] + 0.114 * r[x * bpp + 2]


def px(img, x, y):
    _, _, bpp, rows = img
    return rows[y][x * bpp:x * bpp + 3]


def region_stats(a, g, regions):
    """글래스 내부 평균/최대 차이, 림 밴드(내측 6pt) 평균, 외부 평균(정합 확인)."""
    ins = rim = out = 0
    nin = nrim = nout = 0
    mx = 0
    for y in range(GH * GD):
        for x in range(GW * GD):
            ptx, pty = (x + .5) / GD, (y + .5) / GD
            d = min(sdf(ptx, pty, *r[1:]) for r in regions)
            if d > 2 and y % 3 and x % 3:  # 외부는 1/9 표본
                continue
            pa, pg = px(a, x, y), px(g, x, y)
            e = (abs(pa[0] - pg[0]) + abs(pa[1] - pg[1]) + abs(pa[2] - pg[2])) / 3
            if d <= 0:
                ins += e; nin += 1; mx = max(mx, e)
                if d > -6: rim += e; nrim += 1
            elif d > 2:
                out += e; nout += 1
    f = lambda s, n: s / n if n else float('nan')
    return f(ins, nin), mx, f(rim, nrim), f(out, nout)


def stripe_centers(img, y, x0, x1):
    """행 y 의 어두운 구간 중심(어두움 가중), [x0,x1) pt 범위."""
    res, run = [], []
    for X in range(int(x0 * GD), int(x1 * GD)):
        v = lum(img, X, y)
        if v < 160: run.append((X + .5, 255 - v))
        elif run:
            res.append(sum(p * w for p, w in run) / sum(w for _, w in run) / GD); run = []
    return res


def rim_profile(scene, a, g, regions):
    """v 장면: 글래스 좌측 림 안쪽으로 줄무늬(4pt 폭, 16pt 간격) 변위 표. 원본 중심 16k+2pt."""
    if not scene.startswith('v_'):
        return None
    name, cx, cy, w, h, r = regions[0]
    left = cx - w / 2
    y = int(cy * GD)
    rows = []
    ca, cg = stripe_centers(a, y, left - 20, left + 70), stripe_centers(g, y, left - 20, left + 70)
    for tag, cs in (('golden', cg), ('render', ca)):
        for c in cs:
            src = round((c - 2) / 16) * 16 + 2
            rows.append((tag, c - left, c - src))
    return rows


def erf_fit(vals, x0):
    lo, hi = sum(vals[:15]) / 15, sum(vals[-15:]) / 15
    best = None
    n = len(vals)
    for s10 in range(5, 300, 5):
        s = s10 / 10
        for c10 in range(-n * 5, n * 5 + 1, 5):
            c = x0 + n / 2 + c10 / 10
            e = sum((lo + (hi - lo) * .5 * (1 + math.erf((x0 + i + .5 - c) / (s * math.sqrt(2)))) - v) ** 2 for i, v in enumerate(vals))
            if best is None or e < best[0]: best = (e, s, c)
    return best[1] / GD, math.sqrt(best[0] / n), lo, hi


def sigma(scene, a, g):
    """split/hsplit 장면: 글래스 중심선의 계단 에지 erf 적합 σ(pt)."""
    if scene.startswith('split_'):
        xs = range(int((GW / 2 - 30) * GD), int((GW / 2 + 30) * GD)); y = GH * GD // 2
        return [erf_fit([lum(i, x, y) for x in xs], xs[0]) for i in (g, a)]
    if scene.startswith('hsplit_'):
        ys = range(int((GH / 2 - 30) * GD), int((GH / 2 + 30) * GD)); x = GW * GD // 2
        return [erf_fit([lum(i, x, y) for y in ys], ys[0]) for i in (g, a)]
    return None


# ---- 장면 json 모드: 프레임 크롭 / 텍스트 마스크 / ΔE00 / bbox ----

def srgb_to_lab(r, g, b):
    """sRGB 0..255 -> CIE Lab (D65)."""
    def lin(c):
        c /= 255
        return c / 12.92 if c <= 0.04045 else ((c + 0.055) / 1.055) ** 2.4
    r, g, b = lin(r), lin(g), lin(b)
    x = (0.4124564 * r + 0.3575761 * g + 0.1804375 * b) / 0.95047
    y = 0.2126729 * r + 0.7151522 * g + 0.0721750 * b
    z = (0.0193339 * r + 0.1191920 * g + 0.9503041 * b) / 1.08883
    f = lambda t: t ** (1 / 3) if t > 216 / 24389 else (24389 / 27 * t + 16) / 116
    fx, fy, fz = f(x), f(y), f(z)
    return 116 * fy - 16, 500 * (fx - fy), 200 * (fy - fz)


def delta_e00(lab1, lab2):
    """CIEDE2000 (Sharma, Wu, Dalal 2005). kL=kC=kH=1."""
    L1, a1, b1 = lab1; L2, a2, b2 = lab2
    C1, C2 = math.hypot(a1, b1), math.hypot(a2, b2)
    G = .5 * (1 - math.sqrt(((C1 + C2) / 2) ** 7 / (((C1 + C2) / 2) ** 7 + 25 ** 7)))
    a1p, a2p = (1 + G) * a1, (1 + G) * a2
    C1p, C2p = math.hypot(a1p, b1), math.hypot(a2p, b2)
    h1p = math.degrees(math.atan2(b1, a1p)) % 360 if C1p else 0.0
    h2p = math.degrees(math.atan2(b2, a2p)) % 360 if C2p else 0.0
    dLp, dCp = L2 - L1, C2p - C1p
    if C1p * C2p == 0: dhp = 0.0
    else:
        dhp = h2p - h1p
        if dhp > 180: dhp -= 360
        elif dhp < -180: dhp += 360
    dHp = 2 * math.sqrt(C1p * C2p) * math.sin(math.radians(dhp / 2))
    Lbp, Cbp = (L1 + L2) / 2, (C1p + C2p) / 2
    if C1p * C2p == 0: hbp = h1p + h2p
    elif abs(h1p - h2p) <= 180: hbp = (h1p + h2p) / 2
    else: hbp = (h1p + h2p + 360) / 2 if h1p + h2p < 360 else (h1p + h2p - 360) / 2
    T = (1 - .17 * math.cos(math.radians(hbp - 30)) + .24 * math.cos(math.radians(2 * hbp))
         + .32 * math.cos(math.radians(3 * hbp + 6)) - .20 * math.cos(math.radians(4 * hbp - 63)))
    dth = 30 * math.exp(-(((hbp - 275) / 25) ** 2))
    RC = 2 * math.sqrt(Cbp ** 7 / (Cbp ** 7 + 25 ** 7))
    SL = 1 + .015 * (Lbp - 50) ** 2 / math.sqrt(20 + (Lbp - 50) ** 2)
    SC, SH = 1 + .045 * Cbp, 1 + .015 * Cbp * T
    RT = -math.sin(math.radians(2 * dth)) * RC
    return math.sqrt((dLp / SL) ** 2 + (dCp / SC) ** 2 + (dHp / SH) ** 2 + RT * (dCp / SC) * (dHp / SH))


def to_canvas(img, cw, ch, density):
    """이미지를 canvas*density 크기로 최근접 리샘플(이미 같으면 그대로)."""
    w, h, bpp, rows = img
    nw, nh = round(cw * density), round(ch * density)
    if (w, h) == (nw, nh): return img
    return nw, nh, bpp, [bytearray(b''.join(bytes(rows[min(h - 1, y * h // nh)][min(w - 1, x * w // nw) * bpp:][:bpp]) for x in range(nw))) for y in range(nh)]


def crop_rgba(img, x0, y0, x1, y1):
    """px 사각형 -> [[(r,g,b,a)]] (이미지 밖은 잘라냄). 3채널이면 a=255."""
    w, h, bpp, rows = img
    x0, y0, x1, y1 = max(0, x0), max(0, y0), min(w, x1), min(h, y1)
    return [[(*r[x * bpp:x * bpp + 3], r[x * bpp + 3] if bpp == 4 else 255) for x in range(x0, x1)] for r in (rows[y] for y in range(y0, y1))]


def detect_bbox(pix, thr=12):
    """크롭 가장자리 평균색(배경)과 알파/최대채널 차가 thr 초과인 픽셀의 bbox (x0,y0,x1,y1) px, 없으면 None.
    크롭은 컴포넌트보다 충분히 커서 가장자리가 배경이어야 한다."""
    h, w = len(pix), len(pix[0])
    edge = pix[0] + pix[-1] + [r[0] for r in pix] + [r[-1] for r in pix]
    bg = [sum(p[c] for p in edge) / len(edge) for c in range(4)]
    xs0, ys0, xs1, ys1 = w, h, -1, -1
    for y, row in enumerate(pix):
        for x, p in enumerate(row):
            if max(abs(p[c] - bg[c]) for c in range(4)) > thr:
                xs0, ys0, xs1, ys1 = min(xs0, x), min(ys0, y), max(xs1, x), max(ys1, y)
    return None if xs1 < 0 else (xs0, ys0, xs1 + 1, ys1 + 1)


def pct(vals, q):
    v = sorted(vals)
    return v[min(len(v) - 1, math.ceil(q * len(v)) - 1)] if v else float('nan')


def text_masks(el):
    """텍스트 마스크 사각형(pt). text=false -> 없음. textFrames 없으면 frame 중앙(가로 80%, 세로 60%)."""
    if not el.get('text'): return []
    if el.get('textFrames'): return [tuple(t) for t in el['textFrames']]
    x, y, w, h = el['frame']
    return [(x + w * .1, y + h * .2, w * .8, h * .6)]


def compare_element(el, ours, native, density, pad=8, thr=12):
    """요소 하나: 마스크 제외 RGB/ΔE00 통계, 채움 5x5 ΔE00, 양쪽 bbox(pt, 캔버스 좌표)와 차이."""
    x, y, w, h = el['frame']
    cx0, cy0, cx1, cy1 = [round(v * density) for v in (x - pad, y - pad, x + w + pad, y + h + pad)]
    A, N = crop_rgba(ours, cx0, cy0, cx1, cy1), crop_rgba(native, cx0, cy0, cx1, cy1)
    masks = [(round(a * density) - cx0, round(b * density) - cy0, round((a + c) * density) - cx0, round((b + d) * density) - cy0)
             for a, b, c, d in text_masks(el)]
    de, rgb = [], []
    for j, (ra, rn) in enumerate(zip(A, N)):
        for i, (pa, pn) in enumerate(zip(ra, rn)):
            if any(m[0] <= i < m[2] and m[1] <= j < m[3] for m in masks): continue
            de.append(delta_e00(srgb_to_lab(*pa[:3]), srgb_to_lab(*pn[:3])))
            rgb.append(sum(abs(pa[k] - pn[k]) for k in range(3)) / 3)
    fx, fy = el.get('fillPoint') or ((x + w / 2, y + h / 2) if not el.get('text') else (x + min(w, h) * .15, y + h / 2))
    fcx, fcy = round(fx * density) - cx0, round(fy * density) - cy0

    def avg(P):
        px_ = [P[j][i] for j in range(max(0, fcy - 2), min(len(P), fcy + 3)) for i in range(max(0, fcx - 2), min(len(P[0]), fcx + 3))]
        return tuple(sum(p[k] for p in px_) / len(px_) for k in range(3))
    fill = delta_e00(srgb_to_lab(*avg(A)), srgb_to_lab(*avg(N)))
    bb = {}
    for tag, P in (('ours', A), ('native', N)):
        b = detect_bbox(P, thr)
        bb[tag] = None if b is None else tuple((v + o) / density for v, o in zip(b, (cx0, cy0, cx0, cy0)))
    d = None
    if bb['ours'] and bb['native']:
        a, n = bb['ours'], bb['native']
        d = (a[0] - n[0], a[1] - n[1], (a[2] - a[0]) - (n[2] - n[0]), (a[3] - a[1]) - (n[3] - n[1]))
    return {'id': el['id'], 'kind': el.get('kind', ''), 'text': bool(el.get('text')), 'n': len(de),
            'de_mean': sum(de) / len(de) if de else float('nan'), 'de_p95': pct(de, .95), 'de_max': max(de, default=float('nan')),
            'rgb_mean': sum(rgb) / len(rgb) if rgb else float('nan'), 'rgb_max': max(rgb, default=float('nan')),
            'fill_de': fill, 'bbox': bb, 'bbox_d': d}


def scene_report(scene, res, ours_path, native_path):
    L = [f"# 골든 비교(장면): {scene['id']}", '', f'- 우리: `{ours_path}`', f'- 네이티브: `{native_path}`',
         f"- 캔버스 {scene['canvas']['w']}x{scene['canvas']['h']}pt @{scene['density']}x", '',
         '| 요소 | 종류 | ΔE00 mean/p95/max | RGB mean/max | 채움 5x5 ΔE00 | bbox 차 dx,dy,dw,dh(pt) | 판정 |', '|---|---|---|---|---|---|---|']
    for r in res:
        tol = 1.0 if r['text'] else 1 / 3 + 1e-6
        ok_fill = r['fill_de'] <= 1.5
        d = r['bbox_d']
        ok_bb = d is not None and max(abs(v) for v in d) <= tol
        bbs = 'bbox 없음' if d is None else ','.join(f'{v:+.2f}' for v in d)
        L.append(f"| {r['id']} | {r['kind']}{' (text masked)' if r['text'] else ''} | {r['de_mean']:.2f}/{r['de_p95']:.2f}/{r['de_max']:.2f} | "
                 f"{r['rgb_mean']:.2f}/{r['rgb_max']:.0f} | {r['fill_de']:.2f} | {bbs} | fill {'PASS' if ok_fill else 'FAIL'} (<=1.5), bbox {'PASS' if ok_bb else 'FAIL'} (<={tol:.2f}pt) |")
    return '\n'.join(L) + '\n'


def scene_main(o):
    import json
    scene = json.load(open(o.scene))
    if o.frames:
        fr = {e['id']: e['frame'] for e in json.load(open(o.frames))['elements']}
        for e in scene['elements']: e['frame'] = fr.get(e['id'], e['frame'])
    if not o.native: sys.exit('--native <probe.png> 필요')
    cw, ch, den = scene['canvas']['w'], scene['canvas']['h'], scene.get('density', 3)
    ours, native = (to_canvas(load(p), cw, ch, den) for p in (o.rendered, o.native))
    res = [compare_element(e, ours, native, den, o.pad, o.bbox_thr) for e in scene['elements']]
    text = scene_report(scene, res, o.rendered, o.native)
    print(text)
    if o.report:
        os.makedirs(os.path.dirname(os.path.abspath(o.report)), exist_ok=True)
        open(o.report, 'w').write(text)


def main():
    p = argparse.ArgumentParser()
    p.add_argument('scene'); p.add_argument('rendered')
    p.add_argument('--density', type=float, default=3)
    p.add_argument('--variant', default='regular'); p.add_argument('--mode', default='light')
    p.add_argument('--golden-dir', default=DEFAULT_GOLDEN_DIR)
    p.add_argument('--report')
    p.add_argument('--frames', help='probe frames.json: 같은 id 요소의 frame 을 측정값으로 덮어씀')
    p.add_argument('--native'); p.add_argument('--pad', type=float, default=8); p.add_argument('--bbox-thr', type=float, default=12)
    o = p.parse_args()
    if o.scene.endswith('.json'): return scene_main(o)
    gpath = os.path.join(o.golden_dir, golden_name(o.scene, o.variant, o.mode))
    g = load(gpath)
    if (g[0], g[1]) != (GW * GD, GH * GD): sys.exit(f'golden size {g[0]}x{g[1]} != {GW*GD}x{GH*GD}')
    a = resample(load(o.rendered), o.density)
    regions = glass_regions(o.scene)
    mean, mx, rim, out = region_stats(a, g, regions)
    prof = rim_profile(o.scene, a, g, regions)
    sg = sigma(o.scene, a, g)
    ok_mean = mean <= 3
    L = [f'# 골든 비교: {o.scene} ({o.variant}/{o.mode})', '',
         f'- 렌더: `{o.rendered}` (density {o.density})', f'- 골든: `{gpath}`', '',
         '| 지표 | 값 | 기준 |', '|---|---|---|',
         f'| 글래스 내부 평균 차이 | {mean:.2f}/255 | <= 3 {"PASS" if ok_mean else "FAIL"} |',
         f'| 글래스 내부 최대 차이 | {mx:.0f}/255 | 하이라이트 피크 +-8 |',
         f'| 림 밴드(내측 6pt) 평균 | {rim:.2f}/255 | 참고 |',
         f'| 글래스 외부 평균(정합) | {out:.2f}/255 | ~0 (장면 기하 일치) |']
    if sg:
        (sgg, rg, *_), (sga, ra, *_) = sg
        L.append(f'| 에지 σ (골든 / 렌더) | {sgg:.2f}pt / {sga:.2f}pt (비 {sga / sgg:.2f}) | +-10% |')
    L.append('')
    if prof:
        L += ['## 줄무늬 변위 프로파일 (좌측 림, y=중심)', '', '| 출처 | 에지로부터 d(pt) | 변위 Δ(pt) |', '|---|---|---|']
        L += [f'| {t} | {d:.1f} | {dl:+.2f} |' for t, d, dl in prof]
        L.append('')
    text = '\n'.join(L)
    print(text)
    if o.report:
        os.makedirs(os.path.dirname(os.path.abspath(o.report)), exist_ok=True)
        open(o.report, 'w').write(text + '\n')


if __name__ == '__main__':
    main()
