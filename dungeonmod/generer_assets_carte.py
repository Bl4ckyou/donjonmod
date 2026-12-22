#!/usr/bin/env python3
"""Génère les assets pixel-art de la Carte du donjon (DA parchemin/bois du mod).

Aucune génération d'image : tout est dessiné pixel par pixel avec Pillow.
Usage : python3 generer_assets_carte.py
"""
import os
from PIL import Image, ImageDraw

ROOT = os.path.join("src", "main", "resources", "assets", "dungeonmod", "textures")
MAP_DIR = os.path.join(ROOT, "gui", "map")
ITEM_DIR = os.path.join(ROOT, "item")
os.makedirs(MAP_DIR, exist_ok=True)
os.makedirs(ITEM_DIR, exist_ok=True)

# Palette reprise des textures GUI existantes (close.png / shop/*.png)
OUTLINE = (45, 36, 19, 255)
WOOD_DARK = (87, 40, 18, 255)
WOOD_MID = (123, 99, 69, 255)
WOOD_LIGHT = (150, 124, 91, 255)
PARCH = (240, 211, 167, 255)
PARCH_LIGHT = (250, 231, 196, 255)
PARCH_DARK = (216, 184, 138, 255)
RED_DARK = (142, 57, 38, 255)
RED = (179, 53, 39, 255)
GOLD = (222, 173, 72, 255)
BLUE = (47, 127, 168, 255)
BLUE_DARK = (35, 94, 128, 255)
GREEN = (78, 128, 78, 255)
GREEN_DARK = (49, 86, 54, 255)
PURPLE = (126, 87, 194, 255)
GREY = (110, 106, 98, 255)
GREY_DARK = (68, 66, 62, 255)
ORANGE = (255, 140, 0, 255)
CREAM = (245, 235, 210, 255)


def save(img, path):
    img.save(path)
    print("  " + path.replace("\\", "/"))


def noise_pixels(draw, box, colors, seed=0):
    """Ajoute un léger grain parchemin déterministe (pas aléatoire global)."""
    x0, y0, x1, y1 = box
    for y in range(y0, y1):
        for x in range(x0, x1):
            h = (x * 73856093) ^ (y * 19349663) ^ seed
            if (h & 31) == 0:
                draw.point((x, y), fill=colors[0])
            elif (h & 47) == 1:
                draw.point((x, y), fill=colors[1])


