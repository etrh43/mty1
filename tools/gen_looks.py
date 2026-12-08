#!/usr/bin/env python3
"""The items and blocks of 1.69 to 1.75 as detailed models of the real objects, drawn to the level of detail of the car items:
leather cuffs on a chain, a padded satin blindfold, a ball gag on a buckled strap, small clamps on a fine chain, a wax candle in a
brass holder, a studded leather collar and a leather leash, a handheld camcorder, a video cassette in its sleeve, a coil of hemp
rope, a worn ledger, a painted wooden placard on a cord, a pasted-letter ransom note, a flip lighter, a Molotov cocktail, and
the furniture: a wooden St. Andrew's cross, stocks, an interrogation chair and a buried cache.

Each item gets one 128x128 sheet of painted material patches (four pixels to a model unit) and a model of boxes (see looks_core.py,
looks_gear.py, looks_misc.py, looks_paper.py, looks_furn.py). The face UVs are written in the 0..16 range the game reads, whatever
the size of the sheet. Needs Pillow and numpy; run from the repository root:  python3 tools/gen_looks.py
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import looks_core as lc
import looks_furn as furn
import looks_gear as gear
import looks_misc as misc
import looks_paper as paper
import looks_toys as toys
from looks_core import display, save_model


def molotov_display(scale=1.0):
    """The Molotov is held upright by the neck, a little tilted in the first-person hand, and stands on the ground."""
    s = lambda v: [round(v * scale, 3)] * 3
    return {
        "firstperson_righthand": {"rotation": [0, 0, -8], "translation": [0, 2.4, 0.5], "scale": s(0.6)},
        "firstperson_lefthand": {"rotation": [0, 0, 8], "translation": [0, 2.4, 0.5], "scale": s(0.6)},
        "thirdperson_righthand": {"rotation": [0, 0, 0], "translation": [0, 1.2, 0.8], "scale": s(0.5)},
        "thirdperson_lefthand": {"rotation": [0, 0, 0], "translation": [0, 1.2, 0.8], "scale": s(0.5)},
        "gui": {"rotation": [20, 30, 0], "translation": [0, -2.0, 0], "scale": s(0.72)},
        "ground": {"rotation": [0, 0, 0], "translation": [0, -1.5, 0], "scale": s(0.7)},
        "fixed": {"rotation": [0, 0, 0], "translation": [0, -2.0, 0], "scale": s(0.7)},
    }


def molotov_item(flame=None):
    sh, m, _ = misc.molotov(flame)
    return sh, m, molotov_display()


OVERRIDES = {
    "camera": [({"golfgti:blink": 1}, "camera_off")],
    "wax_candle": [({"golfgti:flicker": 0.5}, "wax_candle_b"), ({"golfgti:flicker": 1}, "wax_candle_c")],
    "lighter": [({"golfgti:lit": 1}, "lighter_lit_a"), ({"golfgti:lit": 1, "golfgti:flicker": 1}, "lighter_lit_b")],
    "protection_ledger": [({"golfgti:open": 1}, "protection_ledger_open")],
    "molotov": [({"golfgti:lit": 1}, "molotov_lit_a"), ({"golfgti:lit": 1, "golfgti:flicker": 1}, "molotov_lit_b")],
}

ITEMS = {
    "restraints": gear.restraints, "blindfold": gear.blindfold, "gag": gear.gag, "clamps": gear.clamps, "collar": gear.collar, "leash": gear.leash,
    "wax_candle": gear.wax_candle, "wax_candle_b": lambda: gear.wax_candle(1), "wax_candle_c": lambda: gear.wax_candle(2),
    "camera": misc.camera, "camera_off": lambda: misc.camera(False), "tape": misc.tape, "rope": misc.rope,
    "protection_ledger": paper.protection_ledger, "protection_ledger_open": lambda: paper.protection_ledger(True),
    "warning_placard": paper.warning_placard, "ransom_note": paper.ransom_note,
    "lighter": misc.lighter, "lighter_lit_a": lambda: misc.lighter(0), "lighter_lit_b": lambda: misc.lighter(1),
    "molotov": molotov_item, "molotov_lit_a": lambda: molotov_item(0), "molotov_lit_b": lambda: molotov_item(1),
    "vibrator": toys.vibrator, "wand": toys.wand, "plug": toys.plug, "strap_on": toys.strap_on,
}

BLOCKS = {"st_andrews_cross": furn.st_andrews_cross, "stocks": furn.stocks, "interrogation_chair": furn.interrogation_chair, "stash": furn.buried_cache}


def block_state(name):
    """The model is drawn facing south; the states turn it half a turn so the front looks north when the block does."""
    turns = {"north": 180, "east": 270, "south": 0, "west": 90}
    lc.write_json(os.path.join(lc.ASSETS, "blockstates", name + ".json"),
                  {"variants": {"facing=" + s: dict({"model": "golfgti:block/" + name}, **({"y": y} if y else {})) for s, y in turns.items()}})


SHAPED = {
    # name: (pattern, key, count)
    "restraints": (["LCL", "N N"], {"L": "minecraft:leather", "C": "minecraft:chain", "N": "minecraft:iron_nugget"}, 1),
    "blindfold": (["WWW", " S "], {"W": "minecraft:black_wool", "S": "minecraft:string"}, 2),
    "gag": (["LRL", " N "], {"L": "minecraft:leather", "R": "minecraft:red_wool", "N": "minecraft:iron_nugget"}, 1),
    "clamps": (["NN", "C "], {"N": "minecraft:iron_nugget", "C": "minecraft:chain"}, 2),
    "wax_candle": (["D", "C", "G"], {"D": "minecraft:red_dye", "C": "minecraft:candle", "G": "minecraft:gold_nugget"}, 1),
    "camera": (["III", "IGR", "III"], {"I": "minecraft:iron_ingot", "G": "minecraft:glass", "R": "minecraft:redstone"}, 1),
    "collar": (["LLL", "LN "], {"L": "minecraft:leather", "N": "minecraft:iron_nugget"}, 1),
    "leash": (["LL", "LC", "L "], {"L": "minecraft:leather", "C": "minecraft:chain"}, 1),
    "rope": (["S", "S", "S"], {"S": "minecraft:string"}, 2),
    "vibrator": (["P", "R", "I"], {"P": "minecraft:pink_dye", "R": "minecraft:redstone", "I": "minecraft:iron_ingot"}, 1),
    "wand": (["W", "R", "I"], {"W": "minecraft:white_wool", "R": "minecraft:redstone", "I": "minecraft:iron_ingot"}, 1),
    "plug": (["S", "S", "N"], {"S": "minecraft:slime_ball", "N": "minecraft:iron_nugget"}, 1),
    "strap_on": (["LSL", " L "], {"L": "minecraft:leather", "S": "minecraft:slime_ball"}, 1),
    "st_andrews_cross": (["P P", "LIL", "P P"], {"P": "minecraft:dark_oak_planks", "L": "minecraft:leather", "I": "minecraft:iron_ingot"}, 1),
    "stocks": (["PPP", "INI"], {"P": "minecraft:dark_oak_planks", "I": "minecraft:iron_ingot", "N": "minecraft:iron_nugget"}, 1),
    "interrogation_chair": (["B  ", "BLB", "I I"], {"B": "#minecraft:planks", "L": "minecraft:leather", "I": "minecraft:iron_ingot"}, 1),
}
SHAPELESS = {
    "protection_ledger": (["minecraft:book", "minecraft:ink_sac", "minecraft:emerald"], 1),
    "warning_placard": (["minecraft:oak_planks", "minecraft:string", "minecraft:red_dye"], 2),
}


def ingredient(v):
    return {"tag": v[1:]} if v.startswith("#") else {"item": v}


def recipes():
    for name, (pattern, key, count) in SHAPED.items():
        lc.write_json(os.path.join("src/main/resources/data/golfgti/recipe", name + ".json"),
                      {"type": "minecraft:crafting_shaped", "category": "misc", "pattern": pattern, "key": {k: ingredient(v) for k, v in key.items()},
                       "result": {"id": "golfgti:" + name, "count": count}})
    for name, (items, count) in SHAPELESS.items():
        lc.write_json(os.path.join("src/main/resources/data/golfgti/recipe", name + ".json"),
                      {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": [ingredient(v) for v in items],
                       "result": {"id": "golfgti:" + name, "count": count}})


def furniture_data(name):
    lc.write_json(os.path.join("src/main/resources/data/golfgti/loot_table/blocks", name + ".json"),
                  {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "golfgti:" + name}],
                                                         "conditions": [{"condition": "minecraft:survives_explosion"}]}]})
    lc.write_json(os.path.join(lc.ASSETS, "models", "item", name + ".json"), {"parent": "golfgti:block/" + name})


def main():
    for name, build in ITEMS.items():
        sh, m, disp = build()
        save_model(name, sh, m, "item", disp, overrides=OVERRIDES.get(name))
    for name, build in BLOCKS.items():
        sh, m = build()
        save_model(name, sh, m, "block", None, parent="minecraft:block/block")
    for name in ("st_andrews_cross", "stocks", "interrogation_chair"):
        block_state(name)
    for name in ("st_andrews_cross", "stocks"):
        furniture_data(name)
    recipes()
    print("looks written")


if __name__ == "__main__":
    main()
