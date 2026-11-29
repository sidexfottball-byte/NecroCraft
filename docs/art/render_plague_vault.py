"""Illustrated cutaway rendered from the cell export of PlagueVaultCheck."""
from pathlib import Path
from collections import deque
import random
from PIL import Image, ImageDraw, ImageFont, ImageFilter

root = Path(__file__).resolve().parents[2]
cells = (root / 'build/plague-layout.bin').read_bytes()
assert len(cells) == 61 * 23 * 219


def cell(x, y, z):
    if not (-30 <= x <= 30 and 0 <= y < 23 and -152 <= z <= 66):
        return 0
    return cells[((z + 152) * 23 + y) * 61 + x + 30]


im = Image.new('RGB', (1440, 900), '#0e1713')
d = ImageDraw.Draw(im)
body = ImageFont.load_default(size=20)
small = ImageFont.load_default(size=16)
head = ImageFont.load_default(size=44)
muted, bright = '#a3b8a8', '#ddf9d9'
d.text((48, 28), 'THE PLAGUE QUEEN', font=head, fill=bright)
d.text((50, 89), 'Mossbound cistern   /   NecroCraft 0.3.27', font=body, fill=muted)
d.rounded_rectangle((46, 140, 1394, 688), radius=16, fill='#0a100e', outline='#345440')
palette = [(0,0,0),(64,73,64),(65,89,58),(31,30,36),(125,244,92),(173,255,109),
           (75,81,75),(39,163,58),(153,150,107),(148,172,153),(167,158,127),(167,158,127),(167,158,127)]

# Isometric view of the actual arena, clipped on the near and right sides to reveal the interior.
def project(x, y, z):
    return 720 + (x + z - 33) * 10.2, 505 + (x - z + 23) * 2.85 - y * 6.3

rng = random.Random(44)
glow_centers = []
voxel = {}
for z in range(0, 67):
    for y in range(23):
        for x in range(-30, 31):
            k = cell(x, y, z)
            if k and not (y >= 15 and 0 < z < 66 or x >= 26 and y >= 1 or z < 2 and y >= 1):
                voxel[x,y,z] = k

# Approximate the block-light field using the uncut plan, so removing the roof for
# this view does not add light. Apply the same face tint curve used in the mod.
steps = [(1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)]
levels = {}
for z in range(67):
    for y in range(23):
        for x in range(-30,31):
            k = cell(x,y,z)
            if k in (4,5,7): levels[x,y,z] = 8 if k == 7 else 15
queue = deque(levels)
while queue:
    x,y,z = queue.popleft()
    level = levels[x,y,z] - 1
    for dx,dy,dz in steps:
        n = (x+dx,y+dy,z+dz)
        a,b,c = n
        if level <= levels.get(n,0) or not (-30 <= a <= 30 and 0 <= b < 23 and 0 <= c <= 66): continue
        if cell(*n) in (1,2,3,4): continue
        levels[n] = level
        queue.append(n)

for (x,y,z), k in sorted(voxel.items(), key=lambda kv:(kv[0][0]-kv[0][2], kv[0][1])):
    if k in (5, 6, 8, 9, 10, 11, 12):
        if k == 9 and (x+z) % 2: continue
        cx, cy = project(x+.5, y+.5, z+.5)
        if k == 5:
            d.rounded_rectangle((cx-4,cy-5,cx+4,cy+5), 2, fill='#a9ff63', outline='#386445')
            glow_centers.append((cx,cy))
        elif k == 6:
            d.line((cx,cy-5,cx,cy+5), fill='#728277', width=2)
        elif k == 9:
            for j in (-1,0,1): d.line((cx-6,cy+j*3,cx+6,cy-j*2), fill='#667b6d')
        elif k >= 10:
            for _ in range(6 if k == 10 else 2):
                ox, oy = rng.randrange(-9,10), rng.randrange(-12,7)
                d.line((cx+ox-3,cy+oy+1,cx+ox+3,cy+oy-1), fill='#b7b08a', width=2)
        else:
            d.ellipse((cx-3,cy-5,cx+3,cy+5), fill='#a6aa7b', outline='#454b39')
        continue
    ym = y + (.875 if k == 7 else 1)
    v = rng.uniform(.86, 1.1)
    quads = [((x,y+1,z), [(x,ym,z),(x+1,ym,z),(x+1,ym,z+1),(x,ym,z+1)], 1.13),
             ((x+1,y,z), [(x+1,y,z),(x+1,ym,z),(x+1,ym,z+1),(x+1,y,z+1)], .61),
             ((x,y,z-1), [(x,y,z),(x,ym,z),(x+1,ym,z),(x+1,y,z)], .80)]
    for nb, points, shade in quads:
        if voxel.get(nb,0) in (1,2,3,4,7): continue
        rgb = tuple(min(255, int(c*shade*v)) for c in palette[k])
        if k in (1,2):
            level = levels.get(nb,0)
            strength = max(0,level-2)
            rgb = (rgb[0]*(255-10*strength)//255, rgb[1], rgb[2]*(255-8*strength)//255)
        d.polygon([project(*p) for p in points], fill=rgb)
        if k == 7 and nb[1] == y+1 and (x*3+z) % 4 == 0:
            d.line((project(x+.17,ym,z+.52),project(x+.9,ym,z+.32)), fill='#79d963')

halo = Image.new('L', im.size)
h = ImageDraw.Draw(halo)
for x,y in glow_centers:
    h.ellipse((x-9,y-9,x+9,y+9), fill=95)
im.paste(Image.new('RGB', im.size, '#82ff78'), mask=halo.filter(ImageFilter.GaussianBlur(9)))
d = ImageDraw.Draw(im)
d.text((68, 160), 'BOSS ARENA', font=body, fill=bright)
d.text((68, 188), '61 × 67 blocks  /  22-block vault', font=small, fill=muted)
d.text((1170, 160), 'CUTAWAY  •  NO ROOF', font=small, fill=muted)
# Floor plan of the entire route, drawn directly from the exported cells.
origin, mid, step = 62, 805, 5.95
for z in range(-152, 67):
    for x in range(-30, 31):
        k = cell(x, 1, z) or cell(x, 0, z)
        if not k: continue
        col = '#37a653' if k == 7 else '#aade8f' if k == 4 else '#536e59' if cell(x,1,z) == 0 else '#35463c'
        u = round(origin + (z+152)*step)
        w = round(origin + (z+153)*step)
        v = round(mid + x*1.55)
        d.rectangle((u,v,w-1,v+1),fill=col)
for z,label in [(-152,'ENTRY'),(-128,'01'),(-102,'02'),(-76,'03'),(-50,'04'),(-24,'ANTECHAMBER'),(0,'ARENA')]:
    d.text((origin + (z+152)*step, 731), label, font=small, fill=bright)
d.text((62, 866), 'Rendered from the generation plan   •   Illustration, not a Minecraft screenshot', font=small, fill=muted)
im.save(root / 'build/plague-vault-0.3.27-preview.png')