def make_background():
    w, h = 360, 220
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    # grande feuille de parchemin aux bords brûlés / usés
    d.rectangle((1, 1, w - 2, h - 2), fill=OUTLINE)
    d.rectangle((3, 3, w - 4, h - 4), fill=WOOD_DARK)
    d.rectangle((5, 5, w - 6, h - 6), fill=PARCH_DARK)
    d.rectangle((7, 7, w - 8, h - 8), fill=PARCH)
    noise_pixels(d, (8, 8, w - 8, h - 8), [PARCH_LIGHT, PARCH_DARK], seed=11)
    # coins de parchemin écornés (pixels enlevés)
    for cx, cy in [(2, 2), (w - 3, 2), (2, h - 3), (w - 3, h - 3)]:
        d.rectangle((cx - 1, cy - 1, cx + 1, cy + 1), fill=OUTLINE)
    # petits éclats d'usure sur les bords
    for i in range(18):
        x = 8 + (i * 53) % (w - 16)
        d.point((x, 6), fill=OUTLINE)
        d.point((w - 1 - x, h - 7), fill=OUTLINE)
    # ruban de titre en cuir, bords en fanion
    rx0, rx1 = 112, 248
    d.rectangle((rx0, 6, rx1, 21), fill=OUTLINE)
    d.rectangle((rx0 + 1, 7, rx1 - 1, 20), fill=WOOD_DARK)
    d.line((rx0 + 2, 8, rx1 - 2, 8), fill=WOOD_LIGHT)
    d.line((rx0 + 2, 19, rx1 - 2, 19), fill=OUTLINE)
    for dx in range(1, 7):
        d.point((rx0 - 5 + dx, 6 + dx), fill=WOOD_DARK)
        d.point((rx1 + 5 - dx, 6 + dx), fill=WOOD_DARK)
        d.point((rx0 - 5 + dx, 21 - dx), fill=WOOD_DARK)
        d.point((rx1 + 5 - dx, 21 - dx), fill=WOOD_DARK)
    # zone carte (mêmes coordonnées que DungeonMapScreen)
    mx0, my0, mx1, my1 = 13, 28, 239, 205
    d.rectangle((mx0 - 2, my0 - 2, mx1 + 2, my1 + 2), fill=OUTLINE)
    d.rectangle((mx0 - 1, my0 - 1, mx1 + 1, my1 + 1), fill=WOOD_MID)
    d.rectangle((mx0, my0, mx1, my1), fill=PARCH_LIGHT)
    noise_pixels(d, (mx0 + 1, my0 + 1, mx1, my1), [PARCH, PARCH_DARK], seed=11)
    for cx, cy in [(mx0 + 2, my0 + 2), (mx1 - 2, my0 + 2), (mx0 + 2, my1 - 2), (mx1 - 2, my1 - 2)]:
        d.point((cx, cy), fill=RED_DARK)
    # panneau latéral en parchemin plus foncé
    px0, py0, px1, py1 = 247, 28, 347, 205
    d.rectangle((px0 - 2, py0 - 2, px1 + 2, py1 + 2), fill=OUTLINE)
    d.rectangle((px0 - 1, py0 - 1, px1 + 1, py1 + 1), fill=WOOD_MID)
    d.rectangle((px0, py0, px1, py1), fill=PARCH_DARK)
    noise_pixels(d, (px0 + 1, py0 + 1, px1, py1), [PARCH, PARCH_LIGHT], seed=29)
    d.line((px0 + 4, py0 + 44, px1 - 4, py0 + 44), fill=WOOD_MID)
    d.line((px0 + 4, py0 + 46, px1 - 4, py0 + 46), fill=PARCH_LIGHT)
    # petite rose des vents discrète dans le coin du panneau
    cx, cy = px1 - 14, py1 - 15
    d.line((cx - 5, cy, cx + 5, cy), fill=RED_DARK)
    d.line((cx, cy - 5, cx, cy + 5), fill=RED_DARK)
    d.point((cx, cy), fill=GOLD)
    save(img, os.path.join(MAP_DIR, "background.png"))

def make_item():
    # 16x16 : parchemin roulé avec bord brûlé, sentier et puits bleu
    grid = [
        "................",
        "..oooooooooooo..",
        ".otttttttttttto.",
        "otttkktttttkttto",
        "otttttttttttttto",
        "otktttttkkttttto",
        "ottttttkttttttto",
        "otttttkttkktttto",
        "ottttkttkttkttto",
        "otttkttktttkttto",
        "otttttttttttbbto",
        "otkttttttttbBkto",
        "otttttttttttbbto",
        ".otttttttttttto.",
        "..oooooooooooo..",
        "................",
    ]
    colors = {
        '.': (0, 0, 0, 0),
        'o': OUTLINE,
        't': PARCH,
        'k': PARCH_DARK,
        'b': BLUE_DARK,
        'B': BLUE,
    }
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(grid):
        for x, ch in enumerate(row):
            img.putpixel((x, y), colors.get(ch, (0, 0, 0, 0)))
    # petit reflet clair
    for x, y in [(4, 3), (5, 3), (4, 4)]:
        img.putpixel((x, y), PARCH_LIGHT)
    save(img, os.path.join(ITEM_DIR, "carte_du_donjon.png"))


