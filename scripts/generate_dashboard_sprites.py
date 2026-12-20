#!/usr/bin/env python3
"""PocketLauncher dashboard artwork: hand-authored, high-contrast 48px sprites."""
from pathlib import Path
from math import cos, sin, pi
from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parents[1] / "app/src/main/res/drawable-nodpi"
SIZE = 48
INK = "#141D2D"
SHADOW = "#425777"
MID = "#8298B7"
LIGHT = "#B4C6DF"
GLINT = "#D0E1F5"
DARK_GLYPH = "#18263C"


def sprite():
    image = Image.new("RGBA", (SIZE, SIZE))
    return image, ImageDraw.Draw(image)


def retro():
    im, d = sprite()
    # A substantial blue/steel controller, complete with shoulders and thumb grips.
    # The dark edge is thick enough to remain visible on a small, bright LCD.
    d.rectangle((19,3,28,9), fill=INK)
    d.rectangle((21,4,26,9), fill=MID)
    d.rectangle((22,4,24,7), fill=LIGHT)
    d.polygon([(8,8),(18,8),(18,11),(29,11),(29,8),(39,8),
               (43,12),(45,22),(46,34),(43,41),(39,44),(32,44),
               (27,36),(20,36),(15,44),(8,44),(4,41),(1,34),
               (2,22),(4,12)], fill=INK)
    d.polygon([(9,10),(17,10),(17,13),(30,13),(30,10),(38,10),
               (41,13),(43,23),(44,34),(41,39),(38,42),(33,42),
               (28,34),(19,34),(14,42),(9,42),(6,39),(3,34),
               (4,23),(6,13)], fill=SHADOW)
    d.polygon([(9,12),(16,12),(17,15),(30,15),(31,12),(38,12),
               (40,15),(42,24),(42,32),(39,37),(35,38),(29,31),
               (18,31),(12,38),(8,37),(5,32),(5,24),(7,15)], fill=MID)
    d.line([(7,22),(8,16),(10,13),(16,13)], fill=LIGHT, width=2)
    d.line([(18,15),(29,15),(31,13),(37,13)], fill=LIGHT, width=2)
    # Strong dark cross, bevelled with a single light edge.
    d.rounded_rectangle((6,19,20,34), radius=4, fill=SHADOW)
    d.rounded_rectangle((7,20,19,33), radius=3, fill="#566D91")
    d.rectangle((11,21,15,32), fill=INK)
    d.rectangle((8,25,18,29), fill=INK)
    d.rectangle((12,22,14,24), fill="#9BAFCE")
    d.rectangle((9,26,10,28), fill="#778EAE")
    # Face buttons form a bold four-colour diamond. No fine lettering.
    d.rounded_rectangle((27,19,41,34), radius=4, fill=SHADOW)
    for x,y,c,hi in [
        (31,19,"#7766D4","#BFB3FF"),
        (36,24,"#D46254","#F69E85"),
        (26,24,"#269E89","#82DED1"),
        (31,29,"#D49A31","#F4CA72"),
    ]:
        d.ellipse((x,y,x+7,y+7), fill=INK)
        d.ellipse((x+1,y+1,x+6,y+6), fill=c)
        d.line((x+2,y+2,x+4,y+2), fill=hi, width=1)
    d.rectangle((21,25,24,26), fill=INK)
    d.rectangle((21,29,24,30), fill=INK)
    d.rectangle((21,18,25,20), fill=INK)
    d.rectangle((22,19,24,19), fill="#52C8B3")
    return im


def tile(d, x, y, colour, shade, highlight):
    # A broad, dark border and one restrained highlight, not a pale whole face.
    d.rounded_rectangle((x,y,x+21,y+21), radius=4, fill=INK)
    d.rounded_rectangle((x+2,y+2,x+19,y+19), radius=2, fill=shade)
    d.rounded_rectangle((x+2,y+2,x+19,y+16), radius=2, fill=colour)
    d.rectangle((x+4,y+3,x+17,y+4), fill=highlight)
    d.rectangle((x+3,y+5,x+4,y+14), fill=highlight)


