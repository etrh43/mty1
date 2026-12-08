"""The furniture and the people of the village car shop and garage.

Writes, for the nine blocks (dealership sign, price board, key cabinet, showroom tile, tyre stack, tool chest,
oil drum, traffic cone, roller shutter): textures, block and item models, blockstates, loot tables and recipes;
for the two shopkeepers (car dealer, garage mechanic): their skins and spawn egg models; and the names of all
of them in both language files.

Models are drawn facing north; faces without a "uv" take the part of the texture they lie over, so each
texture is painted where its box stands. The boxes that can be walked into are repeated in Village.java.

Needs Pillow:  python3 tools/gen_village_blocks.py
"""
import json
import os
import random

from PIL import Image, ImageDraw

import block_art
import block_art2
import block_art3
import block_art4
import club_art
import dancer_art
import item_icons
import skin_chars

ROOT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources")
ASSETS = os.path.join(ROOT, "assets", "golfgti")
DATA = os.path.join(ROOT, "data", "golfgti")
SIDES = ("north", "south", "east", "west")


def write_json(obj, *path):
    p = os.path.join(*path)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write("\n")


def save(img, *path):
    p = os.path.join(ASSETS, "textures", *path)
    os.makedirs(os.path.dirname(p), exist_ok=True)
    img.save(p)


def shade(colour, by):
    return tuple(max(0, min(255, c + by)) for c in colour[:3]) + (255,)


def canvas(base, spread, seed, size=16):
    rnd = random.Random(seed)
    img = Image.new("RGBA", (size, size))
    for x in range(size):
        for y in range(size):
            img.putpixel((x, y), shade(base, rnd.randint(-spread, spread)))
    return img


def rect(img, x0, y0, x1, y1, colour, spread=0, seed=1):
    """Fills x0..x1, y0..y1 inclusive."""
    rnd = random.Random(seed)
    for x in range(x0, x1 + 1):
        for y in range(y0, y1 + 1):
            img.putpixel((x, y), shade(colour, rnd.randint(-spread, spread) if spread else 0))


# ---------------------------------------------------------------- models

def element(box, faces, shade_faces=True):
    """box = (x0, y0, z0, x1, y1, z1); faces = {side: texture or (texture, uv)}."""
    out = {"from": list(box[:3]), "to": list(box[3:]), "faces": {}}
    if not shade_faces:
        out["shade"] = False
    for side, tex in faces.items():
        if isinstance(tex, tuple):
            out["faces"][side] = {"uv": list(tex[1]), "texture": "#" + tex[0]}
        else:
            out["faces"][side] = {"texture": "#" + tex}
    return out


def faces(side="side", up="top", down=None, **over):
    f = {s: side for s in SIDES}
    f["up"] = up
    f["down"] = down or up
    f.update(over)
    return {k: v for k, v in f.items() if v}


def model(name, textures, elements, particle=None):
    tex = {k: "golfgti:block/" + v for k, v in textures.items()}
    tex["particle"] = "golfgti:block/" + (particle or next(iter(textures.values())))
    write_json({"parent": "minecraft:block/block", "textures": tex, "elements": elements}, ASSETS, "models", "block", name + ".json")


def facing_state(name):
    write_json({"variants": {"facing=" + side: dict({"model": "golfgti:block/" + name}, **({"y": y} if y else {}))
                             for side, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270))}},
               ASSETS, "blockstates", name + ".json")


def block_item(name):
    write_json({"parent": "golfgti:block/" + name}, ASSETS, "models", "item", name + ".json")


def loot(name, entry=None):
    entry = entry or {"type": "minecraft:item", "name": "golfgti:" + name}
    write_json({"type": "minecraft:block", "pools": [{"rolls": 1, "entries": [entry],
                                                     "conditions": [{"condition": "minecraft:survives_explosion"}]}]},
               DATA, "loot_table", "blocks", name + ".json")


def recipe(name, pattern, key, count=1):
    write_json({"type": "minecraft:crafting_shaped", "category": "misc", "pattern": pattern,
                "key": {k: {"item": "minecraft:" + v} for k, v in key.items()},
                "result": {"id": "golfgti:" + name, "count": count}}, DATA, "recipe", name + ".json")


# ---------------------------------------------------------------- the car shop

def save_all(textures):
    for name, sprite in textures.items():
        save(sprite.image(), "block", name + ".png")


def dealership_sign():
    """A lit board three blocks wide, hung by its middle block: CARS in neon on blue between two little cars."""
    save(block_art4.sign_sheet().image(), "block", "dealership_sign.png")
    casing = ("all", [0, 3, 12, 3.75])
    end = ("all", [0, 3, 0.75, 4.25])
    model("dealership_sign", {"all": "dealership_sign"}, [element(
        (-16, 3, 13, 32, 13, 16),
        {"north": ("all", [0, 0, 12, 2.5]), "south": ("all", [0, 3, 12, 4.25]), "east": end, "west": end, "up": casing, "down": casing},
        shade_faces=False)])
    facing_state("dealership_sign")
    save(item_icons.dealership_sign_icon().image(), "item", "dealership_sign.png")
    write_json({"parent": "minecraft:item/generated", "textures": {"layer0": "golfgti:item/dealership_sign"}}, ASSETS, "models", "item", "dealership_sign.json")
    loot("dealership_sign")
    recipe("dealership_sign", ["GGG", "BRW", "III"], {"G": "glass_pane", "B": "blue_dye", "R": "glowstone_dust", "W": "white_dye", "I": "iron_nugget"})


def price_board():
    """A price card on a stand beside a car on show."""
    save_all(block_art4.price_board_textures())
    write_json(block_art4.price_board_model(), ASSETS, "models", "block", "price_board.json")
    facing_state("price_board")
    block_item("price_board")
    loot("price_board")
    recipe("price_board", ["PPP", "PKP", " S "], {"P": "paper", "K": "black_dye", "S": "stick"})


