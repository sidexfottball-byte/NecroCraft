"""Build the long armored Drill Spider with smooth, dynamic burrowing animations."""
import argparse
import base64
import io
import json
import math
import random
import uuid
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw

from shieldbearer_animation import export
from grey_spider_textures import weather

ROOT = Path(__file__).resolve().parents[2]
MODEL = ROOT / "models/blockbench/drill_spider.bbmodel"
LENGTHS = {
    "idle": 40,
    "walk": 24,
    "dig": 24,
    "tunnel": 24,
    "erupt": 18,
    "pinch": 22,
    "hurt": 10,
    "death": 20,
}

# Keyframes: (tick, depth, body_pitch, claw_pitch, claw_spread_out, drill_wrist, body_thrust_back)
# Note: positive claw_spread_out opens claws outward; positive body_thrust_back shifts back (+Z).
CURVES = {
    "dig": [
        (0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0),
        (5, 0.20, 10.0, 19.0, 10.0, 14.0, 0.55),
        (10, -2.2, 18.0, 24.0, -6.0, 27.0, -0.55),
        (15, -5.8, 12.0, -10.0, 4.0, -8.0, 0.25),
        (20, -14.6, 10.0, 7.0, -9.0, 16.0, -0.35),
        (24, -19.0, 8.0, -10.0, -10.0, 14.0, 0.0),
    ],
    "erupt": [
        (0, -19.0, 8.0, -10.0, -10.0, 14.0, 0.0),
        (3, -16.5, 12.0, -14.0, -12.0, 18.0, 0.55),
        (7, -0.8, -19.0, -24.0, 32.0, -22.0, -2.25),
        (10, 2.15, -13.0, 6.0, 19.0, 10.0, -1.55),
        (14, -0.45, 3.5, 11.0, -4.0, 10.0, -0.45),
        (18, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0),
    ],
    "pinch": [
        (0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0),
        (6, 0.35, -7.5, -16.0, 26.0, -18.0, 1.05),
        (10, -0.35, 5.0, 14.0, -9.5, 13.0, -1.55),
        (13, -0.25, 4.0, 11.5, -10.5, 11.5, -1.15),
        (18, 0.0, 0.8, 2.0, -2.0, 2.0, -0.20),
        (22, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0),
    ],
    "hurt": [
        (0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0),
        (3, 0.40, -10.0, -14.0, 14.0, -8.0, 0.72),
        (7, -0.10, 3.5, 5.0, -3.5, 3.0, -0.15),
        (10, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0),
    ],
    "death": [
        (0, 0.0, 0.0, 0.0, 0.0, 0.0, 0.0),
        (5, -0.35, -7.0, -15.0, 16.0, -14.0, 0.35),
        (12, -1.85, 2.0, 12.0, 23.0, 11.0, 0.05),
        (20, -2.75, 5.0, 22.0, 32.0, 17.0, 0.0),
    ],
}


def smoothstep(t):
    t = max(0.0, min(1.0, t))
    return t * t * (3.0 - 2.0 * t)


def catmull_rom(rows, tick):
    """Evaluate C1-smooth Catmull-Rom spline across non-uniform tick keyframes."""
    if tick <= rows[0][0]:
        return np.array(rows[0][1:], dtype=float)
    if tick >= rows[-1][0]:
        return np.array(rows[-1][1:], dtype=float)
    pts = [np.array(r[1:], dtype=float) for r in rows]
    ts = [float(r[0]) for r in rows]
    for i in range(len(rows) - 1):
        if tick <= ts[i + 1]:
            t0, t1 = ts[i], ts[i + 1]
            u = (tick - t0) / (t1 - t0)
            p1, p2 = pts[i], pts[i + 1]
            # Estimate finite-difference tangents scaled to segment length, clamped against overshoot.
            if i == 0:
                m1 = (p2 - p1) * 0.5
            else:
                m1 = (p2 - pts[i - 1]) * ((t1 - t0) / (t1 - ts[i - 1]))
            if i + 2 >= len(rows):
                m2 = (p2 - p1) * 0.5
            else:
                m2 = (pts[i + 2] - p1) * ((t1 - t0) / (ts[i + 2] - t0))
            u2 = u * u
            u3 = u2 * u
            h00 = 2 * u3 - 3 * u2 + 1
            h10 = u3 - 2 * u2 + u
            h01 = -2 * u3 + 3 * u2
            h11 = u3 - u2
            return h00 * p1 + h10 * m1 + h01 * p2 + h11 * m2
    return pts[-1]


