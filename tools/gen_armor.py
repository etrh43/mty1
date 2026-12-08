#!/usr/bin/env python3
"""The plate carrier and the ballistic helmet: their models and sheets (see looks_armor.py), the flat armour-layer sheets the
game's own armour drawing would read, and their recipes. One model each is used in the hand, in the inventory and worn (the
client draws it on the body and the head, see client/render/BodyArmorRenderer). Needs Pillow and numpy; run from the
repository root:  python3 tools/gen_armor.py
"""
import os
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import looks_armor as armor
import looks_core as lc

ITEMS = {"plate_carrier": armor.vest, "ballistic_helmet": armor.helmet}

RECIPES = {
    "plate_carrier": (["WSW", "IWI", "LIL"], {"W": "minecraft:black_wool", "S": "minecraft:string", "I": "minecraft:iron_ingot", "L": "minecraft:leather"}),
    "ballistic_helmet": (["III", "IWI", "S S"], {"I": "minecraft:iron_ingot", "W": "minecraft:black_wool", "S": "minecraft:string"}),
}


def layers():
    for n, seed in ((1, 240), (2, 241)):
        a = np.zeros((32, 64, 4), dtype=np.uint8)
        armor.flat_layer(a, seed)
        path = os.path.join(lc.ASSETS, "textures", "models", "armor", "tactical_layer_%d.png" % n)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        Image.fromarray(a, "RGBA").save(path)


def main():
    for name, build in ITEMS.items():
        sh, m, disp = build()
        lc.save_model(name, sh, m, "item", disp, credit="tools/gen_armor.py")
    layers()
    for name, (pattern, key) in RECIPES.items():
        lc.write_json(os.path.join("src/main/resources/data/golfgti/recipe", name + ".json"),
                      {"type": "minecraft:crafting_shaped", "category": "equipment", "pattern": pattern,
                       "key": {k: {"item": v} for k, v in key.items()}, "result": {"id": "golfgti:" + name, "count": 1}})
    print("armour written")


if __name__ == "__main__":
    main()
