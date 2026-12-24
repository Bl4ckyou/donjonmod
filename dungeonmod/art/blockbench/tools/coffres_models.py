"""Spécifications Blockbench des 4 coffres de récompense du mod.

Repère GeckoLib/Blockbench : Y haut, avant = -Z (face du coffre vers le joueur),
16 unités = 1 bloc. Chaque coffre a deux os : `base` (fixe) et `lid` (couvercle
pivotant sur l'arrière, z = +7 ou +8, y = hauteur d'articulation).

Hiérarchie visuelle voulue, sobre et dans l'identité Minecraft :
  coffre_monstre     : chêne sombre + fer forgé (au-dessus du coffre vanilla)
  coffre_miniboss    : bois noyer + fer sombre + laiton (plus massif)
  coffre_minotaure   : chêne sombre + bronze + os + gemme rouge (boss unique)
  coffre_roi_gobelin : chêne sombre + or + drap rouge + émeraude (boss unique)
"""
from __future__ import annotations

TEX_SIZE = 128


def _spec(bones, cubes):
    return {
        "bones": [{"name": n, "parent": p, "pivot": pv} for n, p, pv in bones],
        "cubes": [
            {"bone": b, "name": n, "from": list(fr), "to": list(to), "mat": m}
            for b, n, fr, to, m in cubes
        ],
    }


def _cubes(bone, rows):
    return [(bone, name, tuple(fr), tuple(to), mat) for name, fr, to, mat in rows]


# ---------------------------------------------------------------------------
# Coffre de salle monstre : chêne sombre, fer forgé, serrure simple
# ---------------------------------------------------------------------------
def coffre_monstre_spec():
    bones = [["base", "root", [0, 0, 0]], ["lid", "root", [0, 8, 7]]]
    cubes = []
    cubes += _cubes("base", [
        ("corps", [-7, 0, -7], [7, 8, 7], "bois_sombre"),
        ("socle_fer", [-8, 0, -8], [8, 1, 8], "fer_sombre"),
        ("bande_g", [-5, 1, -8], [-4, 8, 8], "fer"),
        ("bande_d", [4, 1, -8], [5, 8, 8], "fer"),
        ("plaque_serrure", [-2, 5, -8], [2, 8, -7], "fer"),
        ("serrure", [-1, 6, -8], [0, 7, -8], "noir"),
        ("rivet_ag", [-7, 2, -8], [-6, 3, -7], "fer_sombre"),
        ("rivet_ad", [6, 2, -8], [7, 3, -7], "fer_sombre"),
        ("rivet_bg", [-7, 2, 7], [-6, 3, 8], "fer_sombre"),
        ("rivet_bd", [6, 2, 7], [7, 3, 8], "fer_sombre"),
    ])
    cubes += _cubes("lid", [
        ("couvercle", [-7, 8, -7], [7, 13, 7], "bois_clair"),
        ("chapeau", [-8, 13, -8], [8, 15, 8], "bois_sombre"),
        ("bande_l_g", [-5, 8, -8], [-4, 15, 8], "fer"),
        ("bande_l_d", [4, 8, -8], [5, 15, 8], "fer"),
        ("liseré_fer", [-8, 8, -8], [8, 9, -7], "fer_sombre"),
    ])
    return _spec(bones, cubes)


