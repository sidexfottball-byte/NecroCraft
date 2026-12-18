"""Software preview renderer for the Crypt Lanternkeeper (mimics Blockbench conventions)."""
import math, random, sys
import numpy as np
from PIL import Image, ImageDraw, ImageFont, ImageFilter
sys.path.insert(0, __import__("os").path.dirname(__import__("os").path.abspath(__file__)))
from model import BONES, CUBES, ANIMS, box_uv_faces, cube_size, make_texture, sample

OUT = sys.argv[1]
SS = 2
W = H = 420
RW, RH = W * SS, H * SS

TEX = np.asarray(make_texture()).astype(np.float32)

# ---- ground texture (grass top / side), 16x16 each, vanilla-ish ----
grng = np.random.RandomState(3)
def grass_top():
    base = np.array([[94, 150, 56], [84, 138, 50], [104, 160, 62], [76, 128, 46]], np.float32)
    t = base[grng.randint(0, 4, (16, 16))]
    return np.dstack([t, np.full((16, 16), 255, np.float32)])
def grass_side():
    dirt = np.array([[134, 96, 67], [121, 85, 58], [150, 108, 74], [110, 78, 54]], np.float32)
    t = dirt[grng.randint(0, 4, (16, 16))]
    g = np.array([[94, 150, 56], [84, 138, 50], [104, 160, 62]], np.float32)
    for x in range(16):
        d = 3 + grng.randint(0, 3)
        t[:d, x] = g[grng.randint(0, 3, d)]
    return np.dstack([t, np.full((16, 16), 255, np.float32)])
GTOP, GSIDE = grass_top(), grass_side()
# darker night tint for ground
GTOP[..., :3] *= 0.55; GSIDE[..., :3] *= 0.55


def rot(axis, deg):
    a = math.radians(deg); c, s = math.cos(a), math.sin(a)
    m = np.eye(4)
    if axis == 'x': m[1:3, 1:3] = [[c, -s], [s, c]]
    if axis == 'y': m[0, 0], m[0, 2], m[2, 0], m[2, 2] = c, s, -s, c
    if axis == 'z': m[0:2, 0:2] = [[c, -s], [s, c]]
    return m

def trans(v):
    m = np.eye(4); m[:3, 3] = v; return m

def scale(v):
    return np.diag([v[0], v[1], v[2], 1.0])


def bone_mats(anim, t):
    chans = ANIMS[anim]["bones"] if anim else {}
    mats = {}
    for name, parent, pivot in BONES:
        ch = chans.get(name, {})
        r = sample(ch["rotation"], t) if "rotation" in ch else [0, 0, 0]
        p = sample(ch["position"], t) if "position" in ch else [0, 0, 0]
        s = sample(ch["scale"], t) if "scale" in ch else [1, 1, 1]
        local = (trans([-p[0], p[1], p[2]]) @ trans(pivot) @ rot('z', r[2]) @ rot('y', -r[1]) @ rot('x', -r[0])
                 @ scale(s) @ trans([-x for x in pivot]))
        mats[name] = (mats[parent] if parent else np.eye(4)) @ local
    return mats


def face_corners(a, b):
    ax, ay, az = a; bx, by, bz = b
    return {
        "north": [(bx, by, az), (ax, by, az), (ax, ay, az), (bx, ay, az)],
        "south": [(ax, by, bz), (bx, by, bz), (bx, ay, bz), (ax, ay, bz)],
        "east": [(bx, by, bz), (bx, by, az), (bx, ay, az), (bx, ay, bz)],
        "west": [(ax, by, az), (ax, by, bz), (ax, ay, bz), (ax, ay, az)],
        "up": [(ax, by, az), (bx, by, az), (bx, by, bz), (ax, by, bz)],
        "down": [(ax, ay, bz), (bx, ay, bz), (bx, ay, az), (ax, ay, az)],
    }


class Cam:
    def __init__(self, yaw, pitch, dist, target, fov=34):
        y, p = math.radians(yaw), math.radians(pitch)
        self.eye = np.array(target) + dist * np.array([math.sin(y) * math.cos(p), math.sin(p), -math.cos(y) * math.cos(p)])
        f = np.array(target) - self.eye; f /= np.linalg.norm(f)
        r = np.cross(f, [0, 1, 0]); r /= np.linalg.norm(r)
        u = np.cross(r, f)
        self.f, self.r, self.u = f, r, u
        self.F = (RH / 2) / math.tan(math.radians(fov / 2))

    def proj(self, P):
        d = P - self.eye
        x, y, z = d @ self.r, d @ self.u, d @ self.f
        return np.stack([RW / 2 + x / z * self.F, RH / 2 - y / z * self.F, z], -1)


