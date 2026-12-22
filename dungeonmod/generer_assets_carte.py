#!/usr/bin/env python3
"""Assets pixel-art de la Carte du donjon, dans la DA parchemin/bandeau du mod.

Référence DA : textures/gui/dialogue/box.png (panneau parchemin clair aux coins
coupés + bandeau brun foncé avec petits ornements dorés) et close/next/speed.png
(boutons en ruban brun). Tout est dessiné en Python/Pillow, sans génération d'image.
"""
import math
import os
from PIL import Image, ImageDraw

ROOT = os.path.join("src", "main", "resources", "assets", "dungeonmod", "textures")
MAP_DIR = os.path.join(ROOT, "gui", "map")
ITEM_DIR = os.path.join(ROOT, "item")
os.makedirs(MAP_DIR, exist_ok=True)
os.makedirs(ITEM_DIR, exist_ok=True)

# Palette de la boîte de dialogue / boutons existants
OUTLINE = (45, 36, 19, 255)
RIBBON = (54, 42, 26, 255)
RIBBON_HI = (123, 99, 69, 255)
RIBBON_LO = (31, 24, 14, 255)
PARCH = (236, 202, 154, 255)
PARCH_LIGHT = (240, 211, 167, 255)
PARCH_DARK = (224, 188, 140, 255)
GOLD = (198, 164, 98, 255)
GOLD_DARK = (155, 122, 66, 255)
RED = (142, 57, 38, 255)
RED_HI = (179, 53, 39, 255)
CREAM = (245, 235, 210, 255)

# Palette des icônes (peu de couleurs, formes lisibles)
INK = OUTLINE
BLUE = (47, 127, 168, 255)
BLUE_D = (35, 94, 128, 255)
GREEN = (78, 124, 74, 255)
GREEN_D = (49, 86, 54, 255)
PURPLE = (126, 87, 194, 255)
PURPLE_L = (167, 139, 250, 255)
GREY = (126, 120, 110, 255)
GREY_D = (78, 74, 68, 255)
ICON_RED = (160, 52, 42, 255)
ICON_RED_D = (108, 32, 28, 255)
BROWN = (145, 102, 62, 255)
BROWN_D = (92, 64, 38, 255)
ORANGE = (204, 132, 58, 255)


def save(img, path):
    img.save(path)
    print("  " + os.path.relpath(path, ROOT))


