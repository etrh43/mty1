"""Shared by gen_looks.py: a texture sheet packed from named material patches, a box-model builder that cuts each face's UV from
the patch of its material, the materials themselves (leather, satin, wood, iron, brass, hemp, wax, glass ...), helpers for rings
and chains made of boxes (the game turns an element by 0, 22.5 or 45 degrees only), and a small software renderer that shows a
model the way the item or block would stand, for checking by eye.

Models are drawn in the cell 0..16 and face the viewer on +z (south), like a sprite; thin things are extruded along z.
The sheet is SIZE pixels square and K pixels go to one model unit. The game reads the UV of a face in 0..16 whatever the size of
the sheet, so the builder writes pixel positions divided by SIZE / 16.
"""
import json
import math
import os

import numpy as np
from PIL import Image

K = 4  # sheet pixels to one model unit
SIZE = 128
SIDES = ("north", "south", "east", "west", "up", "down")
ASSETS = "src/main/resources/assets/golfgti"


def noise(x, y, seed):
    """A number from 0 to 1 for each pixel, the same on every machine."""
    h = (x * 374761393 + y * 668265263 + seed * 2147483647) & 0xFFFFFFFF
    h = ((h ^ (h >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((h ^ (h >> 16)) & 0xFFFF) / 65535.0


def vnoise(x, y, seed, cell=4):
    """Smooth value noise, 0 to 1, for blotches and wood grain."""
    fx, fy = x / cell, y / cell
    x0, y0 = math.floor(fx), math.floor(fy)
    tx, ty = fx - x0, fy - y0
    tx, ty = tx * tx * (3 - 2 * tx), ty * ty * (3 - 2 * ty)
    a = noise(x0, y0, seed) * (1 - tx) + noise(x0 + 1, y0, seed) * tx
    b = noise(x0, y0 + 1, seed) * (1 - tx) + noise(x0 + 1, y0 + 1, seed) * tx
    return a * (1 - ty) + b * ty


def clamp(v):
    return int(max(0, min(255, round(v))))


def lerp(a, b, t):
    return tuple(a[i] + (b[i] - a[i]) * t for i in range(3))


def lit(c, d):
    return tuple(clamp(v + d) for v in c)


def put(a, x, y, c, d=0.0, alpha=255):
    if 0 <= x < a.shape[1] and 0 <= y < a.shape[0]:
        a[y, x] = [clamp(c[0] + d), clamp(c[1] + d), clamp(c[2] + d), alpha]


def blend(a, x, y, c, t):
    """Lays colour c over what is there at strength t."""
    if 0 <= x < a.shape[1] and 0 <= y < a.shape[0]:
        for i in range(3):
            a[y, x, i] = clamp(a[y, x, i] * (1 - t) + c[i] * t)
        a[y, x, 3] = 255


def dot(a, cx, cy, r, c, d=0.0):
    """A small round dot with a lit upper left and a shaded lower right: a rivet, a stud, a bolt head."""
    for y in range(int(cy - r - 1), int(cy + r + 2)):
        for x in range(int(cx - r - 1), int(cx + r + 2)):
            dd = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if dd <= r:
                put(a, x, y, c, d + 26 - 52 * ((x + 0.5 - cx + y + 0.5 - cy) / (4 * r) + 0.5) - (16 if dd > r - 0.9 else 0))


def line(a, x0, y0, x1, y1, c, d=0.0, alpha=255):
    n = int(max(abs(x1 - x0), abs(y1 - y0))) + 1
    for i in range(n + 1):
        t = i / max(1, n)
        put(a, round(x0 + (x1 - x0) * t), round(y0 + (y1 - y0) * t), c, d, alpha)


# ---------------------------------------------------------------- materials: each paints a (h, w, 4) array

def leather(a, base=(46, 30, 24), seed=21, stitch=None, crease=True, vertical=False):
    """Leather: a fine pebbled grain of pits, soft creases, a sheen across the upper part, a darker edge, optional stitching."""
    h, w = a.shape[:2]
    for y in range(h):
        t = y / max(1, h - 1)
        for x in range(w):
            n = noise(x, y, seed)
            d = (n - 0.5) * 12 + (-12 if n < 0.1 else 0) + (7 if n > 0.92 else 0)
            d += 14 * math.exp(-((t - 0.22) / 0.2) ** 2) - 12 * max(0.0, t - 0.75)
            if crease:
                u = (x if not vertical else y)
                d += 7 * math.sin(u * 0.55 + vnoise(x, y, seed + 5, 6) * 7) * (vnoise(x, y, seed + 7, 9) - 0.35)
            if y <= 0:
                d += 14
            if y >= h - 1:
                d -= 22
            put(a, x, y, base, d)
    if stitch:
        for x in range(w):
            if x % 3 != 2:
                for yy in (2, h - 3):
                    put(a, x, yy, stitch, -10 + (noise(x, yy, seed + 2) - 0.5) * 18)
                    put(a, x, yy + 1, base, -26)


def satin(a, base=(18, 16, 24), seed=22, sheen=(86, 80, 112)):
    """Satin: a smooth weave with soft diagonal bands of sheen."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            band = 0.5 + 0.5 * math.sin((x * 0.5 + y * 0.8) * 0.45 + vnoise(x, y, seed, 8) * 2.5)
            c = lerp(base, sheen, band ** 3 * 0.9)
            weave = 5 if (x + y) % 2 == 0 else -3
            put(a, x, y, c, weave + (noise(x, y, seed) - 0.5) * 5 - (14 if y >= h - 1 or x >= w - 1 else 0) + (9 if y == 0 else 0))


def cloth(a, base=(120, 30, 40), seed=23):
    """Woven cloth: a thread grid."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            thread = (6 if x % 2 == 0 else -4) + (5 if y % 2 == 0 else -3)
            put(a, x, y, base, thread + (noise(x, y, seed) - 0.5) * 8 + 8 * (vnoise(x, y, seed + 3, 7) - 0.5))


def wood(a, base=(112, 78, 46), seed=24, vertical=True, planks=0, dark=0.0):
    """Planed timber: grain running along the piece, rings and knots, a few cracks, boards divided by seams when planks > 0."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            u, v = (y, x) if vertical else (x, y)
            ring = math.sin(v * 0.8 + vnoise(u, v, seed, 18) * 9) * 0.5 + 0.5
            d = (ring - 0.5) * 26 + (noise(x, y, seed) - 0.5) * 8 + (vnoise(x, y, seed + 4, 5) - 0.5) * 16 - dark * 34
            if noise(v, u // 6, seed + 9) > 0.93:
                d -= 18
            put(a, x, y, base, d)
    if planks:
        for k in range(1, (w if vertical else h) // planks):
            for t in range(h if vertical else w):
                x, y = (k * planks, t) if vertical else (t, k * planks)
                put(a, x, y, base, -46)
                put(a, x + (1 if vertical else 0), y + (0 if vertical else 1), base, 12)
    for _ in range(2):
        kx, ky = int(noise(_, 1, seed + 11) * (w - 6)) + 3, int(noise(_, 2, seed + 12) * (h - 6)) + 3
        for yy in range(-2, 3):
            for xx in range(-2, 3):
                r = math.hypot(xx, yy * 1.4)
                if r < 2.3:
                    put(a, kx + xx, ky + yy, base, -52 + r * 14)


def iron(a, base=(62, 64, 72), seed=25, rust=0.0):
    """Wrought iron: dark, mottled with hammer marks and pits, a cold glint along the top, a few flecks of rust."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            d = (vnoise(x, y, seed, 3) - 0.5) * 30 + (noise(x, y, seed) - 0.5) * 12
            d += 22 if y == 0 else 0
            d -= 16 if y >= h - 1 else 0
            c = base
            if rust and noise(x // 2, y // 2, seed + 4) > 1 - rust:
                c = (112, 62, 34)
            put(a, x, y, c, d)


def steel(a, base=(150, 156, 166), seed=2, vertical=False):
    """Plain steel with fine brushing."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            n = noise(x if vertical else 0, y if not vertical else 0, seed)
            put(a, x, y, base, (n - 0.5) * 22 + (noise(x, y, seed + 9) - 0.5) * 6 + (14 if (y if vertical else x) == 1 else 0) - (14 if (y if vertical else x) >= (h if not vertical else w) - 1 else 0))


def polished(a, seed=1, ground=(142, 118, 96)):
    """Polished metal: pale sky above a dark horizon, warm ground below, a hard highlight."""
    h, w = a.shape[:2]
    for y in range(h):
        t = y / max(1, h - 1)
        if t < 0.46:
            c = lerp((214, 224, 238), (118, 146, 184), t / 0.46)
        elif t < 0.56:
            c = lerp((40, 46, 58), (70, 76, 88), (t - 0.46) / 0.1)
        else:
            c = lerp(ground, (206, 192, 176), (t - 0.56) / 0.44)
        for x in range(w):
            d = (noise(x, y, seed) - 0.5) * 7 + (26 if x == max(1, w // 4) and t < 0.5 else 0) - (22 if x >= w - 1 else 0)
            put(a, x, y, c, d)


def brass(a, seed=26, base=(198, 156, 66)):
    """Brass: warm, a bright band of reflection, a dark band below it, fine tarnish."""
    h, w = a.shape[:2]
    for y in range(h):
        t = y / max(1, h - 1)
        for x in range(w):
            d = 30 * math.exp(-((t - 0.25) / 0.14) ** 2) - 34 * math.exp(-((t - 0.62) / 0.14) ** 2) + 14 * (1 - t) - (vnoise(x, y, seed, 4) - 0.5) * 18
            put(a, x, y, base, d + (noise(x, y, seed) - 0.5) * 6)


def hemp(a, base=(184, 150, 98), seed=27, vertical=False):
    """Twisted hemp: strands that run slantwise across the rope, each lit on one side, with stray fibres."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            u, v = (y, x) if vertical else (x, y)
            ph = ((u * 0.9 + v * 1.8) % 6.0) / 6.0
            d = 30 * math.sin(ph * math.pi) - 14 + (vnoise(x, y, seed, 3) - 0.5) * 16
            if ph < 0.1:
                d -= 28
            if noise(x, y, seed + 3) > 0.94:
                d += 22
            put(a, x, y, base, d + (noise(x, y, seed) - 0.5) * 8)


def wax(a, base=(176, 28, 52), seed=11):
    """Candle wax: a lit band down one side, a soft translucent glow, a darker far side."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            t = x / max(1, w - 1)
            put(a, x, y, base, 28 * math.exp(-((t - 0.3) / 0.18) ** 2) - 22 * t * t + (vnoise(x, y, seed, 6) - 0.5) * 10 + (noise(x, y, seed) - 0.5) * 4)


def flat(a, c, d=0.0, seed=12):
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            put(a, x, y, c, d + (noise(x, y, seed) - 0.5) * 3)


def paper(a, base=(232, 220, 190), seed=13, lines=None, aged=0.0):
    """Paper: fibres and faint foxing, an edge shaded; optional ruled lines."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            fox = (vnoise(x, y, seed + 1, 7) - 0.5) * 22 * (0.4 + aged)
            put(a, x, y, base, (noise(x, y, seed) - 0.5) * 8 + fox - (16 if x == w - 1 or y == h - 1 else 0))
    if lines:
        for y in range(5, h - 2, 5):
            for x in range(2, w - 2):
                put(a, x, y, lines, -4 + (noise(x, y, seed + 6) - 0.5) * 12)


def plastic(a, base, seed=9, gloss=True):
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            d = (noise(x, y, seed) - 0.5) * 5 + (14 if gloss and (y == 1 or x == 1) else 0) - (14 if y >= h - 1 or x >= w - 1 else 0)
            put(a, x, y, base, d)


def rubber(a, seed=4, base=(30, 30, 34)):
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            n = noise(x, y, seed)
            put(a, x, y, base, (n - 0.5) * 9 + (8 if n > 0.93 else 0))


def earth(a, base=(108, 80, 54), seed=131):
    """Soil: clods in several browns, pebbles and the odd root."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            n = noise(x, y, seed)
            d = (vnoise(x, y, seed, 5) - 0.5) * 34 + (n - 0.5) * 16
            c = base
            if noise(x // 2, y // 2, seed + 3) > 0.992:
                c = (112, 102, 92)
                d = (n - 0.5) * 16
            put(a, x, y, c, d)


def warm_cool(a, ox, oy):
    """The light of a painted piece: lit pixels lean warm, shadowed ones cool, with a trace of grain in each channel, so that no
    material is a flat run of one hue."""
    h, w = a.shape[:2]
    for y in range(h):
        for x in range(w):
            if a[y, x, 3] == 0:
                continue
            lum = (int(a[y, x, 0]) + int(a[y, x, 1]) + int(a[y, x, 2])) / 3.0
            s = (lum - 110.0) * 0.06
            g = (noise(ox + x, oy + y, 91) - 0.5) * 5
            a[y, x, 0] = clamp(a[y, x, 0] + s + g)
            a[y, x, 1] = clamp(a[y, x, 1] + g * 0.6 - (noise(ox + x, oy + y, 92) - 0.5) * 3)
            a[y, x, 2] = clamp(a[y, x, 2] - s + (noise(ox + x, oy + y, 93) - 0.5) * 5)


# ---------------------------------------------------------------- the sheet

class Sheet:
    """A texture packed row by row from patches; each patch is named, painted by a function, and kept as a (x, y, w, h)."""

    def __init__(self, size=SIZE):
        self.size = size
        self.img = np.zeros((size, size, 4), dtype=np.uint8)
        self.slots = {}
        self.x = self.y = self.row = 0

    def add(self, name, w, h, fn, *args, **kw):
        if self.x + w > self.size:
            self.x, self.y, self.row = 0, self.y + self.row, 0
        assert self.y + h <= self.size, "sheet full at " + name
        sub = np.zeros((h, w, 4), dtype=np.uint8)
        fn(sub, *args, **kw)
        warm_cool(sub, self.x, self.y)
        self.img[self.y:self.y + h, self.x:self.x + w] = sub
        self.slots[name] = (self.x, self.y, w, h)
        self.x += w
        self.row = max(self.row, h)

    def patch(self, name):
        return self.slots[name]

    def alias(self, name, src, x, y, w, h):
        """A name for a rectangle inside a patch already added, so that one painted picture can be cut up among several boxes."""
        px, py, _, _ = self.slots[src]
        self.slots[name] = (px + x, py + y, w, h)

    def used(self):
        """The share of the sheet that is spoken for."""
        return sum(w * h for _, _, w, h in self.slots.values()) / (self.size * self.size)


class Model:
    """Boxes of a model with the UV of each face cut from the sheet patch named for it, at K pixels to the unit."""

    def __init__(self, sheet):
        self.sheet = sheet
        self.elements = []

    def uv(self, name, fw, fh):
        s = 16.0 / self.sheet.size
        if name.startswith("="):
            px, py, pw, ph = self.sheet.patch(name[1:])
            return [round(px * s, 4), round(py * s, 4), round((px + pw) * s, 4), round((py + ph) * s, 4)]
        px, py, pw, ph = self.sheet.patch(name)
        cw = max(1, min(pw, round(fw * K)))
        ch = max(1, min(ph, round(fh * K)))
        return [round(px * s, 4), round(py * s, 4), round((px + cw) * s, 4), round((py + ch) * s, 4)]

    def box(self, a, b, mat, faces=None, rot=None, skip=()):
        """A box from a to b. mat names the patch for every face, faces = {side: patch} overrides some; rot = (axis, angle, origin)."""
        a, b = [float(v) for v in a], [float(v) for v in b]
        d = [b[i] - a[i] for i in range(3)]
        sizes = {"north": (d[0], d[1]), "south": (d[0], d[1]), "east": (d[2], d[1]), "west": (d[2], d[1]), "up": (d[0], d[2]), "down": (d[0], d[2])}
        out = {}
        for side in SIDES:
            if side in skip:
                continue
            name = (faces or {}).get(side, mat)
            if name is None:
                continue
            out[side] = {"uv": self.uv(name, *sizes[side]), "texture": "#0"}
        el = {"from": [round(v, 3) for v in a], "to": [round(v, 3) for v in b], "faces": out}
        if rot:
            assert abs(rot[1]) in (0, 22.5, 45), rot
            el["rotation"] = {"origin": [round(v, 3) for v in rot[2]], "axis": rot[0], "angle": rot[1]}
        self.elements.append(el)
        return el

    def bar(self, p, q, thick, mat, faces=None, depth=None):
        """A bar between points p and q in the plane of the view (x, y), turned by 0 or 45 degrees to follow them, z from p[2]."""
        (x0, y0), (x1, y1) = p[:2], q[:2]
        z0 = p[2] if len(p) > 2 else 8 - thick / 2
        z1 = z0 + (depth if depth is not None else thick)
        dx, dy = x1 - x0, y1 - y0
        length = math.hypot(dx, dy)
        cx, cy = (x0 + x1) / 2, (y0 + y1) / 2
        if abs(dy) < 1e-6 or abs(dx) < 1e-6:
            self.box((min(x0, x1) - (thick / 2 if abs(dx) < 1e-6 else 0), min(y0, y1) - (thick / 2 if abs(dy) < 1e-6 else 0), z0),
                     (max(x0, x1) + (thick / 2 if abs(dx) < 1e-6 else 0), max(y0, y1) + (thick / 2 if abs(dy) < 1e-6 else 0), z1), mat, faces)
        else:
            assert abs(abs(dx) - abs(dy)) < 1e-6, "bars lean at 45 degrees only"
            ang = 45 if dx * dy > 0 else -45
            self.box((cx - length / 2, cy - thick / 2, z0), (cx + length / 2, cy + thick / 2, z1), mat, faces, rot=("z", ang, (cx, cy, (z0 + z1) / 2)))

    def loop(self, center, r, thick, depth, mat, plane="z", arc=None, faces=None, inner=None, outer=None, n=16):
        """A round band of 16 boxes (the game turns boxes by multiples of 22.5 degrees, which makes a regular 16-gon).

        plane z: the band lies in the view (x, y) with its width along z; plane y: it lies flat in (x, z), width along y; plane x: in
        (z, y), width along x. center = (cx, cy, cz) is the middle of the band; r is the radius of its centre line, thick the wall,
        depth the width. arc = (from, to) in degrees keeps only part of it. inner / outer name the patch of the face toward and away
        from the middle; the two side faces take mat (or faces).
        """
        cx, cy, cz = center
        ax = {"z": (0, 1, 2), "y": (0, 2, 1), "x": (2, 1, 0)}[plane]
        axis = {"z": "z", "y": "y", "x": "x"}[plane]
        edge = 2 * r * math.tan(math.pi / n) + thick * 0.45
        for k in range(n):
            alpha = k * 360.0 / n
            if arc and not (arc[0] - 1e-6 <= alpha <= arc[1] + 1e-6):
                continue
            ar = math.radians(alpha)
            u, v = center[ax[0]] + r * math.cos(ar), center[ax[1]] + r * math.sin(ar)
            tangent = (alpha + 90) % 180
            if tangent > 90:
                tangent -= 180
            # the long side of the box lies along the first in-plane axis when the tangent is within 45 degrees of it
            long_first = abs(tangent) <= 45 + 1e-6
            ang = tangent if long_first else (tangent - 90 if tangent > 0 else tangent + 90)
            if axis != "z":
                ang = -ang  # turning about y or x runs the other way round in these planes
            sx, sy = (edge, thick) if long_first else (thick, edge)
            lo, hi = [0.0] * 3, [0.0] * 3
            lo[ax[0]], hi[ax[0]] = u - sx / 2, u + sx / 2
            lo[ax[1]], hi[ax[1]] = v - sy / 2, v + sy / 2
            lo[ax[2]], hi[ax[2]] = center[ax[2]] - depth / 2, center[ax[2]] + depth / 2
            o = [0.0] * 3
            o[ax[0]], o[ax[1]], o[ax[2]] = u, v, center[ax[2]]
            f = dict(faces or {})
            if inner or outer:
                f.update(self._sides(axis, ax, long_first, ang, alpha, inner, outer))
            self.box(lo, hi, mat, f, rot=(axis, ang, o) if ang else None)

    @staticmethod
    def _sides(axis, ax, long_first, ang, alpha, inner, outer):
        """Faces of one band box that look toward and away from the middle of the band."""
        names = {0: ("west", "east"), 1: ("down", "up"), 2: ("north", "south")}
        cand = {}
        for i, sign in ((0, 1), (1, 1)):
            lo_name, hi_name = names[ax[i]]
            cand[(i, 1)] = hi_name
            cand[(i, -1)] = lo_name
        # normal of the (i, s) face in the plane, as a unit vector in (first, second) in-plane coordinates, then turned by ang
        theta = math.radians(-ang if axis != "z" else ang)
        out = (math.cos(math.radians(alpha)), math.sin(math.radians(alpha)))
        best = {}
        for (i, s), name in cand.items():
            n = (s, 0) if i == 0 else (0, s)
            nx, ny = n[0] * math.cos(theta) - n[1] * math.sin(theta), n[0] * math.sin(theta) + n[1] * math.cos(theta)
            best[name] = nx * out[0] + ny * out[1]
        res = {}
        o_name = max(best, key=best.get)
        i_name = min(best, key=best.get)
        if outer:
            res[o_name] = outer
        if inner:
            res[i_name] = inner
        return res

    def rbox(self, o, ang, u, v, z, mat, faces=None, mirror=1):
        """A box in a frame turned by ang about z at o = (x, y): u = (from, to) along the frame's x, v = (from, to) across it, z the depth.
        mirror -1 builds the frame's mirror image (x runs the other way), so a pair can be drawn from one description."""
        x0, x1 = (o[0] + u[0], o[0] + u[1]) if mirror > 0 else (o[0] - u[1], o[0] - u[0])
        a = ang * mirror
        return self.box((x0, o[1] + v[0], z[0]), (x1, o[1] + v[1], z[1]), mat, faces, rot=("z", a, (o[0], o[1], (z[0] + z[1]) / 2)) if a else None)

    def trail(self, start, steps, width, z, mat, faces=None, overlap=0.35):
        """A ribbon or strap that bends along a path in the view plane: steps = [(length, angle_degrees)], each angle a multiple of 22.5
        (measured from +x, counter-clockwise), z = (front, back). Returns the end point."""
        x, y = start
        for length, ang in steps:
            a = math.radians(ang)
            ex, ey = x + length * math.cos(a), y + length * math.sin(a)
            tang = ang % 180
            if tang > 90:
                tang -= 180
            cx, cy = (x + ex) / 2, (y + ey) / 2
            L = length + overlap
            if abs(tang) <= 45 + 1e-6:
                lo, hi, rot = (cx - L / 2, cy - width / 2), (cx + L / 2, cy + width / 2), tang
            else:
                rot = tang - 90 if tang > 0 else tang + 90
                lo, hi = (cx - width / 2, cy - L / 2), (cx + width / 2, cy + L / 2)
            self.box((lo[0], lo[1], z[0]), (hi[0], hi[1], z[1]), mat, faces, rot=("z", rot, (cx, cy, (z[0] + z[1]) / 2)) if abs(rot) > 1e-6 else None)
            x, y = ex, ey
        return x, y

    def octa(self, cx, cz, A, y0, y1, mat, faces=None):
        """An upright octagonal prism of apothem A from four boxes: two crossed rectangles and the same turned 45 degrees."""
        t = A * math.tan(math.pi / 8)
        o = (cx, y0, cz)
        self.box((cx - A, y0, cz - t), (cx + A, y1, cz + t), mat, faces)
        self.box((cx - t, y0, cz - A), (cx + t, y1, cz + A), mat, faces)
        self.box((cx - A, y0, cz - t), (cx + A, y1, cz + t), mat, faces, rot=("y", 45, o))
        self.box((cx - A, y0, cz - t), (cx + A, y1, cz + t), mat, faces, rot=("y", -45, o))

    def column(self, cx, cz, r, y0, y1, mat, faces=None, side=None):
        """An upright round column of radius r; side names the patch of its side faces."""
        f = dict(faces or {})
        if side:
            for sd in ("north", "south", "east", "west"):
                f.setdefault(sd, side)
        self.octa(cx, cz, r * 0.96, y0, y1, mat, f)

    def octa_z(self, cx, cy, A, z0, z1, mat, faces=None):
        """An octagonal prism lying along z (a lens barrel, a reel): apothem A in the view plane, from z0 to z1."""
        t = A * math.tan(math.pi / 8)
        o = (cx, cy, z0)
        self.box((cx - A, cy - t, z0), (cx + A, cy + t, z1), mat, faces)
        self.box((cx - t, cy - A, z0), (cx + t, cy + A, z1), mat, faces)
        self.box((cx - A, cy - t, z0), (cx + A, cy + t, z1), mat, faces, rot=("z", 45, (cx, cy, z0)))
        self.box((cx - A, cy - t, z0), (cx + A, cy + t, z1), mat, faces, rot=("z", -45, (cx, cy, z0)))

    def sphere(self, cx, cy, cz, R, mat, slices=7, faces=None, rows=None):
        """A ball of stacked octagonal slices; rows = a list of patch names, one per slice from the top, so the light can run down it."""
        for i in range(slices):
            y1 = cy + R - 2 * R * i / slices
            y0 = cy + R - 2 * R * (i + 1) / slices
            ym = (y0 + y1) / 2 - cy
            rr = math.sqrt(max(0.05, R * R - ym * ym))
            f = dict(faces or {})
            if rows:
                for sd in ("north", "south", "east", "west"):
                    f[sd] = rows[i]
            self.octa(cx, cz, rr * 0.96, y0, y1, mat, f)

    def link(self, c, length, width, thick, mat, facing="z", faces=None):
        """One chain link: an oval of four boxes. facing z: it lies in the view plane (its long side along x); x: it stands across it."""
        cx, cy, cz = c
        L, W, T = length / 2, width / 2, thick
        if facing == "z":
            self.box((cx - L, cy + W - T, cz - T / 2), (cx + L, cy + W, cz + T / 2), mat, faces)
            self.box((cx - L, cy - W, cz - T / 2), (cx + L, cy - W + T, cz + T / 2), mat, faces)
            self.box((cx - L, cy - W + T, cz - T / 2), (cx - L + T, cy + W - T, cz + T / 2), mat, faces)
            self.box((cx + L - T, cy - W + T, cz - T / 2), (cx + L, cy + W - T, cz + T / 2), mat, faces)
        else:
            self.box((cx - T / 2, cy + W - T, cz - L), (cx + T / 2, cy + W, cz + L), mat, faces)
            self.box((cx - T / 2, cy - W, cz - L), (cx + T / 2, cy - W + T, cz + L), mat, faces)
            self.box((cx - T / 2, cy - W + T, cz - L), (cx + T / 2, cy + W - T, cz - L + T), mat, faces)
            self.box((cx - T / 2, cy - W + T, cz + L - T), (cx + T / 2, cy + W - T, cz + L), mat, faces)


def display(kind="item", scale=1.0, gui=(15, -35, 0), hold=(0, 0, 0), lift=0.0):
    """Display transforms like the game's generated items, a little turned in the GUI so the depth shows."""
    s = lambda v: [v * scale] * 3
    return {
        "thirdperson_righthand": {"rotation": [0, -90, 55], "translation": [0, 2.5 + lift, 1], "scale": s(0.65)},
        "thirdperson_lefthand": {"rotation": [0, 90, -55], "translation": [0, 2.5 + lift, 1], "scale": s(0.65)},
        "firstperson_righthand": {"rotation": [hold[0], -90 + hold[1], 25 + hold[2]], "translation": [1.13, 3.2 + lift, 1.13], "scale": s(0.68)},
        "firstperson_lefthand": {"rotation": [hold[0], 90 - hold[1], -25 - hold[2]], "translation": [1.13, 3.2 + lift, 1.13], "scale": s(0.68)},
        "gui": {"rotation": list(gui), "translation": [0, 0, 0], "scale": s(0.95)},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": s(0.5)},
        "fixed": {"rotation": [0, 180, 0], "translation": [0, 0, 0], "scale": s(1.0)},
    }


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=1)
        f.write("\n")


def save_model(name, sheet, model, kind="item", disp=None, tex=None, parent=None, overrides=None, credit="tools/gen_looks.py"):
    """Writes the sheet to textures/<kind>/<tex>.png and the model json to models/<kind>/<name>.json."""
    tex = tex or name
    path = os.path.join(ASSETS, "textures", kind, tex + ".png")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    Image.fromarray(sheet.img, "RGBA").save(path)
    ref = "golfgti:%s/%s" % (kind, tex)
    data = {"credit": credit, "texture_size": [sheet.size, sheet.size], "textures": {"0": ref, "particle": ref}}
    if parent:
        data["parent"] = parent
    if disp:
        data["display"] = disp
    data["elements"] = model.elements
    if overrides:
        data["overrides"] = [{"predicate": pred, "model": "golfgti:item/" + target} for pred, target in overrides]
    write_json(os.path.join(ASSETS, "models", kind, name + ".json"), data)


# ---------------------------------------------------------------- a small renderer, for looking at a model

def _rot(p, axis, ang, o):
    x, y, z = p[0] - o[0], p[1] - o[1], p[2] - o[2]
    c, s = math.cos(math.radians(ang)), math.sin(math.radians(ang))
    if axis == "y":
        x, z = x * c + z * s, -x * s + z * c
    elif axis == "x":
        y, z = y * c - z * s, y * s + z * c
    else:
        x, y = x * c - y * s, x * s + y * c
    return (x + o[0], y + o[1], z + o[2])


def _face_corners(f, t, side):
    """Four corners in the order the game walks the texture: top-left, bottom-left, bottom-right, top-right of the face as seen."""
    x0, y0, z0 = f
    x1, y1, z1 = t
    return {
        "north": [(x1, y1, z0), (x1, y0, z0), (x0, y0, z0), (x0, y1, z0)],
        "south": [(x0, y1, z1), (x0, y0, z1), (x1, y0, z1), (x1, y1, z1)],
        "west": [(x0, y1, z0), (x0, y0, z0), (x0, y0, z1), (x0, y1, z1)],
        "east": [(x1, y1, z1), (x1, y0, z1), (x1, y0, z0), (x1, y1, z0)],
        "up": [(x0, y1, z0), (x0, y1, z1), (x1, y1, z1), (x1, y1, z0)],
        "down": [(x0, y0, z1), (x0, y0, z0), (x1, y0, z0), (x1, y0, z1)],
    }[side]


def render(path, size=384, view=(25, 30), model_json=None, sheet_img=None, bg=(60, 64, 72), span=26.0, center=(8, 8, 8)):
    """Draws the model with a painter's z-buffer, textured, lit by face direction; view = (pitch, yaw) in degrees, yaw 0 = from +z."""
    data = model_json
    img = sheet_img
    ts = data["texture_size"][0]
    uvk = ts / 16.0
    out = np.zeros((size, size, 3), dtype=np.float32)
    out[:] = bg
    zbuf = np.full((size, size), -1e9, dtype=np.float32)
    pitch, yaw = view
    scale = size / span

    def project(p):
        x, y, z = p[0] - center[0], p[1] - center[1], p[2] - center[2]
        c, s = math.cos(math.radians(yaw)), math.sin(math.radians(yaw))
        x, z = x * c - z * s, x * s + z * c
        c, s = math.cos(math.radians(pitch)), math.sin(math.radians(pitch))
        y, z = y * c - z * s, y * s + z * c
        return (size / 2 + x * scale, size / 2 - y * scale, z)

    shade = {"up": 1.0, "south": 0.86, "north": 0.86, "east": 0.72, "west": 0.72, "down": 0.55}
    for el in data["elements"]:
        for side, face in el["faces"].items():
            corners = _face_corners(el["from"], el["to"], side)
            if "rotation" in el:
                r = el["rotation"]
                corners = [_rot(c, r["axis"], r["angle"], r["origin"]) for c in corners]
            pts = [project(c) for c in corners]
            u0, v0, u1, v1 = [q * uvk for q in face["uv"]]
            uvs = [(u0, v0), (u0, v1), (u1, v1), (u1, v0)]
            for tri in ((0, 1, 2), (0, 2, 3)):
                (ax, ay, az), (bx, by, bz), (cx, cy, cz) = [pts[i] for i in tri]
                den = (by - cy) * (ax - cx) + (cx - bx) * (ay - cy)
                if abs(den) < 1e-9:
                    continue
                xs = [ax, bx, cx]
                ys = [ay, by, cy]
                for py in range(max(0, int(min(ys))), min(size, int(max(ys)) + 1)):
                    for px in range(max(0, int(min(xs))), min(size, int(max(xs)) + 1)):
                        w0 = ((by - cy) * (px + .5 - cx) + (cx - bx) * (py + .5 - cy)) / den
                        w1 = ((cy - ay) * (px + .5 - cx) + (ax - cx) * (py + .5 - cy)) / den
                        w2 = 1 - w0 - w1
                        if w0 < -0.001 or w1 < -0.001 or w2 < -0.001:
                            continue
                        z = w0 * az + w1 * bz + w2 * cz
                        if z <= zbuf[py, px] - 1e-4:
                            continue
                        ta, tb, tc = [uvs[i] for i in tri]
                        u = w0 * ta[0] + w1 * tb[0] + w2 * tc[0]
                        v = w0 * ta[1] + w1 * tb[1] + w2 * tc[1]
                        tx = min(ts - 1, max(0, int(u)))
                        ty = min(ts - 1, max(0, int(v)))
                        px4 = img[ty, tx]
                        if px4[3] < 128:
                            continue
                        zbuf[py, px] = z
                        out[py, px] = px4[:3] * shade[side]
    Image.fromarray(np.clip(out, 0, 255).astype(np.uint8)).save(path)


def load(name, kind="item", root=None):
    with open(os.path.join(root or ASSETS, "models", kind, name + ".json"), encoding="utf-8") as f:
        data = json.load(f)
    sheet = np.array(Image.open(os.path.join(root or ASSETS, "textures", kind, data["textures"]["0"].split("/")[-1] + ".png")).convert("RGBA"))
    return data, sheet


def preview(name, kind="item", views=((0, 0), (20, -35)), outdir="/tmp/looks-previews", size=384, span=26.0, flat_sheet=True):
    """Renders models/<kind>/<name>.json from some sides, beside its flat sheet, into one png."""
    data, sheet = load(name, kind)
    os.makedirs(outdir, exist_ok=True)
    tiles = []
    for i, v in enumerate(views):
        p = os.path.join(outdir, "_tmp%d.png" % i)
        render(p, size=size, view=v, model_json=data, sheet_img=sheet, span=span)
        tiles.append(Image.open(p).copy())
        os.remove(p)
    if flat_sheet:
        tiles.append(Image.fromarray(sheet, "RGBA").resize((size, size), Image.NEAREST).convert("RGB"))
    canvas = Image.new("RGB", (size * len(tiles), size))
    for i, t in enumerate(tiles):
        canvas.paste(t, (size * i, 0))
    canvas.save(os.path.join(outdir, name + ".png"))
