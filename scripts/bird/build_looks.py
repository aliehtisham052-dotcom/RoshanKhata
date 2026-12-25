#!/usr/bin/env python3
"""The bird's looks for the app: whole pictures, never parts. Usage: build_looks.py <dir of cut-out 1024 px pictures> <out dir>
Each picture is cut to what is drawn, made 560 px to the side of the frame, and saved as hudhud/bird/<name>.webp; its place in the 512 x 512
drawing goes to looks.tsv (name, x, y, w, h), which HudhudPicture's rows are copied from (HudhudPictureTest holds them to the files).
The listening look is made by listen_from_white.py, not here."""
import os, sys
import cv2
import numpy as np
from PIL import Image

SRC, OUT = sys.argv[1], sys.argv[2]
X0, Y0, SIDE, PX = 35, 9, 942, 560          # the frame: the level wings from tip to tip, and his feet
NAMES = dict(stand='0_khara', salaam='1_salaam', read='2_parhna', count='3_ginna', puzzled='4_puzzled', bye='6_khudahafiz', glad='7_khush',
             ponder='8_sochna', show='13_dikhana_band', warn='15_khabardar', soft='16_hamdardi', lift='18a_uthe', lifted='18b_uthe',
             turned='19_murte', half='14_par_aadhe', level='17_par_seedhe', front='20_saamne', side='21_side', back='22_peeche', behind='23_peeche_tirchha')


def load(n):
    a = cv2.imread(f'{SRC}/{n}.png', -1).astype(np.float32)
    a[..., :3] *= a[..., 3:] / 255          # the colours weighted by how clear they are: no light rim when it is made smaller
    return a


def save(name, a, rows):
    f = PX / SIDE
    small = cv2.warpAffine(cv2.GaussianBlur(a, (0, 0), 0.45), np.float32([[f, 0, (0.5 - X0) * f - 0.5], [0, f, (0.5 - Y0) * f - 0.5]]), (PX, PX), flags=cv2.INTER_AREA)
    ys, xs = np.where(small[..., 3] > 3)
    x, y, r, b = max(xs.min() - 1, 0), max(ys.min() - 1, 0), min(xs.max() + 2, PX), min(ys.max() + 2, PX)
    c = small[y:b, x:r]
    c[..., :3] = c[..., :3] / np.maximum(c[..., 3:] / 255, 1e-3)
    c = np.clip(c + 0.5, 0, 255).astype(np.uint8)
    Image.fromarray(c[..., [2, 1, 0, 3]]).save(f'{OUT}/{name}.webp', quality=84, method=6, alpha_quality=92)
    k = 512 / PX
    rows.append(f'{name}\t{x * k:.2f}\t{y * k:.2f}\t{(r - x) * k:.2f}\t{(b - y) * k:.2f}')


def patch(of, base, box, turn=None):
    """What [of] has and [base] has not, inside [box], with a soft edge; [turn]: moved and turned with another head."""
    a, b = load(of), load(base)
    d = (np.abs(a - b).max(2) > 14).astype(np.uint8)
    m = np.zeros_like(d); x, y, r, t = box; m[y:t, x:r] = d[y:t, x:r]
    m = cv2.dilate(cv2.morphologyEx(m, cv2.MORPH_CLOSE, np.ones((13, 13), np.uint8)), np.ones((7, 7), np.uint8))
    a = a * cv2.GaussianBlur(m.astype(np.float32), (0, 0), 2.2)[..., None]
    return a if turn is None else cv2.warpAffine(a, turn, (1024, 1024), flags=cv2.INTER_LANCZOS4)


SOFT = (7.3, 1.009, 56.4, -57.8)
SALAAM = (14.9, 0.992, 141.1, -101.2)


def horn(a):
    """Where the beak is, by its colour: dark and purple, no orange feather and no gold wire."""
    c = a[..., :3] / np.maximum(a[..., 3:] / 255, 1e-3)
    blue, green, red = c[..., 0], c[..., 1], c[..., 2]
    return ((a[..., 3] > 20) & (red - blue < 62) & (red < 215) & (blue > green - 12) & (red > green - 4)).astype(np.uint8)


