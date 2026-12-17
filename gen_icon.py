import math, os, struct, zlib
S = 432
def rgb(h): return [int(h[i:i+2], 16) for i in (0, 2, 4)]
def over(p, c, a):
    for k in range(3): p[k] += (c[k] - p[k]) * a
img = []
top, bottom, violet = rgb('24232C'), rgb('050507'), rgb('7A4DFF')
for y in range(S):
    for x in range(S):
        t = max(0, min(1, ((x - 72) * 176 + (y - 72) * 288) / (176.0 ** 2 + 288 ** 2)))
        p = [top[k] + (bottom[k] - top[k]) * t for k in range(3)]
        g = math.hypot(x - 216, y - 224) / 136
        if g < 1:
            over(p, violet, .5 - .25 * g / .55 if g < .55 else .25 * (1 - g) / .45)
        img.append(p)
def dot(x, y, r, c, alpha):
    x, y, r = 72 + x * .96, 72 + y * .96, r * .96
    for j in range(int(y - r - 1), int(y + r + 2)):
        for i in range(int(x - r - 1), int(x + r + 2)):
            cover = max(0, min(1, r + .5 - math.hypot(i + .5 - x, j + .5 - y)))
            if cover: over(img[j * S + i], c, alpha(math.hypot(i + .5 - x, j + .5 - y) / r) * cover)
colors = [rgb('5CF2FF'), rgb('B28CFF'), rgb('FF6FC0')]
for arm in range(5):
    for n in range(2, 20):
        t = n / 19; a = arm * 2 * math.pi / 5 + t * 2.8; r = 18 + 104 * t
        x, y = 150 + r * math.cos(a), 150 + r * math.sin(a)
        size = 9 * (1 - t) + 2.5; c = colors[arm % 3]; o = 1 - t * .45
        dot(x, y, size * 2, c, lambda d, o=o: .16 * o)
        dot(x, y, size, c, lambda d, o=o: o)
