"""Modèles 3D Blockbench des six variantes de squelettes du donjon P3.

Repère : Y haut, avant = -Z, gauche = +X, 16 unités = 1 bloc.
Les variantes partagent le même squelette osseux articulé (crâne, cage
thoracique, bras, jambes) et se distinguent par leur gabarit, leur équipement
et leur texture :
  squelette          : 1,5 bloc, épée rouillée + haillons ;
  squelette_mini     : 1 bloc, crâne surdimensionné et tonneau explosif ;
  squelette_lieutenant : 1,5 bloc, armure de fer et grand bouclier ;
  squelette_lancier  : 2 blocs, longue lance ;
  squelette_archer   : 1,5 bloc, capuche, carquois et arc ;
  squelette_general  : 2,5 blocs, armure noire, cape, casque à plumet et grande épée.
"""
from __future__ import annotations


def _cubes(bone, rows):
    return [(bone, name, tuple(fr), tuple(to), mat) for name, fr, to, mat in rows]


def _spec(bones, cubes):
    return {
        "bones": [{"name": n, "parent": p, "pivot": list(pv)} for n, p, pv in bones],
        "cubes": [
            {"bone": b, "name": n, "from": list(fr), "to": list(to), "mat": m}
            for b, n, fr, to, m in cubes
        ],
    }


def _base_bones():
    return [
        ("body", "root", [0, 13, 0]),
        ("chest", "body", [0, 15, 0]),
        ("head", "chest", [0, 23, 0]),
        ("arm_l", "chest", [5, 22, 0]),
        ("forearm_l", "arm_l", [5, 15, 0]),
        ("hand_l", "forearm_l", [5, 9, 0]),
        ("arm_r", "chest", [-5, 22, 0]),
        ("forearm_r", "arm_r", [-5, 15, 0]),
        ("hand_r", "forearm_r", [-5, 9, 0]),
        ("leg_l", "body", [1.5, 13, 0]),
        ("shin_l", "leg_l", [1.5, 8, 0]),
        ("foot_l", "shin_l", [1.5, 2, 0]),
        ("leg_r", "body", [-1.5, 13, 0]),
        ("shin_r", "leg_r", [-1.5, 8, 0]),
        ("foot_r", "shin_r", [-1.5, 2, 0]),
    ]


def _base_cubes(cloth="cloth", cloth_dark="cloth_dark", bone="bone", bone_dark="bone_dark"):
    cubes = []
    cubes += _cubes("body", [
        ("pelvis", (-3, 12, -2), (3, 15, 2), bone_dark),
        ("belt", (-4, 14, -3), (4, 15, 3), "leather"),
        ("loincloth_front", (-2, 8, -3), (2, 13, -2), cloth_dark),
        ("loincloth_back", (-2, 8, 2), (2, 13, 3), cloth),
    ])
    cubes += _cubes("chest", [
        ("spine", (-1, 15, -1), (1, 23, 1), bone_dark),
        ("rib_l1", (1, 16, -2), (4, 17, 2), bone),
        ("rib_l2", (1, 19, -2), (4, 20, 2), bone),
        ("rib_l3", (1, 22, -2), (4, 23, 2), bone),
        ("rib_r1", (-4, 16, -2), (-1, 17, 2), bone),
        ("rib_r2", (-4, 19, -2), (-1, 20, 2), bone),
        ("rib_r3", (-4, 22, -2), (-1, 23, 2), bone),
        ("shoulders", (-5, 22, -1), (5, 23, 1), bone),
        ("rag_scarf", (-4, 20, 3), (4, 23, 4), cloth),
    ])
    cubes += _cubes("head", [
        ("neck", (-1, 22, -1), (1, 24, 1), bone_dark),
        ("skull", (-3, 23, -3), (3, 29, 3), "skull"),
        ("jaw", (-2, 21, -3), (2, 23, 1), bone),
    ])
    for side, sgn in (("l", 1), ("r", -1)):
        ax0, ax1 = (4, 6) if sgn > 0 else (-6, -4)
        cubes += _cubes(f"arm_{side}", [
            (f"upper_arm_{side}", (ax0, 15, -1), (ax1, 22, 1), bone),
        ])
        cubes += _cubes(f"forearm_{side}", [
            (f"forearm_{side}", (ax0, 9, -1), (ax1, 15, 1), bone),
        ])
        cubes += _cubes(f"hand_{side}", [
            (f"hand_{side}", (ax0, 6, -1), (ax1, 9, 1), bone_dark),
        ])
        cubes += _cubes(f"leg_{side}", [
            (f"thigh_{side}", (0 if sgn > 0 else -3, 8, -1), (3 if sgn > 0 else 0, 13, 1), bone),
        ])
        cubes += _cubes(f"shin_{side}", [
            (f"shin_{side}", (0 if sgn > 0 else -3, 2, -1), (3 if sgn > 0 else 0, 8, 1), bone_dark),
        ])
        cubes += _cubes(f"foot_{side}", [
            (f"foot_{side}", (0 if sgn > 0 else -3, 0, -4), (3 if sgn > 0 else 0, 2, 2), bone_dark),
        ])
    return cubes