def beaked(head, of, turn, box):
    """[head] with the beak of the picture [of] in the place of its own."""
    straight = load(of)
    m = horn(straight); keep = np.zeros_like(m); x, y, r, t = box; keep[340:t + 6, x - 20:r + 10] = m[340:t + 6, x - 20:r + 10]
    n, lb, st, _ = cv2.connectedComponentsWithStats(keep); keep = (lb == 1 + np.argmax(st[1:, 4])).astype(np.uint8)
    keep = cv2.morphologyEx(keep, cv2.MORPH_CLOSE, np.ones((9, 9), np.uint8))
    new = cv2.warpAffine(straight * cv2.GaussianBlur(cv2.dilate(keep, np.ones((3, 3), np.uint8)).astype(np.float32), (0, 0), 1.0)[..., None], turn, (1024, 1024), flags=cv2.INTER_LANCZOS4)
    new = np.clip(new, 0, 255)
    own = horn(head); own[:330] = 0; own[500:] = 0; own[:, :500] = 0; own[:, 720:] = 0
    n, lb, st, _ = cv2.connectedComponentsWithStats(own); own = cv2.dilate((lb == 1 + np.argmax(st[1:, 4])).astype(np.uint8), np.ones((5, 5), np.uint8))
    out = head.copy()
    # over the face the old beak is filled with the feathers round it, past the face there is nothing behind it
    flat = np.clip(head[..., :3], 0, 255).astype(np.uint8)
    filled = cv2.inpaint(flat, own, 5, cv2.INPAINT_TELEA).astype(np.float32)
    face = cv2.morphologyEx(((head[..., 3] > 200) & (own == 0)).astype(np.uint8), cv2.MORPH_CLOSE, np.ones((61, 61), np.uint8))
    face = cv2.GaussianBlur(face.astype(np.float32), (0, 0), 1.2)
    o = own.astype(bool)
    out[..., :3][o] = (filled * face[..., None])[o]
    out[..., 3][o] = (255 * face)[o]
    return out * (1 - new[..., 3:] / 255) + new


def main():
    os.makedirs(OUT, exist_ok=True)
    rows = []
    P = {k: load(v) for k, v in NAMES.items()}
    def waist(a):
        c = a[480:760]; g = (c[..., 1] > c[..., 2] * 1.7) & (c[..., 1] > 40) & (c[..., 3] > 200)
        m = cv2.morphologyEx(g.astype(np.uint8), cv2.MORPH_OPEN, np.ones((9, 9), np.uint8)); n, lb, st, _ = cv2.connectedComponentsWithStats(m)
        i = 1 + np.argmax(st[1:, 4]); return st[i, 0] + st[i, 2] / 2
    middle = waist(P['stand'])
    for k, a in P.items():
        if k in ('front', 'side', 'back', 'behind'):    # he turns about his own middle, on his own ground
            low = np.where(a[..., 3].max(1) > 128)[0].max()
            a = cv2.warpAffine(a, np.float32([[1, 0, middle - waist(a)], [0, 1, 926 - low if k != 'back' else -6]]), (1024, 1024))
        save(k, a, rows)
    print('his middle', round((middle - X0) * 512 / SIDE, 2))
    # one wing alone on its way up: his near wing as in the pictures of both, the far side as he stands; the seam lies on the plain waistcoat
    seam = np.clip((np.arange(1024) - 424) / 22, 0, 1).astype(np.float32)[None, :, None]
    save('half_near', P['half'] * (1 - seam) + P['stand'] * seam, rows)
    save('level_near', P['level'] * (1 - seam) + P['stand'] * seam, rows)
    eye, beak = (480, 300, 620, 392), (505, 385, 700, 460)
    save('eye', patch('11_palak', '0_khara', eye), rows)
    save('beak_half', patch('12a_bolna_aadha', '0_khara', beak), rows)
    save('beak_open', patch('12b_bolna_khula', '0_khara', beak), rows)
    # a head that is bent has its own beaks: its shut one taken away, the open ones of the straight head turned with it and laid there
    for k, deg, scale, tx, ty in (('soft', *SOFT), ('salaam', *SALAAM)):
        r = np.radians(deg); c, n = scale * np.cos(r), scale * np.sin(r)
        turn = np.float32([[c, -n, tx], [n, c, ty]])
        for way, of in (('half', '12a_bolna_aadha'), ('open', '12b_bolna_khula')):
            save(f'{k}_{way}', beaked(P[k], of, turn, beak), rows)
    open(f'{OUT}/looks.tsv', 'w').write('\n'.join(rows) + '\n')
    print(sum(os.path.getsize(f'{OUT}/{f}') for f in os.listdir(OUT) if f.endswith('.webp')) // 1024, 'KB')


main()
