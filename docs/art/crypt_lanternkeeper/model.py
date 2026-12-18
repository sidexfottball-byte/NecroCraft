"""Crypt Lanternkeeper: model, texture and animation definitions (Blockbench coords, Y up, px)."""
import random
from PIL import Image

TEX_W = TEX_H = 64

# ---------------- bones: name, parent, pivot ----------------
BONES = [
    ("body", None, (0, 12, 0)),
    ("hem", "body", (0, 3, 0)),
    ("chest", "body", (0, 12, 0)),
    ("head", "chest", (0, 21, 0)),
    ("jaw", "head", (0, 21.5, -2.5)),
    ("right_arm", "chest", (5.5, 20, 0)),
    ("right_hand", "right_arm", (5.5, 13, 0)),
    ("chain", "right_hand", (5.5, 10.5, 0)),
    ("lantern", "chain", (5.5, 7.5, 0)),
    ("left_arm", "chest", (-5.5, 20, 0)),
    ("left_hand", "left_arm", (-5.5, 13, 0)),
    ("cape", "chest", (0, 20, 3.5)),
    ("wisps", None, (0, 14, 0)),
]

# ---------------- cubes: name, bone, from, to, uv_offset ----------------
CUBES = [
    ("robe", "body", (-4, 2, -3), (4, 12, 3), (0, 16)),
    ("hem", "hem", (-4.5, 0, -3.5), (4.5, 3, 3.5), (28, 16)),
    ("torso", "chest", (-4, 12, -2.5), (4, 21, 2.5), (32, 0)),
    ("mantle", "chest", (-5, 19, -3), (5, 22, 3), (0, 32)),
    ("hood", "head", (-4, 21, -4), (4, 29, 4), (0, 0)),
    ("hood_tip", "head", (-2, 25, 4), (2, 27, 7), (0, 42)),
    ("jaw", "jaw", (-2, 19.5, -4.5), (2, 21.5, -2.5), (14, 42)),
    ("right_sleeve", "right_arm", (4, 13, -1.5), (7, 21, 1.5), (32, 32)),
    ("right_hand", "right_hand", (4.5, 10, -1), (6.5, 13, 1), (32, 43)),
    ("chain", "chain", (5, 7.5, -0.5), (6, 10.5, 0.5), (48, 43)),
    ("lantern_cap", "lantern", (4, 6.5, -1.5), (7, 7.5, 1.5), (16, 48)),
    ("lantern", "lantern", (3.5, 1.5, -2), (7.5, 6.5, 2), (0, 48)),
    ("lantern_base", "lantern", (4, 0.5, -1.5), (7, 1.5, 1.5), (16, 48)),
    ("left_sleeve", "left_arm", (-7, 13, -1.5), (-4, 21, 1.5), (44, 32)),
    ("left_hand", "left_hand", (-6.5, 10, -1), (-4.5, 13, 1), (40, 43)),
    ("cape", "cape", (-4.5, 5, 3), (4.5, 20, 4), (36, 48)),
    ("wisp_a", "wisps", (9, 14, -1), (11, 16, 1), (28, 48)),
    ("wisp_b", "wisps", (-5.5, 16, 7.66), (-3.5, 18, 9.66), (28, 48)),
    ("wisp_c", "wisps", (-5.5, 18, -9.66), (-3.5, 20, -7.66), (28, 48)),
]


def box_uv_faces(size, off):
    """Blockbench box-UV face rects [x1,y1,x2,y2]."""
    w, h, d = size
    u, v = off
    return {
        "east": [u, v + d, u + d, v + d + h],
        "west": [u + d + w, v + d, u + 2 * d + w, v + d + h],
        "up": [u + d + w, v + d, u + d, v],
        "down": [u + d + 2 * w, v, u + d + w, v + d],
        "south": [u + 2 * d + w, v + d, u + 2 * d + 2 * w, v + d + h],
        "north": [u + d, v + d, u + d + w, v + d + h],
    }


def cube_size(c):
    return tuple(c[3][i] - c[2][i] for i in range(3))


# ---------------- texture ----------------
CLOAK = [(58, 50, 72), (52, 45, 66), (64, 56, 80), (47, 41, 60)]
CLOAK_D = [(38, 33, 48), (34, 29, 43), (42, 36, 53)]
TRIM = [(96, 84, 112), (86, 76, 102), (104, 92, 120)]
BONE = [(222, 214, 188), (208, 200, 172), (230, 224, 200)]
BONE_S = [(170, 162, 136), (156, 148, 124)]
VOID = (16, 13, 22)
EYE = (130, 252, 255)
EYE2 = (70, 225, 240)
IRON = [(58, 58, 64), (50, 50, 56), (66, 66, 72)]
RUST = [(96, 66, 48), (84, 58, 44)]
GLOW = [(170, 253, 255), (120, 242, 250), (90, 225, 240)]
RUNE = (70, 170, 185)

