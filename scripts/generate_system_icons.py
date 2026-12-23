#!/usr/bin/env python3
"""Draw the colour console icons in one shared style. Original drawings; no logos or lettering.

Every home console uses the same camera angle (top face over front face), footprint,
outline weight and feet, so the set matches. Handhelds are drawn front on.
The Game Boy family and the GameCube artwork are kept as they are and not generated here.
"""
from pathlib import Path

RES = Path(__file__).resolve().parents[1] / "app/src/main/res/drawable"
LINE = 1.5

def box(x, y, w, h, r=1.5):
    return (f"M{x+r},{y} H{x+w-r} Q{x+w},{y} {x+w},{y+r} V{y+h-r} Q{x+w},{y+h} {x+w-r},{y+h} "
            f"H{x+r} Q{x},{y+h} {x},{y+h-r} V{y+r} Q{x},{y} {x+r},{y} Z")

def oval(cx, cy, rx, ry=None):
    ry = rx if ry is None else ry
    return f"M{cx-rx},{cy} A{rx},{ry} 0 1,0 {cx+rx},{cy} A{rx},{ry} 0 1,0 {cx-rx},{cy} Z"

def p(d, fill="#00000000", stroke=None, width=LINE):
    return (d, fill, stroke, width)

def console(top, front, edge, shine, inset=10):
    """The shared console body: feet, top face and front face."""
    return [
        p(box(14, 63, 11, 4, 1.2), edge), p(box(71, 63, 11, 4, 1.2), edge),
        p(f"M{7+inset},13 H{89-inset} Q{92-inset},13 {93-inset},15.5 L89,43 H7 L{3+inset},15.5 Q{4+inset},13 {7+inset},13 Z",
          top, edge),
        p(f"M{9+inset},15 H{87-inset}", stroke=shine, width=1),
        p(box(7, 43, 82, 21, 4), front, edge),
        p("M10,46 H86", stroke=shine, width=1),
    ]

def nes():
    c = console("#E2E0DA", "#B9B7B3", "#39383D", "#F7F6F2", inset=6)
    c += [p("M62,13.8 H83 L88,42.2 H66 Z", "#4A4A52"),
          p(box(20, 20, 40, 17, 2), "#C9C7C1", "#6B696B", 1),
          p(box(24, 23, 32, 3, 1), "#8E8C8C"), p(box(24, 29, 32, 1.4, .5), "#9B999A"),
          p("M68,19 H79 M69,23 H80 M70,27 H81", stroke="#8A8992", width=1.4),
          p(box(12, 49, 40, 11, 2), "#4A4A52", "#39383D", 1),
          p(box(16, 52, 13, 5, 1), "#E2E0DA", "#C0464C", 1), p(box(33, 52, 13, 5, 1), "#E2E0DA", "#C0464C", 1),
          p(oval(56.5, 54.5, 1.7), "#E5484D"),
          p(box(64, 50, 9, 9, 2), "#2B2B31", "#6B696B", 1), p(box(76, 50, 9, 9, 2), "#2B2B31", "#6B696B", 1)]
    return c

def snes():
    c = console("#DAD8E0", "#B7B4C2", "#3F3A58", "#F4F2F8")
    c += [p(oval(48, 27, 27, 13), "#C4C1CE", "#8D89A0", 1),
          p(box(27, 17, 42, 9, 2), "#8D89A0", "#3F3A58", 1), p(box(31, 19.5, 34, 4, 1), "#2F2B42"),
          p(box(38, 30, 20, 6, 1.5), "#E7E5EC", "#8D89A0", .9),
          p(box(14, 28, 9, 12, 2), "#8264C4", "#4C3A86", 1.2), p(box(73, 28, 9, 12, 2), "#8264C4", "#4C3A86", 1.2),
          p("M16.5,31 H20.5 M75.5,31 H79.5", stroke="#C3B0F0", width=1.1),
          p(box(16, 50, 27, 9, 3), "#8D89A0", "#3F3A58", 1), p(box(53, 50, 27, 9, 3), "#8D89A0", "#3F3A58", 1),
          p(oval(22, 54.5, 2.3), "#2F2B42"), p(oval(30, 54.5, 2.3), "#2F2B42"),
          p(oval(59, 54.5, 2.3), "#2F2B42"), p(oval(67, 54.5, 2.3), "#2F2B42"),
          p(oval(48, 54.5, 1.6), "#E5484D")]
    return c

