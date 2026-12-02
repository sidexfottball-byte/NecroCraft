"""Render Drill Spider studio preview PNG and smooth 20fps combat/movement GIF."""
import json
import math
import random
from pathlib import Path

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont

import drill_spider as d
from shieldbearer_animation import CUBE_FACES, rotation

ROOT = Path(__file__).resolve().parents[2]
MODEL = ROOT / "models/blockbench/drill_spider.bbmodel"
TEX = ROOT / "models/blockbench/drill_spider.png"
OUT = ROOT.parent.parent / "outputs/drill-spider"


def load_font(size):
    for candidate in (
        r"C:\Windows\Fonts\segoeui.ttf",
        r"C:\Windows\Fonts\arial.ttf",
        r"C:\Windows\Fonts\tahoma.ttf",
    ):
        if Path(candidate).exists():
            try:
                return ImageFont.truetype(candidate, size)
            except OSError:
                pass
    return ImageFont.load_default(size=size)


def load_model():
    data = json.loads(MODEL.read_text(encoding="utf-8"))
    tex = Image.open(TEX).convert("RGBA")
    by_id = {el["uuid"]: el for el in data["elements"]}
    groups, geometry = {}, {}

    def collect(group, parent=None):
        groups[group["name"]] = (group, parent)
        for child in group["children"]:
            if isinstance(child, str):
                geometry.setdefault(group["name"], []).append(by_id[child])
            else:
                collect(child, group["name"])

    for node in data["outliner"]:
        collect(node)
    return tex, groups, geometry


def unit(v):
    v = np.asarray(v, dtype=float)
    n = np.linalg.norm(v)
    return v / n if n > 1e-8 else v


def posed_quads(groups, geometry, clip, tick, world_offset=(0.0, 0.0, 0.0)):
    state = d.pose(clip, tick)
    transforms = {}
    for name, (group, parent) in groups.items():
        angles, shift, *size = state[name]
        basis = rotation(angles)
        if size:
            basis = basis @ np.diag(size[0])
        pivot = np.asarray(group["origin"], dtype=float)
        pos = pivot - basis @ pivot + np.asarray(shift, dtype=float)
        if parent:
            pbase, ppos = transforms[parent]
            pos = pbase @ pos + ppos
            basis = pbase @ basis
        transforms[name] = (basis, pos)

    ox, oy, oz = world_offset
    off = np.array([ox, oy, oz], dtype=float)
    quads = []
    for name, els in geometry.items():
        B, P = transforms[name]
        for el in els:
            origin = np.asarray(el["origin"], dtype=float)
            turn = rotation(el.get("rotation", [0, 0, 0]))
            x, y, z = el["from"]
            u, v, w = el["to"]
            corners = np.asarray(((x, y, z), (u, y, z), (u, v, z), (x, v, z), (x, y, w), (u, y, w), (u, v, w), (x, v, w)))
            corners = (origin + (corners - origin) @ turn.T) @ B.T + P + off
            glow = el.get("light_emission", 0) > 0
            for side, face in el["faces"].items():
                quads.append(([tuple(corners[i]) for i in CUBE_FACES[side]], face["uv"], glow))
    return quads