def key_cabinet():
    """The steel cabinet on the wall behind the desk, its door open on rows of keys."""
    save_all(block_art4.key_cabinet_textures())
    write_json(block_art4.key_cabinet_model(), ASSETS, "models", "block", "key_cabinet.json")
    facing_state("key_cabinet")
    block_item("key_cabinet")
    loot("key_cabinet")
    recipe("key_cabinet", ["III", "IHI", "III"], {"I": "iron_nugget", "H": "tripwire_hook"})


def showroom_tile():
    """Polished chequered floor."""
    save(block_art.showroom_tile().image(), "block", "showroom_tile.png")
    write_json({"parent": "minecraft:block/cube_all", "textures": {"all": "golfgti:block/showroom_tile"}}, ASSETS, "models", "block", "showroom_tile.json")
    write_json({"variants": {"": {"model": "golfgti:block/showroom_tile"}}}, ASSETS, "blockstates", "showroom_tile.json")
    block_item("showroom_tile")
    loot("showroom_tile")
    recipe("showroom_tile", ["WG", "GW"], {"W": "white_concrete", "G": "gray_concrete"}, 4)


# ---------------------------------------------------------------- the garage

def tyre_stack():
    """One to three tyres lying flat."""
    save_all(block_art.tyre_stack_textures())
    variants = {}
    for n, mdl in block_art.tyre_stack_models().items():
        write_json(mdl, ASSETS, "models", "block", "tyre_stack_%d.json" % n)
        variants["tyres=%d" % n] = {"model": "golfgti:block/tyre_stack_%d" % n}
    write_json({"variants": variants}, ASSETS, "blockstates", "tyre_stack.json")
    write_json({"parent": "golfgti:block/tyre_stack_2"}, ASSETS, "models", "item", "tyre_stack.json")
    counts = [{"function": "minecraft:set_count", "count": n, "add": False,
               "conditions": [{"condition": "minecraft:block_state_property", "block": "golfgti:tyre_stack", "properties": {"tyres": str(n)}}]}
              for n in (2, 3)]
    loot("tyre_stack", {"type": "minecraft:item", "name": "golfgti:tyre_stack", "functions": counts})
    recipe("tyre_stack", [" K ", "K K", " K "], {"K": "dried_kelp"}, 2)


def tool_chest():
    """A red roller cabinet: four drawers, a worktop with a spanner left on it, castors."""
    save_all(block_art3.chest_textures())
    write_json(block_art3.chest_model(), ASSETS, "models", "block", "tool_chest.json")
    facing_state("tool_chest")
    block_item("tool_chest")
    loot("tool_chest")
    recipe("tool_chest", ["RRR", "ICI", "I I"], {"R": "red_dye", "I": "iron_ingot", "C": "chest"})


def oil_drum():
    """A blue steel drum, a true octagon with chimes and beads rolled in, a yellow label, a lid with two bungs."""
    save_all(block_art2.oil_drum_textures())
    model("oil_drum", {"side": "oil_drum_side", "top": "oil_drum_top"}, club_art.drum_elements(), particle="oil_drum_side")
    facing_state("oil_drum")
    block_item("oil_drum")
    loot("oil_drum")
    recipe("oil_drum", ["IBI", "I I", "III"], {"I": "iron_ingot", "B": "blue_dye"}, 2)


def traffic_cone():
    """An orange cone with a white band on a black foot."""
    save_all(block_art3.cone_textures())
    write_json(block_art3.cone_model(), ASSETS, "models", "block", "traffic_cone.json")
    facing_state("traffic_cone")
    block_item("traffic_cone")
    loot("traffic_cone")
    recipe("traffic_cone", [" O ", "OWO"], {"O": "orange_wool", "W": "white_wool"}, 4)


def roller_shutter():
    """Slats of a garage door: a sheet of rolled slats between two guide rails."""
    save_all(block_art4.roller_shutter_textures())
    write_json(block_art4.roller_shutter_model(), ASSETS, "models", "block", "roller_shutter.json")
    facing_state("roller_shutter")
    block_item("roller_shutter")
    loot("roller_shutter")
    recipe("roller_shutter", ["NNN", "III", "NNN"], {"N": "iron_nugget", "I": "iron_ingot"}, 8)


# ---------------------------------------------------------------- the shopkeepers

def car_dealer():
    save(skin_chars.car_dealer(), "entity", "npc", "car_dealer.png")


def garage_mechanic():
    save(skin_chars.garage_mechanic(), "entity", "npc", "garage_mechanic.png")


# ---------------------------------------------------------------- the Vanilla Unicorn

GLYPHS = {
    "V": ["10001", "10001", "10001", "10001", "01010", "01010", "00100"],
    "A": ["01110", "10001", "10001", "11111", "10001", "10001", "10001"],
    "N": ["10001", "11001", "10101", "10101", "10011", "10001", "10001"],
    "I": ["01110", "00100", "00100", "00100", "00100", "00100", "01110"],
    "L": ["10000", "10000", "10000", "10000", "10000", "10000", "11111"],
    "U": ["10001", "10001", "10001", "10001", "10001", "10001", "01110"],
    "C": ["01110", "10001", "10000", "10000", "10000", "10001", "01110"],
    "O": ["01110", "10001", "10001", "10001", "10001", "10001", "01110"],
    "R": ["11110", "10001", "10001", "11110", "10100", "10010", "10001"],
}


