#!/usr/bin/env python3
"""ios-probe motion.jsonl -> Compose/SwiftUI 스프링·트윈 토큰 json.

사용: python3 tools/fit_motion.py goldens/ios-native/motion.jsonl [out.json]
CASpringAnimation(mass m, stiffness k, damping c):
  dampingRatio = c / (2*sqrt(k*m)),  Compose stiffness = k/m (Compose 스프링 질량 1 가정)
  SwiftUI response = 2*pi*sqrt(m/k) (비감쇠 주기), dampingFraction = dampingRatio
CABasicAnimation: duration + timingControlPoints(c1x,c1y,c2x,c2y) -> tween(duration, CubicBezierEasing).
항목은 직전 marker 줄에 귀속. spring 은 (marker,keyPath,key)별로 유지(중복 제거 안 함).
"""
import json, math, sys


def main():
    src = sys.argv[1]
    out = sys.argv[2] if len(sys.argv) > 2 else None
    marker, springs, tweens = "", [], []
    for line in open(src):
        line = line.strip()
        if not line:
            continue
        e = json.loads(line)
        if "marker" in e:
            marker = e["marker"]
            continue
        base = {"marker": marker, "keyPath": e.get("keyPath", ""), "key": e.get("key", ""), "view": e.get("view", ""), "from": e.get("from"), "to": e.get("to")}
        if e["class"] == "CASpringAnimation":
            m, k, c = e["mass"], e["stiffness"], e["damping"]
            zeta = c / (2 * math.sqrt(k * m))
            springs.append({**base, "mass": m, "stiffness": k, "damping": c, "initialVelocity": e["initialVelocity"],
                            "settlingDuration": e["settlingDuration"],
                            "compose": {"dampingRatio": round(zeta, 4), "stiffness": round(k / m, 3)},
                            "swiftui": {"response": round(2 * math.pi * math.sqrt(m / k), 4), "dampingFraction": round(zeta, 4)}})
        elif e["class"] == "CABasicAnimation" and "timingControlPoints" in e:
            tweens.append({**base, "durationMs": round(e["duration"] * 1000), "bezier": [round(x, 4) for x in e["timingControlPoints"]]})
    res = {"springs": springs, "tweens": tweens}
    s = json.dumps(res, indent=2, ensure_ascii=False)
    if out:
        open(out, "w").write(s + "\n")
    print(s if not out else f"wrote {out}: {len(springs)} springs, {len(tweens)} tweens")


if __name__ == "__main__":
    main()
