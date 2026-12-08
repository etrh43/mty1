"""Village buildings: a car dealership, a Golf Customs workshop and the Vanilla Unicorn club in the palettes of the five
vanilla village types. Writes structure templates to
src/main/resources/data/golfgti/structure/village/<type>/{dealership,customs,vanilla_unicorn,vanilla_unicorn_vip}.nbt.

Frame used while building: x runs away from the street (the street is at x=0, to the west),
z runs across the plot, y=0 is the ground layer and y=1 the first walkable layer. The
single jigsaw block sits at (0,1,6) facing west, like the vanilla houses' entrances.

Run: python3 tools/gen_village.py   (no dependencies besides the standard library)
"""
import os
import sys

sys.path.insert(0, os.path.dirname(__file__))
import nbtio
from nbtio import Byte, Float

OUT = os.path.join(os.path.dirname(__file__), "..", "src", "main", "resources", "data", "golfgti", "structure", "village")
DATA_VERSION = 3955  # 1.21.1

# name of the structure template -> its size
SIZES = {"gun_shop": (17, 12, 13), "bank": (17, 12, 13), "dealership": (17, 12, 13), "customs": (16, 12, 13), "vanilla_unicorn": (17, 12, 13), "vanilla_unicorn_vip": (17, 4, 13)}
# A cellar's template is placed this far below its building's (Village.CELLAR_DEPTH); its plan is written in the building's heights
DEPTH = {"vanilla_unicorn_vip": 4}

PALETTES = {
    "plains": dict(
        roof="gable", base="minecraft:cobblestone", floor="minecraft:polished_andesite",
        paving="minecraft:stone_bricks", stripe="minecraft:white_concrete", wall="minecraft:oak_planks",
        frame="minecraft:oak_log", trim="minecraft:spruce_planks", roofblock="minecraft:spruce_planks",
        stair="minecraft:spruce_stairs", slab="minecraft:spruce_slab", door="minecraft:oak_door",
        fence="minecraft:oak_fence", counter="minecraft:spruce_planks", counter_stair="minecraft:spruce_stairs",
        carpet="minecraft:red_carpet", village="minecraft:plains",
    ),
    "desert": dict(
        roof="flat", base="minecraft:sandstone", floor="minecraft:smooth_sandstone",
        paving="minecraft:cut_sandstone", stripe="minecraft:white_concrete", wall="minecraft:cut_sandstone",
        frame="minecraft:chiseled_sandstone", trim="minecraft:smooth_sandstone", roofblock="minecraft:smooth_sandstone",
        stair="minecraft:sandstone_stairs", slab="minecraft:sandstone_slab", door="minecraft:jungle_door",
        fence="minecraft:sandstone_wall", counter="minecraft:smooth_sandstone", counter_stair="minecraft:sandstone_stairs",
        carpet="minecraft:orange_carpet", village="minecraft:desert",
    ),
    "savanna": dict(
        roof="flat", base="minecraft:cobblestone", floor="minecraft:smooth_stone",
        paving="minecraft:stone", stripe="minecraft:white_concrete", wall="minecraft:acacia_planks",
        frame="minecraft:acacia_log", trim="minecraft:white_terracotta", roofblock="minecraft:acacia_planks",
        stair="minecraft:acacia_stairs", slab="minecraft:acacia_slab", door="minecraft:acacia_door",
        fence="minecraft:acacia_fence", counter="minecraft:acacia_planks", counter_stair="minecraft:acacia_stairs",
        carpet="minecraft:orange_carpet", village="minecraft:savanna",
    ),
    "snowy": dict(
        roof="gable", base="minecraft:cobblestone", floor="minecraft:polished_diorite",
        paving="minecraft:packed_ice", stripe="minecraft:white_concrete", wall="minecraft:spruce_planks",
        frame="minecraft:spruce_log", trim="minecraft:stripped_spruce_log", roofblock="minecraft:snow_block",
        stair="minecraft:spruce_stairs", slab="minecraft:spruce_slab", door="minecraft:spruce_door",
        fence="minecraft:spruce_fence", counter="minecraft:stripped_spruce_log", counter_stair="minecraft:spruce_stairs",
        carpet="minecraft:blue_carpet", village="minecraft:snowy",
    ),
    "taiga": dict(
        roof="gable", base="minecraft:mossy_cobblestone", floor="minecraft:stone_bricks",
        paving="minecraft:gravel", stripe="minecraft:white_concrete", wall="minecraft:spruce_planks",
        frame="minecraft:spruce_log", trim="minecraft:dark_oak_planks", roofblock="minecraft:dark_oak_planks",
        stair="minecraft:dark_oak_stairs", slab="minecraft:dark_oak_slab", door="minecraft:spruce_door",
        fence="minecraft:spruce_fence", counter="minecraft:dark_oak_planks", counter_stair="minecraft:dark_oak_stairs",
        carpet="minecraft:green_carpet", village="minecraft:taiga",
    ),
}

OPPOSITE = {"north": "south", "south": "north", "east": "west", "west": "east"}


