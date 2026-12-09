#!/usr/bin/env python3
"""The guns of Firearm.java and the fittings of the gun shop (GunShop.java).

The six guns themselves are drawn in looks_guns.py: this writes their sheets and a model for each state they are shown in (at
rest; with the action back and the flash at the muzzle; and for some a third: the pistol's slide held open on an empty magazine,
the rifle's bolt drawn, the sawn-off broken open).

The shop's fittings are blocks drawn in the cell 0..16 facing south with the wall behind them at z = 0, like the bank's: the sign,
a rack of long guns, a glass case of pistols on a counter, shelves of ammunition and a paper target on a stand.

Also the rounds' icons, the recipes, and the words. Needs Pillow and numpy; run from the repository root:  python3 tools/gen_guns.py
"""
import json
import math
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import numpy as np
from PIL import Image

import gen_revolver
import gen_shotgun
import looks_core as lc
import looks_guns
import looks_text as lt
from looks_armor import Fine
from looks_core import dot, line, noise, put, vnoise

CREDIT = "tools/gen_guns.py"
ASSETS = lc.ASSETS
DATA = "src/main/resources/data/golfgti"
SIZE = 256
SHRINK = gen_shotgun.SHRINK
BORE = 9.85
TURNS = {"north": 180, "east": 270, "south": 0, "west": 90}

BLUED = (64, 70, 86)
PARK = (78, 80, 84)
BLACK = (46, 46, 52)
WALNUT = (112, 70, 40)
BIRCH = (150, 96, 50)
OLIVE = (74, 82, 54)


# ---------------------------------------------------------------- materials

