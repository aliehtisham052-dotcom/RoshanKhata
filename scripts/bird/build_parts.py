#!/usr/bin/env python3
"""Cuts the bird's parts out of the six drawings the computer's program has (wp33, 23 Dec 2026). Nothing is drawn anew but what a part hides: the side of
the waistcoat under his wing, the eyelids, the white of the eye under the iris. Usage: build_parts.py desktop/src/main/resources/bird <out dir>;
then parts.webp goes to app/src/main/res/drawable-nodpi/hudhud_parts.webp, masks.txt to shared/src/jvmSharedTest/resources/bird/, parts.tsv into HudhudRig.Part.
Writes parts.png (one sheet), parts.webp, and parts.tsv: name, place on the sheet (x y w h), place on the 512 drawing (x y)."""
import os, sys
import numpy as np
import cv2
from PIL import Image, ImageDraw

res, out = sys.argv[1], sys.argv[2]
os.makedirs(out, exist_ok=True)
def load(n): return np.array(Image.open(os.path.join(res, f"hudhud_{n}.webp")).convert("RGBA")).astype(np.float32)
H = W = 512
Y, X = np.mgrid[0:H, 0:W].astype(np.float32)

def clean(im, eyes):
    """The drawings were cut out against white: a pale line runs round them, and white is left between the feathers. The outermost colour is taken
    from just inside, and what is white and not an eye goes. Seen on black it is what makes a cut-out look cut out."""
    rgb, a = im[..., :3].copy(), im[..., 3].copy()
    low, high = rgb.min(-1), rgb.max(-1)
    pale = np.clip((low - 176) / 40, 0, 1) * np.clip((62 - (high - low)) / 24, 0, 1)
    away = np.ones((H, W), np.float32)
    for x0, y0, x1, y1 in eyes: away[y0:y1, x0:x1] = 0
    feet = Y > 470
    a = a * (1 - pale * away * ~feet)
    solid = (a > 235).astype(np.uint8)
    core = cv2.erode(solid, np.ones((3, 3), np.uint8), iterations=2)
    known = core.astype(np.float32); col = rgb * known[..., None]
    for _ in range(9):
        k = cv2.blur(known, (3, 3)); c = cv2.blur(col, (3, 3)); new = (k > 0.01) & (known == 0)
        col[new] = c[new] / k[new][:, None]; known[new] = 1
    lum = lambda c: c @ np.array([0.3, 0.59, 0.11], np.float32)
    edge = (core == 0) & (known > 0)
    more = np.clip((lum(rgb) - lum(col) - 4) / 14, 0, 1) * edge
    more = np.maximum(more, (a < 235) * edge)
    more[away == 0] = 0
    rgb = rgb * (1 - more[..., None]) + col * more[..., None]
    a = np.clip((a - 38) / 205, 0, 1) * 255
    return np.dstack([rgb, a]).astype(np.float32)

idle = clean(load("idle"), [(240, 154, 270, 180), (294, 154, 309, 178)])
talk = clean(load("talking"), [(240, 168, 306, 196)])
alert, happy = clean(load("alert"), []), clean(load("happy"), [])

def bleed(im, r=6):
    """Colour carried a little past the edge, so that a warped edge never samples black."""
    a = im[..., 3]
    known = (a > 200).astype(np.uint8)
    rgb = im[..., :3].copy()
    for _ in range(r):
        k = cv2.blur(known.astype(np.float32), (3, 3), borderType=cv2.BORDER_CONSTANT)
        s = cv2.blur(rgb * known[..., None], (3, 3), borderType=cv2.BORDER_CONSTANT)
        new = (k > 0.01) & (known == 0)
        rgb[new] = s[new] / k[new][:, None]
        known[new] = 1
    o = im.copy()
    o[..., :3] = np.where((a <= 8)[..., None], rgb, im[..., :3])
    return o

def poly(*pts, soft=0.0, grow=0):
    s = 4
    m = Image.new("L", (W * s, H * s), 0)
    ImageDraw.Draw(m).polygon([(x * s, y * s) for x, y in pts], fill=255)
    m = np.array(m.resize((W, H), Image.BOX)).astype(np.float32) / 255
    if grow: m = cv2.dilate(m, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (2 * grow + 1,) * 2))
    if soft: m = cv2.GaussianBlur(m, (0, 0), soft)
    return m

