#!/usr/bin/env python3
"""iOS 26.5 Liquid Glass 지상 진실(goldens/ios 크롭)로 GlassStyle 상수를 적합한다. 표준 라이브러리만 사용.

  python3 tools/fit_style.py                 # 적합 + 잔차 출력
  python3 tools/fit_style.py --write         # goldens/ios/derived.json 갱신
  python3 tools/fit_style.py --extract SRC   # SRC(analysis/ios)에서 goldens/ios 크롭 재생성 (원본 PNG 필요)

regular/clear 색은 채널별 톤 곡선(fit_color_curves), tinted 는 아래 파라메트릭. 하이라이트는 gain 일반형(다크 풀링).
색 파라메트릭 모델은 설계 H §1.5 그대로: c1 = S_s x (Rec.709 채도) -> c2 = T_g(clamp(c1,-.25,1.25)) -> out = clamp01((1-a) m c2 + a v).
하이라이트 §1.6 (Screen, 가우시안 깊이 마스크), 그림자 §1.7 (가우시안 블러 커버리지, 오프셋, 몸체 밖만).
잔차 단위는 8비트 레벨(= /255 값 x 255). 크롭 PNG 는 8비트 RGB.
"""
import json, math, os, struct, sys, zlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
GOLD = os.path.join(ROOT, "goldens", "ios")
VARIANTS = ("regular", "clear", "tint")
APPS = ("light", "dark")
PX = 3.0  # 3x 캡처: 1pt = 3px
ADAPT_PATS = ("bw20", "bw50", "bw100", "bw150", "wb")  # 흰 바탕 위 검정 띠(폭 pt) / 검정 바탕 위 흰 띠 50pt
LEVELS_DARK = (0, 32, 64, 96, 128, 160, 192, 224, 255)  # 균일 회색 레벨(다크 regular 톤 곡선, 적응성 대조)
LEVELS_LIGHT = (0, 128, 255)
LUM = (0.213, 0.715, 0.072)

# ---------------------------------------------------------------- PNG 입출력
def read_png(path):
    data = open(path, "rb").read()
    pos, idat = 8, b""
    while pos < len(data):
        n, typ = struct.unpack(">I4s", data[pos:pos + 8])
        body = data[pos + 8:pos + 8 + n]
        if typ == b"IHDR":
            w, h, _, ctype = struct.unpack(">IIBB", body[:10])
            bpp = {6: 4, 2: 3}[ctype]
        elif typ == b"IDAT":
            idat += body
        pos += 12 + n
    raw = zlib.decompress(idat)
    stride, rows, prev, i = w * bpp, [], bytearray(w * bpp), 0
    for _ in range(h):
        f = raw[i]; line = bytearray(raw[i + 1:i + 1 + stride]); i += 1 + stride
        for x in range(stride):
            a = line[x - bpp] if x >= bpp else 0
            b = prev[x]
            c = prev[x - bpp] if x >= bpp else 0
            if f == 1: line[x] = (line[x] + a) & 255
            elif f == 2: line[x] = (line[x] + b) & 255
            elif f == 3: line[x] = (line[x] + (a + b) // 2) & 255
            elif f == 4:
                p = a + b - c; pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                line[x] = (line[x] + (a if pa <= pb and pa <= pc else b if pb <= pc else c)) & 255
        rows.append(line); prev = line
    return w, h, bpp, rows

def write_png(path, w, h, pix):  # pix: h 개의 bytes(RGB, w*3)
    def chunk(t, b):
        c = struct.pack(">I", len(b)) + t + b
        return c + struct.pack(">I", zlib.crc32(t + b) & 0xFFFFFFFF)
    raw = b"".join(b"\x00" + bytes(r) for r in pix)
    open(path, "wb").write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0))
                           + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))

# ---------------------------------------------------------------- 크롭 정의 (원본 좌표, 3x 픽셀)
# 이름 -> (원본 파일, x0, y0, x1, y1)
def crops():
    out = {}
    for ap in APPS:
        for v in ("none",) + VARIANTS:
            out[f"rgb3_{v}_{ap}"] = (f"b265_{v}_rgb3_{ap}_rect.png", 0, 1347, 1206, 1360)
            out[f"greyrow_{v}_{ap}"] = (f"b265_{v}_grey_{ap}_circle.png", 120, 1347, 300, 1360)
            out[f"greycol_{v}_{ap}"] = (f"b265_{v}_grey_{ap}_circle.png", 597, 780, 609, 1960)
            out[f"split_{v}_{ap}"] = (f"b265_{v}_split_{ap}_circle.png", 120, 1347, 1100, 1360)
            out[f"saw_{v}_{ap}"] = (f"b265_{v}_saw_{ap}_circle.png", 120, 1347, 1100, 1360)
            if v != "tint":
                shape = "rect" if ap == "light" else "circle"
                if ap == "dark" and v == "clear": pass
                else: out[f"rgbx_{v}_{ap}"] = (f"b265_{v}_rgbx_{ap}_{shape}.png", 120, 1347, 1100, 1360)
            if v in ("none", "regular"):
                for pat in ADAPT_PATS:
                    out[f"{pat}_{v}_{ap}"] = (f"b265_{v}_{pat}_{ap}_circle.png", 120, 1347, 1100, 1360)
                for lv in (LEVELS_DARK if ap == "dark" else LEVELS_LIGHT):
                    out[f"lv{lv}_{v}_{ap}"] = (f"b265_{v}_lv{lv}_{ap}_circle.png", 597, 1347, 609, 1360)
            if v in ("none", "regular", "clear"):
                out[f"bar_{v}_{ap}"] = (f"s265_{v}_{ap}.png", 606, 2170, 618, 2580)
    return out