class Plan:
    def __init__(self, name, pal):
        self.name = name
        self.pal = pal
        self.size = SIZES[name]
        self.dy = DEPTH.get(name, 0)
        self.below = None  # the plan of the cellar: what is put under y = 0 goes there
        self.blocks = {}
        self.entities = []

    def put(self, x, y, z, block, props=None, nbt=None):
        if y < 0 and self.below:
            return self.below.put(x, y, z, block, props, nbt)
        sx, sy, sz = self.size
        y += self.dy
        assert 0 <= x < sx and 0 <= y < sy and 0 <= z < sz, (self.name, x, y, z, block)
        self.blocks[(x, y, z)] = (block, props or {}, nbt)

    def fill(self, x0, x1, y0, y1, z0, z1, block, props=None):
        for x in range(x0, x1 + 1):
            for y in range(y0, y1 + 1):
                for z in range(z0, z1 + 1):
                    self.put(x, y, z, block, props)

    def clear(self, x0, x1, y0, y1, z0, z1):
        self.fill(x0, x1, y0, y1, z0, z1, "minecraft:air")

    def stairs(self, x, y, z, facing, half="bottom", block=None):
        self.put(x, y, z, block or self.pal["stair"], {"facing": facing, "half": half, "shape": "straight", "waterlogged": "false"})

    def door(self, x, y, z, facing, hinge="left"):
        d = self.pal["door"]
        self.put(x, y, z, d, {"facing": facing, "half": "lower", "hinge": hinge, "open": "false", "powered": "false"})
        self.put(x, y + 1, z, d, {"facing": facing, "half": "upper", "hinge": hinge, "open": "false", "powered": "false"})

    def log(self, x, y0, y1, z, axis="y"):
        for y in range(y0, y1 + 1):
            self.put(x, y, z, self.pal["frame"], {"axis": axis} if "log" in self.pal["frame"] else None)

    def post(self, x, y, z):
        f = self.pal["fence"]
        props = {"north": "false", "south": "false", "east": "false", "west": "false", "waterlogged": "false"}
        if f.endswith("_wall"):
            props = {"up": "true", "north": "none", "south": "none", "east": "none", "west": "none", "waterlogged": "false"}
        self.put(x, y, z, f, props)

    def lantern(self, x, y, z, hanging):
        self.put(x, y, z, "minecraft:lantern", {"hanging": "true" if hanging else "false", "waterlogged": "false"})

    def jigsaw(self):
        self.put(0, 1, 6, "minecraft:jigsaw", {"orientation": "west_up"}, {
            "id": "minecraft:jigsaw", "name": "minecraft:building_entrance", "target": "minecraft:building_entrance",
            "pool": "minecraft:empty", "joint": "aligned", "final_state": "minecraft:air"})

    def npc(self, kind, x, y, z, yaw, vip=False, glory=False):
        """One of the mod's own people (golfgti:car_dealer, golfgti:garage_mechanic, golfgti:bartender, golfgti:dancer)."""
        nbt = {"id": "golfgti:" + kind, "PersistenceRequired": Byte(1), "Rotation": nbtio.Typed(5, [Float(yaw), Float(0.0)])}
        if vip:
            nbt["Vip"] = Byte(1)
        if glory:
            nbt["Glory"] = Byte(1)
        (self.below if y < 0 and self.below else self).entities.append((x, y + DEPTH.get(self.below.name, 0) if y < 0 and self.below else y + self.dy, z, nbt))

    def decor(self, x, y, z, name, facing="west"):
        self.put(x, y, z, "golfgti:" + name, {"facing": facing})

    def tyres(self, x, y, z, count):
        self.put(x, y, z, "golfgti:tyre_stack", {"tyres": str(count)})

    def thresholds(self):
        """Takes up every carpet that would shut the villagers out. One stands 1.95 high and a carpet lifts them a sixteenth,
        which does not go under a lintel two blocks above the floor: so none beside a door, and none under a ceiling that low.
        A carpet laid on a post is a table top and stays."""
        solid = lambda b: b != "minecraft:air" and not b.endswith(("lantern", "_light", "_carpet", "candle", "_button")) and b != "minecraft:chain"
        for (x, y, z), (block, props, nbt) in list(self.blocks.items()):
            if not block.endswith("_carpet") or self.blocks.get((x, y - 1, z), ("",))[0].endswith(("_fence", "_wall")):
                continue
            door = any(self.blocks.get((x + dx, y, z + dz), ("",))[0].endswith("_door") for dx in (-1, 0, 1) for dz in (-1, 0, 1))
            if door or solid(self.blocks.get((x, y + 2, z), ("minecraft:air",))[0]):
                self.blocks[(x, y, z)] = ("minecraft:air", {}, None)

    def to_nbt(self):
        self.thresholds()
        palette, index = [], {}
        out = []
        for (x, y, z), (block, props, nbt) in sorted(self.blocks.items(), key=lambda kv: (kv[0][1], kv[0][0], kv[0][2])):
            key = (block, tuple(sorted(props.items())))
            if key not in index:
                index[key] = len(palette)
                entry = {"Name": block}
                if props:
                    entry["Properties"] = dict(props)
                palette.append(entry)
            b = {"pos": nbtio.Typed(3, [x, y, z]), "state": index[key]}
            if nbt:
                b["nbt"] = nbt
            out.append(b)
        ents = []
        for x, y, z, nbt in self.entities:
            ents.append({"pos": nbtio.Typed(6, [float(x), float(y), float(z)]),
                         "blockPos": nbtio.Typed(3, [int(x), int(y), int(z)]), "nbt": nbt})
        return {"DataVersion": DATA_VERSION, "size": nbtio.Typed(3, list(self.size)), "palette": palette,
                "blocks": nbtio.Typed(10, out), "entities": nbtio.Typed(10, ents)}


def roof(p, x0, x1, z0, z1, wall_top):
    """Roof over the walls (x0..x1, z0..z1, walls up to wall_top). Gable ridges run along x."""
    pal = p.pal
    # ceiling
    p.fill(x0, x1, wall_top + 1, wall_top + 1, z0, z1, pal["wall"])
    if pal["roof"] == "flat":
        p.fill(x0 - 1, x1 + 1, wall_top + 1, wall_top + 1, z0 - 1, z1 + 1, pal["roofblock"])
        top = wall_top + 2
        for x in range(x0 - 1, x1 + 2):
            for z in range(z0 - 1, z1 + 2):
                if x in (x0 - 1, x1 + 1) or z in (z0 - 1, z1 + 1):
                    p.put(x, top, z, pal["slab"], {"type": "bottom", "waterlogged": "false"})
        return
    mid = (z0 + z1) // 2
    steps = mid - z0 + 1  # stair rows each side, from the overhang (z0-1) to just below the ridge
    for k in range(steps):
        y = wall_top + 1 + k
        for x in range(x0 - 1, x1 + 2):
            p.stairs(x, y, z0 - 1 + k, "south", block=pal["stair"])
            p.stairs(x, y, z1 + 1 - k, "north", block=pal["stair"])
    ridge_y = wall_top + 1 + steps
    for x in range(x0 - 1, x1 + 2):
        p.put(x, ridge_y, mid, pal["slab"], {"type": "bottom", "waterlogged": "false"})
    # gable ends
    for x in (x0, x1):
        for k in range(1, steps):
            y = wall_top + 1 + k
            for z in range(z0 + k, z1 - k + 1):
                p.put(x, y, z, pal["wall"])