def cut(src, m, dx=0, dy=0):
    o = src.copy(); o[..., 3] *= m
    if dx or dy: o = np.roll(o, (dy, dx), (0, 1))
    return o

parts = []
def add(name, im, pad=3):
    ys, xs = np.where(im[..., 3] > 2)
    x0, y0, x1, y1 = max(xs.min() - pad, 0), max(ys.min() - pad, 0), min(xs.max() + 1 + pad, W), min(ys.max() + 1 + pad, H)
    parts.append((name, int(x0), int(y0), bleed(im)[y0:y1, x0:x1].clip(0, 255).astype(np.uint8)))

r, g, b, a = [idle[..., k] for k in range(4)]

# ---- the crest: ten feathers from the back of the head to the front, each under the next
B = [  # the edge between one feather and the next, from the outside to its root
    [(196, 162), (203, 157), (219, 156)],
    [(180, 147), (188, 144.5), (214, 147)],
    [(172, 114.5), (182, 115.5), (200, 122), (222, 131)],
    [(188, 95), (196, 98), (212, 108), (232, 119)],
    [(189, 74), (196, 76), (214, 91), (236, 113)],
    [(210, 63), (214, 68), (228, 90), (243, 115)],
    [(236, 50), (243, 66), (250, 92), (256, 108)],
    [(265, 44), (267, 60), (268, 88), (270, 108)],
    [(292, 60), (291, 74), (291, 95), (290, 114)],
]
ROOT = (266, 145)
out_ = lambda p: (ROOT[0] + (p[0] - ROOT[0]) * 1.6, ROOT[1] + (p[1] - ROOT[1]) * 1.6)
TUFTS = [(219, 166), (212, 161), (210, 156), (211, 148), (213, 143), (219, 142), (218, 134), (222, 131), (221, 122), (226, 119), (232, 121),
         (232, 112), (237, 110), (243, 114), (247, 113), (246, 108), (250, 105), (255, 108), (259, 113), (260, 106), (265, 103), (271, 107),
         (275, 115), (277, 113), (282, 109), (289, 108), (292, 114), (293, 125), (294, 133), (297, 139)]
crown = poly(*TUFTS, (512, 139), (512, 512), (0, 512), (0, 185), (205, 185), (213, 170))
edges = [[(150, 215), (205, 185), (222, 168)]] + B + [[(345, 60), (330, 110), (300, 142)]]
under = cv2.dilate((1 - crown), cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (21, 21)))
for i in range(10):
    lo, hi = edges[i], edges[i + 1]
    m = poly(out_(lo[0]), *lo, ROOT, *hi[::-1], out_(hi[0]))
    if i < 9:   # it goes on a little under the next, so no light shows between them
        nx = edges[i + 2]
        m = np.maximum(m, (np.hypot(X - ROOT[0], Y - ROOT[1]) < 84) * poly(out_(lo[0]), *lo, ROOT, *hi[::-1], out_(hi[0]), grow=3) * poly(out_(hi[0]), *hi, ROOT, *nx[::-1], out_(nx[0])))
    if i == 9: m = m * poly((280, 0), (400, 0), (400, 90), (315, 116), (307, 129), (295, 141), (270, 150), (262, 100), soft=0.6)
    add(f"crest{i}", cut(idle, m * under))

# ---- the wing on his right side, folded; it can come across his chest
WING = [(214, 279), (217, 274), (226, 270.5), (236, 273), (245, 283), (249.5, 294), (249.5, 311), (246.5, 325), (242, 341), (235, 356), (226, 370), (215, 381),
        (206, 387), (199, 394.5), (192, 400.5), (182, 407), (171, 416), (150, 424), (140, 380), (175, 300), (205, 280)]
wing = poly(*WING)
add("near", cut(idle, wing))