def checker(a, base=BLACK, seed=401):
    """Checkering cut into a grip: small diamonds, lit from above."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            d = 9 if (x + y) % 4 == 0 else -7 if (x - y) % 4 == 0 else 0
            put(a, x, y, base, d + (noise(x, y, seed) - 0.5) * 6 + (10 if y == 0 else 0) - (12 if y >= h - 1 else 0))


def displays(elements):
    """As the pump gun is held; in the inventory, on the ground and in a frame it is turned and sized to its own length."""
    solid = [el for el in elements if el.get("shade", True)]
    length = max(el["to"][2] for el in solid) - min(el["from"][2] for el in solid)
    return dict(gen_shotgun.DISPLAY,
                gui=gen_revolver.centred(solid, (90, -45, 90), round(min(1.3, 21.0 / length), 3)),
                ground=gen_revolver.centred(solid, (0, 0, 90), round(min(0.8, 20.7 / length), 3)),
                fixed=gen_revolver.centred(solid, (0, 90, 0), round(min(1.6, 28.6 / length), 3)))


def write_guns():
    """Every gun of looks_guns.py: its sheet, and a model for each state it is shown in."""
    models = os.path.join(ASSETS, "models", "item")
    for name, (build, variants, shown) in looks_guns.GUNS.items():
        atlas = looks_guns.Atlas()
        # what is painted for one state is painted for all of them, so the first of them, the gun at rest, decides
        built = {suffix: build(atlas, **args) for suffix, args in variants.items()}
        atlas.pack()
        Image.fromarray(atlas.img, "RGBA").save(os.path.join(ASSETS, "textures", "item", name + ".png"))
        elements = {suffix: g.finish() for suffix, g in built.items()}
        display = displays(elements[""])
        ref = "golfgti:item/" + name
        for suffix in variants:
            model = {"credit": CREDIT, "texture_size": [atlas.size, atlas.size], "textures": {"0": ref, "particle": ref}, "elements": elements[suffix], "display": display}
            if not suffix:
                model["overrides"] = [{"predicate": {"golfgti:" + pred: 1}, "model": ref + sfx} for pred, sfx in shown]
            lc.write_json(os.path.join(models, name + suffix + ".json"), model)


# ---------------------------------------------------------------- the rounds

def cartridge(case_from, bullet_from, neck, tip, case=None):
    """A cartridge standing on its head, sixteen pixels square: brass up to case_from, a shoulder, the bullet above it."""
    img = np.zeros((16, 16, 4), dtype=np.uint8)
    brass = case or ((236, 202, 110), (204, 164, 72), (150, 114, 42))
    for y in range(bullet_from, 14):
        if y >= case_from:
            wide = 6 if y == 13 else 4
            tone = brass
        elif y >= case_from - 1 and neck:
            wide, tone = 2, brass
        else:
            wide = 4 if not neck else 2
            if y == bullet_from:
                wide = 2
            tone = tip
        x0 = 8 - wide // 2
        for x in range(x0, x0 + wide):
            k = (x - x0) / max(1, wide - 1)
            rgb = tone[0 if k < 0.3 else 1 if k < 0.75 else 2]
            if y == 12:
                rgb = tuple(int(c * 0.8) for c in rgb)
            img[y, x] = (*rgb, 255)
    return img


COPPER = ((224, 140, 96), (184, 104, 66), (128, 68, 42))
STEEL_CASE = ((132, 140, 120), (100, 108, 90), (66, 72, 60))
ROUNDS = {
    "round_9mm": lambda: cartridge(8, 5, False, COPPER),
    "round_556": lambda: cartridge(7, 2, True, COPPER),
    "round_762": lambda: cartridge(7, 3, True, COPPER, STEEL_CASE),
    "round_308": lambda: cartridge(6, 1, True, ((236, 190, 150), (196, 126, 84), (132, 76, 46))),
}


def write_rounds():
    for name, build in ROUNDS.items():
        Image.fromarray(build(), "RGBA").save(os.path.join(ASSETS, "textures", "item", name + ".png"))
        lc.write_json(os.path.join(ASSETS, "models", "item", name + ".json"), {"parent": "minecraft:item/generated", "textures": {"layer0": "golfgti:item/" + name}})


# ---------------------------------------------------------------- the shop's fittings

CAPS = {"G": ("01111", "10000", "10011", "10001", "01111"), "U": ("10001", "10001", "10001", "10001", "01110"),
        "N": ("10001", "11001", "10101", "10011", "10001"), "S": ("01111", "10000", "01110", "00001", "11110")}
AMBER = (240, 176, 44)


def sign_board(a, words="GUNS", seed=480):
    """The sign: black enamel, a red band along the foot of it, tall amber letters, a cartridge lying at either end."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            edge = x < 2 or y < 2 or x >= w - 2 or y >= h - 2
            base = (168, 30, 28) if y >= h - 8 and not edge else (18, 18, 20)
            put(a, x, y, (70, 72, 78) if edge else base, (noise(x, y, seed) - 0.5) * 8 + (vnoise(x, y, seed + 1, 12) - 0.5) * 8)
    scale, gap = 5, 6
    wide = len(words) * 5 * scale + (len(words) - 1) * gap
    x0, y0 = (w - wide) // 2, (h - 8 - 5 * scale) // 2 + 1
    for shadow in (True, False):
        for i, ch in enumerate(words):
            for gy, row in enumerate(CAPS[ch]):
                for gx, bit in enumerate(row):
                    if bit != "1":
                        continue
                    for sy in range(scale):
                        for sx in range(scale):
                            x, y = x0 + i * (5 * scale + gap) + gx * scale + sx, y0 + gy * scale + sy
                            if shadow:
                                put(a, x + 2, y + 2, (4, 4, 6))
                            else:
                                put(a, x, y, AMBER, 22 - 8 * (gy * scale + sy) / 5 + (noise(x, y, seed + 3) - 0.5) * 12)
    lt.text(a, (w - lt.width("ARMS AND AMMUNITION")) // 2, h - 7, "ARMS AND AMMUNITION", (240, 236, 220))
    for cx, way in ((12, 1), (w - 13, -1)):
        for k in range(-7, 8):
            c = (204, 164, 72) if k * way < 2 else (184, 104, 66)
            for dy in (-2, -1, 0, 1):
                if abs(k) == 7 and dy in (-2, 1) and k * way > 0:
                    continue
                put(a, cx + k, y0 + 12 + dy, c, 18 if dy == -2 else -16 if dy == 1 else 0)


def gun_shop_sign():
    """Three blocks wide, hung by its middle block as the bank's is: the board spans x -12..28."""
    sh = lc.Sheet(SIZE)
    sh.add("board", 160, 40, sign_board)
    sh.add("iron", 64, 32, lc.iron, (40, 42, 48), 481)
    sh.add("frame", 64, 16, lc.steel, (92, 96, 104), 482)
    sh.add("glow", 16, 16, lc.flat, (255, 214, 130), 0, 483)
    m = Fine(sh)
    m.box((-12.0, 3.0, 1.4), (28.0, 13.0, 2.6), "iron", {"south": "=board", "north": "iron"})
    m.box((-12.6, 2.4, 1.2), (28.6, 3.0, 2.8), "frame")
    m.box((-12.6, 13.0, 1.2), (28.6, 13.6, 2.8), "frame")
    m.box((-12.6, 3.0, 1.2), (-12.0, 13.0, 2.8), "frame")
    m.box((28.0, 3.0, 1.2), (28.6, 13.0, 2.8), "frame")
    # brackets back to the wall, and a strip light in a trough over the board
    for x in (-8.0, 8.0, 24.0):
        m.box((x - 0.4, 6.0, 0.0), (x + 0.4, 6.8, 1.4), "iron")
        m.box((x - 0.4, 10.0, 0.0), (x + 0.4, 10.8, 1.4), "iron")
        m.box((x - 0.3, 13.6, 1.6), (x + 0.3, 15.2, 2.2), "iron")
    m.box((-11.0, 14.6, 2.2), (27.0, 15.4, 4.6), "iron", {"down": "=glow"})
    return sh, m


def pegboard(a, seed=484):
    """Board with a hole every half inch."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            put(a, x, y, (150, 118, 80), (vnoise(x, y, seed, 8) - 0.5) * 12 + (noise(x, y, seed + 1) - 0.5) * 6 - (40 if x % 8 == 4 and y % 8 == 4 else 0))


def long_gun(m, y, kind):
    """A long gun lying across the rack at height y, muzzle to the left as the customer sees it, two units off the board."""
    z0, z1 = 1.6, 2.5
    if kind == "rifle":
        m.box((1.0, y + 0.9, z0 + 0.25), (7.5, y + 1.3, z1 - 0.25), "blued")
        m.box((5.0, y + 0.3, z0), (9.5, y + 0.9, z1), "wood")
        m.box((7.0, y + 0.8, z0 + 0.1), (10.5, y + 1.4, z1 - 0.1), "blued")
        m.box((6.2, y + 1.6, z0 + 0.15), (10.2, y + 2.1, z1 - 0.15), "black")
        m.box((7.2, y + 1.4, z0 + 0.3), (7.6, y + 1.6, z1 - 0.3), "black")
        m.box((9.2, y + 1.4, z0 + 0.3), (9.6, y + 1.6, z1 - 0.3), "black")
        m.box((10.5, y + 0.1, z0), (12.4, y + 1.3, z1), "wood")
        m.box((12.4, y - 0.5, z0), (15.0, y + 1.2, z1), "wood")
    elif kind == "assault":
        m.box((1.0, y + 0.95, z0 + 0.25), (5.0, y + 1.3, z1 - 0.25), "blued")
        m.box((1.8, y + 1.3, z0 + 0.3), (2.1, y + 1.9, z1 - 0.3), "blued")
        m.box((4.0, y + 0.5, z0), (7.2, y + 1.6, z1), "birch")
        m.box((7.2, y + 0.5, z0 + 0.05), (11.6, y + 1.6, z1 - 0.05), "park")
        m.box((8.0, y - 0.5, z0 + 0.15), (9.0, y + 0.5, z1 - 0.15), "park")
        m.box((7.5, y - 1.5, z0 + 0.15), (8.5, y - 0.5, z1 - 0.15), "park")
        m.box((10.6, y - 0.9, z0 + 0.1), (11.4, y + 0.5, z1 - 0.1), "birch")
        m.box((11.6, y + 0.3, z0), (13.4, y + 1.5, z1), "birch")
        m.box((13.4, y - 0.2, z0), (15.0, y + 1.4, z1), "birch")
    elif kind == "carbine":
        m.box((1.6, y + 0.95, z0 + 0.25), (4.4, y + 1.3, z1 - 0.25), "blued")
        m.box((4.0, y + 0.55, z0), (7.6, y + 1.65, z1), "black")
        m.box((7.6, y + 0.5, z0 + 0.05), (11.2, y + 1.7, z1 - 0.05), "park")
        m.box((4.2, y + 1.65, z0 + 0.25), (10.4, y + 1.85, z1 - 0.25), "black")
        m.box((8.2, y - 1.1, z0 + 0.15), (9.1, y + 0.5, z1 - 0.15), "park")
        m.box((10.4, y - 0.9, z0 + 0.1), (11.1, y + 0.5, z1 - 0.1), "black")
        m.box((11.2, y + 0.9, z0 + 0.25), (13.0, y + 1.4, z1 - 0.25), "blued")
        m.box((12.4, y - 0.1, z0), (14.6, y + 1.6, z1), "black")
    else:
        m.box((1.0, y + 1.0, z0 + 0.2), (8.5, y + 1.45, z1 - 0.2), "blued")
        m.box((2.0, y + 0.45, z0 + 0.2), (8.5, y + 0.9, z1 - 0.2), "blued")
        m.box((4.2, y + 0.2, z0), (7.4, y + 1.0, z1), "wood")
        m.box((8.5, y + 0.3, z0 + 0.05), (11.2, y + 1.55, z1 - 0.05), "blued")
        m.box((11.2, y + 0.2, z0), (13.0, y + 1.4, z1), "wood")
        m.box((13.0, y - 0.5, z0), (15.0, y + 1.3, z1), "wood")
    # the pegs it lies on
    for x in (3.0, 12.6):
        m.box((x - 0.2, y - 0.1 if kind != "rifle" or x < 8 else y - 0.7, 0.8), (x + 0.2, y + 0.15 if kind != "rifle" or x < 8 else y - 0.45, 3.0), "peg")


def rack_sheet():
    sh = lc.Sheet(SIZE)
    sh.add("board", 128, 128, pegboard)
    sh.add("frame", 128, 8, lc.wood, (86, 56, 34), 485, False)
    sh.add("blued", 64, 16, lc.steel, BLUED, 486)
    sh.add("park", 48, 16, lc.steel, PARK, 487)
    sh.add("black", 48, 16, lc.plastic, BLACK, 488)
    sh.add("wood", 48, 16, lc.wood, WALNUT, 489, False)
    sh.add("birch", 48, 16, lc.wood, BIRCH, 490, False)
    sh.add("peg", 8, 8, lc.steel, (170, 174, 182), 491)
    return sh


def gun_rack():
    """A pegboard on the wall with four long guns across it: a scoped rifle, an assault rifle, a carbine and a pump gun."""
    sh = rack_sheet()
    m = Fine(sh)
    m.box((0.0, 0.0, 0.0), (16.0, 16.0, 0.8), "board", {"south": "=board"})
    m.box((0.0, 0.0, 0.8), (16.0, 0.6, 1.2), "frame")
    m.box((0.0, 15.4, 0.8), (16.0, 16.0, 1.2), "frame")
    for y, kind in ((12.4, "rifle"), (8.9, "assault"), (5.2, "carbine"), (1.4, "pump")):
        long_gun(m, y, kind)
    return sh, m


def glass(a, seed=492):
    """A pane seen as a few streaks of light and nothing else."""
    h, w = a.shape[:2]
    for k in range(-h, w, 9):
        for t in range(h):
            x = k + t
            if 0 <= x < w and (k // 9) % 3 == 0 and noise(x, t, seed) > 0.25:
                put(a, x, h - 1 - t, (226, 238, 246))


def felt(a, seed=493):
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            put(a, x, y, (112, 22, 30), (noise(x, y, seed) - 0.5) * 16 + (vnoise(x, y, seed + 1, 7) - 0.5) * 10)


def small_pistol(m, x, z, turn=False):
    """A pistol lying on its side on the felt, muzzle to the left."""
    y = 10.3
    m.box((x, y, z + 0.9), (x + 3.4, y + 0.5, z + 1.8), "blued")
    m.box((x + 0.2, y, z + 0.3), (x + 3.3, y + 0.45, z + 0.9), "black")
    m.box((x + 2.3, y, z - 1.2), (x + 3.3, y + 0.5, z + 0.3), "grip", rot=("y", 22.5 if turn else 0, (x + 2.8, y, z)))


def small_revolver(m, x, z):
    y = 10.3
    m.box((x, y, z + 1.0), (x + 2.2, y + 0.4, z + 1.5), "steel")
    m.box((x + 2.0, y, z + 0.5), (x + 3.2, y + 0.75, z + 1.7), "steel")
    m.box((x + 3.2, y, z + 0.9), (x + 3.9, y + 0.45, z + 1.7), "steel")
    m.box((x + 3.2, y, z - 0.9), (x + 4.1, y + 0.5, z + 0.9), "wood")


def gun_display_case():
    """A counter of panelled wood with a glass case on it: two pistols and a revolver on red felt, a price card by each."""
    sh = lc.Sheet(SIZE)
    sh.add("panel", 128, 80, lc.wood, (92, 60, 36), 494, True, 32)
    sh.add("top", 128, 96, lc.wood, (70, 44, 28), 495, False)
    sh.add("felt", 112, 80, felt)
    sh.add("glass", 128, 96, glass)
    sh.add("glass_s", 96, 40, glass, 496)
    sh.add("frame", 128, 8, lc.brass, 497)
    sh.add("blued", 32, 16, lc.steel, BLUED, 498)
    sh.add("black", 32, 16, lc.plastic, BLACK, 499)
    sh.add("grip", 16, 16, checker, BLACK, 500)
    sh.add("steel", 32, 16, lc.steel, (176, 180, 188), 501)
    sh.add("wood", 16, 16, lc.wood, WALNUT, 502, False)
    sh.add("card", 16, 8, lc.paper, (238, 232, 208), 503)
    m = Fine(sh)
    m.box((0.0, 0.0, 2.0), (16.0, 9.4, 14.0), "panel", {"up": "top"})
    m.box((0.0, 0.0, 14.0), (16.0, 1.0, 14.4), "top")
    m.box((0.0, 9.4, 1.6), (16.0, 10.0, 14.4), "top")
    m.box((1.0, 10.0, 3.0), (15.0, 10.3, 13.0), "felt", {"up": "=felt"})
    # the case: brass corners and rails, glass on four sides and over the top
    for x in (0.2, 15.4):
        for z in (2.2, 13.4):
            m.box((x, 10.0, z), (x + 0.4, 14.6, z + 0.4), "frame")
    for z in (2.2, 13.4):
        m.box((0.2, 14.6, z), (15.8, 15.0, z + 0.4), "frame")
    for x in (0.2, 15.4):
        m.box((x, 14.6, 2.6), (x + 0.4, 15.0, 13.4), "frame")
    m.box((0.6, 14.8, 2.6), (15.4, 14.8, 13.4), "glass", {"up": "=glass", "down": "=glass"}, skip=("north", "south", "east", "west"))
    for z in (2.4, 13.6):
        m.box((0.6, 10.0, z), (15.4, 14.6, z), "glass_s", {"north": "=glass_s", "south": "=glass_s"}, skip=("east", "west", "up", "down"))
    for x in (0.4, 15.6):
        m.box((x, 10.0, 2.6), (x, 14.6, 13.4), "glass_s", {"east": "=glass_s", "west": "=glass_s"}, skip=("north", "south", "up", "down"))
    small_pistol(m, 2.0, 9.0)
    small_pistol(m, 2.4, 5.0)
    small_revolver(m, 9.4, 8.6)
    small_pistol(m, 10.0, 4.6)
    for x, z in ((2.6, 11.6), (10.2, 11.6), (3.0, 3.4), (10.6, 3.4)):
        m.box((x, 10.3, z), (x + 1.6, 10.34, z + 0.9), "card", {"up": "=card"}, skip=("down",))
    return sh, m


def carton(colour, band, words):
    def paint(a, seed=510):
        h, w = a.shape[:2]
        for y in range(h):
            for x in range(w):
                c = band if h * 0.3 <= y < h * 0.62 else colour
                put(a, x, y, c, (noise(x, y, seed + colour[0]) - 0.5) * 10 + (12 if y == 0 or x == 0 else 0) - (16 if y >= h - 1 or x >= w - 1 else 0))
        lt.text(a, max(1, (w - lt.width(words)) // 2), int(h * 0.3) + max(0, (int(h * 0.32) - 5) // 2), words, (250, 246, 232))
    return paint


def ammo_shelf():
    """Steel shelving against the wall: three shelves of cartridge cartons, red for the 12-bore, yellow, green and blue for the rest, and a tin on the bottom one."""
    sh = lc.Sheet(SIZE)
    sh.add("upright", 16, 128, lc.steel, (86, 90, 98), 511, True)
    sh.add("shelf", 96, 48, lc.steel, (104, 108, 116), 512)
    sh.add("back", 96, 96, lc.steel, (60, 62, 68), 513, True)
    for name, colour, band, words in (("red", (176, 34, 30), (30, 30, 34), "12"), ("yellow", (226, 180, 40), (40, 36, 30), "9MM"), ("green", (50, 104, 58), (24, 44, 28), "556"),
                                      ("blue", (40, 70, 140), (20, 30, 60), "308"), ("tan", (176, 140, 96), (90, 60, 36), "762"), ("white", (224, 222, 214), (150, 30, 30), "357")):
        sh.add(name, 32, 24, carton(colour, band, words))
    sh.add("tin", 48, 32, lc.steel, (70, 86, 62), 514)
    m = Fine(sh)
    m.box((0.0, 0.0, 0.0), (16.0, 16.0, 0.4), "back")
    for x in (0.0, 15.4):
        m.box((x, 0.0, 0.4), (x + 0.6, 16.0, 8.0), "upright")
    for y in (0.6, 5.6, 10.6, 15.4):
        m.box((0.6, y, 0.4), (15.4, y + 0.5, 8.0), "shelf")
    rows = ((11.1, ("red", "red", "yellow", "yellow", "white")), (6.1, ("green", "green", "tan", "blue", "blue")), (1.1, ("tan", "red", None, None, "yellow")))
    for y, row in rows:
        for i, name in enumerate(row):
            if name is None:
                continue
            x = 1.0 + i * 2.85
            m.box((x, y, 3.0), (x + 2.6, y + 2.0, 7.4), name, {"south": "=" + name})
            if i % 2 == 0:
                m.box((x + 0.15, y + 2.0, 3.4), (x + 2.75, y + 3.9, 7.6), name, {"south": "=" + name})
    m.box((6.8, 1.1, 2.4), (12.2, 4.2, 7.4), "tin")
    m.box((8.6, 4.2, 4.4), (10.4, 4.6, 5.4), "shelf")
    return sh, m


def target_paper(a, seed=520):
    """A paper silhouette: head and shoulders in black on buff, scoring rings in white, a few holes about the middle."""
    h, w = a.shape[:2]
    cx = w / 2 - 0.5
    for y in range(h):
        for x in range(w):
            put(a, x, y, (224, 208, 168), (noise(x, y, seed) - 0.5) * 10 - (14 if x < 1 or y < 1 or x >= w - 1 or y >= h - 1 else 0))
            head = math.hypot(x - cx, (y - h * 0.2) * 1.0) < w * 0.16
            body = y > h * 0.3 and abs(x - cx) < w * (0.2 + 0.22 * min(1.0, (y - h * 0.3) / (h * 0.14)))
            if head or body:
                put(a, x, y, (22, 22, 24), (noise(x, y, seed + 1) - 0.5) * 8)
    for r in (w * 0.09, w * 0.2, w * 0.31):
        for k in range(360):
            x, y = cx + r * math.cos(math.radians(k)), h * 0.55 + r * math.sin(math.radians(k))
            if 0 <= int(x) < w and 0 <= int(y) < h:
                put(a, int(x), int(y), (240, 240, 236))
    for k in range(7):
        dot(a, cx + (noise(k, 1, seed + 5) - 0.5) * w * 0.36, h * 0.55 + (noise(k, 2, seed + 6) - 0.5) * w * 0.4, 1.3, (120, 96, 60))


def range_target():
    """A paper target clipped to a board on a steel stand, facing the firing line."""
    sh = lc.Sheet(SIZE)
    sh.add("paper", 96, 104, target_paper)
    sh.add("board", 96, 104, lc.wood, (150, 120, 84), 521, True, 24)
    sh.add("steel", 64, 16, lc.steel, (70, 72, 80), 522)
    sh.add("clip", 8, 8, lc.steel, (190, 194, 202), 523)
    m = Fine(sh)
    m.box((2.0, 3.0, 7.7), (14.0, 16.0, 8.2), "board", {"south": "=paper"})
    m.box((7.6, 0.4, 7.2), (8.4, 3.0, 7.9), "steel")
    m.box((3.0, 0.0, 7.0), (13.0, 0.4, 9.0), "steel")
    m.box((7.4, 0.0, 4.0), (8.6, 0.4, 12.0), "steel")
    for x in (4.0, 12.0):
        m.box((x - 0.4, 15.2, 8.2), (x + 0.4, 16.0, 8.5), "clip")
    return sh, m


FITTINGS = {"gun_shop_sign": gun_shop_sign, "gun_rack": gun_rack, "gun_display_case": gun_display_case, "ammo_shelf": ammo_shelf, "range_target": range_target}


def write_fittings():
    for name, build in FITTINGS.items():
        sh, m = build()
        lc.save_model(name, sh, m, "block", None, parent="minecraft:block/block", credit=CREDIT)
        lc.write_json(os.path.join(ASSETS, "blockstates", name + ".json"),
                      {"variants": {"facing=" + f: dict({"model": "golfgti:block/" + name}, **({"y": y} if y else {})) for f, y in TURNS.items()}})
        lc.write_json(os.path.join(ASSETS, "models", "item", name + ".json"), {"parent": "golfgti:block/" + name})
        lc.write_json(os.path.join(DATA, "loot_table", "blocks", name + ".json"),
                      {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "golfgti:" + name}],
                                                             "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    lc.write_json(os.path.join(ASSETS, "models", "item", "gunsmith_spawn_egg.json"), {"parent": "minecraft:item/template_spawn_egg"})


# ---------------------------------------------------------------- recipes and words

I, N, P, G, C = "minecraft:iron_ingot", "minecraft:iron_nugget", "#minecraft:planks", "minecraft:gunpowder", "minecraft:copper_ingot"
RECIPES = {
    "pistol": (["II ", " IN"], {"I": I, "N": N}, 1),
    "smg": (["III", "N I"], {"I": I, "N": N}, 1),
    "carbine": (["IIB", "N I"], {"I": I, "N": N, "B": "minecraft:iron_block"}, 1),
    "assault_rifle": (["IIB", "NPP"], {"I": I, "N": N, "B": "minecraft:iron_block", "P": P}, 1),
    "sniper_rifle": (["S  ", "IIB", " NP"], {"I": I, "N": N, "B": "minecraft:iron_block", "P": P, "S": "minecraft:spyglass"}, 1),
    "sawn_off_shotgun": (["IIP", "II "], {"I": I, "P": P}, 1),
    "round_9mm": (["C", "G", "N"], {"C": C, "G": G, "N": N}, 12),
    "round_556": (["C", "G", "G"], {"C": C, "G": G}, 12),
    "round_762": (["N", "G", "G"], {"N": N, "G": G}, 12),
    "round_308": (["C", "G", "I"], {"C": C, "G": G, "I": I}, 6),
}


def write_recipes():
    for name, (pattern, key, count) in RECIPES.items():
        lc.write_json(os.path.join(DATA, "recipe", name + ".json"),
                      {"type": "minecraft:crafting_shaped", "category": "equipment", "pattern": pattern,
                       "key": {k: ({"tag": v[1:]} if v.startswith("#") else {"item": v}) for k, v in key.items()}, "result": {"id": "golfgti:" + name, "count": count}})


NAMES = {
    "item.golfgti.pistol": ("Pistol", "Пистолет"),
    "item.golfgti.pistol.tooltip": ("9 mm, fifteen rounds: light, quick, in one hand", "9 мм, пятнадцать патронов: лёгкий, быстрый, в одной руке"),
    "item.golfgti.smg": ("Submachine Gun", "Пистолет-пулемёт"),
    "item.golfgti.smg.tooltip": ("9 mm, thirty rounds, ten a second", "9 мм, тридцать патронов, десять в секунду"),
    "item.golfgti.carbine": ("Carbine", "Карабин"),
    "item.golfgti.carbine.tooltip": ("5.56 mm, thirty rounds: flat and fast a long way out", "5,56 мм, тридцать патронов: настильно и быстро на большую дальность"),
    "item.golfgti.assault_rifle": ("Assault Rifle", "Автомат"),
    "item.golfgti.assault_rifle.tooltip": ("7.62 mm, thirty rounds: hits harder, climbs faster", "7,62 мм, тридцать патронов: бьёт сильнее, задирается быстрее"),
    "item.golfgti.sniper_rifle": ("Sniper Rifle", "Снайперская винтовка"),
    "item.golfgti.sniper_rifle.tooltip": (".308 bolt-action under a telescope: five rounds", "Болтовая .308 с оптическим прицелом: пять патронов"),
    "item.golfgti.sawn_off_shotgun": ("Sawn-off Shotgun", "Обрез"),
    "item.golfgti.sawn_off_shotgun.tooltip": ("Two barrels of buckshot, thrown wide: for across a room", "Два ствола картечи с широким разлётом: для стрельбы через комнату"),
    "item.golfgti.firearm.rounds": ("Loaded: %s of %s (%s)", "Заряжено: %s из %s (%s)"),
    "item.golfgti.firearm.tooltip.auto": ("Attack fires for as long as it is held; use brings it up to the eye", "Атака стреляет, пока удерживается; использование поднимает к глазу"),
    "item.golfgti.firearm.tooltip.semi": ("Attack fires it, once for each pull; use brings it up to the eye", "Атака: один выстрел на нажатие; использование поднимает к глазу"),
    "item.golfgti.firearm.tooltip.bolt": ("Attack fires it, and the bolt is worked; use brings the eye to the telescope", "Атака: выстрел и перезарядка затвором; использование — взгляд в прицел"),
    "item.golfgti.firearm.tooltip.magazine": ("The Load key changes the magazine, from the rounds you carry", "Клавиша заряжания меняет магазин из патронов в инвентаре"),
    "item.golfgti.firearm.tooltip.single": ("Hold the Load key to feed it, one round at a time", "Удерживайте клавишу заряжания: по одному патрону"),
    "item.golfgti.round_9mm": ("9 mm Round", "Патрон 9 мм"),
    "item.golfgti.round_9mm.tooltip": ("For the pistol and the submachine gun", "Для пистолета и пистолета-пулемёта"),
    "item.golfgti.round_556": ("5.56 mm Round", "Патрон 5,56 мм"),
    "item.golfgti.round_556.tooltip": ("For the carbine", "Для карабина"),
    "item.golfgti.round_762": ("7.62 mm Round", "Патрон 7,62 мм"),
    "item.golfgti.round_762.tooltip": ("For the assault rifle", "Для автомата"),
    "item.golfgti.round_308": (".308 Round", "Патрон .308"),
    "item.golfgti.round_308.tooltip": ("For the sniper rifle: it does what a slug does, from much further off", "Для снайперской винтовки: действует как пуля 12 калибра, но с куда большей дистанции"),
    "block.golfgti.gun_shop_sign": ("Gun Shop Sign", "Вывеска оружейного магазина"),
    "block.golfgti.gun_rack": ("Gun Rack", "Оружейная стойка"),
    "block.golfgti.gun_display_case": ("Pistol Display Case", "Витрина с пистолетами"),
    "block.golfgti.ammo_shelf": ("Ammunition Shelf", "Полка с патронами"),
    "block.golfgti.range_target": ("Range Target", "Мишень"),
    "entity.golfgti.gunsmith": ("Gunsmith", "Оружейник"),
    "item.golfgti.gunsmith_spawn_egg": ("Gunsmith Spawn Egg", "Яйцо призыва оружейника"),
    "subtitles.golfgti.pistol_fire": ("Pistol fires", "Выстрел из пистолета"),
    "subtitles.golfgti.smg_fire": ("Submachine gun fires", "Очередь из пистолета-пулемёта"),
    "subtitles.golfgti.rifle_fire": ("Carbine fires", "Выстрел из карабина"),
    "subtitles.golfgti.rifle_heavy_fire": ("Assault rifle fires", "Выстрел из автомата"),
    "subtitles.golfgti.sniper_fire": ("Rifle shot cracks", "Винтовочный выстрел"),
    "subtitles.golfgti.gun_mag": ("Magazine changed", "Смена магазина"),
    "subtitles.golfgti.rifle_bolt": ("Bolt worked", "Передёрнут затвор"),
    "key.golfgti.shotgun_load": ("Load or Reload (guns)", "Зарядить или перезарядить (оружие)"),
}
SOUNDS = {"pistol_fire": 96, "smg_fire": 96, "rifle_fire": 128, "rifle_heavy_fire": 128, "sniper_fire": 160, "gun_mag": 12, "rifle_bolt": 16}


def write_words():
    for i, locale in enumerate(("en_us", "ru_ru")):
        p = os.path.join(ASSETS, "lang", locale + ".json")
        with open(p, encoding="utf-8") as f:
            lang = json.load(f)
        for key, value in NAMES.items():
            lang[key] = value[i]
        with open(p, "w", encoding="utf-8") as f:
            json.dump(lang, f, ensure_ascii=False, indent=2)
            f.write("\n")
    p = os.path.join(ASSETS, "sounds.json")
    with open(p, encoding="utf-8") as f:
        text = f.read()
    known = json.loads(text)
    lines = ['  "%s": {"subtitle": "subtitles.golfgti.%s", "sounds": [{"name": "golfgti:%s", "attenuation_distance": %d}]},' % (n, n, n, far)
             for n, far in SOUNDS.items() if n not in known]
    if lines:
        head, rest = text.split("\n", 1)
        with open(p, "w", encoding="utf-8", newline="\n") as f:
            f.write(head + "\n" + "\n".join(lines) + "\n" + rest)


def main():
    write_guns()
    write_rounds()
    write_fittings()
    write_recipes()
    write_words()
    print("guns and gun shop written")


if __name__ == "__main__":
    main()
