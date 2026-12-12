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
