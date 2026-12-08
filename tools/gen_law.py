#!/usr/bin/env python3
"""The bank's guards and the village constables: two faces of each as skins for LawmanModel, their spawn eggs' models.

A skin is the 64-unit biped sheet painted with skin_art at one pixel to the unit, laid out twice as fine (128 x 128), and then
given what only the finer grid can carry: the badge, the name plate, collar pins, buttons, stitching, the shoulder patches,
the trouser stripe, the laces. The additions of the model lie below the figure: cap and peak, stab vest, duty belt, holster,
radio and baton. Needs Pillow and numpy; run from the repository root:  python3 tools/gen_law.py
"""
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import looks_text as lt
from looks_core import ASSETS, noise, write_json
from pixelart import tone
from skin_art import ARM, BODY, HEAD, LEG, Skin, face

K = 2  # sheet pixels to one model unit

SILVER, GOLD, BLACK = (198, 204, 214), (214, 176, 84), (22, 22, 26)


def rects(u, v, w, h, d):
    """The faces of a box in the sheet, in fine pixels."""
    return {name: (x * K, y * K, fw * K, fh * K) for name, (x, y, fw, fh) in Skin.face_rects(u, v, w, h, d).items()}


class Fine:
    """The fine sheet: the coarse skin laid two by two, and a pen that writes single fine pixels on a face of a box."""

    def __init__(self, skin):
        self.a = np.repeat(np.repeat(skin.a, K, axis=0), K, axis=1)

    def px(self, box, side, x, y, colour, f=0.0):
        fx, fy, fw, fh = rects(*box)[side]
        if 0 <= x < fw and 0 <= y < fh:
            self.a[fy + y, fx + x] = tuple(tone(colour, f)[:3]) + (255,) if f else tuple(colour[:3]) + (255,)

    def run(self, box, side, x0, x1, y, colour, f=0.0):
        for x in range(x0, x1 + 1):
            self.px(box, side, x, y, colour, f)

    def col(self, box, side, x, y0, y1, colour, f=0.0):
        for y in range(y0, y1 + 1):
            self.px(box, side, x, y, colour, f)

    def shade(self, box, side, x, y, f):
        fx, fy, fw, fh = rects(*box)[side]
        if 0 <= x < fw and 0 <= y < fh:
            self.a[fy + y, fx + x, :3] = tone(tuple(int(v) for v in self.a[fy + y, fx + x, :3]), f)[:3]

    def grain(self, seed, amount=0.045):
        """A trace of unevenness over everything painted, so that no cloth is a flat run of two tones."""
        h, w = self.a.shape[:2]
        for y in range(h):
            for x in range(w):
                if self.a[y, x, 3]:
                    self.a[y, x, :3] = tone(tuple(int(v) for v in self.a[y, x, :3]), (noise(x, y, seed) - 0.5) * 2 * amount)[:3]

    def part(self, box, paint):
        """Paints every face of one of the model's additions: paint(side, x, y, w, h) gives a colour or None."""
        for side, (fx, fy, fw, fh) in rects(*box).items():
            for y in range(fh):
                for x in range(fw):
                    c = paint(side, x, y, fw, fh)
                    if c is not None:
                        self.a[fy + y, fx + x] = tuple(int(v) for v in c[:3]) + (255,)

    def image(self):
        return Image.fromarray(self.a, "RGBA")


LIGHT = {"front": 0.0, "back": -0.1, "right": 0.05, "left": -0.12, "top": 0.16, "bottom": -0.28}

# The additions of LawmanModel: (u, v, w, h, d) in model units
CAP, PEAK, BELT, HOLSTER, RADIO, BATON, BATON_HUNG, VEST = ((0, 32, 9, 2, 9), (0, 43, 8, 1, 3), (0, 47, 9, 2, 5), (36, 32, 2, 4, 3), (46, 32, 2, 3, 1),
                                                           (52, 32, 1, 11, 1), (56, 32, 1, 8, 1), (28, 48, 8, 10, 4))