# ---- the wing on his left: folded (what shows of it) and open (from the speaking drawing)
tan = np.clip((r - g - 2) / 14, 0, 1) * poly((309, 272), (335, 285), (335, 345), (312, 392), (299, 384), (306, 360), (312, 330), (313, 300))
def carried(im, zone):
    """Its own colour goes on under the waistcoat, so that it may turn without a gap."""
    tight = im.copy(); tight[cv2.dilate((im[..., 3] < 200).astype(np.uint8), np.ones((3, 3), np.uint8)) > 0, 3] = 0
    fill = cv2.GaussianBlur(bleed(tight, 34)[..., :3], (0, 0), 1.5)
    need = (zone > 0.02) & (im[..., 3] < 254) & (X < 320)
    o = im.copy(); ia = im[..., 3:] / 255
    o[need, :3] = (im[..., :3] * ia + fill * (1 - ia))[need]; o[need, 3] = np.maximum(im[..., 3], 255 * zone)[need]
    return o
fold = cut(idle, tan)
add("fold", carried(fold, poly((300, 285), (320, 285), (322, 300), (318, 340), (308, 372), (303, 380), (296, 370), (300, 330))))
OPEN = [(312, 297), (320, 296), (340, 285), (370, 225), (450, 225), (450, 385), (322, 385), (308, 372), (308, 366), (314, 352), (316, 325), (314.5, 305)]
add("far", carried(cut(talk, poly(*OPEN), 0, -12), poly((296, 288), (316, 286), (322, 330), (314, 352), (298, 346), (292, 318))))

# ---- both wings raised (from the glad drawing, brought to his own size)
def glad(m, dx):
    o = happy.copy(); o[..., 3] *= m
    pm = o.copy(); pm[..., :3] *= pm[..., 3:] / 255
    k = 1.19; M = np.float32([[k, 0, dx - 271 * k], [0, k, 285 - 302 * k]])
    w = cv2.warpAffine(pm, M, (W, H), flags=cv2.INTER_CUBIC, borderValue=0).clip(0, 255)
    w[..., :3] = np.where(w[..., 3:] > 2, w[..., :3] * 255 / np.maximum(w[..., 3:], 1), 0).clip(0, 255)
    return w
GLAD_L = [(80, 120), (142, 135), (172, 205), (200, 232), (220, 262), (240, 281), (247, 283.5), (254, 289), (258.5, 297), (259, 308), (257, 319), (253, 328), (248, 332.5), (241, 335), (234, 336.5),
          (230, 340), (224, 347), (215, 354), (180, 352), (90, 300)]
GLAD_R = [(319, 279), (328, 272), (350, 225), (375, 125), (430, 125), (430, 330), (350, 348), (328, 346), (326, 330), (327.5, 318), (326, 302), (323, 290)]
add("gladl", glad(poly(*GLAD_L), 258))
add("gladr", carried(glad(poly(*GLAD_R), 251), poly((300, 290), (315, 285), (322, 292), (320, 318), (306, 318), (300, 296)), ))

# ---- the crest lying down (from the drawing of a warning), with the crown it lies on
FLAT = [(60, 100), (300, 100), (300, 138), (291, 141), (280, 144), (268, 141), (258, 140), (246, 143), (237, 149), (230, 158), (222, 168), (214, 171), (190, 190), (60, 190)]
flat = cut(alert, poly(*FLAT, soft=1.3), -1, -4)
add("flat", flat)

# ---- the beak
UPPER = [(254, 185), (258, 187.5), (266, 189.2), (274, 190.4), (284, 190), (294, 189.2), (304, 189), (312, 190.3), (318, 193), (322, 196.5), (330, 199), (362, 212), (364, 198), (340, 178),
         (318, 175.5), (306, 173.5), (298, 175), (292, 172), (287, 169), (283, 170), (278, 176), (272, 181.5), (264, 184.5)]
add("beak", cut(idle, poly(*UPPER)))
MOUTH = [(255.5, 200.5), (266, 202.7), (276, 202.4), (286, 200.8), (298, 199), (303, 200.5), (296, 206.5), (301, 211), (311, 218), (320, 224), (330, 230), (329, 233), (322, 232),
         (312, 227), (304, 223.5), (298, 222.3), (290, 224), (282, 223), (274, 217.5), (266, 211)]