def forecourt(p, x1, zmax):
    """Paved apron from the street to x1 with painted bays."""
    pal = p.pal
    p.fill(0, x1, 0, 0, 0, zmax, pal["paving"])
    # kerb-line stripe along the street edge is left out so the street joins flush


# The bank's own masonry by village type: its walls, the columns of its porch and the beam they carry, the dark square of its floor
BANK = {
    "minecraft:plains": dict(stone="minecraft:stone_bricks", column="minecraft:quartz_pillar", beam="minecraft:chiseled_quartz_block", dark="minecraft:polished_blackstone"),
    "minecraft:desert": dict(stone="minecraft:smooth_sandstone", column="minecraft:cut_sandstone", beam="minecraft:chiseled_sandstone", dark="minecraft:brown_terracotta"),
    "minecraft:savanna": dict(stone="minecraft:stone_bricks", column="minecraft:stripped_acacia_log", beam="minecraft:white_terracotta", dark="minecraft:polished_blackstone"),
    "minecraft:snowy": dict(stone="minecraft:stone_bricks", column="minecraft:quartz_pillar", beam="minecraft:chiseled_quartz_block", dark="minecraft:polished_deepslate"),
    "minecraft:taiga": dict(stone="minecraft:stone_bricks", column="minecraft:stripped_spruce_log", beam="minecraft:dark_oak_planks", dark="minecraft:polished_deepslate"),
}
PANE = {"north": "false", "south": "false", "east": "false", "west": "false", "waterlogged": "false"}


def bank(pal):
    """The bank: a columned porch on the street, a public hall with benches and writing desks, a counter under a brass grille with
    a door in it, the clerks' side behind, and at the back a strongroom behind an iron door, lined with deposit boxes round the safe.

    The safe faces the hall (west). The two clerks stand four blocks before it and two to either side, which is where the
    game looks for them too (Lockwork.post, checked by BankLayoutTest)."""
    p = Plan("bank", pal)
    b = BANK[pal["village"]]
    X0, X1, Z0, Z1 = 3, 15, 1, 11
    VAULT = "minecraft:polished_deepslate"
    axis = lambda block: {"axis": "y"} if block.endswith(("_log", "_pillar")) else None
    forecourt(p, 2, 12)
    # the porch: a step of the hall's own floor, four columns, the beam over them, a lantern each side of the way in
    p.fill(1, 2, 0, 0, Z0, Z1, pal["floor"])
    for z in (1, 4, 8, 11):
        for y in (1, 2, 3):
            p.put(2, y, z, b["column"], axis(b["column"]))
    p.fill(2, 2, 4, 4, Z0, Z1, b["beam"])
    p.lantern(2, 3, 5, True); p.lantern(2, 3, 7, True)
    # the shell: masonry on a footing, framed at the corners
    p.fill(X0, X1, 0, 0, Z0, Z1, pal["base"])
    p.fill(X0, X1, 1, 4, Z0, Z0, b["stone"]); p.fill(X0, X1, 1, 4, Z1, Z1, b["stone"])
    p.fill(X0, X0, 1, 4, Z0, Z1, b["stone"]); p.fill(X1, X1, 1, 4, Z0, Z1, b["stone"])
    for x, z in ((X0, Z0), (X0, Z1), (X1, Z0), (X1, Z1)):
        p.log(x, 1, 4, z)
    p.clear(X0 + 1, X1 - 1, 1, 4, Z0 + 1, Z1 - 1)
    # the front: the door between two pairs of tall windows, a band of trim over them
    p.door(X0, 1, 6, "west")
    for z in (3, 4, 8, 9):
        for y in (2, 3):
            p.put(X0, y, z, "minecraft:glass_pane", PANE)
    for z in range(Z0 + 1, Z1):
        p.put(X0, 4, z, pal["trim"])
    for z in (Z0, Z1):
        for x in (5, 7):
            for y in (2, 3):
                p.put(x, y, z, "minecraft:glass_pane", PANE)
        p.put(10, 3, z, "minecraft:iron_bars", PANE)
    roof(p, X0, X1, Z0, Z1, 4)
    p.decor(1, 4, 6, "bank_sign")
    # the hall: a chequered floor, a runner from the door to the gate, benches, writing desks, plants, lights
    for x in range(4, 9):
        for z in range(2, 11):
            p.put(x, 0, z, pal["floor"] if (x + z) % 2 else b["dark"])
    p.fill(4, 8, 1, 1, 6, 6, pal["carpet"])
    for x in (5, 6, 7):
        p.stairs(x, 1, 2, "north", block=pal["counter_stair"])
        p.stairs(x, 1, 10, "south", block=pal["counter_stair"])
    plant = "minecraft:potted_cactus" if pal["village"] == "minecraft:desert" else "minecraft:potted_fern"
    p.put(4, 1, 2, plant); p.put(4, 1, 10, plant)
    for z in (4, 8):
        p.put(4, 1, z, "minecraft:lectern", {"facing": "east", "has_book": "false", "powered": "false"})
        p.lantern(6, 4, z, True)
    p.put(6, 4, 6, "minecraft:chain", {"axis": "y", "waterlogged": "false"})
    p.lantern(6, 3, 6, True)
    # the counter: six windows under the grille, a post with a lamp at each end, the staff door in the middle
    for z in (3, 4, 5, 7, 8, 9):
        p.decor(9, 1, z, "teller_window", "west")
    for z in (2, 10):
        p.put(9, 1, z, pal["counter"])
        p.lantern(9, 2, z, False)
    # a door of the village's own, which the clerks and the guards open; the grille goes on over it
    p.door(9, 1, 6, "west", hinge="right")
    p.put(9, 3, 6, "minecraft:iron_bars", dict(PANE, north="true", south="true"))
    # the clerks' side: a boarded floor, shelves of ledgers at either end, lights
    p.fill(9, 11, 0, 0, 2, 10, pal["counter"])
    for z in (2, 10):
        for x in (10, 11):
            p.put(x, 1, z, "minecraft:bookshelf"); p.put(x, 2, z, "minecraft:bookshelf")
    for z in (4, 8):
        p.lantern(10, 4, z, True)
    # the strongroom: two blocks of stone to either side of it, an iron door in an iron frame, a button for it on the clerks' side
    p.fill(12, 14, 1, 4, 2, 10, VAULT)
    p.fill(12, 14, 0, 0, 2, 10, "minecraft:smooth_stone")
    p.clear(13, 13, 1, 3, 4, 8)
    for y in (1, 2, 3):
        p.put(12, y, 5, "minecraft:iron_block"); p.put(12, y, 7, "minecraft:iron_block")
    p.put(12, 3, 6, "minecraft:iron_block")
    for y, half in ((1, "lower"), (2, "upper")):
        p.put(12, y, 6, "minecraft:iron_door", {"facing": "west", "half": half, "hinge": "left", "open": "false", "powered": "false"})
    p.put(11, 2, 7, "minecraft:stone_button", {"face": "wall", "facing": "west", "powered": "false"})
    # and one inside, or whoever is shut in stays in
    p.put(13, 2, 7, "minecraft:stone_button", {"face": "wall", "facing": "east", "powered": "false"})
    p.lantern(13, 3, 6, True)
    # the back wall of it: the safe, and deposit boxes round and over it
    for z in (4, 5, 7, 8):
        for y in (1, 2, 3):
            p.decor(14, y, z, "deposit_boxes", "west")
    for y in (2, 3):
        p.decor(14, y, 6, "deposit_boxes", "west")
    p.put(14, 1, 6, "golfgti:bank_safe", {"facing": "west", "state": "locked", "bank": "true"})
    p.jigsaw()
    # the two clerks: nobody's trade, so that they neither wander off to a work station nor take one
    for slot, z in ((1, 8.5), (2, 4.5)):
        p.entities.append((10.5, 1, z, {
            "id": "minecraft:villager", "PersistenceRequired": Byte(1), "Rotation": nbtio.Typed(5, [Float(90.0), Float(0.0)]),
            "VillagerData": {"profession": "minecraft:nitwit", "level": 1, "type": pal["village"]},
            "fabric:attachments": {"golfgti:bank_staff": slot}}))
    # the two guards: one keeps the strongroom door, one walks the hall (Statute.round, checked by BankLayoutTest)
    for slot, x, z in ((1, 11.5, 5.5), (2, 5.5, 4.5)):
        p.entities.append((x, 1, z, {"id": "golfgti:bank_guard", "PersistenceRequired": Byte(1), "Rotation": nbtio.Typed(5, [Float(90.0), Float(0.0)]),
                                     "Slot": Byte(slot)}))
    return p