def extract(src):
    os.makedirs(GOLD, exist_ok=True)
    cache = {}
    for name, (f, x0, y0, x1, y1) in crops().items():
        if not os.path.exists(os.path.join(src, f)):
            print("skip (no source)", name); continue
        if f not in cache:
            cache = {f: read_png(os.path.join(src, f))}
        w, h, bpp, rows = cache[f]
        pix = [b"".join(bytes(r[x * bpp:x * bpp + 3]) for x in range(x0, x1)) for r in rows[y0:y1]]
        write_png(os.path.join(GOLD, name + ".png"), x1 - x0, y1 - y0, pix)
        print("crop", name)

_img = {}
def img(name):
    if name not in _img:
        _img[name] = read_png(os.path.join(GOLD, name + ".png"))
    return _img[name]

def px(name, x, y):  # 크롭 로컬 좌표
    _, _, bpp, rows = img(name)
    return tuple(rows[y][x * bpp + c] for c in range(3))

def mean_rgb(name, xs, ys):
    acc, n = [0, 0, 0], 0
    for y in ys:
        for x in xs:
            p = px(name, x, y)
            for c in range(3): acc[c] += p[c]
            n += 1
    return tuple(a / n for a in acc)

# ---------------------------------------------------------------- 수치 도구
def nelder_mead(f, x0, step, iters=1500):
    n = len(x0)
    pts = [list(x0)] + [[x0[j] + (step[j] if j == i else 0) for j in range(n)] for i in range(n)]
    vals = [f(p) for p in pts]
    for _ in range(iters):
        order = sorted(range(n + 1), key=lambda i: vals[i]); pts = [pts[i] for i in order]; vals = [vals[i] for i in order]
        c = [sum(p[j] for p in pts[:-1]) / n for j in range(n)]
        def at(t): return [c[j] + t * (pts[-1][j] - c[j]) for j in range(n)]
        xr = at(-1); fr = f(xr)
        if fr < vals[0]:
            xe = at(-2); fe = f(xe)
            pts[-1], vals[-1] = (xe, fe) if fe < fr else (xr, fr)
        elif fr < vals[-2]:
            pts[-1], vals[-1] = xr, fr
        else:
            xc = at(0.5 if fr >= vals[-1] else -0.5); fc = f(xc)
            if fc < min(fr, vals[-1]): pts[-1], vals[-1] = xc, fc
            else:
                for i in range(1, n + 1):
                    pts[i] = [pts[0][j] + 0.5 * (pts[i][j] - pts[0][j]) for j in range(n)]; vals[i] = f(pts[i])
        if abs(vals[-1] - vals[0]) < 1e-14: break
    i = min(range(n + 1), key=lambda k: vals[k])
    return pts[i], vals[i]

def solve(a, b):  # 가우스 소거, 작은 정규방정식용
    n = len(b); m = [row[:] + [b[i]] for i, row in enumerate(a)]
    for i in range(n):
        p = max(range(i, n), key=lambda r: abs(m[r][i])); m[i], m[p] = m[p], m[i]
        if abs(m[i][i]) < 1e-12: m[i][i] = 1e-12
        for r in range(n):
            if r != i:
                k = m[r][i] / m[i][i]
                for c in range(i, n + 1): m[r][c] -= k * m[i][c]
    return [m[i][n] / m[i][i] for i in range(n)]

def clamp(x, lo, hi): return lo if x < lo else hi if x > hi else x
def erf(x): return math.erf(x)
def phi(x): return 0.5 * (1 + math.erf(x / math.sqrt(2)))

# ---------------------------------------------------------------- 색 모델 (H §1.5)
def tone(y, g):
    y = clamp(y, -0.25, 1.25)
    return math.copysign(abs(y) ** g, y)

def c2_of(x, s, g):
    l = LUM[0] * x[0] + LUM[1] * x[1] + LUM[2] * x[2]
    return [tone(l + s * (x[i] - l), g) for i in range(3)]

def color_model(x, s, g, a, v, m):
    c2 = c2_of(x, s, g)
    return [clamp((1 - a) * m[i] * c2[i] + a * v[i], 0, 1) for i in range(3)]