def figure(skin, hair, eye, cloth, trousers, stubble=False, moustache=False):
    """The man and his uniform at the coarse grid: face, hair under the cap, shirt, trousers, boots."""
    s = Skin()
    face(s, skin, hair, eye, brow=tone(hair, -0.15), mouth=(156, 86, 78))
    if stubble:
        for x in range(1, 7):
            s.px(HEAD, "front", x, 7, tone(skin, -0.2))
    if moustache:
        s.on(HEAD, "front", 2, 6, 5, 6, hair, -0.1)
    # cropped hair below the cap's band
    s.on(HEAD, "top", 0, 0, 7, 7, hair, 0.0, "cloth")
    s.on(HEAD, "back", 0, 0, 7, 4, hair, 0.0, "cloth")
    s.on(HEAD, "back", 0, 5, 7, 5, hair, -0.2)
    for side in ("left", "right"):
        s.on(HEAD, side, 0, 0, 7, 2, hair, 0.0, "cloth")
        s.on(HEAD, side, 3, 3, 7, 4, hair, -0.06, "cloth")
    s.box(*BODY, cloth)
    s.box(*ARM, cloth)
    s.band(ARM, 10, 11, skin, 0.0, "skin")
    s.on(ARM, "bottom", 0, 0, 3, 3, skin, -0.1)
    s.box(*LEG, trousers)
    s.band(LEG, 9, 11, BLACK, 0.06)
    s.on(LEG, "bottom", 0, 0, 3, 3, (10, 10, 12), 0.0)
    return s