add("mouth", cut(talk, poly(*MOUTH, grow=1), -1, -14), pad=2)

# ---- the eyes: white, iris, lids; the head has two openings over them
E1 = [(249, 158.6), (253, 157), (258, 156.6), (263, 158), (266.5, 161.5), (268, 167), (267, 172), (264.5, 175.4), (260, 177), (254, 175.8), (249.5, 172.5), (246.6, 168), (246.3, 163)]
E1b = [(242, 166.5), (244.2, 165), (244.6, 169), (245.6, 173), (243.5, 174), (242, 171)]
E2 = [(298.2, 161.5), (301, 158), (303.5, 157.4), (306, 160), (307.6, 164.5), (307.4, 169), (305.6, 173.4), (303, 175.4), (300.6, 174.8), (298, 172), (297, 167)]
hole = np.clip(poly(*E1) + poly(*E1b) + poly(*E2), 0, 1)
rr = np.hypot(X - 262, Y - 165)
gold = np.clip((r - b - 70) / 40, 0, 1) * np.clip((r - 150) / 30, 0, 1) * (rr > 16.2) * (rr < 20)
keep = 1 - hole * (1 - gold)

def white(cx, cy, rx, ry):
    o = np.zeros((H, W, 4), np.float32)
    d = np.hypot((X - cx) / rx, (Y - cy) / ry)
    shade = np.clip(1.0 - 0.26 * np.clip(d, 0, 1.2) ** 2.4 - 0.22 * np.clip((162 - Y) / 6, 0, 1), 0.4, 1)
    o[..., :3] = np.array([240, 237, 236], np.float32) * shade[..., None]
    o[..., 3] = 255 * np.clip((1.25 - d) * 6, 0, 1)
    return o
add("white1", white(256, 167, 14, 11.5))
add("white2", white(302.4, 166.5, 4.9, 9.4))
ic, ir = (256.8, 167.6), 9.0
iris = idle.copy()
iris[..., 3] = 255 * np.clip((ir - np.hypot(X - ic[0], Y - ic[1])) * 1.2 + 0.5, 0, 1)
add("iris1", iris, pad=2)
i2 = np.zeros_like(iris); i2[156:179, 293:308] = cv2.resize(iris[155:180, 244:269], (15, 23), interpolation=cv2.INTER_AREA)
add("iris2", i2, pad=1)

def lid(name, w, h, lash, top, low):
    t = (np.arange(h) / (h - 1))[:, None, None]
    o = np.zeros((h, w, 4), np.float32)
    o[..., :3] = np.array(top) * (1 - t) + np.array(low) * t
    if lash:
        o[h - 4:h - 2, :, :3] = np.array(low) * 0.45 + np.array([40, 24, 18]) * 0.55
        o[h - 2:, :, :3] = [40, 24, 18]
    o[..., 3] = 255
    parts.append((name, 0, 0, o.clip(0, 255).astype(np.uint8)))
skin = idle[150:154, 256:270, :3].reshape(-1, 3).mean(0); low = idle[180:182, 258:268, :3].reshape(-1, 3).mean(0)
lid("lid", 28, 24, True, skin * 0.92, skin * 1.12)
lid("under", 28, 12, False, low * 0.86, low)

# ---- all the rest: feet, legs, tail, waistcoat, neck, head and spectacles in one piece, so there is no seam at the neck
body = idle.copy()
body[..., 3] *= np.where(Y < 186, crown, 1.0) * keep * (1 - np.clip(tan, 0, 1))
sil = lambda y: np.interp(y, [268, 274, 285, 300, 330, 360, 378, 395, 408], [226, 217, 210, 206, 203, 202, 202, 203, 208])
hem = lambda x: np.interp(x, [195, 214, 226], [374, 381.5, 385])
edge = lambda y: np.interp(y, [268, 283, 294, 311, 325, 341, 356, 370, 381, 387, 394, 412], [241, 247, 252, 252.5, 249.5, 245, 238.5, 229.5, 219, 211, 204, 196])
glad_side = glad((Y > 341) * (happy[..., 1] > happy[..., 0] + 6).astype(np.float32), 258)
under_ = body.copy(); under_[..., 3] = body[..., 3] * (1 - wing)
fillc = np.zeros_like(body)
for y in range(268, 408):
    x0, e = float(sil(y)), float(edge(y))
    for x in range(int(x0) - 1, int(e) + 2):
        w = np.clip(x - x0 + 0.5, 0, 1) * np.clip(e + 1 - x, 0, 1)
        t = np.clip((x - x0) / 26, 0, 1)
        if y < hem(x):
            sx = int(min(e + 3 + (e - x) * 0.35, 280)); c = idle[y, sx, :3] * (0.50 + 0.42 * t ** 0.8)
        else:
            c = idle[min(y, 405), max(int(e + 5 + (e - x) * 0.3), 216), :3] * (0.62 + 0.34 * t)
        fillc[y, x, :3] = c; fillc[y, x, 3] = 255 * w
