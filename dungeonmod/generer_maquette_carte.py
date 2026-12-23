#!/usr/bin/env python3
"""Génère carte_donjon.html : maquette autonome de la Carte du donjon.

Refonte complète style Minecraft : panneau à bords biseautés (palette parchemin
du mod), carte en blocs pixel-art nets (aucun flou, aucun dégradé), brume pleine,
icônes 16x16 dessinées à la main en tableaux de pixels, marqueur joueur blanc
cerclé de noir comme sur une carte Minecraft, infobulles sombres.

Aucun asset externe : tout est embarqué dans la page. Le script produit aussi
un aperçu des icônes (apercu_icones.png) pour contrôle éventuel.
"""
import base64
import io
import json
import os
import zipfile
from PIL import Image, ImageDraw

BASE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(BASE, "carte_donjon.html")

# ---------------------------------------------------------------------------
# Palette du mod (identique à generer_assets_carte.py)
# ---------------------------------------------------------------------------
PALETTE = {
    ".": (0, 0, 0, 0),
    "k": (45, 36, 19),      # contour encre
    "w": (245, 235, 210),   # crème
    "p": (240, 211, 167),   # parchemin clair
    "t": (224, 188, 140),   # parchemin foncé
    "b": (145, 102, 62),    # brun
    "d": (92, 64, 38),      # brun foncé
    "g": (198, 164, 98),    # or
    "Y": (214, 180, 106),   # or clair
    "y": (238, 205, 104),   # jaune flamme
    "r": (142, 57, 38),     # rouge
    "R": (179, 53, 39),     # rouge vif
    "o": (204, 132, 58),    # orange
    "G": (78, 124, 74),     # vert
    "E": (49, 86, 54),      # vert foncé
    "B": (47, 127, 168),    # bleu
    "A": (35, 94, 128),     # bleu foncé
    "P": (126, 87, 194),    # violet
    "L": (167, 139, 250),   # violet clair
    "s": (126, 120, 110),   # gris
    "S": (78, 74, 68),      # gris foncé
    "W": (255, 255, 255),
    "F": (108, 32, 28),     # rouge sombre
}

# ---------------------------------------------------------------------------
# Icônes 16x16 (style Minecraft : formes massives, contour sombre, peu de tons)
# ---------------------------------------------------------------------------
ICONS = {
    "depart": [
        "................",
        ".......kkk......",
        "......kGGGk.....",
        ".....kGGGGGk....",
        ".....kGGGGGk....",
        ".....kGGGGGk....",
        ".....kGGGGGk....",
        ".....kGGGGk.....",
        "......kGGk......",
        ".......kk.......",
        ".......kbk......",
        ".......kbk......",
        ".......kbk......",
        ".......kbk......",
        "......kkbkk.....",
        "......kdddk.....",
    ],
    "taverne": [
        "................",
        "....kkkkkkkk....",
        "....kwwwwwwk....",
        "....kpwwwwpk....",
        "..kkkkkkkkkkkk..",
        "..kbbbbbbbbbbk..",
        "..kbggggggggbk.k",
        "..kbggggggggbkkk",
        "..kbggggggggbk.k",
        "..kbbbbbbbbbbk..",
        "..kbbbbbbbbbbk..",
        "..kkkkkkkkkkkk..",
        "....kddddddk....",
        "....kkkkkkkk....",
        "................",
        "................",
    ],
    "puits": [
        "................",
        "....kkkkkkkk....",
        "...kbbbbbbbbk...",
        "...kddddddddk...",
        "....kkkkkkkk....",
        "...kkkkkkkkkk...",
        "...kssssssssk...",
        "...kskkkkkksk...",
        "...kskBBBBksk...",
        "...kskBAABksk...",
        "...kskBAABksk...",
        "...kskBBBBksk...",
        "...kskkkkkksk...",
        "...kssssssssk...",
        "...kkkkkkkkkk...",
        "................",
    ],
    "camp_central": [
        "................",
        ".......k........",
        "......kRk.......",
        ".....kRRRk......",
        "....kRRoRRk.....",
        "....kRooorRk....",
        "...kRooyyoorRk..",
        "...kRoyooyoorRk.",
        "...kRroyooyorRk.",
        "...kRoryoyorRRk.",
        "....kRooooorRk..",
        ".....kRrrrRRk...",
        "....kkkkkkkkkk..",
        "...kddbbbbbbddk.",
        "..kddkbbbbbbkddk",
        "..kkk.kddddk.kkk",
    ],
    "garde_manger": [
        "................",
        "........kk......",
        ".......kbk.kk...",
        "......kkbkkGGk..",
        "....kkrRRrrGGk..",
        "...kRRRRRRrrk...",
        "..kRRrRRRRRRrk..",
        "..kRRrRRRRRRrk..",
        "..kRRRRRRRRRRk..",
        "..kRRRRRRRRRRk..",
        "..kRRRRRRRRRrk..",
        "...kRRRRRRRrk...",
        "....kRRRRRrk....",
        ".....kkRRkk.....",
        ".......kk.......",
        "................",
    ],
    "marche_noir": [
        "................",
        "......kkkk......",
        "....kkPPPPkk....",
        "...kPPPPPPPPk...",
        "..kPPPPPPPPPPk..",
        "..kPPPkkkkPPPk..",
        "..kPPkkkkkkPPk..",
        "..kPkkkLLkkkPk..",
        "..kkkkLLkkkkkk..",
        "..kkkLkkkkLkkk..",
        "..kPkkkLLkkkPk..",
        "..kPPkkkkkkPPk..",
        ".kPPPPPPPPPPPPk.",
        ".kPPPkkkkkkPPPk.",
        ".kPPPkgggggkPPPk",
        ".kkkkkkkkkkkkkk.",
    ],
    "fontaine": [
        "................",
        ".......kk.......",
        "......kBBk......",
        "......kBkk......",
        "......kBBk......",
        "......kBBk......",
        "....kkkkkkkk....",
        "...kssssssssk...",
        "..ksskkkkkkssk..",
        "..kskBBBBBBksk..",
        "..kskBLBBLBksk..",
        "..kskBBBBBBksk..",
        "..ksskkkkkkssk..",
        "...kssssssssk...",
        "....kkkkkkkk....",
        "................",
    ],
    "arbre": [
        "................",
        "......kkkk......",
        "....kkGGGGkk....",
        "...kGGGGGGGGk...",
        "..kGGGGGGGGGGk..",
        "..kGGGEggGGGGk..",
        ".kGGGGGGGGGGEGk.",
        ".kGGEGGGGGGGGGk.",
        ".kGGGGGGGGEGGGk.",
        "..kGGGGGGGGGGk..",
        "...kGGEGGGGGk...",
        "....kkkbbkkk....",
        "......kbk.......",
        "......kbk.......",
        ".....kkbkk......",
        ".....kdddk......",
    ],
    "monstre": [
        "................",
        "..kkkkkkkkkkkk..",
        ".kGGGGGGGGGGGGk.",
        ".kGGGGGGGGGGGGk.",
        ".kGGkkkGGkkkGGk.",
        ".kGGkkkGGkkkGGk.",
        ".kGGkkkGGkkkGGk.",
        ".kGGGGGGGGGGGGk.",
        ".kGGGGkkkkGGGGk.",
        ".kGGGkkkkkkGGGk.",
        ".kGGGkkGGkkGGGk.",
        ".kGGGkkGGkkGGGk.",
        ".kGGGGkkkkGGGGk.",
        ".kGGGGGGGGGGGGk.",
        "..kkkkkkkkkkkk..",
        "................",
    ],
    "miniboss": [
        "................",
        "..kk........kk..",
        ".kPPk......kPPk.",
        ".kPLPk....kPLPk.",
        "..kPPPPPPPPPPk..",
        "..kPPPPPPPPPPk..",
        "..kPkkPPPPkkPk..",
        "..kPkkPPPPkkPk..",
        "..kPPPRRRRPPPk..",
        "..kPPRRRRRRPPk..",
        "..kPPRkRRkRPPk..",
        "..kPPRRRRRRPPk..",
        "...kPPPPPPPPk...",
        "....kkPPPPkk....",
        "......kkkk......",
        "................",
    ],
    "statue": [
        "................",
        "......kkkk......",
        ".....kssssk.....",
        ".....kswwsk.....",
        ".....kswkks.....",
        ".....kssssk.....",
        "......kssk......",
        "....kkksskkk....",
        "...kssssssssk...",
        "...kssSssSssk...",
        "...kssssssssk...",
        "....kssssssk....",
        ".....kssssk.....",
        "....kSSSSSSk....",
        "...kSSSSSSSSk...",
        "...kkkkkkkkkk...",
    ],
    "fin": [
        "................",
        "....kkkkkkkk....",
        "...kwwwwwwwwk...",
        "..kwwwwwwwwwwk..",
        "..kwwwwwwwwwwk..",
        "..kwkkkwwkkkwk..",
        "..kwkkkwwkkkwk..",
        "..kwwwwkwwwwwk..",
        "..kwwwkkkkwwwk..",
        "..kwkwwwwwwkwk..",
        "..kwkwwwwwwkwk..",
        "..kwwkwwwwkwwk..",
        "...kwwwwwwwwk...",
        "...kwkwkwkwwk...",
        "....kkkkkkkk....",
        "................",
    ],
    "loot": [
        "................",
        "....kkkkkkkk....",
        "...kbbbbbbbbk...",
        "..kbbbbbbbbbbk..",
        "..kkkkkkkkkkkk..",
        "..kggggggggggk..",
        "..kgbbbbbbbbgk..",
        "..kgbbbbbbbbgk..",
        "..kgbbbggbbbgk..",
        "..kgbbgbbgbbgk..",
        "..kgbbbggbbbgk..",
        "..kgbbbbbbbbgk..",
        "..kggggggggggk..",
        "..kkkkkkkkkkkk..",
        "................",
        "................",
    ],
    "tresor": [
        "................",
        "..kkkkkkkkkkkk..",
        ".kggggggggggggk.",
        ".kggggggggggggk.",
        ".kkkkkkkkkkkkkk.",
        ".kYYYYYYYYYYYYk.",
        ".kYbbbbbbbbbbYk.",
        ".kYbbgggggbbbYk.",
        ".kYbbgGGGgbbbYk.",
        ".kYbbgGLGgbbbYk.",
        ".kYbbgggggbbbYk.",
        ".kYbbbbbbbbbbYk.",
        ".kYYYYYYYYYYYYk.",
        ".kkkkkkkkkkkkkk.",
        "................",
        "................",
    ],
    "prison_c": [
        "................",
        "...kkkkkkkkkk...",
        "...kssssssssk...",
        "...kskkkkkksk...",
        "...kskSkkSksk...",
        "...kskSkkSksk...",
        "...kskSkkSksk...",
        "...kskSkkSksk...",
        "...kskSkkSksk...",
        "...kskSkkSksk...",
        "...kskSkkSksk...",
        "...kskkkkkksk...",
        "...ksssggsssk...",
        "...ksssgssssk...",
        "...kkkkkkkkkk...",
        "................",
    ],
    "camp": [
        "................",
        ".......kk.......",
        "......kddk......",
        ".....kdppdk.....",
        "....kdpppppk....",
        "....kdpkpppk....",
        "...kdppkppppk...",
        "...kdpkkkkppk...",
        "..kdppkppkpppk..",
        "..kdpkkppkkppk..",
        ".kdppkppppkpppk.",
        ".kdpkkppppkkppk.",
        ".kkkkkkkkkkkkkk.",
        "................",
        "................",
        "................",
    ],
    "intendant": [
        "................",
        "......kkkkkk....",
        ".....kggggggk...",
        "....kggkkkkggk..",
        "....kggk..kggk..",
        "....kggkggkggk..",
        "....kggkggkggk..",
        "....kggkggkggk..",
        "....kggkggkggk..",
        "....kkkkggkkkk..",
        ".......kggk.....",
        ".......kggk.....",
        "......kkggkk....",
        "......kggggk....",
        ".......kkkk.....",
        "................",
    ],
    "chapelle": [
        "................",
        ".......kk.......",
        "......kggk......",
        "......kggk......",
        "....kkkggkkk....",
        "....kggggggk....",
        "..kkkkkggkkkkk..",
        "..kggggggggggk..",
        "..kkkkkggkkkkk..",
        "......kggk......",
        "......kggk......",
        ".....kkggkk.....",
        "....kpppppppk...",
        "...kpppppppppk..",
        "...kkkkkkkkkkk..",
        "................",
    ],
    "crypte": [
        "................",
        "....kkkkkkkk....",
        "...kppppppppk...",
        "..kpppkkkkpppk..",
        "..kppkppppkkpk..",
        "..kppkppppkkpk..",
        "..kppkppppkkpk..",
        "..kppkppppkkpk..",
        "..kppkppppkkpk..",
        "..kppkppppkkpk..",
        "..kppkppppkkpk..",
        "..kppkppppkkpk..",
        "..kppkppppkkpk..",
        "..kppkkkkkkppk..",
        ".kppppppppppppk.",
        ".kkkkkkkkkkkkkk.",
    ],
    "temple": [
        "................",
        "....kkkkkkkk....",
        "...kggggggggk...",
        "..kkkkkkkkkkkk..",
        "..kppppppppppk..",
        "..kppppppppppk..",
        "..kkkkkkkkkkkk..",
        "..ksk.kppk.ksk..",
        "..ksk.kppk.ksk..",
        "..ksk.kppk.ksk..",
        "..ksk.kppk.ksk..",
        "..ksk.kppk.ksk..",
        "..kkk.kppk.kkk..",
        ".kkkkkkkkkkkkkk.",
        ".kppppppppppppk.",
        ".kkkkkkkkkkkkkk.",
    ],
}


