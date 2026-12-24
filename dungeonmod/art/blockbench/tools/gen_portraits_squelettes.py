#!/usr/bin/env python3
"""Génère les trois portraits HUD (lieutenant, mini, archer) de la cinématique du Campement."""
from pathlib import Path
from PIL import Image

OUT = Path(__file__).resolve().parents[3] / "src/main/resources/assets/dungeonmod/textures/gui"
SCALE = 6
BG = (22, 20, 26, 255)
BONE = (224, 214, 188, 255)
BONE_D = (158, 148, 124, 255)
DARK = (36, 30, 34, 255)
IRON = (150, 160, 170, 255)
IRON_D = (74, 82, 94, 255)
GOLD = (246, 206, 94, 255)
WOOD = (132, 88, 48, 255)
WOOD_D = (86, 56, 32, 255)
RED = (150, 40, 46, 255)
GREEN = (54, 84, 54, 255)
GREEN_D = (32, 52, 36, 255)


def skull(px, ox, oy, s=16, helmet=None):
    # crâne simplifié 10x10 centré
    for y in range(2, 10):
        for x in range(3, 13):
            c = BONE
            if x in (3, 12) or y == 2:
                c = BONE_D if y == 2 else BONE
            if 4 <= x <= 5 and 4 <= y <= 6:
                c = DARK
            if 10 <= x <= 11 and 4 <= y <= 6:
                c = DARK
            if 7 <= x <= 8 and 6 <= y <= 8:
                c = DARK
            if y >= 9 and x in (5, 7, 9, 11):
                c = DARK
            px[ox + x, oy + y] = c
    if helmet == "iron":
        for x in range(2, 14):
            px[ox + x, oy + 1] = IRON
            px[ox + x, oy + 2] = IRON_D
        for x in range(6, 10):
            px[ox + x, oy + 3] = IRON
        px[ox + 7, oy + 4] = IRON
        px[ox + 8, oy + 4] = IRON
        # bouclier en bas à gauche
        for y in range(8, 15):
            for x in range(0, 5):
                px[ox + x, oy + y] = IRON_D if (x in (0, 4) or y in (8, 14)) else WOOD
        px[ox + 2, oy + 11] = IRON
        px[ox + 1, oy + 10] = IRON
        px[ox + 3, oy + 10] = IRON
        px[ox + 2, oy + 12] = IRON
    elif helmet == "hood":
        for x in range(2, 14):
            px[ox + x, oy + 1] = GREEN
        for y in range(2, 7):
            px[ox + 2, oy + y] = GREEN
            px[ox + 13, oy + y] = GREEN_D
            px[ox + 3, oy + y] = GREEN if y < 5 else GREEN_D
            px[ox + 12, oy + y] = GREEN_D
        for x in range(2, 14):
            px[ox + x, oy + 2] = GREEN_D if x % 2 == 0 else GREEN
        # arc à droite
        for y in range(3, 14):
            px[ox + 14, oy + y] = WOOD
        for y in range(4, 13):
            px[ox + 15, oy + y] = WOOD_D
        px[ox + 14, oy + 2] = WOOD_D
        px[ox + 14, oy + 14] = WOOD_D
        for y in range(3, 15):
            px[ox + 13, oy + y] = (208, 200, 180, 255) if y % 2 == 0 else DARK


def mini(px, ox, oy):
    # gros crâne et tonneau
    for y in range(1, 10):
        for x in range(2, 14):
            c = BONE
            if 4 <= x <= 6 and 3 <= y <= 5 or 9 <= x <= 11 and 3 <= y <= 5:
                c = DARK
            if 7 <= x <= 8 and 5 <= y <= 7:
                c = DARK
            if y == 8 and x in (4, 6, 8, 10, 12):
                c = DARK
            px[ox + x, oy + y] = c
    # tonneau tenu devant
    for y in range(8, 15):
        for x in range(3, 13):
            c = WOOD
            if y in (8, 9, 13, 14):
                c = IRON_D
            elif x in (3, 12):
                c = WOOD_D
            elif (x + y) % 5 == 0:
                c = WOOD_D
            px[ox + x, oy + y] = c
    # petites mains
    for x in (2, 13):
        px[ox + x, oy + 11] = BONE_D
        px[ox + x, oy + 12] = BONE_D


def save(name, kind):
    img = Image.new("RGBA", (16, 16), BG)
    px = img.load()
    # bord du cadre
    for i in range(16):
        px[i, 0] = px[0, i] = px[15, i] = px[i, 15] = (96, 80, 66, 255)
    if kind == "lieutenant":
        skull(px, 0, 0, helmet="iron")
    elif kind == "mini":
        mini(px, 0, 0)
    else:
        skull(px, 0, 0, helmet="hood")
    img = img.resize((16 * SCALE, 16 * SCALE), Image.NEAREST)
    OUT.mkdir(parents=True, exist_ok=True)
    img.save(OUT / f"squelette_portrait_{name}.png")


for n in ("lieutenant", "mini", "archer"):
    save(n, n)
print("portraits générés")
