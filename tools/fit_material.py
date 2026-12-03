#!/usr/bin/env python3
"""iOS 26.5 UIBlurEffect 시스템 머티리얼(ultraThin/thin/regular/thick/chrome) -> GlassStyle 상수 적합. 표준 라이브러리만.

  python3 tools/fit_material.py --extract SRC   # SRC 의 mat_<style>_<light|dark>.png(3x 캡처, 장면 tools/ios-probe/scenes/material.*.json)에서 goldens/ios/materials.json 격자 샘플 생성
  python3 tools/fit_material.py                 # 적합 + 잔차 출력
  python3 tools/fit_material.py --write         # goldens/ios/materials_fit.json 저장

백드롭은 알려진 분할 패치(PatchView)라 블러 결과를 해석식(erf)으로 계산한다: 가우시안 sigma 를 색 모델과 함께 적합.
모델: out = clamp01((1-a) (S_s blur(x))^g + a v) (H §1.5, multiply=1), 좌우 에지는 클램프, 위/아래(뷰 밖)는 윈도 배경(라이트 흰/다크 검정).
샘플: 뷰 영역 격자점(13x22) 31x31px 평균. 잔차 단위는 8비트 레벨. 투명도 줄이기 폴백(opaque)은 단색 백드롭 위 모델 출력.
"""
import json, math, os, sys
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import fit_style as fs

MATS = ("ultraThin", "thin", "regular", "thick", "chrome")
OUT = os.path.join(fs.GOLD, "materials.json")
FIT = os.path.join(fs.GOLD, "materials_fit.json")
VX0, VY0, VW, VH = 0, 100, 402, 672
XS = [15 + 30 * i for i in range(13)]
YS = [VY0 + 15 + 30 * j for j in range(22)]
JI = [j for j, y in enumerate(YS) if VY0 + 60 <= y <= VY0 + VH - 60]  # 뷰 에지 처리(미지)를 피해 안쪽 60pt 이상만
II = [i for i, x in enumerate(XS) if 45 <= x <= 357]
ROWC = [[(0, 0, 0), (128, 128, 128), (255, 255, 255)], [(0, 255, 0), (0, 0, 255), (255, 255, 0)], [(0, 0, 0), (255, 255, 255)], [(255, 0, 0), (0, 255, 255), (255, 0, 255)]]

def sample(path):
    _, _, bpp, rows = fs.read_png(path)
    def m(cx, cy, r=15):
        acc = [0, 0, 0]
        for y in range(cy - r, cy + r + 1):
            for x in range(cx - r, cx + r + 1):
                for c in range(3): acc[c] += rows[y][x * bpp + c]
        return [a / (2 * r + 1) ** 2 for a in acc]
    return [[m(x * 3, y * 3) for x in XS] for y in YS]

def extract(src):
    out = {f"{m}_{ap}": sample(os.path.join(src, f"mat_{m}_{ap}.png")) for ap in fs.APPS for m in MATS}
    json.dump(out, open(OUT, "w"), separators=(",", ":"))
    print("wrote", OUT)

def cdf(x, mu, sg): return 0.5 * (1 + math.erf((x - mu) / (sg * math.sqrt(2))))

def interval_w(v, edges, sg):
    """[edges[j], edges[j+1]] 구간 가중치. 첫/끝 구간은 무한 연장."""
    cs = [0.0] + [cdf(e, v, sg) for e in edges[1:-1]] + [1.0]
    return [cs[j + 1] - cs[j] for j in range(len(edges) - 1)]

def blurred(sg, bg):
    """격자점마다 블러된 백드롭 rgb 0..1."""
    wy = [interval_w(y, [-1e9] + [VY0 + 168 * k for k in range(0, 5)] + [1e9], sg) for y in YS]
    wx2 = [interval_w(x, [-1e9, 201, 1e9], sg) for x in XS]
    wx3 = [interval_w(x, [-1e9, 134, 268, 1e9], sg) for x in XS]
    out = []
    for jy in range(len(YS)):
        row = []
        for ix in range(len(XS)):
            acc = [0.0] * 3
            for c in range(3): acc[c] += (wy[jy][0] + wy[jy][5]) * bg
            for k in range(4):
                wx = wx2[ix] if k == 2 else wx3[ix]
                for j, col in enumerate(ROWC[k]):
                    for c in range(3): acc[c] += wy[jy][k + 1] * wx[j] * col[c] / 255
            row.append(acc)
        out.append(row)
    return out

def fit(data, key, blur=None):
    obs = [[[c / 255 for c in p] for p in row] for row in data[key]]
    one = [1.0] * 3
    def err(p, ret=False):
        sg, s, g, a = p[:4]
        if blur: sg = blur
        if not (3 < sg < 80 and 0.3 < s < 3 and 0.3 < g < 2.5 and 0 <= a <= 1): return 1e9
        bl = blurred(sg, 0.0 if key.endswith("dark") else 1.0)
        d = [abs(fs.color_model(bl[j][i], s, g, a, p[4:7], one)[c] - obs[j][i][c]) * 255 for j in JI for i in II for c in range(3)]
        return (sum(d) / len(d), max(d)) if ret else sum(x * x for x in d)
    best = min((fs.nelder_mead(err, [sg0, 1.0, 1.0, a0, .5, .5, .5], [4, .2, .1, .1, .1, .1, .1], iters=600) for sg0 in (8, 22) for a0 in (.3, .7)), key=lambda r: r[1])[0]
    mean, mx = err(best, True)
    return {"blurDp": blur or best[0], "saturation": best[1], "gamma": best[2], "veilAlpha": best[3], "veilColor": [c * 255 for c in best[4:7]], "residMean": mean, "residMax": mx}

def opaque(r, bg):
    out = fs.color_model([bg] * 3, r["saturation"], r["gamma"], r["veilAlpha"], [c / 255 for c in r["veilColor"]], [1.0] * 3)
    return [round(c * 255) for c in out]

def main():
    if "--extract" in sys.argv:
        extract(sys.argv[sys.argv.index("--extract") + 1]); return
    data = json.load(open(OUT))
    free = {k: fit(data, k) for k in data}
    # blur 는 라이트/다크 공통이라 평균으로 묶고 색만 재적합. thick 은 베일 93% 라 blur 비식별(22..56 에서 잔차 동일) -> regular 값 사용
    blur = {m: (sum(free[f"{m}_{ap}"]["blurDp"] for ap in fs.APPS) / 2) for m in MATS}
    blur["thick"] = blur["regular"]
    res = {k: fit(data, k, blur[k.split("_")[0]]) for k in data}
    for k, r in res.items():
        r["opaqueWhite"], r["opaqueBlack"] = opaque(r, 1.0), opaque(r, 0.0)
        print(f"{k:16s} blur {r['blurDp']:5.2f}dp s {r['saturation']:.3f} g {r['gamma']:.3f} a {r['veilAlpha']:.3f} v {tuple(round(c) for c in r['veilColor'])} "
              f"resid {r['residMean']:.2f}/{r['residMax']:.2f} opaque(w/b) {r['opaqueWhite']}/{r['opaqueBlack']}")
    if "--write" in sys.argv:
        json.dump(res, open(FIT, "w"), indent=1); print("wrote", FIT)

if __name__ == "__main__":
    main()
