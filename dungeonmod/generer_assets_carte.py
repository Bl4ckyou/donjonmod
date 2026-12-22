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
    # brume grise douce 64x64, motif large et peu contrasté (répétition discrète)
    size = 64
    img = Image.new("RGBA", (size, size))
    px = img.load()
    for y in range(size):
        for x in range(size):
            # bruit périodique doux (raccordable) autour d'un gris moyen
            n = (math.sin(x * 2 * math.pi / size * 2 + math.sin(y * 2 * math.pi / size))
                 + math.sin(y * 2 * math.pi / size * 3 + 1.3)
                 + 0.6 * math.sin((x + y) * 2 * math.pi / size * 2)) / 2.6
            cloud = (math.sin(x * 2 * math.pi / size + y * 2 * math.pi / size * 2) * 0.5 + 0.5) ** 2
            base = 110 + n * 4.5 + (cloud - 0.5) * 5.0
            # léger dithering pour éviter les bandes
            d = 1 if ((x * 7 + y * 13) % 11 == 0) else (-1 if ((x * 5 + y * 3) % 13 == 0) else 0)
            g = max(0, min(255, int(round(base + d))))
            px[x, y] = (g, g - 1, g - 5, 255)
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
    im = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    # épingle / flèche de joueur (rouge, contour brun, coeur crème)
    d.polygon([(8, 1), (14, 7), (10, 7), (10, 14), (6, 14), (6, 7), (2, 7)], fill=RED, outline=INK)
    d.rectangle((7, 4, 9, 7), fill=CREAM)
    d.point((8, 2), fill=CREAM)
    save(im, os.path.join(MAP_DIR, "player.png"))

def make_badge():
    # badge 22x22 : carre parchemin a coins chanfreines, bord brun (icone 16x16 au centre)
    w = h = 22
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    d.polygon([(3, 0), (18, 0), (21, 3), (21, 18), (18, 21), (3, 21), (0, 18), (0, 3)], fill=OUTLINE)
    d.polygon([(4, 2), (17, 2), (19, 4), (19, 17), (17, 19), (4, 19), (2, 17), (2, 4)], fill=PARCH_LIGHT)
    d.line((4, 2, 17, 2), fill=(248, 226, 184, 255))
    d.line((4, 19, 17, 19), fill=PARCH_DARK)
    save(img, os.path.join(MAP_DIR, "badge.png"))


def _icon():
    return Image.new("RGBA", (16, 16), (0, 0, 0, 0))


def _finish(img, name):
    save(img, os.path.join(MAP_DIR, f"icon_{name}.png"))


