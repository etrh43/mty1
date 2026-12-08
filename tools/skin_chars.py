"""The car dealer, the garage mechanic and the two villager outfits, painted with skin_art."""
import numpy as np
from PIL import Image

from pixelart import tone
from skin_art import ARM, BODY, HEAD, LEG, Skin, face, hair


def car_dealer():
    s = Skin()
    skin, hr, suit, shirt, tie = (228, 180, 142), (52, 38, 30), (34, 46, 88), (244, 244, 246), (196, 34, 44)
    trouser = tuple(int(c * 0.9) for c in suit)
    face(s, skin, hr, (70, 108, 160), brow=tone(hr, 0.0), mouth=(170, 90, 84))
    hair(s, hr, front_rows=1, back_rows=6)
    s.on(HEAD, "front", 0, 1, 0, 2, hr, 0.0, "cloth"); s.on(HEAD, "front", 7, 1, 7, 2, hr, 0.0, "cloth")   # sideburns
    s.on(HEAD, "front", 2, 1, 5, 1, hr, 0.15, "cloth")                                                       # swept fringe
    s.on(HEAD, "front", 3, 6, 4, 6, hr, 0.0)                                                                  # moustache
    s.px(HEAD, "front", 2, 6, tone(hr, 0.1)); s.px(HEAD, "front", 5, 6, tone(hr, 0.1))
    s.px(HEAD, "front", 3, 7, (170, 88, 84)); s.px(HEAD, "front", 4, 7, (170, 88, 84))
    # body: pinstriped suit, shirt and tie front, belt with a brass buckle
    s.box(*BODY, suit)
    for x in range(8):
        if x % 3 == 1:
            s.on(BODY, "front", x, 0, x, 10, suit, 0.1); s.on(BODY, "back", x, 0, x, 10, suit, 0.1)
    s.on(BODY, "front", 2, 0, 5, 8, shirt, 0.0, "cloth")
    s.on(BODY, "front", 2, 0, 2, 8, shirt, -0.08); s.on(BODY, "front", 5, 0, 5, 8, shirt, -0.2)
    for y in (3, 6):
        s.px(BODY, "front", 4, y, (196, 198, 206))
    s.on(BODY, "front", 0, 10, 7, 10, (22, 22, 28), 0.0)
    s.px(BODY, "front", 3, 10, (222, 184, 70)); s.px(BODY, "front", 4, 10, (222, 184, 70))
    s.px(BODY, "front", 3, 10, (250, 224, 130))
    s.band(BODY, 11, 11, trouser, -0.1)
    s.on(BODY, "back", 0, 10, 7, 10, (22, 22, 28), 0.0)
    s.box(*ARM, suit)
    for x in range(4):
        if x % 3 == 1:
            s.band(ARM, 0, 8, suit, 0.1, "cloth", ("front", "back"))
    s.band(ARM, 8, 8, shirt, 0.0)                                                                             # cuff
    s.band(ARM, 9, 11, skin, 0.0, "skin")
    s.on(ARM, "bottom", 0, 0, 3, 3, skin, -0.05)
    s.px(ARM, "front", 1, 9, (214, 218, 226)); s.px(ARM, "front", 2, 9, (170, 176, 188))                      # watch strap
    s.px(ARM, "front", 2, 9, (222, 184, 70))
    s.box(*LEG, trouser)
    s.on(LEG, "front", 1, 0, 1, 8, trouser, 0.12)                                                             # crease
    s.on(LEG, "back", 1, 0, 1, 8, trouser, 0.08)
    s.band(LEG, 10, 11, (24, 24, 30), 0.0)
    s.on(LEG, "front", 0, 10, 3, 10, (24, 24, 30), 0.3)
    s.on(LEG, "bottom", 0, 0, 3, 3, (16, 16, 20), 0.0)
    # jacket (0,32): open in a V over the shirt, lapels, pocket square, buttons
    J = (0, 32, 8, 12, 4)
    s.box(*J, suit)
    for x in range(8):
        if x % 3 == 1:
            s.on(J, "front", x, 0, x, 11, suit, 0.1); s.on(J, "back", x, 0, x, 11, suit, 0.1)
    for y in range(12):
        half = 2 if y < 3 else (1 if y < 8 else 0)
        if half:
            s.on(J, "front", 4 - half, y, 3 + half, y, None, 0.0)
    for y in range(8):
        half = 2 if y < 3 else 1
        s.px(J, "front", 3 - half, y, tone(suit, 0.32)); s.px(J, "front", 4 + half, y, tone(suit, 0.2))
    s.px(J, "front", 6, 2, (244, 244, 248)); s.px(J, "front", 6, 3, (214, 214, 222))
    s.px(J, "front", 4, 9, (222, 184, 70))
    s.on(J, "top", 2, 0, 5, 3, None, 0.0)
    s.band(J, 11, 11, suit, -0.2)
    # tie (26,32) and clipboard (34,32)
    T = (26, 32, 2, 7, 1)
    s.box(*T, tie, "cloth")
    s.on(T, "front", 0, 0, 1, 0, tone(tie, -0.4), 0.0)
    s.on(T, "front", 0, 1, 0, 6, tone(tie, 0.2), 0.0); s.on(T, "front", 1, 1, 1, 6, tone(tie, -0.15), 0.0)
    s.px(T, "front", 0, 3, tone(tie, 0.5)); s.px(T, "front", 1, 5, tone(tie, 0.4))
    C = (34, 32, 4, 5, 1)
    s.box(*C, (150, 108, 68), "cloth")
    s.on(C, "front", 0, 1, 3, 4, (246, 246, 238), 0.0)
    s.on(C, "front", 1, 0, 2, 0, (186, 190, 200), 0.0)
    s.px(C, "front", 1, 0, (226, 230, 238))
    for (x0, x1, y) in ((0, 3, 1), (0, 2, 2), (0, 3, 3)):
        s.on(C, "front", x0, y, x1, y, (150, 154, 170), 0.0)
    s.px(C, "front", 3, 4, (200, 36, 44))
    return s.image()


