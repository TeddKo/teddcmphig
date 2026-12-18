#!/usr/bin/env python3
"""iOS 27.2 틴트 강도 실측으로 GlassTintTables.kt 를 생성한다. 표준 라이브러리만 사용.

  python3 tools/fit_tint.py            # 앵커 (k, β) 적합 + 항등·단조·상한 점검 + 적합 잔차 출력
  python3 tools/fit_tint.py --write    # hig/components/.../glass/GlassTintTables.kt 갱신
  python3 tools/fit_tint.py --md       # 구현 대비 표(마크다운)를 stdout 으로
  python3 tools/fit_tint.py --probe-inputs DIR   # 재적합 하네스 입력(out_ios·init·prev CSV)을 DIR 에 생성
  ./gradlew :hig:components:desktopTest --tests 'fit.GlassTintFitProbeTest' -PfitTint=DIR   # 렌더 직접 최소화 재적합, 결과 DIR/opt_out.csv(preset,mode,step,k,β,오차,평가 수)

입력: goldens/ios-native/glass_tint_272_fit.json
  ios        {scene: {mode: {element: {"0"|"5"|"10"|"15"|"20": [r,g,b]}}}}                 iOS 요소 영역 평균 RGB(단계 = 강도 x 20)
  ios_cells  {scene: {mode: {element: {cell: {step: [r,g,b,n]}}}}}                          같은 영역을 무늬 배경 패치 셀(c0..c11)로 나눈 평균과 픽셀 수(pt^2)
  ours_cells {scene: {mode: {element: {cell: [r,g,b,n]}}}}                                  우리 단계 10 렌더(밝기 아핀 적용 전 기준선 y)의 셀 평균
  affine     {preset: {mode: {"0"|"5"|"15"|"20": [k, β(0..255), 잔차 제곱합]}}}              렌더 직접 최소화로 구한 앵커 (k, β), 없으면 y 공간 최소제곱 해
  verify     {scene: {mode: {element: {step: [r,g,b]}}}}                                    적합 표로 다시 렌더한 요소 평균(--md 용)
무늬 배경 = tools/ios-probe Probe.swift PatchView(402x874, 4행 패치: 3/3/2/3열). iOS 는 tools/ios-probe/scenes/*.patches.json 장면을
UIViewGlassTintAmount {0,.25,.5,.75,1} x 라이트/다크로 캡처(3x), 우리는 같은 배경·프레임에서 컴포넌트를 렌더(density 1)한다.

밝기 아핀: 우리 단계 10 출력 y 에 out' = k·y + β(0..255 단위)를 합성한다. 적합 목표는 iOS 의 (단계 t - 단계 10) 셀 평균 RGB 차이고,
셀(밝은·어두운 패치 모두)·채널마다 방정식 d = (k-1)·y + β 를 세워 프리셋에 속한 요소 전부를 합쳐 최소제곱으로 푼다.
y 분산이 작은 프리셋(탭 바·시트 등)은 k 가 불안정하므로 모드·단계별 전체 풀링 해 쪽으로 릿지(λ = n x 60^2)로 당긴다(초기 해).
앵커 = 0/5/15/20, 단계 10 은 k=1, β=0, 사이는 선형 보간. k 는 0.05 이상(단조성은 강제하지 않고 앵커 재현만 점검).
고정점 제약: 라이트는 흰색(y=255)이 불변(k + β/255 = 1, β = (1-k)·255), 다크는 검정(y=0)이 불변(β = 0)이라 자유 모수는 k 하나다(iOS 가 단색 흰 배경 탭바·검정 시트를 거의 그대로 두는 실측).
저장된 fit.affine 은 이 제약에서 렌더 직접 최소화한 k(0.05..1.6)이고 β 는 k 에서 유도한다.
블러는 프리셋 블러 x Regular σ(t)/σ(.5) 비율 근사(평균 RGB 가 블러에 둔감해 적합 대상 아님), 엔진 상한 48.
"""
import json, math, os, sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
FIT = os.path.join(ROOT, "goldens", "ios-native", "glass_tint_272_fit.json")
DETAIL = os.path.join(ROOT, "goldens", "ios-native", "glass_tint_272_detail.json")
OUT = os.path.join(ROOT, "hig", "components", "src", "commonMain", "kotlin", "io", "tedd", "cmp", "hig", "components", "glass", "GlassTintTables.kt")
STEPS = 20
DEFAULT = 10
CAP = 48.0
ANCHORS = (0, 5, 15, 20)
TOL = {"light": 3.0, "dark": 6.0}
MIN_AREA = 100.0
K_MIN = 0.05
RIDGE_REF = 60.0
FIXED_POINT = {"light": 255.0, "dark": 0.0}

