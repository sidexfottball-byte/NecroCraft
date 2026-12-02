"""Color and detail pass for the five Gray Matriarch spider atlases."""
import base64
import io
import json
import random
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
PALETTES = {
    # Low, middle and high stone colors. Retain the brightness of eyes, silk and engraved runes.
    "hammer_spider": ((34, 30, 45), (107, 97, 116), (159, 145, 158)),
    "shieldbearer": ((36, 34, 42), (108, 99, 101), (168, 155, 141)),
    "hook_spider": ((30, 34, 42), (94, 100, 111), (150, 155, 156)),
    "boulder_spider": ((34, 37, 34), (93, 99, 89), (147, 150, 131)),
    "drill_spider": ((35, 38, 42), (102, 102, 100), (160, 153, 135)),
}

def weather(texture, name):
    atlas=texture.convert("RGB")
    pixels=atlas.load()
    low,mid,high=PALETTES[name]
    shield=name=="shieldbearer"
    for y in range(64):
        for x in range(64):
            r,g,b=pixels[x,y]
            bright=.28*r+.56*g+.16*b
            if (not shield and 48<=y and x<16 or shield and 48<=y<56 and x>=56) and bright>208:
                continue
            if shield and x<32 and y<24 and bright>123: # the mask on each engraved shield
                pixels[x,y]=(min(255,r+13),min(255,g+10),min(255,b+5))
                continue
            if name=="hook_spider" and x//16==1 and y//16==3:
                pixels[x,y]=(min(255,r+12),min(255,g+12),min(255,b+15))
                continue
            left,right,t=(low,mid,(bright-38)/61) if bright<99 else (mid,high,(bright-99)/58)
            t=max(0,min(1,t))
            # Keep cracks and the atlas's baked teal/moss/brown details distinct.
            pixels[x,y]=tuple(max(0,min(255,round(source*.51+(a+(c-a)*t)*.49)))
                              for source,a,c in zip((r,g,b),left,right))

    draw=ImageDraw.Draw(atlas)
    rng=random.Random(sum(map(ord,name))*71)
    patches={
        "hammer_spider":[(32,48,16,16),(48,48,16,16),(48,0,16,16)],
        "shieldbearer":[(32,0,16,16),(48,0,16,16),(32,48,16,16)],
        "hook_spider":[(16,0,16,16),(32,0,16,16),(48,0,16,16)],
        "boulder_spider":[(0,16,16,16),(48,0,16,16),(32,16,16,16)],
        "drill_spider":[(16,0,16,16),(16,48,16,16),(48,16,16,16)],
    }
    for x,y,w,h in patches[name]:
        for _ in range(7):
            px=x+rng.randrange(1,w-2);py=y+rng.randrange(1,h-2)
            r,g,b=pixels[px,py]
            if max(r,g,b)>210: continue
            boost=rng.choice((-17,16,25))
            cap=lambda v:max(0,min(255,v))
            draw.line((px,py,px+rng.randrange(2),py),fill=(cap(r+boost),cap(g+boost),cap(b+boost)))
    return atlas

if __name__=="__main__":
    path=ROOT/"models/blockbench/shieldbearer.png"
    texture=weather(Image.open(path), "shieldbearer")
    texture.save(path)
    texture.save(ROOT/"src/main/resources/assets/necrocraft/textures/entity/shieldbearer.png")
    model=path.with_suffix(".bbmodel")
    data=json.loads(model.read_text(encoding="utf-8"))
    stream=io.BytesIO()
    texture.save(stream,format="PNG")
    data["textures"][0]["source"]="data:image/png;base64,"+base64.b64encode(stream.getvalue()).decode()
    model.write_text(json.dumps(data,indent=2)+"\n",encoding="utf-8")
