"""카탈로그 스윕 결과 검사: 빈/단색 화면 탐지 + 연락 시트(montage). 사용: catalog_check.py <platformDir> [ids...]"""
import sys, os
from PIL import Image, ImageDraw
import numpy as np

d = sys.argv[1]
ids = sys.argv[2:] or sorted(f[:-4] for f in os.listdir(d) if f.endswith(".png") and f != "sheet.png")
rows, thumbs = [], []
for i in ids:
    p = os.path.join(d, i + ".png")
    if not os.path.exists(p):
        rows.append((i, "MISSING", 0, 0)); continue
    im = Image.open(p).convert("RGB")
    a = np.asarray(im).reshape(-1, 3)
    std = float(a.std())
    _, counts = np.unique(a, axis=0, return_counts=True)
    dom = counts.max() / len(a)
    # 헤더(제목 줄)만 있고 본문이 비면 지배색 비율이 매우 높다
    rows.append((i, "BLANK" if std < 3 or dom > 0.998 else "ok", round(std, 1), round(dom, 3)))
    t = im.copy(); t.thumbnail((200, 430)); thumbs.append((i, t))
for r in rows:
    print("%-4s %-7s std=%-6s dominant=%s" % r)
if thumbs:
    cols = 9
    w, h = 204, 450
    sheet = Image.new("RGB", (cols * w, ((len(thumbs) + cols - 1) // cols) * h), "white")
    dr = ImageDraw.Draw(sheet)
    for n, (i, t) in enumerate(thumbs):
        x, y = (n % cols) * w, (n // cols) * h
        sheet.paste(t, (x + 2, y + 16)); dr.text((x + 4, y + 2), i, fill="red")
    sheet.save(os.path.join(d, "sheet.png"))