def apps():
    im, d = sprite()
    tile(d, 1, 1, "#386DB7", "#23467E", "#78A7E6")
    tile(d, 25, 1, "#228B80", "#155F60", "#61C7B5")
    tile(d, 1, 25, "#BA792B", "#84511D", "#E8AC51")
    tile(d, 25, 25, "#7861B7", "#503C81", "#A893E5")
    # The high-contrast, thick pictograms read even at half screen brightness.
    d.rectangle((9,6,15,19), fill=DARK_GLYPH)
    d.rectangle((6,9,18,16), fill=DARK_GLYPH)
    d.rectangle((10,7,14,18), fill="#D9E8F8")
    d.rectangle((7,10,17,15), fill="#D9E8F8")
    d.polygon([(32,6),(43,12),(43,15),(32,20)],fill=DARK_GLYPH)
    d.polygon([(33,8),(41,13),(33,18)],fill="#D1F1E7")
    for x in (6,13):
        for y in (30,37):
            d.rectangle((x,y,x+6,y+6),fill=DARK_GLYPH)
            d.rectangle((x+1,y+1,x+5,y+5),fill="#FBE1A7")
    d.polygon([(33,31),(42,29),(42,38),(41,41),(37,42),
               (35,40),(36,37),(39,36),(39,33),(36,34),
               (36,41),(34,44),(30,44),(28,42),(29,39),(33,38)],
              fill=DARK_GLYPH)
    d.polygon([(34,32),(41,30),(41,38),(40,40),(37,41),
               (36,40),(37,38),(40,37),(40,32),(35,34),(35,41),
               (33,43),(30,43),(29,41),(30,40),(34,39)],fill="#E2D7FA")
    return im


def gear_points(outer, root, cx=23.5, cy=23.5):
    points = []
    for i in range(8):
        a = i*pi/4
        for fraction, radius in ((-.5,root),(-.30,root),(-.25,outer),
                                 (.25,outer),(.30,root),(.5,root)):
            angle = a + fraction*pi/4
            points.append((round(cx+cos(angle)*radius), round(cy+sin(angle)*radius)))
    return points


def settings():
    im, d = sprite()
    # Layered navy edge, cool steel face and visibly dark lower bevel.
    d.polygon(gear_points(23,18), fill=INK)
    d.polygon(gear_points(20.6,15.8), fill=SHADOW)
    d.polygon(gear_points(18.8,14.7,23,22), fill=MID)
    d.arc((8,8,38,38), 186, 268, fill=LIGHT, width=2)
    d.arc((8,8,38,38), 5, 84, fill=SHADOW, width=2)
    d.rectangle((20,4,27,6),fill=LIGHT)
    d.rectangle((4,20,6,27),fill=LIGHT)
    d.rectangle((41,21,43,26),fill=SHADOW)
    # Bigger nested circles give the gear a recognizable centre.
    d.ellipse((12,12,35,35), fill=INK)
    d.ellipse((14,14,33,33), fill="#416F80")
    d.ellipse((16,16,31,31), fill="#2D978B")
    d.arc((16,16,31,31), 180, 275, fill="#79DCD0", width=2)
    d.arc((16,16,31,31), 0, 90, fill="#226761", width=2)
    d.ellipse((19,19,28,28), fill=INK)
    d.arc((19,19,28,28), 0, 90, fill=MID, width=1)
    return im


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for name, artwork in (("retro",retro),("apps",apps),("settings",settings)):
        im = artwork()
        assert im.size == (SIZE,SIZE) and im.mode == "RGBA"
        assert im.getchannel("A").getextrema() == (0,255)
        assert im.getchannel("A").histogram()[1:255] == [0]*254
        im.save(OUT / f"dashboard_{name}.png", optimize=True)


if __name__ == "__main__":
    main()