def raster(img, zb, cam, quads):
    """quads: list of (corners3d(4,3), uvs(4,2), tex, clamp(x0,y0,x1,y1), shade, emissive_ok)"""
    for P, UV, tex, cl, shade in quads:
        S = cam.proj(np.array(P, np.float64))
        if np.any(S[:, 2] < 1): continue
        for tri in ((0, 1, 2), (0, 2, 3)):
            s = S[list(tri)]; uv = UV[list(tri)]
            x0, x1 = int(max(0, np.floor(s[:, 0].min()))), int(min(RW - 1, np.ceil(s[:, 0].max())))
            y0, y1 = int(max(0, np.floor(s[:, 1].min()))), int(min(RH - 1, np.ceil(s[:, 1].max())))
            if x1 < x0 or y1 < y0: continue
            xs, ys = np.meshgrid(np.arange(x0, x1 + 1) + 0.5, np.arange(y0, y1 + 1) + 0.5)
            (ax, ay), (bx, by), (cx, cy) = s[:, :2]
            den = (by - cy) * (ax - cx) + (cx - bx) * (ay - cy)
            if abs(den) < 1e-9: continue
            l0 = ((by - cy) * (xs - cx) + (cx - bx) * (ys - cy)) / den
            l1 = ((cy - ay) * (xs - cx) + (ax - cx) * (ys - cy)) / den
            l2 = 1 - l0 - l1
            m = (l0 >= -1e-6) & (l1 >= -1e-6) & (l2 >= -1e-6)
            if not m.any(): continue
            iw = 1 / s[:, 2]
            w = l0 * iw[0] + l1 * iw[1] + l2 * iw[2]
            u = (l0 * uv[0, 0] * iw[0] + l1 * uv[1, 0] * iw[1] + l2 * uv[2, 0] * iw[2]) / w
            v = (l0 * uv[0, 1] * iw[0] + l1 * uv[1, 1] * iw[1] + l2 * uv[2, 1] * iw[2]) / w
            pu = np.clip(np.floor(u).astype(int), cl[0], cl[2] - 1)
            pv = np.clip(np.floor(v).astype(int), cl[1], cl[3] - 1)
            col = tex[pv, pu]
            zsub = zb[y0:y1 + 1, x0:x1 + 1]
            m &= (col[..., 3] > 25) & (w > zsub)
            if not m.any(): continue
            rgb = col[..., :3].copy()
            glow = (rgb[..., 1] > 200) & (rgb[..., 2] > 200) & (rgb[..., 0] < 190)
            k = np.where(glow, 1.0, shade)[..., None]
            sub = img[y0:y1 + 1, x0:x1 + 1]
            sub[m] = (rgb * k)[m]
            zsub[m] = w[m]


def shade_for(n):
    n = n / (np.linalg.norm(n) + 1e-9)
    top = 1.0 if n[1] > 0 else 0.5
    return 1.12 * (0.62 * n[0] ** 2 + 0.82 * n[2] ** 2 + top * n[1] ** 2)


def mob_quads(mats):
    quads = []
    for name, bone, a, b, off in CUBES:
        M = mats[bone]
        fr = box_uv_faces(cube_size((name, bone, a, b, off)), off)
        for face, pts in face_corners(a, b).items():
            P = (M @ np.c_[np.array(pts), np.ones(4)].T).T[:, :3]
            x1, y1, x2, y2 = fr[face]
            UV = np.array([(x1, y1), (x2, y1), (x2, y2), (x1, y2)], np.float64)
            cl = tuple(int(round(q)) for q in (min(x1, x2), min(y1, y2), max(x1, x2), max(y1, y2)))
            n = np.cross(P[1] - P[0], P[3] - P[0])
            quads.append((P, UV, TEX, cl, shade_for(n)))
    return quads


def ground_quads():
    quads = []
    N = 2
    for gx in range(-N, N + 1):
        for gz in range(-N, N + 1):
            a = (gx * 16 - 8, -16, gz * 16 - 8); b = (gx * 16 + 8, 0, gz * 16 + 8)
            fc = face_corners(a, b)
            UV = np.array([(0, 0), (16, 0), (16, 16), (0, 16)], np.float64)
            quads.append((np.array(fc["up"], float), UV, GTOP, (0, 0, 16, 16), 1.0))
            for face, cond, sh in (("north", gz == -N, 0.8), ("west", gx == -N, 0.6), ("east", gx == N, 0.6), ("south", gz == N, 0.8)):
                if cond:
                    quads.append((np.array(fc[face], float), UV, GSIDE, (0, 0, 16, 16), sh))
    return quads

