#!/usr/bin/env python3
"""Paints what a face does beside every skin that has one: lids to shut the eyes, a smile, an open mouth.

Run from the repo root after the steps that write the skins: python tools/gen_faces.py

Each sheet is the skin's own size and layout and empty but for the pixels that change, on the front of the head
(u 8..16, v 8..16 of a 64-wide skin). FaceLayer draws the model once more with it over the skin. The eyes are found
from what the skin painters all do: two patches of white, one each side of the middle, with the iris beside or
between. The mouth is the reddest run of pixels under them. A skin on which either is not found gets no sheet of
that kind and its face stays still; the script lists those.
"""
import glob
import os

import numpy as np
from PIL import Image

ASSETS = os.path.join("src", "main", "resources", "assets", "golfgti", "textures")
SKINS = os.path.join(ASSETS, "entity")
OUT = os.path.join(ASSETS, "face")
# Sheets that are not a person's skin: parts drawn over one, and the players' bodies, whose head is the player's own
SKIP = ("hair_", "age_", "player_")


def tone(c, by):
    return tuple(int(max(0, min(255, round(v * (1 + by))))) for v in c)


def eyes(head):
    """The two eyes as lists of (x, y), her right first; None if the face has not two."""
    h, w = head.shape[:2]
    rgb = head[..., :3].astype(int)
    white = (rgb.min(axis=2) > 196) & (rgb.max(axis=2) - rgb.min(axis=2) < 34) & (head[..., 3] > 0)
    white[:h * 3 // 8] = False
    white[h * 3 // 4:] = False
    skin = np.median(rgb[h * 5 // 8:h * 7 // 8].reshape(-1, 3), axis=0)
    found = []
    for half in (slice(0, w // 2), slice(w // 2, w)):
        # the patch of white nearest where an eye is, among those that do not run to the edge of the face (hair does)
        best = None
        seen = set()
        for y, x in zip(*np.nonzero(white[:, half])):
            x += half.start or 0
            if (x, y) in seen:
                continue
            patch, todo = [], [(x, y)]
            seen.add((x, y))
            while todo:
                cx, cy = todo.pop()
                patch.append((cx, cy))
                for nx, ny in ((cx - 1, cy), (cx + 1, cy), (cx, cy - 1), (cx, cy + 1)):
                    if 0 <= nx < w and 0 <= ny < h and white[ny, nx] and (nx, ny) not in seen and (nx < w // 2) == (x < w // 2):
                        seen.add((nx, ny))
                        todo.append((nx, ny))
            xs = [p[0] for p in patch]
            ys = [p[1] for p in patch]
            if min(xs) == 0 or max(xs) == w - 1 or max(ys) - min(ys) >= h // 4 or len(patch) > w * h // 24:
                continue
            centre = w // 4 if x < w // 2 else w * 3 // 4
            off = abs(sum(xs) / len(xs) - centre) + abs(sum(ys) / len(ys) - h * 0.56)
            if best is None or off < best[0]:
                best = (off, patch)
        if best is None:
            return None
        xs = np.array([p[0] for p in best[1]])
        ys = np.array([p[1] for p in best[1]])
        pixels = set(zip(xs.tolist(), ys.tolist()))
        # the iris: beside the white in its rows, wherever the colour is far from the skin's
        grown = True
        while grown:
            grown = False
            for x, y in list(pixels):
                for nx in (x - 1, x + 1):
                    if 0 < nx < w - 1 and (nx, y) not in pixels and len(pixels) < w * h // 16:
                        far = np.abs(rgb[y, nx] - skin).sum()
                        dark = rgb[y, nx].sum() < skin.sum() * 0.72
                        if far > 110 and (dark or white[y, nx]) and (nx < w // 2) == (x < w // 2):
                            pixels.add((nx, y))
                            grown = True
        # shut, the lid covers the eye whole: the box about it, and under that whatever of the iris hangs lower
        x0, x1 = min(p[0] for p in pixels), max(p[0] for p in pixels)
        y0, y1 = min(p[1] for p in pixels), max(p[1] for p in pixels)
        for _ in range(h // 16):
            if y1 + 1 < h and any(np.abs(rgb[y1 + 1, x] - skin).sum() > 150 for x in range(x0, x1 + 1)):
                y1 += 1
        found.append([(x, y) for y in range(y0, y1 + 1) for x in range(x0, x1 + 1)])
    return found


def mouth(head, below):
    """The mouth as (x0, x1, y0, y1), inclusive: the reddest run under the eyes, about the middle."""
    h, w = head.shape[:2]
    rgb = head[..., :3].astype(int)
    skin = np.median(rgb[h * 5 // 8:h * 7 // 8].reshape(-1, 3), axis=0)
    red = rgb[..., 0] / (rgb[..., 1] + rgb[..., 2] + 1.0) - skin[0] / (skin[1] + skin[2] + 1.0)
    darker = skin.sum() - rgb.sum(axis=2)
    lips = (red > 0.07) & (darker > 0.055 * skin.sum())
    lips[:max(below + h // 8 + 1, h * 9 // 16)] = False
    lips[:, :w // 4] = False
    lips[:, w * 3 // 4:] = False
    ys, xs = np.nonzero(lips)
    if len(xs) < (h // 8) ** 2 * 2:
        return None
    return xs.min(), xs.max(), ys.min(), ys.max()


def sheets(skin):
    k = skin.shape[1] // 64
    u0, v0, n = 8 * k, 8 * k, 8 * k
    head = skin[v0:v0 + n, u0:u0 + n]
    rgb = head[..., :3].astype(int)
    out = {}
    found = eyes(head)
    low = n // 2
    if found:
        lids = np.zeros_like(skin)
        for eye in found:
            xs = [x for x, _ in eye]
            ys = [y for _, y in eye]
            low = max(low, max(ys))
            # the lid is the skin's colour just under the eye; its lower edge a lash line
            under = rgb[min(n - 1, max(ys) + 1), min(xs):max(xs) + 1].mean(axis=0)
            for x, y in eye:
                lash = y == max(ys)
                lids[v0 + y, u0 + x] = tone(under, -0.34 if lash else -0.07) + (255,)
        out["lids"] = lids
    where = mouth(head, low)
    if where:
        x0, x1, y0, y1 = where
        lip = tuple(int(v) for v in rgb[y0:y1 + 1, x0:x1 + 1].reshape(-1, 3).mean(axis=0))
        cheek = lambda x, y: tuple(int(v) for v in rgb[y, x])
        smile = np.zeros_like(skin)
        for d in range(k):
            for e in range(max(1, k // 2)):
                # the corners drawn up and out
                for x in (x0 - 1 - d, x1 + 1 + d):
                    if 0 <= x < n and y0 - 1 - e >= 0:
                        smile[v0 + y0 - 1 - e, u0 + x] = tone(lip, -0.12) + (255,)
        if y1 - y0 + 1 > k:
            # a full mouth thins as it widens: its lowest row goes back to the skin under it
            for x in range(x0, x1 + 1):
                for e in range(k):
                    if y1 + 1 < n:
                        smile[v0 + y1 - e, u0 + x] = cheek(x, y1 + 1) + (255,)
        out["smile"] = smile
        opened = np.zeros_like(skin)
        inside = tone(lip, -0.72)
        # parted: the dark of the mouth under the upper lip (or in place of a thin one), and the lower lip under that
        ya = y0 if y1 - y0 + 1 <= k else y0 + k
        for x in range(x0, x1 + 1):
            for y in range(ya, min(n, ya + k)):
                opened[v0 + y, u0 + x] = inside + (255,)
            for y in range(ya + k, min(n, ya + k + max(1, k // 2))):
                opened[v0 + y, u0 + x] = tone(lip, -0.05) + (255,)
        out["open"] = opened
    return out


def main():
    written, still = 0, []
    for path in sorted(glob.glob(os.path.join(SKINS, "citizen", "*.png")) + glob.glob(os.path.join(SKINS, "npc", "*.png"))):
        name = os.path.relpath(path, SKINS)
        if os.path.basename(name).startswith(SKIP):
            continue
        skin = np.array(Image.open(path).convert("RGBA"))
        if skin.shape[0] != skin.shape[1] or skin.shape[1] % 64:
            continue
        made = sheets(skin)
        if len(made) < 3:
            still.append("%s (%s)" % (name, ", ".join(sorted(made)) or "nothing found"))
        for kind, sheet in made.items():
            target = os.path.join(OUT, name[:-4] + "_" + kind + ".png")
            os.makedirs(os.path.dirname(target), exist_ok=True)
            Image.fromarray(sheet, "RGBA").save(target, optimize=True)
            written += 1
    print("faces:", written, "sheets written")
    for name in still:
        print("  incomplete:", name)


if __name__ == "__main__":
    main()