def md():
    c = console("#565967", "#404250", "#1B1C24", "#858999")
    c += [p(oval(56, 28, 24, 13), "#22232B", "#8A8D9C", 1.2),
          p(oval(56, 28, 18, 9.5), "#353741", "#C9A34E", 1),
          p(box(40, 25, 32, 5, 1.5), "#121318", "#8A8D9C", .9),
          p(box(16, 19, 10, 4, 1), "#8A8D9C", "#15161C", .8),
          p(box(16, 27, 6, 11, 1.5), "#121318", "#8A8D9C", .8), p(box(17, 28.5, 4, 4, .8), "#E5E6EC"),
          p(oval(29, 20.5, 1.6), "#E5484D"),
          p(box(14, 51, 12, 8, 2), "#121318", "#8A8D9C", 1), p(box(30, 51, 12, 8, 2), "#121318", "#8A8D9C", 1),
          p("M52,52 H82 M52,55 H82 M52,58 H82", stroke="#6E7180", width=1.1),
          p("M52,49 H82", stroke="#C9A34E", width=1.2)]
    return c

def sms():
    c = console("#4D5061", "#383A48", "#1B1C24", "#858999", inset=12)
    c += [p("M25,17 H71 L76,34 H20 Z", "#1B1C23", "#878A9B", 1.2),
          p(box(30, 20, 36, 4, 1), "#0C0D11"),
          p("M23,28 H73 L74,31.5 H22 Z", "#D9454E"),
          p(box(16, 37, 22, 3.5, 1), "#D9454E"), p(box(41, 37, 9, 3.5, 1), "#D7D9E0"), p(box(52, 37, 9, 3.5, 1), "#D7D9E0"),
          p(box(14, 51, 10, 8, 1.5), "#101117", "#A6A9B8", 1), p(box(28, 51, 10, 8, 1.5), "#101117", "#A6A9B8", 1),
          p(box(42, 51, 10, 8, 1.5), "#101117", "#A6A9B8", 1),
          p(box(58, 52, 25, 4, 1), "#08090C"), p("M58,59 H83", stroke="#D9454E", width=1.6)]
    return c

def ps1():
    c = console("#D5D7D9", "#AFB2B7", "#474B55", "#F4F5F6")
    c += [p(oval(48, 28, 22, 13), "#BFC2C6", "#6D727D", 1.3),
          p(oval(48, 27, 18, 10.5), "#E3E5E7", "#8F949D", .9),
          p("M36,23 Q42,19 52,19", stroke="#FFFFFF", width=1.8),
          p(box(44, 38, 8, 2, .8), "#6D727D"),
          p(oval(19, 23, 4, 2.6), "#C9CCD1", "#6D727D", 1), p(oval(18, 34, 6, 4), "#C9CCD1", "#6D727D", 1),
          p(oval(78, 34, 6, 4), "#C9CCD1", "#6D727D", 1),
          p(oval(27, 39.5, 1.5), "#46C38A"),
          p(box(17, 47.5, 25, 5, 1), "#7E838D", "#474B55", .9), p(box(54, 47.5, 25, 5, 1), "#7E838D", "#474B55", .9),
          p(box(20, 55, 19, 6, 2.5), "#3A3E48"), p(box(57, 55, 19, 6, 2.5), "#3A3E48")]
    return c

def dc():
    c = console("#F1EFE8", "#D2D0C9", "#565C66", "#FFFFFF")
    c += [p(oval(48, 28, 23, 13), "#D5D7D6", "#80878F", 1.3),
          p(oval(48, 27, 19, 10.5), "#EBEDEB", "#A5ABB0", .9),
          p("M35,23 Q42,18.5 53,19", stroke="#FFFFFF", width=1.8),
          p(box(42, 14.5, 12, 2.5, 1), "#9AA1A8"),
          p(oval(19, 33, 6, 4), "#C3C8CC", "#565C66", 1), p(oval(77, 33, 6, 4), "#C3C8CC", "#565C66", 1),
          p("M19,30.5 V33 M16.8,31.6 Q15,35.5 19,35.6 Q23,35.5 21.2,31.6", stroke="#565C66", width=.9),
          p("M74.5,34.8 L77,30.8 L79.5,34.8 Z", stroke="#565C66", width=.9),
          p(oval(48, 39.5, 2.2, 1.5), "#F28C28")]
    for x in (15, 32, 52, 69):
        c += [p(box(x, 50, 12, 9, 2), "#5B7C99", "#3F5468", 1), p(f"M{x+3},53 H{x+9}", stroke="#C6D8E8", width=1.4)]
    return c

def n64():
    c = console("#646875", "#484B57", "#1F2129", "#9CA1AF", inset=14)
    c += [p("M33,17 H63 L67,27 H29 Z", "#3A3D48", "#A9AEBB", 1.2), p(box(35, 19.5, 26, 4, 1), "#16171D"),
          p(box(38, 30, 20, 9, 2), "#525663", "#8D92A0", .9),
          p(box(19, 32, 12, 5.5, 1.5), "#D7D9E0", "#2B2E37", 1), p(box(65, 32, 12, 5.5, 1.5), "#D7D9E0", "#2B2E37", 1),
          p(oval(48, 41, 1.6), "#E5484D")]
    for x, accent in ((12, "#4F7FE0"), (31, "#3DAE6B"), (50, "#E8B93B"), (69, "#D9454E")):
        c += [p(box(x, 49, 15, 11, 4), "#22242C", "#A9AEBB", 1), p(box(x+4, 53, 7, 3, 1.2), accent)]
    return c