def beta_of(mode, k):
    """고정점 제약 절편(0..255 단위): 라이트 (1-k)·255, 다크 0."""
    return (1.0 - k) * 255.0 if mode == "light" else 0.0

TINT_ALPHA = {0: 0.76, 10: 0.82, 20: 0.90}
TINT_BASE = 0.75
PRESETS = [("Button", 2.0, 2.0), ("TabBar", 2.0, 2.0), ("Search", 2.0, 2.0), ("Panel", 4.0, 4.0), ("Sheet", 9.5, 9.5), ("Popover", 40.0, 40.0), ("Dialog", 16.0, 8.0)]
FIT_ELEMENTS = {
    "Button": [("glasspress", "glass"), ("glasspress", "glassIcon"), ("toolbar", "share"), ("toolbar", "title"), ("toolbar", "trash"), ("navbar.collapsed", "back"), ("navbar.collapsed", "plus")],
    "TabBar": [("tabbar", "platter")],
    "Search": [("searchfield", "stf")],
    "Panel": [("menu", "panel"), ("alert", "panel")],
    "Sheet": [("sheet", "panel")],
    "Popover": [("popover", "panel")],
    "Dialog": [("confirmation", "panel")],
}
SCENE_PRESET = {s: p for p, els in FIT_ELEMENTS.items() for s, _ in els}

def interp(points):
    """{단계: 값} 앵커 사이 선형 보간으로 0..20 배열."""
    xs = sorted(points)
    out = []
    for s in range(STEPS + 1):
        for a, b in zip(xs, xs[1:]):
            if a <= s <= b:
                out.append(points[b] if s == b else points[a] + (points[b] - points[a]) * (s - a) / (b - a)); break
    return out

def sub(a, b):
    return [x - y for x, y in zip(a, b)]

def prior_blur(preset, mode, step):
    """현행 프리셋 블러 x Regular σ(t)/σ(.5) 비율 근사, 엔진 상한 48."""
    d = json.load(open(DETAIL))["blur_regular_clear"]
    lvl = {0: "t000", 5: "t025", 10: "t050", 15: "t075", 20: "t100"}
    s = {k: d["regular_%s_%s" % (mode, n)]["gauss"]["sigma_pt"] for k, n in lvl.items()}
    base = {n: (bl, bd) for n, bl, bd in PRESETS}[preset][0 if mode == "light" else 1]
    return min(CAP, base * s[step] / s[DEFAULT])

def element_rows(fit, scene, mode, eid, step):
    """(y, d) 목록: 셀·채널마다 y = 우리 단계 10 평균, d = iOS 의 (단계 - 단계 10) 평균 차."""
    rows = []
    ours = fit["ours_cells"][scene][mode][eid]
    ios = fit["ios_cells"][scene][mode][eid]
    for cell, o in ours.items():
        if o[3] < MIN_AREA or cell not in ios: continue
        a, b = ios[cell].get(str(step)), ios[cell].get("10")
        if not a or not b or a[3] < MIN_AREA or b[3] < MIN_AREA: continue
        for ch in range(3): rows.append((o[ch], a[ch] - b[ch]))
    return rows