def color_patches(v, ap):
    """(백드롭 rgb 0..1, 출력 rgb 0..1) 쌍. 백드롭은 같은 장면의 none 캡처에서 직접 읽는다."""
    pts = []
    def add(nm_none, nm_v, xs, ys):
        b = mean_rgb(nm_none, xs, ys); o = mean_rgb(nm_v, xs, ys)
        pts.append(([c / 255 for c in b], [c / 255 for c in o]))
    rows = range(0, 13)
    for cx in (300, 500, 705, 903):  # green, blue, yellow, black (rgb3, 직사각형 내부)
        add(f"rgb3_none_{ap}", f"rgb3_{v}_{ap}", range(cx - 6, cx + 7, 3), rows)
    add(f"greycol_none_{ap}", f"greycol_{v}_{ap}", range(0, 12), range(1353 - 780 - 4, 1353 - 780 + 5))  # grey 128
    add(f"split_none_{ap}", f"split_{v}_{ap}", range(353 - 120 - 6, 353 - 120 + 7, 3), rows)  # black(분할 왼쪽)
    add(f"split_none_{ap}", f"split_{v}_{ap}", range(853 - 120 - 6, 853 - 120 + 7, 3), rows)  # white(분할 오른쪽)
    return pts

def resid(pred, pts):
    d = [abs(pred(b)[i] - o[i]) * 255 for b, o in pts for i in range(3)]
    return sum(d) / len(d), max(d)

def fit_color(v, ap, s_fixed=None):
    pts = color_patches(v, ap)
    if v == "regular" and ap == "dark":
        pts = [p for i, p in enumerate(pts) if i != 3]  # rgb3 black: 밝은 이웃 때문에 베일이 올라간 적응 아웃라이어(57 vs 분할 32). 단일 gamma 모델 한정(곡선 모델은 전 패치 포함)
    white, one = [1.0] * 3, [1.0] * 3
    def err(pred): return sum((pred(b)[i] - o[i]) ** 2 for b, o in pts for i in range(3))
    if v == "regular":
        def f(p):
            s, g, a = p[:3]
            if s_fixed is not None: s = s_fixed
            if not (0.3 < s < 3 and 0.3 < g < 2.5 and 0 <= a <= 1): return 9
            return err(lambda x: color_model(x, s, g, a, p[3:6], one))
        best = min((nelder_mead(f, [s0, 0.8, a0, .9, .9, .9], [.2, .1, .1, .1, .1, .1]) for s0 in (1.0, 1.6) for a0 in (.5, .8)), key=lambda r: r[1])[0]
        s, g, a = best[:3]; vv = best[3:6]; mm = one
        if s_fixed is not None: s = s_fixed
        pred = lambda x: color_model(x, s, g, a, vv, mm)
    elif v == "clear":
        def f(p):
            s, g, a = p
            if s_fixed is not None: s = s_fixed
            if not (0.3 < s < 3 and 0.3 < g < 2.5 and 0 <= a <= 1): return 9
            return err(lambda x: color_model(x, s, g, a, white, one))
        s, g, a = min((nelder_mead(f, [s0, .8, .1], [.2, .1, .05]) for s0 in (1.0, 1.4)), key=lambda r: r[1])[0]
        if s_fixed is not None: s = s_fixed
        vv, mm = white, one
        pred = lambda x: color_model(x, s, g, a, vv, mm)
    else:  # tint: m = v = c
        def f(p):  # 틴트 출력은 백드롭 휘도에만 의존(청색 백드롭 == 검정) -> s 하한 0
            s, g, a = p[:3]
            if s_fixed is not None: s = s_fixed
            if not (0 <= s < 3 and 0.3 < g < 2.5 and 0 <= a <= 0.995 and all(0 <= c <= 1 for c in p[3:6])): return 9  # a<=.995: 다크는 a~1 에서 g 가 무의미해져 경계로 달아남
            return err(lambda x: color_model(x, s, g, a, p[3:6], p[3:6]))
        best = min((nelder_mead(f, [s0, 1.0, a0, .01, .5, .95], [.2, .1, .05, .05, .1, .1]) for s0 in (.2, 1.0) for a0 in (.7, .95)), key=lambda r: r[1])[0]
        s, g, a = best[:3]; vv = mm = best[3:6]
        if s_fixed is not None: s = s_fixed
        pred = lambda x: color_model(x, s, g, a, vv, mm)
    mean, mx = resid(pred, pts)
    return {"saturation": s, "gamma": g, "veilAlpha": a, "veilColor": [c * 255 for c in vv],
            "multiplyColor": [c * 255 for c in mm], "residMean": mean, "residMax": mx, "n": len(pts)}

def fit_affine(v, ap):
    """다크 보조: 3x4 아핀 out = V [c2,1] 을 (s,g) 격자 + 최소제곱으로 적합 (H §1.5 말미)."""
    pts = color_patches(v, ap)
    best = None
    for si in range(6, 31):
        s = si / 10
        for gi in range(40, 131, 5):
            g = gi / 100
            c2s = [c2_of(b, s, g) + [1.0] for b, _ in pts]
            tot, rows = 0, []
            for ch in range(3):
                ata = [[sum(r[i] * r[j] for r in c2s) + (1e-6 if i == j else 0) for j in range(4)] for i in range(4)]
                atb = [sum(c2s[k][i] * pts[k][1][ch] for k in range(len(pts))) for i in range(4)]
                w = solve(ata, atb); rows.append(w)
                tot += sum((sum(w[i] * c2s[k][i] for i in range(4)) - pts[k][1][ch]) ** 2 for k in range(len(pts)))
            if best is None or tot < best[0]: best = (tot, s, g, rows)
    _, s, g, rows = best
    pred = lambda x: [clamp(sum(rows[ch][i] * (c2_of(x, s, g) + [1.0])[i] for i in range(4)), 0, 1) for ch in range(3)]
    mean, mx = resid(pred, pts)
    return {"saturation": s, "gamma": g, "V": rows, "residMean": mean, "residMax": mx}