sm = cv2.GaussianBlur(fillc * np.concatenate([fillc[..., 3:] / 255] * 3 + [np.ones((H, W, 1))], 2), (0, 0), 1.2)
wt = np.maximum(sm[..., 3:] / 255, 1e-3); fillc[..., :3] = sm[..., :3] / wt
gs = cv2.erode(glad_side[..., 3], np.ones((3, 3))) / 255 * np.clip((Y - 335) / 14, 0, 1) * np.clip((edge(Y[:, 0])[:, None] + 2 - X) / 5, 0, 1)
gs = gs[..., None]; fillc[..., :3] = fillc[..., :3] * (1 - gs) + glad_side[..., :3] * gs
ua, fa = under_[..., 3:] / 255, fillc[..., 3:] / 255 * (wing > 0).astype(np.float32)[..., None]
A = ua + fa * (1 - ua)
body[..., :3] = np.where(A > 0.01, (under_[..., :3] * ua + fillc[..., :3] * fa * (1 - ua)) / np.maximum(A, 0.01), body[..., :3])
body[..., 3] = A[..., 0] * 255
past = np.interp(Y, [280, 300, 320, 340, 360, 380, 392], [313, 316.5, 317, 315.5, 310, 303, 299])
body[..., 3] *= 1 - ((Y > 280) & (Y < 392)) * np.clip(X - past, 0, 1)
add("body", body)

# ---- one sheet
parts.sort(key=lambda p: -p[3].shape[0])
SW = 620; free = []; place = []
x = y = row = 0
for n, ox, oy, im in parts:
    h, w = im.shape[:2]
    if x + w > SW: x = 0; y += row + 1; row = 0
    place.append((n, x, y, w, h, ox, oy)); x += w + 1; row = max(row, h)
sheet = np.zeros((y + row, SW, 4), np.uint8)
for (n, sx, sy, w, h, ox, oy), p in zip(place, parts): sheet[sy:sy + h, sx:sx + w] = p[3]
Image.fromarray(sheet).save(os.path.join(out, "parts.png"))
Image.fromarray(sheet).save(os.path.join(out, "parts.webp"), quality=90, method=6, alpha_quality=100)
with open(os.path.join(out, "parts.tsv"), "w") as f:
    for p in sorted(place): f.write("\t".join(map(str, p)) + "\n")
# where each part is not see-through, at half size, four spots to a letter: HudhudWingsDrawnTest draws him from it without a picture
with open(os.path.join(out, "masks.txt"), "w") as f:
    for (n, sx, sy, w, h, ox, oy), p in zip(place, parts):
        m = p[3][..., 3].astype(np.float32)
        m = np.pad(m, ((0, h % 2), (0, w % 2))); m = m.reshape(m.shape[0] // 2, 2, m.shape[1] // 2, 2).mean((1, 3)) > 110
        m = np.pad(m, ((0, 0), (0, -m.shape[1] % 4)))
        f.write(n + " " + " ".join("".join("%x" % int("".join("01"[int(b)] for b in r[i:i + 4]), 2) for i in range(0, len(r), 4)) for r in m) + "\n")
print("sheet", sheet.shape, "webp", os.path.getsize(os.path.join(out, "parts.webp")), "bitmap bytes of the parts", sum(p[3] * p[4] * 4 for p in place))