def solve(rows, a0=None):
    """d = a·y + β 최소제곱. a0 가 있으면 a 를 a0 쪽으로 릿지(λ = n x RIDGE_REF^2)로 당긴다. (a, β, rms, n) 반환."""
    n = len(rows)
    my = sum(y for y, _ in rows) / n; md = sum(d for _, d in rows) / n
    sxx = sum((y - my) ** 2 for y, _ in rows); sxy = sum((y - my) * (d - md) for y, d in rows)
    lam = n * RIDGE_REF ** 2 if a0 is not None else 0.0
    a = (sxy + lam * (a0 or 0.0)) / (sxx + lam)
    b = md - a * my
    rms = math.sqrt(sum((a * y + b - d) ** 2 for y, d in rows) / n)
    return a, b, rms, n

def solve_fixed(rows, mode, a0=None):
    """고정점 제약 y 공간 최소제곱: d = a·(y - p), p = 고정점(라이트 255, 다크 0). a0 쪽 릿지. (a, β, rms, n) 반환."""
    n = len(rows); p = FIXED_POINT[mode]
    sxx = sum((y - p) ** 2 for y, _ in rows); sxy = sum((y - p) * d for y, d in rows)
    lam = n * RIDGE_REF ** 2 if a0 is not None else 0.0
    a = (sxy + lam * (a0 or 0.0)) / (sxx + lam)
    rms = math.sqrt(sum((a * (y - p) - d) ** 2 for y, d in rows) / n)
    return a, -a * p, rms, n

def fit_affine(fit):
    """{(preset, mode, step): [k, β, rms, n]} 앵커 단계별 아핀.
    초기 해 = 위 최소제곱(y 공간 모델). 실제 엔진은 채도 행렬 뒤 한 번만 자르고(포화색은 R·B 가 음수로 내려가 β 가 묻힌다) 면색을 그 위에 덮으므로,
    fit.affine(렌더 직접 최소화 결과)이 있으면 그 값으로 바꾼다: 초기 해 주변 상자(k ±0.2, β ±30 라이트 / ±10 다크) 안에서 패턴 탐색으로
    프리셋 요소의 셀 평균 차(단계 t - 단계 10) 제곱오차 합이 최소가 되는 (k, β)를 우리 렌더에서 구한 값(GlassTintFitProbeTest, -PfitTint 로 실행)."""
    res = {}
    for mode in ("light", "dark"):
        for st in ANCHORS:
            allrows = [r for p in FIT_ELEMENTS for s, e in FIT_ELEMENTS[p] for r in element_rows(fit, s, mode, e, st)]
            pa, _, _, _ = solve_fixed(allrows, mode)
            for p in FIT_ELEMENTS:
                rows = [r for s, e in FIT_ELEMENTS[p] for r in element_rows(fit, s, mode, e, st)]
                a, b, rms, n = solve_fixed(rows, mode, pa)
                res[(p, mode, st)] = [max(K_MIN, 1.0 + a), beta_of(mode, max(K_MIN, 1.0 + a)), rms, n]
                stored = fit.get("affine", {}).get(p, {}).get(mode, {}).get(str(st))
                if stored:
                    k = max(K_MIN, stored[0])
                    res[(p, mode, st)] = [k, beta_of(mode, k), math.sqrt(stored[2] / (n or 1)), n]
    return res, []

def fit_tables(fit=None):
    d = json.load(open(DETAIL))
    b = d["blur_regular_clear"]
    sig = lambda k: b[k]["gauss"]["sigma_pt"]
    lvl = {0: "t000", 5: "t025", 10: "t050", 15: "t075", 20: "t100"}
    clear = {s: sig("clear_light_" + n) for s, n in lvl.items()}
    for n, v in d["second"]["clear_light_sigma"].items():
        clear[round(int(n[1:]) / 5)] = v["gauss"]["sigma_pt"]
    t = interp(TINT_ALPHA)
    out = {
        "tintAlpha": [TINT_BASE if s == DEFAULT else TINT_BASE * t[s] / t[DEFAULT] for s in range(STEPS + 1)],
        "clearSigma": interp(clear),
        "blur": {(p, m): interp({**{st: prior_blur(p, m, st) for st in ANCHORS}, DEFAULT: bl if m == "light" else bd}) for p, bl, bd in PRESETS for m in ("light", "dark")},
    }
    if fit is not None:
        out["affine"], out["notes"] = fit_affine(fit)
        for p, _, _ in PRESETS:
            for m in ("light", "dark"):
                pts_k = {st: out["affine"][(p, m, st)][0] for st in ANCHORS}; pts_k[DEFAULT] = 1.0
                pts_b = {st: out["affine"][(p, m, st)][1] for st in ANCHORS}; pts_b[DEFAULT] = 0.0
                out.setdefault("slope", {})[(p, m)] = interp(pts_k)
                out.setdefault("intercept", {})[(p, m)] = [v / 255.0 for v in interp(pts_b)]
    return out

