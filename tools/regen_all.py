#!/usr/bin/env python3
"""Single entry point for the asset generators, run in dependency order with the current interpreter.

Run from anywhere:
    python tools/regen_all.py --list            show the steps
    python tools/regen_all.py                   run every step
    python tools/regen_all.py --only fleet,customs
    python tools/regen_all.py --check           run the checked steps, then fail if src/ changed in git

--check is what CI runs. Steps flagged "sounds" need ffmpeg with libvorbis and are skipped by --check, and by a
plain run too unless --sounds is given (encoder output is not reproducible between ffmpeg builds).
"""
import argparse
import os
import subprocess
import sys

TOOLS = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.dirname(TOOLS)

# (name, script, checked by --check, what it writes). Order matters: later steps read what earlier ones wrote.
STEPS = [
    ("assets", "gen_assets.py", True, "Golf mesh, atlases, HUD sheet, icons (previews go to tools/out/)"),
    ("fleet", "gen_fleet.py", True, "fleet meshes, atlas, icons, recipes, fleet.json, lang entries (includes gen_newvehicles, gen_emergency and gen_offroad)"),
    ("customs", "gen_customs.py", True, "workshop part meshes and atlases, paint and livery overlays"),
    ("shading", "gen_shading.py", True, "the sky-over-ground strip the lacquer and glass mirror"),
    ("collision", "gen_collision.py", True, "data/golfgti/collision.json, measured from the meshes above"),
    ("items", "gen_items.py", True, "workshop item and fuel pump textures, models, recipes"),
    ("gore", "gen_gore.py", True, "blood on players and the wound overlays"),
    ("melee", "gen_melee.py", True, "the machete, fire axe, sledgehammer and brass knuckles: models, sheets, and a bloody sheet for each"),
    ("shotgun", "gen_shotgun.py", True, "the shotgun: its models, one for each place of the fore-end, its sheet and the shells"),
    ("revolver", "gen_revolver.py", True, "the revolver: its models, cut from the shotgun's sheet, and its round"),
    ("guns", "gen_guns.py", True, "the pistol, submachine gun, carbine, assault rifle, sniper rifle and sawn-off, their rounds, and the gun shop's fittings"),
    ("dynamite", "gen_dynamite.py", True, "the stick of dynamite: its sheet, and a model for each length of the burning fuse"),
    ("crime", "gen_crime.py", True, "the scar overlay, the interrogation chair's item model and loot table, the cache's blockstate"),
    ("looks", "gen_looks.py", True, "the 1.69 to 1.75 items and furniture as detailed models of the real objects: restraints, blindfold, gag, clamps, candle, camera, tape, collar, leash, rope, ledger, placard, note, lighter, Molotov (unlit and lit), the cross, stocks, chair and cache; their recipes, loot tables and block states"),
    ("bank", "gen_bank.py", True, "the bank's safe in its four states, the teller's counter, the deposit boxes, the sign and the lock picks"),
    ("law", "gen_law.py", True, "the skins of the bank's guards and the village constables, their spawn eggs' models"),
    ("armor", "gen_armor.py", True, "the plate carrier and the ballistic helmet: their models and sheets (worn and in the hand), the flat armour layers, their recipes"),
    ("damage", "gen_damage.py", True, "crack, scratch, dirt, rain drop and blood overlay textures"),
    ("fx", "gen_fx.py", True, "particle sprites and their definitions, lamp glow, light pool and skid tread textures"),
    ("gui", "gen_gui.py", True, "instrument cluster sheet and the shared screen widgets"),
    ("machinery", "gen_machinery.py", True, "tow rope icon"),
    ("trailer", "gen_trailer.py", True, "car trailer mesh, texture and item icon (uses gen_fleet helpers, writes its own atlas)"),
    ("customs_art", "gen_customs_art.py", True, "workshop backdrop, icons, UI, block art and data"),
    ("village_art", "gen_village_art.py", True, "dealer desk texture and villager outfits"),
    ("citizens", "gen_citizens.py", True, "the people of the villages: their skins, the same in underwear, and what each trade wears"),
    ("village_blocks", "gen_village_blocks.py", True, "village furniture blocks, shopkeepers, lang entries"),
    ("faces", "gen_faces.py", True, "lids, smile and open-mouth sheets for every skin; run after the steps that paint skins"),
    ("village", "gen_village.py", True, "village structure templates (.nbt)"),
    ("proving_ground", "gen_proving_ground.py", True, "proving ground function and plan image"),
    ("tracks", "gen_tracks.py", True, "race track functions (reads gen_proving_ground helpers)"),
    ("rally", "gen_rally.py", True, "rally stage functions and plan images, the stage start and finish blocks (reads gen_tracks helpers)"),
    ("city", "gen_city.py", True, "city function and plan image (reads gen_proving_ground helpers)"),
    ("customs_lang", "gen_customs_lang.py", True, "customs entries in the lang files and sounds.json; run after the steps that write lang"),
    ("sounds", "gen_sounds.py", False, "sounds (.ogg), needs numpy and ffmpeg with libvorbis"),
    ("customs_sounds", "gen_customs_sounds.py", False, "workshop and tuning-part sounds (.ogg), needs ffmpeg with libvorbis"),
]