def _sword(cubes, prefix="sw", guard="iron_dark", blade="rust"):
    cubes += _cubes("weapon", [
        (prefix + "_handle", (-6, 4, -1), (-4, 8, 1), "leather_dark"),
        (prefix + "_guard", (-8, 8, -2), (-2, 10, 2), guard),
        (prefix + "_blade", (-6, 10, -1), (-4, 20, 0), blade),
        (prefix + "_tip", (-6, 20, -1), (-4, 23, 0), blade),
    ])


def _armor(cubes, metal="iron", dark="iron_dark"):
    cubes += _cubes("chest", [
        ("cuirass_front", (-4, 15, -3), (4, 23, -2), metal),
        ("cuirass_back", (-4, 15, 2), (4, 23, 3), metal),
        ("belt_plate", (-4, 13, -3), (4, 15, 3), dark),
    ])
    cubes += _cubes("arm_l", [
        ("pauldron_l", (4, 21, -2), (8, 24, 2), dark),
        ("pauldron_l_rim", (4, 23, -3), (8, 24, 3), metal),
    ])
    cubes += _cubes("arm_r", [
        ("pauldron_r", (-8, 21, -2), (-4, 24, 2), dark),
        ("pauldron_r_rim", (-8, 23, -3), (-4, 24, 3), metal),
    ])
    cubes += _cubes("head", [
        ("helmet_top", (-4, 29, -4), (4, 32, 4), metal),
        ("helmet_rim", (-4, 28, -5), (4, 29, 4), dark),
        ("helmet_crest", (-1, 32, -3), (1, 33, 3), dark),
        ("nasal", (-1, 25, -4), (1, 28, -3), metal),
        ("cheek_l", (3, 25, -4), (4, 29, -2), dark),
        ("cheek_r", (-4, 25, -4), (-3, 29, -2), dark),
    ])


def _shield(cubes, wood="shield_wood", iron="shield_iron"):
    cubes += _cubes("shield", [
        ("shield_board", (4, 5, -7), (12, 18, -5), wood),
        ("shield_rim_top", (4, 17, -8), (12, 19, -4), iron),
        ("shield_rim_bot", (4, 4, -8), (12, 6, -4), iron),
        ("shield_rim_l", (3, 5, -8), (5, 18, -4), iron),
        ("shield_rim_r", (11, 5, -8), (13, 18, -4), iron),
        ("shield_boss", (7, 10, -9), (9, 13, -8), iron),
    ])


# ---------------------------------------------------------------------------
# Squelette normal (1,5 bloc) : épée rouillée, haillons
# ---------------------------------------------------------------------------
def squelette_spec():
    cubes = _base_cubes("cloth", "cloth_dark")
    cubes += _cubes("chest", [
        ("tatter_front", (-3, 14, -3), (2, 17, -2), "cloth_dark"),
    ])
    bones = _base_bones() + [("weapon", "hand_r", [-5, 7, 0])]
    _sword(cubes, "sw", "iron_dark", "rust")
    return _spec(bones, cubes)


