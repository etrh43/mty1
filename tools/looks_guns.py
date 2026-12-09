"""The guns of gen_guns.py, each drawn as the thing it is.

A gun here is not a stack of blocks with a material on each. Its parts are cut to their outline as it is seen from the side: a
stock, a grip, a curved magazine or a receiver is a row of thin slices whose tops and bottoms follow a line, two pixels of the sheet
to a step, so that a slope is a slope and a curve a curve; and the two sides of every such part are one picture each, painted for
it alone: the ejection port, the pins and rivets, the serrations, the checkering, the maker's marks, the wear along the edges.
Barrels, gas tubes, telescopes and the like are eight-sided, with their own strip of the sheet round them. Small things that
stand out from the gun (levers, sights, bolt handles) are boxes of their own.

The sheets are 512 square at sixteen pixels to the unit. Everything is written at the pump gun's size and place (the grip and the
fore-end where its are, so that the same hands hold them) and shrunk as it is when it is done.
"""
import math
import zlib

import numpy as np

import gen_shotgun
import looks_core as lc
import looks_text as lt
from looks_core import clamp, noise, put, vnoise

K = 16
SIZE = 512
SHRINK = gen_shotgun.SHRINK
BORE = 9.85


def q(v):
    """To the nearest pixel of the sheet."""
    return round(v * K) / K


def lin(spec):
    """A line through points given in order (a number for a level one); two points at one place make a step."""
    if callable(spec):
        return spec
    if isinstance(spec, (int, float)):
        return lambda t, v=float(spec): v
    pts = list(spec)

    def f(t):
        if t <= pts[0][0]:
            return pts[0][1]
        for (a, va), (b, vb) in zip(pts, pts[1:]):
            if t <= b and b > a:
                return va + (vb - va) * (t - a) / (b - a)
        return pts[-1][1]
    return f


# ---------------------------------------------------------------- the sheet

class Atlas:
    """Patches painted first and given their places after, the largest first, each into the smallest room left that holds it."""

    def __init__(self, size=SIZE):
        self.size = size
        self.arrays = {}
        self.slots = {}
        self.img = None

    def has(self, name):
        return name in self.arrays

    def add(self, name, a):
        self.arrays[name] = a

    def pack(self):
        self.img = np.zeros((self.size, self.size, 4), dtype=np.uint8)
        free = [(0, 0, self.size, self.size)]
        order = sorted(self.arrays.items(), key=lambda kv: (-max(kv[1].shape[:2]), -kv[1].shape[0] * kv[1].shape[1], kv[0]))
        for name, a in order:
            h, w = a.shape[:2]
            fits = [r for r in free if r[2] >= w and r[3] >= h]
            assert fits, "sheet full at " + name
            x, y, fw, fh = min(fits, key=lambda r: (min(r[2] - w, r[3] - h), r[1], r[0]))
            free.remove((x, y, fw, fh))
            # what is left of the room: beside the patch as high as it, and below it as wide as the room
            if fw - w > 0:
                free.append((x + w, y, fw - w, h))
            if fh - h > 0:
                free.append((x, y + h, fw, fh - h))
            self.img[y:y + h, x:x + w] = a
            self.slots[name] = (x, y, w, h)


# ---------------------------------------------------------------- materials

