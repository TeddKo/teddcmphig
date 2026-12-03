#!/usr/bin/env python3
"""iOS 26.5 패널 머티리얼(UIMenu / 알림 / 확인 대화상자 / 팝오버) 단색 백드롭 실측으로 패널 톤 곡선을 적합한다. 표준 라이브러리만 사용.

  python3 tools/fit_panel.py                     # 적합 + 전/후 ΔE00 표
  python3 tools/fit_panel.py --write             # goldens/ios/panel_fit.json, glass/engine/.../PanelKnots.kt 갱신
  python3 tools/fit_panel.py --extract SHOTS     # SHOTS/<종류>.<배경>.<light|dark>.png 에서 goldens/ios/panel_uniform.json 재생성

실측 장면: tools/ios-probe 의 menu / swiftui-alert / swiftui-confirmation / swiftui-popover(w4 브랜치의 프로브 컴포넌트) 를 단색 배경 7종
(k #000, d1 #1C1C1E, g #808080, gb #F2F2F7, w #FFF, b #00F, gr #0F0) x {light, dark} 위에 띄워 패널 평탄부 RGB 를 읽었다.
엔진 색 모델은 fit_style.py 와 같다: c1 = S_s x(Rec.709 채도), 출력 = 채널별 단조 구간선형 곡선(25 매듭). 단색 백드롭이라 블러·굴절 무관.
"""
import importlib.util, json, math, os, re, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
GOLD = os.path.join(ROOT, "goldens", "ios")
KT = os.path.join(ROOT, "glass", "engine", "src", "commonMain", "kotlin", "io", "tedd", "cmp", "hig", "glass")

def load(name, path):
    spec = importlib.util.spec_from_file_location(name, path); m = importlib.util.module_from_spec(spec); spec.loader.exec_module(m); return m
fs = load("fit_style", os.path.join(ROOT, "tools", "fit_style.py"))
gc = load("golden_compare", os.path.join(ROOT, "tools", "golden_compare.py"))

BG = {"k": (0, 0, 0), "d1": (28, 28, 30), "g": (128, 128, 128), "gb": (242, 242, 247), "w": (255, 255, 255), "b": (0, 0, 255), "gr": (0, 255, 0)}
POINTS = {"menu": (245, 240), "alert": (50, 450), "conf": (90, 450), "pop": (80, 500)}  # 패널 평탄부 샘플 위치(pt, 3x 캡처)
SCRIM = {"light": 0.2, "dark": 0.5}  # 알림: 글래스가 스크림 포함 백드롭을 읽는다. 알림 회색 128/255 출력을 균일 회색 램프(lv)로 역산: 라이트 lv~102(20%), 다크 lv~66(~50%)
PRIOR_W = 15  # 균일 회색 램프 표본 중복 가중(단색 패치는 fit_style.PATCH_W)

def extract(shots):
    out = {}
    for k, (px_, py_) in POINTS.items():
        for ap in ("light", "dark"):
            for bg in BG:
                n = f"{k}.{bg}.{ap}"; f = os.path.join(shots, n + ".png")
                if not os.path.exists(f): continue
                w, h, bpp, rows = fs.read_png(f); x, y = int(px_ * 3), int(py_ * 3)
                acc = [0, 0, 0]; c = 0
                for yy in range(y - 4, y + 5):
                    for xx in range(x - 4, x + 5):
                        for ch in range(3): acc[ch] += rows[yy][xx * bpp + ch]
                        c += 1
                out[n] = [round(a / c, 1) for a in acc]
    json.dump(out, open(os.path.join(GOLD, "panel_uniform.json"), "w"), indent=1)

def knots_of(obj):
    s = open(os.path.join(KT, "ToneKnots.kt")).read()
    m = re.search(r"val %s = ToneCurves.fromLevels\((.*?)\n    \)" % obj, s, re.S)
    return [[float(v) for v in re.findall(r"([\d.]+)f", row)] for row in re.findall(r"floatArrayOf\((.*?)\)", m.group(1))]

def engine(bg, s, cur):
    c1 = fs.sat_apply([v / 255 for v in bg], s)
    return [fs.curve_eval([k / 255 for k in cur[c]], c1[c]) * 255 for c in range(3)]

def de(a, b): return gc.delta_e00(gc.srgb_to_lab(*a), gc.srgb_to_lab(*b))

def family(samples, kind, ap, scrim=0.0):
    return [(tuple(v * (1 - scrim) for v in BG[bg]), samples[f"{kind}.{bg}.{ap}"]) for bg in BG]

def fit(pts, prior, s, lam=1e-3):  # fit_curve 정칙화가 표본 수에 비례하므로 표본 420개 기준으로 정규화
    """prior: 회색 램프 (c1, 출력) 약한 표본(곡선 모양 보강), pts: 단색 패치 (백드롭 255 척도, 출력 255 척도)."""
    cur = []
    for c in range(3):
        sm = [(g, o / 255) for g, o in prior for _ in range(PRIOR_W)] + [(fs.sat_apply([v / 255 for v in b], s)[c], o[c] / 255) for b, o in pts for _ in range(fs.PATCH_W)]
        cur.append([k * 255 for k in fs.fit_curve(sm)])
    return cur

