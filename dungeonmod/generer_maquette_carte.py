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
# Données de démonstration : salles réellement découvertes, couloirs inclus
# x, z, w, d, level, typeKey  (une entrée = une salle / un composite)
# ---------------------------------------------------------------------------
ROOMS = [
    # Étage 0 : Départ -> Taverne -> Puits -> Camp central -> Garde-manger
    {"x": 2, "z": 5, "w": 1, "d": 1, "level": 0, "typeKey": "D"},
    {"x": 3, "z": 5, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 4, "z": 5, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 5, "z": 5, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 6, "z": 4, "w": 2, "d": 2, "level": 0, "typeKey": "T1"},
    {"x": 8, "z": 5, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 9, "z": 5, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 10, "z": 5, "w": 1, "d": 1, "level": 0, "typeKey": "puit"},
    {"x": 10, "z": 6, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 10, "z": 7, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 9, "z": 7, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 7, "z": 7, "w": 2, "d": 2, "level": 0, "typeKey": "CC1"},
    {"x": 7, "z": 9, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 6, "z": 9, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 5, "z": 9, "w": 1, "d": 1, "level": 0, "typeKey": "GardeManger"},
    {"x": 10, "z": 8, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 10, "z": 9, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 11, "z": 9, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 12, "z": 9, "w": 1, "d": 1, "level": 0, "typeKey": "Fontaine"},
    {"x": 9, "z": 9, "w": 1, "d": 1, "level": 0, "typeKey": "Statue"},
    {"x": 11, "z": 7, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 12, "z": 7, "w": 1, "d": 1, "level": 0, "typeKey": "C1"},
    {"x": 13, "z": 7, "w": 1, "d": 1, "level": 0, "typeKey": "MarchandNoir"},
    # Étage 1 : Puits -> Arbre -> Monstre -> Miniboss
    {"x": 3, "z": 3, "w": 1, "d": 1, "level": 1, "typeKey": "puit"},
    {"x": 4, "z": 3, "w": 1, "d": 1, "level": 1, "typeKey": "C1"},
    {"x": 5, "z": 3, "w": 1, "d": 1, "level": 1, "typeKey": "C1"},
    {"x": 6, "z": 2, "w": 2, "d": 2, "level": 1, "typeKey": "Arbre"},
    {"x": 8, "z": 3, "w": 1, "d": 1, "level": 1, "typeKey": "C1"},
    {"x": 9, "z": 3, "w": 1, "d": 1, "level": 1, "typeKey": "M1"},
    {"x": 9, "z": 4, "w": 1, "d": 1, "level": 1, "typeKey": "C1"},
    {"x": 9, "z": 5, "w": 1, "d": 1, "level": 1, "typeKey": "M5"},
    {"x": 10, "z": 5, "w": 1, "d": 1, "level": 1, "typeKey": "Statue"},
]

ROOM_NAMES = {
    "D": "DEPART", "C1": "COULOIR", "T1": "TAVERNE", "puit": "PUITS",
    "PuitDJ": "PUITS DU DONJON", "PuitG": "PUITS GOBELIN",
    "CC1": "CAMP CENTRAL", "GardeManger": "GARDE-MANGER",
    "Fontaine": "FONTAINE", "Statue": "STATUE",
    "MarchandNoir": "MARCHE NOIR", "Arbre": "ARBRE",
    "M1": "MONSTRE", "M5": "MINIBOSS GOBELIN", "Fin1": "SALLE FINALE",
    "Loot1": "COFFRE", "TresorG": "TRESOR", "PrisonC1": "PRISON CENTRALE",
    "Ca1": "CAMPEMENT", "Int1": "INTENDANT", "Chapelle1": "CHAPELLE",
    "Crypte1": "CRYPTE", "Temple": "TEMPLE", "Bib1": "BIBLIOTHEQUE",
    "Jardin": "JARDIN", "Centrale": "CENTRALE", "MG1": "MAISON GOBELINE",
    "ArmG": "ARMURERIE", "Ogre": "CYCLOPE", "Orc": "ORC",
}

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
    box-shadow: 0 12px 40px rgba(0,0,0,.6); cursor: default; }
  canvas.pan { cursor: grabbing; }
  canvas.point { cursor: pointer; }