# ---------------------------------------------------------------- 채널별 톤 곡선 (M3 재적합)
KN = 25  # 곡선 매듭 수: c1 = (k-4)/16 = -0.25..1.25(커널 LUT 인덱스 범위), 값은 최종 출력(0..1, 베일·곱셈색 포함)
LO, HI = -0.25, 1.25

def mean_col(name, i, rows=range(13)):
    return [sum(px(name, i, y)[c] for y in rows) / len(rows) for c in range(3)]

def gblur(a, sigma):
    k = int(3 * sigma) + 1
    ker = [math.exp(-i * i / (2 * sigma * sigma)) for i in range(-k, k + 1)]; z = sum(ker); n = len(a)
    return [sum(ker[j] * a[min(max(i + j - k, 0), n - 1)] for j in range(2 * k + 1)) / z for i in range(n)]

def ramp_samples(kind, v, ap):
    """램프 크롭(saw: 회색 톱니, rgbx: R 램프+G 톱니+B 0.5)의 글래스 안쪽 (c = 가로로 블러한 백드롭 rgb 0..1, 출력 rgb 0..1).
    출력이 블러된 백드롭의 함수이므로 none 크롭의 행을 블러 σ 로 가우시안 블러해 쓴다(톱니 리셋 주변 오염 제거)."""
    nn, nv = f"{kind}_none_{ap}", f"{kind}_{v}_{ap}"
    if not os.path.exists(os.path.join(GOLD, nv + ".png")): return None
    w = img(nn)[0]
    sg = (fit_blur(v, ap)["blurDp"] if v != "none" else 0) * PX
    cols = [[mean_col(nn, i)[c] / 255 for i in range(w)] for c in range(3)]
    cols = [gblur(c, sg) for c in cols]
    res = []
    for i in range(100, 860, 2 if kind == "rgbx" else 1):
        res.append(([cols[c][i] for c in range(3)], [o / 255 for o in mean_col(nv, i)]))
    return res

def saw_samples(v, ap): return [(b[1], o) for b, o in ramp_samples("saw", v, ap)]
def rgbx_samples(v, ap): return ramp_samples("rgbx", v, ap)

def fit_curve(samples, lam=1e-2):
    """(c1, y) 표본에 단조 증가 구간선형 곡선(KN 매듭, c1 = -0.25..1.25)을 적합: 모자 기저 최소제곱 + 2차 차분 정칙화 + PAV.
    표본 없는 구간은 정칙화로 선형 외삽된다."""
    n = KN
    ata = [[0.0] * n for _ in range(n)]; atb = [0.0] * n
    for x, y in samples:
        t = (clamp(x, LO, HI) - LO) / (HI - LO) * (n - 1); k = min(int(t), n - 2); f = t - k
        w = {k: 1 - f, k + 1: f}
        for i, wi in w.items():
            atb[i] += wi * y
            for j, wj in w.items(): ata[i][j] += wi * wj
    for i in range(1, n - 1):
        for a, c in ((i - 1, 1), (i, -2), (i + 1, 1)):
            for b, d in ((i - 1, 1), (i, -2), (i + 1, 1)): ata[a][b] += lam * len(samples) * c * d
    ys = solve(ata, atb)
    out = []
    for y in ys:  # PAV(단조 비감소)
        out.append([y, 1])
        while len(out) > 1 and out[-2][0] > out[-1][0]:
            y2, w2 = out.pop(); y1, w1 = out.pop(); out.append([(y1 * w1 + y2 * w2) / (w1 + w2), w1 + w2])
    return [clamp(y, 0, 1) for y, w in out for _ in range(w)]

def curve_eval(knots, c):
    t = (clamp(c, LO, HI) - LO) / (HI - LO) * (KN - 1); k = min(int(t), KN - 2)
    return knots[k] + (knots[k + 1] - knots[k]) * (t - k)

def sat_apply(x, s):
    l = LUM[0] * x[0] + LUM[1] * x[1] + LUM[2] * x[2]
    return [l + s * (x[i] - l) for i in range(3)]

def curve_model(x, s, cur):
    c1 = sat_apply(x, s)
    return [curve_eval(cur[i], c1[i]) for i in range(3)]

PATCH_W = 60  # 패치 표본 중복 가중(램프 수백 점 대비). 범위 밖 c1(채도 클립) 구간을 패치가 지지한다
RGBX_STRIDE = 16  # rgbx 표본 솎기(1/16). 곡선 모델 R/B 가 rgbx 와 회색 램프에서 상충해(회색 c1=0.75 에서 R 출력이 +15) 가중이 크면 회색 장면(v/h/main)이 깨진다

def curves_for(saw, rx, pts, s):
    cur = []
    for c in range(3):
        sm = [(g, o[c]) for g, o in saw] + ([(sat_apply(b, s)[c], o[c]) for b, o in rx[::RGBX_STRIDE]] if rx else []) \
            + [(sat_apply(b, s)[c], o[c]) for b, o in pts for _ in range(PATCH_W)]
        cur.append(fit_curve(sm))
    return cur

