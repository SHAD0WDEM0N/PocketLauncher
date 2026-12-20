#!/usr/bin/env python3
"""Original PocketLauncher home icons, authored at 48x48 pixels (Pillow)."""
from pathlib import Path
from math import cos, sin, pi
from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parents[1] / "app/src/main/res/drawable-nodpi"
SIZE = 48
INK = "#202B39"
DEEP = "#35465A"
STEEL = "#8B9EAF"
SILVER = "#C6D0DB"
SHINE = "#F2F4EF"
TEAL = "#65C9BF"
GOLD = "#E8B66B"
LAVENDER = "#A69CDA"


def sprite():
    image = Image.new("RGBA", (SIZE, SIZE), (0, 0, 0, 0))
    return image, ImageDraw.Draw(image)


def rect(d, box, colour):
    d.rectangle(box, fill=colour)


def poly(d, points, colour):
    d.polygon(points, fill=colour)


def pad(d, x, y, colour=INK, highlight=STEEL):
    rect(d, (x + 3, y, x + 6, y + 9), colour)
    rect(d, (x, y + 3, x + 9, y + 6), colour)
    rect(d, (x + 4, y + 1, x + 5, y + 2), highlight)
    rect(d, (x + 1, y + 4, x + 2, y + 5), highlight)


def button(d, x, y, colour, light):
    poly(d, [(x+1,y),(x+4,y),(x+5,y+1),(x+5,y+4),
             (x+4,y+5),(x+1,y+5),(x,y+4),(x,y+1)], INK)
    rect(d,(x+1,y+1,x+4,y+4),colour)
    rect(d,(x+1,y+1,x+3,y+1),light)


def retro():
    im, d = sprite()
    # A short, curled lead and two-tone shell, with stepped plastic bevels.
    poly(d, [(22,15),(22,10),(24,8),(29,8),(30,7),(30,4),
             (28,4),(28,2),(32,2),(34,4),(34,8),(31,11),
             (26,11),(25,12),(25,15)], INK)
    d.line([(23,13),(23,10),(25,9),(30,9),(32,7),(32,4)], fill=STEEL)
    poly(d, [(12,12),(35,12),(41,15),(44,20),(46,29),(45,37),
             (42,41),(37,43),(33,41),(28,34),(19,34),(15,41),
             (10,43),(5,40),(2,35),(2,27),(4,20),(7,15)], INK)
    poly(d, [(12,14),(35,14),(40,17),(42,21),(44,29),(43,36),
             (41,39),(37,41),(34,39),(29,32),(18,32),(13,39),
             (10,41),(6,38),(4,34),(4,27),(6,21),(9,17)], STEEL)
    poly(d, [(12,15),(35,15),(39,18),(41,22),(42,29),(40,35),
             (36,37),(31,30),(16,30),(11,37),(7,36),(5,32),(5,26),
             (7,21),(9,18)], SILVER)
    d.line([(7,24),(9,19),(12,16),(34,16),(38,18)], fill=SHINE, width=2)
    # D-pad recessed in a distinct blue-grey surround.
    poly(d, [(10,20),(16,20),(20,24),(20,29),(16,33),(10,33),
             (6,29),(6,24)], "#72869C")
    pad(d, 8, 22, INK, "#63788D")
    # Four face buttons, distinct colour cues and dark separators.
    poly(d, [(32,19),(37,19),(41,23),(42,28),(38,33),(31,33),
             (27,29),(27,24)], "#75899F")
    button(d, 32, 18, LAVENDER, "#D9CFF8")
    button(d, 37, 23, "#D7847D", "#F8B4A4")
    button(d, 27, 23, TEAL, "#B1EEE2")
    button(d, 32, 28, GOLD, "#FBE1A6")
    rect(d, (21, 24, 24, 25), DEEP)
    rect(d, (21, 28, 24, 29), DEEP)
    rect(d, (22, 19, 23, 20), "#4D9F98")
    return im