def unicorn_sign():
    """A lit board three blocks wide and one high, hung by its middle block: VANILLA UNICORN in pink neon beside a unicorn's head.

    256x256 sheet at 4 px a model unit: the board in the top left 192x64, its back below it, the casing strip at y 132..144.
    """
    from PIL import ImageFilter
    night, pink, white = (22, 10, 34, 255), (255, 84, 170, 255), (255, 226, 240, 255)
    sheet = Image.new("RGBA", (256, 256), night)
    tubes = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    d = ImageDraw.Draw(tubes)
    for row, word in enumerate(("VANILLA", "UNICORN")):
        for i, ch in enumerate(word):
            for r, bits in enumerate(GLYPHS[ch]):
                for c, b in enumerate(bits):
                    if b == "1":
                        x, y = 60 + i * 18 + c * 3, 8 + row * 27 + r * 3
                        d.rectangle((x, y, x + 2, y + 2), fill=pink)
    # the unicorn's head in outline, looking right, its horn in gold
    d.line(((14, 56), (14, 34), (22, 22), (36, 20), (46, 30), (50, 42), (44, 46), (34, 40), (30, 56)), fill=white, width=2)
    d.line(((22, 22), (20, 12), (28, 20)), fill=white, width=2)                                               # ear
    d.line(((34, 20), (46, 4)), fill=(255, 214, 100, 255), width=3)                                           # horn
    d.rectangle((36, 28, 38, 30), fill=pink)                                                                  # eye
    d.line(((14, 34), (8, 44), (10, 56)), fill=pink, width=2)                                                 # mane
    glow = tubes.filter(ImageFilter.GaussianBlur(3))
    sheet.alpha_composite(glow)
    sheet.alpha_composite(tubes)
    core = Image.new("RGBA", (256, 256), (0, 0, 0, 0))
    dc = ImageDraw.Draw(core)
    for row, word in enumerate(("VANILLA", "UNICORN")):
        for i, ch in enumerate(word):
            for r, bits in enumerate(GLYPHS[ch]):
                for c, b in enumerate(bits):
                    if b == "1":
                        dc.point((60 + i * 18 + c * 3 + 1, 8 + row * 27 + r * 3 + 1), fill=white)
    sheet.alpha_composite(core)
    ImageDraw.Draw(sheet).rectangle((0, 0, 191, 63), outline=(120, 40, 110, 255))
    # outside the board: the back and the casing, plain dark steel
    paint = ImageDraw.Draw(sheet)
    paint.rectangle((0, 64, 255, 255), fill=(34, 30, 44, 255))
    paint.rectangle((192, 0, 255, 63), fill=(34, 30, 44, 255))
    paint.rectangle((0, 64, 191, 127), outline=(58, 52, 72, 255))
    # the neon buzzes: the sheet is a strip of four states, a dim flutter, the tube of the C dying, and a blink out
    def dimmed(factor, box=(0, 0, 191, 63)):
        out = sheet.copy()
        for x in range(box[0], box[2] + 1):
            for y in range(box[1], box[3] + 1):
                p = sheet.getpixel((x, y))
                out.putpixel((x, y), tuple(int(night[i] + (p[i] - night[i]) * factor) for i in range(3)) + (255,))
        return out
    strip = Image.new("RGBA", (256, 256 * 4))
    for i, frame in enumerate((sheet, dimmed(0.6), dimmed(0.22, (112, 34, 130, 62)), dimmed(0.12, (56, 4, 190, 60)))):
        strip.paste(frame, (0, 256 * i))
    save(strip, "block", "unicorn_sign.png")
    flicker = [(0, 70), (1, 2), (0, 3), (1, 2), (0, 100), (2, 3), (0, 2), (2, 2), (0, 2), (2, 4), (0, 80), (3, 1), (0, 2), (3, 1), (0, 60)]
    write_json({"animation": {"frametime": 1, "frames": [{"index": i, "time": t} for i, t in flicker]}}, ASSETS, "textures", "block", "unicorn_sign.png.mcmeta")
    casing = ("all", [0, 8.25, 12, 9])
    end = ("all", [0, 8.25, 0.75, 12.25])
    model("unicorn_sign", {"all": "unicorn_sign"}, [element(
        (-16, 0, 13, 32, 16, 16),
        {"north": ("all", [0, 0, 12, 4]), "south": ("all", [0, 4, 12, 8]), "east": end, "west": end, "up": casing, "down": casing},
        shade_faces=False)])
    facing_state("unicorn_sign")
    icon = sheet.crop((0, 0, 192, 64)).resize((32, 11), Image.LANCZOS)
    item = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    item.paste(icon, (0, 10))
    save(item, "item", "unicorn_sign.png")
    write_json({"parent": "minecraft:item/generated", "textures": {"layer0": "golfgti:item/unicorn_sign"}}, ASSETS, "models", "item", "unicorn_sign.json")
    loot("unicorn_sign")
    recipe("unicorn_sign", ["GGG", "PRM", "III"], {"G": "glass_pane", "P": "pink_dye", "R": "glowstone_dust", "M": "magenta_dye", "I": "iron_nugget"})


def dance_pole():
    """A polished brass pole a block high, on a flange with a band and a collar: stood on one another the joints read as couplings."""
    save(club_art.brass_sheet(), "block", "dance_pole.png")
    model("dance_pole", {"all": "dance_pole"}, club_art.pole_elements())
    facing_state("dance_pole")
    block_item("dance_pole")
    loot("dance_pole")
    recipe("dance_pole", ["G", "G", "G"], {"G": "gold_ingot"}, 3)


def velvet_rope():
    """A red rope sagging between two brass stands, across the way to the VIP room."""
    save(club_art.rope_sheet(), "block", "velvet_rope.png")
    model("velvet_rope", {"all": "velvet_rope"}, club_art.rope_elements())
    facing_state("velvet_rope")
    block_item("velvet_rope")
    loot("velvet_rope")
    recipe("velvet_rope", ["GWG", "G G"], {"G": "gold_nugget", "W": "red_wool"}, 2)


STAGE_LIGHT_COLOURS = ((255, 79, 176), (79, 216, 255), (160, 96, 255), (255, 176, 64))  # StageLightBlock.COLOURS


def stage_light():
    """A spot hung from the ceiling: clamp, yoke, a finned can with a hood, and a lens of the beam's colour, one model a colour."""
    variants = {}
    for i, colour in enumerate(STAGE_LIGHT_COLOURS):
        name = "stage_light_%d" % i
        save(club_art.light_sheet(colour), "block", name + ".png")
        model(name, {"all": name}, club_art.light_elements())
        for side in SIDES:
            variants["colour=%d,facing=%s" % (i, side)] = {"model": "golfgti:block/" + name}
    write_json({"variants": variants}, ASSETS, "blockstates", "stage_light.json")
    write_json({"parent": "golfgti:block/stage_light_0"}, ASSETS, "models", "item", "stage_light.json")
    loot("stage_light")
    recipe("stage_light", ["III", "IGI", " P "], {"I": "iron_nugget", "G": "glowstone_dust", "P": "glass_pane"}, 2)


