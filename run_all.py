#!/usr/bin/env python3
import sys, os, glob, json
sys.path.insert(0, '/home/claude')
from recolor_lib import *

SRC = '/home/claude/smallfolk_orig'
DST = '/home/claude/work/gorble-master/src/main/resources/assets/got/textures/entity/npc/smallfolk'

OLD_M = {5: 'gray', 6: 'white', 15: 'steel'}
OLD_F = {8: 'gray', 13: 'white'}

REG = {
 'northman': dict(
   skin=dict(pale=5, fair=5, fairruddy=3, ruddy=2, fairolive=1),
   hair=dict(darkbrown=4, black=3, brown=3, auburn=1, chestnut=1, dirtyblond=1),
   eyes=dict(gray=6, grayblue=2, blue=3, brown=3, green=1, darkbrown=1),
   beards=['full', 'full', 'mutton', 'chinstrap', 'mustache', 'goatee']),
 'riverlander': dict(
   skin=dict(fair=6, pale=3, fairruddy=3, fairolive=3, ruddy=1),
   hair=dict(auburn=3, brown=3, chestnut=2, darkbrown=2, ginger=1, dirtyblond=1, black=1),
   eyes=dict(blue=5, grayblue=3, green=2, brown=3, hazel=2, gray=1),
   beards=['full', 'goatee', 'mustache', 'sideburns']),
 'valeman': dict(
   skin=dict(pale=6, fair=6, fairruddy=2, fairolive=2),
   hair=dict(brown=3, chestnut=3, dirtyblond=2, darkbrown=2, blond=2, black=1),
   eyes=dict(blue=5, grayblue=4, gray=2, brown=3, hazel=1, green=1),
   beards=['full', 'goatee', 'mustache', 'sideburns']),
 'westerman': dict(
   skin=dict(fair=6, pale=3, fairolive=4, fairruddy=2, lightolive=1),
   hair=dict(goldblond=3, blond=2, chestnut=3, lightbrown=2, brown=2, auburn=1),
   eyes=dict(green=4, blue=4, hazel=3, brown=4, grayblue=1),
   beards=['goatee', 'mustache', 'sideburns']),
 'reachman': dict(
   skin=dict(fair=5, fairolive=5, lightolive=3, pale=2, fairruddy=1),
   hair=dict(brown=3, chestnut=3, lightbrown=2, dirtyblond=2, auburn=1, darkbrown=1, black=1),
   eyes=dict(brown=5, green=4, hazel=3, blue=3, darkbrown=1),
   beards=['mustache', 'goatee', 'sideburns']),
 'stormlorder': dict(
   skin=dict(fair=4, fairruddy=4, ruddy=3, fairolive=3, lightolive=2),
   hair=dict(black=5, darkbrown=4, brown=2, dirtyblond=1, auburn=1),
   eyes=dict(blue=6, darkbrown=3, gray=3, hazel=2, brown=2),
   beards=['full', 'goatee', 'mustache', 'mutton', 'chinstrap']),
 'crownlander': dict(
   skin=dict(fair=3, fairolive=5, lightolive=4, olive=2, pale=1, fairruddy=1),
   hair=dict(brown=3, darkbrown=3, black=2, chestnut=2, dirtyblond=2, palegold=1),
   eyes=dict(darkbrown=5, brown=4, blue=2, gray=2, hazel=1, violet=1, green=1),
   beards=['goatee', 'mustache', 'vandyke']),
 'ironborn': dict(
   skin=dict(pale=5, fairruddy=4, ruddy=4, fair=2, fairolive=1),
   hair=dict(black=5, darkbrown=4, brown=2, dirtyblond=1, auburn=1),
   eyes=dict(gray=6, grayblue=2, blue=1, darkbrown=3, brown=1, black=3),
   beards=['full', 'full', 'goatee', 'vandyke', 'mutton', 'stubble']),
 'dornishman': dict(
   skin=dict(lightolive=3, olive=4, dorn1=3, dorn2=3, dorn3=2, dorn4=1),
   hair=dict(black=8, softblack=2, darkbrown=3),
   eyes=dict(darkbrown=7, brown=4, black=3, hazel=1, green=1),
   beards=['mustache', 'goatee', 'vandyke', 'handlebar']),
}