def gun_shop(pal):
    """The gun shop: a barred front under its sign, a sales room with pistols under glass along the counter and long guns racked
    on the walls over shelves of ammunition, the gunsmith behind the counter, and through a door at the back a range of three
    lanes: a bench to shoot from, targets on stands, a wall of stone to stop what goes through them."""
    p = Plan("gun_shop", pal)
    b = BANK[pal["village"]]
    X0, X1, Z0, Z1 = 3, 15, 1, 11
    BACKSTOP = "minecraft:polished_deepslate"
    forecourt(p, 2, 12)
    # the shell: masonry on a footing, framed at the corners
    p.fill(X0, X1, 0, 0, Z0, Z1, pal["base"])
    p.fill(X0, X1, 1, 4, Z0, Z0, b["stone"]); p.fill(X0, X1, 1, 4, Z1, Z1, b["stone"])
    p.fill(X0, X0, 1, 4, Z0, Z1, b["stone"]); p.fill(X1, X1, 1, 4, Z0, Z1, b["stone"])
    for x, z in ((X0, Z0), (X0, Z1), (X1, Z0), (X1, Z1)):
        p.log(x, 1, 4, z)
    p.clear(X0 + 1, X1 - 1, 1, 4, Z0 + 1, Z1 - 1)
    # the front: the door between two shop windows behind bars, a band of trim, the sign, a lamp on a post either side
    p.door(X0, 1, 6, "west")
    for z in (3, 4, 8, 9):
        for y in (2, 3):
            p.put(X0, y, z, "minecraft:iron_bars", dict(PANE, north="true", south="true"))
    for z in range(Z0 + 1, Z1):
        p.put(X0, 4, z, pal["trim"])
    p.decor(2, 3, 6, "gun_shop_sign")
    for z in (2, 10):
        p.post(2, 1, z)
        p.lantern(2, 2, z, False)
    # small barred lights high in the side walls of the sales room
    for z in (Z0, Z1):
        for x in (5, 8):
            p.put(x, 3, z, "minecraft:iron_bars", dict(PANE, east="true", west="true"))
    roof(p, X0, X1, Z0, Z1, 4)
    # the sales room: a dark floor with a lighter walk from the door to the counter
    for x in range(4, 9):
        for z in range(2, 11):
            p.put(x, 0, z, pal["floor"] if z in (5, 6, 7) else b["dark"])
    p.fill(9, 10, 0, 0, 2, 10, pal["counter"])
    # the counter: glass cases of pistols from wall to wall but for the way through at the north end
    for z in range(3, 10):
        p.decor(8, 1, z, "gun_display_case", "west")
    p.put(8, 1, 10, pal["counter"])
    p.lantern(8, 2, 10, False)
    # behind it, against the wall of the range: ammunition on the shelves, long guns on the racks over them
    p.fill(11, 11, 1, 4, 2, 10, b["stone"])
    for z in range(4, 10):
        p.decor(10, 1, z, "ammo_shelf", "west")
        p.decor(10, 2, z, "gun_rack", "west")
        p.decor(10, 3, z, "gun_rack", "west")
    # more racks along the side walls where the customers stand, a barrel of oddments in each corner by the door
    for x in (5, 6, 7):
        p.decor(x, 2, 2, "gun_rack", "south")
        p.decor(x, 2, 10, "gun_rack", "north")
    for z in (2, 10):
        p.put(4, 1, z, "minecraft:barrel", {"facing": "up", "open": "false"})
    for x, z in ((6, 4), (6, 8), (9, 6)):
        p.lantern(x, 4, z, True)
    # the door to the range, at the north end of the wall behind the counter
    p.door(11, 1, 3, "west", hinge="right")
    # the range: a firing line with a bench across it, three lanes, targets before a wall that stops what is shot at them
    p.fill(12, 14, 0, 0, 2, 10, "minecraft:smooth_stone")
    p.fill(12, 14, 1, 4, 10, 10, BACKSTOP)
    for x in (12, 13, 14):
        p.put(x, 1, 4, pal["slab"], {"type": "top", "waterlogged": "false"})
        p.decor(x, 1, 9, "range_target", "north")
        p.put(x, 0, 9, "minecraft:gravel")
    p.put(13, 0, 3, b["dark"])
    for z in (3, 7):
        p.lantern(13, 4, z, True)
    p.jigsaw()
    p.npc("gunsmith", 9.5, 1, 6.5, 90.0)
    return p