def icon_png_data_url(rows):
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    px = img.load()
    for y, row in enumerate(rows):
        assert len(row) == 16, (y, len(row), row)
        for x, ch in enumerate(row):
            px[x, y] = PALETTE[ch]
    buf = io.BytesIO()
    img.save(buf, format="PNG")
    return "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode("ascii")


# ---------------------------------------------------------------------------
# Icônes : sprites d'items vanilla Minecraft (extraits du jar client local)
# ---------------------------------------------------------------------------
MC_JAR = os.environ.get("MC_CLIENT_JAR") or os.path.expanduser(
    "~/.gradle/caches/fabric-loom/1.21.4/minecraft-client.jar")
MC_ICON_FILES = {
    "depart": "item/compass_00.png",
    "taverne": "item/honey_bottle.png",
    "puits": "item/water_bucket.png",
    "camp_central": "item/soul_campfire.png",
    "garde_manger": "item/apple.png",
    "marche_noir": "item/echo_shard.png",
    "fontaine": "item/cauldron.png",
    "arbre": "block/oak_sapling.png",
    "monstre": "item/iron_sword.png",
    "miniboss": "item/netherite_sword.png",
    "statue": "item/armor_stand.png",
    "fin": "item/nether_star.png",
    "loot": "item/chest_minecart.png",
    "tresor": "item/gold_ingot.png",
    "prison_c": "block/iron_bars.png",
    "camp": "item/campfire.png",
    "intendant": "block/barrel_side.png",
    "biblio": "item/book.png",
    "temple": "item/bell.png",
    "chapelle": "item/candle.png",
    "crypte": "item/bone.png",
    "jardin": "block/poppy.png",
    "centrale": "block/beacon.png",
    "maison": "item/lantern.png",
    "armurerie": "item/iron_chestplate.png",
    "orc": "item/iron_axe.png",
    "cyclope": "item/ender_eye.png",
    "loot_dj": "item/ender_pearl.png",
    "monstre_dj": "item/diamond_sword.png",
    "shop": "item/emerald.png",
    "marchand": "item/gold_nugget.png",
    "trone": "item/golden_helmet.png",
    "prison": "item/chain.png",
}


def load_icons():
    """Sprite vanilla si présent dans le jar client, sinon repli pixel-art local."""
    icons = {}
    jar = None
    if os.path.isfile(MC_JAR):
        jar = zipfile.ZipFile(MC_JAR)
    for key, rel in MC_ICON_FILES.items():
        data = None
        if key == "taverne":
            beer_path = os.path.join(BASE, "src", "main", "resources", "assets",
                                     "dungeonmod", "textures", "item", "biere_blonde.png")
            if os.path.isfile(beer_path):
                with open(beer_path, "rb") as f:
                    data = f.read()
        if data is None and jar is not None:
            member = "assets/minecraft/textures/" + rel
            try:
                data = jar.read(member)
            except KeyError:
                data = None
        if data is not None:
            icons[key] = "data:image/png;base64," + base64.b64encode(data).decode("ascii")
        elif key in ICONS:
            icons[key] = icon_png_data_url(ICONS[key])
    if jar is not None:
        jar.close()
    return icons


# ---------------------------------------------------------------------------
# Données de démonstration : salles réellement découvertes, couloirs inclus
# x, z, w, d, level, typeKey  (une entrée = une salle / un composite)
# ---------------------------------------------------------------------------
ROOMS = [
    # Étage 0 : boucle complète autour du puits, plusieurs salles spéciales
    {"x": 1, "z": 5, "w": 1, "d": 1, "level": 0, "typeKey": "D"},
    {"x": 2, "z": 5, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 3, "z": 5, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 4, "z": 4, "w": 2, "d": 2, "level": 0, "typeKey": "T1"},
    {"x": 6, "z": 5, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 7, "z": 5, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 8, "z": 5, "w": 1, "d": 1, "level": 0, "typeKey": "puit"},
    {"x": 9, "z": 5, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 10, "z": 5, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 11, "z": 4, "w": 2, "d": 2, "level": 0, "typeKey": "Chapelle1"},
    {"x": 13, "z": 5, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 14, "z": 5, "w": 1, "d": 1, "level": 0, "typeKey": "MarchandNoir"},
    {"x": 14, "z": 6, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 14, "z": 7, "w": 1, "d": 1, "level": 0, "typeKey": "Crypte1"},
    {"x": 8, "z": 4, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 8, "z": 3, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 9, "z": 3, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 10, "z": 3, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 10, "z": 1, "w": 2, "d": 2, "level": 0, "typeKey": "PrisonC1"},
    {"x": 8, "z": 6, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 8, "z": 7, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 7, "z": 7, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 6, "z": 7, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 5, "z": 7, "w": 1, "d": 1, "level": 0, "typeKey": "GardeManger"},
    {"x": 4, "z": 7, "w": 1, "d": 1, "level": 0, "typeKey": "Int1"},
    {"x": 3, "z": 7, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 2, "z": 7, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 1, "z": 7, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 1, "z": 6, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 8, "z": 8, "w": 2, "d": 2, "level": 0, "typeKey": "CC1"},
    {"x": 9, "z": 7, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 10, "z": 7, "w": 1, "d": 1, "level": 0, "typeKey": "Statue"},
    {"x": 10, "z": 8, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 11, "z": 8, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 12, "z": 8, "w": 1, "d": 1, "level": 0, "typeKey": "Fontaine"},
    {"x": 11, "z": 9, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 12, "z": 9, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 13, "z": 9, "w": 1, "d": 1, "level": 0, "typeKey": "TresorG"},
    # Étage 1 : Puits -> Arbre -> Monstre -> Miniboss -> Temple
    {"x": 3, "z": 3, "w": 1, "d": 1, "level": 1, "typeKey": "puit"},
    {"x": 4, "z": 3, "w": 1, "d": 1, "level": 1, "typeKey": "C1"},
    {"x": 5, "z": 3, "w": 1, "d": 1, "level": 1, "typeKey": "C1"},
    {"x": 6, "z": 2, "w": 2, "d": 2, "level": 1, "typeKey": "Arbre"},
    {"x": 8, "z": 3, "w": 1, "d": 1, "level": 1, "typeKey": "C1"},
    {"x": 9, "z": 3, "w": 1, "d": 1, "level": 1, "typeKey": "M1"},
    {"x": 9, "z": 4, "w": 1, "d": 1, "level": 1, "typeKey": "C1"},
    {"x": 9, "z": 5, "w": 1, "d": 1, "level": 1, "typeKey": "M5"},
    {"x": 10, "z": 5, "w": 1, "d": 1, "level": 1, "typeKey": "Statue"},
    {"x": 8, "z": 5, "w": 1, "d": 1, "level": 1, "typeKey": "C1"},
    {"x": 8, "z": 6, "w": 2, "d": 2, "level": 1, "typeKey": "Temple"},
]
ROOM_NAMES = {
    "D": "DEPART", "T1": "TAVERNE", "puit": "PUITS",
    "PuitDJ": "PUITS", "PuitG": "PUITS",
    "CC1": "CAMP CENTRAL", "GardeManger": "GARDE-MANGER",
    "Fontaine": "FONTAINE", "Statue": "STATUE",
    "MarchandNoir": "MARCHE NOIR", "Arbre": "ARBRE ANCIEN",
    "M1": "REPAIRE DE MONSTRES", "M5": "ANTRE DU CHEF", "Fin1": "SANCTUAIRE FINAL",
    "Loot1": "COFFRE DE BUTIN", "TresorG": "TRESOR GOBELIN", "PrisonC1": "PRISON CENTRALE",
    "Ca1": "CAMPEMENT", "Int1": "INTENDANT", "Chapelle1": "CHAPELLE",
    "Crypte1": "CRYPTE", "Temple": "TEMPLE", "Bib1": "BIBLIOTHEQUE",
    "Jardin": "JARDIN", "Centrale": "CENTRALE", "MG1": "MAISON GOBELINE",
    "ArmG": "ARMURERIE GOBELINE", "Ogre": "REPAIRE DU CYCLOPE", "Orc": "REPAIRE ORC",
}

