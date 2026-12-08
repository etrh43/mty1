"""The toys of gen_looks.py, each drawn as the object it is: a slim vibrator, a wand massager with a round head, a plug with a flared
base, and a strap-on on its harness plate. The strap-on's shaft rises from the middle of the model, which is where the game sets it
on the hips of whoever wears it."""
from looks_core import Model, Sheet, display, leather, plastic, rubber, steel

BLACK = (34, 28, 30)


def vibrator():
    sh = Sheet()
    sh.add("body", 16, 32, plastic, (214, 70, 130), 201)
    sh.add("tip", 16, 16, plastic, (232, 104, 158), 202)
    sh.add("cap", 16, 16, plastic, (58, 52, 60), 203)
    sh.add("ring", 16, 8, steel, (196, 200, 210), 204)
    m = Model(sh)
    # a dark cap with the dial in it, a steel ring, and the shaft tapering to a rounded tip
    m.column(8, 8, 1.35, 2.0, 3.4, "cap")
    m.column(8, 8, 1.5, 3.4, 3.8, "ring")
    m.column(8, 8, 1.25, 3.8, 11.6, "body", side="body")
    m.column(8, 8, 1.05, 11.6, 12.6, "tip")
    m.sphere(8, 12.7, 8, 1.0, "tip")
    return sh, m, display(gui=(18, -30, 0))


def wand():
    sh = Sheet()
    sh.add("handle", 16, 32, plastic, (236, 234, 228), 211)
    sh.add("neck", 16, 8, rubber, 212, (150, 152, 160))
    sh.add("head", 24, 24, rubber, 213, (196, 198, 206))
    sh.add("button", 8, 8, plastic, (70, 120, 200), 214)
    m = Model(sh)
    # a long white handle with two buttons, a flexible neck, and the round head
    m.column(8, 8, 1.15, 1.0, 8.8, "handle", side="handle")
    m.column(8, 8, 1.3, 1.0, 1.6, "neck")
    m.box((7.5, 5.0, 6.7), (8.5, 5.8, 7.0), "button")
    m.box((7.5, 6.4, 6.7), (8.5, 7.2, 7.0), "button")
    m.column(8, 8, 0.75, 8.8, 10.2, "neck")
    m.sphere(8, 12.2, 8, 2.3, "head")
    return sh, m, display(gui=(18, -30, 0))


def plug():
    sh = Sheet()
    sh.add("body", 24, 24, rubber, 221, (40, 36, 44))
    sh.add("base", 16, 16, rubber, 222, (30, 28, 34))
    sh.add("gem", 8, 8, plastic, (196, 40, 70), 223)
    m = Model(sh)
    # a flat flared base with a stone set under it, a narrow neck, and the bulb tapering to its tip
    m.box((5.2, 3.0, 7.0), (10.8, 3.7, 9.0), "base")
    m.column(8, 8, 0.9, 2.6, 3.0, "gem")
    m.column(8, 8, 0.6, 3.7, 5.0, "body")
    m.column(8, 8, 1.3, 5.0, 5.8, "body")
    m.column(8, 8, 1.85, 5.8, 7.6, "body", side="body")
    m.column(8, 8, 1.45, 7.6, 8.8, "body")
    m.column(8, 8, 0.95, 8.8, 9.8, "body")
    m.column(8, 8, 0.5, 9.8, 10.5, "body")
    return sh, m, display(gui=(18, -30, 0))


def strap_on():
    sh = Sheet()
    sh.add("plate", 24, 16, leather, BLACK, 231, None, False)
    sh.add("strap", 16, 8, leather, (46, 34, 34), 232, None, False)
    sh.add("ring", 16, 8, steel, (196, 200, 210), 233)
    sh.add("shaft", 16, 32, rubber, 234, (120, 44, 110))
    sh.add("tip", 16, 16, rubber, 235, (146, 62, 134))
    m = Model(sh)
    # the plate that lies against the body, its straps to either side and below, the ring that holds the shaft, and the shaft
    m.box((5.4, 7.2, 6.0), (10.6, 8.0, 10.0), "plate")
    m.box((1.6, 7.3, 7.2), (5.4, 7.8, 8.8), "strap")
    m.box((10.6, 7.3, 7.2), (14.4, 7.8, 8.8), "strap")
    m.box((7.2, 7.3, 10.0), (8.8, 7.8, 13.4), "strap")
    m.column(8, 8, 1.5, 8.0, 8.4, "ring")
    m.column(8, 8, 1.05, 8.0, 12.9, "shaft", side="shaft")
    m.sphere(8, 13.0, 8, 1.1, "tip")
    return sh, m, display(gui=(18, -30, 0))