def balanced(weights, n, rng):
    tot = sum(weights.values())
    items = sorted(weights.items())
    raw = {k: w * n / tot for k, w in items}
    cnt = {k: int(v) for k, v in raw.items()}
    rem = n - sum(cnt.values())
    for k in sorted(raw, key=lambda k: raw[k] - cnt[k], reverse=True)[:rem]:
        cnt[k] += 1
    lst = [k for k, c in cnt.items() for _ in range(c)]
    rng.shuffle(lst)
    return lst


def plan(region, gender):
    cfg = REG[region]
    rng = seeded(region, gender, 'plan')
    skin = balanced(cfg['skin'], 16, rng)
    eyes = balanced(cfg['eyes'], 16, rng)
    old = OLD_M if gender == 'male' else OLD_F
    hair_pool = balanced(cfg['hair'], 16 - len(old), rng)
    rows = {}
    hi = 0
    for i in range(1, 17):
        if i in old:
            hair = old[i]
        else:
            hair = hair_pool[hi]; hi += 1
        rows[i] = dict(skin=skin[i - 1], eyes=eyes[i - 1], hair=hair, beard='clean')
    if gender == 'male':
        styles = list(cfg['beards'])
        k = len(styles)
        olds = list(OLD_M)
        young = [i for i in range(1, 17) if i not in OLD_M]
        rng.shuffle(olds); rng.shuffle(young)
        chosen = []
        if k >= 4:
            chosen.append(olds[0])
        while len(chosen) < k:
            chosen.append(young.pop())
        # old men get the fullest style available
        styles.sort(key=lambda s: 0 if s == 'full' else 1)
        chosen.sort(key=lambda i: 0 if i in OLD_M else 1)
        for i, s in zip(chosen, styles):
            rows[i]['beard'] = s
    return rows


# --------------------------------------------------------------------------- Dornish male sleeves
def clean_dornish_sleeves(arr, rng):
    """Sleeves -> plain skin.  The gray vest ('dorne shirt') pixels are kept as they are."""
    regions = [(40, 16, 56, 32), (40, 32, 56, 48), (32, 48, 48, 64), (48, 48, 64, 64)]
    rgb = arr[..., :3].astype(int)
    skin = mask_skin_male_body(arr)
    vest = (arr[..., 3] > 0) & (rgb.max(-1) < 105) & ((rgb[..., 0] - rgb[..., 2]) < 32)
    pools = {}
    for (x0, y0, x1, y1) in regions:
        pool = [tuple(arr[y, x, :3]) for y in range(y0, y1) for x in range(x0, x1) if skin[y, x]]
        pools[(x0, y0)] = pool
    # shared fallback = every male skin pixel on the arms
    allpool = [c for p in pools.values() for c in p]
    changed = 0
    for (x0, y0, x1, y1) in regions:
        pool = pools[(x0, y0)] or allpool
        for y in range(y0, y1):
            for x in range(x0, x1):
                if arr[y, x, 3] == 0 or skin[y, x] or vest[y, x]:
                    continue
                arr[y, x, :3] = pool[rng.randrange(len(pool))]
                changed += 1
    return changed


# --------------------------------------------------------------------------- A path (settled regions + Dornish males)
IRIS = [(10, 12), (13, 12)]