def tile(d, x, y, base, dark, light):
    points = [(x+3,y),(x+17,y),(x+20,y+3),(x+20,y+17),
              (x+17,y+20),(x+3,y+20),(x,y+17),(x,y+3)]
    poly(d, points, INK)
    poly(d, [(x+3,y+2),(x+17,y+2),(x+18,y+3),(x+18,y+17),
             (x+17,y+18),(x+3,y+18),(x+2,y+17),(x+2,y+3)], dark)
    rect(d,(x+3,y+3,x+17,y+15),base)
    rect(d,(x+3,y+3,x+17,y+4),light)
    rect(d,(x+3,y+5,x+4,y+14),light)


def apps():
    im, d = sprite()
    tile(d, 2, 2, "#497EAF", "#36577C", "#82BBE8")
    tile(d, 25, 2, "#4F9D91", "#33695F", "#90DBCD")
    tile(d, 2, 25, "#B88B4D", "#765633", "#F0D092")
    tile(d, 25, 25, "#8075B4", "#534A83", "#C2B7F0")
    # Game, media, app tiles, music: each drawn with the shared pixel language.
    poly(d, [(8,9),(16,9),(18,11),(19,16),(17,18),(15,16),
             (10,16),(8,18),(6,16),(6,12)], INK)
    rect(d,(8,10,16,14),SHINE)
    rect(d,(9,11,9,13),DEEP); rect(d,(8,12,10,12),DEEP)
    rect(d,(14,11,15,12), "#D7847D")
    poly(d, [(33,8),(41,12),(41,14),(33,18)], INK)
    poly(d, [(34,10),(39,13),(34,16)], SHINE)
    for x in (8,14):
        for y in (31,37):
            rect(d,(x,y,x+4,y+4),INK)
            rect(d,(x+1,y+1,x+3,y+3),SHINE)
    poly(d, [(34,31),(41,29),(41,32),(41,39),(39,41),(36,41),
             (35,39),(37,37),(39,37),(39,33),(36,34),(36,41),
             (34,43),(31,43),(30,41),(32,39),(34,39)], INK)
    d.line([(35,32),(40,31),(40,38),(38,38)],fill=SHINE)
    d.line([(35,34),(35,40),(32,41)],fill=SHINE)
    return im


def gear_points(outer, root, cx=23.5, cy=23.5):
    # Eight broad, square-ended teeth, no antialiasing.
    points = []
    for i in range(8):
        a = i*pi/4
        for fraction, radius in ((-.5,root),(-.28,root),(-.23,outer),
                                 (.23,outer),(.28,root),(.5,root)):
            angle = a + fraction*pi/4
            points.append((round(cx+cos(angle)*radius), round(cy+sin(angle)*radius)))
    return points


def settings():
    im, d = sprite()
    poly(d, gear_points(22,17), INK)
    poly(d, gear_points(20,15.5), STEEL)
    # Upper-left bevel and lower-right shadow across the toothed body.
    highlight = Image.new("RGBA", (SIZE,SIZE))
    hd = ImageDraw.Draw(highlight)
    poly(hd, gear_points(19,14.5,23,22), SILVER)
    im.alpha_composite(highlight)
    d = ImageDraw.Draw(im)
    d.arc((9,9,38,38), 182, 274, fill=SHINE, width=2)
    d.arc((9,9,38,38), 0, 90, fill=DEEP, width=2)
    rect(d,(21,4,26,5),SHINE)
    rect(d,(4,21,5,26),SILVER)
    rect(d,(42,21,43,26),DEEP)
    rect(d,(21,42,26,43),DEEP)
    # Layered bearing and a coloured inner collar make this read as steel.
    d.ellipse((13,13,34,34), fill=INK)
    d.ellipse((15,15,32,32), fill=DEEP)
    d.ellipse((16,16,31,31), fill="#4A8D90")
    d.arc((16,16,31,31),180,275,fill="#9BE3D5",width=2)
    d.arc((16,16,31,31),0,90,fill="#2E686E",width=2)
    d.ellipse((20,20,27,27),fill=INK)
    d.arc((20,20,27,27),0,90,fill="#8095A6",width=1)
    return im


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for name, artwork in (("retro",retro),("apps",apps),("settings",settings)):
        im = artwork()
        assert im.size == (SIZE,SIZE) and im.mode == "RGBA"
        assert set(im.getchannel("A").getdata()) == {0,255}
        im.save(OUT / f"dashboard_{name}.png", optimize=True)


if __name__ == "__main__":
    main()