# Committed outputs that the current scripts do not reproduce; --check ignores them. Empty: everything is
# reproducible (checked with numpy 2.5.5, Pillow 13.0.0).
KNOWN_STALE = set()


# OpenBLAS picks its matrix kernels from the CPU it runs on, and they round differently (a pixel off by one in
# the icons, -0.0 for 0.0 in a mesh), so the same commit passed on one CI runner and failed on another. Pin one
# kernel that every AVX2 x86-64 machine has. Set OPENBLAS_CORETYPE yourself to override.
ENV = dict(os.environ)
ENV.setdefault("OPENBLAS_CORETYPE", "Haswell")


def run(step, interpreter):
    name, script = step[0], step[1]
    print("== %s: %s" % (name, script), flush=True)
    subprocess.run([interpreter, os.path.join("tools", script)], cwd=ROOT, check=True, env=ENV)


def changed_under_src():
    out = subprocess.run(["git", "status", "--porcelain", "--", "src"], cwd=ROOT, check=True,
                         capture_output=True, text=True).stdout
    return [line for line in out.splitlines() if line.strip() and line[3:] not in KNOWN_STALE]


def main():
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--list", action="store_true", help="show the steps and exit")
    ap.add_argument("--only", help="comma-separated step names to run, in the order listed by --list")
    ap.add_argument("--sounds", action="store_true", help="include the ffmpeg-based sound steps in a plain run")
    ap.add_argument("--check", action="store_true",
                    help="run the checked steps, then exit 1 if git shows changes under src/")
    args = ap.parse_args()

    if args.list:
        for name, script, checked, note in STEPS:
            print("%-15s %-24s %-8s %s" % (name, script, "checked" if checked else "manual", note))
        return 0

    known = [s[0] for s in STEPS]
    if args.only:
        wanted = [n.strip() for n in args.only.split(",") if n.strip()]
        for n in wanted:
            if n not in known:
                ap.error("unknown step %r (see --list)" % n)
        steps = [s for s in STEPS if s[0] in wanted]
    elif args.check:
        steps = [s for s in STEPS if s[2]]
    elif args.sounds:
        steps = list(STEPS)
    else:
        steps = [s for s in STEPS if s[2]]

    if args.check and changed_under_src():
        print("The working tree already has changes under src/; commit or stash them first:", file=sys.stderr)
        print("\n".join(changed_under_src()), file=sys.stderr)
        return 2

    for step in steps:
        run(step, sys.executable)

    if args.check:
        changed = changed_under_src()
        if changed:
            print("\nGenerated assets differ from the committed ones:", file=sys.stderr)
            print("\n".join(changed), file=sys.stderr)
            return 1
        print("\nGenerated assets are up to date.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