</style>
</head>
<body>
<div class="wrap"><canvas id="map" width="640" height="400"></canvas></div>
<script>
const ICONS = __ICONS__;
const PALETTE = __PALETTE__;
const ROOMS = __ROOMS__;
const WELLS = __WELLS__;
const NAMES = __NAMES__;
const FONT = __FONT__;

const W = 640, H = 400;
const VX = 12, VY = 36, VW = 416, VH = 352;          // viewport de la carte
const PX = 438, PW = 192;                              // panneau latéral
const GLYPH = {};
for (const [ch, rows] of Object.entries(FONT)) GLYPH[ch] = rows.split("/");

const canvas = document.getElementById("map");
const ctx = canvas.getContext("2d");
ctx.imageSmoothingEnabled = false;

// ---------- préchargement des icônes ----------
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
let player = { x: 2, z: 5, level: 0 };
let zoom = 1, panX = 0, panY = 0;
let dragging = false, dragX = 0, dragY = 0;
let mouse = { x: -1, y: -1 };
let hitRooms = [], hitWells = [], hitTabs = [];
let hoverRoom = null, hoverWell = null;

// ---------- texte pixel ----------
function normalize(s) {
  return s.normalize("NFD").replace(/[\u0300-\u036f]/g, "").toUpperCase();
}
function textWidth(s, scale = 1) {
  return normalize(s).length * 6 * scale - scale;
}
function drawText(s, x, y, color, scale = 1, shadow = true) {
  const str = normalize(s);
  if (shadow) drawTextRaw(str, x + scale, y + scale, "rgba(0,0,0,0.55)", scale);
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

// ---------- helpers données ----------
function roomsOnFloor(level) {
  return ROOMS.filter(r => r.level === level);
}
function levelKnown(level) { return roomsOnFloor(level).length > 0; }
function roomName(rt) { return NAMES[rt] || rt; }
function isCorridor(rt) { return rt === "C1" || rt === "I2" || rt === "I3" || rt === "I4"; }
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
  const fit = Math.min((VW - 28) / gridW, (VH - 28) / gridH);
  const base = Math.max(16, Math.min(30, fit));
  const cell = Math.round(base * zoom * 4) / 4;
  const contentW = gridW * cell, contentH = gridH * cell;
  let ox, oy;
  if (contentW > VW - 20) {
    ox = VX + VW / 2 - (player.x - b.minX + 0.5) * cell + panX;
  } else {
    ox = VX + VW / 2 - contentW / 2 + panX;
  }
  if (contentH > VH - 20) {
    oy = VY + VH / 2 - (player.z - b.minZ + 0.5) * cell + panY;
  } else {
    oy = VY + VH / 2 - contentH / 2 + panY;
  }
  return { ...b, gridW, gridH, cell, ox, oy };
}

// ---------- rendu : brume ----------
let fogTile = null;
function makeFogTile() {
  const t = document.createElement("canvas");
  t.width = 64; t.height = 64;
  const c = t.getContext("2d");
  c.fillStyle = "#2a231a";
  c.fillRect(0, 0, 64, 64);
  const cols = ["#332b21", "#241f17", "#221c14"];
  let seed = 1337;
  const rnd = () => { seed = (seed * 1664525 + 1013904223) >>> 0; return seed; };
  for (let i = 0; i < 520; i++) {
    const x = rnd() % 64, y = rnd() % 64;
    c.fillStyle = cols[rnd() % cols.length];
    c.fillRect(x, y, 1 + (rnd() % 2), 1);
  }
  return t;
}