def clamped_steps(t):
    return {p: [s for s in range(STEPS + 1) if max(t["blur"][(p, "light")][s], t["blur"][(p, "dark")][s]) >= CAP - 1e-6] for p, _, _ in PRESETS}

def check(t):
    assert all(b > a for a, b in zip(t["clearSigma"], t["clearSigma"][1:])), "clearSigma 비단조"
    assert all(b > a for a, b in zip(t["tintAlpha"], t["tintAlpha"][1:])), "tintAlpha 비단조"
    assert t["tintAlpha"][DEFAULT] == TINT_BASE
    for p, bl, bd in PRESETS:
        for mode, base in (("light", bl), ("dark", bd)):
            arr = t["blur"][(p, mode)]
            assert arr[DEFAULT] == base, "%s %s 단계 10 != 현행 블러" % (p, mode)
            assert all(b >= a - 1e-9 for a, b in zip(arr, arr[1:])), "%s %s 블러 비단조" % (p, mode)
            assert max(arr) <= CAP + 1e-9, "%s %s 상한 초과" % (p, mode)
            if "slope" in t:
                k, c = t["slope"][(p, mode)], t["intercept"][(p, mode)]
                assert k[DEFAULT] == 1.0 and c[DEFAULT] == 0.0, "%s %s 단계 10 비항등" % (p, mode)
                assert min(k) > 0, "%s %s k<=0" % (p, mode)
                if "affine" in t:
                    assert all(abs(kv + cv - 1.0) < 1e-6 for kv, cv in zip(k, c)) if mode == "light" else all(cv == 0.0 for cv in c), "%s %s 고정점 위반" % (p, mode)

def f3(v):
    s = ("%.3f" % v).rstrip("0").rstrip(".")
    return s + "f" if "." in s else s + ".0f"

def f5(v):
    s = ("%.5f" % v).rstrip("0").rstrip(".")
    if s in ("-0", ""): s = "0"
    return s + "f" if "." in s else s + ".0f"

def kt(arr, fmt=f3):
    return "floatArrayOf(" + ", ".join(fmt(v) for v in arr) + ")"

def kt_raw(arr):
    return "floatArrayOf(" + ", ".join(("%.6g" % v).rstrip("0").rstrip(".") + "f" if "." in ("%.6g" % v) else "%.6gf" % v for v in arr) + ")"

def block(name, doc, t, key, mode, fmt):
    L = ["    /** " + doc + ", 행 = [GlassTintPreset] 순서. */", "    private val %s: Array<FloatArray> = arrayOf(" % name]
    for p, _, _ in PRESETS: L.append("        " + kt(t[key][(p, mode)], fmt) + ",")
    return L + ["    )", ""]