def make_icons():
    # Icônes 16x16 dessinées à la main (formes pleines, contour brun, peu de couleurs)
    # --- départ : bannière verte sur mât ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.line((5, 2, 5, 14), fill=INK, width=1)
    d.line((4, 14, 8, 14), fill=INK, width=1)
    d.polygon([(6, 2), (13, 4), (6, 7)], fill=GREEN, outline=INK)
    _finish(im, "depart")

    # --- taverne : chope de bière ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.rounded_rectangle((3, 5, 10, 13), radius=1, fill=BROWN, outline=INK)
    d.rectangle((4, 3, 9, 5), fill=CREAM, outline=INK)
    d.rounded_rectangle((10, 7, 13, 11), radius=1, outline=INK, width=1)
    d.line((4, 8, 9, 8), fill=BROWN_D)
    d.line((4, 11, 9, 11), fill=BROWN_D)
    _finish(im, "taverne")

    # --- campement : tente ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.polygon([(8, 2), (15, 13), (1, 13)], fill=BROWN, outline=INK)
    d.polygon([(8, 5), (11, 13), (5, 13)], fill=INK)
    d.line((1, 14, 15, 14), fill=INK)
    _finish(im, "camp")

    # --- camp central : feu de camp ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.line((2, 13, 14, 13), fill=INK, width=2)
    d.line((4, 10, 12, 14), fill=BROWN_D, width=2)
    d.polygon([(4, 10), (8, 2), (10, 7), (12, 5), (12, 10)], fill=ORANGE, outline=INK)
    d.polygon([(6, 10), (8, 5), (10, 10)], fill=GOLD)
    _finish(im, "camp_central")

    # --- intendant : clé ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.ellipse((2, 2, 8, 8), outline=INK, width=1, fill=GOLD)
    d.ellipse((4, 4, 6, 6), fill=INK)
    d.line((7, 7, 13, 13), fill=INK, width=2)
    d.line((10, 13, 12, 11), fill=INK, width=2)
    d.line((12, 10, 14, 12), fill=INK, width=1)
    _finish(im, "intendant")

    # --- boutique / marchand : bourse ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.polygon([(4, 5), (12, 5), (14, 13), (2, 13)], fill=BROWN, outline=INK)
    d.rectangle((5, 3, 11, 5), fill=BROWN_D, outline=INK)
    d.ellipse((6, 7, 10, 11), fill=GOLD, outline=INK)
    _finish(im, "shop")
    _finish(im.copy(), "marchand")

    # --- bibliothèque : livre ouvert ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.polygon([(2, 4), (8, 6), (8, 13), (2, 11)], fill=CREAM, outline=INK)
    d.polygon([(14, 4), (8, 6), (8, 13), (14, 11)], fill=CREAM, outline=INK)
    d.line((4, 7, 7, 8), fill=BROWN_D)
    d.line((4, 9, 7, 10), fill=BROWN_D)
    d.line((9, 8, 12, 7), fill=BROWN_D)
    d.line((9, 10, 12, 9), fill=BROWN_D)
    _finish(im, "bibli")

    # --- centrale : tour ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.rectangle((4, 4, 12, 14), fill=GREY, outline=INK)
    d.rectangle((3, 2, 13, 4), fill=BROWN, outline=INK)
    d.rectangle((6, 8, 10, 14), fill=CREAM, outline=INK)
    d.rectangle((7, 10, 9, 14), fill=INK)
    d.line((1, 14, 15, 14), fill=INK)
    _finish(im, "centrale")

    # --- temple ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.polygon([(8, 2), (15, 7), (1, 7)], fill=GOLD, outline=INK)
    d.rectangle((2, 7, 14, 13), fill=CREAM, outline=INK)
    for x in (4, 7, 10):
        d.rectangle((x, 8, x + 1, 13), fill=BROWN, outline=INK)
    d.line((1, 14, 15, 14), fill=INK)
    _finish(im, "temple")

    # --- chapelle : petite église avec croix ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.rectangle((4, 6, 12, 14), fill=CREAM, outline=INK)
    d.polygon([(8, 2), (13, 6), (3, 6)], fill=BROWN, outline=INK)
    d.line((8, 0, 8, 4), fill=INK)
    d.line((6, 2, 10, 2), fill=INK)
    d.rectangle((7, 10, 9, 14), fill=INK)
    _finish(im, "chapelle")

    # --- crypte : tombe ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.rounded_rectangle((3, 4, 13, 14), radius=4, fill=GREY, outline=INK)
    d.line((8, 6, 8, 11), fill=INK)
    d.line((6, 8, 10, 8), fill=INK)
    _finish(im, "crypte")

    # --- arbre ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.rectangle((7, 9, 9, 14), fill=BROWN_D, outline=INK)
    d.ellipse((3, 1, 13, 10), fill=GREEN, outline=INK)
    d.ellipse((5, 3, 9, 6), fill=(102, 154, 94, 255))
    _finish(im, "arbre")

    # --- jardin : fleur ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.line((8, 8, 8, 14), fill=GREEN_D, width=1)
    d.line((8, 11, 11, 9), fill=GREEN_D)
    d.ellipse((5, 1, 11, 7), fill=RED, outline=INK)
    d.ellipse((7, 3, 9, 5), fill=GOLD, outline=INK)
    _finish(im, "jardin")

    # --- prison : barreaux ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.rectangle((2, 2, 14, 14), fill=GREY_D, outline=INK)
    for x in (4, 7, 10, 13):
        d.line((x, 3, x, 13), fill=GREY, width=1)
    d.line((3, 8, 13, 8), fill=INK)
    _finish(im, "prison")

    # --- puits ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.polygon([(2, 4), (8, 1), (14, 4)], fill=BROWN, outline=INK)
    d.line((3, 4, 3, 9), fill=BROWN_D, width=1)
    d.line((13, 4, 13, 9), fill=BROWN_D, width=1)
    d.line((8, 4, 8, 7), fill=INK)
    d.rectangle((3, 9, 13, 14), fill=GREY, outline=INK)
    d.rectangle((5, 10, 11, 14), fill=BLUE_D, outline=INK)
    d.line((7, 11, 7, 12), fill=CREAM)
    _finish(im, "puits")

    # --- Fin : crâne ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.ellipse((3, 1, 13, 11), fill=CREAM, outline=INK)
    d.rectangle((5, 9, 11, 14), fill=CREAM, outline=INK)
    d.rectangle((5, 6, 7, 8), fill=INK)
    d.rectangle((9, 6, 11, 8), fill=INK)
    d.line((8, 9, 8, 11), fill=INK)
    d.line((6, 12, 6, 13), fill=INK)
    d.line((10, 12, 10, 13), fill=INK)
    _finish(im, "fin")

    # --- loot : coffre ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.rectangle((2, 6, 14, 13), fill=BROWN, outline=INK)
    d.pieslice((2, 2, 14, 10), 180, 360, fill=BROWN_D, outline=INK)
    d.rectangle((6, 7, 10, 10), fill=GOLD, outline=INK)
    _finish(im, "loot")
    _finish(im.copy(), "tresor")

    # --- monstre : tête cornue ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.polygon([(2, 2), (5, 5), (11, 5), (14, 2), (13, 9), (11, 13), (5, 13), (3, 9)], fill=ICON_RED, outline=INK)
    d.rectangle((5, 8, 7, 9), fill=CREAM)
    d.rectangle((9, 8, 11, 9), fill=CREAM)
    _finish(im, "monstre")

    # --- cyclope : œil ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.polygon([(1, 8), (4, 4), (12, 4), (15, 8), (12, 12), (4, 12)], fill=CREAM, outline=INK)
    d.ellipse((5, 5, 11, 11), fill=BLUE, outline=INK)
    d.ellipse((7, 7, 9, 9), fill=INK)
    d.point((6, 6), fill=CREAM)
    _finish(im, "cyclope")

    # --- orc : visage vert à défenses ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.ellipse((3, 2, 13, 13), fill=GREEN, outline=INK)
    d.rectangle((5, 6, 7, 8), fill=INK)
    d.rectangle((9, 6, 11, 8), fill=INK)
    d.line((6, 10, 7, 12), fill=CREAM, width=1)
    d.line((10, 10, 9, 12), fill=CREAM, width=1)
    d.line((8, 9, 8, 11), fill=INK)
    _finish(im, "orc")

    # --- maison gobeline ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.polygon([(2, 7), (8, 2), (14, 7)], fill=RED, outline=INK)
    d.rectangle((3, 7, 13, 14), fill=CREAM, outline=INK)
    d.rectangle((7, 10, 9, 14), fill=BROWN_D, outline=INK)
    _finish(im, "maison")

    # --- porte gobeline ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.rectangle((2, 3, 14, 14), fill=PURPLE, outline=INK)
    d.rounded_rectangle((5, 5, 11, 15), radius=3, fill=INK)
    d.rectangle((4, 5, 6, 13), fill=CREAM)
    _finish(im, "portegob")

    # --- armurerie : épée ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.polygon([(8, 1), (10, 4), (9, 10), (7, 10), (6, 4)], fill=GREY, outline=INK)
    d.line((4, 10, 12, 10), fill=GOLD, width=2)
    d.line((8, 10, 8, 14), fill=BROWN_D, width=2)
    _finish(im, "armurerie")

    # --- trône : couronne ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.polygon([(2, 12), (2, 4), (5, 7), (8, 2), (11, 7), (14, 4), (14, 12)], fill=GOLD, outline=INK)
    d.rectangle((3, 12, 13, 14), fill=BROWN_D, outline=INK)
    d.point((8, 8), fill=RED)
    d.point((5, 10), fill=RED)
    d.point((11, 10), fill=RED)
    _finish(im, "trone")

    # --- garde-manger : pomme ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.line((8, 2, 8, 5), fill=BROWN_D)
    d.ellipse((3, 4, 13, 14), fill=ICON_RED, outline=INK)
    d.polygon([(9, 4), (13, 2), (12, 6)], fill=GREEN, outline=INK)
    d.point((6, 7), fill=CREAM)
    _finish(im, "garde_manger")

    # --- marché noir : silhouette encapuchonnée + pièce ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.polygon([(8, 1), (13, 6), (13, 12), (3, 12), (3, 6)], fill=PURPLE, outline=INK)
    d.ellipse((5, 5, 11, 11), fill=INK)
    d.point((6, 8), fill=GOLD)
    d.point((10, 8), fill=GOLD)
    d.ellipse((6, 12, 10, 15), fill=GOLD, outline=INK)
    _finish(im, "marche_noir")

    # --- fontaine ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.rectangle((5, 2, 11, 6), fill=GREY, outline=INK)
    d.line((8, 6, 8, 9), fill=BLUE_D, width=2)
    d.rectangle((2, 9, 14, 14), fill=GREY, outline=INK)
    d.rectangle((4, 9, 12, 11), fill=BLUE, outline=INK)
    _finish(im, "fontaine")

    # --- statue ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.ellipse((5, 1, 11, 7), fill=CREAM, outline=INK)
    d.rectangle((6, 6, 10, 8), fill=GREY, outline=INK)
    d.polygon([(4, 8), (12, 8), (13, 14), (3, 14)], fill=GREY, outline=INK)
    _finish(im, "statue")

    # --- prison centrale : porte de cellule verrouillée ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.rectangle((2, 2, 14, 14), fill=GREY_D, outline=INK)
    d.rectangle((5, 5, 11, 14), fill=INK)
    for x in (6, 8, 10):
        d.line((x, 6, x, 13), fill=GREY)
    d.ellipse((7, 8, 9, 10), fill=GOLD, outline=INK)
    _finish(im, "prison_c")

    # --- trésor : coffre débordant de gemmes ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.rectangle((2, 7, 14, 14), fill=BROWN, outline=INK)
    d.rectangle((3, 6, 13, 9), fill=GOLD, outline=INK)
    d.polygon([(5, 6), (7, 2), (9, 6)], fill=GREEN, outline=INK)
    d.polygon([(9, 6), (11, 3), (12, 6)], fill=BLUE, outline=INK)
    d.rectangle((7, 10, 9, 12), fill=GOLD, outline=INK)
    _finish(im, "tresor")

    # --- miniboss / M5 ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.polygon([(2, 4), (5, 7), (8, 2), (11, 7), (14, 4), (12, 12), (4, 12)], fill=PURPLE, outline=INK)
    d.rectangle((5, 8, 7, 9), fill=ICON_RED)
    d.rectangle((9, 8, 11, 9), fill=ICON_RED)
    d.rectangle((6, 11, 10, 13), fill=ICON_RED, outline=INK)
    _finish(im, "miniboss")

    # --- monstre donjon (variante sombre) ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.polygon([(2, 3), (5, 5), (11, 5), (14, 3), (13, 10), (11, 14), (5, 14), (3, 10)], fill=PURPLE, outline=INK)
    d.rectangle((5, 8, 7, 9), fill=ICON_RED)
    d.rectangle((9, 8, 11, 9), fill=ICON_RED)
    _finish(im, "monstre_dj")

    # --- loot donjon (coffre doré sombre) ---
    im = _icon(); d = ImageDraw.Draw(im)
    d.rectangle((2, 6, 14, 13), fill=BROWN_D, outline=INK)
    d.pieslice((2, 2, 14, 10), 180, 360, fill=BROWN, outline=INK)
    d.rectangle((6, 7, 10, 10), fill=GOLD, outline=INK)
    d.point((8, 8), fill=PURPLE)
    _finish(im, "loot_dj")


def main():
    print("Génération des assets pixel-art de la carte :")
    make_background()
    make_item()
    make_fog()
    make_badge()
    make_ribbon("tab.png", 44, 16, RIBBON, RIBBON_LO, RIBBON_HI)
    make_ribbon("tab_selected.png", 44, 16, RED, RIBBON_LO, RED_HI, selected=True)
    make_ribbon("well_button.png", 92, 16, RIBBON, RIBBON_LO, RIBBON_HI)
    make_ribbon("well_button_hover.png", 92, 16, RED, RIBBON_LO, RED_HI, selected=True)
    make_player()
    make_icons()


if __name__ == "__main__":
    main()