// ---------- rendu : carte ----------
function drawFloor(mapLay, rooms) {
  const cell = mapLay.cell;
  const px = (gx) => mapLay.ox + (gx - mapLay.minX) * cell;
  const py = (gz) => mapLay.oy + (gz - mapLay.minZ) * cell;

  // 1) liaisons entre cellules adjacentes (owner map, modèle DonjonViz)
  const owner = new Map();
  for (const r of rooms) {
    for (let dz = 0; dz < r.d; dz++) for (let dx = 0; dx < r.w; dx++) {
      owner.set((r.x + dx) + "," + (r.z + dz), r);
    }
  }
  const pathW = Math.max(6, Math.round(cell * 0.34));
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
  // passe 1 : liseré sombre, passe 2 : chemin brun (aucune couture)
  for (const pass of [0, 1]) {
    for (const l of links) {
      const x1 = px(l.cx + 0.5), y1 = py(l.cz + 0.5);
      const x2 = px(l.nx + 0.5), y2 = py(l.nz + 0.5);
      const ext = pass === 0 ? pathW / 2 + 1 : pathW / 2;
      ctx.fillStyle = pass === 0 ? "#4a3622" : "#8a6238";
      if (l.cx === l.nx) {
        const x = Math.round(x1 - ext), y = Math.round(Math.min(y1, y2) - ext);
        ctx.fillRect(x, y, Math.round(ext * 2), Math.round(Math.abs(y2 - y1) + ext * 2));
      } else {
        const x = Math.round(Math.min(x1, x2) - ext), y = Math.round(y1 - ext);
        ctx.fillRect(x, y, Math.round(Math.abs(x2 - x1) + ext * 2), Math.round(ext * 2));
      }
    }
  }
  // carrefour : petit bloc à chaque cellule de couloir découverte
  for (const r of rooms) {
    if (!isCorridor(r.typeKey)) continue;
    const cx = px(r.x + 0.5), cy = py(r.z + 0.5);
    const half = pathW / 2;
    ctx.fillStyle = "#4a3622";
    ctx.fillRect(Math.round(cx - half - 1), Math.round(cy - half - 1), pathW + 2, pathW + 2);
    ctx.fillStyle = "#8a6238";
    ctx.fillRect(Math.round(cx - half), Math.round(cy - half), pathW, pathW);
  }

  // 2) sols des salles (blocs parchemin à bord net)
  for (const r of rooms) {
    if (isCorridor(r.typeKey)) continue;
    const x = Math.round(px(r.x)), y = Math.round(py(r.z));
    const w = Math.round(r.w * cell), h = Math.round(r.d * cell);
    ctx.fillStyle = "#c9a56e";
    ctx.fillRect(x, y, w, h);
    ctx.fillStyle = "#e6c48e";
    ctx.fillRect(x + 2, y + 2, w - 4, h - 4);
    // biseau lumière / ombre façon bloc
    ctx.fillStyle = "#f0d3a7";
    ctx.fillRect(x + 2, y + 2, w - 4, 2);
    ctx.fillRect(x + 2, y + 2, 2, h - 4);
    ctx.fillStyle = "#d1ab76";
    ctx.fillRect(x + 2, y + h - 4, w - 4, 2);
    ctx.fillRect(x + w - 4, y + 2, 2, h - 4);
    // mouchetures 8px déterministes (pixel, pas de dégradé)
    ctx.fillStyle = "#dcb983";
    for (let ty = y + 6; ty < y + h - 6; ty += 8) {
      for (let tx = x + 6; tx < x + w - 6; tx += 8) {
        const hsh = ((tx * 73856093) ^ (ty * 19349663)) & 7;
        if (hsh === 0) {
          ctx.fillRect(tx, ty, 2, 2);
        }
      }
    }
  }

  // 3) icônes 16x16 posées directement sur la carte (sans badge)
  for (const r of rooms) {
    const key = iconKey(r.typeKey);
    if (!key || !IMG[key]) continue;
    const cx = px(r.x + r.w / 2), cy = py(r.z + r.d / 2);
    const ix = Math.round(cx - 8), iy = Math.round(cy - 8);
    ctx.fillStyle = "rgba(30,22,12,0.35)";
    ctx.fillRect(ix + 1, iy + 2, 15, 14);
    ctx.drawImage(IMG[key], ix, iy, 16, 16);
  }

  // 4) marqueur joueur : flèche blanche à contour noir (carte Minecraft)
  if (player.level === floor) {
    const pcx = Math.round(px(player.x + 0.5));
    const pcy = Math.round(py(player.z + 0.5));
    const arrow = [
      ".....k.....",
      "....kWk....",
      "....kWk....",
      "...kWWWk...",
      "...kWWWk...",
      "..kWWWWWk..",
      "..kWkWWWk..",
      ".kWWkWWWk..",
      ".kWk.kWWk..",
      "kkk..kWWk..",
      "......kkk..",
    ];
    const ox = pcx - 5, oy = pcy - 5;
    ctx.fillStyle = "rgba(0,0,0,0.4)";
    ctx.fillRect(ox + 1, oy + 2, 11, 9);
    for (let yy = 0; yy < arrow.length; yy++) {
      for (let xx = 0; xx < arrow[yy].length; xx++) {
        const ch = arrow[yy][xx];
        if (ch === ".") continue;
        ctx.fillStyle = ch === "k" ? "#17110a" : "#f5f5f5";
        ctx.fillRect(ox + xx, oy + yy, 1, 1);
      }
    }
  }

  // zones cliquables / survol
  hitRooms = [];
  for (const r of rooms) {
    const x = px(r.x), y = py(r.z), w = r.w * cell, h = r.d * cell;
    if (mouse.x >= x && mouse.x < x + w && mouse.y >= y && mouse.y < y + h) {
      hoverRoom = r;
    }
    if (iconKey(r.typeKey) || r.w > 1 || r.d > 1) {
      hitRooms.push({ x, y, w, h, room: r });
    }
  }
}