def f_steel(base, streak=9, fine=5):
    """Steel brushed along the gun."""
    def fill(a, seed):
        h, w = a.shape[:2]
        for y in range(h):
            for x in range(w):
                put(a, x, y, base, (noise(x // 9, y, seed) - 0.5) * streak + (noise(x, y, seed + 1) - 0.5) * fine)
    return fill


def f_flat(base, grain=3):
    def fill(a, seed):
        h, w = a.shape[:2]
        for y in range(h):
            for x in range(w):
                put(a, x, y, base, (noise(x, y, seed) - 0.5) * grain)
    return fill


def f_poly(base):
    """Moulded plastic: dull, a little mottled."""
    def fill(a, seed):
        h, w = a.shape[:2]
        for y in range(h):
            for x in range(w):
                put(a, x, y, base, (noise(x, y, seed) - 0.5) * 6 + (vnoise(x, y, seed + 1, 9) - 0.5) * 6)
    return fill


def f_wood(base, figure=13):
    """Oiled walnut: the grain running along the piece and wandering, darker pores, a streak of figure here and there."""
    def fill(a, seed):
        h, w = a.shape[:2]
        for y in range(h):
            for x in range(w):
                wander = vnoise(x, y, seed, 48) * 11 + vnoise(x, y, seed + 1, 15) * 3
                d = math.sin(y * 0.55 + wander) * figure + (noise(x // 9, y, seed + 2) - 0.5) * 12 + (noise(x, y, seed + 3) - 0.5) * 4
                d += (vnoise(x, y, seed + 5, 30) - 0.5) * 16
                if noise(x // 5, y, seed + 4) > 0.93:
                    d -= 16
                put(a, x, y, base, d)
    return fill


def f_laminate(base):
    """Birch plywood under amber lacquer: thin plies with dark glue lines between, wavering along the piece."""
    def fill(a, seed):
        h, w = a.shape[:2]
        for y in range(h):
            for x in range(w):
                yy = y + vnoise(x, y, seed, 44) * 7 + vnoise(x, y, seed + 1, 12) * 1.5
                ply = int(yy) % 4
                d = (-26 if ply == 0 else 9 if ply == 2 else 0) + (noise(x // 7, int(yy), seed + 2) - 0.5) * 12 + (noise(x, y, seed + 3) - 0.5) * 5
                put(a, x, y, base, d)
    return fill


def f_rubber(base):
    def fill(a, seed):
        h, w = a.shape[:2]
        for y in range(h):
            for x in range(w):
                put(a, x, y, base, (noise(x, y, seed) - 0.5) * 7 - (9 if x % 4 == 1 and y % 4 == 1 else 0))
    return fill


def f_case(base=(138, 136, 142)):
    """Colour case-hardening: grey steel clouded with blue and straw."""
    def fill(a, seed):
        h, w = a.shape[:2]
        for y in range(h):
            for x in range(w):
                blue = vnoise(x, y, seed, 11)
                straw = vnoise(x, y, seed + 1, 8)
                c = lc.lerp(base, (64, 84, 142), max(0.0, blue - 0.45) * 1.5)
                c = lc.lerp(c, (182, 142, 88), max(0.0, straw - 0.55) * 1.6)
                put(a, x, y, c, (noise(x, y, seed + 2) - 0.5) * 8)
    return fill


def f_knurl(base):
    """Fine knurling: a ridge every other pixel."""
    def fill(a, seed):
        h, w = a.shape[:2]
        for y in range(h):
            for x in range(w):
                put(a, x, y, base, (12 if x % 2 else -14) + (noise(x, y, seed) - 0.5) * 5)
    return fill


def M(fill, gloss=False, wear=0.0):
    return {"fill": fill, "gloss": gloss, "wear": wear}


WORN = (190, 194, 204)
MARK = (178, 182, 192)


# ---------------------------------------------------------------- painting the side of a part

class Canvas:
    """One side of a part. Places are given as on the gun (z along it, y up); the right-hand side is the same picture the other way
    round, with its words the right way."""

    def __init__(self, a, z0, ytop, right, seed, shape=None):
        self.a = a
        self.h, self.w = a.shape[:2]
        self.z0, self.ytop, self.right, self.seed = z0, ytop, right, seed
        self.rowwise = bool(shape) and shape[0] == "rows"
        # the outline in pixels: for each column its first row and the row past its last, and for each row its columns likewise
        self.top, self.bot = [0] * self.w, [self.h] * self.w
        self.lef, self.rig = [0] * self.h, [self.w] * self.h
        if shape and shape[0] == "cols":
            self.top, self.bot = [self.h] * self.w, [0] * self.w
            for za, zb, ya, yb in shape[1]:
                xa, xb = sorted((int(round(self.X(za))), int(round(self.X(zb)))))
                for px in range(max(0, xa), min(self.w, xb)):
                    self.top[px], self.bot[px] = int(round(self.Y(yb))), int(round(self.Y(ya)))
        elif shape:
            self.lef, self.rig = [self.w] * self.h, [0] * self.h
            for ya, yb, za, zb in shape[1]:
                xa, xb = sorted((int(round(self.X(za))), int(round(self.X(zb)))))
                for py in range(max(0, int(round(self.Y(yb)))), min(self.h, int(round(self.Y(ya))))):
                    self.lef[py], self.rig[py] = xa, xb

    def X(self, z):
        v = (z - self.z0) * K
        return self.w - v if self.right else v

    def Y(self, y):
        return (self.ytop - y) * K

    def span(self, za, zb, ya, yb):
        xa, xb = sorted((self.X(za), self.X(zb)))
        ta, tb = sorted((self.Y(ya), self.Y(yb)))
        return max(0, int(round(xa))), min(self.w, int(round(xb))), max(0, int(round(ta))), min(self.h, int(round(tb)))

    def ok(self, px, py, m=0):
        return 0 <= px < self.w and 0 <= py < self.h and self.top[px] + m <= py < self.bot[px] - m and self.lef[py] + m <= px < self.rig[py] - m

    def add(self, px, py, d):
        if 0 <= px < self.w and 0 <= py < self.h:
            v = self.a[py, px]
            for i in range(3):
                v[i] = clamp(int(v[i]) + d)

    def mix(self, px, py, c, t):
        if 0 <= px < self.w and 0 <= py < self.h:
            lc.blend(self.a, px, py, c, t)

    def each(self, za, zb, ya, yb, margin=None):
        x0, x1, y0, y1 = self.span(za, zb, ya, yb)
        m = None if margin is None else int(round(margin * K))
        for py in range(y0, y1):
            for px in range(x0, x1):
                if m is None or self.ok(px, py, m):
                    yield px, py

    # ---- light

    def shade(self, gloss, strength=1.0):
        """Light from above: the top of the part lighter than its foot, and on polished things a bright line a fifth of the way down."""
        for px in range(self.w):
            t0, n = self.top[px], self.bot[px] - self.top[px]
            if n <= 0:
                continue
            for py in range(t0, self.bot[px]):
                if not self.lef[py] <= px < self.rig[py]:
                    continue
                t = (py - t0 + 0.5) / n
                d = 13 - 26 * t
                if gloss:
                    d += 17 * math.exp(-((t - 0.2) / 0.09) ** 2)
                self.add(px, py, int(round(d * strength)))

    def rim(self, wear):
        """The edges: lit along the top, dark along the foot and the ends; and where steel is handled, worn bright."""
        def worn(px, py):
            if wear and noise(px // 2, py // 2, self.seed + 9) > 1 - wear:
                self.mix(px, py, WORN, 0.5)
        if self.rowwise:
            rows = [py for py in range(self.h) if self.rig[py] > self.lef[py]]
            for py in rows:
                self.add(self.lef[py], py, -12)
                self.add(self.rig[py] - 1, py, -12)
                worn(self.lef[py], py)
                worn(self.rig[py] - 1, py)
            for k, d in ((0, 22), (1, 9)):
                if len(rows) > 4:
                    for px in range(self.lef[rows[k]], self.rig[rows[k]]):
                        self.add(px, rows[k], d)
                    for px in range(self.lef[rows[-1 - k]], self.rig[rows[-1 - k]]):
                        self.add(px, rows[-1 - k], -d - 3)
        else:
            for px in range(self.w):
                t0, b0 = self.top[px], self.bot[px]
                if b0 - t0 <= 0:
                    continue
                self.add(px, t0, 24)
                worn(px, t0)
                if b0 - t0 > 4:
                    self.add(px, t0 + 1, 10)
                    worn(px, t0 + 1)
                    self.add(px, b0 - 2, -12)
                self.add(px, b0 - 1, -26)
            for py in range(self.h):
                self.add(0, py, -9)
                self.add(self.w - 1, py, -9)
        if wear:
            for i in range(int(self.w * self.h * wear / 500)):
                x, y = int(noise(i, 1, self.seed + 11) * self.w), int(noise(i, 2, self.seed + 12) * self.h)
                for k in range(3 + int(noise(i, 3, self.seed + 13) * 8)):
                    if self.ok(x + k, y, 1):
                        self.add(x + k, y, 13)

    # ---- what is drawn on it

    def tone(self, za, zb, ya, yb, d, margin=None):
        for px, py in self.each(za, zb, ya, yb, margin):
            self.add(px, py, d)

    def fill(self, za, zb, ya, yb, c, grain=5, margin=None):
        for px, py in self.each(za, zb, ya, yb, margin):
            put(self.a, px, py, c, (noise(px, py, self.seed + 3) - 0.5) * grain)

    def plate(self, za, zb, ya, yb, c=None, lift=20):
        """Something standing a little proud: lit along its top and front, dark under it."""
        x0, x1, y0, y1 = self.span(za, zb, ya, yb)
        if c:
            self.fill(za, zb, ya, yb, c)
        for px in range(x0, x1):
            self.add(px, y0, lift)
            self.add(px, y1 - 1, -lift)
            self.add(px, y1, -13)
        for py in range(y0 + 1, y1 - 1):
            self.add(x0, py, lift // 2)
            self.add(x1 - 1, py, -lift // 2)

    def recess(self, za, zb, ya, yb, c=None, d=-20):
        """Something cut in: darker, in shadow under its upper edge, its lower lip catching the light."""
        x0, x1, y0, y1 = self.span(za, zb, ya, yb)
        if c:
            self.fill(za, zb, ya, yb, c, 3)
        else:
            self.tone(za, zb, ya, yb, d)
        for px in range(x0, x1):
            self.add(px, y0, -22)
            self.add(px, y0 + 1, -9)
            self.add(px, y1, 13)

    def inset(self, za, zb, ya, yb, margin, d=-8):
        """A panel sunk into the part, following its outline at a distance."""
        m = int(round(margin * K))
        for px, py in self.each(za, zb, ya, yb, margin):
            self.add(px, py, -24 if not self.ok(px, py - 1, m) else 9 if not self.ok(px, py + 1, m) else d)

    def groove_h(self, za, zb, y, d=-24, margin=None):
        py = int(round(self.Y(y)))
        x0, x1, _, _ = self.span(za, zb, y, y)
        m = None if margin is None else int(round(margin * K))
        for px in range(x0, x1):
            if m is None or self.ok(px, py, m):
                self.add(px, py, d)
                self.add(px, py + 1, 10)

    def groove_v(self, z, ya, yb, d=-24):
        px = int(round(self.X(z)))
        _, _, y0, y1 = self.span(z, z, ya, yb)
        for py in range(y0, y1):
            self.add(px, py, d)
            self.add(px + 1, py, 9)

    def rib_v(self, z, ya, yb, lift=16):
        """A rib pressed out of sheet, up and down the part."""
        px = int(round(self.X(z)))
        _, _, y0, y1 = self.span(z, z, ya, yb)
        for py in range(y0, y1):
            self.add(px - 1, py, lift)
            self.add(px, py, lift // 2)
            self.add(px + 1, py, -lift)

    def _disc(self, z, y, r):
        cx, cy, R = self.X(z) - 0.5, self.Y(y) - 0.5, r * K
        for py in range(int(cy - R - 1), int(cy + R + 2)):
            for px in range(int(cx - R - 1), int(cx + R + 2)):
                yield px, py, px - cx, py - cy, math.hypot(px - cx, py - cy), R

    def pin(self, z, y, r, c=None):
        """The end of a pin or the head of a rivet: a ring of shadow, light on its upper left."""
        for px, py, dx, dy, dist, R in self._disc(z, y, r):
            if dist > R + 0.3:
                continue
            if c:
                put(self.a, px, py, c)
            self.add(px, py, -28 if dist > R - 0.9 else int(8 - 9 * (dx + dy) / max(1.0, R)))

    def screw(self, z, y, r, c=None):
        self.pin(z, y, r, c)
        cx, cy, R = self.X(z) - 0.5, self.Y(y) - 0.5, r * K
        for k in range(int(-R + 1), int(R)):
            self.add(int(round(cx + k)), int(round(cy - k * 0.5)), -34)

    def hole(self, z, y, r, c=(12, 12, 14)):
        for px, py, dx, dy, dist, R in self._disc(z, y, r):
            if dist <= R:
                put(self.a, px, py, c, -8 if dy < 0 else 0)
            elif dist <= R + 1.1 and dy > 0:
                self.add(px, py, 14)

    def dot(self, z, y, r, c):
        for px, py, dx, dy, dist, R in self._disc(z, y, r):
            if dist <= R:
                put(self.a, px, py, c)

    def serrate(self, za, zb, ya, yb, pitch=0.19, slant=0.0, margin=None):
        """Grooves cut across for a thumb, upright or leaning."""
        p = max(2, int(round(pitch * K)))
        _, _, y0, _ = self.span(za, zb, ya, yb)
        for px, py in self.each(za, zb, ya, yb, margin):
            k = (px + int(slant * (py - y0)) * (-1 if self.right else 1)) % p
            self.add(px, py, -28 if k == 0 else 11 if k == 1 else 0)

    def checker(self, za, zb, ya, yb, p=4, margin=None):
        """Cut checkering: small diamonds."""
        for px, py in self.each(za, zb, ya, yb, margin):
            self.add(px, py, -17 if (px + py) % p == 0 or (px - py) % p == 0 else 9 if (px + py) % p == 2 and (px - py) % p == 2 else 0)

    def stipple(self, za, zb, ya, yb, margin=None, amt=9):
        """Moulded stippling: a rough field of small pits."""
        for px, py in self.each(za, zb, ya, yb, margin):
            self.add(px, py, int((noise(px, py, self.seed + 7) - 0.5) * 2 * amt) - (13 if px % 3 == 0 and py % 3 == 0 else 0))

    def along(self, off, d=-22, ya=None, yb=None, lift=10):
        """A line following the front edge of a part cut in rows, this far behind it: a rib down a curved magazine."""
        m = int(round(off * K))
        y0 = 0 if yb is None else max(0, int(round(self.Y(yb))))
        y1 = self.h if ya is None else min(self.h, int(round(self.Y(ya))))
        for py in range(y0, y1):
            if self.rig[py] - self.lef[py] <= m + 1:
                continue
            px, step = (self.rig[py] - 1 - m, -1) if self.right else (self.lef[py] + m, 1)
            self.add(px, py, d)
            self.add(px + step, py, lift)

    def text(self, z, y, s, ink=MARK, scale=1):
        """Words struck into the part, read the right way from either side; z is their end toward the muzzle."""
        x = int(round(self.X(z))) - (lt.width(s, scale) if self.right else 0)
        yy = int(round(self.Y(y)))
        lt.text(self.a, x + 1, yy + 1, s, (8, 8, 10), scale)
        lt.text(self.a, x, yy, s, ink, scale)


# ---------------------------------------------------------------- small patches every gun has

def p_bore(a):
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            r = math.hypot(x - w / 2 + 0.5, y - h / 2 + 0.5) / (w / 2)
            put(a, x, y, (6, 6, 8) if r < 0.6 else (104, 108, 118), 0 if r < 0.6 else 20 - 40 * (y / h))


def p_lens(a):
    """Coated glass in its dark cell: violet to green across it, the sky in a crescent."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            r = math.hypot(x - w / 2 + 0.5, y - h / 2 + 0.5) / (w / 2)
            if r > 0.86:
                put(a, x, y, (22, 22, 26), 10 - 20 * (y / h))
                continue
            c = lc.lerp((96, 48, 150), (30, 96, 104), min(1.0, max(0.0, (x + y) / (w + h) * 1.4 - 0.2)))
            glint = (x - w * 0.36) ** 2 + (y - h * 0.32) ** 2 < (w * 0.17) ** 2 and (x - w * 0.42) ** 2 + (y - h * 0.4) ** 2 > (w * 0.17) ** 2
            put(a, x, y, c, (70 if glint else 0) - 50 * max(0.0, r - 0.55))


def p_dot(a):
    """The back of a sight with its white dot."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            put(a, x, y, (236, 236, 228) if math.hypot(x - w / 2 + 0.5, y - h / 2 + 0.5) < w * 0.3 else (26, 27, 32))


def p_peep(a):
    """An aperture sight from behind: a hole in a dark leaf."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            put(a, x, y, (4, 4, 6) if math.hypot(x - w / 2 + 0.5, y - h * 0.42 + 0.5) < w * 0.2 else (34, 35, 40), (noise(x, y, 77) - 0.5) * 6)


def p_brass(a):
    """The head of a shell in its chamber: brass, the primer in the middle."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            r = math.hypot(x - w / 2 + 0.5, y - h / 2 + 0.5) / (w / 2)
            put(a, x, y, (40, 40, 46) if r > 0.96 else (176, 180, 188) if r < 0.3 else (214, 172, 78), (-18 if 0.3 <= r < 0.38 else 0) + 16 - 30 * (y / h))


SMALL = {"bore": (16, p_bore), "lens": (32, p_lens), "dot": (8, p_dot), "peep": (16, p_peep), "brasshead": (16, p_brass)}


# ---------------------------------------------------------------- the builder

class Gun(lc.Model):
    """The boxes of a gun about x = 8. Faces name their patch; where it lies on the sheet is settled when everything is painted."""

    def __init__(self, atlas, mats, bore=BORE):
        super().__init__(atlas)
        self.atlas = atlas
        self.mats = mats
        self.bore_y = bore
        if not atlas.has("flame"):
            whole = gen_shotgun.sheet()
            atlas.add("flame", np.kron(whole[24:40, 96:128], np.ones((2, 2, 1), dtype=np.uint8)))
            atlas.add("star", np.kron(whole[40:64, 96:120], np.ones((2, 2, 1), dtype=np.uint8)))
            for name, (size, paint) in SMALL.items():
                a = np.zeros((size, size, 4), dtype=np.uint8)
                paint(a)
                atlas.add(name, a)

    # ---- patches

    @staticmethod
    def seed(name):
        return zlib.crc32(name.encode()) % 9973

    def uv(self, name, fw, fh):
        if isinstance(name, tuple):
            return list(name)
        if not name.startswith("=") and not self.atlas.has(name):
            a = np.zeros((40, 96, 4), dtype=np.uint8)
            self.mats[name]["fill"](a, self.seed(name))
            c = Canvas(a, 0, 0, False, self.seed(name))
            for px in range(96):
                c.add(px, 0, 12)
            for py in range(40):
                c.add(0, py, 6)
            self.atlas.add(name, a)
        return ["@", name, fw, fh]

    def painted(self, name, z0, ytop, w, h, mat, paint, shape=None, strength=1.0, rim=True):
        """The two sides of a part, each its own picture."""
        if self.atlas.has(name + "_l"):
            return
        m = self.mats[mat]
        for right in (False, True):
            a = np.zeros((max(1, h), max(1, w), 4), dtype=np.uint8)
            m["fill"](a, self.seed(name))
            c = Canvas(a, z0, ytop, right, self.seed(name), shape)
            c.shade(m["gloss"], strength)
            if paint:
                paint(c)
            if rim:
                c.rim(m["wear"])
            self.atlas.add(name + ("_r" if right else "_l"), a)

    # ---- parts cut to their outline

    def profile(self, name, half, z0, z1, top, bot, mat, paint=None, x=8.0, step=0.25, rot=None, skip=()):
        """A part seen from the side, between a line along its top and one along its foot: slices across it, one picture down each side."""
        top, bot = lin(top), lin(bot)
        z0, z1 = q(z0), q(z1)
        n = max(1, int(round((z1 - z0) / step)))
        cols = []
        for i in range(n):
            za, zb = q(z0 + (z1 - z0) * i / n), q(z0 + (z1 - z0) * (i + 1) / n)
            ya, yb = q(bot((za + zb) / 2)), q(top((za + zb) / 2))
            if yb - ya < 1.0 / K:
                continue
            if cols and cols[-1][2:] == [ya, yb] and cols[-1][1] == za:
                cols[-1][1] = zb
            else:
                cols.append([za, zb, ya, yb])
        lo, hi = min(c[2] for c in cols), max(c[3] for c in cols)
        wide = int(round((z1 - z0) * K))
        self.painted(name, z0, hi, wide, int(round((hi - lo) * K)), mat, paint, ("cols", cols))
        for za, zb, ya, yb in cols:
            u0, u1 = int(round((za - z0) * K)), int(round((zb - z0) * K))
            v0, v1 = int(round((hi - yb) * K)), int(round((hi - ya) * K))
            self.box((x - half, ya, za), (x + half, yb, zb), mat,
                     {"west": ("sub", name + "_l", u0, v0, u1, v1), "east": ("sub", name + "_r", wide - u1, v0, wide - u0, v1)}, rot=rot, skip=skip)

    def rows(self, name, half, y0, y1, front, back, mat, paint=None, x=8.0, step=0.125, rot=None, skip=()):
        """The same for a part that runs up and down, a grip or a magazine: between a line down its front and one down its back."""
        front, back = lin(front), lin(back)
        y0, y1 = q(y0), q(y1)
        n = max(1, int(round((y1 - y0) / step)))
        rows = []
        for i in range(n):
            ya, yb = q(y0 + (y1 - y0) * i / n), q(y0 + (y1 - y0) * (i + 1) / n)
            za, zb = q(front((ya + yb) / 2)), q(back((ya + yb) / 2))
            if zb - za < 1.0 / K:
                continue
            if rows and rows[-1][2:] == [za, zb] and rows[-1][1] == ya:
                rows[-1][1] = yb
            else:
                rows.append([ya, yb, za, zb])
        lo, hi = min(r[2] for r in rows), max(r[3] for r in rows)
        wide = int(round((hi - lo) * K))
        self.painted(name, lo, y1, wide, int(round((y1 - y0) * K)), mat, paint, ("rows", rows))
        for ya, yb, za, zb in rows:
            u0, u1 = int(round((za - lo) * K)), int(round((zb - lo) * K))
            v0, v1 = int(round((y1 - yb) * K)), int(round((y1 - ya) * K))
            self.box((x - half, ya, za), (x + half, yb, zb), mat,
                     {"west": ("sub", name + "_l", u0, v0, u1, v1), "east": ("sub", name + "_r", wide - u1, v0, wide - u0, v1)}, rot=rot, skip=skip)

    def deck(self, name, half, y0, y1, z0, z1, mat, paint=None, side=None, x=8.0):
        """A flat block whose top is painted: the picture has the gun's length across it and its width up it, the right side uppermost."""
        z0, z1 = q(z0), q(z1)
        if not self.atlas.has(name + "_u"):
            a = np.zeros((max(1, int(round(2 * half * K))), int(round((z1 - z0) * K)), 4), dtype=np.uint8)
            self.mats[mat]["fill"](a, self.seed(name))
            c = Canvas(a, z0, x + half, False, self.seed(name))
            if paint:
                paint(c)
            self.atlas.add(name + "_u", np.rot90(a, -1).copy())
        faces = {"up": "=" + name + "_u"}
        if side:
            self.painted(name, z0, y1, int(round((z1 - z0) * K)), int(round((y1 - y0) * K)), mat, side, strength=0.5)
            faces.update(east="=" + name + "_r", west="=" + name + "_l")
        self.box((x - half, y0, z0), (x + half, y1, z1), mat, faces)

    def tube(self, name, r, z0, z1, mat, paint=None, y=None, x=8.0, rot=None):
        """Something round lying along the gun, eight-sided, the same strip of the sheet down every side of it. Turned about a
        hinge it can only be the two crossed boxes."""
        y = self.bore_y if y is None else y
        z0, z1 = q(z0), q(z1)
        t = r * math.tan(math.pi / 8)
        if not self.atlas.has(name + "_u"):
            self.painted(name, z0, y + t, int(round((z1 - z0) * K)), max(2, int(round(2 * t * K))), mat, paint, strength=0.6, rim=False)
            self.atlas.add(name + "_u", np.rot90(self.atlas.arrays[name + "_l"], -1).copy())
            self.atlas.add(name + "_d", np.rot90(self.atlas.arrays[name + "_l"], 1).copy())
        sides = {"east": "=" + name + "_r", "west": "=" + name + "_l", "up": None, "down": None}
        self.box((x - r, y - t, z0), (x + r, y + t, z1), mat, sides, rot=rot)
        self.box((x - t, y - r, z0), (x + t, y + r, z1), mat, {"up": "=" + name + "_u", "down": "=" + name + "_d", "east": None, "west": None}, rot=rot)
        if not rot:
            for ang in (45, -45):
                self.box((x - r, y - t, z0), (x + r, y + t, z1), mat, sides, rot=("z", ang, (x, y, (z0 + z1) / 2)))

    # ---- boxes

    def b(self, half, y0, y1, z0, z1, mat, faces=None, x=8.0, rot=None, skip=()):
        return self.box((x - half, y0, min(z0, z1)), (x + half, y1, max(z0, z1)), mat, faces, rot=rot, skip=skip)

    def side(self, right, x0, x1, y0, y1, z0, z1, mat, faces=None, rot=None):
        """A box off to one side of the gun: right is the side the empties leave by."""
        a, b = (x0, x1) if right else (16 - x1, 16 - x0)
        return self.box((a, y0, z0), (b, y1, z1), mat, faces, rot=rot)

    def chamfer(self, xe, ye, c, z0, z1, mat, right=True):
        """The corner along the top of something planed off at 45 degrees: (xe, ye) is where the side would have met the top."""
        sgn = 1 if right else -1
        long, thick = c * math.sqrt(2), c * 0.7
        cx = xe - sgn * c / 2 - sgn * thick / 2 * 0.7071
        cy = ye - c / 2 - thick / 2 * 0.7071
        self.box((cx - long / 2, cy - thick / 2, z0), (cx + long / 2, cy + thick / 2, z1), mat, rot=("z", -45 * sgn, (cx, cy, (z0 + z1) / 2)), skip=("north", "south"))

    def seg(self, za, ya, zb, yb, thick, half, mat, x=8.0):
        """A bar seen from the side from one point to another, level, upright, or leaning by 22.5 or 45 degrees."""
        dz, dy = zb - za, yb - ya
        length, cz, cy = math.hypot(dz, dy), (za + zb) / 2, (ya + yb) / 2
        a = ((math.degrees(math.atan2(dy, dz)) + 90) % 180) - 90
        if abs(a) <= 45 + 1e-6:
            ang, lo, hi = -a, (x - half, cy - thick / 2, cz - length / 2), (x + half, cy + thick / 2, cz + length / 2)
        else:
            ang, lo, hi = (90 - a if a > 0 else -90 - a), (x - half, cy - length / 2, cz - thick / 2), (x + half, cy + length / 2, cz + thick / 2)
        ang = round(ang / 22.5) * 22.5
        self.box(lo, hi, mat, rot=("x", ang, (x, cy, cz)) if ang else None)

    def muzzle(self, r, z, y=None, x=8.0):
        y = self.bore_y if y is None else y
        self.box((x - r, y - r, z - 0.03), (x + r, y + r, z), "dark", {"north": "=bore"}, skip=("south", "east", "west", "up", "down"))

    def flash(self, z, big=1.0):
        """Two tongues crossed along the bore and a star across it, standing off the muzzle at z; never shaded."""
        y = self.bore_y
        made = [self.box((8, y - 3 * big, z - 8.5 * big), (8, y + 3 * big, z), "dark", {"east": "=flame", "west": "=flame"}, skip=("north", "south", "up", "down")),
                self.box((8 - 3 * big, y, z - 8.5 * big), (8 + 3 * big, y, z), "dark", {"up": "=flame", "down": "=flame"}, skip=("north", "south", "east", "west")),
                self.box((8 - 4.2 * big, y - 4.2 * big, z - 3.5 * big), (8 + 4.2 * big, y + 4.2 * big, z - 3.5 * big), "dark",
                         {"north": "=star", "south": "=star"}, skip=("east", "west", "up", "down"))]
        for el in made:
            el["shade"] = False
        # the tongues are painted muzzle end first
        made[0]["faces"]["west"]["flip"] = True
        made[1]["faces"]["up"]["rotation"] = 90
        made[1]["faces"]["down"]["rotation"] = 270
        made[1]["faces"]["down"]["flip"] = True

    def finish(self):
        """The elements as the game has them: shrunk about the middle, every face given its place on the sheet."""
        s = 16.0 / self.atlas.size
        r = lambda v: round(8.0 + (v - 8.0) * SHRINK, 4)
        out = []
        for el in self.elements:
            new = {"from": [r(v) for v in el["from"]], "to": [r(v) for v in el["to"]]}
            if "rotation" in el:
                new["rotation"] = dict(el["rotation"], origin=[r(v) for v in el["rotation"]["origin"]])
            if el.get("shade") is False:
                new["shade"] = False
            new["faces"] = {}
            for side, face in el["faces"].items():
                t = face["uv"]
                if t[0] == "sub":
                    px, py = self.atlas.slots[t[1]][:2]
                    u = [px + t[2], py + t[3], px + t[4], py + t[5]]
                else:
                    whole = t[1].startswith("=")
                    px, py, pw, ph = self.atlas.slots[t[1].lstrip("=")]
                    if not whole:
                        pw, ph = max(1, min(pw, int(round(t[2] * K)))), max(1, min(ph, int(round(t[3] * K))))
                    u = [px, py, px + pw, py + ph]
                if face.get("flip"):
                    u = [u[2], u[1], u[0], u[3]]
                made = {"uv": [round(v * s, 5) for v in u], "texture": "#0"}
                if "rotation" in face:
                    made["rotation"] = face["rotation"]
                new["faces"][side] = made
            out.append(new)
        return out


def guard(g, name, half, y0, y1, z_front, z_back, mat, bar=0.25, wall=0.3):
    """A trigger guard: a bar along the bottom, an upright at the front rounded into it; the grip closes it behind."""
    g.rows(name, half, y0, y1,
           [(y0, z_front + 0.45), (y0 + 0.35, z_front + 0.05), (y1, z_front)],
           [(y0, z_back), (y0 + bar, z_back), (y0 + bar, z_front + wall + 0.05), (y1, z_front + wall)], mat, step=0.0625)


def trigger(g, half, y0, y1, z, mat):
    """A trigger: a blade hung from the top, curving forward to its tip."""
    f = lin([(y0, z + 0.28), (y0 + (y1 - y0) * 0.4, z), (y1, z + 0.08)])
    g.rows("trigger", half, y0, y1, f, lambda y: f(y) + 0.22, mat, step=0.0625)


def slots(c, za, zb, ya, yb, pitch=0.44, cut=0.2):
    """The slots of an accessory rail, across it."""
    z = za + 0.1
    while z + cut < zb:
        c.recess(z, z + cut, ya, yb, (20, 20, 24))
        z += pitch


# ---------------------------------------------------------------- the pistol

def pistol(atlas, back=0.0, flash=False):
    """A 9 mm service pistol: a steel slide with its serrations, port and three-dot sights on a polymer frame with a rail under the
    muzzle, a stippled grip raked back, the magazine's floor plate under it."""
    g = Gun(atlas, {
        "slide": M(f_steel((54, 60, 76)), True, 0.3), "bright": M(f_steel((172, 176, 186), 12, 6), True),
        "frame": M(f_poly((46, 47, 53))), "grip": M(f_poly((38, 39, 45))), "steel": M(f_steel((50, 52, 60)), True, 0.2),
        "dark": M(f_flat((12, 12, 14)))})
    s = back
    g.tube("barrel", 0.3, 4.85, 12.6, "bright")
    g.muzzle(0.2, 4.85)
    g.tube("guide", 0.15, 5.03, 6.2, "steel", y=9.12)

    def frame(c):
        slots(c, 6.6, 9.4, 7.75, 8.1, 0.9, 0.3)
        c.groove_h(9.6, 11.2, 8.3)
        c.plate(11.25, 12.05, 8.36, 8.62)
        c.pin(12.9, 8.18, 0.1)
        c.pin(13.65, 8.6, 0.09)
        c.pin(16.5, 8.3, 0.1)
        c.text(6.55, 8.74, "AB1984" if c.right else "MOD 9")
    g.profile("frame", 0.62, 6.0, 17.6, 8.85, [(6.0, 8.3), (6.4, 7.75), (14.2, 7.75), (14.2, 7.3), (17.0, 7.3), (17.6, 8.45)], "frame", frame)
    guard(g, "guard", 0.5, 6.15, 7.75, 10.55, 14.3, "frame")
    trigger(g, 0.13, 6.7, 7.75, 12.75, "steel")

    def grip(c):
        c.stipple(-99, 99, 3.9, 7.0, 0.25)
        c.inset(-99, 99, 3.9, 7.0, 0.25, 0)
        c.pin(14.9, 7.32, 0.17)
    g.rows("grip", 0.64, 3.45, 7.75, [(3.45, 15.55), (6.9, 14.2), (7.3, 14.05), (7.75, 14.2)], [(3.45, 18.6), (5.5, 18.05), (7.2, 17.5), (7.75, 17.35)], "grip", grip)
    g.rows("floor", 0.68, 3.1, 3.45, [(3.1, 15.3), (3.45, 15.4)], [(3.1, 18.85), (3.45, 18.7)], "frame")

    def slide(c):
        c.groove_h(5.4 + s, 17.2 + s, 9.05)
        c.serrate(5.7 + s, 7.3 + s, 9.15, 10.12, 0.2, 0.35)
        c.serrate(14.6 + s, 16.9 + s, 9.15, 10.12, 0.2, 0.35)
        if c.right:
            c.recess(10.6 + s, 13.3 + s, 9.5, 10.2, (16, 16, 20))
            c.plate(10.75 + s, 13.15 + s, 9.58, 10.1, (168, 172, 182))
            c.plate(13.4 + s, 14.3 + s, 9.5, 9.66)
            c.text(8.0 + s, 9.82, "9X19")
        else:
            c.text(7.9 + s, 9.9, "A&B  P9")
    g.profile("slide", 0.66, 5.0 + s, 17.25 + s, 10.2, [(5.0 + s, 9.25), (5.4 + s, 8.85), (17.25 + s, 8.85)], "slide", slide)

    def top(c):
        c.serrate(5.2 + s, 17.1 + s, 7.86, 8.14, 0.13)
        c.recess(10.6 + s, 13.3 + s, 8.0, 8.42, (16, 16, 20))
        c.plate(10.75 + s, 13.15 + s, 8.02, 8.4, (168, 172, 182))
    g.deck("slidetop", 0.42, 10.2, 10.45, 5.0 + s, 17.25 + s, "slide", top)
    g.chamfer(8.66, 10.45, 0.24, 5.0 + s, 17.25 + s, "slide", True)
    g.chamfer(7.34, 10.45, 0.24, 5.0 + s, 17.25 + s, "slide", False)
    g.b(0.6, 8.9, 10.15, 17.25 + s, 17.32 + s, "frame")
    # three-dot sights, and the slide stop on the left
    g.b(0.11, 10.45, 10.8, 5.5 + s, 6.15 + s, "steel", {"south": "=dot"})
    for x in (7.62, 8.38):
        g.b(0.17, 10.45, 10.8, 16.25 + s, 16.9 + s, "steel", {"south": "=dot"}, x=x)
    g.b(0.56, 10.45, 10.55, 16.25 + s, 16.9 + s, "steel")
    g.side(False, 8.62, 8.74, 8.5, 8.72, 12.4, 14.3, "steel")
    g.side(False, 8.62, 8.84, 8.56, 8.78, 13.9, 14.3, "steel")
    if flash:
        g.flash(4.85, 0.8)
    return g


# ---------------------------------------------------------------- the submachine gun

def smg(atlas, back=0.0, flash=False):
    """A 9 mm submachine gun: a round receiver over a pressed-steel body, the cocking tube and its handle over a fat ribbed handguard,
    a ring round the foresight and a drum for the backsight, a long curved magazine, a polymer trigger housing and a fixed stock."""
    g = Gun(atlas, {
        "recv": M(f_steel((70, 73, 80)), True, 0.22), "poly": M(f_poly((42, 43, 49))), "steel": M(f_steel((52, 54, 62)), True, 0.2),
        "barrel": M(f_steel((56, 60, 74)), True, 0.15), "mag": M(f_steel((62, 65, 72)), True, 0.3), "rubber": M(f_rubber((30, 30, 33))),
        "bright": M(f_steel((170, 174, 184), 12, 6), True), "dark": M(f_flat((12, 12, 14)))}, bore=9.72)
    bore = g.bore_y
    g.tube("barrel", 0.27, -9.0, -4.0, "barrel")
    g.tube("lugs", 0.35, -8.9, -8.35, "barrel", lambda c: (c.groove_v(-8.75, 0, 99), c.groove_v(-8.5, 0, 99)))
    g.muzzle(0.19, -9.0)
    # the cocking tube over the barrel, the foresight in its ring at the front of it, the handle on the left
    g.tube("cock", 0.3, -5.2, 4.1, "recv", lambda c: c.recess(-3.7, 2.6, 10.25, 10.38, (14, 14, 18)), y=10.32)
    g.tube("cockcap", 0.34, -5.4, -5.2, "steel", y=10.32)
    g.side(False, 8.25, 8.95, 10.2, 10.44, -2.95, -2.6, "steel")
    g.side(False, 8.85, 9.2, 10.12, 10.52, -3.05, -2.5, "poly")
    g.profile("fsight", 0.26, -5.1, -4.3, 10.75, [(-5.1, 10.5), (-4.3, 10.5)], "steel")
    g.loop((8, 10.98, -4.7), 0.34, 0.1, 0.6, "steel", "z")
    g.b(0.05, 10.72, 11.0, -4.8, -4.6, "bright")

    def ribs(c):
        z = -3.6
        while z < 3.7:
            c.groove_v(z, 0, 99)
            z += 0.46
    g.tube("guard_f", 0.86, -4.0, 4.0, "poly", ribs, y=9.3)
    g.tube("guard_c", 0.6, -4.3, -4.0, "steel", y=9.4)

    def recv(c):
        c.groove_h(4.4, 17.8, 9.7)
        c.groove_h(6.0, 17.8, 8.95)
        c.pin(10.7, 8.62, 0.13)
        c.pin(17.6, 8.62, 0.13)
        c.plate(5.95, 9.15, 8.3, 8.9)
        if c.right:
            c.recess(6.4, 9.7, 9.2, 10.0, (16, 16, 20))
            c.plate(6.6, 9.3, 9.32, 9.9, (166, 170, 180))
        else:
            c.text(10.6, 9.5, "A&B SMG-9")
            c.text(10.6, 9.1, "KAL 9MM X 19")
    g.profile("recv", 0.6, 4.0, 18.2, 10.1, [(4.0, 8.55), (5.8, 8.55), (5.8, 8.3), (18.2, 8.3)], "recv", recv)
    g.tube("rtube", 0.44, 4.0, 18.3, "recv", lambda c: c.groove_v(15.2, 0, 99), y=10.2)
    g.tube("rcap", 0.52, 18.1, 18.55, "steel", y=10.15)
    # the drum of the backsight on its base
    g.b(0.42, 10.6, 10.72, 15.5, 16.9, "steel")
    g.column(8, 16.2, 0.4, 10.72, 11.12, "steel")
    g.b(0.07, 10.72, 11.2, 16.58, 16.64, "steel", {"south": "=peep"})

    g.profile("well", 0.54, 5.9, 9.2, 8.3, [(5.9, 7.35), (9.2, 7.1)], "recv", lambda c: c.groove_h(6.0, 9.1, 8.0))

    def mag(c):
        for off in (0.55, 1.25, 1.95):
            c.along(off)
        c.groove_h(-99, 99, 6.6, -18, 0.05)
    curve = lambda y: 6.3 - 0.04 * (7.3 - y) ** 2
    g.rows("mag", 0.42, 1.0, 7.3, curve, lambda y: curve(y) + 2.5, "mag", mag)
    g.rows("magfloor", 0.48, 0.72, 1.0, lambda y: curve(y) - 0.12, lambda y: curve(y) + 2.62, "steel")
    g.rows("magcatch", 0.16, 6.7, 7.2, [(6.7, 9.35), (7.2, 9.25)], [(6.7, 9.75), (7.2, 9.6)], "steel")

    def house(c):
        c.pin(11.8, 8.0, 0.11)
        c.pin(17.9, 7.4, 0.11)
        c.groove_h(12.4, 18.2, 7.3)
        if not c.right:
            c.pin(16.0, 7.78, 0.2)
            c.dot(14.6, 8.0, 0.1, (236, 236, 228))
            c.dot(14.6, 7.55, 0.1, (200, 36, 32))
            c.dot(14.3, 7.55, 0.1, (200, 36, 32))
    g.profile("house", 0.66, 10.4, 18.4, 8.3, [(10.4, 7.9), (11.2, 7.0), (18.4, 7.0)], "poly", house)
    g.side(False, 8.66, 8.8, 7.68, 7.88, 15.9, 17.2, "steel")
    guard(g, "guard", 0.2, 5.85, 7.0, 11.8, 15.95, "poly")
    trigger(g, 0.11, 6.0, 7.0, 13.6, "steel")

    def grip(c):
        for y in (3.7, 4.4, 5.1, 5.8):
            c.groove_h(-99, 99, y, -20, 0.2)
        c.stipple(-99, 99, 3.2, 6.4, 0.3, 5)
    g.rows("grip", 0.62, 2.9, 7.0, [(2.9, 16.9), (6.5, 15.6), (7.0, 15.75)], [(2.9, 19.3), (5.5, 18.6), (7.0, 18.4)], "poly", grip)

    def stock(c):
        c.inset(20.4, 28.8, -99, 99, 0.45)
        c.recess(27.5, 28.5, 8.9, 9.4, (12, 12, 14))
        c.pin(19.2, 9.4, 0.14)
    g.profile("stock", 0.58, 18.4, 29.6, [(18.4, 10.5), (20.0, 10.4), (29.6, 10.2)], [(18.4, 8.3), (20.5, 8.3), (27.5, 6.1), (29.6, 5.9)], "poly", stock)

    def pad(c):
        for y in (6.6, 7.4, 8.2, 9.0, 9.8):
            c.groove_h(-99, 99, y)
    g.profile("pad", 0.62, 29.6, 30.25, 10.25, 5.85, "rubber", pad)
    if flash:
        g.flash(-9.0, 0.85)
    return g


# ---------------------------------------------------------------- the carbine

def carbine(atlas, back=0.0, flash=False):
    """A 5.56 mm carbine: a slotted flash hider, the foresight on its frame, a round ribbed handguard, a flat-topped receiver with a
    rail and a folding backsight, the lower with its magazine well, a straight-then-curved magazine, and a stock sliding on its tube."""
    g = Gun(atlas, {
        "alu": M(f_flat((60, 62, 70), 5), True, 0.14), "poly": M(f_poly((42, 43, 49))), "steel": M(f_steel((54, 57, 66)), True, 0.2),
        "barrel": M(f_steel((50, 53, 62)), True, 0.12), "mag": M(f_steel((98, 100, 108), 7, 4), True, 0.2), "rubber": M(f_rubber((30, 30, 33))),
        "bright": M(f_steel((170, 174, 184), 12, 6), True), "dark": M(f_flat((12, 12, 14)))}, bore=9.4)

    def hider(c):
        c.recess(-14.8, -13.95, 9.3, 9.5, (10, 10, 12))
    g.tube("hider", 0.36, -15.0, -13.5, "steel", hider)
    g.tube("washer", 0.3, -13.5, -13.3, "bright")
    g.muzzle(0.2, -15.0)
    g.tube("barrel", 0.27, -13.3, -7.5, "barrel")
    # the foresight: a collar on the barrel, two legs up to the housing, the post between its ears, the bayonet lug under
    g.tube("fsb", 0.4, -8.9, -7.7, "steel")
    g.seg(-8.82, 9.7, -8.48, 10.52, 0.22, 0.2, "steel")
    g.seg(-7.78, 9.7, -8.12, 10.52, 0.22, 0.2, "steel")
    g.b(0.26, 10.45, 10.65, -8.6, -8.0, "steel")
    for x in (7.76, 8.24):
        g.b(0.05, 10.65, 11.02, -8.55, -8.05, "steel", x=x)
    g.b(0.045, 10.65, 10.92, -8.36, -8.24, "bright")
    g.b(0.12, 8.75, 9.02, -8.7, -8.0, "steel")

    def ribs(c):
        z = -7.2
        while z < 3.0:
            c.groove_v(z, 0, 99)
            z += 0.5
        z = -6.7
        while z < 2.8:
            c.hole(z, 9.35, 0.11)
            z += 1.5
    g.tube("hand", 0.84, -7.5, 3.2, "poly", ribs, y=9.35)
    g.tube("handcap", 0.66, -7.68, -7.5, "steel", y=9.38)
    g.tube("delta", 0.92, 3.2, 3.75, "poly", lambda c: [c.groove_v(z, 0, 99) for z in (3.35, 3.5, 3.65)], y=9.38)
    g.tube("nut", 0.62, 3.75, 4.0, "steel", y=9.4)

    def upper(c):
        c.groove_h(4.2, 15.5, 9.82)
        if c.right:
            c.plate(7.3, 10.7, 8.92, 9.72)
            c.groove_h(7.3, 10.7, 9.0)
            c.pin(9.0, 9.56, 0.07)
            c.text(12.0, 9.0, "5.56")
        else:
            c.text(5.2, 9.6, "A&B DEFENSE")
            c.text(5.2, 9.2, "CAL 5.56MM")
    g.profile("upper", 0.62, 4.0, 15.7, 10.1, 8.6, "alu", upper)
    g.deck("rail", 0.34, 10.1, 10.36, 4.0, 13.4, "alu", lambda c: slots(c, 4.0, 13.4, 0, 99), lambda c: slots(c, 4.0, 13.4, 10.2, 10.36))
    g.chamfer(8.62, 10.1, 0.2, 4.0, 15.7, "alu", True)
    g.chamfer(7.38, 10.1, 0.2, 4.0, 15.7, "alu", False)
    # brass deflector and forward assist on the right, the bolt catch on the left
    g.side(True, 8.62, 8.92, 9.0, 9.7, 10.9, 11.45, "alu")
    g.side(True, 8.62, 9.0, 9.3, 9.72, 12.55, 13.2, "alu")
    g.side(True, 8.9, 9.14, 9.36, 9.66, 12.9, 13.5, "steel")
    g.side(False, 8.62, 8.76, 8.45, 9.3, 10.8, 11.4, "steel")
    # the folding backsight and the charging handle
    g.b(0.34, 10.36, 10.52, 13.5, 15.5, "steel")
    for x in (7.72, 8.28):
        g.b(0.06, 10.52, 11.0, 14.2, 14.9, "steel", x=x)
    g.b(0.17, 10.52, 10.98, 14.5, 14.6, "steel", {"south": "=peep"})
    g.side(True, 8.34, 8.62, 10.6, 10.9, 14.35, 14.75, "steel")
    g.b(0.52, 9.82, 10.06, 15.7, 16.0, "steel")
    g.side(False, 8.52, 8.8, 9.82, 10.06, 15.45, 16.0, "steel")

    def lower(c):
        c.groove_v(8.85, 6.5, 8.5)
        c.pin(5.95, 8.28, 0.14)
        c.pin(15.3, 8.28, 0.14)
        c.pin(12.2, 7.72, 0.09)
        c.pin(13.3, 7.98, 0.09)
        if c.right:
            c.pin(9.7, 7.95, 0.2)
            c.text(10.6, 8.5, "AB 0431")
        else:
            c.pin(13.95, 8.02, 0.17)
            c.text(12.3, 8.5, "SAFE")
            c.text(14.5, 8.5, "AUTO")
    g.profile("lower", 0.64, 5.3, 16.6, 8.6, [(5.3, 6.45), (8.7, 6.35), (8.7, 7.3), (16.6, 7.3)], "alu", lower)
    g.profile("tower", 0.5, 15.7, 16.6, 10.0, 8.6, "alu")
    g.side(False, 8.64, 8.78, 7.92, 8.1, 13.2, 14.05, "steel")

    def mag(c):
        c.along(0.6)
        c.along(1.9)
        c.groove_h(-99, 99, 5.1, -16, 0.05)
    curve = lambda y: 5.78 - 0.09 * max(0.0, 5.2 - y) ** 2
    g.rows("mag", 0.42, 3.0, 6.6, curve, lambda y: curve(y) + 2.5, "mag", mag)
    g.rows("magfloor", 0.47, 2.78, 3.0, lambda y: curve(y) - 0.1, lambda y: curve(y) + 2.6, "steel")
    g.b(0.2, 6.32, 6.5, 8.7, 13.5, "alu")
    trigger(g, 0.1, 6.55, 7.3, 11.6, "steel")

    def grip(c):
        c.serrate(-99, 99, 3.6, 6.9, 0.2, 0.0, 0.3)
        c.inset(-99, 99, 3.6, 6.9, 0.3, 0)
    g.rows("grip", 0.6, 3.3, 7.3, [(3.3, 14.9), (5.6, 14.05), (6.0, 13.85), (6.3, 14.0), (7.3, 13.5)], [(3.3, 17.1), (7.3, 15.9)], "poly", grip)
    # the buffer tube with its castle nut, and the stock on it
    g.tube("buffer", 0.4, 16.6, 25.6, "alu")
    g.tube("castle", 0.55, 16.6, 17.1, "steel", lambda c: [c.recess(z, z + 0.12, 0, 99, (10, 10, 12)) for z in (16.7, 16.9)])

    def stock(c):
        for i in range(6):
            c.recess(21.1 + i * 1.3, 22.05 + i * 1.3, 9.05, 9.75)
        c.recess(27.2, 28.5, 7.9, 8.4, (10, 10, 12))
        c.recess(26.2, 27.4, 6.6, 7.0, (10, 10, 12))
        c.groove_h(20.8, 29.0, 8.9)
    g.profile("stock", 0.56, 20.6, 29.2, 10.0, [(20.6, 8.75), (24.8, 8.75), (27.2, 6.2), (29.2, 6.2)], "poly", stock)
    g.profile("latch", 0.3, 21.0, 24.2, 8.75, [(21.0, 8.45), (24.2, 8.25)], "poly")

    def pad(c):
        for y in (6.8, 7.6, 8.4, 9.2):
            c.groove_h(-99, 99, y)
    g.profile("pad", 0.6, 29.2, 29.7, 10.05, 6.15, "rubber", pad)
    if flash:
        g.flash(-15.0)
    return g


# ---------------------------------------------------------------- the assault rifle

def assault_rifle(atlas, back=0.0, flash=False):
    """A 7.62 mm assault rifle: a pressed-steel receiver with its rivets under a ribbed cover, the gas tube over the barrel, lacquered
    plywood for the handguards and the stock, a red-brown grip, the long curved magazine and the selector lever down the right side."""
    g = Gun(atlas, {
        "recv": M(f_steel((58, 61, 67)), True, 0.28), "steel": M(f_steel((54, 57, 64)), True, 0.25), "barrel": M(f_steel((48, 51, 60)), True, 0.2),
        "wood": M(f_laminate((176, 98, 44)), True), "bake": M(f_poly((126, 54, 30)), True), "mag": M(f_steel((56, 60, 70)), True, 0.35),
        "bright": M(f_steel((170, 174, 184), 12, 6), True), "dark": M(f_flat((12, 12, 14)))}, bore=9.5)
    b = back
    g.tube("brake", 0.36, -15.0, -14.2, "steel", lambda c: c.recess(-14.9, -14.45, 9.42, 9.58, (10, 10, 12)))
    g.muzzle(0.2, -15.0)
    g.tube("barrel", 0.27, -14.2, -3.8, "barrel")
    g.tube("rod", 0.09, -14.6, -4.5, "bright", y=8.98)
    # the foresight on its collar, between two ears
    g.tube("fsc", 0.4, -13.1, -12.1, "steel")
    g.rows("tower", 0.2, 9.8, 10.6, [(9.8, -13.0), (10.6, -12.82)], [(9.8, -12.15), (10.6, -12.42)], "steel")
    for x in (7.68, 8.32):
        g.b(0.06, 10.6, 11.15, -12.85, -12.4, "steel", x=x)
    g.b(0.045, 10.6, 11.0, -12.68, -12.56, "bright")
    # the gas block leaning forward off the barrel, and the tube back from it
    g.tube("gasb", 0.42, -7.9, -6.9, "steel")
    g.rows("gasr", 0.3, 9.75, 10.75, [(9.75, -7.9), (10.75, -7.15)], -6.9, "steel")
    g.tube("gas", 0.3, -6.95, -3.9, "steel", y=10.42)
    g.tube("upperhg", 0.54, -3.9, 2.0, "wood", lambda c: c.recess(-2.9, -0.9, 10.36, 10.48, (40, 22, 12)), y=10.4)
    g.profile("ferrule", 0.84, -4.65, -4.25, 10.0, 8.7, "steel")
    g.profile("lowerhg", 0.8, -4.25, 3.2, 9.85, [(-4.25, 8.8), (-3.6, 8.38), (2.4, 8.38), (3.2, 8.55)], "wood")
    g.profile("swell", 0.93, -3.2, 1.8, [(-3.2, 9.15), (-2.6, 9.45), (1.2, 9.45), (1.8, 9.15)], [(-3.2, 8.95), (-2.6, 8.62), (1.2, 8.62), (1.8, 8.95)], "wood")
    # the backsight: its block, the leaf lying back along it, the slide on the leaf
    g.profile("rsb", 0.46, 2.0, 4.4, [(2.0, 10.7), (2.6, 10.9), (4.4, 10.9)], 9.85, "steel", lambda c: c.pin(2.7, 10.4, 0.12))
    g.profile("leaf", 0.2, 2.4, 5.6, [(2.4, 11.0), (5.6, 11.12)], [(2.4, 10.9), (5.6, 11.0)], "steel")
    g.b(0.3, 10.9, 11.14, 3.8, 4.3, "steel")
    for x in (7.8, 8.2):
        g.b(0.08, 11.05, 11.3, 5.35, 5.6, "steel", x=x)

    def recv(c):
        c.recess(6.6, 8.7, 8.7, 9.35)
        for z, y in ((3.8, 9.6), (3.8, 8.7), (4.9, 9.6), (4.9, 8.7), (17.3, 9.35), (17.3, 8.55)):
            c.pin(z, y, 0.11)
        for z in (10.9, 12.0, 13.1, 14.3):
            c.pin(z, 8.25, 0.07)
        c.pin(11.6, 9.05, 0.09)
        c.pin(12.7, 8.85, 0.09)
        c.pin(13.5, 9.3, 0.09)
        if c.right:
            c.text(15.7, 9.85, "A")
            c.text(15.7, 9.3, "1")
        else:
            c.text(5.9, 9.75, "A&B  7.62 X 39")
            c.text(9.4, 8.55, "1974 AB 0431")
    g.profile("recv", 0.68, 3.2, 18.2, [(3.2, 10.05), (17.4, 10.05), (18.2, 9.6)], [(3.2, 8.3), (5.6, 8.05), (18.2, 8.05)], "recv", recv)

    def cover(c):
        for z in (7.3, 9.1, 10.9, 12.7, 14.5, 16.3):
            c.rib_v(z, 10.05, 10.42)
        if c.right:
            c.recess(5.9, 11.9, 10.05, 10.3, (14, 14, 18))
            c.plate(6.2 + 3 * b, 10.4 + 3 * b if b else 11.7, 10.08, 10.27, (160, 164, 174))
    g.profile("cover", 0.56, 5.4, 17.9, [(5.4, 10.3), (6.2, 10.42), (16.8, 10.42), (17.9, 10.2)], 10.05, "recv", cover)
    g.deck("covertop", 0.36, 10.42, 10.62, 6.2, 16.8, "recv", lambda c: [c.rib_v(z, 0, 99) for z in (7.3, 9.1, 10.9, 12.7, 14.5, 16.3)])
    g.chamfer(8.56, 10.62, 0.2, 6.2, 16.8, "recv", True)
    g.chamfer(7.44, 10.62, 0.2, 6.2, 16.8, "recv", False)
    # the bolt handle, and the long selector lever with its finger piece
    g.side(True, 8.56, 9.35, 10.06, 10.3, 6.9 + 3 * b, 7.45 + 3 * b, "bright")
    g.side(True, 9.2, 9.6, 10.0, 10.36, 6.8 + 3 * b, 7.55 + 3 * b, "bright")
    g.side(True, 8.68, 8.76, 9.12, 9.42, 10.6, 15.3, "steel")
    g.side(True, 8.68, 8.84, 9.25, 9.85, 14.85, 15.45, "steel")
    g.side(True, 8.68, 9.08, 9.12, 9.26, 10.6, 11.25, "steel")

    def mag(c):
        for off in (0.7, 1.55, 2.4):
            c.along(off)
        for y in (2.6, 5.0, 7.2):
            c.groove_h(-99, 99, y, -14, 0.05)
    curve = lambda y: 6.4 - 0.036 * (8.05 - y) ** 2
    g.rows("mag", 0.5, 0.6, 8.05, curve, lambda y: curve(y) + 3.1, "mag", mag)
    g.rows("magfloor", 0.55, 0.36, 0.6, lambda y: curve(y) - 0.1, lambda y: curve(y) + 3.2, "steel")
    g.rows("magcatch", 0.16, 6.9, 8.05, [(6.9, 9.95), (8.05, 9.65)], [(6.9, 10.17), (8.05, 9.87)], "steel")
    guard(g, "guard", 0.22, 6.5, 8.05, 10.3, 14.95, "steel", 0.2, 0.25)
    trigger(g, 0.1, 6.95, 8.05, 12.9, "steel")

    def grip(c):
        c.checker(-99, 99, 4.2, 7.3, 4, 0.3)
        c.inset(-99, 99, 4.2, 7.3, 0.3, 0)
        c.screw(16.9, 3.9, 0.12)
    g.rows("grip", 0.56, 3.6, 8.05, [(3.6, 16.1), (7.3, 14.9), (8.05, 14.9)], [(3.6, 18.1), (7.6, 17.2), (8.05, 17.0)], "bake", grip)

    def stock(c):
        c.screw(18.9, 9.3, 0.13)
        c.plate(26.6, 27.8, 6.75, 7.0, (60, 63, 70))
    g.profile("stock", 0.6, 18.2, 29.4, [(18.2, 9.6), (19.4, 9.95), (29.4, 9.8)], [(18.2, 8.05), (19.5, 8.0), (29.4, 5.9)], "wood", stock)
    g.profile("plate", 0.63, 29.4, 29.75, 9.85, 5.85, "steel", lambda c: (c.screw(29.57, 9.2, 0.1), c.screw(29.57, 6.5, 0.1)))
    g.loop((8, 6.35, 27.2), 0.3, 0.08, 0.1, "steel", "x")
    if flash:
        g.flash(-15.0)
    return g


# ---------------------------------------------------------------- the sniper rifle

def sniper_rifle(atlas, back=0.0, flash=False):
    """A .308 bolt-action in a chassis: a heavy fluted barrel with a brake, floating over a slotted fore-end with its bipod folded
    under; a round action with the bolt handle turned down; a box magazine; a thumbhole butt with a cheek piece and a thick pad;
    and over it all a telescope in two rings, with its turrets and its coated glass."""
    g = Gun(atlas, {
        "stock": M(f_poly((84, 94, 62))), "black": M(f_poly((40, 41, 47))), "barrel": M(f_steel((50, 53, 60), 7, 4), True, 0.1),
        "recv": M(f_steel((58, 61, 70)), True, 0.18), "scope": M(f_flat((36, 37, 43), 4), True, 0.08), "knob": M(f_knurl((40, 41, 47))),
        "steel": M(f_steel((60, 63, 70)), True, 0.2), "bolt": M(f_steel((176, 180, 190), 12, 6), True), "rubber": M(f_rubber((30, 30, 33))),
        "dark": M(f_flat((12, 12, 14)))})
    b = back

    def brake(c):
        for z in (-14.75, -14.25, -13.75):
            c.recess(z, z + 0.3, 0, 99, (10, 10, 12))
    g.tube("brake", 0.46, -15.0, -13.2, "steel", brake)
    g.muzzle(0.2, -15.0)
    g.tube("barrel", 0.34, -13.2, 4.2, "barrel", lambda c: c.recess(-11.6, 1.2, BORE - 0.05, BORE + 0.05))

    def fore(c):
        for z in (-4.3, -2.7, -1.1, 0.5, 2.1):
            c.recess(z, z + 1.1, 8.75, 9.05, (16, 17, 14))
        c.screw(4.6, 8.7, 0.12)
        c.screw(5.4, 9.1, 0.1)
    g.profile("fore", 0.72, -5.4, 6.0, 9.45, [(-5.4, 8.75), (-4.8, 8.25), (6.0, 8.1)], "stock", fore)
    # the bipod, folded forward under the fore-end
    g.b(0.5, 7.8, 8.25, -4.6, -3.6, "steel")
    for x in (7.42, 8.58):
        g.tube("leg", 0.13, -11.2, -4.2, "steel", y=7.8, x=x)
        g.tube("foot", 0.2, -11.75, -11.2, "rubber", y=7.8, x=x)

    def action(c):
        if c.right:
            c.recess(7.2, 10.5, BORE - 0.14, BORE + 0.14, (14, 14, 18))
        else:
            c.text(9.2, BORE + 0.16, "308")
    g.tube("action", 0.55, 4.2, 14.8, "recv", action)

    def mid(c):
        c.groove_v(7.2, 7.8, 8.6)
        c.groove_v(10.95, 7.8, 8.6)
        c.screw(6.6, 8.9, 0.12)
        c.screw(14.4, 8.7, 0.12)
        c.text(8.0, 9.15, "MATCH" if c.right else "A&B .308 LR")
    g.profile("mid", 0.7, 6.0, 15.2, 9.5, [(6.0, 8.1), (7.0, 7.75), (11.2, 7.75), (11.2, 8.0), (15.2, 8.0)], "stock", mid)
    g.rows("mag", 0.46, 6.7, 7.75, [(6.7, 7.4), (7.75, 7.25)], [(6.7, 10.75), (7.75, 10.9)], "steel", lambda c: c.along(1.6))
    g.rows("magfloor", 0.5, 6.5, 6.7, 7.3, 10.85, "black")
    guard(g, "guard", 0.2, 6.75, 8.0, 11.35, 15.05, "black", 0.2, 0.25)
    trigger(g, 0.1, 7.1, 8.0, 13.4, "bolt")

    g.rows("grip", 0.62, 4.9, 8.0, [(4.9, 16.1), (8.0, 15.0)], [(4.9, 18.3), (8.0, 17.6)], "black", lambda c: c.stipple(-99, 99, 5.1, 7.7, 0.25))

    def butt(c):
        c.inset(22.6, 28.9, -99, 99, 0.5)
        c.pin(22.9, 9.2, 0.2)
        c.pin(26.5, 9.2, 0.2)
        c.pin(27.8, 6.3, 0.14)
    g.profile("butt", 0.66, 17.4, 29.5, 9.75, [(17.4, 8.7), (20.6, 8.7), (21.6, 5.7), (29.5, 5.7)], "stock", butt)
    g.profile("strut", 0.6, 17.8, 21.8, [(17.8, 5.6), (21.8, 6.3)], [(17.8, 4.9), (21.8, 5.7)], "stock")
    g.profile("cheek", 0.52, 21.8, 27.6, [(21.8, 10.4), (22.4, 10.55), (27.0, 10.55), (27.6, 10.4)], 9.75, "black")

    def pad(c):
        for z in (29.72, 29.94):
            c.groove_v(z, 0, 99)
    g.profile("pad", 0.68, 29.5, 30.3, 9.8, 5.65, "rubber", pad)
    # the bolt: its shroud behind the action, the handle with its ball, and the bright body of it when it is drawn
    g.tube("shroud", 0.34, 14.8 + 3 * b, 15.7 + 3 * b, "steel")
    if b > 0:
        g.tube("boltbody", 0.3, 14.8, 14.8 + 3 * b, "bolt")
        g.side(True, 8.4, 9.45, 10.05, 10.33, 13.3 + 3 * b, 13.8 + 3 * b, "steel")
        g.sphere(9.7, 10.5, 13.55 + 3 * b, 0.32, "black", 5)
    else:
        g.side(True, 8.5, 9.5, 9.2, 9.48, 13.3, 13.8, "steel")
        g.sphere(9.72, 8.95, 13.55, 0.32, "black", 5)
    # the telescope
    sy = 11.5
    g.deck("rail", 0.3, 10.36, 10.6, 4.6, 14.4, "recv", lambda c: slots(c, 4.6, 14.4, 0, 99), lambda c: slots(c, 4.6, 14.4, 10.45, 10.6))
    for z in (5.6, 12.0):
        g.b(0.32, 10.6, 10.98, z - 0.35, z + 0.35, "scope")
        g.loop((8, sy, z), 0.56, 0.14, 0.7, "scope", "z")
        g.side(True, 8.56, 8.74, 10.72, 10.92, z - 0.12, z + 0.12, "bolt")
    g.tube("sc_main", 0.48, 3.2, 14.2, "scope", y=sy)
    g.tube("sc_taper", 0.62, 2.2, 3.2, "scope", y=sy)
    g.tube("sc_bell", 0.78, -1.0, 2.2, "scope", lambda c: c.groove_v(-0.6, 0, 99), y=sy)
    g.box((8 - 0.66, sy - 0.66, -1.03), (8 + 0.66, sy + 0.66, -1.0), "dark", {"north": "=lens"}, skip=("south", "east", "west", "up", "down"))
    g.tube("sc_neck", 0.56, 14.2, 14.7, "scope", y=sy)
    g.tube("sc_eye", 0.66, 14.7, 17.0, "scope", lambda c: [c.groove_v(z, 0, 99) for z in (16.2, 16.4, 16.6)], y=sy)
    g.box((8 - 0.56, sy - 0.56, 17.0), (8 + 0.56, sy + 0.56, 17.03), "dark", {"south": "=lens"}, skip=("north", "east", "west", "up", "down"))
    g.b(0.56, sy - 0.48, sy + 0.5, 8.2, 9.6, "scope")
    g.column(8, 8.9, 0.42, sy + 0.5, sy + 1.12, "knob")
    g.b(0.3, sy + 1.12, sy + 1.2, 8.6, 9.2, "scope")
    g.side(True, 8.56, 9.2, sy - 0.26, sy + 0.26, 8.64, 9.16, "knob")
    g.side(False, 8.56, 9.05, sy - 0.3, sy + 0.3, 8.6, 9.2, "knob")
    if flash:
        g.flash(-15.0)
    return g


# ---------------------------------------------------------------- the sawn-off

def sawn_off(atlas, opened=False, flash=False):
    """A side-by-side 12-bore cut off a hand's breadth in front of its fore-end, the butt cut down to a grip: two barrels under a rib,
    a checkered fore-end, a colour-hardened action with its top lever and two hammers, two triggers. Broken open, the barrels hang
    from the hinge with the brass of two shells showing at the breech."""
    g = Gun(atlas, {
        "barrel": M(f_steel((50, 55, 72)), True, 0.3), "action": M(f_case(), True), "wood": M(f_wood((120, 70, 38)), True),
        "steel": M(f_steel((64, 67, 76)), True, 0.25), "brass": M(f_steel((206, 166, 76), 8, 5), True), "dark": M(f_flat((12, 12, 14)))})
    hinge = ("x", -22.5, (8.0, 8.6, 10.0)) if opened else None
    for x in (7.52, 8.48):
        g.tube("barrel", 0.46, -2.0, 10.0, "barrel", x=x, rot=hinge)
        if opened:
            g.box((x - 0.4, BORE - 0.4, 10.0), (x + 0.4, BORE + 0.4, 10.03), "brass", {"south": "=brasshead"}, rot=hinge, skip=("north", "east", "west", "up", "down"))
        else:
            g.muzzle(0.36, -2.0, x=x)
    g.b(0.13, BORE + 0.38, BORE + 0.6, -2.0, 10.0, "barrel", rot=hinge)
    g.b(0.09, BORE + 0.6, BORE + 0.86, -1.6, -1.25, "brass", rot=hinge)

    def fore(c):
        c.checker(3.1, 8.3, 8.4, 9.15)
        c.inset(3.1, 8.3, 8.4, 9.15, 0.0, 0)
        c.plate(8.75, 9.4, 8.45, 9.3, (70, 73, 82))
    g.profile("fore", 0.9, 2.0, 9.4, 9.3, [(2.0, 8.8), (2.7, 8.2), (8.8, 8.2), (9.4, 8.5)], "wood", fore, rot=hinge)

    def action(c):
        c.plate(11.3, 15.0, 8.45, 9.75)
        c.groove_h(10.2, 15.0, 10.2)
        c.pin(10.45, 8.62, 0.2)
        c.screw(11.9, 9.2, 0.13)
        c.screw(14.3, 8.7, 0.12)
        c.text(12.4, 9.5, "A&B")
    g.profile("action", 0.94, 10.0, 15.2, [(10.0, 10.45), (13.0, 10.45), (15.2, 9.9)], [(10.0, 8.3), (11.0, 8.05), (15.2, 8.05)], "action", action)
    g.profile("lever", 0.15, 12.3, 15.0, [(12.3, 10.62), (13.2, 10.62), (15.0, 10.12)], [(12.3, 10.45), (13.0, 10.45), (15.0, 9.95)], "steel")
    g.b(0.26, 10.3, 10.5, 14.5, 15.0, "steel")
    for x in (7.38, 8.62):
        f = lin([(10.2, 13.5), (11.25, 14.3)])
        g.rows("hammer", 0.13, 10.2, 11.25, f, lambda y: f(y) + (0.75 if y > 11.0 else 0.42), "steel", x=x, step=0.0625)
    guard(g, "guard", 0.2, 6.9, 8.05, 11.0, 15.0, "steel", 0.2, 0.25)
    for z, x in ((12.5, 7.9), (13.6, 8.1)):
        f = lin([(7.25, z + 0.25), (7.6, z), (8.05, z + 0.06)])
        g.rows("trig%d" % int(z), 0.08, 7.25, 8.05, f, lambda y, f=f: f(y) + 0.2, "steel", x=x, step=0.0625)

    def butt(c):
        c.checker(-99, 99, 5.2, 8.0, 4, 0.32)
        c.inset(-99, 99, 5.2, 8.0, 0.32, 0)
        c.screw(15.8, 9.2, 0.13)
    g.rows("butt", 0.68, 4.3, 9.9, [(4.3, 19.7), (5.0, 18.6), (7.0, 16.5), (8.05, 15.2), (9.9, 15.2)],
           [(4.3, 21.5), (4.8, 21.9), (6.0, 21.2), (8.0, 18.7), (9.2, 17.0), (9.9, 16.2)], "wood", butt)
    if flash:
        g.flash(-2.0, 1.3)
    return g


# name -> (builder, {variant suffix: builder arguments}, the predicates that show each variant, in the order the game tries them)
GUNS = {
    "pistol": (pistol, {"": dict(), "_empty": dict(back=1.7), "_flash": dict(back=1.2, flash=True)}, (("empty", "_empty"), ("flash", "_flash"))),
    "smg": (smg, {"": dict(), "_flash": dict(flash=True)}, (("flash", "_flash"),)),
    "carbine": (carbine, {"": dict(), "_flash": dict(flash=True)}, (("flash", "_flash"),)),
    "assault_rifle": (assault_rifle, {"": dict(), "_flash": dict(back=1.0, flash=True)}, (("flash", "_flash"),)),
    "sniper_rifle": (sniper_rifle, {"": dict(), "_open": dict(back=1.0), "_flash": dict(flash=True)}, (("open", "_open"), ("flash", "_flash"))),
    "sawn_off_shotgun": (sawn_off, {"": dict(), "_open": dict(opened=True), "_flash": dict(flash=True)}, (("open", "_open"), ("flash", "_flash"))),
}
