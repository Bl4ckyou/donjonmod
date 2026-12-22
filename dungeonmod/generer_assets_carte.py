#!/usr/bin/env python3
"""Génère l'icône pixel-art de l'item Carte du donjon (textures/item/carte_du_donjon.png).

L'interface de la carte en jeu est entièrement dessinée en Java (DrawContext) :
palette parchemin du mod, blocs pixel-art et vrais items vanilla, sans texture
d'interface à maintenir ici.
"""
import os
from PIL import Image

ROOT = os.path.join("src", "main", "resources", "assets", "dungeonmod", "textures")
ITEM_DIR = os.path.join(ROOT, "item")
os.makedirs(ITEM_DIR, exist_ok=True)

OUTLINE = (45, 36, 19, 255)
PARCH = (236, 202, 154, 255)
PARCH_LIGHT = (240, 211, 167, 255)
PARCH_DARK = (224, 188, 140, 255)
BLUE = (47, 127, 168, 255)
BLUE_D = (35, 94, 128, 255)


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
    out = os.path.join(ITEM_DIR, "carte_du_donjon.png")
    img.save(out)
    print("  " + os.path.relpath(out, ROOT))


def main():
    make_item()


if __name__ == "__main__":
    main()