rng = random.Random(7)


def pick(p):
    return p[rng.randrange(len(p))] + (255,)


def paint_face(img, rect, fn):
    x1, y1, x2, y2 = rect
    W, H = abs(x2 - x1), abs(y2 - y1)
    W, H = int(round(W)), int(round(H))
    for j in range(H):
        for i in range(W):
            px = int(x1 + (i + 0.5) * (x2 - x1) / W)
            py = int(y1 + (j + 0.5) * (y2 - y1) / H)
            c = fn(i, j, W, H)
            if c is not None:
                img.putpixel((px, py), c)


def cloth(i, j, W, H, dark_from=None):
    if dark_from is not None and j >= dark_from:
        return pick(CLOAK_D)
    return pick(CLOAK)


def make_texture():
    img = Image.new("RGBA", (TEX_W, TEX_H), (0, 0, 0, 0))
    cubes = {c[0]: c for c in CUBES}

    def faces(name):
        c = cubes[name]
        return box_uv_faces(cube_size(c), c[4])

    # hood
    f = faces("hood")
    skull = [
        "CCCCCCCC",
        "CVVVVVVC",
        "CVBBBBVC",
        "CBEBBEBC",
        "CBBNNBBC",
        "CVBSBSVC",
        "CVVVVVVC",
        "CCVVVVCC",
    ]

    def hood_front(i, j, W, H):
        ch = skull[j][i]
        return {"C": pick(TRIM) if j == 0 or i in (0, 7) else pick(CLOAK), "V": VOID + (255,),
                "B": pick(BONE), "E": (EYE if i in (2, 5) else EYE2) + (255,), "N": VOID + (255,),
                "S": pick(BONE_S)}[ch]
    paint_face(img, f["north"], hood_front)
    for s in ("east", "west", "south"):
        paint_face(img, f[s], lambda i, j, W, H: pick(TRIM) if j == H - 1 else pick(CLOAK))
    paint_face(img, f["up"], lambda i, j, W, H: pick(CLOAK))
    paint_face(img, f["down"], lambda i, j, W, H: VOID + (255,) if 1 <= i <= 6 and 1 <= j <= 6 else pick(CLOAK_D))
    for s, r in faces("hood_tip").items():
        paint_face(img, r, lambda i, j, W, H: pick(CLOAK_D) if j == H - 1 else pick(CLOAK))

    # jaw
    for s, r in faces("jaw").items():
        if s == "north":
            paint_face(img, r, lambda i, j, W, H: (VOID + (255,)) if (j == 0 and i in (1, 2)) else pick(BONE))
        else:
            paint_face(img, r, lambda i, j, W, H: pick(BONE_S))

    # torso: open cloak with ribcage
    f = faces("torso")

    def torso_front(i, j, W, H):
        if 2 <= i <= 5 and j <= 7:
            if i in (3, 4) and j <= 6:
                return pick(BONE_S) if j % 2 else pick(BONE)
            if j in (1, 3, 5):
                return pick(BONE)
            return VOID + (255,)
        if i in (1, 6):
            return pick(TRIM)
        return pick(CLOAK)
    paint_face(img, f["north"], torso_front)
    for s in ("east", "west", "up", "down"):
        paint_face(img, f[s], lambda i, j, W, H: pick(CLOAK))
    paint_face(img, f["south"], lambda i, j, W, H: pick(CLOAK_D) if i in (3, 4) else pick(CLOAK))

    # mantle
    f = faces("mantle")
    for s, r in f.items():
        if s == "north":
            paint_face(img, r, lambda i, j, W, H: pick(BONE) if (i in (4, 5) and j == 1) else
                       (pick(CLOAK_D) if j == H - 1 else pick(TRIM)))
        elif s == "down":
            paint_face(img, r, lambda i, j, W, H: pick(CLOAK_D))
        else:
            paint_face(img, r, lambda i, j, W, H: pick(CLOAK_D) if j == H - 1 else pick(TRIM))

    # robe
    f = faces("robe")
    for s, r in f.items():
        if s == "north":
            def robe_front(i, j, W, H):
                if i in (3, 4):
                    return pick(CLOAK_D)
                if j in (3, 6) and i in (1, 6):
                    return RUNE + (255,)
                return cloth(i, j, W, H, 7)
            paint_face(img, r, robe_front)
        elif s in ("up", "down"):
            paint_face(img, r, lambda i, j, W, H: pick(CLOAK_D))
        else:
            paint_face(img, r, lambda i, j, W, H: cloth(i, j, W, H, 7))

    # hem: tattered, with alpha holes
    f = faces("hem")
    for k, (s, r) in enumerate(f.items()):
        if s in ("up", "down"):
            paint_face(img, r, lambda i, j, W, H: pick(CLOAK_D))
            continue

        def hem(i, j, W, H, k=k):
            if j == 2 and (i + k) % 3 != 1:
                return (0, 0, 0, 0)
            if j == 1 and (i * 5 + k) % 7 == 0:
                return (0, 0, 0, 0)
            return pick(CLOAK_D)
        paint_face(img, r, hem)

    # sleeves
    for name in ("right_sleeve", "left_sleeve"):
        for s, r in faces(name).items():
            if s == "down":
                paint_face(img, r, lambda i, j, W, H: VOID + (255,) if (i, j) == (1, 1) else pick(CLOAK_D))
            elif s == "up":
                paint_face(img, r, lambda i, j, W, H: pick(TRIM))
            else:
                paint_face(img, r, lambda i, j, W, H: pick(TRIM) if j >= H - 2 else pick(CLOAK))

    # hands (bony)
    for name in ("right_hand", "left_hand"):
        for s, r in faces(name).items():
            paint_face(img, r, lambda i, j, W, H: (pick(BONE_S) if (j == H - 1 and i % 2) else pick(BONE)))

    # chain
    for s, r in faces("chain").items():
        paint_face(img, r, lambda i, j, W, H: pick(IRON) if j % 2 == 0 else (40, 40, 46, 255))

    # lantern
    f = faces("lantern")
    for s, r in f.items():
        if s in ("up", "down"):
            paint_face(img, r, lambda i, j, W, H: pick(IRON))
        else:
            def lan(i, j, W, H):
                if i in (0, W - 1) or j in (0, H - 1):
                    return pick(RUST) if rng.random() < 0.25 else pick(IRON)
                return GLOW[min(2, abs(j - 2))] + (255,)
            paint_face(img, r, lan)
    for s, r in faces("lantern_cap").items():
        paint_face(img, r, lambda i, j, W, H: pick(RUST) if rng.random() < 0.3 else pick(IRON))

    # cape (tattered bottom)
    for k, (s, r) in enumerate(faces("cape").items()):
        def cape(i, j, W, H, k=k, s=s):
            if s in ("north", "south", "east", "west"):
                if j == H - 1 and (i * 3 + k) % 4 != 0:
                    return (0, 0, 0, 0)
                if j == H - 2 and (i * 5 + k) % 6 == 0:
                    return (0, 0, 0, 0)
                if s == "south" and j == 0:
                    return pick(TRIM)
                return pick(CLOAK_D) if j > H * 0.6 else pick(CLOAK)
            return pick(CLOAK_D)
        paint_face(img, r, cape)

    # wisps
    for s, r in faces("wisp_a").items():
        paint_face(img, r, lambda i, j, W, H: GLOW[(i + j) % 2] + (255,))
    return img