# ---------------------------------------------------------------------------
# Mini squelette (1 bloc) : crâne géant et tonneau explosif dans les bras
# ---------------------------------------------------------------------------
def squelette_mini_spec():
    bones = [
        ("body", "root", [0, 8, 0]),
        ("chest", "body", [0, 9, 0]),
        ("head", "chest", [0, 15, 0]),
        ("arm_l", "chest", [4, 15, 0]),
        ("forearm_l", "arm_l", [4, 10, 0]),
        ("hand_l", "forearm_l", [4, 6, 0]),
        ("arm_r", "chest", [-4, 15, 0]),
        ("forearm_r", "arm_r", [-4, 10, 0]),
        ("hand_r", "forearm_r", [-4, 6, 0]),
        ("leg_l", "body", [1.5, 8, 0]),
        ("shin_l", "leg_l", [1.5, 4, 0]),
        ("foot_l", "shin_l", [1.5, 1, 0]),
        ("leg_r", "body", [-1.5, 8, 0]),
        ("shin_r", "leg_r", [-1.5, 4, 0]),
        ("foot_r", "shin_r", [-1.5, 1, 0]),
        ("barrel", "chest", [0, 10, -4]),
    ]
    cubes = []
    cubes += _cubes("body", [
        ("pelvis", (-3, 7, -2), (3, 9, 2), "bone_dark"),
        ("cloth_mini", (-2, 4, -3), (2, 8, -2), "cloth_dark"),
    ])
    cubes += _cubes("chest", [
        ("spine", (-1, 9, -1), (1, 15, 1), "bone_dark"),
        ("rib_l1", (1, 10, -2), (3, 11, 2), "bone"),
        ("rib_l2", (1, 13, -2), (3, 14, 2), "bone"),
        ("rib_r1", (-3, 10, -2), (-1, 11, 2), "bone"),
        ("rib_r2", (-3, 13, -2), (-1, 14, 2), "bone"),
    ])
    cubes += _cubes("head", [
        ("neck", (-1, 14, -1), (1, 16, 1), "bone_dark"),
        ("skull_big", (-4, 15, -4), (4, 22, 4), "skull"),
        ("jaw_big", (-3, 13, -4), (3, 15, 1), "bone"),
    ])
    for side, sgn in (("l", 1), ("r", -1)):
        ax0, ax1 = (3, 5) if sgn > 0 else (-5, -3)
        cubes += _cubes(f"arm_{side}", [
            (f"upper_arm_{side}", (ax0, 10, -1), (ax1, 15, 1), "bone"),
        ])
        cubes += _cubes(f"forearm_{side}", [
            (f"forearm_{side}", (ax0, 6, -1), (ax1, 10, 1), "bone"),
        ])
        cubes += _cubes(f"hand_{side}", [
            (f"hand_{side}", (ax0, 4, -1), (ax1, 6, 1), "bone_dark"),
        ])
        cubes += _cubes(f"leg_{side}", [
            (f"thigh_{side}", (0 if sgn > 0 else -3, 4, -1), (3 if sgn > 0 else 0, 8, 1), "bone"),
        ])
        cubes += _cubes(f"shin_{side}", [
            (f"shin_{side}", (0 if sgn > 0 else -3, 1, -1), (3 if sgn > 0 else 0, 4, 1), "bone_dark"),
        ])
        cubes += _cubes(f"foot_{side}", [
            (f"foot_{side}", (0 if sgn > 0 else -3, 0, -3), (3 if sgn > 0 else 0, 1, 2), "bone_dark"),
        ])
    cubes += _cubes("barrel", [
        ("barrel_body", (-4, 4, -9), (4, 10, -5), "barrel_wood"),
        ("barrel_hoop_top", (-5, 8, -10), (5, 10, -4), "barrel_hoop"),
        ("barrel_hoop_bot", (-5, 4, -10), (5, 6, -4), "barrel_hoop"),
        ("barrel_lid", (-3, 10, -8), (3, 11, -6), "barrel_hoop"),
    ])
    return _spec(bones, cubes)


# ---------------------------------------------------------------------------
# Lieutenant squelette (1,5 bloc) : armure, grand bouclier, épée
# ---------------------------------------------------------------------------
def squelette_lieutenant_spec():
    cubes = _base_cubes("cloth_blue", "cloth_blue_dark")
    _armor(cubes, "iron", "iron_dark")
    _shield(cubes)
    bones = _base_bones() + [
        ("weapon", "hand_r", [-5, 7, 0]),
        ("shield", "forearm_l", [5, 10, -2]),
    ]
    _sword(cubes, "sw", "iron", "iron")
    return _spec(bones, cubes)


# ---------------------------------------------------------------------------
# Squelette lancier (2 blocs) : longue lance à deux mains
# ---------------------------------------------------------------------------
def squelette_lancier_spec():
    cubes = _base_cubes("cloth_ochre", "cloth_ochre_dark")
    cubes += _cubes("chest", [
        ("shoulder_pad_l", (4, 21, -2), (7, 24, 2), "leather"),
        ("chest_strap", (-4, 16, -3), (4, 18, -2), "leather_dark"),
    ])
    cubes += _cubes("weapon", [
        ("spear_shaft", (-6, 0, -1), (-5, 28, 0), "wood"),
        ("spear_binding", (-6, 9, -2), (-4, 12, 2), "leather"),
        ("spear_head", (-6, 28, -1), (-5, 32, 0), "iron"),
        ("spear_tip", (-6, 32, -1), (-5, 35, 0), "iron"),
        ("spear_guard", (-7, 27, -2), (-4, 29, 1), "iron_dark"),
    ])
    bones = _base_bones() + [("weapon", "hand_r", [-5, 7, 0])]
    return _spec(bones, cubes)


