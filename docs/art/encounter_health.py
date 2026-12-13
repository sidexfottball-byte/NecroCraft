"""Rebuild the eleven encounter frames and penalty hunter crest. Run from repo root."""
from pathlib import Path
from PIL import Image, ImageDraw

FRAMES = [
    ("husk", "#48789c", "#8be0ff", "#132438"),
    ("archer", "#496e61", "#a9e3bb", "#172e23"),
    ("crown", "#94723c", "#ffd27a", "#29271b"),
    ("wither", "#65516c", "#f0a3bc", "#201725"),
    ("hammer", "#a34a34", "#ffae6d", "#321719"),
    ("igris", "#743b59", "#ff7f94", "#251523"),
    ("keeper", "#82768d", "#f5d6e8", "#262232"),
    ("bellion", "#8068ad", "#efd39e", "#221936"),
    ("necromancer", "#663983", "#e0b0fc", "#281735"),
    ("worm", "#a65d31", "#ffda79", "#39251a"),
    ("executioner", "#90334a", "#ff9381", "#371622"),
    ("hunter", "#5a4284", "#d0b1fd", "#231935"),
]
S = 4
canvas = Image.new("RGBA", (256*S, 32*S*len(FRAMES)))
for row, (kind, metal, light, inner) in enumerate(FRAMES):
    band = Image.new("RGBA", (256*S, 32*S))
    draw = ImageDraw.Draw(band)
    def xy(pts): return [(round(x*S), round(y*S)) for x,y in pts]
    def poly(pts, fill, rim=None): draw.polygon(xy(pts), fill=fill, outline=rim, width=S if rim else 1)
    def line(pts, color, width=1): draw.line(xy(pts), fill=color, width=round(width*S), joint="curve")
    def rect(l,t,r,b,fill): draw.rectangle((l*S,t*S,r*S,b*S), fill=fill)
    def ellipse(l,t,r,b,fill,rim=None): draw.ellipse((l*S,t*S,r*S,b*S),fill=fill,outline=rim,width=S)
    def gem(x,y,r,fill): poly([(x-r,y),(x,y-r),(x+r,y),(x,y+r)],fill)
    # Ornamental end caps do not stretch. The center is a continuous metal track.
    outline=[(17,2),(39,4),(218,4),(238,2),(254,15),(248,25),(230,29),(37,29),(16,31),(2,23),(1,10)]
    poly(outline,"#11131b",metal)
    poly([(5,11),(18,3),(37,6),(224,6),(238,4),(251,15),(245,24),(230,27),(35,27),(17,29),(5,23)],inner)
    line([(32,7),(225,7),(237,6),(249,15)],light,.65)
    line([(35,27),(227,27),(242,23)],metal,.75)
    rect(37,19,228,26,"#0a0c11")
    line([(37,19),(224,19),(232,18)],metal,.8)
    line([(37,26.5),(220,26.5),(230,23)],metal,.7)
    for x in (38,224): gem(x,6,1.35,light)

    if kind in ("crown","archer","worm"):
        # Riveted bronze, carved wood, and layered bronze/sand, respectively.
        poly([(1,11),(9,3),(26,2),(36,9),(35,24),(27,29),(10,30),(1,23)],metal,light)
        poly([(5,12),(12,6),(25,5),(32,10),(32,22),(25,27),(12,27),(5,22)],inner)
        for x,y in ((7,9),(28,8),(7,24),(28,24)): gem(x,y,1.3,light)
        line([(228,10),(238,5),(249,14),(247,18),(236,25)],metal,2)
        for j in range(3): line([(231+3*j,12),(236+3*j,17),(231+3*j,21)],light,.7)
    elif kind in ("igris","executioner","hammer"):
        # Crimson and obsidian blades/claws, sharper profile.
        poly([(1,16),(10,5),(17,1),(24,5),(35,9),(34,22),(26,29),(13,30),(4,24)],metal,light)
        poly([(5,16),(13,7),(20,5),(30,10),(30,22),(23,26),(14,27),(7,22)],inner)
        poly([(227,11),(238,6),(253,14),(239,15),(250,22),(235,26),(232,19)],metal)
        line([(228,13),(239,8),(247,13),(237,14),(247,21)],light,.8)
    elif kind in ("husk","wither","keeper"):
        poly([(2,10),(11,3),(25,3),(34,10),(34,24),(26,29),(10,29),(2,22)],metal,light)
        poly([(6,11),(13,6),(23,6),(30,11),(30,22),(24,26),(12,26),(6,21)],inner)
        line([(228,10),(235,7),(245,12),(248,16),(242,22),(233,24)],light)
        gem(241,16,3,metal); gem(241,16,1.35,light)
    else:
        poly([(1,17),(10,6),(18,1),(29,6),(36,15),(30,25),(18,31),(9,27)],metal,light)
        poly([(5,17),(12,9),(18,5),(26,9),(31,16),(26,23),(18,27),(12,24)],inner)
        for k in range(3):
            gem(230+k*6,16,4-k*.62,metal); gem(230+k*6,16,1.2,light)

    if kind in ("husk","wither"):
        poly([(11,9),(24,9),(27,13),(25,20),(22,20),(22,24),(14,24),(14,20),(11,20),(9,14)],light)
        c = "#6b4c37" if kind=="husk" else "#262134"
        rect(12,13,16,16,c); rect(20,13,24,16,c)
        if kind=="wither":
            gem(18,18,1.5,c)
            line([(16,20),(16,23)],metal); line([(20,20),(20,23)],metal)
        else:
            rect(13,20,23,21,c); line([(9,9),(16,7),(26,8)],metal,1.5)
    elif kind=="archer":
        line([(13,7),(19,8),(22,11),(24,16),(22,21),(19,24),(13,25)],light,1.5)
        line([(13,7),(16,16),(13,25)],light,.65)
        line([(10,16),(26,16),(23,13)],"#eff4c9",1.3)
        line([(23,19),(26,16)],"#eff4c9",1.3)
    elif kind=="crown":
        poly([(9,11),(14,16),(18,8),(22,16),(28,11),(25,23),(12,23)],light,metal)
        line([(12,23),(25,23)],"#fff0b6",1.3)
        for x in (13,18,24): gem(x,19,1.4,"#768f56" if x!=18 else "#bb4739")
    elif kind=="hammer":
        poly([(10,10),(13,8),(23,8),(27,12),(24,17),(13,17),(9,14)],light,metal)
        line([(18,16),(15,24)],"#ead2ad",2)
        line([(11,12),(25,12)],"#ffe6a0",.85)
        gem(18,12,1.6,"#a83731")
    elif kind=="igris":
        poly([(17,7),(22,9),(25,16),(22,22),(18,24),(13,22),(11,16),(12,11)],metal,light)
        line([(13,15),(18,17),(23,15)],"#ffe4cf",1.25)
        line([(19,7),(23,4),(28,6)],"#ed4a63",1.4)
    elif kind=="keeper":
        poly([(10,12),(14,7),(22,7),(26,12),(25,21),(18,25),(11,21)],metal,light)
        line([(14,11),(23,11),(23,15),(18,19),(14,15),(14,11)],"#fff2fa")
        line([(18,9),(18,23)],"#fff2fa",1.25)
    elif kind=="bellion":
        for j in range(3):
            line([(11+j*5,23-j*.9),(12+j*4,17),(18+j*2,11),(18+j*4,7)],light,1.25)
            gem(18+j*4,8,1.3,"#faf0d2")
        line([(10,24),(17,21),(25,19)],"#ad87ff",1.15)
    elif kind=="necromancer":
        poly([(18,6),(24,11),(22,18),(18,25),(14,18),(11,13)],light,metal)
        poly([(18,9),(21,13),(18,24),(18,16),(14,14)],"#804aad")
        gem(9,14,1.3,light); gem(27,18,1.35,light)
    elif kind=="worm":
        ellipse(9,8,28,25,metal,light)
        ellipse(12,11,25,22,"#22110e")
        for a,b,c in (((10,11),(13,11),(14,16)),((15,9),(19,9),(18,14)),((21,10),(24,11),(22,15)),
                      ((12,21),(15,23),(15,19)),((19,21),(20,24),(23,20))): poly([a,b,c],light)
        gem(18.5,17,2.4,"#ff9756")
    elif kind=="executioner":
        poly([(10,8),(14,8),(27,22),(24,25),(17,19),(11,14)],light,metal)
        poly([(27,8),(23,8),(10,22),(13,25),(20,19),(26,14)],light,metal)
        gem(18,17,2.2,"#f35659")
    else:
        poly([(8,16),(14,10),(23,10),(29,16),(23,22),(14,22)],metal,light)
        ellipse(14,12,23,20,light)
        ellipse(17,12,20,20,"#392461")
    canvas.alpha_composite(band,(0,row*32*S))

dest=Path("src/main/resources/assets/necrocraft/textures/gui/encounter_health.png")
canvas.resize((512,768),Image.Resampling.LANCZOS).save(dest,optimize=True)