def club_speaker():
    """A PA cabinet: steel corners and a rail round a recessed baffle, a woofer cone and a horn tweeter built from steps, a carrying
    pocket with a grip in each side, a lamp. While it plays (on) the sheet is animated, the cone pumping with the 96 BPM beat."""
    meta = club_art.speaker_textures()
    write_json(meta, ASSETS, "textures", "block", "club_speaker.png.mcmeta")
    states = {}
    for on in (True, False):
        name = "club_speaker" if on else "club_speaker_off"
        model(name, {"all": name}, club_art.speaker_elements(), particle="club_speaker_off")
        for facing, y in (("north", 0), ("east", 90), ("south", 180), ("west", 270)):
            states["facing=%s,on=%s" % (facing, "true" if on else "false")] = dict({"model": "golfgti:block/" + name}, **({"y": y} if y else {}))
    write_json({"variants": states}, ASSETS, "blockstates", "club_speaker.json")
    block_item("club_speaker")
    loot("club_speaker")
    recipe("club_speaker", ["WWW", "WNW", "WWW"], {"W": "black_wool", "N": "note_block"})


def stage_curtain():
    """Velvet in pleats, built as slanting slabs inside the two pixels of the block, tiling up and sideways."""
    save(club_art.curtain_sheet(), "block", "stage_curtain.png")
    model("stage_curtain", {"all": "stage_curtain"}, club_art.curtain_elements())
    facing_state("stage_curtain")
    block_item("stage_curtain")
    loot("stage_curtain")
    recipe("stage_curtain", ["WWW", "WWW"], {"W": "red_wool"}, 6)


def gloryhole():
    """A stall panel with a hole in it, against the back of its block."""
    save(club_art.gloryhole_sheet(), "block", "gloryhole.png")
    model("gloryhole", {"all": "gloryhole"}, club_art.gloryhole_elements())
    facing_state("gloryhole")
    block_item("gloryhole")
    loot("gloryhole")
    recipe("gloryhole", ["PPP", "P P", "PPP"], {"P": "dark_oak_planks"}, 1)


def stall_window():
    """The stall panel of the 1.67.0 clubs: a thin panel mid-block with a wide low window, for a body on the far side to show through."""
    save(club_art.gloryhole_sheet(), "block", "stall_window.png")
    model("stall_window", {"all": "stall_window"}, club_art.stall_window_elements())
    facing_state("stall_window")
    block_item("stall_window")
    loot("stall_window")
    recipe("stall_window", ["PPP", "P P", "PPP"], {"P": "spruce_planks"}, 1)


def stall_hole():
    """The glory stall's wall of the 1.68.0 clubs: a thin panel flush with the front of the block with an opening in it, and open air behind."""
    save(club_art.gloryhole_sheet(), "block", "stall_hole.png")
    model("stall_hole", {"all": "stall_hole"}, club_art.stall_hole_elements())
    facing_state("stall_hole")
    block_item("stall_hole")
    loot("stall_hole")
    recipe("stall_hole", ["PPP", "P P", "PPP"], {"P": "dark_oak_planks"}, 1)


def stall_ledge():
    """The ledge behind a stall window, three quarters of a block high."""
    save(club_art.gloryhole_sheet(), "block", "stall_ledge.png")
    model("stall_ledge", {"all": "stall_ledge"}, club_art.stall_ledge_elements())
    facing_state("stall_ledge")
    block_item("stall_ledge")
    loot("stall_ledge")
    recipe("stall_ledge", ["PPP", "P P"], {"P": "spruce_planks"}, 1)


def toilet():
    """A porcelain toilet: bowl, seat, cistern."""
    save(club_art.toilet_sheet(), "block", "toilet.png")
    model("toilet", {"all": "toilet"}, club_art.toilet_elements())
    facing_state("toilet")
    block_item("toilet")
    loot("toilet")
    recipe("toilet", [" Q ", "QCQ", "QQQ"], {"Q": "quartz_block", "C": "cauldron"}, 1)


def icon_item(name, sprite):
    """A 32x32 item icon from the shared pixel-art toolkit, with its generated-item model."""
    save(sprite.image(), "item", name + ".png")
    write_json({"parent": "minecraft:item/generated", "textures": {"layer0": "golfgti:item/" + name}}, ASSETS, "models", "item", name + ".json")


def vip_room():
    """What the VIP room adds for the hand: the pass that opens the rope, and the champagne poured there."""
    icon_item("vip_pass", item_icons.vip_pass())
    icon_item("champagne", item_icons.champagne())


def bartender():
    save(skin_chars.bartender(), "entity", "npc", "bartender.png")


def gunsmith():
    save(skin_chars.gunsmith(), "entity", "npc", "gunsmith.png")


def patrons():
    for i in range(len(skin_chars.PATRONS)):
        save(skin_chars.patron(i), "entity", "npc", "patron_%d.png" % i)


def dancer():
    for look, (name, *_) in enumerate(dancer_art.LOOKS):
        for c, costume in enumerate(dancer_art.COSTUMES):
            save(dancer_art.skin(look, c), "entity", "npc", "dancer_%s_%s.png" % (name, costume))


# ---------------------------------------------------------------- names