# ---------------------------------------------------------------------------
# Coffre miniboss : noyer, fer sombre, laiton brossé, coins renforcés
# ---------------------------------------------------------------------------
def coffre_miniboss_spec():
    bones = [["base", "root", [0, 0, 0]], ["lid", "root", [0, 9, 7]]]
    cubes = []
    cubes += _cubes("base", [
        ("corps", [-7, 0, -7], [7, 9, 7], "bois_noyer"),
        ("socle", [-8, 0, -8], [8, 2, 8], "fer_sombre"),
        ("coin_ag", [-8, 2, -8], [-6, 9, -6], "fer_sombre"),
        ("coin_ad", [6, 2, -8], [8, 9, -6], "fer_sombre"),
        ("coin_rg", [-8, 2, 6], [-6, 9, 8], "fer_sombre"),
        ("coin_rd", [6, 2, 6], [8, 9, 8], "fer_sombre"),
        ("bande_g", [-5, 2, -8], [-4, 9, 8], "laiton"),
        ("bande_d", [4, 2, -8], [5, 9, 8], "laiton"),
        ("plaque_serrure", [-2, 5, -8], [2, 9, -7], "laiton_sombre"),
        ("serrure", [-1, 7, -8], [0, 8, -8], "noir"),
        ("rivet_g", [-7, 2, -8], [-6, 3, -7], "laiton"),
        ("rivet_d", [6, 2, -8], [7, 3, -7], "laiton"),
    ])
    cubes += _cubes("lid", [
        ("couvercle", [-7, 9, -7], [7, 13, 7], "bois_noyer_clair"),
        ("plafond_fer", [-8, 13, -8], [8, 15, 8], "fer_sombre"),
        ("crest_laiton", [-4, 15, -1], [4, 16, 1], "laiton"),
        ("coin_l_ag", [-8, 9, -8], [-6, 15, -6], "fer_sombre"),
        ("coin_l_ad", [6, 9, -8], [8, 15, -6], "fer_sombre"),
        ("coin_l_rg", [-8, 9, 6], [-6, 15, 8], "fer_sombre"),
        ("coin_l_rd", [6, 9, 6], [8, 15, 8], "fer_sombre"),
        ("bande_l_g", [-5, 9, -8], [-4, 15, 8], "laiton"),
        ("bande_l_d", [4, 9, -8], [5, 15, 8], "laiton"),
        ("embleme", [-3, 9, -8], [3, 13, -7], "embleme_miniboss"),
    ])
    return _spec(bones, cubes)


# ---------------------------------------------------------------------------
# Coffre du Minotaure : chêne sombre, bronze, os, gemme rouge, cornes
# ---------------------------------------------------------------------------
def coffre_minotaure_spec():
    bones = [["base", "root", [0, 0, 0]], ["lid", "root", [0, 8, 7]]]
    cubes = []
    cubes += _cubes("base", [
        ("corps", [-7, 0, -7], [7, 8, 7], "bois_sombre"),
        ("socle_bronze", [-8, 0, -8], [8, 2, 8], "bronze_sombre"),
        ("bande_g", [-5, 2, -8], [-4, 8, 8], "bronze"),
        ("bande_d", [4, 2, -8], [5, 8, 8], "bronze"),
        ("poignee_g", [-8, 4, -2], [-7, 6, 2], "bronze"),
        ("poignee_d", [7, 4, -2], [8, 6, 2], "bronze"),
        ("plaque_serrure", [-2, 5, -8], [2, 8, -7], "bronze"),
        ("gemme_serrure", [-1, 6, -8], [0, 7, -8], "gemme_rouge"),
        ("rivet_g", [-7, 2, -8], [-6, 3, -7], "bronze"),
        ("rivet_d", [6, 2, -8], [7, 3, -7], "bronze"),
    ])
    cubes += _cubes("lid", [
        ("couvercle", [-7, 8, -7], [7, 13, 7], "bois_sombre_clair"),
        ("bord_bronze", [-8, 13, -8], [8, 15, 8], "bronze"),
        ("embleme", [-4, 8, -8], [4, 13, -7], "embleme_minotaure"),
        ("corne_g", [-7, 14, -6], [-5, 16, -4], "os"),
        ("corne_g2", [-8, 15, -7], [-6, 16, -5], "os"),
        ("corne_d", [5, 14, -6], [7, 16, -4], "os"),
        ("corne_d2", [6, 15, -7], [8, 16, -5], "os"),
    ])
    return _spec(bones, cubes)


