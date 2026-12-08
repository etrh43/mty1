"""The plate carrier and the ballistic helmet of gen_armor.py: black 1000-denier nylon with rows of webbing, hook-and-loop fields
with subdued patches, magazine pouches under shock cord, a radio with its antenna and push-to-talk, a drag handle; and a high-cut
helmet with side rails, a night-vision shroud, loop panels, a strobe, a headset with a boom microphone and a chin strap.

One model of each serves in the hand, in the inventory and on the body: it is drawn at the size of the player model (a unit is a
sixteenth of a block), the vest about a torso at x 4..12, y 2..14, z 6..10 and the helmet about a head at 4..12 each way, facing
south like every model here. The sheets are 256 square at eight pixels to the unit, twice as fine as the other items' sheets,
since these are looked at on a body from close by.
"""
import math

import looks_core as lc
import looks_text as lt
from looks_core import blend, display, dot, line, noise, put, vnoise

K = 8
SIZE = 256

NYLON = (27, 28, 31)
WEB = (36, 37, 41)
LOOP = (20, 20, 23)
POLY = (34, 35, 39)
SHELL = (29, 30, 33)
THREAD = (58, 59, 64)


class Fine(lc.Model):
    """The box builder at eight pixels to the unit."""

    def uv(self, name, fw, fh):
        s = 16.0 / self.sheet.size
        whole = name.startswith("=")
        px, py, pw, ph = self.sheet.patch(name[1:] if whole else name)
        if not whole:
            pw = max(1, min(pw, round(fw * K)))
            ph = max(1, min(ph, round(fh * K)))
        return [round(px * s, 4), round(py * s, 4), round((px + pw) * s, 4), round((py + ph) * s, 4)]


# ---------------------------------------------------------------- materials

def nylon(a, base=NYLON, seed=201, bind=False):
    """Heavy woven nylon: a basket weave two threads wide, blotches of wear, light from above; bind = an edge tape with its stitches."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            d = ((x + y) & 1) * 3.5 + (((x >> 1) + (y >> 1)) & 1) * 2.5 - 3
            d += (noise(x, y, seed) - 0.5) * 7 + (vnoise(x, y, seed + 1, 9) - 0.5) * 10 + (1 - y / max(1, h)) * 5
            put(a, x, y, base, d)
    if bind:
        for y in range(h):
            for x in range(w):
                e = min(x, y, w - 1 - x, h - 1 - y)
                if e < 2:
                    put(a, x, y, base, 9 + (noise(x, y, seed + 2) - 0.5) * 5 - (5 if e == 0 else 0))
                elif e == 2:
                    put(a, x, y, THREAD if (x + y) % 3 else base, 0 if (x + y) % 3 else -6)
                elif e == 3:
                    blend(a, x, y, (8, 8, 10), 0.35)


def web_row(a, y0, tall, x0, x1, seed, pitch=8, shift=0):
    """A row of webbing sewn down every pitch pixels: ribbed along its length, bulging between the bar tacks, a shadow under it."""
    for y in range(y0, y0 + tall):
        for x in range(x0, x1):
            t = ((x - x0 + shift) % pitch) / pitch
            d = ((y - y0) % 2) * 4 + 7 * math.sin(math.pi * t) - 3 + (noise(x, y, seed) - 0.5) * 5
            d -= 9 if y == y0 + tall - 1 else 0
            d += 5 if y == y0 else 0
            put(a, x, y, WEB, d)
    for x in range(x0, x1):
        blend(a, x, y0 + tall, (6, 6, 8), 0.5)
    for x in range(x0, x1):
        if (x - x0 + shift) % pitch == 0:
            for y in range(y0, y0 + tall):
                put(a, x, y, THREAD if (y - y0) % 2 == 0 else WEB, 4 if (y - y0) % 2 == 0 else -10)
                if x + 1 < x1:
                    blend(a, x + 1, y, (10, 10, 12), 0.45)


def molle(a, seed=205, top=3, margin=3, bind=True):
    """Nylon under rows of webbing an inch wide and an inch apart."""
    h, w = a.shape[:2]
    nylon(a, NYLON, seed, bind)
    y = top
    while y + 5 <= h - 3:
        web_row(a, y, 5, margin, w - margin, seed + y)
        y += 10


def velcro(a, seed=206):
    """A field of loop: fuzzy, a shade off the nylon, with a line of stitching round it."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            n = noise(x, y, seed)
            put(a, x, y, LOOP, (n - 0.5) * 15 + (13 if n > 0.955 else 0) + (vnoise(x, y, seed + 1, 6) - 0.5) * 6)
    for y in range(h):
        for x in range(w):
            if min(x, y, w - 1 - x, h - 1 - y) == 1 and (x + y) % 3:
                put(a, x, y, THREAD, -8)


