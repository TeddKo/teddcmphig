"""Multi-line glass alignment: every outside grid line (column x_out) is matched with its blurred copy inside the
glass flat region (column x_in +-3), both by darkness centroid, so sub-pixel error is measured (align.py only
handles one line per band and mean-of-threshold).

  align_lines.py y0 y1 x_out x_in file.png|file.mp4 ...       # frames via ffmpeg, pure stdlib otherwise
  align_lines.py --selftest                                    # synthetic known-offset validation

Per frame prints max|offset| over lines whose centre lies in [y0+MARGIN, y1-MARGIN]. offset = inside - outside (px)."""
import math
import subprocess
import sys

WIN = 45
MARGIN = 110


def centroid(prof, c, win, base=None):
    """Darkness centroid of prof around c (window re-centred twice). base = background level (default window max)."""
    for _ in range(3):
        lo, hi = max(0, int(round(c)) - win), min(len(prof), int(round(c)) + win + 1)
        seg = prof[lo:hi]
        b = max(seg) if base is None else base
        w = [max(0.0, b - v) for v in seg]
        s = sum(w)
        if s <= 0:
            return None
        c = lo + sum(i * x for i, x in enumerate(w)) / s
    return c


def outside_lines(prof, y0, y1):
    lo, hi = min(prof), max(prof)
    th = (lo + hi) / 2
    runs, cur = [], []
    for y in range(y0, y1):
        if prof[y] < th:
            cur.append(y)
        elif cur:
            runs.append(cur); cur = []
    if cur:
        runs.append(cur)
    out = []
    for r in runs:
        c = centroid(prof, sum(r) / len(r), 8, hi)
        if c is not None:
            out.append(c)
    return out


def measure(out_prof, in_prof, y0, y1):
    res = []
    for c in outside_lines(out_prof, y0, y1):
        if c < y0 + MARGIN or c > y1 - MARGIN:
            continue
        ci = centroid(in_prof, c, WIN)
        if ci is not None:
            res.append((c, ci - c))
    return res


def frames(path, h, x_out, x_in):
    """yield (out_profile, in_profile) per frame using ffmpeg raw gray strips."""
    def run(vf):
        p = subprocess.run(['ffmpeg', '-loglevel', 'error', '-i', path, '-vf', vf, '-f', 'rawvideo', '-pix_fmt', 'gray', '-'],
                           capture_output=True, check=True)
        return p.stdout
    a = run(f'format=gray,crop=1:{h}:{x_out}:0')
    b = run(f'format=gray,crop=7:{h}:{x_in - 3}:0,scale=1:{h}:flags=area')
    n = min(len(a), len(b)) // h
    for i in range(n):
        yield list(a[i * h:(i + 1) * h]), list(b[i * h:(i + 1) * h])


def selftest():
    def gauss_line(h, centres, sigma, base=255, depth=200, thick=None):
        p = [float(base)] * h
        for c in centres:
            for y in range(h):
                if thick:
                    v = sum(math.exp(-((y - c + t) ** 2) / (2 * sigma ** 2)) for t in range(-thick, thick + 1)) / (2 * thick + 1)
                else:
                    v = math.exp(-((y - c) ** 2) / (2 * sigma ** 2))
                p[y] -= depth * v
        return p
    h = 500
    worst = 0
    for off in (0.0, 0.25, 0.5, 1.0, 1.5, -0.7):
        cs = [160.3, 335.3]
        out = [255.0] * h
        for c in cs:  # outside = 10px-thick sharp line with AA ends
            for y in range(h):
                cov = max(0.0, min(1.0, min(y + 1, c + 5) - max(y, c - 5)))
                out[y] -= 255 * cov
        ins = gauss_line(h, [c - 0.5 + off for c in cs], 7.0, base=235, depth=90, thick=5)
        r = measure(out, ins, 20, 480)
        e = max(abs(o - off) for _, o in r)
        worst = max(worst, e)
        print(f'known={off:+.2f} measured={[round(o, 3) for _, o in r]} err={e:.3f}')
    assert worst < 0.1, worst
    print('selftest ok, worst err', round(worst, 3))


if __name__ == '__main__':
    if sys.argv[1] == '--selftest':
        selftest(); sys.exit()
    y0, y1, xo, xi = map(int, sys.argv[1:5])
    allmax = 0
    for f in sys.argv[5:]:
        h = int(subprocess.check_output(['ffprobe', '-v', 'error', '-select_streams', 'v:0', '-show_entries', 'stream=height', '-of', 'csv=p=0', f]).split()[0])
        worst, n, fm = 0.0, 0, []
        for i, (o, p) in enumerate(frames(f, h, xo, xi)):
            r = measure(o, p, y0, y1)
            if not r:
                continue
            m = max(abs(d) for _, d in r)
            fm.append(m); n += 1
            if m > worst:
                worst = m
            if '-v' in sys.argv[:2] or len(sys.argv) < 7:
                print(f'{f.rsplit("/", 1)[-1]}#{i} lines={len(r)} max={m:.2f} ' + ' '.join(f'{d:+.2f}' for _, d in r))
        allmax = max(allmax, worst)
        fm.sort()
        print(f'{f.rsplit("/", 1)[-1]}: frames={n} max|off|={worst:.2f}px p95={fm[int(len(fm) * .95)] if fm else 0:.2f}')