def process_A(src, dst, region, gender, idx, spec):
    arr = load(src)
    rng = seeded(region, gender, idx)
    H, W = arr.shape[:2]
    if gender == 'female' and region != 'northman':
        arr = build_breast_patch(arr)
    if gender == 'male' and region == 'dornishman':
        clean_dornish_sleeves(arr, rng)

    head = inrect(H, W, 0, 0, 64, 16)
    breast = inrect(H, W, *BREAST_RECT)
    iris = np.zeros((H, W), bool)
    for (x, y) in IRIS: iris[y, x] = True
    skin_m = mask_skin_exact(arr)
    mouth_m = mask_mouth(arr)
    white_m = mask_white(arr)
    hair_m = head & ~breast & (arr[..., 3] > 0) & ~skin_m & ~mouth_m & ~white_m & ~iris
    hr = hair_ratio(arr, hair_m, HAIR[spec['hair']])

    if gender == 'male' and spec['beard'] != 'clean_all':
        pos = beard_positions(arr)
        apply_beard(arr, spec['beard'], rng, pos)
        # recompute masks after the edit (new pixels may be hair copies)
        skin_m = mask_skin_exact(arr)
        mouth_m = mask_mouth(arr)
        white_m = mask_white(arr)
        hair_m = head & ~breast & (arr[..., 3] > 0) & ~skin_m & ~mouth_m & ~white_m & ~iris

    body_skin = np.zeros((H, W), bool)
    if gender == 'male':
        body_skin = mask_skin_male_body(arr) & ~head
    sr = skin_ratio(spec['skin'])
    out = arr.copy()
    px = arr[..., :3].astype(float)
    out[..., :3][hair_m] = clip8(px * hr)[hair_m]
    skinall = (skin_m | mouth_m | body_skin) & (arr[..., 3] > 0)
    out[..., :3][skinall] = clip8(px * sr)[skinall]
    ec = EYES[spec['eyes']]
    for (x, y) in IRIS:
        if out[y, x, 3] > 0:
            out[y, x, :3] = ec
    save(out, dst)


# --------------------------------------------------------------------------- B path: Dornish females
def process_B(src, dst, idx, spec):
    arr = load(src)
    H, W = arr.shape[:2]
    arr = build_breast_patch(arr)
    rgb = arr[..., :3].astype(float)
    h, s, v = rgb2hsv_arr(rgb)
    opaque = arr[..., 3] > 0
    skin = opaque & (v >= 0.55) & (h >= 8) & (h <= 36) & (s >= 0.12) & (s <= 0.70)
    # eyes: find the row of the face with the two whitish pixels at columns 1 and 6
    eye_row = None
    for r in range(3, 7):
        a = arr[8 + r, 9, :3].astype(float); b = arr[8 + r, 14, :3].astype(float)
        for p in (a, b):
            pass
        ha, sa, va = rgb2hsv_arr(a[None]); hb, sb, vb = rgb2hsv_arr(b[None])
        if va[0] > 0.7 and sa[0] < 0.2 and vb[0] > 0.7 and sb[0] < 0.2:
            eye_row = r
            break
    iris_px = []
    white_m = np.zeros((H, W), bool)
    if eye_row is not None:
        y = 8 + eye_row
        iris_px = [(10, y), (13, y)]
        white_m[y, 9] = white_m[y, 14] = True
    iris = np.zeros((H, W), bool)
    for (x, y) in iris_px: iris[y, x] = True
    head = inrect(H, W, 0, 0, 64, 16)
    breast = inrect(H, W, *BREAST_RECT)
    skin_head = skin & head & ~breast
    hair_m = head & ~breast & opaque & ~skin & ~white_m & ~iris
    hr = hair_ratio(arr, hair_m, HAIR[spec['hair']])
    px = arr[..., :3].astype(float)
    mean_skin = px[skin].mean(0) if skin.any() else ORIG_SKIN_MID
    # face mid-tone of this skin (brightest-common): use mean of skin pixels
    sr = np.array(SKIN[spec['skin']], float) / np.maximum(mean_skin, 1.0)
    out = arr.copy()
    out[..., :3][hair_m] = clip8(px * hr)[hair_m]
    out[..., :3][skin] = clip8(px * sr)[skin]
    for (x, y) in iris_px:
        out[y, x, :3] = EYES[spec['eyes']]
    save(out, dst)


def main():
    table = {}
    for region in REG:
        for gender in ('male', 'female'):
            rows = plan(region, gender)
            table[f'{region}/{gender}'] = rows
            for i in range(1, 17):
                f = f'{region}/generated/{gender}_{i:02d}.png'
                src = os.path.join(SRC, f)
                dst = os.path.join(DST, f)
                if region == 'dornishman' and gender == 'female':
                    process_B(src, dst, i, rows[i])
                else:
                    process_A(src, dst, region, gender, i, rows[i])
    json.dump(table, open('/home/claude/plan.json', 'w'), indent=1)
    for k, rows in table.items():
        if k.endswith('male') and not k.endswith('female'):
            b = [f"{i:02d}:{r['beard']}" for i, r in rows.items() if r['beard'] != 'clean']
            print(k, 'bearded', len(b), b)


if __name__ == '__main__':
    main()
