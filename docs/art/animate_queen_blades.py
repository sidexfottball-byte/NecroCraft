"""Build emissive animation strips without touching the original 3-D model or icon."""
import json
import math
from pathlib import Path
from PIL import Image

TEXTURES = Path(__file__).resolve().parents[2] / 'src/main/resources/assets/necrocraft/textures/items'
# Frame count, pulse phase, sweep direction and highlight tint per blade.
BLADES = {
    'queen_blade': (24, 0.0, 1, (255, 98, 115)),
    'queen_plague_blade': (32, .12, -1, (165, 252, 96)),
    'queen_void_blade': (28, .30, 1, (205, 147, 255)),
    'queen_abyss_blade': (40, .55, -1, (173, 216, 250)),
}

for stem, (count, offset, direction, tint) in BLADES.items():
    source = Image.open(TEXTURES / (stem + '_emissive.png')).convert('RGBA')
    side, height = source.size
    assert side == height
    pixels = list(source.getdata())
    strip = Image.new('RGBA', (side, side * count))
    for i in range(count):
        phase = i / count
        animated = []
        for j, (r, g, b, a) in enumerate(pixels):
            if not a:
                animated.append((r, g, b, 0))
                continue
            x, y = j % side, j // side
            local = phase + offset - direction * (x - 32) / 42 + (y - 32) / 90
            crest = ((1 + math.cos(math.tau * local)) * .5) ** 4
            breath = ((1 + math.cos(math.tau * (phase + offset))) * .5) ** 2
            gain = .52 + .24 * breath + .22 * crest
            animated.append((*[round(c * gain * (1-.19*crest) + t*.19*crest) for c, t in zip((r, g, b), tint)], a))
        frame = Image.new('RGBA', source.size)
        frame.putdata(animated)
        strip.paste(frame, (0, side * i))
    target = TEXTURES / (stem + '_pulse_emissive.png')
    strip.save(target, optimize=True)
    target.with_suffix('.png.mcmeta').write_text(json.dumps({'animation': {'frametime': 2, 'interpolate': True}}, indent=2) + '\n')