def gg():
    c = [p("M13,17 Q18,11 30,11 H66 Q78,11 83,17 Q92,27 92,41 Q92,61 79,64 H17 Q4,61 4,41 Q4,27 13,17 Z", "#1A1C24"),
         p("M13,14 Q18,8 30,8 H66 Q78,8 83,14 Q92,24 92,38 Q92,58 79,61 H17 Q4,58 4,38 Q4,24 13,14 Z", "#3B3F4E", "#14151C"),
         p("M15,16 Q20,11.5 30,11.5 H66 Q76,11.5 81,16", stroke="#7A8096", width=1.6),
         p(box(27, 15, 42, 40, 3), "#1C1F29", "#6A7085", 1),
         p(box(32, 20, 32, 28, 1), "#7FC3C0", "#10222A", 1), p(box(33, 21, 30, 4, .5), "#C8EDE6"),
         p("M33,47 L47,33 L54,40 L58,37 L63,43 V47 Z", "#4F9A9A"),
         p(oval(16, 33, 9), "#20222C", "#8A90A4", 1),
         p("M13.5,27.5 H18.5 V30.5 H21.5 V35.5 H18.5 V38.5 H13.5 V35.5 H10.5 V30.5 H13.5 Z", "#C9CDD8"),
         p(oval(76, 40, 4.2), "#C9CDD8", "#14151C", 1), p(oval(84, 32, 4.2), "#C9CDD8", "#14151C", 1),
         p(box(72, 17, 11, 5, 2.5), "#4F8FE0", "#14151C", 1),
         p(oval(22, 18, 1.6), "#E5484D"),
         p("M11,49 H21 M12,52.5 H21 M75,50 H85 M75,53.5 H84", stroke="#14151C", width=1.4)]
    return c

def psp():
    c = [p("M20,17 H76 Q93,17 93,40 Q93,63 76,63 H20 Q3,63 3,40 Q3,17 20,17 Z", "#101116"),
         p("M20,14 H76 Q93,14 93,36 Q93,58 76,58 H20 Q3,58 3,36 Q3,14 20,14 Z", "#2C2F3B", "#0C0D12"),
         p("M20,17 H76", stroke="#7C839B", width=1.6),
         p(box(25, 19, 46, 33, 2), "#12131A", "#8C93AA", 1),
         p(box(28, 22, 40, 27, 1), "#3E78B8"),
         p("M28,40 Q40,30 52,36 Q62,40 68,31 V49 H28 Z", "#2B5A90"),
         p("M29,23 H67", stroke="#A9CBEF", width=1),
         p(oval(14, 30, 7.5), "#1A1C25", "#6A7085", .8),
         p("M12,24.5 H16 L14,28 Z M12,35.5 H16 L14,32 Z M8.5,28 V32 L12,30 Z M19.5,28 V32 L16,30 Z", "#D5D8E2"),
         p(oval(14, 46, 5), "#535869", "#B5BACB", 1), p(oval(14, 46, 2.2), "#2C2F3B"),
         p(box(24.5, 54.5, 8, 2, 1), "#8C93AA"), p(box(44, 54.5, 8, 2, 1), "#8C93AA"), p(box(63.5, 54.5, 8, 2, 1), "#8C93AA")]
    for x, y, colour in ((82, 24, "#54C9A0"), (76.5, 30, "#E58FC0"), (87.5, 30, "#E5646C"), (82, 36, "#6FA8E8")):
        c += [p(oval(x, y, 3.1), "#E3E5EC"), p(oval(x, y, 1.2), colour)]
    return c

def vector(paths):
    out = ['<?xml version="1.0" encoding="utf-8"?>',
           '<!-- Generated by scripts/generate_system_icons.py -->',
           '<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="96dp" '
           'android:height="72dp" android:viewportWidth="96" android:viewportHeight="72">']
    for d, fill, stroke, width in paths:
        line = f'    <path android:pathData="{d}" android:fillColor="{fill}"'
        if stroke:
            line += (f' android:strokeColor="{stroke}" android:strokeWidth="{width}"'
                     ' android:strokeLineJoin="round" android:strokeLineCap="round"')
        out.append(line + " />")
    return "\n".join(out) + "\n</vector>\n"

if __name__ == "__main__":
    for name, draw in (("nes", nes), ("snes", snes), ("md", md), ("sms", sms), ("gg", gg),
                       ("ps1", ps1), ("psp", psp), ("dc", dc), ("n64", n64)):
        (RES / f"system_colour_{name}.xml").write_text(vector(draw()))