# ---------------- animations ----------------
C, L = "catmullrom", "linear"


def K(t, v, interp=C):
    return (t, list(v), interp)


ANIMS = {
    "idle": {"length": 2.0, "loop": "loop", "bones": {
        "body": {"position": [K(0, [0, 0, 0]), K(1, [0, 1, 0]), K(2, [0, 0, 0])]},
        "head": {"rotation": [K(0, [0, 0, 0]), K(0.5, [2, 6, 0]), K(1.5, [2, -6, 0]), K(2, [0, 0, 0])]},
        "jaw": {"rotation": [K(0, [0, 0, 0]), K(1, [6, 0, 0]), K(2, [0, 0, 0])]},
        "right_arm": {"rotation": [K(0, [-15, 0, 5]), K(1, [-19, 0, 6]), K(2, [-15, 0, 5])]},
        "chain": {"rotation": [K(0, [15, 0, 6]), K(1, [19, 0, -7]), K(2, [15, 0, 6])]},
        "lantern": {"rotation": [K(0, [0, 0, 0]), K(0.5, [0, 0, -4]), K(1.5, [0, 0, 4]), K(2, [0, 0, 0])]},
        "left_arm": {"rotation": [K(0, [-10, 0, -6]), K(1, [-6, 0, -9]), K(2, [-10, 0, -6])]},
        "left_hand": {"rotation": [K(0, [-10, 0, 0]), K(2, [-10, 0, 0])]},
        "hem": {"rotation": [K(0, [0, 0, 0]), K(1, [5, 0, 0]), K(2, [0, 0, 0])]},
        "cape": {"rotation": [K(0, [4, 0, 0]), K(1, [9, 0, 0]), K(2, [4, 0, 0])]},
        "wisps": {"rotation": [K(0, [0, 0, 0], L), K(2, [0, -360, 0], L)],
                  "position": [K(0, [0, 0, 0]), K(1, [0, 1.5, 0]), K(2, [0, 0, 0])]},
    }},
    "float": {"length": 1.0, "loop": "loop", "bones": {
        "body": {"rotation": [K(0, [12, 0, -3]), K(0.5, [12, 0, 3]), K(1, [12, 0, -3])],
                 "position": [K(0, [0, 0, 0]), K(0.5, [0, 1.2, 0]), K(1, [0, 0, 0])]},
        "head": {"rotation": [K(0, [-10, 0, 3]), K(0.5, [-10, 0, -3]), K(1, [-10, 0, 3])]},
        "right_arm": {"rotation": [K(0, [10, 0, 8]), K(0.5, [-5, 0, 8]), K(1, [10, 0, 8])]},
        "chain": {"rotation": [K(0, [-12, 0, 0]), K(0.5, [-4, 0, 0]), K(1, [-12, 0, 0])]},
        "left_arm": {"rotation": [K(0, [-5, 0, -8]), K(0.5, [10, 0, -8]), K(1, [-5, 0, -8])]},
        "left_hand": {"rotation": [K(0, [-10, 0, 0]), K(1, [-10, 0, 0])]},
        "hem": {"rotation": [K(0, [25, 0, 0]), K(0.5, [33, 0, 0]), K(1, [25, 0, 0])]},
        "cape": {"rotation": [K(0, [32, 0, 0]), K(0.25, [40, 0, 3]), K(0.5, [34, 0, 0]), K(0.75, [42, 0, -3]), K(1, [32, 0, 0])]},
        "wisps": {"rotation": [K(0, [0, 0, 0], L), K(1, [0, -360, 0], L)]},
    }},
    "attack": {"length": 0.8, "loop": "once", "bones": {
        "body": {"rotation": [K(0, [0, 0, 0]), K(0.3, [-12, -15, 0]), K(0.45, [18, 10, 0]), K(0.8, [0, 0, 0])],
                 "position": [K(0, [0, 0, 0]), K(0.3, [0, 2, 0]), K(0.45, [0, -0.5, 0]), K(0.8, [0, 0, 0])]},
        "head": {"rotation": [K(0, [0, 0, 0]), K(0.3, [-8, 0, 0]), K(0.45, [10, 0, 0]), K(0.8, [0, 0, 0])]},
        "jaw": {"rotation": [K(0, [0, 0, 0]), K(0.3, [10, 0, 0]), K(0.45, [30, 0, 0]), K(0.65, [30, 0, 0]), K(0.8, [0, 0, 0])]},
        "right_arm": {"rotation": [K(0, [-15, 0, 5]), K(0.3, [-165, 0, 10]), K(0.45, [-40, 0, 0], L), K(0.8, [-15, 0, 5])]},
        "right_hand": {"rotation": [K(0, [0, 0, 0]), K(0.3, [-20, 0, 0]), K(0.45, [10, 0, 0]), K(0.8, [0, 0, 0])]},
        "chain": {"rotation": [K(0, [15, 0, 0]), K(0.3, [60, 0, 0]), K(0.45, [-60, 0, 0]), K(0.6, [10, 0, 0]), K(0.8, [15, 0, 0])]},
        "left_arm": {"rotation": [K(0, [-10, 0, -6]), K(0.3, [-40, 0, -30]), K(0.45, [10, 0, -15]), K(0.8, [-10, 0, -6])]},
        "hem": {"rotation": [K(0, [0, 0, 0]), K(0.3, [-8, 0, 0]), K(0.45, [15, 0, 0]), K(0.8, [0, 0, 0])]},
        "cape": {"rotation": [K(0, [4, 0, 0]), K(0.3, [-2, 0, 0]), K(0.45, [25, 0, 0]), K(0.8, [4, 0, 0])]},
        "wisps": {"rotation": [K(0, [0, 0, 0], L), K(0.8, [0, -150, 0], L)]},
    }},
    "soul_harvest": {"length": 2.4, "loop": "once", "bones": {
        "body": {"rotation": [K(0, [0, 0, 0]), K(0.5, [-8, 0, 0]), K(2.0, [-8, 0, 0]), K(2.4, [0, 0, 0])],
                 "position": [K(0, [0, 0, 0]), K(0.5, [0, 3, 0]), K(2.0, [0, 4, 0]), K(2.4, [0, 0, 0])]},
        "head": {"rotation": [K(0, [0, 0, 0]), K(0.5, [-25, 0, 0]), K(2.0, [-25, 0, 0]), K(2.4, [0, 0, 0])]},
        "jaw": {"rotation": [K(0, [0, 0, 0]), K(0.5, [35, 0, 0]), K(1.0, [25, 0, 0]), K(1.5, [35, 0, 0]), K(2.0, [30, 0, 0]), K(2.4, [0, 0, 0])]},
        "right_arm": {"rotation": [K(0, [-15, 0, 5]), K(0.5, [-175, 0, 8]), K(2.0, [-175, 0, 8]), K(2.4, [-15, 0, 5])]},
        "chain": {"rotation": [K(0, [15, 0, 0]), K(0.5, [0, 0, 0]), K(1.0, [0, 0, 5]), K(1.5, [0, 0, -5]), K(2.0, [0, 0, 0]), K(2.4, [15, 0, 0])]},
        "lantern": {"rotation": [K(0, [0, 0, 0], L), K(0.5, [0, 0, 0], L), K(2.0, [0, 360, 0], L), K(2.4, [0, 360, 0], L)]},
        "left_arm": {"rotation": [K(0, [-10, 0, -6]), K(0.5, [-90, 0, -20]), K(2.0, [-95, 0, -25]), K(2.4, [-10, 0, -6])]},
        "left_hand": {"rotation": [K(0, [-10, 0, 0]), K(0.5, [-30, 0, 0]), K(2.0, [-30, 0, 0]), K(2.4, [-10, 0, 0])]},
        "hem": {"rotation": [K(0, [0, 0, 0]), K(0.6, [6, 0, 4]), K(0.9, [-4, 0, -4]), K(1.2, [6, 0, 4]), K(1.5, [-4, 0, -4]), K(1.8, [6, 0, 4]), K(2.4, [0, 0, 0])]},
        "cape": {"rotation": [K(0, [4, 0, 0]), K(0.5, [25, 0, 0]), K(0.8, [35, 0, 4]), K(1.1, [22, 0, -4]), K(1.4, [36, 0, 4]), K(1.7, [22, 0, -4]), K(2.0, [30, 0, 0]), K(2.4, [4, 0, 0])]},
        "wisps": {"rotation": [K(0, [0, 0, 0], L), K(2.0, [0, -900, 0], L), K(2.4, [0, -1080, 0], L)],
                  "position": [K(0, [0, 0, 0]), K(0.5, [0, 4, 0]), K(2.0, [0, 12, 0]), K(2.4, [0, 0, 0])],
                  "scale": [K(0, [1, 1, 1]), K(0.5, [1.3, 1.3, 1.3]), K(2.0, [0.3, 0.3, 0.3]), K(2.4, [1, 1, 1])]},
    }},
}


def sample(keys, t):
    keys = sorted(keys, key=lambda k: k[0])
    if t <= keys[0][0]:
        return keys[0][1]
    if t >= keys[-1][0]:
        return keys[-1][1]
    for n in range(len(keys) - 1):
        a, b = keys[n], keys[n + 1]
        if a[0] <= t <= b[0]:
            s = (t - a[0]) / (b[0] - a[0])
            if a[2] == L and b[2] == L:
                return [a[1][i] + (b[1][i] - a[1][i]) * s for i in range(3)]
            p0 = keys[n - 1][1] if n > 0 else a[1]
            p3 = keys[n + 2][1] if n + 2 < len(keys) else b[1]
            p1, p2 = a[1], b[1]
            out = []
            for i in range(3):
                out.append(0.5 * (2 * p1[i] + (-p0[i] + p2[i]) * s + (2 * p0[i] - 5 * p1[i] + 4 * p2[i] - p3[i]) * s * s
                                  + (-p0[i] + 3 * p1[i] - 3 * p2[i] + p3[i]) * s ** 3))
            return out