def garage_mechanic():
    s = Skin()
    skin, hr, denim, shirt, cap = (208, 160, 122), (92, 62, 38), (44, 90, 168), (210, 210, 206), (244, 140, 32)
    grease = (38, 34, 34)
    face(s, skin, hr, (84, 60, 36), brow=tone(hr, -0.15), mouth=(160, 88, 78))
    # stubble and a smear of grease on the cheek
    for x in range(1, 7):
        s.px(HEAD, "front", x, 7, tone(skin, -0.22))
    s.px(HEAD, "front", 6, 6, grease)
    for x in (1, 2, 5):
        s.px(HEAD, "front", x, 6, tone(skin, -0.12))
    # peaked cap with a badge
    s.on(HEAD, "top", 0, 0, 7, 7, cap, 0.1, "cloth")
    for sd in ("front", "back", "left", "right"):
        s.on(HEAD, sd, 0, 0, 7, 1, cap, 0.0, "cloth")
    s.on(HEAD, "front", 0, 2, 7, 2, tone(cap, -0.45), 0.0)
    s.on(HEAD, "back", 0, 2, 7, 2, tone(cap, -0.45), 0.0)
    s.on(HEAD, "left", 0, 2, 7, 2, tone(cap, -0.45), 0.0); s.on(HEAD, "right", 0, 2, 7, 2, tone(cap, -0.45), 0.0)
    s.on(HEAD, "front", 3, 0, 4, 1, (246, 246, 242), 0.0)
    s.px(HEAD, "front", 3, 0, (255, 255, 255)); s.px(HEAD, "front", 4, 1, (200, 36, 44))
    s.on(HEAD, "top", 3, 3, 4, 4, tone(cap, -0.3), 0.0)                                                         # button
    s.on(HEAD, "back", 0, 3, 7, 4, hr, 0.0, "cloth")                                                            # hair under the cap
    for sd in ("left", "right"):
        s.on(HEAD, sd, 2, 3, 7, 4, hr, 0.0, "cloth")
    # body: shirt with the bib overalls over it
    s.box(*BODY, shirt)
    s.band(BODY, 6, 11, denim, 0.0, "cloth")
    s.on(BODY, "front", 2, 2, 5, 5, denim, 0.0, "cloth")
    for x in (1, 6):
        s.on(BODY, "front", x, 0, x, 5, denim, 0.0, "cloth"); s.on(BODY, "back", x, 0, x, 5, denim, 0.0, "cloth")
    s.px(BODY, "front", 2, 2, (222, 184, 70)); s.px(BODY, "front", 5, 2, (222, 184, 70))
    s.px(BODY, "front", 2, 2, (250, 224, 130))
    s.on(BODY, "front", 3, 3, 4, 4, denim, -0.28)                                                               # bib pocket
    for x in range(3, 5):
        s.px(BODY, "front", x, 3, tone(denim, -0.45)); s.px(BODY, "front", x, 4, tone(denim, -0.05))
    s.px(BODY, "front", 3, 3, (232, 150, 50)); s.px(BODY, "front", 4, 3, (232, 150, 50))
    s.on(BODY, "front", 2, 6, 5, 6, tone(denim, -0.4), 0.0)                                                     # waist seam
    # worn stitching and grease
    for x in (0, 7):
        s.px(BODY, "front", x, 8, (232, 150, 50)); s.px(BODY, "front", x, 10, (232, 150, 50))
    for (x, y, c) in ((5, 8, grease), (6, 9, grease), (1, 7, grease), (5, 9, tone(grease, 0.15)), (2, 10, grease)):
        s.px(BODY, "front", x, y, c)
    s.px(BODY, "back", 3, 8, grease); s.px(BODY, "back", 4, 9, grease)
    s.box(*ARM, shirt)
    s.band(ARM, 4, 4, tone(shirt, -0.3), 0.0)                                                                   # rolled cuff
    s.band(ARM, 5, 8, skin, 0.0, "skin")
    s.band(ARM, 9, 11, (84, 68, 54), 0.0, "cloth")                                                              # work gloves
    s.on(ARM, "bottom", 0, 0, 3, 3, (70, 56, 44), 0.0)
    s.px(ARM, "front", 1, 7, grease); s.px(ARM, "front", 2, 6, tone(grease, 0.2))
    s.px(ARM, "front", 1, 10, tone((84, 68, 54), 0.3))
    s.box(*LEG, denim)
    s.on(LEG, "front", 1, 3, 2, 4, denim, -0.25)                                                                # knee patch
    s.px(LEG, "front", 1, 3, (232, 150, 50)); s.px(LEG, "front", 2, 4, (232, 150, 50))
    s.px(LEG, "front", 2, 7, grease); s.px(LEG, "front", 1, 8, tone(grease, 0.15))
    s.on(LEG, "front", 3, 0, 3, 8, denim, -0.15)
    s.band(LEG, 9, 11, (84, 56, 34), 0.0, "cloth")
    s.on(LEG, "front", 0, 9, 3, 9, (84, 56, 34), 0.25)
    s.on(LEG, "bottom", 0, 0, 3, 3, (44, 30, 20), 0.0)
    # cap peak (0,32)
    P = (0, 32, 8, 1, 3)
    s.box(*P, cap, "cloth")
    s.on(P, "top", 0, 0, 7, 2, cap, 0.12, "cloth")
    s.on(P, "front", 0, 0, 7, 0, tone(cap, -0.4), 0.0)
    # tool belt (0,37)
    B = (0, 37, 9, 2, 5)
    s.box(*B, (92, 62, 36), "cloth")
    s.on(B, "front", 4, 0, 4, 1, (222, 184, 70), 0.0)
    s.px(B, "front", 4, 0, (250, 224, 130))
    for x in (1, 2, 6, 7):
        s.px(B, "front", x, 0, tone((92, 62, 36), 0.25))
    # pouch (30,37)
    Q = (30, 37, 2, 3, 1)
    s.box(*Q, (112, 76, 44), "cloth")
    s.on(Q, "front", 0, 0, 1, 0, tone((112, 76, 44), -0.35), 0.0)
    s.px(Q, "front", 1, 1, (222, 184, 70))
    # spanner (0,45) and its jaw (18,45)
    W = (0, 45, 1, 1, 7)
    s.box(*W, (186, 192, 204), "none")
    s.on(W, "top", 0, 0, 0, 6, (232, 236, 244), 0.0)
    s.on(W, "right", 0, 0, 6, 0, (232, 236, 244), 0.0); s.on(W, "left", 0, 0, 6, 0, (120, 126, 140), 0.0)
    J = (18, 45, 3, 2, 2)
    s.box(*J, (200, 206, 216), "none")
    s.on(J, "front", 1, 0, 1, 1, (60, 64, 76), 0.0); s.on(J, "top", 1, 0, 1, 0, (60, 64, 76), 0.0)
    s.px(J, "front", 0, 0, (240, 244, 250))
    return s.image()


