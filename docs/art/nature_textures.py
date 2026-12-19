#!/usr/bin/env python3
"""Draws the 16x16 textures of the real-place flora (bamboo, maple leaves, redwood bark, saplings).

Run: python3 docs/art/nature_textures.py   (needs Pillow). Writes into src/main/resources/assets/necrocraft/textures.
Deterministic: the same seed gives the same pixels.
"""
import os
import random
from PIL import Image

ROOT = os.path.join(os.path.dirname(__file__), '..', '..', 'src', 'main', 'resources', 'assets', 'necrocraft', 'textures')
R = random.Random(20261219)


def hexc(h, a=255):
    h = h.lstrip('#')
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def save(img, *path):
    p = os.path.join(ROOT, *path)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    img.save(p)


def blank():
    return Image.new('RGBA', (16, 16), (0, 0, 0, 0))


# ---- bamboo stalk: 4-pixel stalk pattern repeated across, nodes every 8 pixels
def bamboo_stalk():
    img = blank()
    cols = [hexc('#3f6b1f'), hexc('#5d8f2a'), hexc('#7fb23a'), hexc('#5d8f2a')]
    for x in range(16):
        for y in range(16):
            c = cols[x % 4]
            if R.random() < 0.08:
                c = tuple(max(0, v - 14) for v in c[:3]) + (255,)
            img.putpixel((x, y), c)
    for y0 in (3, 11):
        for x in range(16):
            img.putpixel((x, y0), hexc('#a8c968') if x % 4 in (1, 2) else hexc('#c3d98a'))
            img.putpixel((x, y0 + 1), hexc('#2f5216'))
    return img


def bamboo_top():
    img = blank()
    for x in range(16):
        for y in range(16):
            img.putpixel((x, y), hexc('#5d8f2a'))
    for x in range(16):
        for y in range(16):
            d = ((x - 7.5) ** 2 + (y - 7.5) ** 2) ** 0.5
            if d < 5.5:
                img.putpixel((x, y), hexc('#d9d29a') if d < 4 else hexc('#a8c968'))
            if d < 2:
                img.putpixel((x, y), hexc('#bdb57a'))
    return img


def bamboo_leaves():
    img = blank()
    greens = [hexc('#3f7a22'), hexc('#4f8f2a'), hexc('#66a832'), hexc('#2f5f1a')]
    # long narrow leaves hanging from the middle, drawn as slanted strokes
    leaves = [((8, 3), (1, 9)), ((8, 4), (15, 10)), ((7, 1), (3, 4)), ((9, 1), (14, 3)),
              ((8, 6), (4, 15)), ((8, 6), (12, 15)), ((8, 2), (8, 9))]
    for (x0, y0), (x1, y1) in leaves:
        steps = max(abs(x1 - x0), abs(y1 - y0)) + 1
        for i in range(steps):
            t = i / max(1, steps - 1)
            x = round(x0 + (x1 - x0) * t)
            y = round(y0 + (y1 - y0) * t)
            w = 1 if t < 0.15 or t > 0.8 else 2
            for k in range(w):
                xx = min(15, max(0, x + (k if abs(x1 - x0) < abs(y1 - y0) else 0)))
                yy = min(15, max(0, y + (k if abs(x1 - x0) >= abs(y1 - y0) else 0)))
                img.putpixel((xx, yy), greens[(i + k) % 3] if R.random() > 0.15 else greens[3])
    return img


def bamboo_item():
    img = blank()
    for i in range(13):
        x, y = 3 + i, 14 - i
        for k, c in enumerate(('#3f6b1f', '#7fb23a')):
            if 0 <= x + k < 16:
                img.putpixel((x + k - 1, y), hexc(c))
        if i in (4, 9):
            img.putpixel((x - 1, y), hexc('#c3d98a'))
            img.putpixel((x, y), hexc('#c3d98a'))
    for (x, y) in [(10, 6), (11, 7), (12, 8), (13, 8), (9, 5), (8, 4), (7, 4)]:
        img.putpixel((x, y), hexc('#4f8f2a'))
    for (x, y) in [(11, 8), (12, 9)]:
        img.putpixel((x, y), hexc('#2f5f1a'))
    return img


