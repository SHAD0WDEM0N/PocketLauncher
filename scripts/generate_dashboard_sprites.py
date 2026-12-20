#!/usr/bin/env python3
"""Selected PocketLauncher concepts R2, A2, S1; original 32x32 pixel icons."""
from pathlib import Path
from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parents[1] / "app/src/main/res/drawable-nodpi"
N = 32

INK = "#172331"

DARK = "#354556"

STEEL = "#586E84"

MID = "#8CA0B2"

LIGHT = "#B9C9D4"

PALE = "#DCE5E8"

TEAL = "#59B9B5"

TEAL_D = "#2B777D"

RED = "#CE6860"

AMBER = "#E1AB52"

BLUE = "#599DCD"

GREEN = "#7AAA79"

def new():
    i = Image.new("RGBA", (N,N), (0,0,0,0))
    return i, ImageDraw.Draw(i)

def box(d,xy,c): d.rectangle(xy, fill=c)

def poly(d,p,c): d.polygon(p, fill=c)

def line(d,p,c,width=1): d.line(p,fill=c,width=width)

def oval(d,b,c): d.ellipse(b,fill=c)

def cross(d,x,y,c=INK,hi=None):
    box(d,(x+2,y,x+4,y+6),c)
    box(d,(x,y+2,x+6,y+4),c)
    if hi: box(d,(x+3,y+1,x+3,y+2),hi); box(d,(x+1,y+3,x+2,y+3),hi)

def button(d,x,y,c):
    poly(d,[(x+1,y),(x+3,y),(x+4,y+1),(x+4,y+3),(x+3,y+4),(x+1,y+4),(x,y+3),(x,y+1)],INK)
    box(d,(x+1,y+1,x+3,y+3),c)
    box(d,(x+1,y+1,x+2,y+1),PALE)

def retro_2():
    """Cream 8/16-bit-style pad with dark controls and two coral buttons."""
    i,d=new()
    poly(d,[(7,6),(24,6),(28,9),(30,13),(30,19),(27,24),(23,26),
            (18,25),(13,25),(8,26),(4,24),(1,19),(1,13),(3,9)],INK)
    poly(d,[(7,8),(24,8),(27,10),(28,14),(28,19),(26,22),(23,24),
            (18,23),(13,23),(8,24),(5,22),(3,19),(3,14),(5,10)],MID)
    poly(d,[(7,9),(24,9),(26,11),(27,14),(27,18),(24,21),(19,21),
            (13,21),(7,21),(4,18),(4,14),(6,11)],LIGHT)
    line(d,[(5,14),(7,10),(24,10),(26,13)],PALE)
    cross(d,5,13,INK,STEEL)
    oval(d,(18,12,27,21),STEEL)
    button(d,19,16,RED); button(d,23,12,"#AA6D90")
    box(d,(13,17,14,18),DARK);box(d,(16,17,17,18),DARK)
    box(d,(13,11,17,12),TEAL_D)
    return i

def tile(d,x,y,c,depth):
    poly(d,[(x+1,y),(x+12,y),(x+13,y+1),(x+13,y+12),(x+12,y+13),
            (x+1,y+13),(x,y+12),(x,y+1)],INK)
    box(d,(x+1,y+1,x+12,y+12),depth)
    box(d,(x+2,y+2,x+11,y+10),c)
    box(d,(x+2,y+2,x+11,y+2),MID)

def apps_2():
    """Four restrained, chunky app tiles with one large glyph per tile."""
    i,d=new()
    tile(d,1,1,"#4276A3","#2B465F")
    tile(d,17,1,TEAL_D,"#23545A")
    tile(d,1,17,"#A77B42","#624A30")
    tile(d,17,17,"#71679E","#4B436C")
    cross(d,4,4,PALE)
    poly(d,[(21,4),(28,7),(28,8),(21,12)],PALE)
    box(d,(4,21,12,27),PALE);box(d,(4,19,8,21),PALE);box(d,(5,22,11,26),AMBER)
    for x in (20,25):
        for y in (20,25):box(d,(x,y,x+3,y+3),PALE)
    return i

def gear_shape(d):
    # Squared, stepped teeth, even thickness; shared outline palette.
    outline=[(12,1),(19,1),(19,5),(21,6),(25,3),(29,7),(26,11),(27,12),
             (31,12),(31,19),(27,19),(26,21),(29,25),(25,29),(21,26),
             (19,27),(19,31),(12,31),(12,27),(10,26),(6,29),(2,25),
             (5,21),(4,19),(0,19),(0,12),(4,12),(5,10),(2,6),(6,2),
             (10,5),(12,4)]
    poly(d,outline,INK)
    inner=[(round(15.5+(x-15.5)*.88),round(15.5+(y-15.5)*.88)) for x,y in outline]
    poly(d,inner,MID)
    line(d,[(4,7),(6,5),(10,8),(13,6),(14,3),(17,3)],LIGHT)
    line(d,[(17,29),(18,25),(21,24),(25,27),(27,25)],STEEL)
    oval(d,(7,7,24,24),INK)

def settings_1():
    """Reference-inspired gear with two crossed tools, simplified."""
    i,d=new();gear_shape(d)
    oval(d,(9,9,22,22),DARK)
    line(d,[(10,21),(21,10)],INK,5)
    line(d,[(10,21),(21,10)],LIGHT,3)
    poly(d,[(18,8),(19,11),(21,12),(24,10),(24,13),(22,15),(19,14),(17,12),(17,10)],LIGHT)
    line(d,[(19,9),(19,11),(21,12),(23,10)],DARK)
    line(d,[(10,10),(20,20)],INK,4)
    line(d,[(10,10),(17,17)],PALE,2)
    line(d,[(17,17),(22,22)],TEAL,4)
    line(d,[(18,18),(22,22)],TEAL_D)
    return i

def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for name, artwork in (("retro", retro_2), ("apps", apps_2), ("settings", settings_1)):
        im = artwork()
        assert im.size == (N, N) and im.mode == "RGBA"
        assert im.getchannel("A").getextrema() == (0, 255)
        assert not any(im.getchannel("A").histogram()[1:255])
        im.save(OUT / f"dashboard_{name}.png", optimize=True)


if __name__ == "__main__":
    main()