def fit_color_curves(v, ap, s_fixed=None):
    """채널별 톤 곡선(회색 톱니 + rgbx 채도 표본 + V1 패치)과 채도 s 적합 후 V1 패치 잔차를 계산한다.
    s 는 0..3(0.1 간격) 격자에서 패치 `평균 + 0.3*최대` 최소(클립 구간 외삽이 s 와 얽혀 최소제곱만으로는 불안정)."""
    saw = saw_samples(v, ap)
    rx = rgbx_samples(v, ap)
    pts = color_patches(v, ap)
    def run(s):
        cur = curves_for(saw, rx, pts, s)
        mean, mx = resid(lambda x: curve_model(x, s, cur), pts)
        return mean, mx, cur
    if s_fixed is not None: s = s_fixed
    else: s = min((si / 10 for si in range(0, 31)), key=lambda s: (lambda r: r[0] + 0.3 * r[1])(run(s)))
    mean, mx, cur = run(s)
    per = [max(abs(curve_model(b, s, cur)[i] - o[i]) * 255 for i in range(3)) for b, o in pts]
    srms = math.sqrt(sum((curve_eval(cur[c], g) - o[c]) ** 2 * 255 * 255 for g, o in saw for c in range(3)) / (3 * len(saw)))
    return {"saturation": s, "knots": [[round(k * 255, 1) for k in cur[c]] for c in range(3)],
            "residMean": mean, "residMax": mx, "patchMax": per, "n": len(pts), "sawRms": srms}

# ---------------------------------------------------------------- 블러 σ (분할 에지 erf 적합)
def fit_blur(v, ap):
    nm = f"split_{v}_{ap}"
    if not os.path.exists(os.path.join(GOLD, nm + ".png")): return None
    xs = range(603 - 120 - 60, 603 - 120 + 60)
    ys = [sum(px(nm, x, y)[1] for y in range(13)) / 13 for x in xs]
    def f(p):
        lo, hi, sg, x0 = p
        if sg < 1: return 1e9
        return sum((lo + (hi - lo) * 0.5 * (1 + erf((x - (603 - 120 + x0)) / (sg * math.sqrt(2)))) - y) ** 2 for x, y in zip(xs, ys))
    p, e = min((nelder_mead(f, [ys[0], ys[-1], s0, 0.0], [5, 5, 3, 2]) for s0 in (6, 18, 40)), key=lambda r: r[1])
    return {"blurDp": p[2] / PX, "rmsLevels": math.sqrt(e / len(xs)), "amplitude": abs(p[1] - p[0])}

# ---------------------------------------------------------------- 하이라이트 (H §1.6, Screen)
COV = 0.0  # 원판 수평 지름 행(y=1353)의 에지는 픽셀 경계 정렬(바깥 x=152 는 그림자만, 안쪽 x=153 부터 몸체)
def rim_samples(v, ap):
    """(dst, out, k) 목록. dst=해당 백드롭 위 몸체 내부값, out=림 관측값 (0..1 휘도=G 채널)."""
    res = []
    for nm, edge_x, sign in ((f"greyrow_{v}_{ap}", 153, +1), (f"split_{v}_{ap}", 153, +1), (f"split_{v}_{ap}", 1052, -1)):
        if not os.path.exists(os.path.join(GOLD, nm + ".png")): continue
        lx = edge_x - 120
        dst = sum(px(nm, lx + sign * 12, y)[1] for y in range(13)) / 13 / 255
        for k in range(0, 6):
            o = sum(px(nm, lx + sign * k, y)[1] for y in range(13)) / 13 / 255
            res.append((dst, o, k))
    return res

def hl_pred(dst, k, h0, sg, gain):
    """림 하이라이트: out = min(1, dst + h(d) * (1 + gain*dst)). gain=-1 이면 Screen(흰색) 과 동일, gain>0 이면 백드롭에 비례."""
    d = (k + 0.5 + COV) / PX
    h = h0 * math.exp(-d * d / (2 * sg * sg))
    return min(1.0, dst + h * (1 + gain * dst))

def hl_stats(s, p):
    d = [abs(hl_pred(dd, k, *p) - o) * 255 for dd, o, k in s]
    peak = [e for e, (_, _, k) in zip(d, s) if k == 0]
    return {"h0": p[0], "sigmaDp": p[1], "gain": p[2], "residMean": sum(d) / len(d), "residMax": max(d), "peakResidMax": max(peak), "n": len(d)}

