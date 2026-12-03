"""Stack the same crop of several screenshots vertically into one PNG: crop.py x0,y0,x1,y1 out.png in1.png ..."""
import struct, sys, zlib

from compare import load


def chunk(t, d):
    return struct.pack('>I', len(d)) + t + d + struct.pack('>I', zlib.crc32(t + d) & 0xffffffff)


spec = sys.argv[1].split(',')
x0, y0, x1, y1 = map(int, spec[:4])
z = int(spec[4]) if len(spec) > 4 else 1
rows, bpp = [], 4
for p in sys.argv[3:]:
    _, _, bpp, img = load(p)
    for y in range(y0, y1):
        line = img[y][x0 * bpp:x1 * bpp]
        wide = bytearray(b''.join(bytes(line[i:i + bpp]) * z for i in range(0, len(line), bpp)))
        rows += [wide] * z
    rows += [bytearray([128] * ((x1 - x0) * bpp * z))] * 8
raw = b''.join(b'\x00' + bytes(r) for r in rows)
ihdr = struct.pack('>IIBBBBB', (x1 - x0) * z, len(rows), 8, {4: 6, 3: 2}[bpp], 0, 0, 0)
open(sys.argv[2], 'wb').write(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', ihdr) + chunk(b'IDAT', zlib.compress(raw)) + chunk(b'IEND', b''))