def make_fog():
    # motif nuageux raccordable (16x16), tons parchemin grisé
    cols = [(183, 164, 135, 255), (158, 141, 114, 255), (138, 122, 97, 255), (202, 187, 159, 255)]
    img = Image.new("RGBA", (16, 16), cols[0])
    d = ImageDraw.Draw(img)
    blobs = [
        (3, 3, 7, 6, cols[3]), (10, 5, 14, 9, cols[2]), (1, 9, 6, 12, cols[2]),
        (7, 11, 12, 14, cols[3]), (12, 1, 15, 4, cols[3]), (5, 6, 9, 8, cols[1]),
        (9, 9, 14, 11, cols[1]), (0, 2, 4, 4, cols[2]), (12, 12, 16, 15, cols[2]),
        (3, 13, 7, 15, cols[1]),
    ]
    for x0, y0, x1, y1, c in blobs:
        d.rectangle((x0, y0, x1, y1), fill=c)
    # rend raccordable en bouclant les bords
    for x in range(16):
        for y in range(16):
            if img.getpixel((x, y)) == cols[0]:
                if (x + y * 3) % 7 == 0:
                    img.putpixel((x, y), cols[1])
    save(img, os.path.join(MAP_DIR, "fog.png"))


def make_button(name, base, border, highlight, selected=False, w=100, h=16):
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.rectangle((0, 0, w - 1, h - 1), fill=OUTLINE)
    d.rectangle((1, 1, w - 2, h - 2), fill=border)
    d.rectangle((2, 2, w - 3, h - 3), fill=base)
    d.line((2, 2, w - 3, 2), fill=highlight)
    d.line((2, h - 3, w - 3, h - 3), fill=WOOD_DARK)
    d.point((2, 2), fill=PARCH_LIGHT)
    d.point((w - 3, 2), fill=PARCH_LIGHT)
    if selected:
        d.line((3, h - 4, w - 4, h - 4), fill=GOLD)
    save(img, os.path.join(MAP_DIR, name))


def make_player():
    grid = [
        "..oooo..",
        ".orrrro.",
        "orccrro",
        "orccrro",
        ".orrrro.",
        "..orro..",
        "..orro..",
        "...oo...",
    ]
    colors = {'.': (0, 0, 0, 0), 'o': OUTLINE, 'r': RED_DARK, 'c': CREAM}
    img = Image.new("RGBA", (8, 8), (0, 0, 0, 0))
    for y, row in enumerate(grid):
        for x, ch in enumerate(row):
            img.putpixel((x, y), colors[ch])
    save(img, os.path.join(MAP_DIR, "player.png"))


def make_icon(name, grid, extra=None):
    colors = {
        '.': (0, 0, 0, 0),
        'o': OUTLINE,
        'p': PARCH,
        'P': PARCH_LIGHT,
        'r': RED_DARK,
        'R': RED,
        'g': GOLD,
        'b': BLUE_DARK,
        'B': BLUE,
        'n': GREEN_DARK,
        'N': GREEN,
        'u': PURPLE,
        'U': (167, 139, 250, 255),
        'y': GREY,
        'Y': GREY_DARK,
        'a': ORANGE,
        'c': CREAM,
        'k': (78, 52, 46, 255),
    }
    if extra:
        colors.update(extra)
    img = Image.new("RGBA", (8, 8), (0, 0, 0, 0))
    for y, row in enumerate(grid):
        for x, ch in enumerate(row):
            img.putpixel((x, y), colors[ch])
    save(img, os.path.join(MAP_DIR, f"icon_{name}.png"))