def dealership(pal):
    p = Plan("dealership", pal)
    X0, X1, Z0, Z1 = 7, 15, 2, 10  # building walls
    forecourt(p, 6, 12)
    # bays for the cars that are bought: painted outline on the paving
    for z0 in (1, 9):
        for x in range(1, 7):
            p.put(x, 0, z0, pal["stripe"]); p.put(x, 0, z0 + 2, pal["stripe"])
        p.put(1, 0, z0 + 1, pal["stripe"]); p.put(6, 0, z0 + 1, pal["stripe"])
    # delivery bay in the middle of the forecourt (stripes only)
    for z in (4, 8):
        for x in range(2, 6):
            p.put(x, 0, z, pal["stripe"])
    # building: foundation and floor
    p.fill(X0, X1 + 0, 0, 0, Z0, Z1, pal["base"])
    p.fill(X0 + 1, X1 - 1, 0, 0, Z0 + 1, Z1 - 1, "golfgti:showroom_tile")
    # walls
    p.fill(X0, X1, 1, 4, Z0, Z0, pal["wall"]); p.fill(X0, X1, 1, 4, Z1, Z1, pal["wall"])
    p.fill(X0, X0, 1, 4, Z0, Z1, pal["wall"]); p.fill(X1, X1, 1, 4, Z0, Z1, pal["wall"])
    for x, z in ((X0, Z0), (X0, Z1), (X1, Z0), (X1, Z1)):
        p.log(x, 1, 4, z)
    for z in (4, 8):
        p.log(X0, 1, 4, z)
    p.clear(X0 + 1, X1 - 1, 1, 4, Z0 + 1, Z1 - 1)
    # glass front
    for z in range(Z0 + 1, Z1):
        if z == 6:
            continue
        for y in (1, 2, 3):
            p.put(X0, y, z, "minecraft:glass_pane", {"north": "false", "south": "false", "east": "false", "west": "false", "waterlogged": "false"})
    for z in range(Z0 + 1, Z1):
        p.put(X0, 4, z, pal["trim"])
    p.door(X0, 1, 6, "west")
    p.put(X0, 3, 6, "minecraft:glass_pane", {"north": "false", "south": "false", "east": "false", "west": "false", "waterlogged": "false"})
    # side windows
    for x in (10, 12):
        for z in (Z0, Z1):
            for y in (2, 3):
                p.put(x, y, z, "minecraft:glass_pane", {"north": "false", "south": "false", "east": "false", "west": "false", "waterlogged": "false"})
    roof(p, X0, X1, Z0, Z1, 4)
    # interior: carpet from the door to the counter, counter, shelves, lights
    p.fill(8, 12, 1, 1, 6, 8, pal["carpet"])
    for z in range(5, 10):
        if z == 7:
            p.put(12, 1, z, "golfgti:dealer_desk", {"facing": "west"})
        else:
            p.put(12, 1, z, pal["counter"])
    p.lantern(12, 2, 5, False); p.lantern(12, 2, 9, False)
    for z in range(4, 11):
        if z in (7,):
            continue
        p.put(14, 1, z, "minecraft:bookshelf"); p.put(14, 2, z, "minecraft:bookshelf")
    p.put(14, 1, 7, "minecraft:barrel", {"facing": "up", "open": "false"})
    p.decor(14, 2, 7, "key_cabinet")
    for z in (4, 8):
        p.lantern(10, 4, z, True)
    p.lantern(13, 4, 7, True)
    p.put(9, 1, 9, "minecraft:potted_azalea_bush" if pal["village"] != "minecraft:desert" else "minecraft:potted_cactus")
    # lamp posts on the forecourt corners
    for z in (0, 12):
        p.post(6, 1, z)
        p.post(6, 2, z)
        p.lantern(6, 3, z, False)
    # the lit sign over the door (three blocks wide, hung by the middle), a price board by each place for a car
    p.decor(6, 4, 6, "dealership_sign")
    p.decor(6, 1, 3, "price_board"); p.decor(6, 1, 9, "price_board")
    p.decor(9, 1, 3, "price_board", "south")
    p.jigsaw()
    p.npc("car_dealer", 13.5, 1, 7.5, 90.0)
    return p


