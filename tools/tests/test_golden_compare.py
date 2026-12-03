import os, sys, unittest
sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), '..'))
import golden_compare as gc

# Sharma, Wu, Dalal 2005 보충 데이터 (Lab1, Lab2, ΔE00)
SHARMA = [
    ((50.0000, 2.6772, -79.7751), (50.0000, 0.0000, -82.7485), 2.0425),
    ((50.0000, 3.1571, -77.2803), (50.0000, 0.0000, -82.7485), 2.8615),
    ((50.0000, 2.8361, -74.0200), (50.0000, 0.0000, -82.7485), 3.4412),
    ((50.0000, -1.3802, -84.2814), (50.0000, 0.0000, -82.7485), 1.0000),
    ((50.0000, -1.1848, -84.8006), (50.0000, 0.0000, -82.7485), 1.0000),
    ((50.0000, -0.9009, -85.5211), (50.0000, 0.0000, -82.7485), 1.0000),
    ((50.0000, 0.0000, 0.0000), (50.0000, -1.0000, 2.0000), 2.3669),
    ((50.0000, -1.0000, 2.0000), (50.0000, 0.0000, 0.0000), 2.3669),
    ((50.0000, 2.4900, -0.0010), (50.0000, -2.4900, 0.0009), 7.1792),
    ((50.0000, 2.4900, -0.0010), (50.0000, -2.4900, 0.0011), 7.2195),
    ((50.0000, 2.5000, 0.0000), (50.0000, 0.0000, -2.5000), 4.3065),
    ((50.0000, 2.5000, 0.0000), (73.0000, 25.0000, -18.0000), 27.1492),
    ((50.0000, 2.5000, 0.0000), (61.0000, -5.0000, 29.0000), 22.8977),
    ((50.0000, 2.5000, 0.0000), (56.0000, -27.0000, -3.0000), 31.9030),
    ((50.0000, 2.5000, 0.0000), (58.0000, 24.0000, 15.0000), 19.4535),
    ((60.2574, -34.0099, 36.2677), (60.4626, -34.1751, 39.4387), 1.2644),
    ((63.0109, -31.0961, -5.8663), (62.8187, -29.7946, -4.0864), 1.2630),
    ((61.2901, 3.7196, -5.3901), (61.4292, 2.2480, -4.9620), 1.8731),
    ((2.0776, 0.0795, -1.1350), (0.9033, -0.0636, -0.5514), 0.9082),
    ((90.8027, -2.0831, 1.4410), (91.1528, -1.6435, 0.0447), 1.4441),
    ((90.9257, -0.5406, -0.9208), (88.6381, -0.8985, -0.7239), 1.5381),
]


class DeltaE00(unittest.TestCase):
    def test_sharma_vectors(self):
        for l1, l2, want in SHARMA:
            self.assertAlmostEqual(gc.delta_e00(l1, l2), want, places=4, msg=f'{l1} {l2}')

    def test_identity_and_srgb_lab(self):
        self.assertEqual(gc.delta_e00((50, 10, 10), (50, 10, 10)), 0)
        L, a, b = gc.srgb_to_lab(255, 255, 255)
        self.assertAlmostEqual(L, 100, places=1); self.assertAlmostEqual(a, 0, delta=.05); self.assertAlmostEqual(b, 0, delta=.05)
        self.assertAlmostEqual(gc.srgb_to_lab(0, 0, 0)[0], 0, places=3)


def synth(w, h, rect, fg=(200, 30, 30, 255), bg=(240, 240, 240, 255)):
    x0, y0, x1, y1 = rect
    return [[fg if x0 <= x < x1 and y0 <= y < y1 else bg for x in range(w)] for y in range(h)]


class Bbox(unittest.TestCase):
    def test_opaque_rect(self):
        self.assertEqual(gc.detect_bbox(synth(40, 30, (8, 5, 31, 20))), (8, 5, 31, 20))

    def test_alpha_only_edge(self):
        pix = synth(20, 20, (5, 5, 15, 15), fg=(240, 240, 240, 120), bg=(240, 240, 240, 0))
        self.assertEqual(gc.detect_bbox(pix), (5, 5, 15, 15))

    def test_below_threshold_and_empty(self):
        self.assertIsNone(gc.detect_bbox(synth(10, 10, (3, 3, 7, 7), fg=(235, 240, 240, 255))))

    def test_compare_element_shift_and_mask(self):
        d = 3

        def img(rect, txt=None):
            rows = synth(60 * d, 40 * d, tuple(v * d for v in rect))
            if txt:
                for y in range(txt[1] * d, txt[3] * d):
                    for x in range(txt[0] * d, txt[2] * d): rows[y][x] = (0, 0, 0, 255)
            return (60 * d, 40 * d, 4, [bytearray(b for p in r for b in p) for r in rows])
        el = {'id': 'b', 'kind': 'button', 'frame': [10, 8, 40, 24], 'text': True, 'textFrames': [[20, 14, 20, 10]]}
        ours, nat = img((10, 8, 50, 32), (22, 16, 38, 22)), img((10, 8, 50, 32), (24, 17, 36, 23))
        r = gc.compare_element(el, ours, nat, d)
        self.assertAlmostEqual(r['de_max'], 0, places=6)
        self.assertEqual(r['bbox_d'], (0, 0, 0, 0))
        r = gc.compare_element(el, img((11, 8, 50, 32)), nat, d)
        self.assertAlmostEqual(r['bbox_d'][0], 1.0); self.assertAlmostEqual(r['bbox_d'][2], -1.0)


if __name__ == '__main__':
    unittest.main()