def gait_cycle(radians):
    turn = radians / math.tau
    return turn - math.floor(turn)


def gait_sweep(c, stance=0.56):
    # Stance moves foot steadily backward (+1 -> -1); swing arcs forward (-1 -> +1).
    if c < stance:
        u = c / stance
        return 1.0 - 2.0 * (0.85 * u + 0.15 * smoothstep(u))
    u = (c - stance) / (1.0 - stance)
    return 2.0 * smoothstep(u) - 1.0


def gait_lift(c, stance=0.56):
    if c <= stance:
        return 0.0
    arc = math.sin(math.pi * (c - stance) / (1.0 - stance))
    return arc * arc


def pose(clip, tick):
    length = LENGTHS[clip]
    cycle = math.tau * tick / length
    dead = smoothstep(tick / length) if clip == "death" else 0.0

    quiet = clip == "idle"
    foot = clip == "walk"
    tunnel = clip == "tunnel"

    if clip in CURVES:
        depth, body, claw, spread, wrist, thrust = catmull_rom(CURVES[clip], tick)
    elif tunnel:
        # Seamless looping underground churning: stone armor stays out of view.
        depth = -19.0 - 0.55 * (1.0 - math.cos(cycle))
        body = 8.0 + 1.4 * math.sin(cycle * 2.0)
        claw = -10.0 + 4.5 * math.sin(cycle)
        spread = -10.0 + 3.0 * math.sin(cycle)
        wrist = 14.0 + 9.0 * math.sin(cycle * 2.0)
        thrust = 0.25 * math.sin(cycle * 2.0)
    else:
        depth = body = claw = spread = wrist = thrust = 0.0

    fold = max(0.0, min(1.0, -depth / 14.0))
    breath = 0.24 * (1.0 - math.cos(cycle)) if quiet else (-0.24 * (1.0 - math.cos(cycle * 2.0)) if foot else 0.0)
    body_idle_pitch = 0.85 * math.sin(cycle) if quiet else (1.3 * math.sin(cycle * 2.0) if foot else 0.0)
    body_roll = (1.65 * math.sin(cycle) if foot else 2.2 * math.sin(cycle) if tunnel else 0.0)
    body_yaw = (1.8 * math.cos(cycle) if foot else 0.8 * math.sin(cycle) if quiet else 0.0)
    head_yaw = (-1.3 * math.cos(cycle) if foot else 2.4 * math.sin(cycle) if quiet else 0.0)

    total_body_pitch = body + body_idle_pitch
    nose_dive = math.sin(math.pi * min(tick,18) / 18) if clip == "dig" else 0
    rake = math.sin(math.pi * max(0,min(1,(tick-3)/10))) if clip == "erupt" else 0
    # Counter-flex legs gently during idle breathing / crouch so feet stay grounded.
    crouch_comp = (breath + (depth if depth > -2.5 else 0.0)) * 2.2

    result = {
        "drill_spider": ((0.0, body_yaw, body_roll - 16.0 * dead), (0.0, depth + breath, thrust * 0.64)),
        "abdomen": ((total_body_pitch * 1.04, -body_yaw * 0.35, 8.0 * dead), (0.0, breath * 0.25, thrust * 0.18)),
        "head": ((total_body_pitch * 0.72+8*nose_dive-7*rake, head_yaw, -body_roll * 0.45 - 4.0 * dead),
                 (0.0, -2.7*nose_dive+2.6*rake, thrust * 0.38)),
    }

    for side, sign in (("L", -1.0), ("R", 1.0)):
        phase = cycle + (0.0 if side == "L" else math.pi)
        claw_osc = math.sin(phase) if foot else (0.28 * math.sin(cycle) if quiet else (math.sin(phase) if tunnel else 0.0))
        claw_lift = math.cos(phase) if foot else 0.0
        dig_osc = math.sin(cycle * 2.0 + (0.0 if side == "L" else math.pi)) * 10.0 if clip == "dig" else 0.0

        # sign * (-spread): for R (sign=+1), negative ry turns forward vector (-Z) outward toward +X.
        claw_pitch = claw + dig_osc + (3.2 * claw_lift if foot else 1.4 * math.sin(cycle) if quiet else 0.0)
        claw_yaw = -sign * (spread + (4.5 * claw_osc if foot else 1.5 * math.sin(cycle) if quiet else 0.0))
        claw_roll = -sign * (12.0 * fold + 15.0 * dead + (2.5 * claw_osc if foot else 0.0))
        result[side + "_claw"] = ((claw_pitch, claw_yaw, claw_roll), (1.3*sign*rake, -3.4*nose_dive+2.7*rake, -.8*rake))

        wrist_pitch = wrist - dig_osc * 0.65 + (-2.5 * claw_osc if foot else 1.6 * math.sin(cycle) if quiet else 0.0)
        wrist_yaw = -sign * (spread * 0.24)
        wrist_roll = sign * (5.5 * claw_osc if foot else 6.0 * math.sin(phase) if tunnel else 0.0)
        result[side + "_wrist"] = ((wrist_pitch, wrist_yaw, wrist_roll), (0.0, 0.0, 0.0))

        for i in range(2, 5):
            # Tripod gait: (L2, R3, L4) vs (R2, L3, R4)
            p = phase + (i - 2) * math.pi
            c = gait_cycle(p)
            if foot:
                swing = gait_sweep(c)
                lift = gait_lift(c)
                hip_yaw = -sign * (swing * 15.5)
                hip_roll = sign * (10.5 * lift - crouch_comp * 1.15)
                knee_pitch = 4.5 * swing
                knee_roll = sign * (-19.0 * lift + crouch_comp * 1.45)
                toe_roll = sign * (8.5 * lift - crouch_comp * 0.35)
            else:
                tunnel_kick = 6.0 * math.sin(p) if tunnel else 0.0
                tunnel_lift = gait_lift(c) * 4.5 if tunnel else 0.0
                hip_yaw = -sign * (-14.0 * fold + tunnel_kick)
                hip_roll = sign * (-22.0 * fold + 30.0 * dead - crouch_comp * 1.2 + tunnel_lift)
                knee_pitch = total_body_pitch * 0.22 + (3.0 * math.sin(p) if tunnel else 0.0)
                knee_roll = sign * (30.0 * fold + 20.0 * dead + crouch_comp * 1.5 - tunnel_lift * 1.4)
                toe_roll = sign * (9.0 * dead - crouch_comp * 0.35)

            follow = nose_dive * (i-2) if clip == "dig" else 0
            hip_pitch = -total_body_pitch * 0.85 - 4.5*follow
            result[f"{side}_hip_{i}"] = ((hip_pitch, hip_yaw, hip_roll), (0.0, 0.0, 0.0))
            result[f"{side}_knee_{i}"] = ((knee_pitch, 0.0, knee_roll), (0.0, 0.0, 0.0))
            result[f"{side}_toe_{i}"] = ((0.0, 0.0, toe_roll), (0.0, 0.0, 0.0))

    return result