// ---------- rendu : panneau ----------
function drawPanel() {
  // en-tête
  ctx.fillStyle = "#362a1a";
  ctx.fillRect(4, 4, W - 8, 26);
  ctx.fillStyle = "#7b6345";
  ctx.fillRect(4, 4, W - 8, 2);
  ctx.fillStyle = "#1f180e";
  ctx.fillRect(4, 28, W - 8, 2);
  drawTextCentered("CARTE DU DONJON", W / 2, 12, "#f0d3a7", 1, true);

  // bouton fermer biseauté
  ctx.fillStyle = "#1c140b";
  ctx.fillRect(W - 26, 8, 18, 18);
  ctx.fillStyle = "#b33527";
  ctx.fillRect(W - 25, 9, 16, 16);
  ctx.fillStyle = "#d55a4b";
  ctx.fillRect(W - 25, 9, 16, 2);
  ctx.fillRect(W - 25, 9, 2, 16);
  ctx.fillStyle = "#7a2018";
  ctx.fillRect(W - 25, 23, 16, 2);
  ctx.fillRect(W - 11, 9, 2, 16);
  const xc = W - 19, yc = 15;
  ctx.fillStyle = "#f5ebd2";
  for (let i = 0; i < 9; i++) {
    ctx.fillRect(xc + i, yc + i, 2, 2);
    ctx.fillRect(xc + 8 - i, yc + i, 2, 2);
  }

  // étiquette ÉTAGE
  drawText("ETAGE", PX, 40, "#5c4026", 1, false);

  // onglets niveau (niv. II caché tant qu'aucune salle de l'étage n'est découverte)
  hitTabs = [];
  let slot = 0;
  for (let lvl = 0; lvl < 2; lvl++) {
    if (!levelKnown(lvl)) continue;
    const bx = PX + slot * 96, by = 52, bw = 90, bh = 20;
    const sel = floor === lvl;
    const hov = mouse.x >= bx && mouse.x < bx + bw && mouse.y >= by && mouse.y < by + bh;
    ctx.fillStyle = "#1c140b";
    ctx.fillRect(bx, by, bw, bh);
    ctx.fillStyle = sel ? "#b8915a" : (hov ? "#e6c48e" : "#d1ab76");
    ctx.fillRect(bx + 1, by + 1, bw - 2, bh - 2);
    if (sel) {
      ctx.fillStyle = "#8f7045";
      ctx.fillRect(bx + 1, by + 1, bw - 2, 2);
      ctx.fillRect(bx + 1, by + 1, 2, bh - 2);
      ctx.fillStyle = "#f0d3a7";
      ctx.fillRect(bx + 1, by + bh - 3, bw - 2, 2);
      ctx.fillRect(bx + bw - 3, by + 1, 2, bh - 2);
    } else {
      ctx.fillStyle = "#f0d3a7";
      ctx.fillRect(bx + 1, by + 1, bw - 2, 2);
      ctx.fillRect(bx + 1, by + 1, 2, bh - 2);
      ctx.fillStyle = "#8f7045";
      ctx.fillRect(bx + 1, by + bh - 3, bw - 2, 2);
      ctx.fillRect(bx + bw - 3, by + 1, 2, bh - 2);
    }
    drawTextCentered(lvl === 0 ? "NIV. I" : "NIV. II", bx + bw / 2, by + 7,
                     sel ? "#2d2413" : "#5c4026", 1, false);
    hitTabs.push({ x: bx, y: by, w: bw, h: bh, floor: lvl });
    slot++;
  }

  // section puits
  drawText("PUITS", PX, 86, "#5c4026", 1, false);
  ctx.fillStyle = "#8f7045";
  ctx.fillRect(PX, 98, PW - 4, 1);

  hitWells = [];
  const wells = WELLS.filter(w => w.level === floor).sort((a, b) => a.x - b.x || a.z - b.z);
  if (!wells.length) {
    drawTextCentered("AUCUN PUITS", PX + (PW - 4) / 2, 112, "#7a5a34", 1, false);
    drawTextCentered("DECOUVERT", PX + (PW - 4) / 2, 124, "#7a5a34", 1, false);
  } else {
    wells.forEach((w, i) => {
      const bx = PX, by = 106 + i * 26, bw = PW - 4, bh = 22;
      const hov = mouse.x >= bx && mouse.x < bx + bw && mouse.y >= by && mouse.y < by + bh;
      // emplacement creusé (slot Minecraft inversé)
      ctx.fillStyle = hov ? "#c9a56e" : "#bf9a63";
      ctx.fillRect(bx, by, bw, bh);
      ctx.fillStyle = "#8f7045";
      ctx.fillRect(bx, by, bw, 2);
      ctx.fillRect(bx, by, 2, bh);
      ctx.fillStyle = "#f0d3a7";
      ctx.fillRect(bx, by + bh - 2, bw, 2);
      ctx.fillRect(bx + bw - 2, by, 2, bh);
      if (IMG.puits) ctx.drawImage(IMG.puits, bx + 4, by + 3, 16, 16);
      drawText(roomName(w.typeKey), bx + 26, by + 8, hov ? "#f5ebd2" : "#2d2413", 1, false);
      hitWells.push({ x: bx, y: by, w: bw, h: bh, well: w });
    });
  }

  // aide discrète en bas du panneau
  drawText("MOLETTE : ZOOM", PX, 340, "#7a5a34", 1, false);
  drawText("GLISSER : DEPLACER", PX, 352, "#7a5a34", 1, false);
  drawText("CLIC PUITS : VOYAGER", PX, 364, "#7a5a34", 1, false);
}