EXITS = [
    {"level": 0, "x": 3, "z": 7, "dx": 0, "dz": 1},
    {"level": 1, "x": 4, "z": 3, "dx": 0, "dz": 1},
    {"level": 1, "x": 10, "z": 5, "dx": 1, "dz": 0},
]

WELLS = [
    {"id": 0, "x": 10, "z": 5, "w": 1, "d": 1, "level": 0, "typeKey": "puit"},
    {"id": 1, "x": 3, "z": 3, "w": 1, "d": 1, "level": 1, "typeKey": "puit"},
]

# Polices pixel 5x7 (majuscules, chiffres, ponctuation) pour un vrai rendu texte net
FONT = {
    "A": "01110/10001/10001/11111/10001/10001/10001",
    "B": "11110/10001/10001/11110/10001/10001/11110",
    "C": "01110/10001/10000/10000/10000/10001/01110",
    "D": "11110/10001/10001/10001/10001/10001/11110",
    "E": "11111/10000/10000/11110/10000/10000/11111",
    "F": "11111/10000/10000/11110/10000/10000/10000",
    "G": "01110/10001/10000/10111/10001/10001/01111",
    "H": "10001/10001/10001/11111/10001/10001/10001",
    "I": "01110/00100/00100/00100/00100/00100/01110",
    "J": "00111/00010/00010/00010/00010/10010/01100",
    "K": "10001/10010/10100/11000/10100/10010/10001",
    "L": "10000/10000/10000/10000/10000/10000/11111",
    "M": "10001/11011/10101/10101/10001/10001/10001",
    "N": "10001/11001/10101/10011/10001/10001/10001",
    "O": "01110/10001/10001/10001/10001/10001/01110",
    "P": "11110/10001/10001/11110/10000/10000/10000",
    "Q": "01110/10001/10001/10001/10101/10010/01101",
    "R": "11110/10001/10001/11110/10100/10010/10001",
    "S": "01111/10000/10000/01110/00001/00001/11110",
    "T": "11111/00100/00100/00100/00100/00100/00100",
    "U": "10001/10001/10001/10001/10001/10001/01110",
    "V": "10001/10001/10001/10001/10001/01010/00100",
    "W": "10001/10001/10001/10101/10101/11011/10001",
    "X": "10001/10001/01010/00100/01010/10001/10001",
    "Y": "10001/10001/01010/00100/00100/00100/00100",
    "Z": "11111/00001/00010/00100/01000/10000/11111",
    "0": "01110/10001/10011/10101/11001/10001/01110",
    "1": "00100/01100/00100/00100/00100/00100/01110",
    "2": "01110/10001/00001/00010/00100/01000/11111",
    "3": "11110/00001/00001/01110/00001/00001/11110",
    "4": "00010/00110/01010/10010/11111/00010/00010",
    "5": "11111/10000/11110/00001/00001/10001/01110",
    "6": "00110/01000/10000/11110/10001/10001/01110",
    "7": "11111/00001/00010/00100/01000/01000/01000",
    "8": "01110/10001/10001/01110/10001/10001/01110",
    "9": "01110/10001/10001/01111/00001/00010/01100",
    " ": "00000/00000/00000/00000/00000/00000/00000",
    ".": "00000/00000/00000/00000/00000/00110/00110",
    ",": "00000/00000/00000/00000/00110/00110/00100",
    ":": "00000/00110/00110/00000/00110/00110/00000",
    "!": "00100/00100/00100/00100/00100/00000/00100",
    "?": "01110/10001/00001/00010/00100/00000/00100",
    "-": "00000/00000/00000/11111/00000/00000/00000",
    "/": "00001/00001/00010/00100/01000/10000/10000",
    "'": "00100/00100/00000/00000/00000/00000/00000",
    "(": "00010/00100/01000/01000/01000/00100/00010",
    ")": "01000/00100/00010/00010/00010/00100/01000",
    "+": "00000/00100/00100/11111/00100/00100/00000",
}


