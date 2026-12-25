#!/usr/bin/env python3
"""The listening look (25 Dec 2026, the owner's picture: one wing behind his head). Usage: listen_from_white.py <his 1024 px picture on white>
Takes the white away, saves hudhud/bird/listen.webp in the frame build_looks.py uses, paints listen_shut.webp (his shut eyes, for the blink)
and prints the two rows of HudhudPicture. build_looks.py leaves this look alone."""
import sys
import cv2
import numpy as np
from PIL import Image, ImageDraw

OUT = 'app/src/main/assets/hudhud/bird'
X0, Y0, SIDE, PX = 35, 9, 942, 560                              # as in build_looks.py
EYES = ((563.0, 368.5, 22.0, 19.5), (643.0, 385.5, 14.0, 17.5))     # middle and half size of each eye, in his picture

a = cv2.imread(sys.argv[1]).astype(np.float32)
white = (a.min(2) > 243).astype(np.uint8)
n, lb, st, _ = cv2.connectedComponentsWithStats(white, connectivity=4)
border = set(np.unique(np.concatenate([lb[0], lb[-1], lb[:, 0], lb[:, -1]])))
bg = np.zeros(white.shape, np.uint8)
for i in range(1, n):
    if i in border or (st[i, 4] > 120 and a[lb == i].min(1).mean() > 251):     # round him, or a gap inside him
        bg[lb == i] = 1
lens = np.zeros_like(bg); lens[355:425, 658:690] = 1             # the far lens stands out past his face
bg[(lens == 1) & (a.min(2) > 228)] = 1
_, l2, s2, _ = cv2.connectedComponentsWithStats(1 - bg)
fg = (l2 == 1 + np.argmax(s2[1:, 4])).astype(np.uint8)
alpha = cv2.GaussianBlur(cv2.erode(fg, cv2.getStructuringElement(cv2.MORPH_ELLIPSE, (5, 5))).astype(np.float32), (0, 0), 0.8)
colour = np.clip((a - (1 - alpha[..., None]) * 255) / np.maximum(alpha[..., None], 0.05), 0, 255)   # no white rim
cut = np.dstack([colour, alpha * 255]).astype(np.float32)


def save(name, pic):
    p = pic.copy(); p[..., :3] *= p[..., 3:] / 255
    f = PX / SIDE
    small = cv2.warpAffine(cv2.GaussianBlur(p, (0, 0), 0.45), np.float32([[f, 0, (0.5 - X0) * f - 0.5], [0, f, (0.5 - Y0) * f - 0.5]]), (PX, PX), flags=cv2.INTER_AREA)
    ys, xs = np.where(small[..., 3] > 3)
    x, y, r, b = max(xs.min() - 1, 0), max(ys.min() - 1, 0), min(xs.max() + 2, PX), min(ys.max() + 2, PX)
    c = small[y:b, x:r]
    c[..., :3] = c[..., :3] / np.maximum(c[..., 3:] / 255, 1e-3)
    Image.fromarray(np.clip(c + 0.5, 0, 255).astype(np.uint8)[..., [2, 1, 0, 3]]).save(f'{OUT}/{name}.webp', quality=84, method=6, alpha_quality=92)
    k = 512 / PX
    print(f'{name.upper()}({x * k:.2f}f, {y * k:.2f}f, {(r - x) * k:.2f}f, {(b - y) * k:.2f}f)')


save('listen', cut)

# his shut eyes: a lid in the colour of the skin round each eye, inside the glasses, with one soft closed line
K = 4
big = Image.new('RGBA', (1024 * K, 1024 * K), (0, 0, 0, 0))
draw = ImageDraw.Draw(big)
for x, y, rx, ry in EYES:
    b, g, r = a[int(y - ry - 7), int(x)]
    skin = tuple(int(c * 0.35 + s * 0.65) for c, s in zip((r, g, b), (208, 150, 90)))
    draw.ellipse(((x - rx) * K, (y - ry) * K, (x + rx) * K, (y + ry) * K), fill=skin + (255,))
    draw.arc(((x - rx * 0.82) * K, (y - ry * 0.75) * K, (x + rx * 0.82) * K, (y + ry * 0.55) * K), 20, 160, fill=(92, 56, 36, 255), width=int(3.2 * K))
lids = np.array(big.resize((1024, 1024), Image.LANCZOS)).astype(np.float32)[..., [2, 1, 0, 3]]
save('listen_shut', lids)
whole = lids[..., 3:] / 255
shut = np.clip(colour * (1 - whole) + lids[..., :3] * whole, 0, 255)
show = np.hstack([colour[300:450, 500:690], shut[300:450, 500:690]]).astype(np.uint8)
cv2.imwrite('/tmp/t/listen_blink.png', cv2.resize(show, None, fx=3, fy=3, interpolation=cv2.INTER_CUBIC))