# ---------------------------------------------------------------------------
# Coffre du Roi Gobelin : chêne sombre, or, drap rouge, émeraude, couronne
# ---------------------------------------------------------------------------
def coffre_roi_gobelin_spec():
    bones = [["base", "root", [0, 0, 0]], ["lid", "root", [0, 8, 7]]]
    cubes = []
    cubes += _cubes("base", [
        ("corps", [-7, 0, -7], [7, 8, 7], "bois_royal"),
        ("socle_or", [-8, 0, -8], [8, 2, 8], "or_sombre"),
        ("drap_avant", [-5, 2, -8], [5, 7, -7], "tissu_rouge"),
        ("bande_g", [-6, 2, -8], [-5, 8, 8], "or"),
        ("bande_d", [5, 2, -8], [6, 8, 8], "or"),
        ("plaque_serrure", [-2, 5, -8], [2, 8, -7], "or"),
        ("gemme_serrure", [-1, 6, -8], [0, 7, -8], "gemme_verte"),
        ("angle_ag", [-8, 0, -8], [-7, 3, -7], "or_sombre"),
        ("angle_ad", [7, 0, -8], [8, 3, -7], "or_sombre"),
    ])
    cubes += _cubes("lid", [
        ("couvercle", [-7, 8, -7], [7, 13, 7], "bois_royal_clair"),
        ("drap_couvercle", [-5, 13, -5], [5, 14, 5], "tissu_rouge"),
        ("bord_or", [-8, 13, -8], [8, 15, 8], "or"),
        ("bande_l_g", [-6, 8, -8], [-5, 15, 8], "or"),
        ("bande_l_d", [5, 8, -8], [6, 15, 8], "or"),
        ("embleme", [-4, 8, -8], [4, 13, -7], "embleme_roi"),
        ("couronne_centre", [-1, 15, -8], [1, 16, -6], "or"),
        ("couronne_g", [-3, 15, -8], [-2, 16, -7], "or"),
        ("couronne_d", [2, 15, -8], [3, 16, -7], "or"),
        ("gemme_couronne", [-1, 15, -8], [0, 16, -8], "gemme_verte"),
    ])
    return _spec(bones, cubes)


SPECS = {
    "coffre_monstre": coffre_monstre_spec,
    "coffre_miniboss": coffre_miniboss_spec,
    "coffre_minotaure": coffre_minotaure_spec,
    "coffre_roi_gobelin": coffre_roi_gobelin_spec,
}


def coffre_animations(style: str):
    """Animations GeckoLib du couvercle : idle, open, close."""
    def A(length, loop, bones):
        return {"length": float(length), "loop": bool(loop), "bones": bones}

    def B(rot):
        return {"rotation": [(float(t), list(v)) for t, v in rot]}

    if style == "monstre":
        open_rot = [(0.0, [0, 0, 0]), (0.16, [63, 0, 0]), (0.28, [57, 0, 0])]
        close_rot = [(0.0, [57, 0, 0]), (0.10, [22, 0, 0]), (0.22, [0, 0, 0])]
        lo, lc = 0.28, 0.22
    elif style == "miniboss":
        open_rot = [(0.0, [0, 0, 0]), (0.17, [69, 0, 0]), (0.26, [61, 0, 0]), (0.34, [65, 0, 0])]
        close_rot = [(0.0, [65, 0, 0]), (0.12, [24, 0, 0]), (0.26, [0, 0, 0])]
        lo, lc = 0.34, 0.26
    elif style == "minotaure":
        open_rot = [(0.0, [0, 0, 0]), (0.13, [18, 0, 0]), (0.27, [71, 0, 0]), (0.35, [60, 0, 0]), (0.42, [65, 0, 0])]
        close_rot = [(0.0, [65, 0, 0]), (0.14, [28, 0, 0]), (0.30, [0, 0, 0])]
        lo, lc = 0.42, 0.30
    else:  # roi
        open_rot = [(0.0, [0, 0, 0]), (0.15, [68, 0, 0]), (0.23, [60, 0, 0]), (0.31, [66, 0, 0]), (0.38, [63, 0, 0])]
        close_rot = [(0.0, [63, 0, 0]), (0.13, [22, 0, 0]), (0.28, [0, 0, 0])]
        lo, lc = 0.38, 0.28
    return {
        "idle": A(1.0, True, {"lid": B([(0.0, [0, 0, 0]), (1.0, [0, 0, 0])])}),
        "open": A(lo, False, {"lid": B(open_rot)}),
        "close": A(lc, False, {"lid": B(close_rot)}),
    }