def fit_highlight(v, ap, pooled=None):
    """라이트: Screen(gain=-1) 고정, (h0, sigma) 적합. 다크: pooled=[(v, ap)...] 표본을 합쳐 (h0, sigma, gain) 공유 적합."""
    if pooled:
        s = [t for pv, pap in pooled for t in rim_samples(pv, pap)]
        def f(p):
            if not (0 < p[0] <= 1 and 0.05 < p[1] < 3 and -1.5 < p[2] < 12): return 9
            return sum((hl_pred(d, k, *p) - o) ** 2 for d, o, k in s)
        p, _ = min((nelder_mead(f, [h0, s0, g0], [.05, .1, .5]) for h0 in (.1, .3) for s0 in (.4, .8) for g0 in (1.0, 4.0)), key=lambda r: r[1])
        return hl_stats(rim_samples(v, ap), p)
    s = rim_samples(v, ap)
    def f(p):
        if not (0 < p[0] <= 1 and 0.05 < p[1] < 3): return 9
        return sum((hl_pred(d, k, p[0], p[1], -1.0) - o) ** 2 for d, o, k in s)
    p, _ = min((nelder_mead(f, [h0, s0], [.1, .1]) for h0 in (.5, .9) for s0 in (.4, .8)), key=lambda r: r[1])
    return hl_stats(s, [p[0], p[1], -1.0])

# ---------------------------------------------------------------- 그림자 (H §1.7)
def disc_cov(t_px, sigma_px, radius_px):
    """원판 중심에서 축 방향 거리 t(px) 지점의 가우시안 블러 커버리지(2D, x 방향 수치적분)."""
    tot = norm = 0.0
    x = -4 * sigma_px
    while x <= 4 * sigma_px:
        gx = math.exp(-x * x / (2 * sigma_px ** 2))
        hh = math.sqrt(max(radius_px ** 2 - (x) ** 2, 0)) if abs(x) < radius_px else 0
        tot += gx * (phi((t_px + hh) / sigma_px) - phi((t_px - hh) / sigma_px)); norm += gx
        x += max(sigma_px / 8, 1)
    return tot / norm

def slab_cov(y_px, sigma_px, half_px):  # 두께 2*half 인 무한 띠
    return phi((y_px + half_px) / sigma_px) - phi((y_px - half_px) / sigma_px)

def shadow_samples(v, ap):
    """(백드롭 휘도 0..1, 관측 0..1, 종류, 몸체 밖 거리 px, 방향) 목록.
    원판: R=450px, 중심 (603,1353). 바: 높이 192px, 위 2280/아래 2472, 폭 충분히 큼."""
    res = []
    nm = f"greycol_{v}_{ap}"
    if os.path.exists(os.path.join(GOLD, nm + ".png")):
        none = f"greycol_none_{ap}"
        for dy in range(6, 100, 3):  # 아래
            yy = 1803 + dy - 780; o = sum(px(nm, x, yy)[1] for x in range(12)) / 12
            res.append((128 / 255, o / 255, "disc", 450 + dy, "down"))
        for dy in range(6, 100, 3):  # 위
            yy = 903 - dy - 780
            o = sum(px(nm, x, yy)[1] for x in range(12)) / 12
            res.append((128 / 255, o / 255, "disc", 450 + dy, "up"))
    nm = f"greyrow_{v}_{ap}"
    if os.path.exists(os.path.join(GOLD, nm + ".png")):
        for dx in range(4, 34, 3):  # 왼쪽
            xx = 153 - dx - 120; o = sum(px(nm, xx, y)[1] for y in range(13)) / 13
            res.append((128 / 255, o / 255, "disc", 450 + dx, "side"))
    nm = f"bar_{v}_{ap}"
    if os.path.exists(os.path.join(GOLD, nm + ".png")):
        for dy in range(6, 100, 3):
            for sgn, edge in ((+1, 2472), (-1, 2280)):
                yy = edge + sgn * dy - 2170
                o = sum(px(nm, x, yy)[1] for x in range(12)) / 12
                bg = sum(px(f"bar_none_{ap}", x, yy)[1] for x in range(12)) / 12
                res.append((bg / 255, o / 255, "bar", 96 + dy, "down" if sgn > 0 else "up"))
    return res

def fit_shadow(v, ap):
    s = shadow_samples(v, ap)
    if not s: return None
    def pred_unit(kind, t, dirn, sg_pt, off_pt):
        sg = sg_pt * PX; off = off_pt * PX
        if dirn == "down": t_eff = t - off
        elif dirn == "up": t_eff = t + off
        else: t_eff = t
        return disc_cov(t_eff, sg, 450) if kind == "disc" else slab_cov(t_eff, sg, 96)
    best = None
    for sg_pt in range(6, 25):
        for off_pt in range(0, 11):
            u = [pred_unit(k, t, d, sg_pt, off_pt) for _, _, k, t, d in s]
            num = sum((bg * c) * (bg - o) for (bg, o, *_), c in zip(s, u))
            den = sum((bg * c) ** 2 for (bg, o, *_), c in zip(s, u))
            a = clamp(num / den if den > 0 else 0, 0, 1)
            e = sum((bg * (1 - a * c) - o) ** 2 for (bg, o, *_), c in zip(s, u))
            if best is None or e < best[0]: best = (e, sg_pt, off_pt, a)
    _, sg, off, a = best
    d = [abs(bg * (1 - a * pred_unit(k, t, dd, sg, off)) - o) * 255 for bg, o, k, t, dd in s]
    return {"sigmaDp": sg, "offYDp": off, "alpha": a, "residMean": sum(d) / len(d), "residMax": max(d), "n": len(d)}