def render_scene(
    tex,
    quads,
    size,
    view,
    zoom,
    focus,
    shadow=True,
    ground_y=0.0,
    clip_above_ground=False,
    particles=(),
    ground_grid_z=None,
):
    w, h = size
    im = Image.new("RGBA", size)
    draw = ImageDraw.Draw(im)
    for y in range(h):
        f = y / max(1, h - 1)
        draw.line((0, y, w, y), fill=(36 + int(f * 8), 36 + int(f * 8), 41 + int(f * 8), 255))

    cam = unit(view)
    world_up = np.array([0.0, 1.0, 0.0])
    if abs(np.dot(cam, world_up)) > 0.99:
        right = unit(np.cross([0.0, 0.0, 1.0], cam))
    else:
        right = unit(np.cross(world_up, cam))
    up = unit(np.cross(cam, right))
    sun = unit([-0.45, 1.0, -0.68])
    focus_arr = np.asarray(focus, dtype=float)

    def proj(p):
        v = np.asarray(p, dtype=float) - focus_arr
        return w / 2.0 + float(np.dot(v, right)) * zoom, h / 2.0 - float(np.dot(v, up)) * zoom

    if ground_grid_z is not None:
        # Subtle stone floor plane lines moving relative to spider to show speed/stride clearly.
        for gz in range(-60, 65, 12):
            zz = gz + (ground_grid_z % 12.0)
            p1 = proj((-36, ground_y, zz))
            p2 = proj((36, ground_y, zz))
            draw.line((p1, p2), fill=(52, 52, 59, 170), width=1)
        for gx in (-24, -12, 0, 12, 24):
            p1 = proj((gx, ground_y, -48))
            p2 = proj((gx, ground_y, 48))
            draw.line((p1, p2), fill=(50, 50, 56, 130), width=1)

    if shadow:
        plate = Image.new("RGBA", size, (0, 0, 0, 0))
        sd = ImageDraw.Draw(plate)
        sd.polygon(
            [proj((17.0 * math.cos(i * math.tau / 48), ground_y, -2.0 + 23.0 * math.sin(i * math.tau / 48))) for i in range(48)],
            fill=(10, 10, 13, 155),
        )
        im.alpha_composite(plate.filter(ImageFilter.GaussianBlur(max(1.0, zoom * 0.55))))

    drawn = []
    for pts3, uv, glow in quads:
        if clip_above_ground and max(pt[1] for pt in pts3) <= ground_y + 0.15:
            continue
        if clip_above_ground and min(pt[1] for pt in pts3) < ground_y:
            pts3 = [(pt[0], max(ground_y, pt[1]), pt[2]) for pt in pts3]
        p0, p1, p2, p3 = [np.asarray(x, dtype=float) for x in pts3]
        n = np.cross(p1 - p0, p3 - p0)
        ln = np.linalg.norm(n)
        if ln < 1e-6:
            continue
        n /= ln
        if np.dot(n, cam) <= 1e-5:
            continue
        depth = sum(float(np.dot(np.asarray(x), cam)) for x in pts3) / 4.0
        drawn.append((depth, pts3, n, uv, glow))

    for _, pts3, n, uv, glow in sorted(drawn, key=lambda item: item[0]):
        pts = [proj(v) for v in pts3]
        px = max(0, math.floor(min(x for x, y in pts)))
        py = max(0, math.floor(min(y for x, y in pts)))
        X = min(w, math.ceil(max(x for x, y in pts)))
        Y = min(h, math.ceil(max(y for x, y in pts)))
        if X <= px or Y <= py:
            continue
        a, b, _, c = [(x - px, y - py) for x, y in pts]
        ax, ay = a
        dx, dy = (b[0] - ax, b[1] - ay)
        ex, ey = (c[0] - ax, c[1] - ay)
        det = dx * ey - dy * ex
        if abs(det) < 0.01:
            continue
        u0, v0, u1, v1 = uv
        tc = tex.crop((int(math.floor(u0)), int(math.floor(v0)), int(math.ceil(u1)), int(math.ceil(v1))))
        uw, vh = tc.size

        def coeff(m, k):
            A = (m * ey - k * dy) / det
            B = (k * dx - m * ex) / det
            return A, B, -A * ax - B * ay

        affine = coeff(uw, 0) + coeff(0, vh)
        tc = tc.transform((X - px, Y - py), Image.Transform.AFFINE, affine, Image.Resampling.NEAREST)
        if not glow:
            shade = 0.62 + 0.36 * max(0.0, float(np.dot(n, sun))) + 0.08 * max(0.0, float(n[1]))
            tc = tc.point([max(0, min(255, round(i * shade))) for i in range(256)] * 3 + list(range(256)))
        mask = Image.new("L", tc.size, 0)
        ImageDraw.Draw(mask).polygon([(x - px, y - py) for x, y in pts], fill=255)
        tc.putalpha(ImageChops.multiply(tc.getchannel("A"), mask))
        im.alpha_composite(tc, (px, py))

    if particles:
        pd = ImageDraw.Draw(im)
        for p3, r, col in sorted(particles, key=lambda item: float(np.dot(np.asarray(item[0]), cam))):
            sx, sy = proj(p3)
            sr = max(1.5, r * zoom * 0.28)
            pd.rectangle((sx - sr, sy - sr, sx + sr, sy + sr), fill=col)

    return im.convert("RGB")