NAMES = {
    "block.golfgti.dealership_sign": ("Car Shop Sign", "Вывеска автосалона"),
    "block.golfgti.price_board": ("Price Board", "Стойка с ценником"),
    "block.golfgti.key_cabinet": ("Key Cabinet", "Шкафчик для ключей"),
    "block.golfgti.showroom_tile": ("Showroom Tile", "Плитка автосалона"),
    "block.golfgti.tyre_stack": ("Stack of Tyres", "Стопка покрышек"),
    "block.golfgti.tool_chest": ("Tool Chest", "Инструментальная тележка"),
    "block.golfgti.oil_drum": ("Oil Drum", "Бочка с маслом"),
    "block.golfgti.traffic_cone": ("Traffic Cone", "Дорожный конус"),
    "block.golfgti.roller_shutter": ("Roller Shutter", "Рольставни"),
    "entity.golfgti.car_dealer": ("Car Dealer", "Продавец автосалона"),
    "entity.golfgti.garage_mechanic": ("Garage Mechanic", "Автомеханик"),
    "item.golfgti.car_dealer_spawn_egg": ("Car Dealer Spawn Egg", "Яйцо призыва продавца автосалона"),
    "item.golfgti.garage_mechanic_spawn_egg": ("Garage Mechanic Spawn Egg", "Яйцо призыва автомеханика"),
    "block.golfgti.unicorn_sign": ("Vanilla Unicorn Sign", "Вывеска «Vanilla Unicorn»"),
    "block.golfgti.dance_pole": ("Dance Pole", "Шест для танцев"),
    "entity.golfgti.bartender": ("Bartender", "Бармен"),
    "entity.golfgti.dancer": ("Dancer", "Танцовщица"),
    "entity.golfgti.patron": ("Patron", "Посетитель"),
    "item.golfgti.patron_spawn_egg": ("Patron Spawn Egg", "Яйцо призыва посетителя"),
    "message.golfgti.patron_talk_0": ("%s: Best night of the week.", "%s: Лучший вечер недели."),
    "message.golfgti.patron_talk_1": ("%s: She's something, isn't she?", "%s: Хороша, правда?"),
    "message.golfgti.patron_talk_2": ("%s: The barman pours them strong here.", "%s: Бармен здесь наливает крепко."),
    "message.golfgti.patron_talk_3": ("%s: Tip the girls. They remember.", "%s: Не жалей чаевых. Девушки это помнят."),
    "message.golfgti.patron_talk_4": ("%s: Wait for the last set. That's when it gets loud.", "%s: Дождись последнего сета. Тогда здесь шумно."),
    "message.golfgti.patron_talk_5": ("%s: You're in my light.", "%s: Ты мне сцену загораживаешь."),
    "item.golfgti.bartender_spawn_egg": ("Bartender Spawn Egg", "Яйцо призыва бармена"),
    "item.golfgti.dancer_spawn_egg": ("Dancer Spawn Egg", "Яйцо призыва танцовщицы"),
    "entity.golfgti.streetwalker": ("Streetwalker", "Ночная бабочка"),
    "item.golfgti.streetwalker_spawn_egg": ("Streetwalker Spawn Egg", "Яйцо призыва ночной бабочки"),
    "golfgti.streetwalker.offer": ("%s: %s emeralds", "%s: %s изумрудов"),
    "golfgti.streetwalker.service.company": ("A kiss and a cuddle", "Поцелуй и объятия"),
    "golfgti.streetwalker.service.quick": ("A quick one", "По-быстрому"),
    "golfgti.streetwalker.service.night": ("The whole night", "На всю ночь"),
    "golfgti.streetwalker.leave": ("Not tonight", "Не сегодня"),
    "message.golfgti.streetwalker_short": ("%s wants %s emeralds for that", "%s хочет за это %s изумрудов"),
    "message.golfgti.streetwalker_coming": ("%s takes your emeralds and comes over", "%s берёт изумруды и подходит"),
    "message.golfgti.streetwalker_refund": ("%s gives your emeralds back", "%s возвращает изумруды"),
    "message.golfgti.streetwalker_done": ("%s leaves you feeling wonderful", "После %s вы чувствуете себя прекрасно"),
    "block.golfgti.gloryhole": ("Stall Panel", "Перегородка с отверстием"),
    "block.golfgti.stall_window": ("Stall Window Panel", "Перегородка с окном"),
    "block.golfgti.stall_ledge": ("Stall Ledge", "Полка кабинки"),
    "block.golfgti.stall_hole": ("Glory Stall Wall", "Стенка кабинки с отверстием"),
    "block.golfgti.urine_puddle": ("Puddle", "Лужа"),
    "key.golfgti.relieve": ("Relieve yourself (hold)", "Справить нужду (удерживать)"),
    "golfgti.bladder": ("Bladder", "Мочевой пузырь"),
    "message.golfgti.relief_off": ("That is not done in this world", "В этом мире так не делают"),
    "message.golfgti.relief_empty": ("Nothing to let out", "Нечего выпускать"),
    "message.golfgti.relief_child": ("Not with a child about", "Только не при детях"),
    "message.golfgti.relief_urgent": ("You need to go", "Пора бы сходить в туалет"),
    "message.golfgti.indecent_scold": ("%s: Not in here! Put it away!", "%s: Не здесь! Уберите это!"),
    "message.golfgti.indecent_on_me": ("%s: How dare you!", "%s: Да как вы смеете!"),
    "message.golfgti.thrown_out": ("%s throws you out and tells you not to come back for a while", "%s выставляет вас за дверь: не появляйтесь здесь какое-то время"),
    "message.golfgti.service_refused": ("%s will have nothing to do with you for now", "%s сейчас не желает иметь с вами дело"),
    "block.golfgti.toilet": ("Toilet", "Унитаз"),
    "golfgti.dancer.bedroom": ("To the bedroom: %s emeralds", "В спальню: %s изумрудов"),
    "message.golfgti.bedroom_follow": ("%s takes your hand: follow her to the bedroom", "%s берёт вас за руку: идите за ней в спальню"),
    "message.golfgti.bedroom_none": ("This club has no bedroom", "В этом клубе нет спальни"),
    "message.golfgti.bedroom_refund": ("%s could not take you there: your emeralds are back", "%s не смогла вас туда отвести: изумруды возвращены"),
    "message.golfgti.stall_none": ("Nobody is free on the other side just now", "По ту сторону сейчас никого нет"),
    "message.golfgti.stall_short": ("It costs %s emeralds", "Это стоит %s изумрудов"),
    "message.golfgti.stall_refund": ("It did not come to anything: your emeralds are back", "Не вышло: изумруды возвращены"),
    "golfgti.position.glory.0": ("From behind", "Сзади"),
    "golfgti.position.glory.1": ("From behind, anal", "Сзади, в анус"),
    "golfgti.position.glory.2": ("Your mouth on her", "Твой рот на ней"),
    "golfgti.position.glory.3": ("Your hand on her", "Твоя рука на ней"),
    "key.golfgti.safeword": ("Safeword (ends any scene at once)", "Стоп-слово (мгновенно прекращает любую сцену)"),
    "golfgti.position.11.man": ("Tie them to the bed / untie", "Привязать к кровати / развязать"),
    "golfgti.position.11.woman": ("Tie them to the bed / untie", "Привязать к кровати / развязать"),
    "item.golfgti.vibrator": ("Vibrator", "Вибратор"),
    "item.golfgti.wand": ("Wand Massager", "Вибромассажёр"),
    "item.golfgti.plug": ("Plug", "Пробка"),
    "item.golfgti.strap_on": ("Strap-on", "Страпон"),
    "golfgti.position.fore.0": ("Kiss", "Целовать"),
    "golfgti.position.fore.1": ("Undress each other", "Раздеть друг друга"),
    "golfgti.position.fore.2": ("Massage", "Массаж"),
    "golfgti.position.toy.on": ("Toy on them", "Ласкать игрушкой"),
    "golfgti.position.toy.along": ("Toy alongside / away", "Игрушка заодно / убрать"),
    "golfgti.position.toy.plug": ("Plug in / out", "Пробка: вставить / вынуть"),
    "golfgti.position.lead": ("They lead / you lead", "Ведёт партнёр / ведёте вы"),
    "message.golfgti.fore_asks": ("%s: Not so fast. Kiss me first.", "%s: Не так быстро. Сначала поцелуй меня."),
    "message.golfgti.fore_rushed": ("%s goes along with it, but you are rushing", "%s уступает, но вы слишком торопитесь"),
    "message.golfgti.lead_not": ("%s does not do that", "%s этим не занимается"),
    "message.golfgti.lead_yours": ("You lead again", "Снова ведёте вы"),
    "message.golfgti.lead_refused": ("%s would rather you led", "%s предпочитает, чтобы вели вы"),
    "message.golfgti.lead_no_strap": ("You have no strap-on for them to wear", "У вас нет страпона для партнёра"),
    "message.golfgti.lead_theirs": ("%s will lead: choose the act", "%s поведёт: выберите позу"),
    "message.golfgti.toy_none": ("You have no toy for that", "У вас нет подходящей игрушки"),
    "message.golfgti.plug_in": ("%s takes the plug", "%s принимает пробку"),
    "message.golfgti.plug_out": ("The plug comes out", "Пробка вынута"),
    "message.golfgti.toy_away": ("You put the toy away", "Вы убираете игрушку"),
    "message.golfgti.toy_no_act": ("That is for when you are at it", "Это уместно во время акта"),
    "message.golfgti.toy_along": ("You bring the toy to it as you go on", "Вы пускаете в ход игрушку, не останавливаясь"),
    "message.golfgti.toy_refused": ("%s does not want that", "%s этого не хочет"),
    "message.golfgti.toy_menu": ("In a scene, the toys are at the menu of positions", "Во время сцены игрушки выбираются в меню поз"),
    "message.golfgti.toy_alone": ("You take a while to yourself", "Вы уделяете время себе"),
    "message.golfgti.solitude_peek": ("%s thinks she is alone. Stay low and keep your distance", "%s думает, что она одна. Пригнитесь и держитесь подальше"),
    "message.golfgti.solitude_welcome": ("%s sees you watching, smiles, and goes on", "%s замечает ваш взгляд, улыбается и продолжает"),
    "message.golfgti.solitude_caught": ("%s has seen you at her window, and will not forget it soon", "%s заметила вас у окна и нескоро это забудет"),
    "subtitles.golfgti.toy_buzz": ("Toy hums", "Жужжит игрушка"),
    "message.golfgti.talk_warm_0": ("%s: Mmm. Don't stop.", "%s: Ммм. Не останавливайся."),
    "message.golfgti.talk_warm_1": ("%s: Slowly. We have all night.", "%s: Не спеши. У нас вся ночь."),
    "message.golfgti.talk_warm_2": ("%s: Your hands are warm.", "%s: У тебя тёплые руки."),
    "message.golfgti.talk_likes_0": ("%s: Yes. Just like that.", "%s: Да. Вот так."),
    "message.golfgti.talk_likes_1": ("%s: I love it this way.", "%s: Обожаю так."),
    "message.golfgti.talk_likes_2": ("%s: Don't you dare stop.", "%s: Только не останавливайся."),
    "message.golfgti.talk_plain_0": ("%s: That's good.", "%s: Хорошо."),
    "message.golfgti.talk_plain_1": ("%s: Keep going.", "%s: Продолжай."),
    "message.golfgti.talk_plain_2": ("%s: A little more.", "%s: Ещё немного."),
    "message.golfgti.talk_close_0": ("%s: I'm close.", "%s: Я уже близко."),
    "message.golfgti.talk_close_1": ("%s: Don't stop now!", "%s: Не останавливайся, только не сейчас!"),
    "message.golfgti.talk_close_2": ("%s: Harder. Now.", "%s: Сильнее. Сейчас."),
    "message.golfgti.talk_after_0": ("%s: Stay a while.", "%s: Побудь со мной."),
    "message.golfgti.talk_after_1": ("%s: That was good.", "%s: Это было хорошо."),
    "message.golfgti.talk_after_2": ("%s: Come here.", "%s: Иди ко мне."),
    "message.golfgti.talk_leads_0": ("%s: My turn. Hold still.", "%s: Моя очередь. Не двигайся."),
    "message.golfgti.talk_leads_1": ("%s: Tell me if it's too much.", "%s: Скажи, если будет слишком."),
    "message.golfgti.talk_leads_2": ("%s: I like you like this.", "%s: Таким ты мне нравишься."),
    "message.golfgti.talk_toy_0": ("%s: Oh. Where did you find that?", "%s: Ох. Где ты это раздобыл?"),
    "message.golfgti.talk_toy_1": ("%s: Leave it right there.", "%s: Вот тут и держи."),
    "message.golfgti.talk_toy_2": ("%s: Turn it up.", "%s: Сделай сильнее."),
    "message.golfgti.talk_rushed_0": ("%s: You could have waited.", "%s: Мог бы и подождать."),
    "message.golfgti.talk_rushed_1": ("%s: Slower next time.", "%s: В следующий раз помедленнее."),
    "message.golfgti.talk_rushed_2": ("%s: Always in such a hurry.", "%s: Вечно ты спешишь."),
    "message.golfgti.too_tired": ("Too tired for that: rest, sleep or eat first", "Нет сил: отдохните, поспите или поешьте"),
    "message.golfgti.spent": ("Spent", "Опустошение"),
    "message.golfgti.safeword": ("Safeword: it ends here, no harm done", "Стоп-слово: всё прекращено, без последствий"),
    "message.golfgti.tie_asks": ("%s asks you to tie them to the bed", "%s просит привязать её к кровати"),
    "message.golfgti.tied": ("%s is tied to the bed", "%s привязана к кровати"),
    "message.golfgti.untied": ("%s is untied", "%s развязана"),
    "message.golfgti.tie_bed": ("It needs a bed", "Нужна кровать"),
    "message.golfgti.orgy_begins": ("The club has closed, and the floor pairs off. Walk up to someone free with an empty hand", "Клуб закрылся, и зал разбивается на пары. Подойдите к свободной с пустой рукой"),
    "message.golfgti.orgy_ends": ("The night is over; everyone dresses", "Ночь кончилась; все одеваются"),
    "message.golfgti.gloryhole_who": ("It was %s on the other side", "По ту сторону был(а) %s"),
    "message.golfgti.gloryhole_unknown": ("You never find out who it was", "Вы так и не узнали, кто это был"),
    "message.golfgti.dominatrix_begins": ("%s gives the orders: do as she says, in time. Crouch to kneel", "%s отдаёт приказы: делайте, как сказано, вовремя"),
    "message.golfgti.dominatrix_pleased": ("%s is pleased with you", "%s вами довольна"),
    "message.golfgti.dominatrix_bored": ("%s has lost interest", "%s потеряла интерес"),
    "message.golfgti.order": ("%s (%ss)", "%s (%s с)"),
    "message.golfgti.order_failed": ("Too slow. Punished: %s tries left", "Слишком медленно. Наказание: осталось попыток %s"),
    "golfgti.order.kneel": ("Kneel: sneak", "На колени: присядьте"),
    "golfgti.order.still": ("Do not move", "Не двигаться"),
    "golfgti.order.floor": ("Look at the floor", "Смотреть в пол"),
    "golfgti.order.look": ("Look at her", "Смотреть на неё"),
    "golfgti.order.crawl": ("Crouch-walk to her", "Подползти к ней"),
    "golfgti.arousal": ("Arousal", "Возбуждение"),
    "golfgti.stamina": ("Stamina", "Выносливость"),
    "block.golfgti.velvet_rope": ("Velvet Rope", "Бархатный канат"),
    "item.golfgti.vip_pass": ("Vanilla Unicorn VIP Pass", "VIP-пропуск «Vanilla Unicorn»"),
    "item.golfgti.champagne": ("Champagne", "Шампанское"),
    "entity.golfgti.vip_host": ("VIP Host", "Хозяин VIP-зала"),
    "message.golfgti.vip_only": ("VIP only: the bartender sells passes", "Только для VIP: пропуск продаёт бармен"),
    "message.golfgti.vip_welcome": ("Welcome to the VIP room", "Добро пожаловать в VIP-зал"),
    "message.golfgti.private_dance": ("A private dance: you feel wonderful", "Приватный танец: вы чувствуете себя прекрасно"),
    "message.golfgti.dancer_coming": ("%s is coming over to you", "%s идёт к вам"),
    "gamerule.vanillaUnicornAdult": ("Vanilla Unicorn: adult VIP room", "Vanilla Unicorn: VIP-зал для взрослых"),
    "gamerule.vanillaUnicornAdult.description": ("The VIP room's dancer wears lingerie or goes topless, strips for tips, and a private dance includes a lap dance; streetwalkers come out in the villages at night",
                                                 "Танцовщица VIP-зала в белье или топлес, раздевается за чаевые, а приватный танец включает танец на коленях; по ночам в деревнях выходят ночные бабочки"),
    "block.golfgti.stage_light": ("Stage Light", "Сценический прожектор"),
    "block.golfgti.club_speaker": ("Club Speaker", "Клубная колонка"),
    "block.golfgti.stage_curtain": ("Stage Curtain", "Сценический занавес"),
    "message.golfgti.dancer_busy": ("%s is busy just now", "%s сейчас занята"),
    "message.golfgti.dancer_chosen": ("%s takes the podium", "%s выходит на подиум"),
    "golfgti.dancer.title": ("Choose your dancer", "Выберите танцовщицу"),
    "golfgti.dancer.costume": ("Costume", "Костюм"),
    "golfgti.dancer.costume.sequins": ("Sequins", "Пайетки"),
    "golfgti.dancer.costume.bodysuit": ("Bodysuit", "Боди"),
    "golfgti.dancer.costume.bikini": ("Bikini", "Бикини"),
    "golfgti.dancer.costume.lingerie": ("Lingerie", "Бельё"),
    "golfgti.dancer.costume.topless": ("Topless", "Топлес"),
    "message.golfgti.dancer_tips": ("Tips: %s of %s emeralds", "Чаевые: %s из %s изумрудов"),
    "message.golfgti.dancer_top": ("%s takes her bra off", "%s снимает лифчик"),
    "message.golfgti.dancer_strips": ("%s takes everything off", "%s раздевается догола"),
    "golfgti.dancer.choose": ("Ask for %s", "Позвать: %s"),
    "golfgti.dancer.touch": ("Touch her breast: %s emeralds", "Потрогать её грудь: %s изумрудов"),
    "message.golfgti.dancer_touch": ("%s lets you touch her breast", "%s даёт вам потрогать свою грудь"),
    "subtitles.golfgti.voice_pain_f": ("Woman cries out in pain", "Женщина вскрикивает от боли"),
    "subtitles.golfgti.voice_pain_m": ("Man cries out in pain", "Мужчина вскрикивает от боли"),
    "subtitles.golfgti.voice_scream_f": ("Woman screams", "Женщина кричит"),
    "subtitles.golfgti.voice_scream_m": ("Man screams", "Мужчина кричит"),
    "subtitles.golfgti.voice_agony_f": ("Woman screams in agony", "Женщина истошно кричит от боли"),
    "subtitles.golfgti.voice_agony_m": ("Man screams in agony", "Мужчина истошно кричит от боли"),
    "subtitles.golfgti.voice_burn_f": ("Woman screams, burning", "Женщина кричит, сгорая"),
    "subtitles.golfgti.voice_burn_m": ("Man screams, burning", "Мужчина кричит, сгорая"),
    "subtitles.golfgti.voice_grunt_f": ("Woman grunts", "Женщина охает"),
    "subtitles.golfgti.voice_grunt_m": ("Man grunts", "Мужчина охает"),
    "subtitles.golfgti.voice_whimper_f": ("Woman whimpers", "Женщина скулит от боли"),
    "subtitles.golfgti.voice_whimper_m": ("Man whimpers", "Мужчина скулит от боли"),
    "subtitles.golfgti.voice_gasp_f": ("Woman gasps", "Женщина ахает"),
    "subtitles.golfgti.voice_gasp_m": ("Man gasps", "Мужчина ахает"),
    "subtitles.golfgti.voice_fright_f": ("Woman screams in fright", "Женщина кричит от страха"),
    "subtitles.golfgti.voice_fright_m": ("Man screams in fright", "Мужчина кричит от страха"),
    "subtitles.golfgti.voice_rattle_f": ("Woman breathes their last", "Женщина делает последний вздох"),
    "subtitles.golfgti.voice_rattle_m": ("Man breathes their last", "Мужчина делает последний вздох"),
    "subtitles.golfgti.voice_pant": ("Panting for breath", "Тяжёлое дыхание"),
    "subtitles.golfgti.flesh_shot": ("Bullet hits flesh", "Пуля попадает в тело"),
    "subtitles.golfgti.body_fall": ("Body falls", "Падает тело"),
    "subtitles.golfgti.blood_drip": ("Blood drips", "Капает кровь"),
    "subtitles.golfgti.club_music": ("Club music plays", "Играет клубная музыка"),
    "subtitles.golfgti.club_tip": ("Tip taken", "Чаевые приняты"),
    "subtitles.golfgti.club_cheer": ("Crowd cheers", "Публика ликует"),
    "subtitles.golfgti.club_whistle": ("Patron whistles", "Посетитель свистит"),
    "subtitles.golfgti.club_applause": ("Crowd applauds", "Публика аплодирует"),
    "subtitles.golfgti.melee_swing_light": ("Weapon swings", "Взмах оружия"),
    "subtitles.golfgti.melee_swing_heavy": ("Heavy weapon swings", "Взмах тяжёлого оружия"),
    "subtitles.golfgti.melee_cut": ("Blade cuts flesh", "Клинок рассекает плоть"),
    "subtitles.golfgti.melee_stab": ("Blade stabs flesh", "Клинок вонзается в тело"),
    "subtitles.golfgti.melee_blunt": ("Heavy blow lands", "Тяжёлый удар"),
    "subtitles.golfgti.melee_clang": ("Steel rings", "Звон стали"),
    "subtitles.golfgti.melee_armor_thud": ("Armour dents", "Удар по броне"),
    "subtitles.golfgti.melee_parry": ("Blow parried", "Удар отражён"),
    "subtitles.golfgti.bone_snap": ("Bone snaps", "Хруст кости"),
    "subtitles.golfgti.bandage_wrap": ("Bandage wraps", "Наложена повязка"),
    "subtitles.golfgti.tourniquet_tighten": ("Tourniquet tightens", "Затянут жгут"),
    "subtitles.golfgti.match_strike": ("Fuse lit", "Подожжён фитиль"),
    "subtitles.golfgti.dynamite_throw": ("Dynamite thrown", "Бросок динамита"),
    "subtitles.golfgti.champagne_pop": ("Cork pops", "Хлопок пробки"),
    "subtitles.golfgti.stage_switch": ("Stage switch clunks", "Щёлкает рубильник"),
    "subtitles.golfgti.speaker_on": ("Speaker powers up", "Колонка включается"),
    "subtitles.golfgti.speaker_off": ("Speaker powers down", "Колонка выключается"),
    "entity.golfgti.hit_part": ("Vehicle", "Машина"),
    "entity.golfgti.car_trailer": ("Car Trailer", "Автомобильный прицеп"),
}