# ---------------------------------------------------------------- 다크 regular 배경 적응성 (M3 조사)
def adapt_report():
    """균일 회색 레벨, 흰 바탕 검정 띠(bw<폭pt>), 검정 바탕 흰 띠(wb)의 글래스 안쪽 평탄부 출력(G 채널, 8비트 레벨)."""
    rep = {}
    for ap in APPS:
        lv = LEVELS_DARK if ap == "dark" else LEVELS_LIGHT
        r = {"uniform": {str(l): round(mean_rgb(f"lv{l}_regular_{ap}", range(12), range(13))[1], 1) for l in lv}}
        if ap == "dark" or os.path.exists(os.path.join(GOLD, f"bw20_regular_{ap}.png")):
            for pat in ADAPT_PATS:
                if not os.path.exists(os.path.join(GOLD, f"{pat}_regular_{ap}.png")): continue
                wpt = 50 if pat == "wb" else int(pat[2:])
                c = 93 + int(1.5 * wpt)
                r[pat] = {"strip": round(mean_rgb(f"{pat}_regular_{ap}", range(c - 6, c + 7), range(13))[1], 1),
                          "surround": round(mean_rgb(f"{pat}_regular_{ap}", range(870, 890), range(13))[1], 1)}
        rep[ap] = r
    return rep

