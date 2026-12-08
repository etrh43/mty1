#!/usr/bin/env python3
"""The fittings of the village bank (see looks_bank.py): the safe in its four states, the teller's counter, the deposit boxes, the
sign and the lock picks; their models and sheets, blockstates, item models, loot tables and the picks' recipe. The building itself
is a template of gen_village.py. Needs Pillow and numpy; run from the repository root:  python3 tools/gen_bank.py
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))

import looks_bank as bank
import looks_core as lc

CREDIT = "tools/gen_bank.py"
DATA = "src/main/resources/data/golfgti"
# The models are drawn facing south; a state turns them so the front looks the way the block faces
TURNS = {"north": 180, "east": 270, "south": 0, "west": 90}
SAFE_STATES = ("locked", "open", "empty", "blown")
DECOR = {"teller_window": bank.teller_window, "deposit_boxes": bank.deposit_boxes, "bank_sign": bank.bank_sign}


def turned(model, facing):
    y = TURNS[facing]
    return dict({"model": "golfgti:block/" + model}, **({"y": y} if y else {}))


def drops_itself(name):
    lc.write_json(os.path.join(DATA, "loot_table", "blocks", name + ".json"),
                  {"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [{"type": "minecraft:item", "name": "golfgti:" + name}],
                                                         "conditions": [{"condition": "minecraft:survives_explosion"}]}]})


def main():
    for state in SAFE_STATES:
        sh, m = bank.safe(state)
        lc.save_model("bank_safe_" + state, sh, m, "block", None, tex="bank_safe_blown" if state == "blown" else "bank_safe",
                      parent="minecraft:block/block", credit=CREDIT)
    lc.write_json(os.path.join(lc.ASSETS, "blockstates", "bank_safe.json"),
                  {"variants": {"facing=%s,state=%s" % (f, s): turned("bank_safe_" + s, f) for f in TURNS for s in SAFE_STATES}})
    lc.write_json(os.path.join(lc.ASSETS, "models", "item", "bank_safe.json"), {"parent": "golfgti:block/bank_safe_locked"})
    drops_itself("bank_safe")
    for name, build in DECOR.items():
        sh, m = build()
        lc.save_model(name, sh, m, "block", None, parent="minecraft:block/block", credit=CREDIT)
        lc.write_json(os.path.join(lc.ASSETS, "blockstates", name + ".json"), {"variants": {"facing=" + f: turned(name, f) for f in TURNS}})
        lc.write_json(os.path.join(lc.ASSETS, "models", "item", name + ".json"), {"parent": "golfgti:block/" + name})
        drops_itself(name)
    sh, m, disp = bank.lockpick()
    lc.save_model("lockpick", sh, m, "item", disp, credit=CREDIT)
    lc.write_json(os.path.join(DATA, "recipe", "lockpick.json"),
                  {"type": "minecraft:crafting_shaped", "category": "equipment", "pattern": [" N", "NS"],
                   "key": {"N": {"item": "minecraft:iron_nugget"}, "S": {"item": "minecraft:stick"}}, "result": {"id": "golfgti:lockpick", "count": 3}})
    print("bank written")


if __name__ == "__main__":
    main()