// ---------- infobulle Minecraft ----------
function drawTooltip() {
  let title = null, sub = null;
  if (hoverWell) {
    title = roomName(hoverWell.typeKey);
    sub = "CLIC : VOYAGER";
  } else if (hoverRoom) {
    title = roomName(hoverRoom.typeKey);
    const r = hoverRoom;
    sub = r.w + "X" + r.d + " CASES";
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

  // fond de fenêtre (parchemin biseauté)
  ctx.fillStyle = "#1c140b";
  ctx.fillRect(0, 0, W, H);
  ctx.fillStyle = "#f0d3a7";
  ctx.fillRect(2, 2, W - 4, H - 4);
  ctx.fillStyle = "#e6c48e";
  ctx.fillRect(4, 4, W - 8, H - 8);
  ctx.fillStyle = "#a37f4e";
  ctx.fillRect(2, H - 6, W - 4, 4);
  ctx.fillRect(W - 6, 2, 4, H - 4);

  // viewport de carte : slot creusé
  ctx.fillStyle = "#1c140b";
  ctx.fillRect(VX - 2, VY - 2, VW + 4, VH + 4);
  ctx.fillStyle = "#8f7045";
  ctx.fillRect(VX - 1, VY - 1, VW + 2, 2);
  ctx.fillRect(VX - 1, VY - 1, 2, VH + 2);
  ctx.fillStyle = "#f0d3a7";
  ctx.fillRect(VX - 1, VY + VH - 1, VW + 2, 2);
  ctx.fillRect(VX + VW - 1, VY - 1, 2, VH + 2);
  ctx.fillStyle = "#2a231a";
  ctx.fillRect(VX, VY, VW, VH);

  // brume en motif pixel
  if (!fogTile) fogTile = makeFogTile();
  for (let fy = VY; fy < VY + VH; fy += 64) {
    for (let fx = VX; fx < VX + VW; fx += 64) {
      ctx.save();
      ctx.beginPath();
      ctx.rect(VX, VY, VW, VH);
      ctx.clip();
      ctx.drawImage(fogTile, fx, fy);
      ctx.restore();
    }
  }

  // contenu de la carte, découpé au viewport
  hoverRoom = null;
  hoverWell = null;
  hitRooms = [];
  ctx.save();
  ctx.beginPath();
  ctx.rect(VX, VY, VW, VH);
  ctx.clip();
  const mapLay = layout();
  drawFloor(mapLay, roomsOnFloor(floor));
  ctx.restore();

  // survol d'un puits sur la carte
  if (hoverRoom && isWell(hoverRoom)) {
    const w = WELLS.find(w => w.level === hoverRoom.level && w.x === hoverRoom.x && w.z === hoverRoom.z);
    if (w) hoverWell = w;
  }

  drawPanel();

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
      floor = t.floor; panX = 0; panY = 0; render(); return;
    }
  }
  for (const h of hitWells) {
    if (p.x >= h.x && p.x < h.x + h.w && p.y >= h.y && p.y < h.y + h.h) {
      travel(h.well); return;
    }
  }
  if (hoverWell) { travel(hoverWell); return; }
  if (p.x >= VX && p.x < VX + VW && p.y >= VY && p.y < VY + VH) {
    dragging = true;
    dragX = p.x; dragY = p.y;
    render();
  }
});