# ---------------------------------------------------------------- 실행
def main():
    if "--extract" in sys.argv:
        extract(sys.argv[sys.argv.index("--extract") + 1]); return
    out = {"unit": "residuals are 8-bit levels (value/255*255); sigma/offset in dp (1dp = 3px capture)", "light": {}, "dark": {}}
    pool = [(v, "dark") for v in VARIANTS]
    for ap in APPS:
        for v in VARIANTS:
            name = "tinted" if v == "tint" else v
            cu = fit_color_curves(v, ap)
            free = fit_color(v, ap)  # M3 1차(단일 gamma, 채널 공유) 적합: "이전" 잔차
            c = fit_color(v, ap, s_fixed=0 if v == "tint" else cu["saturation"])  # 틴트는 s=0 고정(아래 검증표: 라이트 s 가 클수록 악화, 다크는 a~1 이라 둔감)
            c = dict(c, free={k: free[k] for k in ("saturation", "gamma", "residMean", "residMax")}, curve=cu)
            b = fit_blur(v, ap)
            e = {"color": c, "blur": b, "highlight": fit_highlight(v, ap, pooled=pool if ap == "dark" else None), "shadow": fit_shadow(v, ap)}
            if ap == "dark" and v != "clear": e["affine"] = fit_affine(v, ap)
            out[ap][name] = e
            h, sh = e["highlight"], e["shadow"]
            print(f"[{ap:5s} {name:7s}] 이전(단일 gamma) s={free['saturation']:.2f} g={free['gamma']:.2f} 잔차 평균 {free['residMean']:.2f} 최대 {free['residMax']:.2f}")
            print(f"{'':15s} 채널별 곡선 s={cu['saturation']:.2f} 잔차 평균 {cu['residMean']:.2f} 최대 {cu['residMax']:.2f} 패치별 최대 {[round(x, 1) for x in cu['patchMax']]} (램프 rms {cu['sawRms']:.2f})")
            print(f"{'':15s} 파라메트릭(곡선 s 고정) g={c['gamma']:.3f} a={c['veilAlpha']:.3f} v=({c['veilColor'][0]:.0f},{c['veilColor'][1]:.0f},{c['veilColor'][2]:.0f}) m=({c['multiplyColor'][0]:.0f},{c['multiplyColor'][1]:.0f},{c['multiplyColor'][2]:.0f}) 잔차 평균 {c['residMean']:.2f} 최대 {c['residMax']:.2f}")
            print(f"{'':15s} blur {b['blurDp']:.2f}dp (rms {b['rmsLevels']:.2f}, 진폭 {b['amplitude']:.1f})" if b else f"{'':15s} blur n/a", end="")
            print(f" | highlight h0={h['h0']:.3f} sigma={h['sigmaDp']:.3f}dp gain={h['gain']:.2f} resid mean {h['residMean']:.2f} max {h['residMax']:.2f} peak(k=0) max {h['peakResidMax']:.2f}", end="")
            print(f" | shadow sigma={sh['sigmaDp']}dp offY={sh['offYDp']}dp a={sh['alpha']:.3f} resid mean {sh['residMean']:.2f} max {sh['residMax']:.2f}" if sh else " | shadow n/a")
            if "affine" in e:
                af = e["affine"]
                print(f"{'':15s} affine3x4 s={af['saturation']:.2f} g={af['gamma']:.2f} resid mean {af['residMean']:.2f} max {af['residMax']:.2f}")
    for ap in APPS:
        print(f"[{ap}] 틴트 채도 검증 (s 고정, 나머지 재적합): " + ", ".join(
            f"s={sf} 평균 {r['residMean']:.2f}/최대 {r['residMax']:.2f}" for sf in (0, 0.25, 0.5, 1.0) for r in [fit_color("tint", ap, s_fixed=sf)]))
    adapt = adapt_report()
    print("적응성 조사:", json.dumps(adapt))
    targets = {}
    assumed = ["innerShadow (no observation)"]
    for ap in APPS:
        targets[ap] = {}
        for name, e in out[ap].items():
            c, h, sh = e["color"], e["highlight"], e["shadow"]
            b = e["blur"] if e["blur"] and e["blur"]["amplitude"] >= 20 else out["light"][name]["blur"]
            if b is not e["blur"]: assumed.append(f"{ap}.{name}.blur (split edge amplitude {e['blur']['amplitude']:.1f} levels, erf fit unreliable; light value reused)")
            targets[ap][name] = {
                "blurDp": round(b["blurDp"], 1), "saturation": round(c["saturation"], 2), "gamma": round(c["gamma"], 2),
                "veilAlpha": round(c["veilAlpha"], 3), "veilColor": [round(x) for x in c["veilColor"]],
                "multiplyColor": [round(x) for x in c["multiplyColor"]],
                "tone": None if name == "tinted" else c["curve"]["knots"],
                "patches": [[round(x * 255) for x in b + o] for b, o in color_patches(VARIANTS[("regular", "clear", "tinted").index(name)], ap)],
                "residMean": round(c["residMean"] if name == "tinted" else c["curve"]["residMean"], 2),
                "residMax": round(c["residMax"] if name == "tinted" else c["curve"]["residMax"], 2),
                "highlight": {"h0": round(h["h0"], 3), "sigmaDp": round(h["sigmaDp"], 2), "gain": round(h["gain"], 2)},
                "shadow": None if sh is None or sh["alpha"] < 0.005 else {"sigmaDp": sh["sigmaDp"], "offsetYDp": sh["offYDp"], "alpha": round(sh["alpha"], 3)},
            }
    if "--write" in sys.argv:
        json.dump({"unit": out["unit"], "targets": targets, "fit": out, "adaptive": adapt, "assumed": assumed}, open(os.path.join(GOLD, "derived.json"), "w"), indent=2)
        print("wrote", os.path.join(GOLD, "derived.json"))
        kt = os.path.join(ROOT, "glass", "engine", "src", "commonTest", "kotlin", "io", "tedd", "cmp", "hig", "glass", "DerivedTargets.kt")
        def rgb(l): return "intArrayOf(%d, %d, %d)" % tuple(l)
        def tone(t): return "null" if t is None else "arrayOf(" + ", ".join("floatArrayOf(" + ", ".join(f"{x}f" for x in ch) + ")" for ch in t) + ")"
        lines = ["package io.tedd.cmp.hig.glass", "", "// tools/fit_style.py --write 가 생성: goldens/ios/derived.json 의 targets 와 동일", "internal class DerivedTarget(",
                 "    val blurDp: Float, val saturation: Float, val gamma: Float, val veilAlpha: Float,", "    val veil: IntArray, val multiply: IntArray,",
                 "    val h0: Float, val hSigmaDp: Float, val hGain: Float, val shadow: FloatArray?, val tone: Array<FloatArray>?,", "    val patches: Array<IntArray>, val residMean: Float, val residMax: Float,", ")", "", "internal val DerivedTargets: Map<String, DerivedTarget> = mapOf("]
        for ap in APPS:
            for name, d in targets[ap].items():
                s = d["shadow"]; sh = "null" if s is None else "floatArrayOf(%sf, %sf, %sf)" % (s["sigmaDp"], s["offsetYDp"], s["alpha"])
                lines.append('    "%s.%s" to DerivedTarget(%sf, %sf, %sf, %sf, %s, %s, %sf, %sf, %sf, %s, %s, %s, %sf, %sf),' % (ap, name, d["blurDp"], d["saturation"], d["gamma"], d["veilAlpha"],
                             rgb(d["veilColor"]), rgb(d["multiplyColor"]), d["highlight"]["h0"], d["highlight"]["sigmaDp"], d["highlight"]["gain"], sh, tone(d["tone"]),
                             "arrayOf(" + ", ".join("intArrayOf(" + ", ".join(map(str, pt)) + ")" for pt in d["patches"]) + ")", d["residMean"], d["residMax"]))
        lines += [")", ""]
        open(kt, "w").write("\n".join(lines))
        print("wrote", kt)
        tk = os.path.join(ROOT, "glass", "engine", "src", "commonMain", "kotlin", "io", "tedd", "cmp", "hig", "glass", "ToneKnots.kt")
        names = {"light.regular": "LightRegular", "light.clear": "LightClear", "dark.regular": "DarkRegular", "dark.clear": "DarkClear"}
        tl = ["package io.tedd.cmp.hig.glass", "", "// tools/fit_style.py --write 가 생성: goldens/ios/derived.json 의 targets.*.tone (출력 레벨 0..255, c1 = -0.25 + k/16)",
              "internal object ToneKnots {"]
        for key, nm in names.items():
            ap, vn = key.split(".")
            t = targets[ap][vn]["tone"]
            tl.append(f"    val {nm} = ToneCurves.fromLevels(")
            for ch in t: tl.append("        floatArrayOf(" + ", ".join(f"{x}f" for x in ch) + "),")
            tl.append("    )")
        tl += ["}", ""]
        open(tk, "w").write("\n".join(tl))
        print("wrote", tk)

if __name__ == "__main__":
    main()