def bartender():
    """The barman of the Vanilla Unicorn: slicked hair, a black waistcoat over a white shirt, a pink bow tie."""
    s = Skin()
    skin, hr, vest, shirt, bow = (214, 168, 130), (28, 24, 26), (26, 26, 32), (240, 240, 244), (232, 76, 154)
    face(s, skin, hr, (60, 90, 70), brow=tone(hr, 0.1), mouth=(164, 90, 84))
    hair(s, hr, front_rows=1, back_rows=5)
    s.on(HEAD, "front", 1, 1, 6, 1, hr, 0.2, "cloth")                                                         # slicked back
    s.box(*BODY, shirt)
    for sd in ("front", "back"):
        s.on(BODY, sd, 0, 2, 7, 9, vest, 0.0, "cloth")
    for sd in ("left", "right"):
        s.on(BODY, sd, 0, 2, 3, 9, vest, -0.1, "cloth")
    s.on(BODY, "front", 3, 0, 4, 4, shirt, 0.0, "cloth")                                                      # shirt front in the V
    s.on(BODY, "front", 2, 0, 5, 1, shirt, 0.0, "cloth")
    s.px(BODY, "front", 2, 0, bow); s.px(BODY, "front", 5, 0, bow); s.px(BODY, "front", 3, 0, tone(bow, -0.3)); s.px(BODY, "front", 4, 0, tone(bow, -0.3))
    for y in (5, 7, 9):
        s.px(BODY, "front", 4, y, (214, 180, 80))                                                             # buttons
    s.band(BODY, 10, 11, (20, 20, 26), 0.0)
    s.box(*ARM, shirt)
    s.band(ARM, 3, 3, (20, 20, 26), 0.0)                                                                      # sleeve garter
    s.band(ARM, 9, 11, skin, 0.0, "skin")
    s.on(ARM, "bottom", 0, 0, 3, 3, skin, -0.05)
    s.box(*LEG, (22, 22, 28))
    s.band(LEG, 10, 11, (12, 12, 14), 0.0)
    s.on(LEG, "bottom", 0, 0, 3, 3, (10, 10, 12), 0.0)
    # the bottle in his hand (ShopNpcModel.bartender): green glass with a label, a dark neck with a gold cap
    glass, label = (36, 110, 62), (236, 226, 190)
    for x in range(14):
        for y in range(32, 39):
            s.put(x, y, tone(glass, 0.12 if (x + y) % 5 == 0 else (-0.12 if x % 7 == 6 else 0.0)))
    for x in range(5, 12):
        for y in range(35, 38):
            s.put(x, y, label)
    for x in range(14, 20):
        for y in range(32, 35):
            s.put(x, y, (214, 180, 80) if y == 32 else tone(glass, -0.3))
    return s.image()