def customs(pal):
    p = Plan("customs", pal)
    X0, X1, Z0, Z1 = 5, 14, 2, 10
    forecourt(p, 4, 12)
    for z in (4, 8):
        for x in range(1, 4):
            p.put(x, 0, z, pal["stripe"])
    # pump island
    for z in (1, 11):
        p.put(3, 1, z, "golfgti:fuel_pump", {"facing": "south" if z == 1 else "north"})
        p.put(3, 0, z, pal["base"])
    p.fill(X0, X1, 0, 0, Z0, Z1, pal["base"])
    p.fill(X0 + 1, X1 - 1, 0, 0, Z0 + 1, Z1 - 1, pal["floor"])
    p.fill(7, 11, 0, 0, 4, 8, "golfgti:customs_floor")
    p.fill(X0, X1, 1, 4, Z0, Z0, pal["wall"]); p.fill(X0, X1, 1, 4, Z1, Z1, pal["wall"])
    p.fill(X0, X0, 1, 4, Z0, Z1, pal["wall"]); p.fill(X1, X1, 1, 4, Z0, Z1, pal["wall"])
    for x, z in ((X0, Z0), (X0, Z1), (X1, Z0), (X1, Z1)):
        p.log(x, 1, 4, z)
    p.clear(X0 + 1, X1 - 1, 1, 4, Z0 + 1, Z1 - 1)
    # roller door: opening z=4..8, shutter half rolled down (iron bars at y=3), housing above
    p.clear(X0, X0, 1, 3, 4, 8)
    for z in range(4, 9):
        p.decor(X0, 3, z, "roller_shutter")
        p.put(X0, 4, z, "minecraft:iron_block")
    p.put(X0, 4, 3, pal["trim"]); p.put(X0, 4, 9, pal["trim"])
    # side door
    p.clear(X0, X0, 1, 2, 3, 3)
    p.door(X0, 1, 3, "west", hinge="right")
    # windows
    for x in (8, 11):
        for y in (2, 3):
            p.put(x, y, Z0, "minecraft:glass_pane", {"north": "false", "south": "false", "east": "false", "west": "false", "waterlogged": "false"})
    roof(p, X0, X1, Z0, Z1, 4)
    # sign over the door, workbench and sign inside
    p.put(4, 4, 6, "golfgti:customs_sign", {"facing": "west"})
    p.put(13, 1, 6, "golfgti:customs_workbench", {"facing": "west"})
    p.put(13, 3, 6, "golfgti:customs_sign", {"facing": "west"})
    # tools and parts: north wall
    p.put(6, 1, 3, "minecraft:grindstone", {"face": "floor", "facing": "north"})
    p.put(7, 1, 3, "minecraft:anvil", {"facing": "east"})
    p.decor(8, 1, 3, "tool_chest", "south")
    p.decor(9, 1, 3, "oil_drum", "south")
    p.decor(10, 1, 3, "oil_drum", "east")
    p.put(12, 1, 3, "minecraft:chest", {"facing": "south", "type": "single", "waterlogged": "false"}, {
        "id": "minecraft:chest", "Items": [
            {"Slot": Byte(0), "id": "golfgti:fuel_canister", "count": 3},
            {"Slot": Byte(1), "id": "golfgti:spare_wheel", "count": 1},
            {"Slot": Byte(2), "id": "golfgti:brake_pads", "count": 2}]})
    p.put(12, 1, 9, "minecraft:cauldron")
    p.decor(11, 1, 9, "tool_chest", "north")
    # tyre stacks: south wall
    for x, h in ((6, 3), (7, 2), (9, 1)):
        p.tyres(x, 1, 9, h)
    p.tyres(6, 2, 9, 2)
    for x in (7, 11):
        p.lantern(x, 4, 6, True)
    p.lantern(10, 4, 3, True)
    p.lantern(10, 4, 9, True)
    # outside: lamp post and tyre by the pump island
    p.tyres(4, 1, 1, 2); p.tyres(4, 1, 11, 3)
    p.decor(4, 1, 10, "oil_drum", "west")
    # cones marking the way in off the street
    p.decor(1, 1, 3, "traffic_cone"); p.decor(1, 1, 9, "traffic_cone")
    p.jigsaw()
    p.npc("garage_mechanic", 12.5, 1, 7.5, 90.0)
    return p


def vanilla_unicorn(pal):
    """The Vanilla Unicorn: a windowless club with a neon sign, a bar along one wall and a stage with two poles at the back."""
    p = Plan("vanilla_unicorn", pal)
    X0, X1, Z0, Z1 = 5, 15, 1, 11
    forecourt(p, 4, 12)
    # the VIP rooms run under the apron: its top is stone brick whatever the village, for gravel or sand would fall into them
    p.fill(2, 4, 0, 0, 0, 12, "minecraft:stone_bricks")
    # red carpet from the street to the door, between rope posts with lamps on the last pair
    p.fill(1, 4, 1, 1, 6, 6, "minecraft:red_carpet")
    for x in (2, 4):
        for z in (5, 7):
            p.post(x, 1, z)
    for z in (5, 7):
        p.post(4, 2, z)
        p.lantern(4, 3, z, False)
    # shell: no windows but a strip of pink glass high on the front
    p.fill(X0, X1, 0, 0, Z0, Z1, pal["base"])
    p.fill(X0 + 1, X1 - 1, 0, 0, Z0 + 1, Z1 - 1, "minecraft:polished_blackstone")
    p.fill(X0, X1, 1, 4, Z0, Z0, pal["wall"]); p.fill(X0, X1, 1, 4, Z1, Z1, pal["wall"])
    p.fill(X0, X0, 1, 4, Z0, Z1, pal["wall"]); p.fill(X1, X1, 1, 4, Z0, Z1, pal["wall"])
    for x, z in ((X0, Z0), (X0, Z1), (X1, Z0), (X1, Z1)):
        p.log(x, 1, 4, z)
    p.clear(X0 + 1, X1 - 1, 1, 4, Z0 + 1, Z1 - 1)
    for z in (3, 4, 8, 9):
        p.put(X0, 3, z, "minecraft:magenta_stained_glass")
    p.door(X0, 1, 6, "west")
    roof(p, X0, X1, Z0, Z1, 4)
    p.decor(X0 - 1, 4, 6, "unicorn_sign")
    # dark overhead: the room is lit by its stage and its bar, not from the ceiling
    p.fill(X0 + 1, X1 - 1, 5, 5, Z0 + 1, Z1 - 1, "minecraft:black_concrete")
    # aisle from the door to the stage
    p.fill(6, 10, 1, 1, 6, 6, "minecraft:magenta_carpet")
    # the stage across the back, lit at its front corners, a pole from floor to ceiling at each end
    p.fill(12, 14, 1, 1, 2, 10, "minecraft:purpur_block")
    for z in (2, 10):
        p.put(12, 1, z, "minecraft:pearlescent_froglight", {"axis": "y"})
    p.stairs(11, 1, 6, "east", block="minecraft:purpur_stairs")
    for z in (4, 8):
        for y in (2, 3, 4):
            p.decor(13, y, z, "dance_pole")
        p.npc("dancer", 13.5 - 0.6, 2, z + 0.5, -90.0)
    # a velvet drop behind the stage, a speaker at its foot between the poles
    for z in range(2, 11):
        for y in (2, 3, 4):
            p.decor(14, y, z, "stage_curtain")
    p.put(14, 2, 6, "golfgti:club_speaker", {"facing": "west", "on": "true"})
    # spotlights on the ceiling before the stage, turned to it: one to each pole and one between
    for z, colour in ((4, 0), (6, 2), (8, 1)):
        p.put(11, 4, z, "golfgti:stage_light", {"facing": "east", "colour": str(colour)})
    p.put(8, 4, 6, "golfgti:stage_light", {"facing": "east", "colour": "3"})
    # the bar along the north wall: the barman is shut in behind the counter with his barrels
    for x in range(6, 11):
        p.put(x, 1, 4, pal["counter"])
    for z in (2, 3):
        p.put(11, 1, z, pal["counter"])
    p.put(6, 1, 2, "minecraft:barrel", {"facing": "up", "open": "false"})
    p.put(10, 1, 2, "minecraft:barrel", {"facing": "south", "open": "false"})
    p.put(10, 2, 2, "minecraft:barrel", {"facing": "south", "open": "false"})
    p.lantern(6, 2, 4, False); p.lantern(10, 2, 4, False)
    for x in (7, 9):
        p.stairs(x, 1, 5, "south", block=pal["counter_stair"])                                                # bar stools
    p.npc("bartender", 8.5, 1, 3.5, 0.0)
    # tables on the south side, their seats turned to the stage, and a jukebox beside them
    for x in (9, 11):
        p.post(x, 1, 8)
        p.put(x, 2, 8, pal["carpet"])
        p.stairs(x - 1, 1, 8, "west", block=pal["counter_stair"])
    p.put(7, 1, 8, "minecraft:jukebox", {"has_record": "false"})
    p.below = Plan("vanilla_unicorn_vip", pal)
    vip_room(p, X0, X1, Z0, Z1)
    p.jigsaw()
    return p