# ---------------------------------------------------------------------------
# Squelette archer (1,5 bloc) : capuche, carquois, arc
# ---------------------------------------------------------------------------
def squelette_archer_spec():
    cubes = _base_cubes("cloth", "cloth_dark")
    cubes += _cubes("head", [
        ("hood_top", (-3, 28, -3), (3, 31, 3), "hood"),
        ("hood_back", (-3, 24, 2), (3, 29, 4), "hood"),
        ("hood_l", (3, 25, -1), (4, 29, 3), "hood_dark"),
        ("hood_r", (-4, 25, -1), (-3, 29, 3), "hood_dark"),
        ("hood_brim", (-3, 28, -4), (3, 29, -3), "hood_dark"),
    ])
    cubes += _cubes("chest", [
        ("rag_chest", (-4, 17, -3), (4, 21, -2), "leather_dark"),
    ])
    cubes += _cubes("bow", [
        ("bow_top", (6, 11, -3), (8, 17, -1), "wood"),
        ("bow_grip", (6, 7, -4), (8, 11, -1), "leather"),
        ("bow_bot", (6, 1, -3), (8, 7, -1), "wood"),
        ("bow_string", (5, 2, -2), (6, 16, -1), "string"),
    ])
    cubes += _cubes("chest", [
        ("quiver", (2, 16, 3), (5, 24, 5), "leather"),
        ("quiver_arrow1", (2, 24, 3), (3, 28, 4), "wood"),
        ("quiver_arrow2", (4, 24, 3), (5, 28, 4), "wood"),
        ("quiver_fletch1", (2, 27, 3), (3, 29, 4), "arrow_feather"),
        ("quiver_fletch2", (4, 27, 3), (5, 29, 4), "arrow_feather"),
    ])
    bones = _base_bones() + [("bow", "hand_l", [5, 8, 0])]
    return _spec(bones, cubes)


# ---------------------------------------------------------------------------
# Général squelette (2,5 blocs) : miniboss en armure noire, cape et couronne
# ---------------------------------------------------------------------------
def squelette_general_spec():
    cubes = _base_cubes("cloth_king", "cloth_king_dark")
    _armor(cubes, "iron_dark", "gold_dark")
    cubes += _cubes("head", [
        # Général : casque ouvert à crête et plumet pourpre (pas de couronne : c'est un général, pas le Roi).
        ("helm_top", (-4, 29, -4), (4, 32, 4), "iron_dark"),
        ("helm_rim", (-4, 28, -5), (4, 29, 4), "gold_dark"),
        ("helm_cheek_l", (3, 25, -4), (4, 29, -2), "iron_dark"),
        ("helm_cheek_r", (-4, 25, -4), (-3, 29, -2), "iron_dark"),
        ("helm_nasal", (-1, 25, -4), (1, 28, -3), "gold_dark"),
        ("helm_crest_base", (-1, 32, -4), (1, 34, 4), "iron_dark"),
        ("helm_plume_1", (-1, 34, -3), (1, 36, 0), "cloth_king"),
        ("helm_plume_2", (-1, 34, 0), (1, 36, 4), "cloth_king_dark"),
        ("helm_wing_l", (4, 30, -3), (6, 33, -1), "gold_dark"),
        ("helm_wing_r", (-6, 30, -3), (-4, 33, -1), "gold_dark"),
    ])
    cubes += _cubes("arm_l", [
        ("spike_l1", (5, 24, -1), (7, 27, 1), "iron_dark"),
        ("spike_l2", (7, 23, -1), (9, 26, 1), "gold_dark"),
    ])
    cubes += _cubes("arm_r", [
        ("spike_r1", (-7, 24, -1), (-5, 27, 1), "iron_dark"),
        ("spike_r2", (-9, 23, -1), (-7, 26, 1), "gold_dark"),
    ])
    cubes += _cubes("cape", [
        ("cape_main", (-5, 4, 3), (5, 21, 5), "cape"),
        ("cape_tatter_g", (-5, 1, 3), (-2, 5, 4), "cape_dark"),
        ("cape_tatter_d", (2, 1, 3), (5, 5, 4), "cape_dark"),
        ("cape_collar", (-4, 21, 2), (4, 23, 5), "gold_dark"),
    ])
    cubes += _cubes("weapon", [
        ("great_handle", (-6, 2, -1), (-4, 8, 1), "leather_dark"),
        ("great_guard", (-9, 8, -2), (-1, 11, 2), "gold"),
        ("great_blade", (-7, 11, -1), (-3, 27, 0), "iron_dark"),
        ("great_tip", (-7, 27, -1), (-4, 31, 0), "iron_dark"),
        ("great_rune", (-6, 13, -2), (-5, 24, -1), "gold"),
    ])
    bones = _base_bones() + [
        ("weapon", "hand_r", [-5, 7, 0]),
        ("cape", "chest", [0, 21, 3]),
    ]
    return _spec(bones, cubes)


SPECS = {
    "squelette": squelette_spec,
    "squelette_mini": squelette_mini_spec,
    "squelette_lieutenant": squelette_lieutenant_spec,
    "squelette_lancier": squelette_lancier_spec,
    "squelette_archer": squelette_archer_spec,
    "squelette_general": squelette_general_spec,
}