def gunsmith():
    """The gunsmith: the mechanic's cut in other cloth. His cap and overalls are olive drab, his shirt a dark khaki, and what the
    mechanic's hand holds as a spanner is in his a cleaning rod with a brass jag (ShopNpcModel.mechanic)."""
    import colorsys
    a = np.array(garage_mechanic().convert("RGBA"))
    for y in range(a.shape[0]):
        for x in range(a.shape[1]):
            r, g, b, al = (int(v) for v in a[y, x])
            if not al:
                continue
            h, sat, val = colorsys.rgb_to_hsv(r / 255, g / 255, b / 255)
            if sat > 0.35 and 0.5 < h < 0.72:                       # the denim
                r, g, b = (int(c * 255) for c in colorsys.hsv_to_rgb(0.2, 0.36, val * 0.72))
            elif sat > 0.5 and 0.03 < h < 0.13 and val > 0.75:      # the cap
                r, g, b = (int(c * 255) for c in colorsys.hsv_to_rgb(0.22, 0.42, val * 0.5))
            elif sat < 0.12 and val > 0.8 and y >= 16:              # the shirt
                r, g, b = (int(c * 255) for c in colorsys.hsv_to_rgb(0.11, 0.3, val * 0.62))
            a[y, x] = (r, g, b, al)
    for x in range(0, 26):
        for y in range(45, 54):
            if a[y, x, 3]:
                a[y, x] = (198, 160, 70, 255) if x >= 18 else (70 + (x * 7 + y * 3) % 18, 72 + (x * 7 + y * 3) % 18, 80 + (x * 7 + y * 3) % 18, 255)
    return Image.fromarray(a, "RGBA")