GROUND = ground_quads()

yy = np.linspace(0, 1, RH)[:, None, None]
BG = (np.array([12, 12, 30], np.float32) * (1 - yy) + np.array([34, 28, 54], np.float32) * yy) * np.ones((RH, RW, 3))
srng = np.random.RandomState(11)
for _ in range(90):
    x, y = srng.randint(0, RW - 4), srng.randint(0, RH // 2)
    BG[y:y + SS, x:x + SS] = 150 + srng.randint(0, 80)

try:
    FONT = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 17)
    FONT_S = ImageFont.truetype("/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf", 13)
except Exception:
    FONT = FONT_S = ImageFont.load_default()

prng = random.Random(5)
PARTS = [(prng.uniform(0, 6.28), prng.uniform(8, 18), prng.uniform(0, 14), prng.uniform(0.3, 1.6)) for _ in range(26)]


def render(anim, t, yaw, label, sub):
    img = BG.copy(); zb = np.zeros((RH, RW))
    cam = Cam(yaw, 12, 98, (0, 16, 0))
    mats = bone_mats(anim, t)
    quads = GROUND + mob_quads(mats)
    # soul particles
    lan = (mats["lantern"] @ np.array([5.5, 4, 0, 1]))[:3]
    if anim == "soul_harvest" and 0.3 < t < 2.1:
        for ang, rad, h, ph in PARTS:
            life = ((t - 0.3) * 0.9 + ph) % 1.0
            start = np.array([math.cos(ang) * rad, h * 0.6 + 1, math.sin(ang) * rad])
            p = start + (lan - start) * (life ** 1.5)
            sz = 0.45 * (1 - life) + 0.2
            pts = [p + np.array(d) * sz for d in [(-1, 1, 0), (1, 1, 0), (1, -1, 0), (-1, -1, 0)]]
            quads.append((np.array(pts), np.array([(0, 0), (1, 0), (1, 1), (0, 1)], float),
                          np.array([[[150, 250, 255, 255]]], np.float32), (0, 0, 1, 1), 1.0))
    raster(img, zb, cam, quads)
    # lantern glow
    s = cam.proj(lan[None])[0]
    gy, gx = np.mgrid[0:RH, 0:RW]
    inten = 0.55 if anim != "soul_harvest" else 0.55 + 0.35 * math.sin(min(1, t / 0.5) * math.pi / 2) * (1 if t < 2.0 else max(0, (2.4 - t) / 0.4))
    g = np.exp(-((gx - s[0]) ** 2 + (gy - s[1]) ** 2) / (2 * (34 * SS) ** 2)) * inten
    img = img + g[..., None] * np.array([60, 200, 220])
    im = Image.fromarray(np.clip(img, 0, 255).astype(np.uint8)).resize((W, H), Image.LANCZOS)
    d = ImageDraw.Draw(im)
    d.text((14, 12), "Фонарщик Склепов", font=FONT, fill=(170, 250, 255))
    d.text((14, H - 30), label, font=FONT, fill=(235, 230, 245))
    d.text((W - 14 - d.textlength(sub, font=FONT_S), H - 27), sub, font=FONT_S, fill=(150, 145, 170))
    return im


if __name__ == "__main__":
    FPS = 20
    frames = []
    plan = [("idle", "Покой", 2), ("float", "Полёт", 3), ("attack", "Удар фонарём", 2), ("soul_harvest", "Жатва душ", 1)]
    fi = 0
    for anim, label, reps in plan:
        L = ANIMS[anim]["length"]
        once = ANIMS[anim]["loop"] == "once"
        total = L * reps + (0.25 * reps if once else 0)
        n = int(round(total * FPS))
        for k in range(n):
            tt = k / FPS
            if once:
                per = L + 0.25; tt = min(tt % per, L)
            else:
                tt = tt % L
            yaw = 28 + 22 * math.sin(fi / FPS * 0.55)
            frames.append(render(anim, tt, yaw, label, anim))
            fi += 1
    frames[0].save(f"{OUT}/preview_first.png")
    # preview still: soul harvest peak
    render("soul_harvest", 1.2, 30, "Жатва душ", "soul_harvest").save(f"{OUT}/preview.png")
    import os
    os.makedirs(OUT + "/frames", exist_ok=True)
    for i, f in enumerate(frames):
        f.save(f"{OUT}/frames/f{i:04d}.png")
    print("frames", len(frames))