# ---- maple leaves: dense palmate leaves with gaps, like vanilla leaves but in autumn colours
def maple_leaves(palette):
    img = blank()
    cols = [hexc(c) for c in palette]
    for x in range(16):
        for y in range(16):
            if R.random() < 0.17:
                continue
            v = R.random()
            img.putpixel((x, y), cols[0] if v < 0.18 else cols[1] if v < 0.55 else cols[2] if v < 0.88 else cols[3])
    # a few star-shaped leaves in the brightest colour
    for _ in range(4):
        cx, cy = R.randrange(2, 14), R.randrange(2, 14)
        for dx, dy in [(0, 0), (0, -2), (-1, -1), (1, -1), (-2, 0), (2, 0), (-1, 1), (1, 1), (0, 1)]:
            img.putpixel((cx + dx, cy + dy), cols[3] if (dx, dy) == (0, 0) else cols[2])
    return img


# ---- redwood bark: deep vertical furrows, red-brown fibres
def redwood_side():
    img = blank()
    base = [hexc('#4a1f13'), hexc('#6b2f1f'), hexc('#8a3d26'), hexc('#a04c2e')]
    ridge = [R.randrange(0, 4) for _ in range(16)]
    for x in range(16):
        level = (1 + (x * 7) % 3) if x % 5 else 0
        for y in range(16):
            l = level
            if R.random() < 0.2:
                l = max(0, min(3, l + R.choice((-1, 1))))
            if (y + ridge[x]) % 7 == 0 and x % 5:
                l = max(0, l - 1)
            img.putpixel((x, y), base[l])
    return img


def redwood_top():
    img = blank()
    for x in range(16):
        for y in range(16):
            d = max(abs(x - 7.5), abs(y - 7.5))
            if d > 6.6:
                c = hexc('#6b2f1f')
            elif int(d) % 2 == 0:
                c = hexc('#b4553a')
            else:
                c = hexc('#c9714f')
            if d < 1.6:
                c = hexc('#8f3a26')
            img.putpixel((x, y), c)
    return img


def sapling(leaf, stem='#5b3a1e'):
    img = blank()
    cols = [hexc(c) for c in leaf]
    for y in range(8, 16):
        img.putpixel((8, y), hexc(stem))
    img.putpixel((7, 11), hexc(stem))
    img.putpixel((9, 10), hexc(stem))
    blobs = [(8, 5, 3.2), (5, 8, 2.2), (11, 8, 2.2)]
    for cx, cy, r in blobs:
        for x in range(16):
            for y in range(16):
                if ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5 < r and R.random() > 0.12:
                    img.putpixel((x, y), cols[R.randrange(len(cols))])
    return img


def redwood_sapling():
    img = blank()
    for y in range(6, 16):
        img.putpixel((8, y), hexc('#6b2f1f'))
    g = [hexc('#2f4f24'), hexc('#3b6430'), hexc('#4a7a3a')]
    for row, half in [(3, 1), (4, 2), (6, 3), (7, 2), (9, 4), (10, 3), (12, 4)]:
        for dx in range(-half, half + 1):
            if R.random() > 0.15:
                img.putpixel((8 + dx, row), g[R.randrange(3)])
    img.putpixel((8, 2), g[2])
    return img


if __name__ == '__main__':
    save(bamboo_stalk(), 'blocks', 'bamboo_stalk.png')
    save(bamboo_top(), 'blocks', 'bamboo_top.png')
    save(bamboo_leaves(), 'blocks', 'bamboo_leaves.png')
    save(bamboo_item(), 'items', 'bamboo.png')
    save(maple_leaves(['#5e0f0c', '#8e1b16', '#c32a1e', '#e2492e']), 'blocks', 'maple_leaves_red.png')
    save(maple_leaves(['#8a3410', '#c4561a', '#e57f24', '#f6b23a']), 'blocks', 'maple_leaves_orange.png')
    save(redwood_side(), 'blocks', 'redwood_log.png')
    save(redwood_top(), 'blocks', 'redwood_log_top.png')
    save(sapling(['#8e1b16', '#c32a1e', '#e2492e']), 'blocks', 'sapling_red_maple.png')
    save(sapling(['#c4561a', '#e57f24', '#f6b23a']), 'blocks', 'sapling_orange_maple.png')
    save(redwood_sapling(), 'blocks', 'sapling_redwood.png')
    print('textures written')
