#!/usr/bin/env python3
"""type.json (ios-probe dump-type) -> DynamicTypeTable.kt (생성물, 손편집 금지).

사용: python3 tools/gen_typetable.py goldens/ios-native/type.json <out.kt> [--package io.tedd.cmp.hig.tokens.type]
HigContentSize(XSmall..AX5, 12개), HigTextStyle(LargeTitle..Caption2, 11개) enum 은 W1 이 같은 패키지에 정의.
값은 pt == sp 기준(fontScale 보정은 소비측). weight: UIFont.Weight 최근접 -> CSS 100..900 (regular 0.0=400, bold 0.4=700).
"""
import argparse, json

CAT = {"xSmall": "XSmall", "small": "Small", "medium": "Medium", "large": "Large", "xLarge": "XLarge", "xxLarge": "XXLarge",
       "xxxLarge": "XXXLarge", "AX1": "AX1", "AX2": "AX2", "AX3": "AX3", "AX4": "AX4", "AX5": "AX5"}


UIKIT_WEIGHT = {-0.8: 100, -0.6: 200, -0.4: 300, 0.0: 400, 0.23: 500, 0.3: 600, 0.4: 700, 0.56: 800, 0.62: 900}


def weight(w):
    return UIKIT_WEIGHT[min(UIKIT_WEIGHT, key=lambda k: abs(k - w))]


def fnum(v):
    return f"{float(v):.3f}f"


def main():
    p = argparse.ArgumentParser()
    p.add_argument("type_json")
    p.add_argument("out")
    p.add_argument("--package", default="io.tedd.cmp.hig.tokens.type")
    o = p.parse_args()
    d = json.load(open(o.type_json))
    t = d["table"]
    cats, styles = d["categories"], d["styles"]
    L = [
        "// 생성물: tools/gen_typetable.py (입력 type.json, iOS %s). 손편집 금지." % d.get("os", "?"),
        f"package {o.package}",
        "",
        "class HigTypeSpec(val size: Float, val lineHeight: Float, val tracking: Float, val weight: Int, val emphasizedWeight: Int, val emphasizedTracking: Float)",
        "",
        "object DynamicTypeTable {",
        "    /** [HigContentSize.ordinal][HigTextStyle.ordinal] */",
        "    val specs: Array<Array<HigTypeSpec>> = arrayOf(",
    ]
    for c in cats:
        L.append(f"        arrayOf( // {CAT[c]}")
        for s in styles:
            e = t[c][s]
            tr = lambda x: 0.0 if x == "n/a" else x
            L.append(f"            HigTypeSpec({fnum(e['size'])}, {fnum(e['lineHeight'])}, {fnum(tr(e['tracking']))}, {weight(e['weight'])}, "
                     f"{weight(e['emphasized']['weight'])}, {fnum(tr(e['emphasized']['tracking']))}), // {s}")
        L.append("        ),")
    L += ["    )", "}"]
    open(o.out, "w").write("\n".join(L) + "\n")
    print(f"wrote {o.out} ({len(cats)}x{len(styles)})")


if __name__ == "__main__":
    main()