def make_icons():
    icons = {
        "depart": [
            "..oooo..",
            ".oNNNNo.",
            "oNNcNNNo",
            "oNNNNNNo",
            ".oNNNNo.",
            "..oNNo..",
            "...oo...",
            "...oo...",
        ],
        "refuge": [
            "...oo...",
            "..orro..",
            ".orrrro.",
            "orrrrrro",
            "okkkkkko",
            "okcckcco",
            "okkkkkko",
            ".oooooo.",
        ],
        "puits": [
            ".oooooo.",
            "obbbbbbo",
            "obBBBBbo",
            "obBccBbo",
            "obBccBbo",
            "obBBBBbo",
            "obbbbbbo",
            ".oooooo.",
        ],
        "temple": [
            "...oo...",
            "..oggo..",
            ".oggggo.",
            "ogooooog",
            "opgggggo",
            "opgggggo",
            "oppppppo",
            "oooooooo",
        ],
        "arbre": [
            "..oNNo..",
            ".oNNNNo.",
            "oNNcNNNo",
            ".oNNNNo.",
            "..onno..",
            "..onno..",
            ".oonnoo.",
            "..oooo..",
        ],
        "gobelin": [
            "o......o",
            "oo.uu.oo",
            ".ouuuuo.",
            "ouUuuUuo",
            "ouuuuuuo",
            ".ouccuo.",
            "..oooo..",
            "........",
        ],
        "prison": [
            "oooooooo",
            "oyYyyYyo",
            "oyYyyYyo",
            "oyYyyYyo",
            "oYyyyYyo",
            "oyYyyYyo",
            "oyYyyYyo",
            "oooooooo",
        ],
        "jardin": [
            "..oooo..",
            ".oRccRo.",
            "oRcNNcRo",
            ".oRccRo.",
            "..oNNo..",
            "...NN...",
            "..oNNo..",
            "..oooo..",
        ],
        "fin": [
            "o.oooo.o",
            "oooooooo",
            "orRRRRro",
            "oRcRRcRo",
            "orRRRRro",
            "ooRRRRoo",
            "o.oooo.o",
            "........",
        ],
        "loot": [
            "........",
            ".oooooo.",
            "oggggggo",
            "ogkkgkgo",
            "ogkggkgo",
            "oggggggo",
            ".oooooo.",
            "........",
        ],
        "monstre": [
            "o......o",
            "oo....oo",
            ".orrrro.",
            "orRccRro",
            "orrrrrro",
            ".orrrro.",
            "..o..o..",
            "........",
        ],
        "porte": [
            ".oooooo.",
            "okkkkkko",
            "okkyykko",
            "okkyykko",
            "okkyykko",
            "okkyykko",
            "okkkkkko",
            "oooooooo",
        ],
        "centrale": [
            "...oo...",
            "..oNNo..",
            ".oNNNNo.",
            "oNNccNNo",
            "oNNNNNNo",
            ".oNNNNo.",
            "..oNNo..",
            "..oooo..",
        ],
        "marchand": [
            "...oo...",
            "..oggo..",
            ".oggggo.",
            "ooggggoo",
            "oyggggyo",
            "oygkkgyo",
            ".oyyyyo.",
            "..oooo..",
        ],
        "crypte": [
            "..oooo..",
            ".okkkko.",
            "okyyyyko",
            "okyccyko",
            "okyyyyko",
            "okykkyko",
            "okkkkkko",
            "oooooooo",
        ],
        "orc": [
            ".o....o.",
            "oNn..nNo",
            ".oNNNNo.",
            "oNcNNcNo",
            "oNNNNNNo",
            ".onnnno.",
            "..o..o..",
            "........",
        ],
    }
    for name, grid in icons.items():
        make_icon(name, grid)


def main():
    print("Génération des assets pixel-art de la carte :")
    make_background()
    make_item()
    make_fog()
    make_button("tab.png", WOOD_DARK, OUTLINE, WOOD_MID, w=44, h=16)
    make_button("tab_selected.png", RED_DARK, OUTLINE, RED, selected=True, w=44, h=16)
    make_button("well_button.png", WOOD_DARK, OUTLINE, WOOD_MID, w=92, h=16)
    make_button("well_button_hover.png", RED_DARK, OUTLINE, RED, selected=True, w=92, h=16)
    make_player()
    make_icons()


if __name__ == "__main__":
    main()