def emit(t):
    L = ["package io.tedd.cmp.hig.components.glass", "",
         "/** 틴트 강도 표 대상 프리셋. 메뉴·알림은 [Panel] 을, 확인 대화상자는 [Dialog] 를 쓴다. */",
         "internal enum class GlassTintPreset { " + ", ".join(n for n, _, _ in PRESETS) + " }", "",
         "/**", " * tools/fit_tint.py 생성 파일: 직접 수정 금지. 인덱스 = 틴트 단계(0..20, 단계 10 = 0.5).",
         " * 밝기 아핀은 프리셋·모드별로 우리 단계 10 출력 y 에 out' = k·y + β(0..1 단위)를 합성하는 값이며, iOS 27.2 무늬 배경 캡처의 0.5 대비 셀 평균 RGB 차를 목표로",
         " * 앵커 단계(0/5/15/20)마다 최소제곱 적합하고 사이는 선형 보간한다(단계 10 은 k=1, β=0). 라이트는 흰색 고정점(k + β = 1), 다크는 검정 고정점(β = 0)으로 제약해 k 만 적합한다.",
         " * 블러는 프리셋 블러 x Regular σ 비율 근사.", " */",
         "internal object GlassTintTables {",
         "    /** 틴트 알파: α(t)/α(.5) x 0.75, 단계 10 은 정확히 0.75. */", "    val tintAlpha: FloatArray = " + kt_raw(t["tintAlpha"]), "",
         "    /** Clear 글래스 블러 σ(pt). */", "    val clearSigma: FloatArray = " + kt_raw(t["clearSigma"]), "",
         "    private const val EngineBlurCap = 48f", ""]
    L += block("blurLight", "라이트 블러(엔진 dp)", t, "blur", "light", f3) + block("blurDark", "다크 블러(엔진 dp)", t, "blur", "dark", f3)
    L += block("slopeLight", "라이트 아핀 기울기 k", t, "slope", "light", f5) + block("slopeDark", "다크 아핀 기울기 k", t, "slope", "dark", f5)
    L += block("interceptLight", "라이트 아핀 절편 β(0..1)", t, "intercept", "light", f5) + block("interceptDark", "다크 아핀 절편 β(0..1)", t, "intercept", "dark", f5)
    L += ["    /** 프리셋 [preset] 의 [step] 단계 블러: 표 값을 엔진 상한 48 로 자른 값. */",
          "    fun blur(preset: GlassTintPreset, step: Int, dark: Boolean): Float =",
          "        minOf(EngineBlurCap, (if (dark) blurDark else blurLight)[preset.ordinal][step])", "",
          "    /** 프리셋 [preset] 의 [step] 단계 밝기 아핀 기울기 k. */",
          "    fun slope(preset: GlassTintPreset, step: Int, dark: Boolean): Float = (if (dark) slopeDark else slopeLight)[preset.ordinal][step]", "",
          "    /** 프리셋 [preset] 의 [step] 단계 밝기 아핀 절편 β(0..1). */",
          "    fun intercept(preset: GlassTintPreset, step: Int, dark: Boolean): Float = (if (dark) interceptDark else interceptLight)[preset.ordinal][step]",
          "}", ""]
    return "\n".join(L)

def residuals(fit, t):
    print("밝기 아핀 적합: out' = k·y + β(0..255 단위), rms = 셀·채널 방정식 잔차, n = 방정식 수")
    for p, _, _ in PRESETS:
        for mode in ("light", "dark"):
            print("  %-8s %-5s %s" % (p, mode, " | ".join("t%-2d k=%.3f β=%+6.1f rms=%4.1f n=%d" % ((st,) + tuple(t["affine"][(p, mode, st)])) for st in ANCHORS)))
    for n in t["notes"]: print("  " + n)
    for p, steps in clamped_steps(t).items():
        if steps: print("  블러 상한 48 로 잘린 단계 %s: %s" % (p, steps))

def clamp_hit(fit, t, preset, scene, eid, mode, step):
    """우리 기준선 y 중 k·y + β 가 0..255 밖으로 나가 결과 클램프에 걸리는 셀이 있는지."""
    k = t["slope"][(preset, mode)][step]; b = t["intercept"][(preset, mode)][step] * 255.0
    for cell, o in fit["ours_cells"][scene][mode][eid].items():
        if o[3] < MIN_AREA: continue
        for ch in range(3):
            v = k * o[ch] + b
            if v < -1.0 or v > 256.0: return True
    return False

