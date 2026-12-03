"""새로고침 골든 비교: python3 tools/ios-probe/refresh_compare.py <ours.png> <native.png>
스포크 8개의 알파(전체 0.75 기준), 스피너 영역 최대 채널 차, 첫 카드 상단 y(pt)를 출력한다. 1206x2622(@3x), 중심 (201, 92)pt."""
import math, os, sys
sys.path.insert(0, os.path.join(os.path.dirname(__file__), '..'))
from compare import load

CX, CY, BG = 603, 276, 242

def spokes(img, bpp):
    out = []
    for i in range(8):
        a = math.radians(45 * i)
        best = 255
        for r in (24, 27, 30, 33, 36):
            x, y = int(round(CX + r * math.sin(a))), int(round(CY - r * math.cos(a)))
            best = min(best, img[y][x * bpp])
        out.append(round((BG - best) / (BG - 60) / 0.75, 2))
    return out

def card_top(img, bpp):
    for y in range(120, 1400):
        if img[y][600 * bpp] > 250: return y / 3
    return -1

def main(ours, native):
    _, _, b1, i1 = load(ours)
    _, _, b2, i2 = load(native)
    s1, s2 = spokes(i1, b1), spokes(i2, b2)
    d = max(abs(i1[y][x * b1 + c] - i2[y][x * b2 + c]) for y in range(240, 312) for x in range(570, 636) for c in range(3))
    print('ours  ', s1); print('native', s2)
    print('spoke alpha max diff', round(max(abs(a - b) for a, b in zip(s1, s2)), 2), '| spinner max channel diff', d, '| card top pt ours/native', card_top(i1, b1), card_top(i2, b2))

if __name__ == '__main__': main(sys.argv[1], sys.argv[2])