def flag(a, seed=210):
    """The subdued flag: grey on grey, a merrowed edge, the canton with its stars as dots."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            edge = min(x, y, w - 1 - x, h - 1 - y) == 0
            c = (74, 76, 81) if edge else (100, 102, 107) if (y - 1) % 2 == 0 else (42, 43, 47)
            put(a, x, y, c, (noise(x, y, seed) - 0.5) * 6)
    cw, ch = int(w * 0.42), (h - 2) // 2 + 1
    for y in range(1, 1 + ch):
        for x in range(1, 1 + cw):
            star = (x % 2 == 0) and (y % 2 == 0)
            put(a, x, y, (128, 130, 136) if star else (56, 58, 64), (noise(x, y, seed + 1) - 0.5) * 5)


def tape(a, words, seed=211):
    """A name tape: light letters on dark grey, a stitched edge."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            edge = min(x, y, w - 1 - x, h - 1 - y) == 0
            put(a, x, y, (62, 63, 68) if edge else (38, 39, 43), (noise(x, y, seed) - 0.5) * 6)
    lt.text(a, (w - lt.width(words)) // 2, (h - 5) // 2, words, (158, 160, 166))


def polymer(a, base=POLY, seed=212, gloss=10):
    """Moulded plastic: even, a lit upper edge, a shaded lower one, the faint flow of the mould."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            d = (noise(x, y, seed) - 0.5) * 3.5 + (vnoise(x, y, seed + 1, 7) - 0.5) * 5 + (1 - y / max(1, h)) * 6
            d += gloss if y == 0 or x == 0 else 0
            d -= 10 if y == h - 1 or x == w - 1 else 0
            put(a, x, y, base, d)


def strap(a, seed=213, vertical=False, base=WEB):
    """Flat webbing with its ribs along the length and a selvedge at each side."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            across, along, wide = (x, y, w) if vertical else (y, x, h)
            d = (across % 2) * 5 - 2 + (noise(x, y, seed) - 0.5) * 5 + (vnoise(along, across, seed + 1, 11) - 0.5) * 6
            d -= 9 if across == 0 or across == wide - 1 else 0
            put(a, x, y, base, d)


def pouch_face(a, seed=207):
    """The front of a magazine pouch: bound nylon, two rows of webbing, a drain grommet at the foot."""
    h, w = a.shape[:2]
    nylon(a, NYLON, seed, True)
    web_row(a, 6, 5, 2, w - 2, seed + 1, pitch=w - 5, shift=0)
    web_row(a, 16, 5, 2, w - 2, seed + 2, pitch=w - 5, shift=0)
    dot(a, w / 2, h - 4.5, 1.6, (70, 72, 78))
    put(a, w // 2, h - 5, (8, 8, 10))


def mag_top(a, seed=214):
    """The base plate of a magazine, ribbed, with its catch."""
    h, w = a.shape[:2]
    polymer(a, (44, 45, 50), seed)
    for y in range(2, h - 1, 2):
        for x in range(2, w - 2):
            put(a, x, y, (24, 25, 28), (noise(x, y, seed) - 0.5) * 4)
    dot(a, w / 2, h / 2, 1.3, (84, 86, 92))


def cord(a, seed=215):
    """Shock cord: black with the grey fleck of its braid."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            put(a, x, y, (30, 31, 34), ((x + 2 * y) % 4 == 0) * 26 + (noise(x, y, seed) - 0.5) * 6 + (6 if y == 0 else 0))


def tab(a, seed=216):
    """A moulded pull tab, cross-hatched for the thumb."""
    h, w = a.shape[:2]
    polymer(a, (52, 53, 58), seed)
    for y in range(1, h - 1):
        for x in range(1, w - 1):
            if (x + y) % 2 == 0:
                put(a, x, y, (30, 31, 34))


def buckle(a, seed=217):
    """A side-release buckle: the body, the two sprung prongs and the slot between them."""
    h, w = a.shape[:2]
    polymer(a, (40, 41, 46), seed, 14)
    for y in range(2, h - 2):
        put(a, w // 2, y, (10, 10, 12))
    for x in range(1, w - 1):
        put(a, x, h // 2, (14, 14, 16))
        put(a, x, h // 2 + 1, (60, 61, 66))
    put(a, 1, 2, (70, 71, 76))
    put(a, w - 2, 2, (70, 71, 76))


def zipper(a, y, x0, x1, seed):
    for x in range(x0, x1):
        put(a, x, y - 1, (12, 12, 14))
        put(a, x, y, (74, 76, 82) if x % 2 else (22, 22, 25), (noise(x, y, seed) - 0.5) * 6)
        put(a, x, y + 1, (12, 12, 14))
    for dy in range(-1, 4):
        put(a, x1 - 3, y + dy, (96, 98, 104), -dy * 6)
        put(a, x1 - 2, y + dy, (60, 62, 68), -dy * 6)


def zip_pouch(a, seed=218, zips=(4,)):
    """A flat pouch shut with zips, a short loop field at its middle."""
    h, w = a.shape[:2]
    nylon(a, NYLON, seed, True)
    for zy in zips:
        zipper(a, zy, 3, w - 3, seed + zy)
    lw, lh = int(w * 0.45), max(4, int(h * 0.3))
    lx, ly = (w - lw) // 2, zips[0] + 4 + (h - zips[0] - 7 - lh) // 2
    for y in range(ly, ly + lh):
        for x in range(lx, lx + lw):
            n = noise(x, y, seed + 3)
            put(a, x, y, LOOP, (n - 0.5) * 15 + (12 if n > 0.955 else 0))


def plate_face(a, seed=201, front=True):
    """The outer face of a plate bag: the shape of the plate pressed into the cloth, webbing over all of it; the front leaves the
    chest clear for its loop field."""
    h, w = a.shape[:2]
    nylon(a, NYLON, seed, True)
    y = 28 if front else 14
    while y + 5 <= h - 4:
        web_row(a, y, 5, 4, w - 4, seed + y)
        y += 10
    # the plate's corners show as a crease
    for i in range(9):
        blend(a, 4 + i, 13 - i, (60, 61, 66), 0.35)
        blend(a, w - 5 - i, 13 - i, (60, 61, 66), 0.35)
        blend(a, 4 + i, 14 - i, (6, 6, 8), 0.4)
        blend(a, w - 5 - i, 14 - i, (6, 6, 8), 0.4)
    if not front:
        for x in range(8, w - 8):
            if x % 3:
                put(a, x, 9, THREAD, -6)


def radio_face(a, seed=219):
    """A radio in its pouch: the set's top with two knobs showing above the nylon, a strap across with a snap."""
    h, w = a.shape[:2]
    nylon(a, NYLON, seed, True)
    for y in range(0, 6):
        for x in range(1, w - 1):
            put(a, x, y, (46, 47, 52), (noise(x, y, seed) - 0.5) * 4 + (8 if y == 0 else 0))
    for x in range(3, w - 3, 2):
        put(a, x, 3, (20, 20, 23))
    for x in range(1, w - 1):
        for y in range(9, 13):
            put(a, x, y, WEB, ((y - 9) % 2) * 5 - (8 if y == 12 else 0))
    dot(a, w / 2, 11, 1.5, (120, 122, 128))
    put(a, 2, 1, (60, 190, 90))


def ptt_face(a, seed=220):
    """The push-to-talk: a housing with one large button and a clip."""
    h, w = a.shape[:2]
    polymer(a, (40, 41, 46), seed, 14)
    dot(a, w * 0.36, h / 2, min(h, w) * 0.33, (64, 66, 72))
    lt.text(a, w - 5, 1, "T", (120, 122, 128)) if w >= 12 else None
    for x in range(w - 5, w - 1):
        put(a, x, h - 2, (16, 16, 18))


def handle(a, seed=221):
    """The drag handle: doubled webbing with a box stitch at each end."""
    h, w = a.shape[:2]
    strap(a, seed)
    for x0 in (1, w - 7):
        for i in range(6):
            put(a, x0 + i, 1, THREAD)
            put(a, x0 + i, h - 2, THREAD)
        for y in range(1, h - 1):
            put(a, x0, y, THREAD)
            put(a, x0 + 5, y, THREAD)


def pad(a, seed=222):
    """A shoulder pad: spacer mesh, its holes in rows."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            hole = (x % 3 == 1) and (y % 3 == 1)
            put(a, x, y, (12, 12, 14) if hole else (40, 41, 45), (noise(x, y, seed) - 0.5) * 5 - (8 if min(x, w - 1 - x) == 0 else 0))


def shell(a, seed=230, top=False):
    """The helmet's shell: a fine matt texture, lit from above, scuffed on its edges, a rubber rim at the foot of the sides."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            n = noise(x, y, seed)
            d = (vnoise(x, y, seed + 1, 13) - 0.5) * 9 + (n - 0.5) * 5 + (7 if n > 0.9 else 0)
            d += 4 if top else (1 - y / max(1, h)) * 12 - 3
            put(a, x, y, SHELL, d)
    for i in range(max(2, w // 12)):
        x0 = int(noise(i, 1, seed + 5) * (w - 8))
        y0 = int(noise(i, 2, seed + 5) * (h - 4)) + 1
        ln = 2 + int(noise(i, 3, seed + 5) * 6)
        for k in range(ln):
            blend(a, x0 + k, y0 + (k // 3), (92, 94, 100), 0.4)
    if not top:
        for x in range(w):
            put(a, x, h - 1, (14, 14, 16), (noise(x, 0, seed + 6) - 0.5) * 3)
            put(a, x, h - 2, (17, 17, 20), (noise(x, 1, seed + 6) - 0.5) * 3)
            blend(a, x, h - 3, (70, 71, 76), 0.4)


def rail(a, seed=231):
    """An accessory rail: a channel along it, mounting slots, a bolt at each end."""
    h, w = a.shape[:2]
    polymer(a, (38, 39, 44), seed, 14)
    for x in range(2, w - 2):
        put(a, x, h // 2 - 2, (16, 16, 19))
        put(a, x, h // 2 - 1, (22, 22, 26))
        put(a, x, h // 2 + 2, (60, 61, 66))
    for x0 in range(8, w - 12, 9):
        for y in range(h // 2 - 1, h // 2 + 2):
            for x in range(x0, x0 + 5):
                put(a, x, y, (8, 8, 10))
    dot(a, 4, h / 2 + 0.5, 1.7, (92, 94, 100))
    dot(a, w - 4, h / 2 + 0.5, 1.7, (92, 94, 100))


def shroud(a, seed=232):
    """The night-vision mount: a plate with a recessed dovetail, its release and four screws."""
    h, w = a.shape[:2]
    polymer(a, (42, 43, 48), seed, 16)
    for y in range(3, h - 4):
        for x in range(4, w - 4):
            put(a, x, y, (16, 16, 19), (noise(x, y, seed) - 0.5) * 3 + (10 if y == h - 5 else 0))
    for y in range(5, h - 7):
        for x in range(6, w - 6):
            put(a, x, y, (30, 31, 35), (8 if y == 5 else 0))
    for (cx, cy) in ((2.5, 2.5), (w - 2.5, 2.5), (2.5, h - 2.5), (w - 2.5, h - 2.5)):
        dot(a, cx, cy, 1.3, (110, 112, 118))
    for x in range(w // 2 - 2, w // 2 + 2):
        put(a, x, h - 3, (70, 72, 78))


def cup(a, seed=233):
    """An ear cup of the headset: a moulded shell with a ridge round it and the volume knob."""
    h, w = a.shape[:2]
    polymer(a, (36, 37, 42), seed, 14)
    for y in range(h):
        for x in range(w):
            e = min(x, y, w - 1 - x, h - 1 - y)
            if e == 3:
                put(a, x, y, (62, 63, 68))
            elif e == 4:
                put(a, x, y, (14, 14, 17))
    dot(a, w * 0.5, h * 0.3, 2.2, (70, 72, 78))
    for x in range(w // 2 - 3, w // 2 + 4, 2):
        put(a, x, int(h * 0.7), (12, 12, 14))
        put(a, x, int(h * 0.7) + 2, (12, 12, 14))


def foam(a, seed=234, base=(24, 24, 27)):
    """Open foam: the microphone's windshield, the seals of the ear cups."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            n = noise(x, y, seed)
            put(a, x, y, base, (n - 0.5) * 12 - (9 if n < 0.14 else 0) + (9 if n > 0.9 else 0))


def lens(a, seed=235):
    """The strobe's dome: smoked amber with a glint."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            d = 30 - 60 * (x + y) / max(1, w + h - 2) + (noise(x, y, seed) - 0.5) * 8
            put(a, x, y, (150, 112, 46), d)
    put(a, 1, 1, (250, 236, 190))
    put(a, 2, 1, (230, 206, 140))


def flat_layer(a, seed=240):
    """The plain sheet the game's own armour layer would read, should anything ever draw these as ordinary armour."""
    nylon(a, NYLON, seed)


# ---------------------------------------------------------------- the plate carrier

def vest():
    sh = lc.Sheet(SIZE)
    sh.add("front", 59, 64, plate_face, 201, True)
    sh.add("back", 59, 64, plate_face, 202, False)
    sh.add("ny", 80, 32, nylon, NYLON, 203)
    sh.add("cumm", 37, 30, molle, 205)
    sh.add("loop", 48, 19, velcro, 206)
    sh.add("panel", 45, 39, zip_pouch, 218, (5, 22))
    sh.add("dangle", 29, 14, zip_pouch, 223, (3,))
    sh.add("pouch", 15, 30, pouch_face, 207)
    sh.add("pouchb", 15, 30, pouch_face, 208)
    sh.add("pouchc", 15, 30, pouch_face, 209)
    sh.add("radio", 13, 22, radio_face, 219)
    sh.add("flag", 20, 11, flag)
    sh.add("blood", 22, 7, tape, "O POS")
    sh.add("nka", 18, 7, tape, "A-17", 224)
    sh.add("web", 80, 6, strap, 213)
    sh.add("webv", 14, 40, strap, 225, True)
    sh.add("pad", 18, 26, pad)
    sh.add("handle", 20, 6, handle)
    sh.add("mag", 11, 6, mag_top)
    sh.add("magside", 11, 8, polymer, (40, 41, 46), 226)
    sh.add("cord", 16, 2, cord)
    sh.add("tab", 4, 5, tab)
    sh.add("buckle", 7, 10, buckle)
    sh.add("ptt", 13, 8, ptt_face)
    sh.add("poly", 24, 16, polymer)
    sh.add("rubber", 16, 32, lc.rubber, 227, (22, 22, 25))
    m = Fine(sh)
    web_side = {"up": "web", "down": "web", "north": "web", "south": "web"}

    # front plate bag: the full width below, cut in to the shoulders above
    sh.alias("front_low", "front", 0, 11, 59, 53)
    sh.alias("front_top", "front", 7, 0, 45, 11)
    m.box((4.3, 4.6, 10.3), (11.7, 11.2, 11.3), "ny", {"south": "=front_low"})
    m.box((5.2, 11.2, 10.3), (10.8, 12.6, 11.3), "ny", {"south": "=front_top"})
    # back plate bag
    sh.alias("back_low", "back", 0, 11, 59, 53)
    sh.alias("back_top", "back", 7, 0, 45, 11)
    m.box((4.3, 4.6, 4.7), (11.7, 11.2, 5.7), "ny", {"north": "=back_low"})
    m.box((5.2, 11.2, 4.7), (10.8, 12.6, 5.7), "ny", {"north": "=back_top"})

    # shoulder straps: up the front, over, down the back, with a mesh pad on top and an adjuster on the chest
    for x0 in (4.55, 9.65):
        x1 = x0 + 1.8
        m.box((x0, 12.2, 10.35), (x1, 14.0, 11.0), "webv", {"up": "web", "down": "web"})
        m.box((x0, 12.2, 5.0), (x1, 14.0, 5.65), "webv", {"up": "web", "down": "web"})
        m.box((x0, 13.95, 5.0), (x1, 14.3, 11.0), "webv", {"north": "web", "south": "web", "east": "web", "west": "web"})
        m.box((x0, 14.3, 6.6), (x1, 14.5, 9.4), "pad", {"north": "web", "south": "web", "east": "web", "west": "web"})
        m.box((x0 + 0.25, 12.75, 11.0), (x1 - 0.25, 13.35, 11.2), "poly", {"south": "=buckle"})
        m.box((x0 + 0.45, 11.9, 11.0), (x1 - 0.45, 12.75, 11.1), "webv")

    # the chest: a loop field with the flag and two tapes
    m.box((5.0, 9.75, 11.3), (11.0, 12.1, 11.4), "loop", {"south": "=loop"})
    m.box((8.35, 10.55, 11.4), (10.85, 11.9, 11.5), "flag", {"south": "=flag"})
    m.box((5.15, 11.05, 11.4), (7.9, 11.9, 11.5), "blood", {"south": "=blood"})
    m.box((5.15, 10.0, 11.4), (7.4, 10.85, 11.5), "nka", {"south": "=nka"})

    # the placard and its three magazine pouches, each magazine held down by shock cord with a pull tab
    m.box((4.8, 4.9, 11.3), (11.2, 8.7, 11.55), "cumm")
    for i, face in enumerate(("pouch", "pouchb", "pouchc")):
        x0 = 4.95 + i * 2.1
        x1 = x0 + 1.9
        m.box((x0, 5.0, 11.55), (x1, 8.75, 12.7), "ny", {"south": "=" + face})
        m.box((x0 + 0.25, 8.75, 11.75), (x1 - 0.25, 9.45, 12.5), "magside", {"up": "=mag"})
        m.box((x0 + 0.8, 8.6, 11.68), (x0 + 1.1, 9.55, 11.76), "cord")
        m.box((x0 + 0.8, 9.45, 11.68), (x0 + 1.1, 9.55, 12.62), "cord")
        m.box((x0 + 0.8, 8.2, 12.62), (x0 + 1.1, 9.55, 12.72), "cord")
        m.box((x0 + 0.7, 9.5, 12.5), (x0 + 1.2, 9.62, 13.1), "tab", {"up": "=tab", "down": "=tab"})

    # the cummerbund round each side, with its buckle at the front corner
    for x0, x1, face in ((3.65, 4.3, "west"), (11.7, 12.35, "east")):
        m.box((x0, 4.4, 5.7), (x1, 8.2, 10.3), "ny", {face: "=cumm"})
    m.box((4.05, 5.7, 11.3), (4.8, 6.9, 11.55), "poly", {"south": "=buckle"})
    m.box((11.2, 5.7, 11.3), (11.95, 6.9, 11.55), "poly", {"south": "=buckle"})
    m.box((3.65, 5.95, 10.3), (4.3, 6.65, 11.3), "web", web_side)
    m.box((11.7, 5.95, 10.3), (12.35, 6.65, 11.3), "web", web_side)

    # the dangler pouch under the front plate
    m.box((6.2, 2.9, 10.35), (9.8, 4.6, 11.5), "ny", {"south": "=dangle"})
    m.box((6.6, 4.6, 10.6), (7.2, 4.9, 10.8), "webv")
    m.box((8.8, 4.6, 10.6), (9.4, 4.9, 10.8), "webv")

    # the push-to-talk on the left strap and its lead down to the radio at the back
    m.box((9.75, 11.35, 11.2), (11.35, 12.35, 11.75), "poly", {"south": "=ptt"})
    m.box((11.35, 11.7, 11.3), (11.6, 11.95, 11.55), "rubber")
    m.box((11.5, 9.0, 11.3), (11.72, 11.95, 11.5), "rubber")
    m.box((11.72, 8.75, 5.4), (11.94, 9.0, 11.5), "rubber")

    # the back: a zipped panel, the radio with its antenna, the drag handle
    m.box((5.0, 5.2, 4.0), (9.5, 10.0, 4.7), "ny", {"north": "=panel"})
    m.box((9.85, 8.1, 3.3), (11.45, 10.85, 4.7), "ny", {"north": "=radio", "up": "poly"})
    m.box((10.0, 10.85, 3.5), (11.3, 11.25, 4.5), "poly")
    m.box((10.15, 11.25, 3.75), (10.5, 11.6, 4.1), "rubber")
    m.box((10.85, 11.25, 3.75), (11.2, 11.5, 4.1), "poly")
    m.box((10.2, 11.6, 3.8), (10.45, 15.9, 4.05), "rubber")
    m.box((6.75, 12.0, 4.4), (9.25, 12.75, 4.7), "handle", {"north": "=handle", "up": "web", "down": "web"})
    m.box((6.75, 11.7, 4.55), (7.25, 12.0, 4.7), "webv")
    m.box((8.75, 11.7, 4.55), (9.25, 12.0, 4.7), "webv")
    return sh, m, display(gui=(14, -30, 0), scale=1.0)


# ---------------------------------------------------------------- the helmet

def tier(m, y0, y1, half, cut, mat, top, c=(8.0, 8.0)):
    """One storey of the shell: a square of half-width `half` with its four corners cut off by `cut`."""
    cx, cz = c
    f = {"up": top, "down": top}
    m.box((cx - half, y0, cz - half + cut), (cx + half, y1, cz + half - cut), mat, f)
    m.box((cx - half + cut, y0, cz - half), (cx + half - cut, y1, cz + half), mat, f)
    reach, w = (2 * half - cut) / math.sqrt(2), cut / math.sqrt(2)
    for ang in (45, -45):
        m.box((cx - reach, y0 + 0.02, cz - w), (cx + reach, y1 - 0.02, cz + w), mat, f, rot=("y", ang, (cx, y0, cz)))


def helmet():
    sh = lc.Sheet(SIZE)
    sh.add("shell", 88, 28, shell, 230)
    sh.add("top", 88, 88, shell, 236, True)
    sh.add("shellb", 72, 24, shell, 237)
    sh.add("loop", 44, 44, velcro, 238)
    sh.add("loops", 42, 15, velcro, 239)
    sh.add("rail", 52, 9, rail)
    sh.add("shroud", 19, 18, shroud)
    sh.add("cup", 26, 29, cup)
    sh.add("foam", 24, 16, foam)
    sh.add("web", 48, 4, strap, 241)
    sh.add("webv", 5, 40, strap, 242, True)
    sh.add("poly", 24, 16, polymer, (38, 39, 44), 243)
    sh.add("lens", 8, 5, lens)
    sh.add("flag", 20, 11, flag, 244)
    sh.add("cord", 32, 2, cord, 245)
    sh.add("pouch", 36, 19, zip_pouch, 246, (3,))
    sh.add("rubber", 16, 16, lc.rubber, 247, (20, 20, 23))
    sh.add("chin", 26, 8, pad, 248)
    m = Fine(sh)
    web_all = {"up": "web", "down": "web"}

    # the shell in four storeys, the lowest ending above the ears
    tier(m, 9.3, 12.4, 5.0, 0.9, "shell", "top")
    tier(m, 12.4, 13.1, 4.6, 1.0, "shell", "top")
    tier(m, 13.1, 13.6, 3.9, 1.1, "shell", "top")
    tier(m, 13.6, 13.9, 2.9, 1.0, "shell", "top")
    # the brim's lip over the brow
    m.box((4.2, 9.3, 13.0), (11.8, 9.75, 13.2), "rubber")
    # the back comes down over the nape, and a little behind each ear
    m.box((3.95, 6.9, 3.0), (12.05, 9.3, 3.9), "shellb", {"up": "top", "down": "top"})
    m.box((3.0, 7.7, 3.85), (3.9, 9.3, 6.3), "shellb", {"up": "top", "down": "top"})
    m.box((12.1, 7.7, 3.85), (13.0, 9.3, 6.3), "shellb", {"up": "top", "down": "top"})

    # rails along each side, hooked down at the back
    for x0, x1 in ((2.6, 3.0), (13.0, 13.4)):
        m.box((x0, 9.35, 4.9), (x1, 10.45, 11.4), "poly", {"west": "=rail", "east": "=rail"})
        m.box((x0, 8.5, 4.9), (x1, 9.35, 6.0), "poly")
        m.box((x0 - 0.12 if x0 < 8 else x1, 9.6, 6.6), (x0 if x0 < 8 else x1 + 0.12, 10.2, 7.5), "poly")

    # loop panels: the crown, each side, the back with the flag
    m.box((5.6, 13.9, 5.4), (10.4, 13.98, 10.6), "loop", {"up": "=loop"})
    m.box((2.9, 10.7, 5.5), (3.0, 12.25, 10.7), "loops", {"west": "=loops"})
    m.box((13.0, 10.7, 5.5), (13.1, 12.25, 10.7), "loops", {"east": "=loops"})
    m.box((5.4, 10.1, 2.9), (10.6, 12.2, 3.0), "loops", {"north": "=loops"})
    m.box((6.75, 10.5, 2.8), (9.25, 11.85, 2.9), "flag", {"north": "=flag"})
    m.box((10.1, 11.0, 13.0), (11.9, 12.0, 13.08), "loops")
    m.box((4.1, 11.0, 13.0), (5.9, 12.0, 13.08), "loops")

    # the night-vision shroud, and the shock cords from it to the rails
    m.box((6.85, 10.0, 13.0), (9.15, 12.2, 13.4), "poly", {"south": "=shroud"})
    m.box((7.3, 10.5, 13.4), (8.7, 11.7, 13.55), "poly")
    m.box((3.6, 10.55, 13.0), (6.85, 10.75, 13.1), "cord")
    m.box((9.15, 10.55, 13.0), (12.4, 10.75, 13.1), "cord")

    # the strobe on the crown and the counterweight pouch at the back
    m.box((7.2, 13.98, 4.5), (8.8, 14.3, 5.5), "poly")
    m.box((7.4, 14.3, 4.65), (8.4, 14.75, 5.35), "lens", {"up": "=lens"})
    m.box((5.75, 7.15, 2.35), (10.25, 9.5, 3.0), "rubber", {"north": "=pouch"})

    # the headset: a cup over each ear on an arm from the rail, the boom and its microphone on the left
    for x0, x1, face in ((2.55, 3.45, "west"), (12.55, 13.45, "east")):
        m.box((x0, 5.35, 6.5), (x1, 9.0, 9.75), "poly", {face: "=cup"})
        xi0, xi1 = (x1, x1 + 0.1) if x0 < 8 else (x0 - 0.1, x0)
        m.box((xi0, 5.5, 6.65), (xi1, 8.85, 9.6), "foam")
        xa = x0 + 0.15 if x0 < 8 else x1 - 0.45
        m.box((xa, 9.0, 7.8), (xa + 0.3, 9.6, 8.4), "poly")
    m.box((13.05, 5.7, 9.75), (13.3, 5.95, 12.9), "rubber")
    m.box((11.1, 5.7, 12.9), (13.3, 5.95, 13.15), "rubber")
    m.box((10.3, 5.4, 12.75), (11.3, 6.25, 13.4), "foam")

    # the chin strap: down from the shell before and behind each ear, round the jaw to the chin cup
    for x0, x1 in ((3.15, 3.42), (12.58, 12.85)):
        m.box((x0, 4.45, 10.0), (x1, 9.3, 10.6), "webv")
        m.box((x0, 4.45, 10.6), (x1, 5.0, 12.85), "web", web_all)
        m.box((x0 - 0.06, 6.9, 9.95), (x1 + 0.06, 7.6, 10.65), "poly")
    m.box((3.15, 4.45, 12.58), (6.2, 5.0, 12.85), "web", web_all)
    m.box((9.8, 4.45, 12.58), (12.85, 5.0, 12.85), "web", web_all)
    m.box((6.2, 4.15, 12.55), (9.8, 5.2, 13.0), "chin", {"south": "=chin"})
    return sh, m, display(gui=(14, -32, 0), scale=1.05)
