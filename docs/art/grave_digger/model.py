"""Grave Digger (Могильщик): model, texture and animations. Blockbench coords: px, Y up, front = -Z."""
import random
from PIL import Image

MOB_ID = "grave_digger"
MOB_CLASS = "GraveDigger"
TEX_W, TEX_H = 128, 64

# ---------------- bones: name, parent, pivot ----------------
BONES = [
    ("body", None, (0, 9, 0)),
    ("chest", "body", (0, 11, 0)),
    ("head", "chest", (0, 17, -5)),
    ("jaw", "head", (0, 15, -6)),
    ("hat", "head", (0, 22, -7.5)),
    ("right_arm", "chest", (7.5, 20, -0.5)),
    ("right_forearm", "right_arm", (7.5, 13, -0.5)),
    ("shovel", "right_forearm", (7.5, 6.5, -3)),
    ("left_arm", "chest", (-7.5, 20, -0.5)),
    ("left_forearm", "left_arm", (-7.5, 13, -0.5)),
    ("coffin", "chest", (0, 18, 5)),
    ("lid", "coffin", (4.5, 18, 7)),
    ("right_leg", None, (2.5, 9, 0)),
    ("left_leg", None, (-2.5, 9, 0)),
]

# ---------------- cubes: name, bone, from, to, uv_offset ----------------
CUBES = [
    ("pelvis", "body", (-4.5, 8, -2.5), (4.5, 12, 2.5), (0, 18)),
    ("torso", "chest", (-5.5, 11, -5), (5.5, 21, 3), (0, 0)),
    ("head", "head", (-3.5, 15, -11), (3.5, 22, -4), (64, 11)),
    ("jaw", "jaw", (-3, 13, -10.5), (3, 15, -5.5), (40, 27)),
    ("hat_brim", "hat", (-5, 22, -12.5), (5, 23, -2.5), (64, 0)),
    ("hat_crown", "hat", (-3, 23, -10.5), (3, 26, -4.5), (16, 27)),
    ("right_upper", "right_arm", (5.5, 13, -2.5), (9.5, 21, 1.5), (64, 28)),
    ("right_lower", "right_forearm", (6, 8, -2), (9, 13, 1), (80, 28)),
    ("right_fist", "right_forearm", (5.5, 5, -4), (9.5, 8, 0), (92, 28)),
    ("shaft", "shovel", (7, 5, -3.5), (8, 21, -2.5), (112, 11)),
    ("blade", "shovel", (5.5, 0, -3.5), (9.5, 5, -2.5), (116, 13)),
    ("grip", "shovel", (6, 21, -3.5), (9, 22, -2.5), (116, 11)),
    ("left_upper", "left_arm", (-9.5, 13, -2.5), (-5.5, 21, 1.5), (64, 28)),
    ("left_lower", "left_forearm", (-9, 8, -2), (-6, 13, 1), (80, 28)),
    ("left_fist", "left_forearm", (-9.5, 5, -4), (-5.5, 8, 0), (92, 28)),
    ("coffin", "coffin", (-4.5, 10, 3), (4.5, 26, 7), (38, 0)),
    ("lid", "lid", (-4.5, 10, 7), (4.5, 26, 8), (92, 11)),
    ("right_leg", "right_leg", (0.5, 0, -2), (4.5, 9, 2), (0, 27)),
    ("left_leg", "left_leg", (-4.5, 0, -2), (-0.5, 9, 2), (0, 27)),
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
SKIN = [(118, 128, 98), (108, 118, 90), (126, 136, 104), (112, 124, 94)]
SKIN_D = [(88, 96, 74), (80, 88, 68)]
SACK = [(150, 124, 86), (138, 113, 78), (160, 134, 94), (144, 118, 82)]
STITCH = (78, 58, 38)
COAT = [(74, 56, 42), (66, 50, 38), (82, 62, 46), (70, 53, 40)]
COAT_D = [(52, 40, 30), (47, 36, 27)]
STRAP = [(40, 30, 24), (36, 27, 21)]
PANTS = [(70, 66, 56), (62, 59, 50), (76, 72, 61)]
BOOT = [(44, 36, 30), (38, 31, 26)]
WOOD = [(92, 64, 44), (84, 58, 40), (100, 70, 48), (88, 61, 42)]
WOOD_D = (60, 42, 30)
HAT = [(48, 44, 40), (42, 38, 35), (54, 50, 45)]
BAND = [(96, 36, 34), (86, 32, 30)]
IRON = [(132, 132, 138), (118, 118, 124), (142, 142, 148)]
IRON_D = [(84, 84, 90), (74, 74, 80)]
RUST = [(122, 78, 50), (108, 68, 44)]
SHAFT = [(112, 82, 54), (102, 74, 48), (120, 88, 58)]
NAIL = (60, 60, 66)
VOID = (14, 12, 10)
GLOW = [(196, 255, 120), (150, 242, 92), (120, 220, 70)]
TOOTH = [(214, 206, 170), (196, 188, 152)]


def is_glow(r, g, b):
    """Pixels the preview draws at full brightness (the eerie green)."""
    return (g > 200) & (r < 205) & (b < 135)


rng = random.Random(13)


def pick(p):
    return p[rng.randrange(len(p))] + (255,)


def solid(c):
    return c + (255,)


def paint_face(img, rect, fn):
    x1, y1, x2, y2 = rect
    W, H = int(round(abs(x2 - x1))), int(round(abs(y2 - y1)))
    for j in range(H):
        for i in range(W):
            px = int(x1 + (i + 0.5) * (x2 - x1) / W)
            py = int(y1 + (j + 0.5) * (y2 - y1) / H)
            c = fn(i, j, W, H)
            if c is not None:
                img.putpixel((px, py), c)


def make_texture():
    img = Image.new("RGBA", (TEX_W, TEX_H), (0, 0, 0, 0))
    cubes = {c[0]: c for c in CUBES}

    def faces(name):
        c = cubes[name]
        return box_uv_faces(cube_size(c), c[4])

    def cube(name, fn):
        for s, r in faces(name).items():
            paint_face(img, r, lambda i, j, W, H, s=s: fn(s, i, j, W, H))

    # head: burlap sack, one glowing eye, one sewn button, stitched mouth
    face = [
        "SSSSSSS",
        "SsSSSsS",
        "SEESBSS",
        "SEESSSS",
        "SSSSSSS",
        "SXxXxXS",
        "SSsSsSS",
    ]

    def head(s, i, j, W, H):
        if s == "north":
            ch = face[j][i]
            return {"S": pick(SACK), "s": solid(STITCH) if j == 1 else pick(SACK),
                    "E": solid(GLOW[0] if (i, j) == (1, 2) else GLOW[1]), "B": solid(VOID),
                    "X": solid(STITCH), "x": pick(SACK)}[ch]
        if s == "down":
            return pick(SKIN_D)
        if s in ("east", "west") and j == H - 1:
            return solid(STITCH) if i % 2 else pick(SACK)  # rope tie at the neck
        return pick(SACK)
    cube("head", head)

    def jaw(s, i, j, W, H):
        if s == "north" and j == 0:
            return pick(TOOTH) if i % 2 == 0 else solid(VOID)
        if s == "up":
            return solid((70, 30, 30))
        return pick(SKIN) if s != "down" else pick(SKIN_D)
    cube("jaw", jaw)

    def hat(s, i, j, W, H):
        if s == "up" or s == "down":
            return pick(HAT) if s == "up" else solid((30, 27, 25))
        return pick(HAT)
    cube("hat_brim", hat)

    def crown(s, i, j, W, H):
        if s in ("north", "south", "east", "west") and j == H - 1:
            return pick(BAND)
        if s == "north" and (i, j) == (4, 0):
            return solid(VOID)  # a hole in the hat
        return pick(HAT)
    cube("hat_crown", crown)

    # torso: leather coat, open at the front over grey-green skin, crossed straps of the coffin
    def torso(s, i, j, W, H):
        if s == "north":
            if 4 <= i <= 6 and j <= 6:
                if j in (2, 4) and i == 5:
                    return pick(SKIN_D)  # ribs
                return pick(SKIN)
            if j == 7:
                return pick(STRAP) if i not in (5,) else solid((150, 140, 90))  # belt + buckle
            if (i == j - 0 or i == 10 - j) and j <= 6 and i not in (4, 5, 6):
                return pick(STRAP)
            if i in (3, 7):
                return pick(COAT_D)
            return pick(COAT)
        if s == "south":
            if i in (2, 8):
                return pick(STRAP)
            return pick(COAT)
        if s == "up":
            return pick(COAT_D) if i in (2, 8) else pick(COAT)
        if s == "down":
            return pick(COAT_D)
        if j == 7:
            return pick(STRAP)
        if (i + j) % 7 == 0 and j > 1:
            return solid((96, 74, 54))  # patch stitches
        return pick(COAT)
    cube("torso", torso)

    def pelvis(s, i, j, W, H):
        if s in ("up", "down"):
            return pick(COAT_D)
        if j == H - 1 and (i + (s == "north")) % 3 == 0:
            return (0, 0, 0, 0)  # ragged coat hem
        if j == 0:
            return pick(STRAP)
        return pick(COAT) if j < 2 else pick(COAT_D)
    cube("pelvis", pelvis)

    def leg(s, i, j, W, H):
        if s == "down":
            return pick(BOOT)
        if s == "up":
            return pick(PANTS)
        if j >= H - 3:
            return pick(BOOT) if j > H - 3 else solid((54, 44, 36))
        if s == "north" and j == 3 and i in (1, 2):
            return solid((96, 90, 76))  # knee patch
        return pick(PANTS)
    cube("right_leg", leg)

    def upper(s, i, j, W, H):
        if s == "down":
            return pick(SKIN_D)
        if j >= H - 2:
            return pick(COAT_D)  # rolled sleeve
        return pick(COAT)
    cube("right_upper", upper)

    def lower(s, i, j, W, H):
        if s in ("up", "down"):
            return pick(SKIN_D)
        if s == "north" and j == 2 and i == 1:
            return solid(STITCH)
        return pick(SKIN)
    cube("right_lower", lower)

    def fist(s, i, j, W, H):
        if s == "down":
            return pick(SKIN_D)
        if s == "north" and j == H - 1:
            return pick(SKIN_D) if i % 2 else solid((60, 58, 50))  # dirty knuckles
        return pick(SKIN)
    cube("right_fist", fist)

    def shaft(s, i, j, W, H):
        if s in ("up", "down"):
            return pick(SHAFT)
        return pick(SHAFT) if j % 5 else solid((86, 62, 40))
    cube("shaft", shaft)

    def blade(s, i, j, W, H):
        if s in ("north", "south"):
            if j == H - 1 and i in (0, W - 1):
                return (0, 0, 0, 0)
            if rng.random() < 0.2:
                return pick(RUST)
            if j == H - 1:
                return pick(IRON)
            return pick(IRON) if j else pick(IRON_D)
        return pick(IRON_D)
    cube("blade", blade)
    cube("grip", lambda s, i, j, W, H: pick(SHAFT))

    # coffin: planks, nails, a green glow leaking from the cracks
    def coffin(s, i, j, W, H):
        if s == "south":  # the inside, seen only when the lid opens: darkness and two eyes
            if (i, j) in ((3, 4), (5, 4)):
                return solid(GLOW[0])
            if (i, j) in ((3, 5), (5, 5)):
                return solid(GLOW[2])
            return solid((20, 18, 14)) if 1 <= i <= W - 2 and 1 <= j <= H - 2 else pick(WOOD)
        if s in ("up", "down"):
            return pick(WOOD)
        if s == "north":
            return pick(WOOD) if j % 4 else solid(WOOD_D)
        if j % 4 == 0:
            return solid(WOOD_D)
        if j in (6, 7) and i == 1 and s == "east":
            return solid(GLOW[2])
        return pick(WOOD)
    cube("coffin", coffin)

    def lid(s, i, j, W, H):
        if s == "south":
            if i in (0, W - 1) or j in (0, H - 1):
                return solid(WOOD_D)
            if (i == 4 and 2 <= j <= 9) or (j == 4 and 2 <= i <= 6):
                return solid((150, 140, 90))  # cross nailed to the lid
            if j == 11 and i in (2, 3) or j == 12 and i == 3:
                return solid(GLOW[1])  # crack with glow
            if (i, j) in ((1, 1), (7, 1), (1, 14), (7, 14)):
                return solid(NAIL)
            return pick(WOOD)
        if s == "north":
            return pick(WOOD)
        return solid(WOOD_D) if j % 4 == 0 else pick(WOOD)
    cube("lid", lid)
    return img


# ---------------- animations ----------------
C, L = "catmullrom", "linear"


def K(t, v, interp=C):
    return (t, list(v), interp)


def legs_pos(keys):
    return {"body": keys, "right_leg": keys, "left_leg": keys}


_burrow_y = [K(0, [0, 0, 0]), K(0.5, [0, 0.5, 0]), K(0.7, [0, -1, 0]), K(1.0, [0, -6, 0]), K(1.3, [0, -18, 0]),
             K(1.55, [0, -32, 0], L), K(2.1, [0, -32, 0], L), K(2.3, [0, -14, 0]), K(2.45, [0, 4, 0]),
             K(2.7, [0, 0, 0]), K(2.85, [0, -0.8, 0]), K(3.2, [0, 0, 0])]

ANIMS = {
    "idle": {"length": 2.4, "loop": "loop", "bones": {
        "body": {"position": [K(0, [0, 0, 0]), K(1.2, [0, -0.4, 0]), K(2.4, [0, 0, 0])]},
        "chest": {"rotation": [K(0, [0, 0, 0]), K(1.2, [3, 0, 0]), K(2.4, [0, 0, 0])]},
        "head": {"rotation": [K(0, [0, 0, 0]), K(0.6, [2, 5, 4]), K(1.8, [2, -5, -3]), K(2.4, [0, 0, 0])]},
        "jaw": {"rotation": [K(0, [0, 0, 0]), K(1.2, [6, 0, 0]), K(2.4, [0, 0, 0])]},
        "right_arm": {"rotation": [K(0, [-8, 0, 0]), K(1.2, [-10, 0, 2]), K(2.4, [-8, 0, 0])]},
        "shovel": {"rotation": [K(0, [8, 0, 0]), K(1.2, [10, 0, -2]), K(2.4, [8, 0, 0])]},
        "left_arm": {"rotation": [K(0, [0, 0, -5]), K(1.2, [-7, 0, -7]), K(2.4, [0, 0, -5])]},
        "left_forearm": {"rotation": [K(0, [-15, 0, 0]), K(1.2, [-22, 0, 0]), K(2.4, [-15, 0, 0])]},
        "coffin": {"rotation": [K(0, [0, 0, 0]), K(1.2, [0, 0, 1.5]), K(2.4, [0, 0, 0])]},
        "lid": {"rotation": [K(0, [0, 0, 0]), K(1.4, [0, 0, 0]), K(1.6, [0, 16, 0]), K(1.9, [0, 14, 0]),
                             K(2.05, [0, 0, 0]), K(2.4, [0, 0, 0])]},
        "hat": {"rotation": [K(0, [0, 0, 0]), K(1.2, [-2, 0, 0]), K(2.4, [0, 0, 0])]},
    }},
    "walk": {"length": 1.0, "loop": "loop", "bones": {
        "body": {"rotation": [K(0, [0, -5, 3]), K(0.5, [0, 5, -3]), K(1, [0, -5, 3])],
                 "position": [K(0, [0, 0, 0]), K(0.25, [0, 0.8, 0]), K(0.5, [0, 0, 0]), K(0.75, [0, 0.8, 0]), K(1, [0, 0, 0])]},
        "chest": {"rotation": [K(0, [6, 0, 0]), K(0.25, [8, 0, 0]), K(0.5, [6, 0, 0]), K(0.75, [8, 0, 0]), K(1, [6, 0, 0])]},
        "head": {"rotation": [K(0, [-6, 4, -3]), K(0.5, [-6, -4, 3]), K(1, [-6, 4, -3])]},
        "jaw": {"rotation": [K(0, [4, 0, 0]), K(0.5, [8, 0, 0]), K(1, [4, 0, 0])]},
        "right_leg": {"rotation": [K(0, [-25, 0, 0]), K(0.5, [25, 0, 0]), K(1, [-25, 0, 0])]},
        "left_leg": {"rotation": [K(0, [25, 0, 0]), K(0.5, [-25, 0, 0]), K(1, [25, 0, 0])]},
        "right_arm": {"rotation": [K(0, [5, 0, 0]), K(0.5, [-18, 0, 0]), K(1, [5, 0, 0])]},
        "shovel": {"rotation": [K(0, [-4, 0, 0]), K(0.5, [16, 0, 0]), K(1, [-4, 0, 0])]},
        "left_arm": {"rotation": [K(0, [-28, 0, -5]), K(0.5, [24, 0, -5]), K(1, [-28, 0, -5])]},
        "left_forearm": {"rotation": [K(0, [-25, 0, 0]), K(0.5, [-10, 0, 0]), K(1, [-25, 0, 0])]},
        "coffin": {"rotation": [K(0, [2, 0, 3]), K(0.5, [2, 0, -3]), K(1, [2, 0, 3])]},
        "lid": {"rotation": [K(0, [0, 0, 0]), K(0.25, [0, 5, 0]), K(0.5, [0, 0, 0]), K(0.75, [0, 4, 0]), K(1, [0, 0, 0])]},
        "hat": {"rotation": [K(0, [0, 0, 0]), K(0.25, [-3, 0, 0]), K(0.5, [0, 0, 0]), K(0.75, [-3, 0, 0]), K(1, [0, 0, 0])]},
    }},
    "attack": {"length": 1.0, "loop": "once", "bones": {
        "body": {"position": [K(0, [0, 0, 0]), K(0.35, [0, 1, 0]), K(0.5, [0, -0.8, 0]), K(1, [0, 0, 0])]},
        "chest": {"rotation": [K(0, [0, 0, 0]), K(0.35, [-14, -12, 0]), K(0.5, [24, 6, 0]), K(0.7, [20, 4, 0]), K(1, [0, 0, 0])]},
        "head": {"rotation": [K(0, [0, 0, 0]), K(0.35, [-16, 0, 0]), K(0.5, [8, 0, 0]), K(1, [0, 0, 0])]},
        "jaw": {"rotation": [K(0, [0, 0, 0]), K(0.35, [12, 0, 0]), K(0.5, [28, 0, 0]), K(0.75, [26, 0, 0]), K(1, [0, 0, 0])]},
        "right_arm": {"rotation": [K(0, [-8, 0, 0]), K(0.35, [-165, 0, -8]), K(0.5, [-45, 0, 0], L), K(0.75, [-40, 0, 0]), K(1, [-8, 0, 0])]},
        "right_forearm": {"rotation": [K(0, [0, 0, 0]), K(0.35, [-30, 0, 0]), K(0.5, [0, 0, 0]), K(1, [0, 0, 0])]},
        "shovel": {"rotation": [K(0, [8, 0, 0]), K(0.35, [10, 0, 0]), K(0.5, [-25, 0, 0]), K(0.75, [-22, 0, 0]), K(1, [8, 0, 0])]},
        "left_arm": {"rotation": [K(0, [0, 0, -5]), K(0.35, [-70, 0, -25]), K(0.5, [10, 0, -15]), K(1, [0, 0, -5])]},
        "left_forearm": {"rotation": [K(0, [-15, 0, 0]), K(0.35, [-40, 0, 0]), K(1, [-15, 0, 0])]},
        "right_leg": {"rotation": [K(0, [0, 0, 0]), K(0.35, [10, 0, 0]), K(0.5, [-14, 0, 0]), K(1, [0, 0, 0])]},
        "left_leg": {"rotation": [K(0, [0, 0, 0]), K(0.35, [-10, 0, 0]), K(0.5, [12, 0, 0]), K(1, [0, 0, 0])]},
        "coffin": {"rotation": [K(0, [0, 0, 0]), K(0.35, [-6, 0, 0]), K(0.5, [10, 0, 0]), K(0.7, [-3, 0, 0]), K(1, [0, 0, 0])]},
        "lid": {"rotation": [K(0, [0, 0, 0]), K(0.45, [0, 0, 0]), K(0.55, [0, 24, 0]), K(0.75, [0, 0, 0]), K(1, [0, 0, 0])]},
        "hat": {"rotation": [K(0, [0, 0, 0]), K(0.35, [-10, 0, 0]), K(0.55, [6, 0, 0]), K(1, [0, 0, 0])]},
    }},
    "burrow": {"length": 3.2, "loop": "once", "bones": {
        "body": {"position": _burrow_y,
                 "rotation": [K(0, [0, 0, 0]), K(0.9, [0, 0, 0]), K(1.1, [0, 0, 6]), K(1.3, [0, 0, -6]), K(1.55, [0, 0, 0])]},
        "right_leg": {"position": _burrow_y,
                      "rotation": [K(0, [0, 0, 0]), K(2.1, [0, 0, 0]), K(2.45, [-20, 0, 8]), K(2.7, [0, 0, 0])]},
        "left_leg": {"position": _burrow_y,
                     "rotation": [K(0, [0, 0, 0]), K(2.1, [0, 0, 0]), K(2.45, [20, 0, -8]), K(2.7, [0, 0, 0])]},
        "chest": {"rotation": [K(0, [0, 0, 0]), K(0.5, [-10, 0, 0]), K(0.7, [32, 0, 0]), K(1.55, [30, 0, 0]),
                               K(2.1, [30, 0, 0]), K(2.45, [-16, 0, 0]), K(2.7, [-8, 0, 0]), K(3.2, [0, 0, 0])]},
        "head": {"rotation": [K(0, [0, 0, 0]), K(0.5, [-10, 0, 0]), K(0.7, [10, 0, 0]), K(2.1, [10, 0, 0]),
                              K(2.45, [-26, 0, 0]), K(2.9, [-20, 0, 0]), K(3.2, [0, 0, 0])]},
        "jaw": {"rotation": [K(0, [0, 0, 0]), K(0.5, [16, 0, 0]), K(0.7, [4, 0, 0]), K(2.1, [4, 0, 0]),
                             K(2.45, [36, 0, 0]), K(2.9, [30, 0, 0]), K(3.2, [0, 0, 0])]},
        "right_arm": {"rotation": [K(0, [-8, 0, 0]), K(0.5, [-150, 0, 0]), K(0.7, [-25, 0, 0], L), K(0.95, [-60, 0, 0]),
                                   K(1.15, [-20, 0, 0]), K(1.35, [-60, 0, 0]), K(1.55, [-30, 0, 0]),
                                   K(2.1, [-30, 0, 0]), K(2.45, [-170, 0, -15]), K(2.9, [-150, 0, -10]), K(3.2, [-8, 0, 0])]},
        "shovel": {"rotation": [K(0, [8, 0, 0]), K(0.5, [10, 0, 0]), K(0.7, [-10, 0, 0]), K(2.1, [-10, 0, 0]),
                                K(2.45, [0, 0, 0]), K(3.2, [8, 0, 0])]},
        "left_arm": {"rotation": [K(0, [0, 0, -5]), K(0.5, [-40, 0, -20]), K(0.8, [-100, 0, -10]), K(1.0, [-40, 0, -10]),
                                  K(1.2, [-100, 0, -10]), K(1.4, [-40, 0, -10]), K(1.55, [-80, 0, -10]),
                                  K(2.1, [-80, 0, -10]), K(2.45, [-170, 0, 15]), K(2.9, [-150, 0, 10]), K(3.2, [0, 0, -5])]},
        "left_forearm": {"rotation": [K(0, [-15, 0, 0]), K(0.8, [-30, 0, 0]), K(2.45, [-5, 0, 0]), K(3.2, [-15, 0, 0])]},
        "coffin": {"rotation": [K(0, [0, 0, 0]), K(0.7, [-8, 0, 0]), K(1.0, [4, 0, 4]), K(1.3, [-4, 0, -4]),
                                K(1.55, [0, 0, 0]), K(2.45, [12, 0, 0]), K(2.7, [-5, 0, 0]), K(3.2, [0, 0, 0])]},
        "lid": {"rotation": [K(0, [0, 0, 0]), K(2.3, [0, 0, 0]), K(2.45, [0, 40, 0]), K(2.75, [0, 30, 0]),
                             K(2.95, [0, 0, 0]), K(3.2, [0, 0, 0])]},
        "hat": {"rotation": [K(0, [0, 0, 0]), K(2.3, [0, 0, 0]), K(2.45, [-18, 0, 6]), K(2.75, [6, 0, -3]), K(3.2, [0, 0, 0])]},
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
