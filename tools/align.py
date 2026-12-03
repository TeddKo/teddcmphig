"""Glass alignment check: a horizontal grid line seen outside the glass (x_out) must sit at the same y
inside the flat centre of the glass (x_in). Prints per-frame offset in px. align.py y0 y1 x_out x_in files..."""
import sys

from compare import load


def lum(row, x, bpp):
    r, g, b = row[x * bpp], row[x * bpp + 1], row[x * bpp + 2]
    return 0.299 * r + 0.587 * g + 0.114 * b


y0, y1, xo, xi = map(int, sys.argv[1:5])
offs = []
for p in sys.argv[5:]:
    _, _, bpp, rows = load(p)
    out = [lum(rows[y], xo, bpp) for y in range(y0, y1)]
    ins = [sum(lum(rows[y], xi + d, bpp) for d in range(-3, 4)) / 7 for y in range(y0, y1)]
    dark = [i for i, v in enumerate(out) if v < 90]
    if not dark:
        print(p.rsplit('/', 1)[-1], 'no line'); continue
    lo = sum(dark) / len(dark)
    win = range(max(0, int(lo) - 30), min(len(ins), int(lo) + 31))
    li = min(win, key=lambda i: ins[i])
    lw = [i for i in win if ins[i] <= ins[li] + 0.15 * (max(ins[j] for j in win) - ins[li])]
    ci = sum(lw) / len(lw)
    offs.append(ci - lo)
    print(p.rsplit('/', 1)[-1], f"outside={lo + y0:.1f} inside={ci + y0:.1f} offset={ci - lo:+.1f}px")
if offs:
    print(f"frames={len(offs)} mean|offset|={sum(map(abs, offs)) / len(offs):.2f}px max|offset|={max(map(abs, offs)):.1f}px")
