#!/usr/bin/env python3
"""Original 32×32 PocketLauncher pixel icons with a restrained palette."""
from pathlib import Path
from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parents[1] / "app/src/main/res/drawable-nodpi"
SIZE = 32
INK = "#182332"
DEEP = "#344150"
STEEL = "#53667D"
MID = "#8295AB"
LIGHT = "#BBC8D1"
SILVER = "#DFE6E8"
TEAL = "#53B9BB"


def sprite():
    im = Image.new("RGBA", (SIZE, SIZE))
    return im, ImageDraw.Draw(im)


def rect(d, box, color):
    d.rectangle(box, fill=color)


def retro():
    im, d = sprite()
    # Original twin-stick controller: bold shape, flat blue-grey plastic.
    d.polygon([(6,5),(11,5),(13,7),(18,7),(20,5),(25,5),
               (28,8),(29,13),(30,22),(29,26),(26,28),(22,27),
               (19,22),(12,22),(9,27),(5,28),(2,26),(1,22),
               (2,13),(3,8)], fill=INK)
    d.polygon([(6,7),(10,7),(12,9),(19,9),(21,7),(25,7),
               (27,9),(28,14),(28,22),(27,25),(25,26),(23,25),
               (20,20),(11,20),(8,25),(6,26),(4,25),(3,22),
               (4,14),(5,9)], fill=STEEL)
    # A restrained top bevel and darker grip ends.
    d.line([(4,14),(5,10),(7,8),(10,8),(12,10),(19,10),
            (21,8),(24,8),(26,10)], fill=MID, width=1)
    d.polygon([(4,19),(7,21),(9,21),(8,25),(6,26),(4,25)], fill=DEEP)
    d.polygon([(24,21),(27,19),(27,25),(25,26),(23,25),(22,23)], fill=DEEP)
    # Cross D-pad with 2-pixel-thick arms.
    rect(d,(7,11,10,17),INK)
    rect(d,(5,13,12,15),INK)
    rect(d,(8,12,9,16),MID)
    rect(d,(6,14,11,14),MID)
    # Four coloured buttons, no text and no tiny cosmetic details.
    for x,y,colour in ((22,10,"#D9AA47"),(25,13,"#C85D58"),
                       (22,16,"#6AA773"),(19,13,"#5C9FC6")):
        rect(d,(x,y,x+2,y+2),INK)
        rect(d,(x,y,x+1,y+1),colour)
    for x in (10,17):
        d.ellipse((x,17,x+6,23), fill=INK)
        d.ellipse((x+1,18,x+5,22), fill=MID)
        d.ellipse((x+2,19,x+4,21), fill=DEEP)
    rect(d,(14,12,16,13),INK)
    rect(d,(15,15,16,15),INK)
    rect(d,(14,10,16,10),TEAL)
    return im


def apps():
    im, d = sprite()
    # CD in the background, cartridge in front; a single four-square app badge.
    d.ellipse((14,1,30,17),fill=INK)
    d.ellipse((15,2,29,16),fill=LIGHT)
    d.polygon([(21,2),(23,2),(24,8),(22,8),(19,3)],fill=SILVER)
    d.polygon([(29,8),(29,10),(24,12),(23,10),(27,8)],fill="#96C5C6")
    d.polygon([(18,4),(20,7),(19,8),(15,5)],fill="#B6ABD0")
    d.ellipse((19,6,25,12),fill=STEEL)
    d.ellipse((21,8,23,10),fill=INK)
    # Blank, generic game cartridge: original label, no game artwork or logos.
    d.polygon([(2,8),(19,8),(21,10),(21,27),(19,29),(2,29),
               (1,27),(1,10)],fill=INK)
    rect(d,(3,10,19,27),STEEL)
    rect(d,(3,10,19,11),MID)
    rect(d,(4,12,7,25),DEEP)
    for y in (13,16,19,22):
        rect(d,(4,y,7,y),MID)
    rect(d,(9,13,17,23),INK)
    rect(d,(10,14,16,22), "#316C83")
    # A minimal abstract label: blue field, light stripe, teal blocks.
    rect(d,(10,14,16,15),LIGHT)
    rect(d,(11,18,13,20),TEAL)
    rect(d,(14,19,16,21),MID)
    rect(d,(9,25,11,25),DEEP)
    # Instead of four busy individual icons, one uncluttered app-grid badge.
    d.rounded_rectangle((20,19,30,30),radius=2,fill=INK)
    rect(d,(21,20,29,29), "#2B777D")
    rect(d,(21,20,29,20),TEAL)
    for x in (22,26):
        for y in (22,26):
            rect(d,(x,y,x+2,y+2),SILVER)
    return im


# The same polygon offset is used for the outer edge and bevel; visible steps
# are native pixels, not antialiased vector strokes.
GEAR = [(13,1),(18,1),(19,5),(21,6),(25,4),(28,7),
        (26,11),(27,13),(31,14),(31,18),(27,19),(26,21),
        (28,25),(25,28),(21,26),(19,27),(18,31),(13,31),
        (12,27),(10,26),(6,28),(3,25),(5,21),(4,19),
        (0,18),(0,14),(4,13),(5,11),(3,7),(6,4),
        (10,6),(12,5)]


def settings():
    im,d=sprite()
    d.polygon(GEAR,fill=INK)
    # Use an inset of one native pixel for the cool metal face.
    inner=[(round(15.5+(x-15.5)*.9),round(15.5+(y-15.5)*.9)) for x,y in GEAR]
    d.polygon(inner,fill=MID)
    d.line([(4,8),(6,6),(10,8),(13,6),(14,3),(17,3)], fill=LIGHT, width=1)
    d.line([(27,22),(26,25),(25,26),(21,24),(18,26),(17,29),(14,29)],fill=STEEL,width=1)
    d.ellipse((6,6,25,25),fill=INK)
    d.ellipse((8,8,23,23),fill=DEEP)
    # Two crossed tools, intentionally chunky at 32px. Wrench upper right.
    d.line([(11,21),(21,11)], fill=INK, width=5)
    d.line([(11,21),(21,11)], fill=LIGHT, width=3)
    d.polygon([(19,8),(20,11),(22,12),(24,10),(24,13),(22,15),
               (19,14),(17,12),(17,10)],fill=LIGHT)
    d.line([(19,9),(19,11),(21,12),(23,10)], fill=DEEP,width=1)
    d.line([(10,10),(20,20)],fill=INK,width=4)
    d.line([(10,10),(17,17)],fill=SILVER,width=2)
    d.line([(17,17),(21,21)],fill=TEAL,width=4)
    d.line([(18,18),(21,21)],fill="#2C8990",width=1)
    return im


def main():
    OUT.mkdir(parents=True,exist_ok=True)
    for name,artwork in (("retro",retro),("apps",apps),("settings",settings)):
        im=artwork()
        assert im.size==(SIZE,SIZE) and im.mode=="RGBA"
        assert im.getchannel("A").getextrema()==(0,255)
        assert not any(im.getchannel("A").histogram()[1:255])
        im.save(OUT/f"dashboard_{name}.png",optimize=True)


if __name__=="__main__":
    main()
