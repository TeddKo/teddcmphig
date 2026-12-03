"""Horizontal line centres at column x: lines.py x file -> list of y (dark runs)."""
import sys
from compare import load
x = int(sys.argv[1])
for p in sys.argv[2:]:
    _, h, bpp, rows = load(p)
    ys, run = [], []
    for y in range(h):
        r = rows[y]; v = 0.299 * r[x*bpp] + 0.587 * r[x*bpp+1] + 0.114 * r[x*bpp+2]
        if v < 90: run.append(y)
        elif run: ys.append(sum(run) / len(run)); run = []
    print(p.rsplit('/', 1)[-1], ' '.join(f'{y:.1f}' for y in ys))