window.addEventListener("mouseup", () => {
  if (dragging) { dragging = false; render(); }
});

canvas.addEventListener("wheel", (ev) => {
  const p = logical(ev);
  if (p.x < VX || p.x >= VX + VW || p.y < VY || p.y >= VY + VH) return;
  ev.preventDefault();
  const before = layout();
  const gx = (p.x - before.ox) / before.cell;
  const gz = (p.y - before.oy) / before.cell;
  const factor = ev.deltaY < 0 ? 1.15 : 1 / 1.15;
  zoom = Math.max(0.55, Math.min(5.0, zoom * factor));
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

function travel(w) {
  player = { x: w.x, z: w.z, level: w.level };
  floor = w.level;
  panX = 0; panY = 0;
  render();
}

render();
</script>
</body>
</html>
"""


def main():
    icons = {k: icon_png_data_url(v) for k, v in ICONS.items()}
    html = (TEMPLATE
            .replace("__ICONS__", json.dumps(icons))
            .replace("__PALETTE__", json.dumps(PALETTE))
            .replace("__ROOMS__", json.dumps(ROOMS))
            .replace("__WELLS__", json.dumps(WELLS))
            .replace("__NAMES__", json.dumps(ROOM_NAMES, ensure_ascii=False))
            .replace("__FONT__", json.dumps(FONT)))
    with open(OUT, "w", encoding="utf-8") as f:
        f.write(html)
    print("Maquette générée :", os.path.relpath(OUT, BASE), f"({len(html) // 1024} Ko)")


if __name__ == "__main__":
    main()