TEMPLATE = r"""<!DOCTYPE html>
<html lang="fr">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>DonjonCraft — Carte du donjon</title>
<style>
  html, body { margin: 0; height: 100%; background: #17130d; color: #f0d3a7;
    font-family: monospace; overflow: hidden; }
  .wrap { width: 100%; height: 100%; display: flex; align-items: center;
    justify-content: center; padding: 16px; box-sizing: border-box; }
  canvas { display: block; width: min(1280px, 96vw, 156vh); height: auto;
    image-rendering: pixelated; image-rendering: crisp-edges;
    box-shadow: 0 16px 50px rgba(0,0,0,.65); }
  canvas.pan { cursor: grabbing; }
  canvas.point { cursor: pointer; }
</style>
</head>
<body>
<div class="wrap"><canvas id="map" width="640" height="400"></canvas></div>
<script>
const ICONS = __ICONS__;
const ROOMS = __ROOMS__;
const WELLS = __WELLS__;
const EXITS = __EXITS__;
const NAMES = __NAMES__;
const FONT = __FONT__;

const W = 640, H = 400;
const VX = 12, VY = 42, VW = 420, VH = 348;
const PX = 442, PW = 186;
const GLYPH = {};
for (const [ch, rows] of Object.entries(FONT)) GLYPH[ch] = rows.split("/");

const canvas = document.getElementById("map");
const ctx = canvas.getContext("2d");
ctx.imageSmoothingEnabled = false;

// ---------- icônes ----------
const IMG = {};
let pending = Object.keys(ICONS).length;
for (const [key, url] of Object.entries(ICONS)) {
  const img = new Image();
  img.onload = () => { pending--; if (pending === 0) render(); };
  img.src = url;
  IMG[key] = img;
}

// ---------- état ----------
let floor = 0;
let player = { x: 2, z: 5, level: 0, yaw: 0 };
let zoom = 1, panX = 0, panY = 0;
let dragging = false, dragX = 0, dragY = 0, draggingZoom = false;
const MIN_CELL = 4, MAX_CELL = 60;
let mouse = { x: -1, y: -1 };
let hitRooms = [], hitWells = [], hitTabs = [];
let hoverRoom = null, hoverWell = null;

// ---------- texte bitmap ----------
function normalize(s) {
  return s.normalize("NFD").replace(/[\u0300-\u036f]/g, "").toUpperCase();
}
function textWidth(s, scale = 1) { return normalize(s).length * 6 * scale - scale; }
function drawText(s, x, y, color, scale = 1, shadow = true) {
  const str = normalize(s);
  if (shadow) drawTextRaw(str, x + scale, y + scale, "rgba(20,14,7,0.65)", scale);
  drawTextRaw(str, x, y, color, scale);
}
function drawTextRaw(str, x, y, color, scale) {
  ctx.fillStyle = color;
  let cx = x;
  for (const ch of str) {
    const g = GLYPH[ch] || GLYPH["?"] || GLYPH[" "];
    for (let row = 0; row < 7; row++) {
      const line = g[row];
      for (let col = 0; col < 5; col++) {
        if (line[col] === "1") ctx.fillRect(cx + col * scale, y + row * scale, scale, scale);
      }
    }
    cx += 6 * scale;
  }
}
function drawTextCentered(s, cx, y, color, scale = 1, shadow = true) {
  drawText(s, Math.round(cx - textWidth(s, scale) / 2), y, color, scale, shadow);
}

// ---------- données ----------
function roomsOnFloor(level) { return ROOMS.filter(r => r.level === level); }
function levelKnown(level) { return roomsOnFloor(level).length > 0; }
function roomName(rt) { return NAMES[rt] || rt; }
function isCorridor(rt) {
  return rt === "C1" || rt === "I2" || rt === "I3" || rt === "I4"
      || rt === "CG1" || rt === "GI2" || rt === "GI3" || rt === "GI4" || rt === "CDG";
}
function isWell(r) { return r.typeKey === "puit" || r.typeKey === "PuitDJ" || r.typeKey === "PuitG"; }

function iconKey(rt) {
  switch (rt) {
    case "D": return "depart";
    case "T1": case "T2": case "T3": case "T4": return "taverne";
    case "Ca1": case "Ca2": case "Ca3": case "Ca4": return "camp";
    case "CC1": case "CC2": case "CC3": case "CC4": return "camp_central";
    case "Int1": case "Int2": case "Int3": return "intendant";
    case "Bib1": case "Bib2": return "biblio";
    case "Temple": return "temple";
    case "Chapelle1": case "Chapelle2": return "chapelle";
    case "Crypte1": case "Crypte2": return "crypte";
    case "Arbre": return "arbre";
    case "PrisonC1": case "PrisonC2": case "PrisonC3": case "PrisonC4": return "prison_c";
    case "puit": case "PuitDJ": case "PuitG": return "puits";
    case "Fin1": case "Fin2": return "fin";
    case "Loot1": return "loot";
    case "TresorG": return "tresor";
    case "GardeManger": return "garde_manger";
    case "Fontaine": return "fontaine";
    case "Statue": return "statue";
    case "MarchandNoir": return "marche_noir";
    case "Ogre": return "monstre";
    case "M1": case "M2": case "M3": case "M4": return "monstre";
    case "M5": return "miniboss";
    default: return null;
  }
}

// styles de sol par famille (palette parchemin du mod)
const FLOOR_STYLES = {
  sand:  ["#d9b77c", "#ecd0a0", "#bd9862"],
  wood:  ["#b98a52", "#d1a56b", "#9c7042"],
  stone: ["#b8ad92", "#d0c6ab", "#978d74"],
  slate: ["#8f8878", "#a8a190", "#736c5e"],
  moss:  ["#9fa168", "#b8ba80", "#82854f"],
  gold:  ["#cfa859", "#e6c47a", "#ae873e"],
  dark:  ["#7d7568", "#958d7e", "#625b50"],
};
function floorStyle(rt) {
  if (/^(T[1-4]|Ca[1-4]|CC[1-4]|Int[1-3]|MG[1-3]|Shop)$/.test(rt) || rt === "MarchandNoir") return "wood";
  if (/^(Chapelle[12]|Temple|Centrale|Statue|Fontaine)$/.test(rt)) return "stone";
  if (/^(PrisonC[1-4]|Prison|ArmG)$/.test(rt)) return "slate";
  if (rt === "Arbre" || rt === "Jardin" || rt === "GardeManger") return "moss";
  if (/^(Crypte[12]|Fin[12])$/.test(rt)) return "dark";
  if (rt === "TresorG" || rt === "Loot1" || rt === "M5") return "gold";
  if (rt === "D") return "stone";
  return "sand";
}

// ---------- zones thématiques (fond coloré + filigrane) ----------
const ZONES = [
  { label: "LES GROTTES", tint: "rgba(58,74,48,0.30)", text: "#7d9a68", bgText: "#4d6142", motif: "rgba(111,143,78,0.44)", motifType: "dots" },
  { label: "LE DONJON", tint: "rgba(48,64,102,0.30)", text: "#7f93bd", bgText: "#4f607e", motif: "rgba(126,143,176,0.44)", motifType: "bricks" },
  { label: "LE SANCTUAIRE", tint: "rgba(58,42,96,0.32)", text: "#9b7fc4", bgText: "#675586", motif: "rgba(198,164,98,0.53)", motifType: "stars" },
  { label: "VILLAGE GOBELIN", tint: "rgba(63,34,20,0.36)", text: "#b56a44", bgText: "#784831", motif: "rgba(192,106,58,0.53)", motifType: "ember" },
  { label: "LA ZONE DE FIN", tint: "rgba(96,28,38,0.36)", text: "#c07888", bgText: "#7a424e", motif: "rgba(208,100,112,0.6)", motifType: "cross" },
];
function zoneOf(rt, level) {
  if (!rt) return 0;
  if (/^(PorteGob|CG1|GI[234]|CDG|PuitG|MarchG|ArmG|MG[123]|TresorG|TroneG[12])$/.test(rt)) return 3;
  if (/^(Fin[12])$/.test(rt)) return 4;
  if (level === 1) return 2;
  if (/^(PuitDJ|Prison|PrisonC[1-4]|Chapelle[12]|Crypte[12]|Statue|MarchandNoir|Porte3|MJ[1-5]|Lootdj[123]|CJ[123]|IJ[234]|culDJ|Centrale|Temple|Arbre|Jardin|Shop|Bib[12]|Seuil)$/.test(rt)) return 1;
  return 0;
}

// ---------- cadrage ----------
function bounds(rooms) {
  let minX = Infinity, minZ = Infinity, maxX = -Infinity, maxZ = -Infinity;
  for (const r of rooms) {
    minX = Math.min(minX, r.x); minZ = Math.min(minZ, r.z);
    maxX = Math.max(maxX, r.x + r.w - 1); maxZ = Math.max(maxZ, r.z + r.d - 1);
  }
  return { minX, minZ, maxX, maxZ };
}
function layout() {
  const rooms = roomsOnFloor(floor);
  const ref = rooms.length ? rooms : ROOMS;
  const b = bounds(ref);
  const gridW = b.maxX - b.minX + 1, gridH = b.maxZ - b.minZ + 1;
  const fit = Math.min((VW - 24) / gridW, (VH - 24) / gridH);
  const base = Math.max(16, Math.min(40, fit));
  const cell = Math.max(MIN_CELL, Math.min(MAX_CELL, Math.round(base * zoom * 4) / 4));
  const contentW = gridW * cell, contentH = gridH * cell;
  let ox, oy;
  if (contentW > VW - 16) {
    ox = VX + VW / 2 - (player.x - b.minX + 0.5) * cell + panX;
  } else {
    ox = VX + VW / 2 - contentW / 2 + panX;
  }
  if (contentH > VH - 16) {
    oy = VY + VH / 2 - (player.z - b.minZ + 0.5) * cell + panY;
  } else {
    oy = VY + VH / 2 - contentH / 2 + panY;
  }
  return { ...b, gridW, gridH, cell, ox, oy, base };
}

// ---------- textures procédurales ----------
function hash2(x, y) {
  let h = (x * 374761393 + y * 668265263) | 0;
  h = (h ^ (h >>> 13)) * 1274126177;
  return ((h ^ (h >>> 16)) >>> 0);
}
let fogTile = null;
function makeFogTile() {
  const t = document.createElement("canvas");
  t.width = 48; t.height = 48;
  const c = t.getContext("2d");
  c.fillStyle = "#241f17";
  c.fillRect(0, 0, 48, 48);
  let seed = 9081;
  const rnd = () => { seed = (seed * 1664525 + 1013904223) >>> 0; return seed; };
  for (let i = 0; i < 260; i++) {
    const x = rnd() % 48, y = rnd() % 48;
    const r = rnd() % 12;
    c.fillStyle = r < 5 ? "#2c261c" : (r < 9 ? "#1d1811" : "#352d21");
    c.fillRect(x, y, 1 + (rnd() % 2), 1);
  }
  // quelques éclats épars, discrets, comme une carte non explorée
  c.fillStyle = "#332b20";
  for (let i = 0; i < 5; i++) {
    const x = rnd() % 46, y = rnd() % 46;
    c.fillRect(x, y, 2, 1);
    c.fillRect(x, y + 1, 1, 1);
  }
  return t;
}
let panelPattern = null;
function makePanelPattern() {
  const t = document.createElement("canvas");
  t.width = 16; t.height = 16;
  const c = t.getContext("2d");
  c.fillStyle = "#e6c48e";
  c.fillRect(0, 0, 16, 16);
  for (let y = 0; y < 16; y++) {
    for (let x = 0; x < 16; x++) {
      const h = hash2(x + 17, y + 31) % 23;
      if (h === 0) { c.fillStyle = "#e0bc8c"; c.fillRect(x, y, 1, 1); }
      else if (h === 1) { c.fillStyle = "#ecd0a0"; c.fillRect(x, y, 1, 1); }
    }
  }
  return ctx.createPattern(t, "repeat");
}

// ---------- marqueur joueur : gros point + barre de direction ----------
let playerMarker = null;
function makePlayerMarker() {
  const t = document.createElement("canvas");
  t.width = 32; t.height = 32;
  const c = t.getContext("2d");
  for (let y = 0; y < 32; y++) {
    for (let x = 0; x < 32; x++) {
      const dx = x - 15.5, dy = y - 15.5;
      const d = Math.hypot(dx, dy);
      const dotOuter = d <= 8.6, dotInner = d <= 7.2;
      const barOuter = x >= 12 && x <= 19 && y >= 1 && y <= 16;
      const barInner = x >= 14 && x <= 17 && y >= 3 && y <= 16;
      let col = null;
      if (dotOuter || barOuter) col = "#17110A";
      if (dotInner || barInner) {
        col = "#F7F4EA";
        if (dotInner && (dx + dy > 5.2)) col = "#C8C0B0";
        if (barInner && x >= 17) col = "#C8C0B0";
      }
      if (col) { c.fillStyle = col; c.fillRect(x, y, 1, 1); }
    }
  }
  return t;
}

// ---------- rendu : carte ----------
function drawFloor(mapLay, rooms) {
  const cell = mapLay.cell;
  const px = (gx) => mapLay.ox + (gx - mapLay.minX) * cell;
  const py = (gz) => mapLay.oy + (gz - mapLay.minZ) * cell;

  hitRooms = [];
  hoverRoom = null;
  for (const r of rooms) {
    const x = px(r.x), y = py(r.z), w = r.w * cell, h = r.d * cell;
    if (mouse.x >= x && mouse.x < x + w && mouse.y >= y && mouse.y < y + h) hoverRoom = r;
    if (iconKey(r.typeKey) || r.w > 1 || r.d > 1) hitRooms.push({ x, y, w, h, room: r });
  }

  // fonds de zones colorees + noms en filigrane
  const zoneCells = new Map();
  const zdist = new Map();
  const sumX = [0, 0, 0, 0, 0], sumZ = [0, 0, 0, 0, 0], counts = [0, 0, 0, 0, 0];
  for (const r of rooms) {
    const zi = zoneOf(r.typeKey, r.level);
    for (let dz = 0; dz < r.d; dz++) for (let dx = 0; dx < r.w; dx++) {
      const gx = r.x + dx, gz = r.z + dz, key = gx + "," + gz;
      zoneCells.set(key, zi);
      zdist.set(key, 0);
      sumX[zi] += gx + 0.5; sumZ[zi] += gz + 0.5; counts[zi]++;
    }
  }
  const zq = Array.from(zoneCells.keys());
  for (let qi = 0; qi < zq.length; qi++) {
    const key = zq[qi], d = zdist.get(key);
    if (d >= 3) continue;
    const [gx, gz] = key.split(",").map(Number);
    const zi = zoneCells.get(key);
    for (const [dx, dz] of [[1, 0], [-1, 0], [0, 1], [0, -1]]) {
      const nk = (gx + dx) + "," + (gz + dz);
      if (zdist.has(nk)) continue;
      zdist.set(nk, d + 1); zoneCells.set(nk, zi); zq.push(nk);
    }
  }
  for (const [key, zi] of zoneCells) {
    const [gx, gz] = key.split(",").map(Number);
    const x0 = Math.round(px(gx)), y0 = Math.round(py(gz));
    const x1 = Math.round(px(gx + 1)), y1 = Math.round(py(gz + 1));
    if (x1 <= VX || x0 >= VX + VW || y1 <= VY || y0 >= VY + VH) continue;
    const z = ZONES[zi];
    ctx.fillStyle = z.tint;
    ctx.fillRect(x0, y0, x1 - x0, y1 - y0);
    const cw = x1 - x0, ch = y1 - y0;
    if (cw >= 10 && ch >= 10) {
      const hsh = hash2(gx * 17 + 3, gz * 29 + 7);
      const mx = x0 + 3 + (hsh % Math.max(1, cw - 6));
      const my = y0 + 3 + ((hsh >> 8) % Math.max(1, ch - 6));
      ctx.fillStyle = z.motif;
      if (z.motifType === "dots") { ctx.fillRect(mx, my, 2, 1); ctx.fillRect(mx + 4, my + 4, 1, 2); }
      else if (z.motifType === "planks") { ctx.fillRect(mx, my, Math.min(cw - 2, 7), 1); ctx.fillRect(mx + 3, my - 3, 1, 3); }
      else if (z.motifType === "bricks") { ctx.fillRect(mx, my, 3, 1); ctx.fillRect(mx + 2, my, 1, 3); }
      else if (z.motifType === "ember") { ctx.fillRect(mx, my, 2, 2); ctx.fillRect(mx + 3, my + 2, 2, 1); }
      else if (z.motifType === "stars") { ctx.fillRect(mx - 1, my, 3, 1); ctx.fillRect(mx, my - 1, 1, 3); }
      else { ctx.fillRect(mx - 2, my, 5, 1); ctx.fillRect(mx, my - 2, 1, 5); }
    }
  }
  const order = ZONES.map((_, i) => i).sort((a, b) => counts[b] - counts[a]);
  const labelScale = cell >= 20 ? 2 : 1;
  const placed = [];
  for (const zi of order) {
    if (!counts[zi]) continue;
    const z = ZONES[zi];
    const zx = px(sumX[zi] / counts[zi]);
    const zy = py(sumZ[zi] / counts[zi]);
    if (zx < VX - 100 || zx > VX + VW + 100 || zy < VY - 30 || zy > VY + VH + 30) continue;
    const tw = textWidth(z.label) * labelScale, th = 7 * labelScale;
    const bx = Math.round(zx - tw / 2), by = Math.round(zy - th / 2);
    const offsets = [[0, 0], [0, -(th + 5)], [0, th + 5], [0, -(2 * th + 10)], [0, 2 * th + 10]];
    for (const off of offsets) {
      const lx = Math.max(VX + 4, Math.min(VX + VW - 4 - tw, bx + off[0]));
      const ly = Math.max(VY + 4, Math.min(VY + VH - 4 - th, by + off[1]));
      let overlap = false;
      for (const r of placed) {
        if (lx < r[0] + r[2] + 4 && lx + tw + 4 > r[0] && ly < r[1] + r[3] + 4 && ly + th + 4 > r[1]) { overlap = true; break; }
      }
      if (overlap) continue;
      ctx.save();
      ctx.translate(lx, ly);
      ctx.scale(labelScale, labelScale);
      drawText(z.label, 0, 0, z.bgText, 1, false);
      ctx.restore();
      placed.push([lx, ly, tw, th]);
      break;
    }
  }

  // 1) owner map cellule par cellule (modèle DonjonViz)
  const owner = new Map();
  for (const r of rooms) {
    for (let dz = 0; dz < r.d; dz++) for (let dx = 0; dx < r.w; dx++) {
      owner.set((r.x + dx) + "," + (r.z + dz), r);
    }
  }
  const pathW = Math.max(1, Math.round(cell * 0.38));
  const pathBorder = cell >= 16 ? 2 : (cell >= 8 ? 1 : 0);
  const links = [];
  const seen = new Set();
  for (const [key, a] of owner) {
    const [cx, cz] = key.split(",").map(Number);
    for (const [nx, nz] of [[cx + 1, cz], [cx, cz + 1]]) {
      const b = owner.get(nx + "," + nz);
      if (!b || a === b) continue;
      const id = Math.min(rooms.indexOf(a), rooms.indexOf(b)) + "|"
               + Math.max(rooms.indexOf(a), rooms.indexOf(b)) + "|" + cx + "," + cz;
      if (seen.has(id)) continue;
      seen.add(id);
      links.push({ a, b, cx, cz, nx, nz });
    }
  }

  // rects de chemins : liaisons + carrefours des cellules de couloir
  const pathRects = [];
  for (const l of links) {
    const x1 = px(l.cx + 0.5), y1 = py(l.cz + 0.5);
    const x2 = px(l.nx + 0.5), y2 = py(l.nz + 0.5);
    const half = pathW / 2;
    if (l.cx === l.nx) {
      pathRects.push([Math.round(x1 - half), Math.round(Math.min(y1, y2) - half),
                      pathW, Math.round(Math.abs(y2 - y1) + pathW)]);
    } else {
      pathRects.push([Math.round(Math.min(x1, x2) - half), Math.round(y1 - half),
                      Math.round(Math.abs(x2 - x1) + pathW), pathW]);
    }
  }
  for (const r of rooms) {
    if (!isCorridor(r.typeKey)) continue;
    const cx = px(r.x + 0.5), cy = py(r.z + 0.5);
    pathRects.push([Math.round(cx - pathW / 2), Math.round(cy - pathW / 2), pathW, pathW]);
  }
  // liseré sombre (épaisseur adaptée au dézoom)
  if (pathBorder > 0) {
    ctx.fillStyle = "#4a3622";
    for (const [x, y, w, h] of pathRects)
      ctx.fillRect(x - pathBorder, y - pathBorder, w + pathBorder * 2, h + pathBorder * 2);
  }
  // chemin brun + grain pixel (motif global sans couture)
  ctx.fillStyle = "#8a6238";
  for (const [x, y, w, h] of pathRects) ctx.fillRect(x, y, w, h);
  function grainRect(x0, y0, x1, y1) {
    for (let yy = y0; yy < y1; yy++) {
      for (let xx = x0; xx < x1; xx++) {
        const hsh = hash2(xx, yy);
        if (hsh % 9 === 0) { ctx.fillStyle = "#a67a48"; ctx.fillRect(xx, yy, 1, 1); }
        else if (hsh % 11 === 0) { ctx.fillStyle = "#6f4d2c"; ctx.fillRect(xx, yy, 1, 1); }
      }
    }
  }
  for (const [x, y, w, h] of pathRects) grainRect(x, y, x + w, y + h);

  // prolongements vers l'inconnu : ~1/3 de case, extremite dechiree/eraflee
  function fillOriented(cx, cy, dx, dz, a0, a1, p0, p1, color) {
    ctx.fillStyle = color;
    if (a1 < a0) { const t = a0; a0 = a1; a1 = t; }
    if (dx !== 0) {
      const xa = cx + dx * a0, xb = cx + dx * a1;
      const x0 = Math.round(Math.min(xa, xb)), x1 = Math.round(Math.max(xa, xb));
      ctx.fillRect(x0, Math.round(cy) + p0, x1 - x0, p1 - p0);
    } else {
      const ya = cy + dz * a0, yb = cy + dz * a1;
      const y0 = Math.round(Math.min(ya, yb)), y1 = Math.round(Math.max(ya, yb));
      ctx.fillRect(Math.round(cx) + p0, y0, p1 - p0, y1 - y0);
    }
  }
  for (const e of EXITS) {
    if (e.level !== floor) continue;
    const cx = px(e.x + 0.5), cy = py(e.z + 0.5);
    const halfW = Math.floor(pathW / 2), left = -halfW, right = pathW - halfW;
    const boundary = cell * 0.5;
    const solidEnd = boundary + Math.max(1, cell * 0.20);
    const frayLen = Math.max(1, cell * 0.13);
    if (pathBorder > 0) {
      fillOriented(cx, cy, e.dx, e.dz, pathW / 2, solidEnd, left - pathBorder, left, "#4a3622");
      fillOriented(cx, cy, e.dx, e.dz, pathW / 2, solidEnd, right, right + pathBorder, "#4a3622");
    }
    fillOriented(cx, cy, e.dx, e.dz, 0, solidEnd, left, right, "#8a6238");
    if (e.dx !== 0) {
      const xa = cx, xb = cx + e.dx * solidEnd;
      grainRect(Math.round(Math.min(xa, xb)), Math.round(cy) + left,
                Math.round(Math.max(xa, xb)), Math.round(cy) + right);
    } else {
      const ya = cy, yb = cy + e.dz * solidEnd;
      grainRect(Math.round(cx) + left, Math.round(Math.min(ya, yb)),
                Math.round(cx) + right, Math.round(Math.max(ya, yb)));
    }
    const baseX = Math.round(cx), baseY = Math.round(cy);
    for (let p = left; p < right; p++) {
      const h = hash2(baseX + e.dx * 7 + p * 13, baseY + e.dz * 11 + p * 5);
      const centered = 1 - Math.abs((p - (left + right - 1) * 0.5) / Math.max(1, (right - left) * 0.5));
      const rand = (h & 0xFFFF) / 65535;
      const ext = Math.round(frayLen * (0.35 + 0.65 * centered) * (0.25 + 0.75 * rand));
      for (let a = 0; a < ext; a++) {
        const ph = hash2(baseX + e.dx * (a + 3) + p * 17, baseY + e.dz * (a + 5) + p * 29);
        if (a >= ext - 1 && (ph % 3) === 0) continue;
        const col = (ph % 5) === 0 ? "#a67a48" : ((ph % 7) === 0 ? "#6f4d2c" : "#8a6238");
        fillOriented(cx, cy, e.dx, e.dz, solidEnd + a, solidEnd + a + 1, p, p + 1, col);
      }
    }
    for (let i = 0; i < 4; i++) {
      const h = hash2(baseX + i * 41 + e.dx * 3, baseY + i * 67 + e.dz * 9);
      const spread = halfW - 1;
      const p = left + Math.round((((h & 0xFF) / 255) * 2 - 1) * spread);
      const along = solidEnd + frayLen * (0.45 + (i / 4) * 0.5);
      fillOriented(cx, cy, e.dx, e.dz, along, along + 1.5, p, p + 1, (i & 1) === 0 ? "#8a6238" : "#a67a48");
    }
  }

  // 2) sols des salles (blocs texturés)
  for (const r of rooms) {
    if (isCorridor(r.typeKey)) continue;
    const x = Math.round(px(r.x)), y = Math.round(py(r.z));
    const w = Math.round(r.w * cell), h = Math.round(r.d * cell);
    const st = FLOOR_STYLES[floorStyle(r.typeKey)];
    const inset = cell >= 10 ? 2 : 1;
    ctx.fillStyle = "#3f2f1c";
    ctx.fillRect(x, y, w, h);
    ctx.fillStyle = st[0];
    ctx.fillRect(x + inset, y + inset, w - inset * 2, h - inset * 2);
    if (cell >= 10) {
      ctx.fillStyle = st[1];
      ctx.fillRect(x + 2, y + 2, w - 4, 2);
      ctx.fillRect(x + 2, y + 2, 2, h - 4);
      ctx.fillStyle = st[2];
      ctx.fillRect(x + 2, y + h - 4, w - 4, 2);
      ctx.fillRect(x + w - 4, y + 2, 2, h - 4);
      // grain + planches
      for (let yy = y + 4; yy < y + h - 4; yy++) {
        for (let xx = x + 4; xx < x + w - 4; xx++) {
          const hsh = hash2(xx * 3 + 5, yy * 3 + 11);
          if (hsh % 19 === 0) { ctx.fillStyle = st[2]; ctx.fillRect(xx, yy, 1, 1); }
          else if (hsh % 23 === 0) { ctx.fillStyle = st[1]; ctx.fillRect(xx, yy, 1, 1); }
        }
      }
      if (floorStyle(r.typeKey) === "wood") {
        ctx.fillStyle = st[2];
        for (let yy = y + 8; yy < y + h - 4; yy += 8) {
          ctx.fillRect(x + 4, yy, w - 8, 1);
        }
      }
    }
  }

  // 3) emplacements + icônes : taille proportionnelle au zoom (fluide, sans saut)
  const slot = Math.max(6, Math.min(70, Math.round(cell * 0.86)));
  const iconPx = slot >= 14 ? (slot - 6) : Math.max(2, slot - 4);
  for (const r of rooms) {
    const key = iconKey(r.typeKey);
    if (!key || !IMG[key]) continue;
    const cx = px(r.x + r.w / 2), cy = py(r.z + r.d / 2);
    const sx = Math.round(cx - slot / 2), sy = Math.round(cy - slot / 2);
    ctx.fillStyle = "#1c140b";
    ctx.fillRect(sx, sy, slot, slot);
    if (slot >= 10) {
      ctx.fillStyle = "#8f7045";
      ctx.fillRect(sx + 1, sy + 1, slot - 2, 2);
      ctx.fillRect(sx + 1, sy + 1, 2, slot - 2);
      ctx.fillStyle = "#f0d3a7";
      ctx.fillRect(sx + 1, sy + slot - 3, slot - 2, 2);
      ctx.fillRect(sx + slot - 3, sy + 1, 2, slot - 2);
      ctx.fillStyle = "#c9a56e";
      ctx.fillRect(sx + 3, sy + 3, slot - 6, slot - 6);
      ctx.fillStyle = "rgba(30,22,12,0.28)";
      ctx.fillRect(sx + 4, sy + 5, slot - 8, slot - 9);
    } else {
      ctx.fillStyle = "#c9a56e";
      ctx.fillRect(sx + 1, sy + 1, slot - 2, slot - 2);
    }
    ctx.drawImage(IMG[key], Math.round(cx - iconPx / 2), Math.round(cy - iconPx / 2), iconPx, iconPx);
  }

  // 4) marqueur joueur : point + barre orientee selon le yaw
  if (player.level === floor) {
    if (!playerMarker) playerMarker = makePlayerMarker();
    const pcx = mapLay.ox + (player.x - mapLay.minX + 0.5) * cell;
    const pcy = mapLay.oy + (player.z - mapLay.minZ + 0.5) * cell;
    const markerScale = Math.max(0.28, slot / 26);
    ctx.save();
    ctx.translate(pcx, pcy);
    ctx.rotate(player.yaw);
    ctx.scale(markerScale, markerScale);
    ctx.imageSmoothingEnabled = false;
    ctx.drawImage(playerMarker, -16, -16, 32, 32);
    ctx.restore();
  }

  // contour doré sur la salle survolée
  if (hoverRoom) {
    const hx = Math.round(px(hoverRoom.x)), hy = Math.round(py(hoverRoom.z));
    const hw = Math.round(hoverRoom.w * cell), hh = Math.round(hoverRoom.d * cell);
    ctx.fillStyle = "#f0d3a7";
    ctx.fillRect(hx, hy, hw, 2); ctx.fillRect(hx, hy + hh - 2, hw, 2);
    ctx.fillRect(hx, hy, 2, hh); ctx.fillRect(hx + hw - 2, hy, 2, hh);
    ctx.fillStyle = "#c6a462";
    ctx.fillRect(hx + 2, hy + 2, hw - 4, 1); ctx.fillRect(hx + 2, hy + hh - 3, hw - 4, 1);
    ctx.fillRect(hx + 2, hy + 2, 1, hh - 4); ctx.fillRect(hx + hw - 3, hy + 2, 1, hh - 4);
  }

  // étiquettes compactes de zone au premier plan, placées hors des salles
  {
    const blocked = rooms.map(r => [Math.round(px(r.x)) - 2, Math.round(py(r.z)) - 2,
      Math.round(r.w * cell) + 4, Math.round(r.d * cell) + 4]);
    const placed = [];
    const order = ZONES.map((_, i) => i).sort((a, b) => counts[b] - counts[a]);
    const offsets = [];
    for (let dy = -140; dy <= 140; dy += 8)
      for (let dx = -180; dx <= 180; dx += 8)
        offsets.push([dx, dy, dx * dx + dy * dy]);
    offsets.sort((a, b) => a[2] - b[2]);
    for (const zi of order) {
      if (!counts[zi]) continue;
      const z = ZONES[zi];
      const tw = textWidth(z.label), tw2 = tw + 15, th = 12;
      const ax = Math.round(px(sumX[zi] / counts[zi]) - tw2 / 2);
      const ay = Math.round(py(sumZ[zi] / counts[zi]) - th / 2);
      for (const off of offsets) {
        const lx = ax + off[0], ly = ay + off[1];
        if (lx < VX + 3 || lx + tw2 > VX + VW - 14 || ly < VY + 3 || ly + th > VY + VH - 3) continue;
        let hit = blocked.some(r => lx < r[0] + r[2] && lx + tw2 > r[0] && ly < r[1] + r[3] && ly + th > r[1]);
        if (!hit) hit = placed.some(r => lx < r[0] + r[2] + 3 && lx + tw2 + 3 > r[0] && ly < r[1] + r[3] + 3 && ly + th + 3 > r[1]);
        if (hit) continue;
        // cartouche parchemin façon carte ancienne (palette du mod, coins chanfreinés)
        ctx.fillStyle = "#1f180e";
        ctx.fillRect(lx, ly, tw2, th);
        ctx.fillStyle = "#e6c48e";
        ctx.fillRect(lx + 1, ly + 1, tw2 - 2, th - 2);
        ctx.fillStyle = "#1f180e";
        ctx.fillRect(lx + 1, ly + 1, 1, 1); ctx.fillRect(lx + tw2 - 2, ly + 1, 1, 1);
        ctx.fillRect(lx + 1, ly + th - 2, 1, 1); ctx.fillRect(lx + tw2 - 2, ly + th - 2, 1, 1);
        ctx.fillStyle = "#f0d3a7";
        ctx.fillRect(lx + 2, ly + 1, tw2 - 4, 1);
        ctx.fillStyle = "#a37f4e";
        ctx.fillRect(lx + 2, ly + th - 2, tw2 - 4, 1);
        ctx.fillStyle = "#1f180e";
        ctx.fillRect(lx + 4, ly + 4, 4, 4);
        ctx.fillStyle = z.text;
        ctx.fillRect(lx + 5, ly + 5, 2, 2);
        drawText(z.label, lx + 10, ly + 2, "#3f2f1c", 1, false);
        placed.push([lx, ly, tw2, th]);
        break;
      }
    }
  }
}

// ---------- rendu : panneau ----------
function drawPanel() {
  const bg = panelPattern;
  ctx.fillStyle = bg;
  ctx.fillRect(4, 4, W - 8, H - 8);

  // étiquette ÉTAGE
  drawText("ETAGE", PX, 46, "#3f2f1c", 1, false);

  // onglets niveau
  hitTabs = [];
  let slot = 0;
  for (let lvl = 0; lvl < 2; lvl++) {
    if (!levelKnown(lvl)) continue;
    const bx = PX + slot * 94, by = 58, bw = 90, bh = 22;
    const sel = floor === lvl;
    const hov = mouse.x >= bx && mouse.x < bx + bw && mouse.y >= by && mouse.y < by + bh;
    ctx.fillStyle = "#1c140b";
    ctx.fillRect(bx, by, bw, bh);
    ctx.fillStyle = sel ? "#ecd0a0" : (hov ? "#d1ab76" : "#bf9a63");
    ctx.fillRect(bx + 1, by + 1, bw - 2, bh - 2);
    if (sel) {
      ctx.fillStyle = "#c6a462";
      ctx.fillRect(bx + 1, by + 1, bw - 2, 2);
      ctx.fillStyle = "#a37f4e";
      ctx.fillRect(bx + 1, by + bh - 3, bw - 2, 2);
    } else {
      ctx.fillStyle = "#e6c48e";
      ctx.fillRect(bx + 1, by + 1, bw - 2, 2);
      ctx.fillRect(bx + 1, by + 1, 2, bh - 2);
      ctx.fillStyle = "#8f7045";
      ctx.fillRect(bx + 1, by + bh - 3, bw - 2, 2);
      ctx.fillRect(bx + bw - 3, by + 1, 2, bh - 2);
    }
    drawTextCentered(lvl === 0 ? "NIV. I" : "NIV. II", bx + bw / 2, by + 8,
                     sel ? "#2d2413" : "#4a3622", 1, false);
    hitTabs.push({ x: bx, y: by, w: bw, h: bh, floor: lvl });
    slot++;
  }

  // section puits
  drawText("PUITS", PX, 92, "#3f2f1c", 1, false);
  ctx.fillStyle = "#8f7045";
  ctx.fillRect(PX, 103, PW - 4, 1);

  hitWells = [];
  const wells = WELLS.filter(w => w.level === floor).sort((a, b) => a.x - b.x || a.z - b.z);
  if (!wells.length) {
    drawTextCentered("AUCUN PUITS", PX + (PW - 4) / 2, 116, "#7a5a34", 1, false);
    drawTextCentered("DECOUVERT", PX + (PW - 4) / 2, 128, "#7a5a34", 1, false);
  } else {
    wells.forEach((w, i) => {
      const bx = PX, by = 110 + i * 26, bw = PW - 4, bh = 22;
      const hov = mouse.x >= bx && mouse.x < bx + bw && mouse.y >= by && mouse.y < by + bh;
      ctx.fillStyle = "#1c140b";
      ctx.fillRect(bx, by, bw, bh);
      ctx.fillStyle = "#8f7045";
      ctx.fillRect(bx + 1, by + 1, bw - 2, 2);
      ctx.fillRect(bx + 1, by + 1, 2, bh - 2);
      ctx.fillStyle = "#f0d3a7";
      ctx.fillRect(bx + 1, by + bh - 3, bw - 2, 2);
      ctx.fillRect(bx + bw - 3, by + 1, 2, bh - 2);
      ctx.fillStyle = hov ? "#e6c48e" : "#c9a56e";
      ctx.fillRect(bx + 3, by + 3, bw - 6, bh - 6);
      if (IMG.puits) ctx.drawImage(IMG.puits, bx + 6, by + 4, 16, 16);
      drawText(roomName(w.typeKey), bx + 28, by + 8, hov ? "#2d2413" : "#3f2f1c", 1, false);
      const coord = w.x + "," + w.z;
      drawText(coord, bx + bw - 8 - textWidth(coord), by + 8, "#7a5a34", 1, false);
      hitWells.push({ x: bx, y: by, w: bw, h: bh, well: w });
    });
  }

  // légende
  drawText("LEGENDE", PX, 158, "#3f2f1c", 1, false);
  ctx.fillStyle = "#8f7045";
  ctx.fillRect(PX, 169, PW - 4, 1);
  const legend = [
    ["#d9b77c", "SALLE"],
    ["#8a6238", "COULOIR"],
    ["#2f7fa8", "PUITS"],
    ["#241f17", "INEXPLORE"],
  ];
  legend.forEach((row, i) => {
    const ly = 176 + i * 14;
    ctx.fillStyle = "#3f2f1c";
    ctx.fillRect(PX, ly, 12, 12);
    ctx.fillStyle = row[0];
    ctx.fillRect(PX + 2, ly + 2, 8, 8);
    drawText(row[1], PX + 18, ly + 3, "#3f2f1c", 1, false);
  });

  // commandes
  drawText("COMMANDES", PX, 252, "#3f2f1c", 1, false);
  ctx.fillStyle = "#8f7045";
  ctx.fillRect(PX, 263, PW - 4, 1);
  const cmds = [
    "Q / E : TOURNER",
    "MOLETTE : ZOOM",
    "GLISSER : DEPLACER",
    "DOUBLE-CLIC : CENTRER",
  ];
  cmds.forEach((line, i) => drawText(line, PX, 272 + i * 13, "#5c4026", 1, false));

  // encart position
  const bx = PX, by = 336, bw = PW - 4, bh = 46;
  ctx.fillStyle = "#1c140b";
  ctx.fillRect(bx, by, bw, bh);
  ctx.fillStyle = "#8f7045";
  ctx.fillRect(bx + 1, by + 1, bw - 2, 2);
  ctx.fillRect(bx + 1, by + 1, 2, bh - 2);
  ctx.fillStyle = "#f0d3a7";
  ctx.fillRect(bx + 1, by + bh - 3, bw - 2, 2);
  ctx.fillRect(bx + bw - 3, by + 1, 2, bh - 2);
  ctx.fillStyle = "#c9a56e";
  ctx.fillRect(bx + 3, by + 3, bw - 6, bh - 6);
  drawText("POSITION", bx + 9, by + 8, "#7a5a34", 1, false);
  drawText("X " + player.x + "  Z " + player.z, bx + 9, by + 20, "#2d2413", 1, false);
  drawText(floor === 0 ? "NIVEAU I" : "NIVEAU II", bx + 9, by + 31, "#2d2413", 1, false);
}

// ---------- infobulle ----------
function drawTooltip() {
  let title = null, sub = null;
  if (hoverWell) {
    title = roomName(hoverWell.typeKey);
    sub = "CLIC : VOYAGER";
  } else if (hoverRoom) {
    title = roomName(hoverRoom.typeKey);
    sub = hoverRoom.w + "X" + hoverRoom.d + " CASES";
  }
  if (!title) return;
  const tw = Math.max(textWidth(title), sub ? textWidth(sub) : 0);
  const bw = tw + 14, bh = sub ? 28 : 18;
  let bx = Math.round(mouse.x + 10), by = Math.round(mouse.y - bh - 6);
  bx = Math.max(VX + 2, Math.min(VX + VW - bw - 2, bx));
  by = Math.max(VY + 2, Math.min(VY + VH - bh - 2, by));
  ctx.fillStyle = "rgba(12,9,5,0.96)";
  ctx.fillRect(bx, by, bw, bh);
  ctx.fillStyle = "#2d2413";
  ctx.fillRect(bx, by, bw, 1); ctx.fillRect(bx, by + bh - 1, bw, 1);
  ctx.fillRect(bx, by, 1, bh); ctx.fillRect(bx + bw - 1, by, 1, bh);
  ctx.fillStyle = "#c6a462";
  ctx.fillRect(bx + 1, by + 1, bw - 2, 1);
  ctx.fillRect(bx + 1, by + bh - 2, bw - 2, 1);
  ctx.fillRect(bx + 1, by + 1, 1, bh - 2);
  ctx.fillRect(bx + bw - 2, by + 1, 1, bh - 2);
  drawText(title, bx + 7, by + 6, "#f5ebd2", 1, true);
  if (sub) drawText(sub, bx + 7, by + 16, "#c6a462", 1, false);
}

// ---------- rendu principal ----------
function render() {
  if (pending > 0) return;
  ctx.imageSmoothingEnabled = false;
  ctx.clearRect(0, 0, W, H);
  if (!panelPattern) panelPattern = makePanelPattern();

  // cadre de fenêtre biseauté
  ctx.fillStyle = "#140f08";
  ctx.fillRect(0, 0, W, H);
  ctx.fillStyle = "#f0d3a7";
  ctx.fillRect(2, 2, W - 4, 2);
  ctx.fillRect(2, 2, 2, H - 4);
  ctx.fillStyle = "#a37f4e";
  ctx.fillRect(2, H - 6, W - 4, 4);
  ctx.fillRect(W - 6, 2, 4, H - 4);

  drawPanel();
  // le panneau recouvre le haut : on redessine l'en-tête par-dessus le fond
  ctx.fillStyle = "#362a1a";
  ctx.fillRect(4, 4, W - 8, 32);
  ctx.fillStyle = "#6d5733";
  ctx.fillRect(4, 4, W - 8, 2);
  ctx.fillStyle = "#1f180e";
  ctx.fillRect(4, 34, W - 8, 2);
  drawTextCentered("CARTE DU DONJON", W / 2, 11, "#f0d3a7", 2, true);
  // bouton fermer
  ctx.fillStyle = "#1c140b";
  ctx.fillRect(W - 30, 9, 20, 20);
  ctx.fillStyle = "#b33527";
  ctx.fillRect(W - 29, 10, 18, 18);
  ctx.fillStyle = "#d55a4b";
  ctx.fillRect(W - 29, 10, 18, 2);
  ctx.fillRect(W - 29, 10, 2, 18);
  ctx.fillStyle = "#7a2018";
  ctx.fillRect(W - 29, 26, 18, 2);
  ctx.fillRect(W - 13, 10, 2, 18);
  ctx.fillStyle = "#f5ebd2";
  for (let i = 0; i < 9; i++) {
    ctx.fillRect(W - 23 + i, 15 + i, 2, 2);
    ctx.fillRect(W - 15 - i, 15 + i, 2, 2);
  }

  // viewport de carte : slot creusé
  ctx.fillStyle = "#1c140b";
  ctx.fillRect(VX - 3, VY - 3, VW + 6, VH + 6);
  ctx.fillStyle = "#8f7045";
  ctx.fillRect(VX - 2, VY - 2, VW + 4, 2);
  ctx.fillRect(VX - 2, VY - 2, 2, VH + 4);
  ctx.fillStyle = "#f0d3a7";
  ctx.fillRect(VX - 2, VY + VH - 2, VW + 4, 2);
  ctx.fillRect(VX + VW - 2, VY - 2, 2, VH + 4);
  ctx.fillStyle = "#241f17";
  ctx.fillRect(VX, VY, VW, VH);

  if (!fogTile) fogTile = makeFogTile();
  ctx.save();
  ctx.beginPath();
  ctx.rect(VX, VY, VW, VH);
  ctx.clip();
  for (let fy = VY; fy < VY + VH; fy += 48) {
    for (let fx = VX; fx < VX + VW; fx += 48) ctx.drawImage(fogTile, fx, fy);
  }
  const mapLay = layout();
  drawFloor(mapLay, roomsOnFloor(floor));
  // ombre interne du cadre
  ctx.fillStyle = "rgba(12,9,5,0.55)";
  ctx.fillRect(VX, VY, VW, 2);
  ctx.fillRect(VX, VY, 2, VH);
  ctx.restore();

  // barre de zoom verticale : curseur perpendiculaire + valeur "x px"
  {
    const cx = VX + VW - 11, y0 = VY + 10, y1 = VY + VH - 12;
    ctx.fillStyle = "#1c140b";
    ctx.fillRect(cx - 4, y0 - 2, 8, y1 - y0 + 4);
    ctx.fillStyle = "#241f17";
    ctx.fillRect(cx - 2, y0, 4, y1 - y0);
    ctx.fillStyle = "#8f7045";
    ctx.fillRect(cx - 2, y0, 1, y1 - y0);
    ctx.fillRect(cx - 5, y0 - 2, 12, 2);
    ctx.fillRect(cx - 5, y1, 12, 2);
    const t = Math.max(0, Math.min(1, (mapLay.cell - MIN_CELL) / (MAX_CELL - MIN_CELL)));
    const cy = Math.round(y0 + (1 - t) * (y1 - y0));
    const label = Math.round(mapLay.cell) + " px";
    const tw = textWidth(label);
    const lx = cx - 11 - tw - 4;
    const ly = Math.max(VY + 1, Math.min(VY + VH - 13, cy - 6));
    ctx.fillStyle = "rgba(12,9,5,0.67)";
    ctx.fillRect(lx, ly, tw + 6, 12);
    drawText(label, lx + 3, ly + 2, "#f0d3a7", 1, false);
    ctx.fillStyle = "#1c140b";
    ctx.fillRect(cx - 7, cy - 4, 15, 8);
    ctx.fillStyle = "#c6a462";
    ctx.fillRect(cx - 6, cy - 3, 13, 6);
    ctx.fillStyle = "#f0d3a7";
    ctx.fillRect(cx - 6, cy - 3, 13, 2);
    ctx.fillStyle = "#8f7045";
    ctx.fillRect(cx - 6, cy + 2, 13, 1);
  }

  // survol d'un puits sur la carte
  hoverWell = null;
  if (hoverRoom && isWell(hoverRoom)) {
    const w = WELLS.find(w => w.level === hoverRoom.level && w.x === hoverRoom.x && w.z === hoverRoom.z);
    if (w) hoverWell = w;
  }

  // curseur contextuel
  let point = false;
  for (const t of hitTabs) if (mouse.x >= t.x && mouse.x < t.x + t.w && mouse.y >= t.y && mouse.y < t.y + t.h) point = true;
  for (const h of hitWells) if (mouse.x >= h.x && mouse.x < h.x + h.w && mouse.y >= h.y && mouse.y < h.y + h.h) point = true;
  if (hoverWell) point = true;
  canvas.classList.toggle("point", point && !dragging);
  canvas.classList.toggle("pan", dragging);

  drawTooltip();
}

// ---------- interactions ----------
function logical(ev) {
  const r = canvas.getBoundingClientRect();
  return {
    x: (ev.clientX - r.left) * (W / r.width),
    y: (ev.clientY - r.top) * (H / r.height),
  };
}

canvas.addEventListener("mousemove", (ev) => {
  const p = logical(ev);
  if (draggingZoom) {
    applySlider(p.y); mouse = p; render(); return;
  }
  if (dragging) {
    panX += p.x - dragX;
    panY += p.y - dragY;
    panX = Math.max(-VW * 2, Math.min(VW * 2, panX));
    panY = Math.max(-VH * 2, Math.min(VH * 2, panY));
    dragX = p.x; dragY = p.y;
  }
  mouse = p;
  render();
});

canvas.addEventListener("mousedown", (ev) => {
  const p = logical(ev);
  mouse = p;
  for (const t of hitTabs) {
    if (p.x >= t.x && p.x < t.x + t.w && p.y >= t.y && p.y < t.y + t.h) {
      floor = t.floor; zoom = 1; panX = 0; panY = 0; render(); return;
    }
  }
  for (const h of hitWells) {
    if (p.x >= h.x && p.x < h.x + h.w && p.y >= h.y && p.y < h.y + h.h) {
      travel(h.well); return;
    }
  }
  if (hoverWell) { travel(hoverWell); return; }
  if (p.x >= VX + VW - 22 && p.x <= VX + VW - 2 && p.y >= VY + 4 && p.y <= VY + VH - 6) {
    draggingZoom = true; applySlider(p.y); render(); return;
  }
  if (p.x >= VX && p.x < VX + VW && p.y >= VY && p.y < VY + VH) {
    dragging = true;
    dragX = p.x; dragY = p.y;
    render();
  }
});

window.addEventListener("mouseup", () => {
  if (dragging || draggingZoom) { dragging = false; draggingZoom = false; render(); }
});

function applySlider(my) {
  const y0 = VY + 10, y1 = VY + VH - 12;
  const t = Math.max(0, Math.min(1, 1 - (my - y0) / (y1 - y0)));
  const targetCell = MIN_CELL + t * (MAX_CELL - MIN_CELL);
  const base = layout().base;
  zoom = targetCell / base;
}

canvas.addEventListener("wheel", (ev) => {
  const p = logical(ev);
  if (p.x < VX || p.x >= VX + VW || p.y < VY || p.y >= VY + VH) return;
  ev.preventDefault();
  const before = layout();
  const gx = (p.x - before.ox) / before.cell;
  const gz = (p.y - before.oy) / before.cell;
  const factor = ev.deltaY < 0 ? 1.15 : 1 / 1.15;
  const minZoom = MIN_CELL / before.base, maxZoom = MAX_CELL / before.base;
  zoom = Math.max(minZoom, Math.min(maxZoom, zoom * factor));
  const after = layout();
  panX += p.x - (after.ox + gx * after.cell);
  panY += p.y - (after.oy + gz * after.cell);
  mouse = p;
  render();
}, { passive: false });

canvas.addEventListener("dblclick", () => {
  zoom = 1; panX = 0; panY = 0;
  render();
});

canvas.addEventListener("mouseleave", () => {
  mouse = { x: -1, y: -1 };
  render();
});

window.addEventListener("keydown", (ev) => {
  if (ev.repeat) return;
  if (ev.key === "q" || ev.key === "Q" || ev.key === "ArrowLeft") {
    player.yaw -= Math.PI / 8;
    render();
  } else if (ev.key === "e" || ev.key === "E" || ev.key === "ArrowRight") {
    player.yaw += Math.PI / 8;
    render();
  }
});

function travel(w) {
  player = { x: w.x, z: w.z, level: w.level };
  floor = w.level;
  zoom = 1; panX = 0; panY = 0;
  render();
}

render();
</script>
</body>
</html>
"""


def main():
    icons = load_icons()
    html = (TEMPLATE
            .replace("__ICONS__", json.dumps(icons))
            .replace("__PALETTE__", json.dumps(PALETTE))
            .replace("__ROOMS__", json.dumps(ROOMS))
            .replace("__WELLS__", json.dumps(WELLS))
            .replace("__EXITS__", json.dumps(EXITS))
            .replace("__NAMES__", json.dumps(ROOM_NAMES, ensure_ascii=False))
            .replace("__FONT__", json.dumps(FONT)))
    with open(OUT, "w", encoding="utf-8") as f:
        f.write(html)
    print("Maquette générée :", os.path.relpath(OUT, BASE), f"({len(html) // 1024} Ko)")


if __name__ == "__main__":
    main()