def source(model):
    atlas = Image.new("RGB", (64, 64), (70, 67, 71))
    tiles = {}
    specs = [
        ("slate", (106, 102, 107), False), ("ridge", (131, 124, 128), True),
        ("dark", (80, 77, 82), False), ("crag", (94, 89, 92), True),
        ("moss", (104, 99, 94), True), ("joint", (58, 55, 59), False),
        ("limb", (92, 86, 90), True), ("toe", (75, 69, 70), True),
        ("brow", (112, 106, 108), False), ("head", (89, 85, 89), False),
        ("seam", (48, 44, 47), False), ("fang", (106, 99, 95), False),
        ("eye", (252, 239, 219), False), ("tool", (137, 131, 119), False),
        ("band", (104, 101, 95), False), ("edge", (152, 145, 131), False),
    ]
    for n, (name, color, _) in enumerate(specs):
        x, y = 16 * (n % 4), 16 * (n // 4)
        rng = random.Random(9217 + 71 * n)
        tile = Image.new("RGB", (16, 16), color)
        p = ImageDraw.Draw(tile)
        for _ in range(56 if name != "eye" else 7):
            a, b = rng.randrange(16), rng.randrange(16)
            d = rng.choice((-17, -10, -6, 5, 9, 15))
            rgb = tuple(max(0, min(255, c + d)) for c in color)
            p.rectangle((a, b, min(15, a + rng.randrange(3)), min(15, b + rng.randrange(3))), fill=rgb)
        if name not in ("eye", "seam"):
            for _ in range(2):
                start, yy = rng.randrange(3, 14), rng.randrange(16)
                p.line(
                    ((start, yy), (start - 1, min(15, yy + 3)), (start + 1, min(15, yy + 5))),
                    fill=tuple(max(0, c - 22) for c in color),
                    width=1,
                )
        if name == "tool":
            for points in [
                ((4, 0), (5, 4), (8, 5), (7, 8), (9, 11), (10, 15)),
                ((8, 5), (11, 6), (13, 5), (15, 8)),
                ((7, 8), (4, 10), (3, 13), (0, 14)),
            ]:
                p.line([(xx + 1, yy) for xx, yy in points], fill=(155, 146, 153), width=1)
                p.line(points, fill=(48, 43, 51), width=1)
        atlas.paste(tile, (x, y))
        tiles[name] = [x + .10, y + .10, x + 15.90, y + 15.90]
    model.parent.mkdir(parents=True, exist_ok=True)
    texture = model.with_suffix(".png")
    atlas=weather(atlas,"drill_spider")
    atlas.save(texture)
    binary = io.BytesIO()
    atlas.save(binary, format="PNG")

    def uid(name):
        return str(uuid.uuid5(uuid.NAMESPACE_URL, "necrocraft/drill/" + name))

    elems = []

    def group(name, pivot, parent=None):
        data = dict(
            name=name,
            origin=list(pivot),
            rotation=[0, 0, 0],
            uuid=uid(name),
            isOpen=parent is None,
            export=True,
            visibility=True,
            children=[],
        )
        if parent is not None:
            parent["children"].append(data)
        return data

    def vec(arr):
        return [round(float(x), 5) for x in arr]

    def cube(name, owner, center, size, mat, top=None, rotation=(0, 0, 0), glow=False):
        center = np.asarray(center, dtype=float)
        size = np.asarray(size, dtype=float)
        faces = {
            side: dict(uv=tiles[top if side == "up" and top else mat], texture=0)
            for side in ("north", "south", "east", "west", "up", "down")
        }
        data = dict(
            name=name,
            type="cube",
            uuid=uid(name),
            origin=vec(center),
            rotation=vec(rotation),
            box_uv=False,
            autouv=0,
            shade=not glow,
            light_emission=15 if glow else 0,
            faces=faces,
            visibility=True,
            export=True,
        )
        data["from"] = vec(center - size / 2)
        data["to"] = vec(center + size / 2)
        elems.append(data)
        owner["children"].append(data["uuid"])

    def beam(name, owner, a, b, width, depth, mat, top=None):
        a, b = np.asarray(a, dtype=float), np.asarray(b, dtype=float)
        if b[1] < a[1]:
            a, b = b, a
        dx, dy, dz = b - a
        length = np.linalg.norm(b - a)
        cube(
            name,
            owner,
            (a + b) / 2,
            (width, length + .19, depth),
            mat,
            top,
            (math.degrees(math.atan2(dz, dy)), 0, -math.degrees(math.asin(dx / length))),
        )

    root = group("drill_spider", (0, 0, 0))
    abdomen = group("abdomen", (0, 7.3, 4), root)
    head = group("head", (0, 6.6, -7.2), root)

    cube("Long abdominal core", abdomen, (0, 7.37, 8.15), (13.0, 8.35, 25.9), "dark", "crag", (-5, 0, 0))
    cube("Low armored thorax", abdomen, (0, 6.21, -4.75), (12.65, 7.25, 12.9), "joint", "crag", (4, 0, 0))
    cube("Faceted rear cap", abdomen, (0, 7.0, 21.0), (10.7, 7.59, 6.2), "dark", "slate", (-18, 0, 0))
    for i, (z, w, y, h) in enumerate([
        (-4.2, 12.8, 8.15, 5.25), (.38, 15.2, 9.40, 6.37), (5.09, 16.9, 10.12, 6.80),
        (9.94, 17.35, 10.37, 7.01), (14.79, 16.18, 10.14, 6.37),
        (19.57, 13.50, 9.32, 5.92), (23.15, 10.45, 7.99, 4.0),
    ]):
        cover = 4.48 if i < 6 else 3.30
        cube(f"Spine ring {i+1}", abdomen, (0, y + 1.55, z), (w * .50, h * .71, cover), "crag", "ridge", (-4 + i * 1.6, 0, 0))
        for side, sgn in (("L", -1), ("R", 1)):
            cube(
                f"{side} Carapace rib {i+1}",
                abdomen,
                (sgn * w * .33, y - .35, z),
                (w * .32, h, cover),
                "dark" if i % 2 else "crag",
                "slate",
                (-4 + i * 1.6, sgn * 2, -sgn * 32),
            )
            if i >= 2:
                cube(
                    f"{side} Overhanging scale {i+1}",
                    abdomen,
                    (sgn * w * .446, y - 2.28, z + .20),
                    (w * .17, h * .56, cover * .92),
                    "crag",
                    "slate",
                    (-3, 0, -sgn * 18),
                )
    for j, (x, y, z, ry) in enumerate([(-1.9, 13.57, 3.8, 11), (2.3, 14.18, 9.7, -9), (-.83, 13.8, 17.7, 19)]):
        cube(f"Raised broken plate {j+1}", abdomen, (x, y, z), (2.75, 2.14, 2.75), "crag", "edge", (8, ry, -9))

    cube("Long front shell", head, (0, 7.3, -9.6), (10.0, 5.80, 9.3), "head", "slate", (8, 0, 0))
    cube("Chiseled brow", head, (0, 8.89, -12.1), (8.9, 2.07, 6.0), "brow", "edge", (12, 0, 0))
    cube("Central drill mask", head, (0, 7.33, -14.53), (2.0, 2.45, 1.66), "crag", "slate", (8, 0, 0))
    cube("Recess across the eyes", head, (0, 7.63, -14.16), (8.43, 2.17, .71), "seam")
    for s in (-1, 1):
        k = "L" if s < 0 else "R"
        cube(k + " Beveled cheek", head, (s * 4.25, 6.77, -11.68), (2.15, 3.27, 3.66), "head", "ridge", (9, 0, -s * 12))
        cube(k + " Main eye", head, (s * 2.7, 7.64, -14.70), (1.05, 1.13, .22), "eye", glow=True)
        cube(k + " Glint", head, (s * 1.16, 7.84, -15.02), (.45, .52, .16), "eye", glow=True)
        beam(k + " Short fang", head, (s * 2.12, 6.42, -13.95), (s * 1.78, 4.12, -14.57), .88, .97, "fang")

    legs = [
        ((6.9, 7.6, -4.45), (12.05, 11.75, -7.85), (16.0, 5.25, -11.75), (17.65, .53, -12.8)),
        ((7.6, 8.0, 4.35), (13.75, 12.3, 3.68), (18.1, 5.16, 4.08), (19.45, .58, 4.6)),
        ((7.25, 8.1, 12.3), (13.4, 11.7, 15.2), (16.9, 5.2, 19.5), (18.05, .54, 20.45)),
    ]
    for s in (-1, 1):
        side = "L" if s < 0 else "R"
        for i, coords in enumerate(legs, 2):
            a, b, c, d = [(s * x, y, z) for x, y, z in coords]
            upper = group(f"{side}_hip_{i}", a, root)
            lower = group(f"{side}_knee_{i}", b, upper)
            toe = group(f"{side}_toe_{i}", c, lower)
            thick = 3.12 if i < 4 else 2.67
            cube(f"{side} Dark hip {i}", upper, a, (3.9, 3.45, 3.61), "joint", "crag")
            beam(f"{side} Slab femur {i}", upper, a, b, thick, thick * .92, "limb", "slate")
            cube(f"{side} Knee outcrop {i}", lower, b, (thick + .45, thick * .85, thick), "crag", "ridge", (10, s * 9, s * 10))
            beam(f"{side} Armored shin {i}", lower, b, c, thick * .86, thick * .82, "limb", "ridge")
            beam(f"{side} Dark tarsus {i}", toe, c, d, thick * .59, thick * .66, "toe", "fang")
            cube(f"{side} Ground pad {i}", toe, d, (thick * .53, 1.10, 1.52), "toe", "limb", (0, s * 12, 0))
        a = (s * 5.2, 6.55, -6.8)
        b = (s * 8.15, 4.55, -15.0)
        claw = group(side + "_claw", a, root)
        turn = group(side + "_wrist", b, claw)
        cube(side + " Heavy claw shoulder", claw, a, (4.35, 4.12, 4.56), "joint", "crag")
        beam(side + " Claw shaft", claw, a, b, 4.45, 4.35, "limb", "ridge")
        cube(side + " Engaged drill base", turn, (s * 8.25, 4.85, -16.46), (6.36, 5.99, 5.40), "crag", "ridge", (8, s * 8, -s * 7))
        cube(side + " Deep collar", turn, (s * 8.30, 4.2, -19.35), (5.42, 5.08, 3.70), "dark", "slate", (13, -s * 7, s * 3))
        for j, (y, z, w, h, ang) in enumerate([
            (4.15, -20.4, 5.48, 4.78, 13), (3.55, -22.9, 4.44, 3.98, 17), (2.64, -25.15, 3.24, 2.84, 20),
            (1.69, -27.1, 2.03, 1.87, 26), (1.06, -28.40, .98, 1.0, 28),
        ]):
            cube(
                f"{side} Drill facet {j+1}",
                turn,
                (s * (8.23 - .13 * j), y, z),
                (w, h, 2.26 - j * .14),
                "tool" if j > 1 else "slate",
                "edge",
                (ang, -s * 8, s * (6 - j * 5)),
            )
        for j, m in enumerate((-1, 1)):
            beam(
                f"{side} Spur {j+1}",
                turn,
                (s * 8.1 + m * 2.57, 3.55, -17.45),
                (s * 8.1 + m * 2.57, 1.53, -20.26),
                1.15,
                1.20,
                "tool",
                "ridge",
            )

    project = dict(
        meta=dict(format_version="4.10", model_format="free", box_uv=False),
        name="drill_spider",
        model_identifier="drill_spider",
        resolution=dict(width=64, height=64),
        elements=elems,
        outliner=[root],
        textures=[dict(
            name=texture.name,
            path="",
            uuid=uid("texture"),
            id="0",
            mode="bitmap",
            source="data:image/png;base64," + base64.b64encode(binary.getvalue()).decode(),
            visible=True,
            saved=True,
            width=64,
            height=64,
            uv_width=64,
            uv_height=64,
            render_mode="default",
        )],
    )
    model.write_text(json.dumps(project, indent=2) + "\n", encoding="utf-8")
    return texture


if __name__ == "__main__":
    opts = argparse.ArgumentParser(description=__doc__)
    opts.add_argument("--model", type=Path, default=MODEL)
    model = opts.parse_args().model
    export(
        model,
        source(model),
        asset_name="drill_spider",
        signature=0x44524931,
        lengths=LENGTHS,
        pose_at=pose,
        knots=CURVES,
    )