def judge(fit, t):
    """[(scene, element, mode, step, iosDiff, oursDiff, residual, verdict)] 구현 대비 표용.
    클램프(잔차만): 아핀 결과가 0..255 밖(y 공간) 이거나 블러 상한에 닿았거나, 허용 초과 채널의 우리 응답이 1 미만(채도 행렬 뒤 클램프에 묻혀 밝기 아핀이 닿지 않는 포화색 패치)."""
    rows = []
    v = fit["verify"]
    for scene, modes in fit["ios"].items():
        for mode, els in modes.items():
            for eid in els:
                for step in ANCHORS:
                    ios = sub(fit["ios"][scene][mode][eid][str(step)], fit["ios"][scene][mode][eid]["10"])
                    ours = sub(v[scene][mode][eid][str(step)], v[scene][mode][eid]["10"])
                    resid = max(abs(a - b) for a, b in zip(ours, ios))
                    preset = SCENE_PRESET.get(scene)
                    cl = preset is not None and (clamp_hit(fit, t, preset, scene, eid, mode, step) or step in clamped_steps(t)[preset])
                    over = [i for i in range(3) if abs(ours[i] - ios[i]) > TOL[mode]]
                    floor = bool(over) and all(abs(ours[i]) < 1.0 for i in over)
                    verdict = "통과" if resid <= TOL[mode] else ("클램프(잔차만)" if cl or floor else "초과")
                    rows.append((scene, eid, mode, step, ios, ours, resid, verdict))
    return rows

def md(fit, t):
    rows = judge(fit, t)
    fitted = {e for els in FIT_ELEMENTS.values() for e in els}
    print("| 장면 | 요소 | 모드 | t | iOS 차 R/G/B | 우리 차 R/G/B | 잔차(최대 채널) | 허용 | 판정 | 적합 대상 |")
    print("|---|---|---|---|---|---|---|---|---|---|")
    for scene, eid, mode, step, ios, ours, resid, verdict in rows:
        print("| %s | %s | %s | %.2f | %s | %s | %.1f | ±%d | %s | %s |" % (
            scene, eid, mode, step / 20, "/".join("%+.1f" % x for x in ios), "/".join("%+.1f" % x for x in ours), resid, TOL[mode], verdict, "예" if (scene, eid) in fitted else "아니오"))
    over = [r for r in rows if r[7] == "초과"]
    print()
    print("판정 합계: 통과 %d, 클램프(잔차만) %d, 초과 %d (총 %d)" % (sum(r[7] == "통과" for r in rows), sum(r[7].startswith("클램프") for r in rows), len(over), len(rows)))

def probe_inputs(fit, d):
    """렌더 직접 최소화 하네스(GlassTintFitProbeTest)의 입력 CSV 를 d 에 쓴다: out_ios.csv(iOS 셀 평균), init.csv·prev.csv(앵커별 현재 k)."""
    os.makedirs(d, exist_ok=True)
    with open(os.path.join(d, "out_ios.csv"), "w") as f:
        for scene, modes in fit["ios_cells"].items():
            for mode, els in modes.items():
                for e, cells in els.items():
                    for c, steps in cells.items():
                        for st, v in steps.items():
                            f.write("%s,%s,%s,%s,%s,%s\n" % (scene, mode, st, e, c, ",".join(repr(x) for x in v)))
    with open(os.path.join(d, "init.csv"), "w") as fi, open(os.path.join(d, "prev.csv"), "w") as fp:
        for p, _, _ in PRESETS:
            for mode in ("dark", "light"):
                for st in ANCHORS:
                    k, b = fit["affine"][p][mode][str(st)][:2]
                    fi.write("%s,%s,%d,%.4f,%.3f\n" % (p, mode, st, k, b)); fp.write("%s,%s,%d,%r\n" % (p, mode, st, k))

if __name__ == "__main__":
    fit = json.load(open(FIT))
    if "--probe-inputs" in sys.argv:
        probe_inputs(fit, sys.argv[sys.argv.index("--probe-inputs") + 1]); sys.exit(0)
    t = fit_tables(fit); check(t)
    if "--md" in sys.argv: md(fit, t)
    else:
        residuals(fit, t)
        if "--write" in sys.argv:
            open(OUT, "w").write(emit(t)); print("wrote", OUT)