def parchment_panel(w, h, cut=7, margin=1):
    """Feuille de parchemin douce avec coins coupés, proche de box.png."""
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    px = img.load()
    for y in range(margin, h - margin):
        for x in range(margin, w - margin):
            # coins coupés en diagonale
            if (x - margin) + (y - margin) < cut:
                continue
            if (w - 1 - margin - x) + (y - margin) < cut:
                continue
            if (x - margin) + (h - 1 - margin - y) < cut:
                continue
            if (w - 1 - margin - x) + (h - 1 - margin - y) < cut:
                continue
            # bordure 1 px brun foncé + liseré clair
            border = (x == margin or y == margin or x == w - 1 - margin or y == h - 1 - margin
                      or (x - margin) + (y - margin) <= cut
                      or (w - 1 - margin - x) + (y - margin) <= cut
                      or (x - margin) + (h - 1 - margin - y) <= cut
                      or (w - 1 - margin - x) + (h - 1 - margin - y) <= cut)
            if border:
                px[x, y] = (59, 44, 24, 255)
                continue
            # texture parchemin très douce : taches basses fréquences + léger grain
            v = (math.sin(x * 0.031 + y * 0.017) + math.sin(x * 0.011 - y * 0.027 + 1.7)) * 3.4
            grain = ((x * 73 + y * 151 + (x // 3) * 19) % 11) - 5
            d = int(round(v + grain * 0.45))
            base = PARCH[:3]
            color = tuple(max(0, min(255, c + d)) for c in base)
            px[x, y] = (color[0], color[1], color[2], 255)
    return img


def noise_pixels(draw, box, colors, seed=0):
    x0, y0, x1, y1 = box
    for y in range(y0, y1):
        for x in range(x0, x1):
            h = (x * 73856093) ^ (y * 19349663) ^ seed
            if (h & 63) == 0:
                draw.point((x, y), fill=colors[0])
            elif (h & 79) == 1:
                draw.point((x, y), fill=colors[1])


def make_background():
    w, h = 360, 220
    img = parchment_panel(w, h, cut=8, margin=1)
    d = ImageDraw.Draw(img)

    # Bandeau de titre brun foncé, pointes et petits ornements dorés (style box.png)
    cx = w // 2
    x0, x1 = cx - 72, cx + 72
    y0, y1 = 4, 19
    # fanions latéraux
    d.polygon([(x0, 6), (x0 - 8, 11), (x0, 16)], fill=OUTLINE)
    d.polygon([(x1, 6), (x1 + 8, 11), (x1, 16)], fill=OUTLINE)
    d.polygon([(x0 + 4, 5), (x1 - 4, 5), (x1 - 1, 11), (x1 - 4, 17), (x0 + 4, 17), (x0 + 1, 11)], fill=RIBBON)
    d.line((x0 + 6, 6, x1 - 6, 6), fill=(82, 64, 41, 255))
    d.line((x0 + 6, 16, x1 - 6, 16), fill=RIBBON_LO)
    # petits losanges dorés aux extrémités
    for ax in (x0 - 2, x1 + 2):
        d.rectangle((ax - 2, 9, ax + 2, 13), fill=OUTLINE)
        d.rectangle((ax - 1, 10, ax + 1, 12), fill=GOLD)
        d.point((ax, 11), fill=CREAM)

    # Cadre discret de la zone carte (coordonnées de DungeonMapScreen)
    mx0, my0, mx1, my1 = 13, 28, 239, 205
    d.rectangle((mx0 - 1, my0 - 1, mx1 + 1, my1 + 1), outline=(132, 106, 72, 255))
    d.line((mx0, my0, mx1, my0), fill=(244, 219, 180, 255))
    noise_pixels(d, (mx0 + 1, my0 + 1, mx1, my1), [PARCH_LIGHT, PARCH_DARK], seed=11)

    # Panneau latéral : même parchemin, séparé par un filet style separator.png
    px0, py0, px1, py1 = 247, 28, 347, 205
    d.line((243, py0, 243, py1), fill=(150, 124, 91, 255))
    d.line((244, py0, 244, py1), fill=(196, 162, 112, 255))
    d.rectangle((px0 - 1, py0 - 1, px1 + 1, py1 + 1), outline=(132, 106, 72, 255))
    noise_pixels(d, (px0 + 1, py0 + 1, px1, py1), [PARCH_LIGHT, PARCH_DARK], seed=29)
    d.line((px0 + 6, py0 + 44, px1 - 6, py0 + 44), fill=(150, 124, 91, 255))
    d.line((px0 + 6, py0 + 45, px1 - 6, py0 + 45), fill=(196, 162, 112, 255))
    save(img, os.path.join(MAP_DIR, "background.png"))


def make_item():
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
    colors = {'.': (0, 0, 0, 0), 'o': OUTLINE, 't': PARCH, 'k': PARCH_DARK,
              'b': BLUE_D, 'B': BLUE}
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    for y, row in enumerate(grid):
        for x, ch in enumerate(row):
            img.putpixel((x, y), colors.get(ch, (0, 0, 0, 0)))
    for x, y in [(4, 3), (5, 3), (4, 4)]:
        img.putpixel((x, y), PARCH_LIGHT)
    save(img, os.path.join(ITEM_DIR, "carte_du_donjon.png"))


def make_fog():
    # brume grise discrète (contraste faible, motif raccordable)
    cols = [(112, 110, 105, 255), (101, 99, 95, 255), (122, 120, 114, 255), (131, 129, 123, 255)]
    img = Image.new("RGBA", (16, 16), cols[0])
    d = ImageDraw.Draw(img)
    blobs = [
        (2, 3, 7, 6, cols[3]), (10, 4, 14, 8, cols[2]), (1, 9, 6, 12, cols[2]),
        (7, 11, 12, 14, cols[3]), (12, 1, 15, 4, cols[3]), (5, 6, 9, 8, cols[1]),
        (9, 9, 14, 11, cols[1]), (0, 2, 4, 4, cols[2]), (12, 12, 16, 15, cols[2]),
        (3, 13, 7, 15, cols[1]),
    ]
    for x0, y0, x1, y1, c in blobs:
        d.rectangle((x0, y0, x1, y1), fill=c)
    save(img, os.path.join(MAP_DIR, "fog.png"))


def make_ribbon(name, w, h, fill, edge, highlight, selected=False):
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    tip = 5
    mid = h // 2
    # silhouette en ruban à pointes
    pts = [(tip, 1), (w - tip - 1, 1), (w - 2, mid), (w - tip - 1, h - 2),
           (tip, h - 2), (1, mid)]
    d.polygon(pts, fill=OUTLINE)
    inner = [(tip + 1, 2), (w - tip - 2, 2), (w - 3, mid), (w - tip - 2, h - 3),
             (tip + 1, h - 3), (3, mid)]
    d.polygon(inner, fill=fill)
    d.line((tip + 2, 3, w - tip - 3, 3), fill=highlight)
    d.line((tip + 2, h - 4, w - tip - 3, h - 4), fill=RIBBON_LO)
    if selected:
        d.line((tip + 3, h - 3, w - tip - 4, h - 3), fill=GOLD)
        d.point((w // 2, 2), fill=GOLD)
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
    colors = {'.': (0, 0, 0, 0), 'o': OUTLINE, 'r': RED, 'c': CREAM}
    img = Image.new("RGBA", (8, 8), (0, 0, 0, 0))
    for y, row in enumerate(grid):
        for x, ch in enumerate(row):
            img.putpixel((x, y), colors[ch])
    save(img, os.path.join(MAP_DIR, "player.png"))


def make_icon(name, grid):
    colors = {
        '.': (0, 0, 0, 0), 'o': INK, 'p': PARCH, 'P': PARCH_LIGHT, 'c': CREAM,
        'g': GOLD, 'G': GOLD_DARK, 'r': ICON_RED, 'R': ICON_RED_D,
        'b': BLUE, 'B': BLUE_D, 'n': GREEN, 'N': GREEN_D,
        'u': PURPLE, 'U': PURPLE_L, 'y': GREY, 'Y': GREY_D,
        'a': ORANGE, 'k': BROWN, 'K': BROWN_D,
    }
    if any(len(row) != 10 for row in grid):
        raise ValueError("Icône " + name + " : lignes de 10 pixels attendues")
    img = Image.new("RGBA", (10, 10), (0, 0, 0, 0))
    for y, row in enumerate(grid):
        for x, ch in enumerate(row):
            img.putpixel((x, y), colors[ch])
    save(img, os.path.join(MAP_DIR, f"icon_{name}.png"))


def make_icons():
    icons = {
        "depart": [
            "....oo....",
            "....onno..",
            "....onno..",
            "....ono...",
            "....oo....",
            "....oo....",
            "....oo....",
            "...oooo...",
            "..........",
            "..........",
        ],
        "taverne": [
            "..........",
            "..oooooo..",
            "..oPPPPo..",
            "..oPppPo..",
            "..oPPPPooo",
            "..oPPPPo.o",
            "..oPPPPo.o",
            "..oooooo..",
            "..........",
            "..........",
        ],
        "camp": [
            "....oo....",
            "...oooo...",
            "..okkkko..",
            ".okkkkkko.",
            ".okkookko.",
            "okkkookkko",
            "okkoooooko",
            "oooooooooo",
            "..........",
            "..........",
        ],
        "camp_central": [
            "....o.....",
            "...oao....",
            "..oaao....",
            "..orrao...",
            "...ooo....",
            "..oKKKo...",
            ".oKKoKKo..",
            "oKKo.oKKo.",
            "oooooooooo",
            "..........",
        ],
        "intendant": [
            "...oo.....",
            "..o..o....",
            ".o....o...",
            ".o....o...",
            "..o..o....",
            "...oo.....",
            "....o.....",
            "....o.....",
            "....oo....",
            "....oo....",
        ],
        "shop": [
            "....oo....",
            "...oggo...",
            "..oggggo..",
            ".oggggggo.",
            ".ogKKKKgo.",
            ".oggggggo.",
            ".oggggggo.",
            "..oggggo..",
            "...oooo...",
            "..........",
        ],
        "bibli": [
            "..........",
            ".oooooooo.",
            ".opPPPPpo.",
            ".opPoPoPpo",
            ".opPPPPpo.",
            ".opPoPoPpo",
            ".opPPPPpo.",
            ".oooooooo.",
            "..........",
            "..........",
        ],
        "centrale": [
            "...oooo...",
            "..oGGGGo..",
            "..oGkkGo..",
            "..oGGGGo..",
            "..oGkkGo..",
            "...oooo...",
            ".oGGGGGGo.",
            ".oooooooo.",
            "..........",
            "..........",
        ],
        "temple": [
            "....oo....",
            "...oggo...",
            "..oggggo..",
            ".opoopoop.",
            ".opgpgpgp.",
            ".opgpgpgp.",
            ".opgpgpgp.",
            ".oooooooo.",
            "..........",
            "..........",
        ],
        "chapelle": [
            "....oo....",
            "....gg....",
            "..ooggoo..",
            "....gg....",
            "....gg....",
            "...oooo...",
            "...oppo...",
            "...oooo...",
            "..........",
            "..........",
        ],
        "arbre": [
            "....oo....",
            "...onno...",
            "..onnnno..",
            ".onnnnnno.",
            ".onnnnnno.",
            "..onnnno..",
            "....oo....",
            "....oo....",
            "...oooo...",
            "..........",
        ],
        "jardin": [
            "...ooo....",
            "..orRro...",
            "..orRro...",
            "...ooo....",
            "....o.....",
            "...ono....",
            "..oonoo...",
            "....o.....",
            "...ooo....",
            "..........",
        ],
        "crypte": [
            "...oooo...",
            "..oyyyyo..",
            ".oyyyyyyo.",
            ".oyyKKyyo.",
            ".oyyKKyyo.",
            ".oyyyyyyo.",
            ".oyyyyyyo.",
            ".oooooooo.",
            "..........",
            "..........",
        ],
        "prison": [
            "..........",
            ".oooooooo.",
            ".oyoyoyoy.",
            ".oyoyoyoy.",
            ".oyoyoyoy.",
            ".oyoyoyoy.",
            ".oyoyoyoy.",
            ".oooooooo.",
            "..........",
            "..........",
        ],
        "puits": [
            "..oooooo..",
            ".okkkkkko.",
            "okkkkkkkko",
            "oooooooooo",
            ".oyyYYyyo.",
            ".oyYbbYyo.",
            ".oyYbbYyo.",
            ".oyYbbYyo.",
            ".oyyYYyyo.",
            "..oooooo..",
        ],
        "fin": [
            "..oooooo..",
            ".orrrrrro.",
            ".orooooRo.",
            ".oroRrRoo.",
            ".oroRrRoo.",
            ".orooooRo.",
            ".orrrrrro.",
            "..oooooo..",
            "..........",
            "..........",
        ],
        "loot": [
            "..........",
            ".oooooooo.",
            ".ogggggGo.",
            ".ogKKKKGo.",
            ".ogggggGo.",
            ".ogoGGogo.",
            ".ogggggGo.",
            ".oooooooo.",
            "..........",
            "..........",
        ],
        "tresor": [
            "..........",
            "..oooooo..",
            ".ogggggo..",
            "ogGoGgoggo",
            "oggggggggo",
            "ogGoGgoggo",
            ".oggggggo.",
            "..oooooo..",
            "..........",
            "..........",
        ],
        "monstre": [
            "o........o",
            "oo......oo",
            ".orrrrrro.",
            ".oroRrRoo.",
            ".orrrrrro.",
            "..orRrro..",
            "...oooo...",
            "..........",
            "..........",
            "..........",
        ],
        "cyclope": [
            "..........",
            "..oooooo..",
            ".occcccco.",
            "occcbbccco",
            "occbbbbcco",
            "occbbbbcco",
            "occcbbccco",
            ".occcccco.",
            "..oooooo..",
            "..........",
        ],
        "orc": [
            ".o......o.",
            ".oo....oo.",
            "..onnnno..",
            ".onnccnno.",
            ".onnnnnno.",
            "..onkKno..",
            "...oooo...",
            "..........",
            "..........",
            "..........",
        ],
        "gobelin": [
            "o........o",
            "oo......oo",
            ".ouuuuuo..",
            ".uUuUuUu..",
            ".uuuuuuu..",
            "..uucuu...",
            "..ooooo...",
            "..........",
            "..........",
            "..........",
        ],
        "maison": [
            "...oo.....",
            "..okko....",
            ".okkkko...",
            "okkkkkko..",
            ".opyyypo..",
            ".opkkypo..",
            ".opkkypo..",
            ".oppyypo..",
            ".oooooooo.",
            "..........",
        ],
        "portegob": [
            "..oooooo..",
            ".ouuuuuuo.",
            ".ouooooou.",
            ".ouo..ouo.",
            ".ouo..ouo.",
            ".ouo..ouo.",
            ".ouo..ouo.",
            ".ooooooou.",
            "..........",
            "..........",
        ],
        "marchand": [
            "....oo....",
            "...oggo...",
            "..oggggo..",
            ".oggggggo.",
            ".ogKKKKgo.",
            ".oggggggo.",
            ".oggggggo.",
            "..oggggo..",
            "...oooo...",
            "..........",
        ],
        "armurerie": [
            "....oo....",
            "...oyyo...",
            "...oyyo...",
            "...oyyo...",
            "...oyyo...",
            "...oyyo...",
            "..ooyyoo..",
            "...oooo...",
            "..o....o..",
            "..........",
        ],
        "trone": [
            "..........",
            "o...oo...o",
            "oo.oooo.oo",
            "ooggggggoo",
            "oggggggggo",
            "oggggggggo",
            "oggggggggo",
            "oooooooooo",
            "..........",
            "..........",
        ],
    }
    for name, grid in icons.items():
        make_icon(name, grid)


def main():
    print("Génération des assets pixel-art de la carte :")
    make_background()
    make_item()
    make_fog()
    make_ribbon("tab.png", 44, 16, RIBBON, RIBBON_LO, RIBBON_HI)
    make_ribbon("tab_selected.png", 44, 16, RED, RIBBON_LO, RED_HI, selected=True)
    make_ribbon("well_button.png", 92, 16, RIBBON, RIBBON_LO, RIBBON_HI)
    make_ribbon("well_button_hover.png", 92, 16, RED, RIBBON_LO, RED_HI, selected=True)
    make_player()
    make_icons()


if __name__ == "__main__":
    main()
