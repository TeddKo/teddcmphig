"""Mean absolute RGB error of glass regions vs the reference screenshot. Pure stdlib PNG decode."""
import struct, sys, zlib


def load(path):
    data = open(path, 'rb').read()
    pos, idat, w = 8, b'', 0
    while pos < len(data):
        n, typ = struct.unpack('>I4s', data[pos:pos + 8])
        body = data[pos + 8:pos + 8 + n]
        if typ == b'IHDR':
            w, h, depth, ctype = struct.unpack('>IIBB', body[:10])
            bpp = {6: 4, 2: 3}[ctype]
        elif typ == b'IDAT':
            idat += body
        pos += 12 + n
    raw = zlib.decompress(idat)
    stride = w * bpp
    rows, prev, i = [], bytearray(stride), 0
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


def mae(a, b, rect):
    (_, _, bpp, ra), (_, _, _, rb) = a, b
    x0, y0, x1, y1 = rect
    s = n = 0
    worst = 0
    for y in range(y0, y1):
        la, lb = ra[y], rb[y]
        for x in range(x0, x1):
            d = sum(abs(la[x * bpp + k] - lb[x * bpp + k]) for k in range(3)) / 3
            s += d; n += 1; worst = max(worst, d)
    return f"{s / n:.3f}(max {worst:.0f})"


if __name__ == '__main__':
  ref = load(sys.argv[1])
  regions = {'bar': tuple(map(int, sys.argv[2].split(','))), 'button': tuple(map(int, sys.argv[3].split(',')))}
  for path in sys.argv[4:]:
    img = load(path)
    print(path.rsplit('/', 1)[-1], ' '.join(f"{k}={mae(ref, img, r)}" for k, r in regions.items()))