def outfit(name, jacket, shirt, accent, legs=None):
    """The villager jacket layer (the 0.5-inflated body box at u=0, v=38): suit and tie, or denim overalls."""
    s = Skin()
    box = (0, 38, 8, 12, 6)
    s.box(*box, jacket, "cloth")
    if shirt:
        for x in range(8):
            if x % 3 == 1:
                s.on(box, "front", x, 0, x, 11, jacket, 0.08, "cloth")
        s.on(box, "front", 3, 0, 4, 6, shirt, 0.0, "cloth")
        s.on(box, "front", 3, 0, 3, 6, shirt, 0.05); s.on(box, "front", 4, 0, 4, 6, shirt, -0.12)
        s.px(box, "front", 3, 0, tone(accent, 0.2)); s.px(box, "front", 4, 0, tone(accent, -0.2))
        s.on(box, "front", 3, 1, 4, 5, accent, 0.0, "cloth")
        s.px(box, "front", 3, 5, tone(accent, -0.35)); s.px(box, "front", 4, 5, tone(accent, -0.35))
        for y in (8, 10):
            s.px(box, "front", 3, y, (222, 184, 70))
        s.on(box, "front", 0, 11, 7, 11, jacket, -0.25)
        s.on(box, "front", 0, 0, 0, 5, jacket, 0.18); s.on(box, "front", 7, 0, 7, 5, jacket, -0.1)
    if legs:
        s.on(box, "front", 0, 9, 7, 9, accent, 0.0, "cloth")
        s.px(box, "front", 3, 9, (222, 184, 70)); s.px(box, "front", 4, 9, (222, 184, 70))
        s.on(box, "front", 2, 3, 5, 8, legs, -0.12, "cloth")
        s.on(box, "front", 3, 5, 4, 6, legs, -0.3)
        s.px(box, "front", 2, 3, (222, 184, 70)); s.px(box, "front", 5, 3, (222, 184, 70))
        s.on(box, "front", 1, 0, 1, 3, legs, 0.0, "cloth"); s.on(box, "front", 6, 0, 6, 3, legs, 0.0, "cloth")
        s.on(box, "front", 3, 5, 4, 5, accent, 0.0)
    return s.image()


# The club's patrons: (skin, hair, eyes, top, its trim, legs, shoes, long hair, a jacket open over the top)
PATRONS = (
    ((222, 176, 138), (64, 44, 30), (70, 100, 150), (36, 60, 110), (220, 220, 226), (40, 42, 52), (20, 20, 24), False, True),
    ((176, 124, 90), (22, 20, 22), (60, 44, 30), (150, 30, 44), (30, 30, 34), (30, 30, 36), (236, 236, 236), False, False),
    ((236, 196, 164), (170, 120, 60), (80, 120, 90), (238, 238, 240), (40, 40, 48), (52, 70, 110), (90, 60, 40), False, False),
    ((120, 80, 58), (16, 14, 14), (50, 36, 26), (60, 60, 68), (214, 180, 80), (24, 24, 28), (16, 16, 18), False, True),
    ((230, 184, 150), (120, 44, 30), (60, 110, 80), (24, 24, 30), (232, 76, 154), (24, 24, 30), (232, 76, 154), True, False),
    ((204, 156, 120), (30, 24, 26), (80, 60, 40), (110, 40, 120), (240, 220, 240), (40, 40, 60), (20, 20, 24), True, True),
)


def patron(i):
    """A guest of the Vanilla Unicorn dressed for a night out: four men and two women (PatronEntity.LOOKS)."""
    skin, hr, eye, top, trim, legs, shoes, long_hair, jacket = PATRONS[i]
    s = Skin()
    face(s, skin, hr, eye, brow=tone(hr, 0.1), mouth=(176, 70, 84) if long_hair else (160, 92, 84))
    hair(s, hr, front_rows=2 if long_hair else 1, back_rows=8 if long_hair else 4 + i % 2, part_left=i % 2 == 0)
    s.box(*BODY, top)
    if jacket:
        dark = tone(top, -0.35)
        for sd in ("left", "right", "back"):
            s.on(BODY, sd, 0, 0, 7 if sd == "back" else 3, 11, dark, 0.0, "cloth")
        s.on(BODY, "front", 0, 0, 1, 11, dark, 0.0, "cloth")
        s.on(BODY, "front", 6, 0, 7, 11, dark, 0.0, "cloth")
        s.box(*ARM, dark)
    else:
        s.box(*ARM, top)
        s.band(ARM, 0, 3, top, 0.05)
    # a collar or a neckline, and the trim at the hem
    s.on(BODY, "front", 3, 0, 4, 1 if long_hair else 0, skin if long_hair else trim, 0.0, "skin" if long_hair else "cloth")
    s.band(BODY, 10, 11, trim if not jacket else tone(legs, -0.2), 0.0)
    if long_hair or i == 1:
        s.band(ARM, 4, 11, skin, 0.0, "skin")                                                                 # short sleeves
    else:
        s.band(ARM, 10, 11, skin, 0.0, "skin")
    s.on(ARM, "bottom", 0, 0, 3, 3, skin, -0.05)
    s.box(*LEG, legs)
    s.band(LEG, 10, 11, shoes, 0.0)
    s.on(LEG, "bottom", 0, 0, 3, 3, tone(shoes, -0.3), 0.0)
    return s.image()