def names():
    for i, locale in enumerate(("en_us", "ru_ru")):
        p = os.path.join(ASSETS, "lang", locale + ".json")
        with open(p, encoding="utf-8") as f:
            lang = json.load(f)
        for key, value in NAMES.items():
            lang[key] = value[i]
        with open(p, "w", encoding="utf-8") as f:
            json.dump(lang, f, ensure_ascii=False, indent=2)
            f.write("\n")


def main():
    for build in (dealership_sign, price_board, key_cabinet, showroom_tile, tyre_stack, tool_chest, oil_drum, traffic_cone, roller_shutter,
                  unicorn_sign, dance_pole, velvet_rope, vip_room, stage_light, club_speaker, stage_curtain, gloryhole,
                  stall_window, stall_ledge, stall_hole, toilet, car_dealer, garage_mechanic, bartender, gunsmith, patrons, dancer):
        build()
    for egg in ("car_dealer_spawn_egg", "garage_mechanic_spawn_egg", "bartender_spawn_egg", "dancer_spawn_egg", "streetwalker_spawn_egg", "patron_spawn_egg"):
        write_json({"parent": "minecraft:item/template_spawn_egg"}, ASSETS, "models", "item", egg + ".json")
    names()
    print("village blocks and shopkeepers written")


if __name__ == "__main__":
    main()