def uniform(f, cloth, trousers, metal, stripe, patch, plate="", tie=None):
    """What the finer grid adds to the shirt and trousers."""
    # collar: two points, a pin on each, the placket and its buttons down the front
    for x in range(5, 11):
        f.px(BODY, "front", x, 0, cloth, 0.14)
    for (x, y) in ((5, 1), (6, 1), (6, 2), (9, 1), (10, 1), (9, 2)):
        f.px(BODY, "front", x, y, cloth, 0.16)
    f.px(BODY, "front", 5, 1, metal); f.px(BODY, "front", 10, 1, metal)
    f.px(BODY, "front", 7, 0, cloth, -0.35); f.px(BODY, "front", 8, 0, cloth, -0.35)
    if tie:
        for y in range(1, 13):
            f.px(BODY, "front", 7, y, tie, 0.05 if y % 3 else -0.1); f.px(BODY, "front", 8, y, tie, -0.12)
        f.px(BODY, "front", 7, 13, tie, -0.1)
        f.px(BODY, "front", 7, 6, metal); f.px(BODY, "front", 8, 6, metal, -0.2)
    else:
        f.col(BODY, "front", 8, 1, 17, cloth, -0.22)
        for y in (3, 7, 11, 15):
            f.px(BODY, "front", 7, y, metal, -0.1)
    # breast pockets with flaps and a button, a pen in the left one
    for x0 in (2, 10):
        f.run(BODY, "front", x0, x0 + 3, 5, cloth, -0.26)
        f.run(BODY, "front", x0, x0 + 3, 6, cloth, 0.1)
        f.col(BODY, "front", x0, 6, 9, cloth, -0.16); f.col(BODY, "front", x0 + 3, 6, 9, cloth, -0.2)
        f.run(BODY, "front", x0, x0 + 3, 10, cloth, -0.24)
        f.px(BODY, "front", x0 + 1, 6, metal, -0.15)
    f.px(BODY, "front", 13, 4, (230, 230, 226)); f.px(BODY, "front", 13, 5, (40, 60, 150))
    # the badge over the heart: a shield of five rows, lit at its upper left
    for (x, y, d) in ((10, 2, 0.25), (11, 2, 0.1), (12, 2, -0.05), (10, 3, 0.15), (11, 3, 0.3), (12, 3, -0.1), (10, 4, 0.0), (11, 4, -0.05), (12, 4, -0.25), (11, 5, -0.2)):
        f.px(BODY, "front", x, y, metal, d)
    # the name plate on the other side
    if plate:
        f.run(BODY, "front", 2, 5, 3, metal, 0.1)
        f.run(BODY, "front", 2, 5, 4, metal, -0.2)
        for x in (3, 4):
            f.px(BODY, "front", x, 3, BLACK)
    # creases down the back, a yoke seam across the shoulders
    f.run(BODY, "back", 1, 14, 3, cloth, -0.2)
    for x in (5, 10):
        f.col(BODY, "back", x, 4, 17, cloth, -0.12)
    f.col(BODY, "back", 7, 4, 17, cloth, 0.08)
    # shoulder straps with a button, the patch on the upper arm, a cuff with its button
    for side in ("front", "back", "right", "left"):
        f.run(ARM, side, 0, 7, 0, cloth, 0.14)
        f.run(ARM, side, 0, 7, 17, cloth, -0.24)
        f.run(ARM, side, 0, 7, 18, cloth, 0.08)
    f.px(ARM, "top", 3, 3, metal); f.px(ARM, "top", 4, 4, metal, -0.2)
    for y in range(4, 10):
        for x in range(2, 6):
            edge = y in (4, 9) or x in (2, 5)
            f.px(ARM, "right", x, y, patch if not edge else metal, -0.15 if edge else (0.12 if (x + y) % 2 else -0.05))
    f.px(ARM, "right", 3, 6, metal); f.px(ARM, "right", 4, 6, metal); f.px(ARM, "right", 3, 7, metal, -0.15); f.px(ARM, "right", 4, 7, metal, -0.15)
    f.px(ARM, "right", 6, 18, metal, -0.1)
    # knuckles and nails
    for x in (1, 3, 5):
        f.shade(ARM, "front", x, 21, -0.14)
    # trousers: a crease front and back, the stripe down the outside, pocket openings, and laced boots
    f.col(LEG, "front", 3, 0, 17, trousers, 0.1); f.col(LEG, "front", 4, 0, 17, trousers, -0.14)
    f.col(LEG, "back", 4, 0, 17, trousers, -0.14)
    if stripe:
        f.col(LEG, "right", 3, 0, 17, stripe); f.col(LEG, "right", 4, 0, 17, stripe, -0.2)
    for y in range(1, 6):
        f.px(LEG, "right", 6 - y // 2, y, trousers, -0.3)
    for y in (18, 20, 22):
        f.run(LEG, "front", 2, 5, y, (70, 70, 78))
        f.px(LEG, "front", 3, y + 1, (10, 10, 12)); f.px(LEG, "front", 4, y + 1, (10, 10, 12))
    f.run(LEG, "front", 0, 7, 23, (8, 8, 10)); f.run(LEG, "back", 0, 7, 23, (8, 8, 10))
    f.run(LEG, "right", 0, 7, 23, (8, 8, 10)); f.run(LEG, "left", 0, 7, 23, (8, 8, 10))
    for side in ("front", "right", "left", "back"):
        f.run(LEG, side, 0, 7, 17, (44, 44, 50))


def face_detail(f, skin, hair, eye, moustache=False):
    """Eyes with an iris and a catch-light, lids, nostrils, ears, a lip line: what a face of sixteen pixels can have."""
    for x0 in (2, 10):
        f.run(HEAD, "front", x0, x0 + 3, 7, tone(skin, -0.3))
        f.px(HEAD, "front", x0, 8, (238, 240, 244)); f.px(HEAD, "front", x0 + 3, 8, (224, 226, 232))
        f.px(HEAD, "front", x0 + 1, 8, eye); f.px(HEAD, "front", x0 + 2, 8, tone(eye, -0.35))
        f.px(HEAD, "front", x0, 9, (226, 228, 234)); f.px(HEAD, "front", x0 + 3, 9, (214, 216, 224))
        f.px(HEAD, "front", x0 + 1, 9, tone(eye, -0.2)); f.px(HEAD, "front", x0 + 2, 9, tone(eye, -0.5))
        f.px(HEAD, "front", x0 + 1, 8, (250, 252, 255) if x0 == 2 else eye)
        f.run(HEAD, "front", x0, x0 + 3, 10, tone(skin, -0.1))
    f.px(HEAD, "front", 6, 11, tone(skin, -0.32)); f.px(HEAD, "front", 9, 11, tone(skin, -0.32))
    f.px(HEAD, "front", 7, 10, tone(skin, 0.12))
    if not moustache:
        f.run(HEAD, "front", 6, 9, 13, (128, 66, 62))
    for side, x in (("right", 7), ("left", 8)):
        for y in (8, 9, 10):
            f.px(HEAD, side, x, y, skin, 0.08 if y == 8 else -0.1)
        f.px(HEAD, side, x + (1 if side == "right" else -1), 9, skin, -0.28)
    # the cap's band presses a line into the hair
    for side in ("front", "back", "left", "right"):
        f.run(HEAD, side, 0, 15, 3, tone(hair, -0.3) if side != "front" else tone(skin, -0.16))


def cap(f, cloth, band, metal, peak=BLACK, checker=None):
    def paint(side, x, y, w, h):
        if side == "bottom":
            return tone(cloth, -0.4)
        if side == "top":
            d = 0.16 - 0.1 * (abs(x - w / 2) + abs(y - h / 2)) / w
            ring = min(x, y, w - 1 - x, h - 1 - y)
            return tone(cloth, d - (0.12 if ring == 0 else 0) + (0.06 if (x + y) % 2 else 0))
        if y >= h - 2:
            if checker and (x // 2 + y) % 2 == 0:
                return checker
            return tone(band, LIGHT[side] + (0.12 if y == h - 2 else -0.1))
        return tone(cloth, LIGHT[side] + 0.08 - 0.05 * y + (0.04 if (x + y) % 2 else -0.02))
    f.part(CAP, paint)
    # the cap badge
    fx, fy, fw, fh = rects(*CAP)["front"]
    for (x, y, d) in ((8, 0, 0.2), (9, 0, 0.0), (7, 1, 0.25), (8, 1, 0.35), (9, 1, 0.05), (10, 1, -0.15), (8, 2, 0.0), (9, 2, -0.2)):
        f.a[fy + y, fx + x] = tuple(tone(metal, d)[:3]) + (255,)

    def brim(side, x, y, w, h):
        if side == "top":
            return tone(peak, 0.3 - 0.25 * y / h + (0.25 if y == 1 else 0))
        if side == "bottom":
            return tone(peak, -0.3)
        return tone(peak, LIGHT[side] + 0.1)
    f.part(PEAK, brim)


def belt(f, metal):
    leather = (30, 28, 30)

    def paint(side, x, y, w, h):
        if side in ("top", "bottom"):
            return tone(leather, 0.1 if side == "top" else -0.3)
        c = tone(leather, LIGHT[side] + (0.14 if y == 0 else -0.14 if y == h - 1 else 0.0))
        if side == "front":
            if 7 <= x <= 10 and 0 <= y <= 3:
                return tone(metal, 0.25 if (x, y) in ((7, 0), (8, 0), (7, 1)) else -0.2 if x == 10 or y == 3 else 0.0)
            if x in (2, 3, 14, 15):
                # magazine pouches, a snap on each
                return tone((44, 42, 46), 0.15 if y == 0 else -0.05) if not (y == 1 and x in (2, 14)) else metal
            if x == 12:
                return tone((60, 58, 64), -0.1)
        if side == "back" and 6 <= x <= 11:
            # the cuff case
            return tone((44, 42, 46), 0.18 if y == 0 else -0.08) if not (y == 2 and x in (8, 9)) else tone(metal, -0.1)
        if side in ("left", "right") and x % 4 == 1:
            return tone(leather, 0.2)
        return c
    f.part(BELT, paint)


def holster(f, metal):
    def paint(side, x, y, w, h):
        leather = (26, 24, 26)
        if side == "top":
            # the butt of the sidearm: chequered walnut with a steel strap
            return tone((96, 60, 38), 0.1 if (x + y) % 2 else -0.15) if 1 <= x < w - 1 else tone(metal, -0.2)
        c = tone(leather, LIGHT[side] + 0.1 - 0.03 * y)
        if side == "right":
            if y == 1:
                return tone(leather, 0.3)
            if (x, y) == (3, 2):
                return metal
            if x in (0, w - 1) and y > 1:
                return tone((120, 110, 96), -0.2) if y % 2 else c
        return c
    f.part(HOLSTER, paint)


def radio(f):
    def paint(side, x, y, w, h):
        body = (34, 36, 40)
        if side == "front":
            if y < 2:
                return tone(body, 0.2)
            if (x + y) % 2 == 0 and 2 <= y <= 3:
                return (14, 14, 16)
            if (x, y) == (3, 4):
                return (230, 60, 50)
            if (x, y) == (0, 5):
                return (90, 220, 120)
        return tone(body, LIGHT[side])
    f.part(RADIO, paint)


def baton(f, box):
    def paint(side, x, y, w, h):
        if side in ("top", "bottom"):
            return (60, 62, 68) if side == "top" else (16, 16, 18)
        if y >= h - 7:
            # the grip, ribbed
            return tone((20, 20, 22), 0.2 if y % 2 else -0.05)
        if y == h - 8:
            return (120, 124, 132)
        return tone((34, 34, 38), 0.25 if x == 0 else -0.1)
    f.part(box, paint)


def vest(f, metal, word="BANK"):
    cloth = (26, 27, 31)

    def paint(side, x, y, w, h):
        if side in ("top", "bottom"):
            return tone(cloth, 0.1 if side == "top" else -0.3)
        edge = min(x, w - 1 - x) == 0 or y in (0, h - 1)
        d = LIGHT[side] + (0.04 if (x + y) % 2 else -0.02) - 0.004 * y
        if side in ("front", "back"):
            # the armholes cut in at the top
            if y < 5 and (x < 2 or x >= w - 2):
                return None
            if y == 5 and (x < 2 or x >= w - 2):
                return tone(cloth, 0.22)
            if x in (7, 8) and y < 2 and side == "front":
                return None
            if (y in (12, 16) or y == 8 and side == "front") and 2 <= x < w - 2:
                return tone((44, 45, 50), 0.14 if x % 4 else -0.2)
        else:
            if y < 6:
                return None
            if y in (9, 14):
                return tone((52, 53, 58), 0.1)
        return tone(cloth, d + (0.16 if edge else 0))
    f.part(VEST, paint)
    fx, fy, fw, fh = rects(*VEST)["back"]
    sub = f.a[fy:fy + fh, fx:fx + fw]
    lt.text(sub, (fw - lt.width(word)) // 2, 6, word, (214, 216, 222))
    fx, fy, fw, fh = rects(*VEST)["front"]
    for (x, y, d) in ((10, 2, 0.25), (11, 2, 0.05), (12, 2, -0.1), (10, 3, 0.1), (11, 3, 0.3), (12, 3, -0.15), (11, 4, -0.2)):
        f.a[fy + y, fx + x] = tuple(tone(metal, d)[:3]) + (255,)
    for x in range(2, 6):
        f.a[fy + 3, fx + x] = tuple(tone((214, 216, 222), 0.0 if x % 2 else -0.2)[:3]) + (255,)


def officer(skin, hair, eye, seed, moustache=False):
    navy, dark = (34, 46, 84), (24, 30, 54)
    s = figure(skin, hair, eye, navy, dark, moustache=moustache)
    f = Fine(s)
    face_detail(f, skin, hair, eye, moustache)
    uniform(f, navy, dark, SILVER, (150, 156, 170), (24, 60, 130), plate="x", tie=(16, 18, 30))
    f.grain(seed)
    cap(f, navy, (16, 18, 30), SILVER)
    belt(f, SILVER)
    holster(f, SILVER)
    radio(f)
    baton(f, BATON)
    baton(f, BATON_HUNG)
    vest(f, SILVER, "COP")
    return f.image()


def guard(skin, hair, eye, seed, stubble=False):
    grey, charcoal = (104, 108, 116), (40, 42, 48)
    s = figure(skin, hair, eye, grey, charcoal, stubble=stubble)
    f = Fine(s)
    face_detail(f, skin, hair, eye)
    uniform(f, grey, charcoal, GOLD, None, (120, 36, 36), plate="x")
    f.grain(seed)
    cap(f, charcoal, (20, 20, 24), GOLD)
    belt(f, GOLD)
    holster(f, GOLD)
    radio(f)
    baton(f, BATON)
    baton(f, BATON_HUNG)
    vest(f, GOLD, "BANK")
    return f.image()


def main():
    out = os.path.join(ASSETS, "textures", "entity", "npc")
    os.makedirs(out, exist_ok=True)
    guard((214, 168, 132), (70, 48, 32), (70, 96, 60), 401, stubble=True).save(os.path.join(out, "bank_guard.png"))
    guard((132, 90, 64), (24, 20, 20), (54, 36, 24), 402).save(os.path.join(out, "bank_guard_2.png"))
    officer((222, 178, 144), (150, 110, 60), (60, 90, 140), 403).save(os.path.join(out, "police_officer.png"))
    officer((176, 124, 90), (30, 26, 26), (60, 40, 26), 404, moustache=True).save(os.path.join(out, "police_officer_2.png"))
    for egg in ("bank_guard_spawn_egg", "police_officer_spawn_egg"):
        write_json(os.path.join(ASSETS, "models", "item", egg + ".json"), {"parent": "minecraft:item/template_spawn_egg"})
    print("law written")


if __name__ == "__main__":
    main()