def build_preview(tex, groups, geometry):
    f_title = load_font(36)
    f_sub = load_font(17)
    f_label = load_font(15)
    f_foot = load_font(13)

    sheet = Image.new("RGB", (1280, 860), (34, 34, 39))
    d_draw = ImageDraw.Draw(sheet)
    d_draw.text((28, 18), "ПАУК-БУРИЛЬЩИК", font=f_title, fill=(236, 236, 240))
    d_draw.text((30, 62), "Приспешник Серой Матки  /  Blockbench", font=f_sub, fill=(165, 165, 174))

    def panel(x, y, w, h, quads, view, zoom, focus, label, shadow=True):
        img = render_scene(tex, quads, (w, h), view, zoom, focus, shadow=shadow)
        sheet.paste(img, (x, y))
        d_draw.rectangle((x, y, x + w - 1, y + h - 1), outline=(72, 72, 82))
        if label:
            d_draw.text((x + 12, y + h - 28), label, font=f_label, fill=(224, 224, 230))

    q_idle = posed_quads(groups, geometry, "idle", 0)
    q_pinch = posed_quads(groups, geometry, "pinch", 6)

    panel(28, 96, 750, 440, q_idle, (-0.75, 0.44, -1.0), 10.5, (0, 6.2, -3.0), "Обычная стойка")
    panel(794, 96, 458, 440, q_pinch, (-0.70, 0.40, -1.0), 8.2, (0, 6.2, -4.0), "Раскрытые буры")

    ortho = [
        (28, 552, 294, 252, (0.0, 0.10, -1.0), 6.2, (0, 5.5, 0), "Вид спереди", True),
        (338, 552, 294, 252, (1.0, 0.10, 0.0), 5.0, (0, 6.0, -2.5), "Вид сбоку", True),
        (648, 552, 294, 252, (0.0, 0.12, 1.0), 6.2, (0, 6.0, 0), "Вид сзади", True),
        (958, 552, 294, 252, (0.0, 1.0, 0.02), 4.1, (0, 0, -3.5), "Вид сверху", False),
    ]
    for x, y, w, h, view, z, foc, lbl, sh in ortho:
        panel(x, y, w, h, q_idle, view, z, foc, lbl, shadow=sh)

    d_draw.text((28, 822), "NecroCraft  /  Пиксельная текстура 64 × 64", font=f_foot, fill=(145, 145, 155))
    sheet.save(OUT / "drill-spider-preview.png", optimize=True)
    print("Saved drill-spider-preview.png")


