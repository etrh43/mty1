"""The fittings of the village bank (gen_bank.py): a steel safe with a combination dial and a spoked handle, shut, open with its
emeralds on the shelves, open and emptied, and blown; a teller's counter under a brass grille; a wall of safe-deposit boxes; the
sign over the door; and a ring of lock picks.

The blocks are drawn in the cell 0..16 facing south like the furniture of looks_furn.py and turned by their blockstates. Their
sheets are 256 square at eight pixels to the unit (the builder of looks_armor.py), since a safe is looked at from a hand's breadth.
"""
import math

import looks_core as lc
import looks_text as lt
from looks_armor import Fine
from looks_core import blend, dot, line, noise, put, vnoise

SIZE = 256

ENAMEL = (24, 52, 44)
GOLD = (206, 168, 78)
FELT = (30, 44, 38)
SOOT = (15, 13, 12)
WALNUT = (74, 46, 30)


# ---------------------------------------------------------------- materials

def enamel(a, seed=301, base=ENAMEL):
    """Stove enamel on steel: deep, a sheen down it, chipped to the metal here and there."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            d = (vnoise(x, y, seed, 14) - 0.5) * 10 + (noise(x, y, seed + 1) - 0.5) * 4 + 9 * math.sin(math.pi * x / max(1, w - 1)) - 4
            put(a, x, y, base, d)
    for i in range(max(2, w * h // 900)):
        cx, cy = int(noise(i, 3, seed + 2) * w), int(noise(i, 4, seed + 2) * h)
        put(a, cx, cy, (128, 132, 138))
        put(a, cx + 1, cy, (70, 74, 80))
        put(a, cx, cy + 1, (12, 22, 18))


def bevel(a, inset=0, light=22, dark=-24):
    """A raised edge: lit above and to the left, shaded below and to the right."""
    h, w = a.shape[:2]
    for i in range(2):
        for x in range(inset + i, w - inset - i):
            blend(a, x, inset + i, (255, 255, 255), 0.16 - 0.05 * i)
            blend(a, x, h - 1 - inset - i, (0, 0, 0), 0.32 - 0.1 * i)
        for y in range(inset + i, h - inset - i):
            blend(a, inset + i, y, (255, 255, 255), 0.13 - 0.04 * i)
            blend(a, w - 1 - inset - i, y, (0, 0, 0), 0.28 - 0.08 * i)


def pinstripe(a, inset, colour=GOLD):
    """A gilt line round a panel with a scroll turned in at each corner."""
    h, w = a.shape[:2]
    for x in range(inset + 4, w - inset - 4):
        put(a, x, inset, colour, (noise(x, 0, 77) - 0.5) * 22)
        put(a, x, h - 1 - inset, colour, (noise(x, 1, 77) - 0.5) * 22 - 14)
    for y in range(inset + 4, h - inset - 4):
        put(a, inset, y, colour, (noise(0, y, 77) - 0.5) * 22)
        put(a, w - 1 - inset, y, colour, (noise(1, y, 77) - 0.5) * 22 - 14)
    for cx, cy, sx, sy in ((inset, inset, 1, 1), (w - 1 - inset, inset, -1, 1), (inset, h - 1 - inset, 1, -1), (w - 1 - inset, h - 1 - inset, -1, -1)):
        for k in range(4):
            put(a, cx + sx * (4 - k), cy + sy * k, colour)
            put(a, cx + sx * (6 + k), cy + sy * (3 - k // 2), colour, -10)
            put(a, cx + sx * (3 - k // 2), cy + sy * (6 + k), colour, -10)


def rivets(a, inset, step=12, colour=(92, 100, 98)):
    h, w = a.shape[:2]
    nx, ny = max(1, (w - 2 * inset) // step), max(1, (h - 2 * inset) // step)
    for i in range(nx + 1):
        x = inset + i * (w - 2 * inset - 1) / nx
        dot(a, x + 0.5, inset + 0.5, 1.5, colour)
        dot(a, x + 0.5, h - inset - 0.5, 1.5, colour)
    for j in range(1, ny):
        y = inset + j * (h - 2 * inset - 1) / ny
        dot(a, inset + 0.5, y + 0.5, 1.5, colour)
        dot(a, w - inset - 0.5, y + 0.5, 1.5, colour)


def door_front(a, seed=302):
    """The face of the safe's door: enamel in a riveted frame, a gilt line, the shadows where dial and handle stand off it."""
    h, w = a.shape[:2]
    enamel(a, seed)
    bevel(a)
    rivets(a, 4)
    pinstripe(a, 10)
    pinstripe(a, 13, (150, 122, 60))
    for cx, cy, r in ((w * 0.35, h * 0.44, 15), (w * 0.70, h * 0.44, 9)):
        for y in range(int(cy - r - 2), int(cy + r + 4)):
            for x in range(int(cx - r - 2), int(cx + r + 4)):
                dd = math.hypot(x - cx - 1.5, y - cy - 2)
                if dd < r + 1.5:
                    blend(a, x, y, (0, 0, 0), 0.34 * min(1.0, (r + 1.5 - dd) / 3))
    # the works' number, stamped small at the foot
    lt.text(a, w // 2 - lt.width("NO 4417") // 2, h - 22, "NO 4417", (150, 122, 60))


def plate(a, words="A&B SAFE CO", seed=303):
    """The maker's plate: engraved brass, a screw at each end."""
    h, w = a.shape[:2]
    lc.brass(a, seed)
    bevel(a)
    lt.text(a, (w - lt.width(words)) // 2, (h - 5) // 2, words, (58, 40, 14))
    dot(a, 3, h / 2, 1.3, (120, 92, 40))
    dot(a, w - 3, h / 2, 1.3, (120, 92, 40))


def dial(a, seed=304):
    """The combination dial: a black face with white graduations, long at each ten, and a brass rim."""
    h, w = a.shape[:2]
    cx, cy, r = w / 2, h / 2, min(w, h) / 2
    for y in range(h):
        for x in range(w):
            dd = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if dd > r - 2.2:
                put(a, x, y, (188, 150, 66), 30 - 60 * ((x + y) / (w + h)) + (noise(x, y, seed) - 0.5) * 8)
            else:
                put(a, x, y, (16, 16, 18), (noise(x, y, seed) - 0.5) * 4 + 8 * (1 - dd / r))
    for k in range(40):
        ang = k * math.pi / 20
        r0 = r - (6.5 if k % 10 == 0 else 5 if k % 5 == 0 else 4)
        for t in (0.0, 0.5, 1.0):
            rr = r0 + (r - 3 - r0) * t
            put(a, int(cx + rr * math.sin(ang)), int(cy - rr * math.cos(ang)), (232, 232, 226))
    put(a, int(cx), 0, (220, 40, 36))
    put(a, int(cx), 1, (220, 40, 36))


def felt(a, seed=305, base=FELT):
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            n = noise(x, y, seed)
            put(a, x, y, base, (n - 0.5) * 10 + (6 if n > 0.93 else 0) - 14 * (y / max(1, h)) + 4)


def interior(a, seed=306):
    """The back of the safe's inside: baize in a steel frame, darker into the corners."""
    h, w = a.shape[:2]
    felt(a, seed)
    for y in range(h):
        for x in range(w):
            e = min(x, y, w - 1 - x, h - 1 - y)
            if e < 6:
                blend(a, x, y, (0, 0, 0), 0.4 * (6 - e) / 6)
    for x in range(4, w - 4, 9):
        dot(a, x + 0.5, 3.5, 1.2, (70, 78, 76))


def door_back(a, seed=307):
    """The inside of the door: a steel plate carrying the boltwork, three bars thrown by a central box."""
    h, w = a.shape[:2]
    lc.steel(a, (104, 110, 116), seed)
    bevel(a)
    rivets(a, 4, 14, (150, 156, 162))
    for cy in (h * 0.22, h * 0.5, h * 0.78):
        for y in range(int(cy - 3), int(cy + 4)):
            for x in range(8, w - 3):
                put(a, x, y, (150, 156, 164), 18 - 9 * abs(y - cy) + (noise(x, y, seed + 1) - 0.5) * 6)
        for x in range(8, w - 3):
            blend(a, x, int(cy + 4), (0, 0, 0), 0.4)
    bx0, bx1, by0, by1 = int(w * 0.3), int(w * 0.62), int(h * 0.34), int(h * 0.66)
    for y in range(by0, by1):
        for x in range(bx0, bx1):
            e = min(x - bx0, y - by0, bx1 - 1 - x, by1 - 1 - y)
            put(a, x, y, (64, 68, 74), (12 if e == 0 and (x == bx0 or y == by0) else -12 if e == 0 else 0) + (noise(x, y, seed + 2) - 0.5) * 5)
    for cx, cy in ((bx0 + 4, by0 + 4), (bx1 - 4, by0 + 4), (bx0 + 4, by1 - 4), (bx1 - 4, by1 - 4)):
        dot(a, cx, cy, 1.6, (170, 174, 180))
    lt.text(a, (bx0 + bx1) // 2 - lt.width("OIL") // 2, (by0 + by1) // 2 - 2, "OIL", (150, 156, 162))


def gem(a, seed=308):
    """Cut emerald: facets from a pale table to deep edges."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            u, v = x / max(1, w - 1), y / max(1, h - 1)
            facet = (int(u * 3) + int(v * 3)) % 2
            d = 46 - 90 * (u * 0.55 + v * 0.45) + facet * 16 + (noise(x, y, seed) - 0.5) * 8
            put(a, x, y, (36, 190, 96), d)
    put(a, 1, 1, (214, 255, 226))
    put(a, 2, 1, (170, 248, 196))
    for x in range(w):
        blend(a, x, h - 1, (4, 60, 30), 0.6)
    for y in range(h):
        blend(a, w - 1, y, (4, 60, 30), 0.5)


def tray(a, seed=309):
    """A coin tray of dark wood."""
    lc.wood(a, (60, 40, 28), seed, False)
    bevel(a)


def scorched(fn, strength=0.55):
    """The same paint after the blast: sooted in blotches, blistered, darker toward the top where the smoke went."""
    def paint(a, *args, **kw):
        fn(a, *args, **kw)
        h, w = a.shape[:2]
        for y in range(h):
            for x in range(w):
                t = strength * (0.45 + 0.9 * vnoise(x, y, 331, 11)) + 0.2 * (1 - y / max(1, h))
                blend(a, x, y, SOOT, max(0.0, min(0.92, t)))
                if noise(x, y, 332) > 0.9975:
                    put(a, x, y, (112, 70, 34))
    return paint


def panelled(a, seed=310, base=WALNUT):
    """Wainscot: a frame with two fielded panels and a skirting."""
    h, w = a.shape[:2]
    lc.wood(a, base, seed, True)
    for px0, px1 in ((6, w // 2 - 4), (w // 2 + 4, w - 6)):
        for y in range(8, h - 14):
            for x in range(px0, px1):
                e = min(x - px0, y - 8, px1 - 1 - x, h - 15 - y)
                if e < 2:
                    blend(a, x, y, (0, 0, 0) if (x - px0 < 2 or y - 8 < 2) and e == min(x - px0, y - 8) else (255, 240, 210), 0.3)
                elif e < 5:
                    blend(a, x, y, (255, 240, 210), 0.07)
    for x in range(w):
        for y in range(h - 9, h):
            blend(a, x, y, (20, 12, 8), 0.4)
        blend(a, x, h - 10, (255, 240, 210), 0.25)
        blend(a, x, 0, (255, 240, 210), 0.3)


def marble(a, seed=311):
    """White marble with grey veins."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            v = abs(math.sin((x * 0.11 + y * 0.07) + 5 * vnoise(x, y, seed, 16)))
            d = (vnoise(x, y, seed + 1, 9) - 0.5) * 12 - (34 * max(0.0, 0.12 - v) / 0.12)
            put(a, x, y, (224, 222, 216), d)
    bevel(a)


def brass_bar(a, seed=312):
    """Polished brass rod: a bright line down it."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            t = x / max(1, w - 1)
            put(a, x, y, (196, 154, 62), 46 * math.exp(-((t - 0.3) ** 2) / 0.02) - 30 * t + (noise(x, y, seed) - 0.5) * 8)


def sign_small(a, words, seed=313, ground=(20, 44, 38)):
    """A small enamel plate with gilt letters."""
    h, w = a.shape[:2]
    enamel(a, seed, ground)
    bevel(a)
    lt.text(a, (w - lt.width(words)) // 2, (h - 5) // 2, words, GOLD)


def ledger(a, seed=314):
    """An open ledger: ruled pages with entries, the gutter down the middle."""
    h, w = a.shape[:2]
    lc.paper(a, (232, 222, 196), seed)
    for y in range(3, h - 2, 3):
        for x in range(2, w - 2):
            if abs(x - w // 2) > 1:
                blend(a, x, y, (90, 110, 160), 0.35)
                if noise(x // 3, y, seed + 1) > 0.45 and x % 3:
                    blend(a, x, y - 1, (30, 30, 50), 0.6)
    for y in range(h):
        blend(a, w // 2, y, (60, 40, 30), 0.6)
        blend(a, w // 4 * 3, y, (180, 40, 40), 0.3)


def box_door(a, number, seed=315):
    """One safe-deposit box: a brushed door, its number on a brass tab, two keyholes and a hinge."""
    h, w = a.shape[:2]
    lc.steel(a, (132, 138, 146), seed + number)
    bevel(a)
    tw = lt.width("%03d" % number) + 4
    for y in range(3, 11):
        for x in range((w - tw) // 2, (w + tw) // 2):
            put(a, x, y, (190, 150, 64), 10 - (y - 3) * 3 + (noise(x, y, seed) - 0.5) * 6)
    lt.text(a, (w - tw) // 2 + 2, 4, "%03d" % number, (60, 42, 16))
    for kx in (w * 0.36, w * 0.64):
        dot(a, kx, h * 0.66, 2.2, (176, 180, 188))
        put(a, int(kx), int(h * 0.66), (10, 10, 12))
        put(a, int(kx), int(h * 0.66) + 1, (10, 10, 12))
    for y in range(4, h - 4):
        put(a, 1, y, (70, 74, 80), 10 if y % 4 else -12)


# Capitals five wide, for the sign: the three-wide font of looks_text.py has no N that reads as one
CAPS = {"B": ("11110", "10001", "11110", "10001", "11110"), "A": ("01110", "10001", "11111", "10001", "10001"),
        "N": ("10001", "11001", "10101", "10011", "10001"), "K": ("10001", "10010", "11100", "10010", "10001")}


def board(a, words="BANK", seed=316):
    """The sign's board: dark green, a gilt border and tall gilt letters with a drop shadow."""
    h, w = a.shape[:2]
    enamel(a, seed, (18, 42, 36))
    bevel(a)
    pinstripe(a, 4)
    scale, gap = 5, 6
    wide = len(words) * 5 * scale + (len(words) - 1) * gap
    x0, y0 = (w - wide) // 2, (h - 5 * scale) // 2
    for i, ch in enumerate(words):
        for gy, row in enumerate(CAPS[ch]):
            for gx, bit in enumerate(row):
                if bit != "1":
                    continue
                for sy in range(scale):
                    for sx in range(scale):
                        x, y = x0 + i * (5 * scale + gap) + gx * scale + sx, y0 + gy * scale + sy
                        put(a, x + 2, y + 2, (6, 16, 13))
        for gy, row in enumerate(CAPS[ch]):
            for gx, bit in enumerate(row):
                if bit != "1":
                    continue
                for sy in range(scale):
                    for sx in range(scale):
                        x, y = x0 + i * (5 * scale + gap) + gx * scale + sx, y0 + gy * scale + sy
                        put(a, x, y, GOLD, 26 - 9 * (gy * scale + sy) / 5 + (noise(x, y, seed + 3) - 0.5) * 12)
    for cx in (9, w - 10):
        dot(a, cx, h / 2, 2.2, GOLD)


def glow(a, seed=317):
    """A lit lamp shade's underside."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            put(a, x, y, (255, 226, 150), (noise(x, y, seed) - 0.5) * 14 - 40 * math.hypot(x - w / 2, y - h / 2) / max(w, h))


# ---------------------------------------------------------------- the safe

def safe_sheet(blown=False):
    s = scorched if blown else (lambda fn, strength=0: fn)
    sh = lc.Sheet(SIZE)
    sh.add("door", 96, 99, s(door_front, 0.6))
    sh.add("inside", 96, 104, s(interior, 0.75))
    sh.add("enamel", 64, 64, s(enamel, 0.6))
    sh.add("doorback", 96, 99, s(door_back, 0.5))
    sh.add("felt", 48, 48, s(felt, 0.75))
    sh.add("steel", 48, 24, s(lc.steel, 0.5), (118, 124, 132), 320)
    sh.add("dark", 32, 24, s(lc.steel, 0.5), (58, 62, 68), 321)
    sh.add("plate", 56, 12, s(plate, 0.5))
    sh.add("dial", 28, 28, s(dial, 0.5))
    sh.add("brass", 24, 24, s(lc.brass, 0.5), 322)
    sh.add("gem", 12, 12, gem)
    sh.add("gemb", 16, 16, gem, 323)
    sh.add("tray", 40, 12, tray)
    return sh


def carcase(m, opened):
    """The body of the safe on its feet. Shut it is one block of steel; opened it is five walls round the lined inside."""
    for fx in (1.0, 12.6):
        for fz in (1.0, 11.8):
            m.box((fx, 0.0, fz), (fx + 2.4, 0.9, fz + 2.4), "dark")
    m.box((0.5, 0.9, 0.5), (15.5, 2.0, 14.7), "enamel", {"up": "steel"})
    m.box((0.5, 15.0, 0.5), (15.5, 16.0, 14.7), "enamel", {"up": "enamel"})
    m.box((0.3, 14.6, 0.3), (15.7, 15.0, 14.9), "brass")
    if not opened:
        m.box((1.0, 2.0, 1.0), (15.0, 14.6, 14.2), "enamel")
        return
    m.box((1.0, 2.0, 1.0), (15.0, 14.6, 2.2), "enamel", {"south": "=inside"})
    m.box((1.0, 2.0, 2.2), (2.2, 14.6, 14.2), "enamel", {"east": "felt", "south": "steel"})
    m.box((13.8, 2.0, 2.2), (15.0, 14.6, 14.2), "enamel", {"west": "felt", "south": "steel"})
    m.box((2.2, 13.4, 2.2), (13.8, 14.6, 14.2), "enamel", {"down": "felt", "south": "steel"})
    m.box((2.2, 2.0, 2.2), (13.8, 3.2, 14.2), "enamel", {"up": "felt", "south": "steel"})
    # the bolt sockets in the jamb
    for y in (5.0, 8.3, 11.6):
        m.box((2.2, y - 0.35, 13.2), (2.45, y + 0.35, 13.9), "dark")


def furniture(m, x, y, z):
    """What stands off the door's face, drawn for a door shut in the front of the safe: its outer face at z."""
    # the dial, its knurled knob and the index above it
    m.octa_z(x + 4.2, y + 5.4, 1.75, z, z + 0.45, "brass", {"south": "=dial"})
    m.octa_z(x + 4.2, y + 5.4, 0.7, z + 0.45, z + 0.95, "steel")
    m.box((x + 4.05, y + 7.3, z), (x + 4.35, y + 7.75, z + 0.25), "brass")
    # the handle: a hub and three spokes with a ball at the end of each
    hx, hy = x + 8.4, y + 5.4
    m.octa_z(hx, hy, 0.85, z, z + 0.7, "steel")
    m.octa_z(hx, hy, 0.4, z + 0.7, z + 1.0, "brass")
    m.bar((hx, hy + 0.5, z + 0.25), (hx, hy + 2.6), 0.42, "steel", depth=0.42)
    m.bar((hx + 0.35, hy - 0.35, z + 0.25), (hx + 1.95, hy - 1.95), 0.42, "steel", depth=0.42)
    m.bar((hx - 0.35, hy - 0.35, z + 0.25), (hx - 1.95, hy - 1.95), 0.42, "steel", depth=0.42)
    for bx, by in ((hx, hy + 2.75), (hx + 2.1, hy - 2.1), (hx - 2.1, hy - 2.1)):
        m.box((bx - 0.38, by - 0.38, z + 0.1), (bx + 0.38, by + 0.38, z + 0.85), "brass")
    # the maker's plate and the key escutcheon under the dial
    m.box((x + 2.5, y + 9.6, z), (x + 9.5, y + 11.1, z + 0.15), "brass", {"south": "=plate"})
    m.box((x + 3.85, y + 2.2, z), (x + 4.55, y + 3.4, z + 0.15), "brass")
    m.box((x + 4.1, y + 2.45, z + 0.15), (x + 4.3, y + 3.1, z + 0.2), "dark")


def hinges(m, torn=False):
    for y0 in (3.6, 10.6):
        m.column(14.55, 14.75, 0.5, y0, y0 + 2.4, "steel")
        m.box((14.3, y0 + 2.4, 14.5), (14.8, y0 + 2.65, 15.0), "brass")
        if not torn:
            m.box((12.6, y0 + 0.5, 15.2), (14.4, y0 + 1.9, 15.32), "steel")


def shelves(m, loot):
    for y in (6.4, 9.9):
        m.box((2.2, y, 2.2), (13.8, y + 0.35, 13.0), "steel", {"south": "dark"})
    if not loot:
        return
    # a tray of loose stones on the floor of the safe, stacks on the shelves, three blocks of them above
    m.box((3.0, 3.2, 4.0), (13.0, 3.7, 12.0), "tray", {"up": "felt"})
    for i in range(7):
        gx, gz = 3.6 + (i % 4) * 2.3 + (i // 4) * 1.1, 5.0 + (i // 4) * 3.2 + (i % 2) * 0.8
        m.box((gx, 3.7, gz), (gx + 1.2, 4.35 + 0.25 * (i % 3), gz + 1.2), "gem", rot=("y", 22.5 if i % 2 else 0, (gx + 0.6, 3.7, gz + 0.6)) if i % 2 else None)
    for i, (gx, n) in enumerate(((2.9, 3), (4.9, 4), (6.9, 2), (8.9, 4), (10.9, 3))):
        for k in range(n):
            m.box((gx + 0.1 * (k % 2), 6.75 + k * 0.68, 7.4 + 0.15 * (k % 2)), (gx + 1.5 + 0.1 * (k % 2), 6.75 + (k + 1) * 0.68 - 0.06, 8.9 + 0.15 * (k % 2)), "gem")
        if i % 2 == 0:
            m.box((gx + 0.2, 6.75, 10.2), (gx + 1.3, 7.4, 11.3), "gem")
    for gx in (3.2, 6.9, 10.6):
        m.box((gx, 10.25, 6.6), (gx + 2.4, 12.65, 9.0), "gemb")
    m.box((8.4, 10.25, 10.2), (9.9, 11.0, 11.7), "gem")


def safe(state="locked"):
    """state: locked, open (with its emeralds), empty, blown."""
    sh = safe_sheet(state == "blown")
    m = Fine(sh)
    opened = state != "locked"
    carcase(m, opened)
    if not opened:
        m.box((2.0, 2.6, 14.2), (14.0, 14.0, 15.2), "enamel", {"south": "=door"})
        furniture(m, 2.0, 2.6, 15.2)
        hinges(m)
        return sh, m
    shelves(m, state == "open")
    if state == "blown":
        hinges(m, True)
        # the door thrown down in front, the top shelf hanging, the jamb bent out
        m.box((1.5, 0.0, 17.4), (13.5, 1.0, 28.8), "enamel", {"up": "=door", "down": "=doorback"}, rot=("y", 22.5, (7.5, 0.0, 23.0)))
        m.box((7.0, 9.3, 2.6), (13.8, 9.65, 12.6), "steel", rot=("z", -22.5, (13.8, 9.9, 7.0)))
        m.box((0.8, 4.0, 13.6), (1.3, 11.0, 15.4), "steel", rot=("y", 22.5, (1.0, 7.0, 13.8)))
        m.box((9.0, 2.0, 14.2), (12.5, 2.3, 16.6), "dark", rot=("y", -22.5, (10.0, 2.0, 14.2)))
        return sh, m
    # the door stood open on its hinges, square to the front, its boltwork toward the opening
    m.box((14.0, 2.6, 14.5), (15.0, 14.0, 26.5), "enamel", {"west": "=doorback", "east": "=door"})
    for y in (5.0, 8.3, 11.6):
        m.box((14.2, y - 0.3, 26.5), (14.8, y + 0.3, 27.2), "steel")
    m.box((15.0, 7.5, 21.0), (15.45, 8.5, 22.0), "brass")
    m.box((15.0, 7.4, 16.6), (15.6, 8.6, 17.8), "steel")
    hinges(m, True)
    return sh, m


# ---------------------------------------------------------------- the teller's counter

def teller_window():
    sh = lc.Sheet(SIZE)
    sh.add("panel", 128, 104, panelled)
    sh.add("marble", 128, 96, marble)
    sh.add("wood", 64, 64, lc.wood, WALNUT, 340, True)
    sh.add("bar", 6, 96, brass_bar)
    sh.add("brass", 32, 24, lc.brass, 341)
    sh.add("teller", 48, 16, sign_small, "TELLER")
    sh.add("ledger", 40, 28, ledger)
    sh.add("dark", 24, 16, lc.steel, (40, 42, 48), 342)
    sh.add("glow", 8, 8, glow)
    m = Fine(sh)
    # the counter: a panelled front, a marble top that overhangs it
    m.box((0.0, 0.0, 2.6), (16.0, 13.0, 13.4), "wood", {"south": "=panel", "north": "wood"})
    m.box((0.0, 0.0, 13.4), (16.0, 1.4, 14.0), "wood")
    m.box((0.0, 13.0, 1.6), (16.0, 14.0, 14.6), "marble", {"up": "=marble"})
    m.box((0.0, 12.4, 13.4), (16.0, 13.0, 14.0), "wood")
    # the grille: a rail above the hatch, a rail at the top, a post at each end and rods between
    Z0, Z1 = 7.7, 8.3
    for x0 in (0.0, 15.3):
        m.box((x0, 14.0, Z0 - 0.1), (x0 + 0.7, 30.0, Z1 + 0.1), "brass", {"north": "bar", "south": "bar", "east": "bar", "west": "bar"})
    m.box((0.7, 19.4, Z0), (15.3, 20.1, Z1), "brass")
    m.box((0.7, 29.2, Z0 - 0.1), (15.3, 30.0, Z1 + 0.1), "brass")
    for i in range(7):
        x = 2.2 + i * 1.93
        m.box((x - 0.17, 20.1, 7.83), (x + 0.17, 29.2, 8.17), "bar")
        m.box((x - 0.3, 24.4, 7.7), (x + 0.3, 24.9, 8.3), "brass")
    # the hatch's sill and its scooped tray, the plate that says what this is, a lamp under the top rail
    m.box((4.6, 14.0, 6.4), (11.4, 14.25, 9.6), "brass", {"up": "dark"})
    m.box((4.6, 14.25, 6.4), (11.4, 14.5, 6.7), "brass")
    m.box((4.6, 14.25, 9.3), (11.4, 14.5, 9.6), "brass")
    m.box((5.0, 25.6, 8.3), (11.0, 27.6, 8.45), "brass", {"south": "=teller"})
    m.box((6.6, 28.4, 6.2), (9.4, 28.9, 7.7), "dark", {"down": "=glow"})
    m.box((7.8, 28.9, 7.0), (8.2, 29.4, 7.7), "brass")
    # the clerk's side: a ledger, an inkwell with its pen, a stamp, a spike of slips
    m.box((9.2, 14.0, 2.4), (14.2, 14.3, 5.9), "wood", {"up": "=ledger"})
    m.box((2.2, 14.0, 3.0), (3.4, 14.9, 4.2), "dark", {"up": "brass"})
    m.box((2.7, 14.9, 3.5), (2.95, 17.0, 3.75), "marble", rot=("x", 22.5, (2.8, 14.9, 3.6)))
    m.box((4.6, 14.0, 3.2), (5.8, 14.5, 4.4), "wood")
    m.box((5.0, 14.5, 3.6), (5.4, 15.5, 4.0), "brass")
    m.box((6.9, 14.0, 4.6), (8.1, 14.15, 5.8), "dark")
    m.box((7.42, 14.15, 5.12), (7.58, 16.4, 5.28), "bar")
    m.box((7.0, 14.6, 4.8), (8.0, 14.66, 5.7), "marble", rot=("y", 22.5, (7.5, 14.6, 5.2)))
    return sh, m


# ---------------------------------------------------------------- the deposit boxes

def deposit_boxes():
    sh = lc.Sheet(SIZE)
    for n in range(12):
        sh.add("box%d" % n, 30, 38, box_door, 101 + n * 7)
    sh.add("frame", 64, 64, lc.steel, (84, 88, 96), 350)
    sh.add("side", 64, 64, lc.steel, (104, 110, 118), 351, True)
    sh.add("brass", 16, 16, lc.brass, 352)
    sh.add("dark", 16, 16, lc.steel, (36, 38, 44), 353)
    m = Fine(sh)
    m.box((0.0, 0.0, 0.0), (16.0, 16.0, 15.2), "side", {"south": "frame"})
    m.box((0.0, 0.0, 15.2), (16.0, 0.6, 16.0), "frame")
    m.box((0.0, 15.4, 15.2), (16.0, 16.0, 16.0), "frame")
    m.box((0.0, 0.6, 15.2), (0.4, 15.4, 16.0), "frame")
    m.box((15.6, 0.6, 15.2), (16.0, 15.4, 16.0), "frame")
    for row in range(3):
        for col in range(4):
            n = row * 4 + col
            x0, y0 = 0.55 + col * 3.75, 10.65 - row * 4.95
            m.box((x0, y0, 15.2), (x0 + 3.6, y0 + 4.7, 15.75), "side", {"south": "=box%d" % n})
            m.box((x0 + 2.9, y0 + 1.9, 15.75), (x0 + 3.3, y0 + 2.8, 16.0), "brass")
    return sh, m


# ---------------------------------------------------------------- the sign

def bank_sign():
    """Three blocks wide, hung by its middle block: the board spans x -12..28."""
    sh = lc.Sheet(SIZE)
    sh.add("board", 160, 40, board)
    sh.add("brass", 64, 16, lc.brass, 360)
    sh.add("iron", 32, 32, lc.iron, (40, 42, 48), 361)
    sh.add("glow", 16, 16, glow)
    m = Fine(sh)
    m.box((-12.0, 3.0, 1.4), (28.0, 13.0, 2.6), "iron", {"south": "=board", "north": "iron"})
    m.box((-12.6, 2.4, 1.2), (28.6, 3.0, 2.8), "brass")
    m.box((-12.6, 13.0, 1.2), (28.6, 13.6, 2.8), "brass")
    m.box((-12.6, 3.0, 1.2), (-12.0, 13.0, 2.8), "brass")
    m.box((28.0, 3.0, 1.2), (28.6, 13.0, 2.8), "brass")
    # iron brackets back to the wall, and three shaded lamps on swan necks over the board
    for x in (-8.0, 8.0, 24.0):
        m.box((x - 0.4, 6.0, 0.0), (x + 0.4, 6.8, 1.4), "iron")
        m.box((x - 0.4, 10.0, 0.0), (x + 0.4, 10.8, 1.4), "iron")
        m.box((x - 0.25, 13.6, 1.7), (x + 0.25, 15.6, 2.2), "iron")
        m.box((x - 0.25, 15.1, 2.2), (x + 0.25, 15.6, 4.4), "iron")
        m.box((x - 1.3, 14.2, 3.6), (x + 1.3, 15.1, 5.6), "brass", {"down": "=glow"})
    return sh, m


# ---------------------------------------------------------------- the lock picks

def pick_steel(a, seed=370):
    lc.steel(a, (160, 166, 176), seed)


def knurl(a, seed=371):
    """A knurled grip: a diamond pattern cut into dark steel."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            put(a, x, y, (52, 54, 60), ((x + y) % 3 == 0) * 22 + ((x - y) % 3 == 0) * 14 + (noise(x, y, seed) - 0.5) * 6)


def lockpick():
    """Three picks and a tension wrench fanned on a split ring."""
    sh = lc.Sheet()
    sh.add("steel", 48, 16, pick_steel)
    sh.add("grip", 24, 16, knurl)
    sh.add("ring", 16, 16, lc.brass, 372)
    sh.add("dark", 16, 8, lc.steel, (70, 74, 82), 373)
    m = lc.Model(sh)
    Z = 7.7
    m.loop((4.0, 4.0, 8.0), 1.6, 0.35, 0.4, "ring")
    # a hook, a half-diamond and a rake, each a grip and a slim shank with its tip
    m.box((4.4, 4.2, Z), (9.4, 5.0, Z + 0.5), "grip", rot=("z", 45, (4.2, 4.2, Z)))
    m.box((9.4, 4.4, Z + 0.1), (15.2, 4.8, Z + 0.4), "steel", rot=("z", 45, (4.2, 4.2, Z)))
    m.box((15.0, 4.8, Z + 0.1), (15.4, 5.5, Z + 0.4), "steel", rot=("z", 45, (4.2, 4.2, Z)))
    m.box((4.6, 3.9, Z + 0.55), (9.6, 4.7, Z + 1.05), "grip", rot=("z", 22.5, (4.2, 4.2, Z)))
    m.box((9.6, 4.1, Z + 0.65), (15.6, 4.5, Z + 0.95), "steel", rot=("z", 22.5, (4.2, 4.2, Z)))
    m.box((14.9, 4.5, Z + 0.65), (15.6, 4.9, Z + 0.95), "steel", rot=("z", 22.5, (4.2, 4.2, Z)))
    m.box((4.8, 3.6, Z - 0.55), (9.8, 4.4, Z - 0.05), "grip")
    m.box((9.8, 3.8, Z - 0.45), (15.4, 4.2, Z - 0.15), "steel")
    for i in range(3):
        m.box((12.6 + i * 0.9, 4.2, Z - 0.45), (13.0 + i * 0.9, 4.55, Z - 0.15), "steel")
    # the tension wrench, bent at its end
    m.box((3.6, 4.6, Z + 1.1), (4.2, 12.6, Z + 1.3), "dark")
    m.box((4.2, 12.0, Z + 1.1), (6.2, 12.6, Z + 1.3), "dark")
    return sh, m, lc.display(gui=(0, 0, 0), scale=1.1)