def vip_room(p, X0, X1, Z0, Z1):
    """The club's VIP area, under its floor and the apron before it. Club coordinates; the floor row is y = -4, the rooms y = -3..-1,
    and the club's own floor (y = 0) is their ceiling:

        x      3 4 5 6 7 8 9 10 11 12 13 14 15
        z1-2   restroom: toilets at x 3, 5, the glory stall x 7..8 | its closet x 9..11 | apron | stage (podium, pole, curtain), x 13..15 z 1..3
        z3     cubicle doors                             wall     seats
        z4-5   washroom, basins | wall | alcove (x 10..12, z 4) | passage x 13, z 4..6, beside the stage
        z6     wall, door at x 8                                 | bedroom door (13,7)
        z7-11  central hall x 3..11: lounge, the host's bar, stairs down along z 10 | bedroom x 13..15 z 8..11, double bed at x 14, 15

    The cellar is a template of its own with its whole shell in it: floor, four walls and (under the club and the stone-brick
    apron) the club's own floor as ceiling, so the rooms cannot open into caves or water."""
    pal = p.pal
    brick, floor = "minecraft:polished_blackstone_bricks", "minecraft:polished_blackstone"
    tile, tile2, wall_q = "minecraft:white_concrete", "minecraft:light_gray_concrete", "minecraft:smooth_quartz"
    sofa = "minecraft:crimson_stairs"
    door = "minecraft:dark_oak_door"

    def put_door(x, z, facing):
        for half, dy in (("lower", 0), ("upper", 1)):
            p.put(x, -3 + dy, z, door, {"facing": facing, "half": half, "hinge": "left", "open": "false", "powered": "false"})

    def hang(x, y, z, block="minecraft:lantern"):
        p.put(x, y, z, block, {"hanging": "true", "waterlogged": "false"})

    # the shell: everything solid, the floor row under the rooms; the rooms are cut out of it
    p.fill(2, 16, -4, -1, 0, 12, brick)
    p.fill(3, 15, -4, -4, 1, 11, floor)
    # the hall, the alcove before the stage, the apron along it
    p.clear(3, 11, -3, -1, 7, 11)
    p.clear(10, 11, -3, -1, 4, 6)
    p.clear(10, 12, -3, -1, 4, 4)
    p.clear(12, 12, -3, -1, 1, 3)
    # the stage in the north-east corner: a podium, a pole, a velvet drop, seats on the apron
    p.clear(13, 15, -3, -1, 1, 3)
    p.fill(13, 15, -3, -3, 1, 3, "minecraft:purpur_block")
    for z in (1, 3):
        p.put(13, -3, z, "minecraft:pearlescent_froglight", {"axis": "y"})
    for y in (-2, -1):
        p.decor(14, y, 2, "dance_pole")
    for z in (1, 2, 3):
        for y in (-2, -1):
            p.decor(15, y, z, "stage_curtain")
    p.npc("dancer", 14.5 - 0.6, -2, 2.5, -90.0, vip=True)
    p.put(12, -1, 2, "golfgti:stage_light", {"facing": "east", "colour": "0"})
    for z in (1, 2, 3):
        p.stairs(12, -3, z, "west", block=sofa)
    p.put(10, -3, 4, "golfgti:club_speaker", {"facing": "east", "on": "true"})
    p.fill(10, 11, -3, -3, 5, 6, "minecraft:red_carpet")
    p.put(11, -3, 4, "minecraft:red_carpet")
    p.put(11, -3, 6, "minecraft:jukebox", {"has_record": "false"})
    # the passage beside the stage, and the bedroom at the end of it
    p.clear(13, 13, -3, -1, 4, 7)
    p.fill(13, 13, -3, -3, 4, 7, "minecraft:red_carpet")
    p.put(13, -1, 7, brick)
    hang(13, -1, 5)
    p.put(13, 0, 5, "minecraft:pearlescent_froglight", {"axis": "y"})
    p.clear(13, 15, -3, -1, 8, 11)
    p.fill(13, 15, -4, -4, 8, 11, "minecraft:crimson_planks")
    p.fill(13, 15, -3, -3, 8, 9, "minecraft:red_carpet")
    for x in (14, 15):
        p.put(x, -3, 10, "minecraft:magenta_bed", {"facing": "south", "occupied": "false", "part": "foot"})
        p.put(x, -3, 11, "minecraft:magenta_bed", {"facing": "south", "occupied": "false", "part": "head"})
    p.put(13, -3, 11, "minecraft:barrel", {"facing": "up", "open": "false"})
    p.put(13, -2, 11, "minecraft:pink_candle", {"candles": "3", "lit": "true", "waterlogged": "false"})
    p.put(13, -3, 10, "minecraft:pink_carpet")
    # against the east wall, turned to the room: a St Andrew's cross and the stocks, clear of the door, the bed and the way in
    p.decor(15, -3, 8, "st_andrews_cross", "west")
    p.decor(15, -3, 9, "stocks", "west")
    hang(14, -1, 9, "minecraft:soul_lantern")
    # the restroom in the north-west: two cubicles with toilets and the glory stall (x 7..8), with doors; a washroom with basins, tiles
    p.fill(3, 9, -3, -1, 1, 6, wall_q)
    for x in (3, 5):
        p.clear(x, x, -3, -1, 1, 2)
        p.put(x, -3, 1, "golfgti:toilet", {"facing": "south"})
        hang(x, -1, 2)
        put_door(x, 3, "south")
    p.clear(3, 8, -3, -1, 4, 5)
    p.fill(3, 8, -4, -4, 1, 5, tile)
    for x in range(3, 9):
        for z in range(1, 6):
            if (x + z) % 2:
                p.put(x, -4, z, tile2)
    for z in (4, 5):
        p.put(3, -3, z, "minecraft:water_cauldron", {"level": "3"})
        p.put(2, -2, z, "minecraft:tinted_glass")
    hang(5, -1, 4); hang(8, -1, 5)
    # the way in from the hall
    p.clear(8, 8, -3, -1, 6, 6)
    put_door(8, 6, "north")
    p.put(8, -1, 6, wall_q)
    # the glory stall: two by two, no toilet, a door; in its east wall (x 9) the one opening, a thin panel with a hole in it (the block's
    # own back is open air), and behind it a closed, dark closet (x 9..11, z 1), a pillar at its end. A dancer is bent over at it for good:
    # on her feet before the panel as far as HoleActs.station() has her (-0.306 before its face), turned to it, held by Glory.
    p.clear(7, 8, -3, -1, 1, 2)
    hang(7, -1, 2)
    put_door(7, 3, "south")
    p.put(9, -3, 1, "golfgti:stall_hole", {"facing": "west"})
    p.clear(10, 11, -3, -1, 1, 1)
    for x in (10, 11):
        p.fill(x, x, -3, -1, 0, 0, "minecraft:black_concrete")
        p.fill(x, x, -3, -1, 2, 2, "minecraft:black_concrete")
    p.fill(12, 12, -3, -1, 1, 1, "minecraft:black_concrete")
    p.npc("dancer", 9.0 - 0.306, -3, 1.5, -90.0, glory=True)
    # the hall: a lounge about a low table, the host's bar in the south-west corner, light
    p.fill(7, 10, -3, -3, 8, 9, "minecraft:red_carpet")
    for x in (7, 8, 9):
        p.stairs(x, -3, 7, "north", block=sofa)
    p.stairs(6, -3, 8, "west", block=sofa)
    p.put(8, -3, 8, "minecraft:gold_block")
    p.put(8, -2, 8, "minecraft:red_carpet")
    for x in range(3, 6):
        p.put(x, -3, 9, pal["counter"])
    for z in (9, 10, 11):
        p.put(6, -3, z, pal["counter"])
    p.put(6, -3, 9, "minecraft:gold_block")
    p.put(3, -3, 11, "minecraft:barrel", {"facing": "up", "open": "false"})
    p.lantern(4, -2, 9, False)
    p.npc("bartender", 4.5, -3, 10.5, 180.0, vip=True)
    p.put(11, -3, 10, "minecraft:red_carpet")
    for x, z in ((5, 8), (9, 8), (4, 7), (11, 8)):
        hang(x, -1, z)
    for x, z in ((12, 8), (12, 10), (5, 12), (9, 12)):
        p.put(x, -2, z, "minecraft:ochre_froglight", {"axis": "y"})
    # the stairs down from the club: along the south wall, past a velvet rope by the door
    p.fill(7, 10, 1, 4, 9, 9, pal["wall"])
    p.fill(10, 10, 1, 4, 10, 10, pal["wall"])
    p.decor(6, 1, 9, "velvet_rope", "north")
    p.fill(6, 6, 1, 1, 7, 8, "minecraft:red_carpet"); p.put(6, 1, 10, "minecraft:red_carpet")
    for k in range(4):
        x = 7 + k
        p.stairs(x, -k, 10, "west", block="minecraft:polished_blackstone_brick_stairs")
        for y in range(-k + 1, 1):
            p.put(x, y, 10, "minecraft:air")
        for y in range(-3, -k):
            p.put(x, y, 10, brick)
    p.lantern(8, 4, 10, True)


def main():
    for vtype, pal in PALETTES.items():
        d = os.path.join(OUT, vtype)
        os.makedirs(d, exist_ok=True)
        for name, build in (("bank", bank), ("gun_shop", gun_shop), ("dealership", dealership), ("customs", customs), ("vanilla_unicorn", vanilla_unicorn)):
            plan = build(pal)
            with open(os.path.join(d, name + ".nbt"), "wb") as f:
                f.write(nbtio.dumps(plan.to_nbt()))
            print(vtype, name, plan.size, len(plan.blocks), "blocks", len(plan.entities), "entities")
            if plan.below:
                with open(os.path.join(d, plan.below.name + ".nbt"), "wb") as f:
                    f.write(nbtio.dumps(plan.below.to_nbt()))
                print(vtype, plan.below.name, plan.below.size, len(plan.below.blocks), "blocks", len(plan.below.entities), "entities")


if __name__ == "__main__":
    main()