def build_combat_gif(tex, groups, geometry):
    f_label = load_font(18)
    size = (560, 360)
    cam = (-0.78, 0.44, -1.0)
    zoom = 7.4
    focus = (0.0, 5.0, -2.0)

    frames = []
    rng = random.Random(2026)

    def add_frame(quads, label, shadow=True, clip_ground=False, particles=(), grid_z=None):
        im = render_scene(
            tex,
            quads,
            size,
            cam,
            zoom,
            focus,
            shadow=shadow,
            ground_y=0.0,
            clip_above_ground=clip_ground,
            particles=particles,
            ground_grid_z=grid_z,
        )
        dr = ImageDraw.Draw(im)
        dr.text((14, size[1] - 32), label, font=f_label, fill=(235, 236, 240))
        frames.append(im)

    # 1. Idle (16 ticks)
    for t in range(0, 16):
        add_frame(posed_quads(groups, geometry, "idle", t), "Ожидание", grid_z=0.0)

    # 2. Dynamic Walk (24 ticks, full stride loop with moving ground grid)
    for t in range(0, 24):
        add_frame(posed_quads(groups, geometry, "walk", t), "Бег", grid_z=t * 1.45)

    # 3. Dig (24 ticks, continuous burrowing + stone dust)
    for t in range(0, 24):
        dust = []
        if t >= 5:
            count = 10 + t
            for k in range(count):
                r = random.Random(100 + t * 31 + k)
                ang = r.random() * math.tau
                rad = 4.0 + r.random() * 14.0
                life = (t - 4) * 0.25 + r.random() * 2.0
                py = max(0.3, 4.5 * math.sin(min(1.0, (k % 5) / 4.0) * math.pi) + r.uniform(0.0, 2.5))
                col = r.choice([(135, 129, 125), (105, 99, 96), (165, 158, 146), (82, 78, 76)])
                dust.append(((math.cos(ang) * rad, py, -11.0 + math.sin(ang) * rad * 0.8), r.uniform(0.7, 1.5), col))
        add_frame(
            posed_quads(groups, geometry, "dig", t),
            "Зарывание под землю",
            shadow=(t < 18),
            clip_ground=(t >= 10),
            particles=dust,
            grid_z=24 * 1.45,
        )

    # 4. Underground Tunneling (24 ticks, submerged trail of stone dust & rubble on the surface)
    for t in range(0, 24):
        trail = []
        for k in range(28):
            r = random.Random(500 + t * 17 + k)
            trail_z = -14.0 + k * 1.65 + r.uniform(-1.5, 1.5)
            trail_x = r.uniform(-8.0, 8.0) * (1.0 - k / 40.0)
            py = max(0.4, r.uniform(0.5, 4.2) * (1.0 - k / 32.0))
            col = r.choice([(145, 139, 133), (112, 107, 104), (170, 162, 150), (88, 84, 82)])
            trail.append(((trail_x, py, trail_z), r.uniform(0.7, 1.7), col))
        add_frame(
            posed_quads(groups, geometry, "tunnel", t),
            "Движение под землёй (след из пыли)",
            shadow=False,
            clip_ground=True,
            particles=trail,
            grid_z=(24 * 1.45) + t * 2.4,
        )

    # 5. Sudden Eruption (18 ticks)
    for t in range(0, 18):
        burst = []
        if 3 <= t <= 14:
            prog = (t - 3) / 11.0
            for k in range(34):
                r = random.Random(900 + k * 13)
                ang = r.random() * math.tau
                spd = r.uniform(7.0, 20.0)
                px = math.cos(ang) * spd * prog
                pz = -4.0 + math.sin(ang) * spd * prog
                py = max(0.3, r.uniform(6.0, 16.0) * prog - 12.0 * prog * prog)
                col = r.choice([(148, 141, 132), (114, 109, 106), (176, 168, 154), (90, 86, 84)])
                burst.append(((px, py, pz), r.uniform(0.8, 1.8), col))
        add_frame(
            posed_quads(groups, geometry, "erupt", t),
            "Внезапный выход",
            shadow=(t >= 7),
            clip_ground=(t < 7),
            particles=burst,
            grid_z=(24 * 1.45) + 24 * 2.4,
        )

    # 6. Twin-Drill Pinch Attack (22 ticks)
    for t in range(0, 22):
        sparks = []
        if 9 <= t <= 15:
            prog = (t - 9) / 6.0
            for k in range(18):
                r = random.Random(1300 + k * 19)
                px = r.uniform(-5.0, 5.0) * (0.4 + prog)
                pz = -22.0 + r.uniform(-4.0, 4.0)
                py = max(0.4, 3.0 + r.uniform(2.0, 8.0) * prog - 6.0 * prog * prog)
                col = r.choice([(245, 224, 175), (175, 166, 152), (125, 118, 114)])
                sparks.append(((px, py, pz), r.uniform(0.7, 1.4), col))
        add_frame(
            posed_quads(groups, geometry, "pinch", t),
            "Атака бурами",
            particles=sparks,
            grid_z=(24 * 1.45) + 24 * 2.4,
        )

    frames[0].save(
        OUT / "drill-spider-combat.gif",
        save_all=True,
        append_images=frames[1:],
        duration=50,  # 20 Hz exact 1:1 tick timing!
        loop=0,
        disposal=2,
        optimize=True,
    )
    print(f"Saved drill-spider-combat.gif ({len(frames)} frames @ 20 fps)")


if __name__ == "__main__":
    OUT.mkdir(parents=True, exist_ok=True)
    tex, groups, geometry = load_model()
    build_preview(tex, groups, geometry)
    build_combat_gif(tex, groups, geometry)