dot(150, 150, 34, [255] * 3, lambda d: max(0, min(1, 1 - (d - .0) * .67 if d < .45 else .7 * (1 - d) / .55)))
dot(150, 150, 16, [255] * 3, lambda d: 1)
raw = b''.join(b'\0' + bytes(int(round(v)) for p in img[y * S:(y + 1) * S] for v in p) for y in range(S))
def chunk(k, d): return struct.pack('>I', len(d)) + k + d + struct.pack('>I', zlib.crc32(k + d))
os.makedirs('res/drawable-xxxhdpi', exist_ok=True)
open('res/drawable-xxxhdpi/flux_art.png', 'wb').write(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', S, S, 8, 2, 0, 0, 0)) + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b''))

# ---- صور معاينة الودجات (تظهر في قائمة أدوات الشاشة الرئيسية بدل الصفحة البيضاء) ----
def _new(W, H): return [[0.0, 0.0, 0.0, 0.0] for _ in range(W * H)]
def _blend(px, c, a):
    if a <= 0: return
    a = min(1.0, a); da = px[3]; oa = a + da * (1 - a)
    for k in range(3): px[k] = (c[k] * a + px[k] * da * (1 - a)) / oa
    px[3] = oa
def _col(c, x, y): return c(x, y) if callable(c) else c
def _rr(img, W, H, x0, y0, x1, y1, rad, c, a):
    for y in range(max(0, int(y0) - 1), min(H, int(y1) + 2)):
        for x in range(max(0, int(x0) - 1), min(W, int(x1) + 2)):
            dx = max(x0 + rad - (x + .5), (x + .5) - (x1 - rad), 0); dy = max(y0 + rad - (y + .5), (y + .5) - (y1 - rad), 0)
            cv = max(0, min(1, .5 - (math.hypot(dx, dy) - rad)))
            if cv: _blend(img[y * W + x], _col(c, x, y), a * cv)
def _circ(img, W, H, cx, cy, r, c, a):
    _rr(img, W, H, cx - r, cy - r, cx + r, cy + r, r, c, a)
def _ring(img, W, H, cx, cy, r, wd, c, a):
    for y in range(max(0, int(cy - r - wd) - 1), min(H, int(cy + r + wd) + 2)):
        for x in range(max(0, int(cx - r - wd) - 1), min(W, int(cx + r + wd) + 2)):
            cv = max(0, min(1, wd / 2 + .5 - abs(math.hypot(x + .5 - cx, y + .5 - cy) - r)))
            if cv: _blend(img[y * W + x], _col(c, x, y), a * cv)
def _ell(img, W, H, cx, cy, ea, eb, rot, c, a):
    cs, sn = math.cos(math.radians(rot)), math.sin(math.radians(rot)); m = max(ea, eb) + 2
    for y in range(max(0, int(cy - m)), min(H, int(cy + m) + 1)):
        for x in range(max(0, int(cx - m)), min(W, int(cx + m) + 1)):
            u = (x + .5 - cx) * cs + (y + .5 - cy) * sn; v = -(x + .5 - cx) * sn + (y + .5 - cy) * cs
            val = math.hypot(u / ea, v / eb); cv = max(0, min(1, (1 - val) * min(ea, eb) + .5))
            if cv: _blend(img[y * W + x], c, a * cv)
def _save(path, W, H, img):
    raw = b''.join(b'\0' + bytes(int(round(v)) if i < 3 else int(round(v * 255)) for p in img[y * W:(y + 1) * W] for i, v in enumerate(p)) for y in range(H))
    os.makedirs(os.path.dirname(path), exist_ok=True)
    open(path, 'wb').write(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', W, H, 8, 6, 0, 0, 0)) + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b''))
def _glass(img, W, H, x0, y0, x1, y1, rad):
    _rr(img, W, H, x0, y0, x1, y1, rad, (255, 255, 255), .5)
    _rr(img, W, H, x0 + 1.6, y0 + 1.6, x1 - 1.6, y1 - 1.6, rad - 1.6,
        lambda x, y: [58 + (21 - 58) * (y - y0) / (y1 - y0), 74 + (26 - 74) * (y - y0) / (y1 - y0), 140 + (58 - 140) * (y - y0) / (y1 - y0)], .86)
    _rr(img, W, H, x0 + 8, y0 + 6, x1 - 8, y0 + (y1 - y0) * .42, rad * .7, (255, 255, 255), .12)

# الكرة
S = 288; img = _new(S, S); cx = cy = S / 2; r = S * .45
stops = [(0, (255, 255, 255)), (.28, (159, 232, 255)), (1, (61, 123, 255))]
def gcol(x, y):
    t = min(1, math.hypot(x - (cx - r * .35), y - (cy - r * .45)) / (r * 1.5))
    for i in range(2):
        t0, c0 = stops[i]; t1, c1 = stops[i + 1]
        if t <= t1: u = (t - t0) / (t1 - t0); return [c0[k] + (c1[k] - c0[k]) * u for k in range(3)]
    return stops[-1][1]
_circ(img, S, S, cx, cy, r, gcol, 1); _ring(img, S, S, cx, cy, r, S * .012, (255, 255, 255), .4)
_ell(img, S, S, cx - r * .42, cy - r * .55, r * .2, r * .12, -30, (255, 255, 255), .6)
ex, ey = r * .34, cy - r * .04
for sx in (-1, 1):
    _ell(img, S, S, cx + sx * ex, ey, S * .04, S * .06, 0, (42, 35, 80), 1)
    _circ(img, S, S, cx + sx * ex + S * .012, ey - S * .025, S * .014, (255, 255, 255), 1)
for dg in range(20, 161):
    _circ(img, S, S, cx + S * .07 * math.cos(math.radians(dg)), ey + S * .08 + S * .05 * math.sin(math.radians(dg)), S * .01, (42, 35, 80), 1)
_save('res/drawable-nodpi/ball_preview.png', S, S, img)

# الساعة
W, H = 400, 190; img = _new(W, H); _glass(img, W, H, 4, 4, W - 4, H - 4, 36)
SEG = {'0': 'abcdef', '1': 'bc', '2': 'abdeg', '3': 'abcdg', '4': 'bcfg', '5': 'acdfg', '6': 'acdefg', '7': 'abc', '8': 'abcdefg', '9': 'abcdfg'}
def digit(x, y, w, h, t, ch):
    R = {'a': (x + t * .6, y, x + w - t * .6, y + t), 'g': (x + t * .6, y + h / 2 - t / 2, x + w - t * .6, y + h / 2 + t / 2), 'd': (x + t * .6, y + h - t, x + w - t * .6, y + h),
         'f': (x, y + t * .6, x + t, y + h / 2 - t * .1), 'b': (x + w - t, y + t * .6, x + w, y + h / 2 - t * .1),
         'e': (x, y + h / 2 + t * .1, x + t, y + h - t * .6), 'c': (x + w - t, y + h / 2 + t * .1, x + w, y + h - t * .6)}
    for s in SEG[ch]: _rr(img, W, H, *R[s], t / 2, (214, 214, 224), .92)
for i, chx in enumerate('1009'): digit(62 + i * 62 + (26 if i > 1 else 0), 34, 46, 84, 10, chx)
_circ(img, W, H, 200, 62, 5, (214, 214, 224), .92); _circ(img, W, H, 200, 92, 5, (214, 214, 224), .92)
_rr(img, W, H, 120, 140, 280, 152, 6, (178, 140, 255), .85)
_save('res/drawable-nodpi/clock_preview.png', W, H, img)

# البحث
W, H = 400, 84; img = _new(W, H); _glass(img, W, H, 3, 3, W - 3, H - 3, 39)
_ring(img, W, H, 56, 42, 15, 5, (92, 242, 255), .95); _circ(img, W, H, 56, 42, 4, (255, 255, 255), .95)
_rr(img, W, H, 338, 24, 354, 52, 8, (255, 255, 255), .92); _rr(img, W, H, 330, 58, 362, 62, 2, (255, 255, 255), .7)
_save('res/drawable-nodpi/search_preview.png', W, H, img)