def report(name, pts, s, cur):
    ds = [de(engine(b, s, cur), o) for b, o in pts]
    return {"saturation": s, "meanDE": sum(ds) / len(ds), "maxDE": max(ds), "perBg": dict(zip(BG, [round(d, 2) for d in ds]))}

def main():
    if "--extract" in sys.argv:
        extract(sys.argv[sys.argv.index("--extract") + 1]); return
    samples = json.load(open(os.path.join(GOLD, "panel_uniform.json")))
    adaptive = json.load(open(os.path.join(GOLD, "derived.json")))["adaptive"]
    fitted, res = {}, {}
    for ap, before_obj, s0 in (("light", "LightRegular", 1.3), ("dark", "DarkRegular", 2.5)):
        prior = [(int(l) / 255, v) for l, v in adaptive[ap]["uniform"].items()]
        before = knots_of(before_obj)
        def score(pts, s, cur):
            r = report("", pts, s, cur); return r["meanDE"] + 0.3 * r["maxDE"]
        for kind in ("menu", "conf", "pop"):
            pts = family(samples, kind, ap)
            best = None
            for scrim in ([SCRIM[ap]] if kind == "menu" else [0.0]):
                all_pts = pts + (family(samples, "alert", ap, scrim) if kind == "menu" else [])  # 알림 = 같은 재질 + 스크림(menu 와 함께 적합)
                for s in [x / 10 for x in range(5, 41)]:
                    if kind == "menu": p = prior
                    else:
                        mk = fitted[f"menu.{ap}"]; p = [(c1, 255 * fs.curve_eval([x / 255 for x in mk["knots"][1]], c1)) for c1, _ in prior]
                    cur = fit(all_pts, p, s); sc = score(all_pts, s, cur)
                    if best is None or sc < best[0]: best = (sc, s, cur, scrim)
            _, s, cur, scrim = best
            r = report(f"{kind}.{ap}", pts, s, cur)
            fitted[f"{kind}.{ap}"] = {"saturation": s, "knots": [[round(k, 1) for k in ch] for ch in cur], "scrim": scrim if kind == "menu" else None}
            res[f"{kind}.{ap}"] = r
            b = report("", pts, s0, before)
            print(f"[{ap:5s} {kind:5s}] 이전(Regular) 평균 {b['meanDE']:.2f} 최대 {b['maxDE']:.2f} {b['perBg']}")
            print(f"{'':14s} 이후 s={s:.1f}      평균 {r['meanDE']:.2f} 최대 {r['maxDE']:.2f} {r['perBg']}")
            if kind == "menu":
                ar = report("alert", family(samples, "alert", ap, scrim), s, cur)
                res[f"alert.{ap}"] = ar
                print(f"[{ap:5s} alert] 메뉴 곡선 + 스크림 {scrim:.0%}(적합) 평균 {ar['meanDE']:.2f} 최대 {ar['maxDE']:.2f} {ar['perBg']}")
        mk = fitted[f"menu.{ap}"]
        for kind in ("conf", "pop"):
            r = report(kind, family(samples, kind, ap), mk["saturation"], mk["knots"])
            print(f"[{ap:5s} {kind:5s}] 메뉴 곡선 적용 시 평균 {r['meanDE']:.2f} 최대 {r['maxDE']:.2f}")
    if "--write" in sys.argv:
        json.dump({"unit": "ΔE00; knots are output levels 0..255 at c1=-0.25+k/16", "fit": fitted, "result": res}, open(os.path.join(GOLD, "panel_fit.json"), "w"), indent=1)
        names = {"menu.light": "PanelLight", "menu.dark": "PanelDark", "conf.light": "DialogLight", "conf.dark": "DialogDark", "pop.light": "PopoverLight", "pop.dark": "PopoverDark"}
        lines = ["package io.tedd.cmp.hig.glass", "", "// tools/fit_panel.py --write 가 생성: goldens/ios/panel_fit.json (출력 레벨 0..255, c1 = -0.25 + k/16)", "internal object PanelKnots {"]
        for key, nm in names.items():
            lines.append(f"    const val {nm}Saturation = {fitted[key]['saturation']}f")
            lines.append(f"    val {nm} = ToneCurves.fromLevels(")
            for ch in fitted[key]["knots"]: lines.append("        floatArrayOf(" + ", ".join(f"{x}f" for x in ch) + "),")
            lines.append("    )")
        lines += ["}", ""]
        open(os.path.join(KT, "PanelKnots.kt"), "w").write("\n".join(lines))
        print("wrote panel_fit.json, PanelKnots.kt")

if __name__ == "__main__":
    main()
