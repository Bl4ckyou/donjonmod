"""Modèles 3D Blockbench des six variantes de squelettes du donjon P3.

Direction artistique : donjon médiéval sombre du mod (os anciens, acier noirci,
fer rouillé, cuir usé, étoffes ternes, or patiné, lueurs froides de l'âme).
Repère : Y haut, avant = -Z, gauche = +X, 16 unités = 1 bloc.

Chaque variante partage un vrai squelette osseux articulé (crâne sculpté,
mâchoire, cage thoracique, bassin, membres noueux, loques) et se distingue par
son gabarit, son équipement tenu EN MAIN et sa palette :
  squelette          : 1,5 bloc, épée rouillée + bricole de cuir ;
  squelette_mini     : 1 bloc, grand crâne et tonneau explosif étreint ;
  squelette_lieutenant : 1,5 bloc, demi-armure de fer noirci + bouclier ;
  squelette_lancier  : 2 blocs, longue lance de chasse ;
  squelette_archer   : 1,5 bloc, capuche de mousse, carquois et arc ;
  squelette_general  : 2,5 blocs, miniboss en harnois noirci, cape pourpre,
                       casque à crête/plumet (PAS de couronne) et grande épée.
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


# ---------------------------------------------------------------------------
# Squelette standard (1,5 bloc) : géométrie commune
# ---------------------------------------------------------------------------
def _base_bones():
    return [
        ("body", "root", [0, 13, 0]), ("chest", "body", [0, 15, 0]),
        ("head", "chest", [0, 23, 0]),
        ("arm_l", "chest", [5, 22, 0]), ("forearm_l", "arm_l", [5, 15, 0]),
        ("hand_l", "forearm_l", [5, 9, 0]),
        ("arm_r", "chest", [-5, 22, 0]), ("forearm_r", "arm_r", [-5, 15, 0]),
        ("hand_r", "forearm_r", [-5, 9, 0]),
        ("leg_l", "body", [1.5, 13, 0]), ("shin_l", "leg_l", [1.5, 8, 0]),
        ("foot_l", "shin_l", [1.5, 2, 0]),
        ("leg_r", "body", [-1.5, 13, 0]), ("shin_r", "leg_r", [-1.5, 8, 0]),
        ("foot_r", "shin_r", [-1.5, 2, 0]),
        ("cloth_front", "body", [0, 13, -2]), ("cloth_back", "body", [0, 13, 2]),
    ]


def _base_cubes(cloth="cloth", cloth_dark="cloth_dark", wrap="leather"):
    cubes = []
    cubes += _cubes("body", [
        ("pelvis", (-3, 12, -2), (3, 15, 2), "bone_dark"),
        ("hip_l", (0, 11, -2), (3, 13, 2), "bone"),
        ("hip_r", (-3, 11, -2), (0, 13, 2), "bone"),
        ("belt", (-4, 13, -3), (4, 15, 3), "leather"),
        ("belt_buckle", (-1, 13, -4), (1, 15, -3), "iron_dark"),
        ("belt_pouch", (2, 12, -4), (4, 15, -3), "leather_dark"),
    ])
    cubes += _cubes("cloth_front", [
        ("rag_f_g", (-3, 6, -3), (-1, 13, -2), cloth_dark),
        ("rag_f_c", (-1, 4, -3), (1, 13, -2), cloth),
        ("rag_f_d", (1, 7, -3), (3, 13, -2), cloth_dark),
    ])
    cubes += _cubes("cloth_back", [
        ("rag_b_g", (-3, 5, 2), (-1, 13, 3), cloth),
        ("rag_b_c", (-1, 7, 2), (1, 13, 3), cloth_dark),
        ("rag_b_d", (1, 4, 2), (3, 13, 3), cloth),
    ])
    cubes += _cubes("chest", [
        ("spine", (-1, 15, -1), (1, 23, 1), "bone_dark"),
        ("sternum", (-1, 16, -3), (1, 22, -1), "bone"),
        ("rib_l1", (1, 16, -2), (4, 17, 2), "bone"),
        ("rib_l2", (1, 19, -2), (4, 20, 2), "bone"),
        ("rib_l3", (1, 22, -2), (4, 23, 2), "bone"),
        ("rib_r1", (-4, 16, -2), (-1, 17, 2), "bone"),
        ("rib_r2", (-4, 19, -2), (-1, 20, 2), "bone"),
        ("rib_r3", (-4, 22, -2), (-1, 23, 2), "bone"),
        ("collar_l", (0, 22, -2), (4, 23, 0), "bone_dark"),
        ("collar_r", (-4, 22, -2), (0, 23, 0), "bone_dark"),
        ("rag_scarf", (-4, 20, 2), (4, 23, 4), cloth_dark),
    ])
    cubes += _cubes("head", [
        ("neck", (-1, 22, -1), (1, 24, 1), "bone_dark"),
        ("neck_knob", (-1, 23, -2), (1, 24, 2), "bone"),
        ("skull", (-3, 25, -3), (3, 30, 3), "skull"),
        ("brow", (-3, 28, -4), (3, 29, -3), "bone_dark"),
        ("cheek_l", (2, 24, -3), (3, 26, -2), "bone_dark"),
        ("cheek_r", (-3, 24, -3), (-2, 26, -2), "bone_dark"),
        ("jaw", (-2, 21, -3), (2, 23, -2), "bone"),
        ("teeth", (-1, 21, -4), (1, 22, -3), "teeth"),
        ("jaw_side_l", (1, 22, -2), (2, 23, 0), "bone_dark"),
        ("jaw_side_r", (-2, 22, -2), (-1, 23, 0), "bone_dark"),
    ])
    for side, sgn in (("l", 1), ("r", -1)):
        ax0, ax1 = (4, 6) if sgn > 0 else (-6, -4)
        jx0, jx1 = (4, 7) if sgn > 0 else (-7, -4)
        cubes += _cubes(f"arm_{side}", [
            (f"shoulder_{side}", (jx0, 21, -2), (jx1, 23, 2), "bone_dark"),
            (f"upper_arm_{side}", (ax0, 15, -1), (ax1, 22, 1), "bone"),
        ])
        cubes += _cubes(f"forearm_{side}", [
            (f"forearm_{side}", (ax0, 9, -1), (ax1, 15, 1), "bone"),
            (f"elbow_{side}", (jx0, 14, -2), (jx1, 16, 2), "bone_dark"),
            (f"wrist_wrap_{side}", (ax0, 9, -2), (ax1, 12, 2), wrap),
        ])
        cubes += _cubes(f"hand_{side}", [
            (f"hand_{side}", (ax0, 6, -1), (ax1, 9, 1), "bone_dark"),
            (f"fingers_{side}", (ax0, 5, -2), (ax1, 7, 0), "bone"),
        ])
        lx0, lx1 = (0, 3) if sgn > 0 else (-3, 0)
        cubes += _cubes(f"leg_{side}", [
            (f"thigh_{side}", (lx0, 8, -1), (lx1, 13, 1), "bone"),
            (f"hip_knob_{side}", (lx0, 11, -2), (lx1, 13, 2), "bone_dark"),
        ])
        cubes += _cubes(f"shin_{side}", [
            (f"shin_{side}", (lx0, 2, -1), (lx1, 8, 1), "bone"),
            (f"knee_{side}", (lx0, 7, -2), (lx1, 9, 2), "bone_dark"),
            (f"ankle_{side}", (lx0, 2, -2), (lx1, 4, 2), wrap),
        ])
        cubes += _cubes(f"foot_{side}", [
            (f"foot_{side}", (lx0, 0, -4), (lx1, 2, 2), "bone_dark"),
            (f"toe_a_{side}", (lx0, 0, -5), (lx0 + 1, 1, -4), "bone"),
            (f"toe_b_{side}", (lx1 - 1, 0, -5), (lx1, 1, -4), "bone"),
        ])
    return cubes


def _sword(cubes, prefix, guard="iron_dark", blade="blade", edge="blade_edge", handle="leather_dark"):
    cubes += _cubes("weapon", [
        (prefix + "_pommel", (-6, 4, -1), (-4, 6, 1), guard),
        (prefix + "_grip", (-6, 6, -1), (-4, 9, 1), handle),
        (prefix + "_wrap1", (-6, 6, -2), (-4, 7, 2), "leather"),
        (prefix + "_guard", (-8, 9, -2), (-2, 11, 2), guard),
        (prefix + "_guard_gem", (-5, 9, -3), (-4, 10, -2), "gem_red"),
        (prefix + "_blade", (-7, 11, -1), (-4, 21, 0), blade),
        (prefix + "_edge", (-7, 11, 0), (-4, 19, 1), edge),
        (prefix + "_tip", (-7, 21, -1), (-4, 23, 0), edge),
    ])


# ---------------------------------------------------------------------------
# Squelette normal (1,5 bloc) : bricole de cuir, épée rouillée
# ---------------------------------------------------------------------------
def squelette_spec():
    cubes = _base_cubes("cloth", "cloth_dark", "leather")
    cubes += _cubes("chest", [
        ("strap_chest", (-4, 18, -3), (1, 20, -2), "leather_dark"),
        ("strap_chest_buckle", (-1, 18, -4), (1, 20, -3), "iron"),
        ("rag_shoulder_r", (-6, 21, -2), (-2, 23, 2), "cloth_dark"),
    ])
    cubes += _cubes("arm_l", [
        ("pad_l", (2, 21, -2), (7, 24, 2), "leather"),
        ("pad_l_rim", (2, 23, -3), (7, 24, 3), "leather_dark"),
        ("pad_l_stud", (3, 24, -2), (4, 25, 0), "iron"),
    ])
    cubes += _cubes("arm_r", [
        ("rag_arm_r", (-7, 21, -2), (-4, 23, 1), "cloth"),
    ])
    cubes += _cubes("body", [
        ("pouch_flask", (-4, 12, -3), (-2, 15, -2), "leather_dark"),
    ])
    _sword(cubes, "sw", "iron_dark", "rust", "rust_edge", "leather_dark")
    bones = _base_bones() + [("weapon", "hand_r", [-5, 9, 0])]
    return _spec(bones, cubes)


# ---------------------------------------------------------------------------
# Mini squelette (1 bloc) : grand crâne, tonneau explosif étreint
# ---------------------------------------------------------------------------
def squelette_mini_spec():
    bones = [
        ("body", "root", [0, 8, 0]), ("chest", "body", [0, 9, 0]),
        ("head", "chest", [0, 15, 0]),
        ("arm_l", "chest", [4, 15, 0]), ("forearm_l", "arm_l", [4, 10, 0]),
        ("hand_l", "forearm_l", [4, 6, 0]),
        ("arm_r", "chest", [-4, 15, 0]), ("forearm_r", "arm_r", [-4, 10, 0]),
        ("hand_r", "forearm_r", [-4, 6, 0]),
        ("leg_l", "body", [1.5, 8, 0]), ("shin_l", "leg_l", [1.5, 4, 0]),
        ("foot_l", "shin_l", [1.5, 1, 0]),
        ("leg_r", "body", [-1.5, 8, 0]), ("shin_r", "leg_r", [-1.5, 4, 0]),
        ("foot_r", "shin_r", [-1.5, 1, 0]),
        ("cloth_front", "body", [0, 8, -2]), ("cloth_back", "body", [0, 8, 2]),
        ("barrel", "chest", [0, 11, -4]),
    ]
    cubes = []
    cubes += _cubes("body", [
        ("pelvis", (-3, 7, -2), (3, 9, 2), "bone_dark"),
        ("hip_l", (0, 6, -2), (3, 8, 2), "bone"),
        ("hip_r", (-3, 6, -2), (0, 8, 2), "bone"),
        ("belt", (-4, 7, -3), (4, 9, 3), "leather_dark"),
        ("belt_rope", (-4, 7, -3), (4, 8, 3), "rope"),
    ])
    cubes += _cubes("cloth_front", [
        ("mini_rag_f1", (-3, 3, -3), (-1, 7, -2), "cloth_dark"),
        ("mini_rag_f2", (-1, 2, -3), (1, 7, -2), "cloth"),
        ("mini_rag_f3", (1, 4, -3), (3, 7, -2), "cloth_dark"),
    ])
    cubes += _cubes("cloth_back", [
        ("mini_rag_b1", (-3, 3, 2), (-1, 7, 3), "cloth"),
        ("mini_rag_b2", (-1, 4, 2), (2, 7, 3), "cloth_dark"),
    ])
    cubes += _cubes("chest", [
        ("spine", (-1, 9, -1), (1, 15, 1), "bone_dark"),
        ("sternum", (-1, 10, -3), (1, 13, -1), "bone"),
        ("rib_l1", (1, 10, -2), (3, 11, 2), "bone"),
        ("rib_l2", (1, 13, -2), (3, 14, 2), "bone"),
        ("rib_r1", (-3, 10, -2), (-1, 11, 2), "bone"),
        ("rib_r2", (-3, 13, -2), (-1, 14, 2), "bone"),
        ("collar_l", (0, 14, -2), (3, 15, 0), "bone_dark"),
        ("collar_r", (-3, 14, -2), (0, 15, 0), "bone_dark"),
        ("rag_shoulder", (-4, 12, 2), (4, 15, 4), "cloth_dark"),
    ])
    cubes += _cubes("head", [
        ("neck", (-1, 14, -1), (1, 16, 1), "bone_dark"),
        ("skull_big", (-4, 15, -4), (4, 22, 4), "skull"),
        ("brow_big", (-4, 20, -5), (4, 21, -4), "bone_dark"),
        ("cheek_big_l", (2, 14, -4), (4, 17, -3), "bone_dark"),
        ("cheek_big_r", (-4, 14, -4), (-2, 17, -3), "bone_dark"),
        ("jaw_big", (-3, 12, -4), (3, 15, -2), "bone"),
        ("teeth_big", (-1, 12, -5), (1, 14, -4), "teeth"),
        ("jaw_side_l", (2, 13, -2), (3, 15, 0), "bone_dark"),
        ("jaw_side_r", (-3, 13, -2), (-2, 15, 0), "bone_dark"),
    ])
    for side, sgn in (("l", 1), ("r", -1)):
        ax0, ax1 = (3, 5) if sgn > 0 else (-5, -3)
        jx0, jx1 = (3, 6) if sgn > 0 else (-6, -3)
        cubes += _cubes(f"arm_{side}", [
            (f"mini_shoulder_{side}", (jx0, 14, -2), (jx1, 15, 2), "bone_dark"),
            (f"mini_upper_arm_{side}", (ax0, 10, -1), (ax1, 15, 1), "bone"),
        ])
        cubes += _cubes(f"forearm_{side}", [
            (f"mini_forearm_{side}", (ax0, 6, -1), (ax1, 10, 1), "bone"),
            (f"mini_elbow_{side}", (jx0, 9, -2), (jx1, 11, 2), "bone_dark"),
            (f"mini_wrist_{side}", (ax0, 6, -2), (ax1, 8, 2), "leather"),
        ])
        cubes += _cubes(f"hand_{side}", [
            (f"mini_hand_{side}", (ax0, 4, -2), (ax1, 6, 1), "bone_dark"),
        ])
        lx0, lx1 = (0, 3) if sgn > 0 else (-3, 0)
        cubes += _cubes(f"leg_{side}", [
            (f"mini_thigh_{side}", (lx0, 4, -1), (lx1, 8, 1), "bone"),
        ])
        cubes += _cubes(f"shin_{side}", [
            (f"mini_shin_{side}", (lx0, 1, -1), (lx1, 4, 1), "bone_dark"),
            (f"mini_knee_{side}", (lx0, 3, -2), (lx1, 5, 2), "bone"),
        ])
        cubes += _cubes(f"foot_{side}", [
            (f"mini_foot_{side}", (lx0, 0, -3), (lx1, 1, 2), "bone_dark"),
        ])
    cubes += _cubes("barrel", [
        ("barrel_body", (-4, 4, -8), (4, 12, -3), "barrel_wood"),
        ("barrel_stave_l", (-4, 5, -9), (-3, 11, -7), "barrel_wood"),
        ("barrel_stave_r", (3, 5, -9), (4, 11, -7), "barrel_wood"),
        ("barrel_hoop_top", (-5, 10, -9), (5, 12, -2), "barrel_hoop"),
        ("barrel_hoop_bot", (-5, 4, -9), (5, 6, -2), "barrel_hoop"),
        ("barrel_hoop_mid", (-4, 7, -9), (4, 8, -8), "barrel_hoop"),
        ("barrel_lid", (-3, 12, -7), (3, 13, -4), "barrel_top"),
        ("barrel_fuse_rope", (-1, 13, -7), (1, 15, -6), "rope"),
        ("barrel_fuse_ember", (0, 15, -7), (2, 17, -6), "fuse_ember"),
        ("barrel_strap_l", (-5, 6, -7), (-4, 10, -5), "leather_dark"),
        ("barrel_strap_r", (4, 6, -7), (5, 10, -5), "leather_dark"),
    ])
    return _spec(bones, cubes)


# ---------------------------------------------------------------------------
# Lieutenant squelette (1,5 bloc) : harnois noirci, bouclier de pavois
# ---------------------------------------------------------------------------
def squelette_lieutenant_spec():
    cubes = _base_cubes("cloth_slate", "cloth_slate_dark", "leather_dark")
    # Harnois de poitrine et de taille
    cubes += _cubes("chest", [
        ("cuirass_top", (-5, 19, -4), (5, 24, -2), "iron_dark"),
        ("cuirass_low", (-4, 15, -4), (4, 19, -2), "iron"),
        ("cuirass_ridge", (-1, 16, -5), (1, 23, -4), "iron"),
        ("cuirass_back", (-5, 16, 2), (5, 24, 3), "iron_dark"),
        ("cuirass_trim", (-5, 23, -4), (5, 25, -2), "bronze_dark"),
        ("gorget", (-4, 22, -3), (4, 24, 3), "iron_dark"),
        ("gorget_rim", (-4, 23, -4), (4, 24, 3), "bronze_dark"),
    ])
    cubes += _cubes("body", [
        ("fauld_front", (-4, 10, -4), (4, 15, -2), "iron_dark"),
        ("fauld_lame", (-4, 11, -4), (4, 12, -3), "iron"),
        ("fauld_l", (3, 11, -3), (5, 15, 2), "iron_dark"),
        ("fauld_r", (-5, 11, -3), (-3, 15, 2), "iron_dark"),
        ("tasset_l", (-2, 8, -4), (2, 11, -3), "iron_dark"),
    ])
    cubes += _cubes("cloth_front", [
        ("tabard_f", (-2, 4, -4), (2, 10, -3), "cloth_slate"),
        ("tabard_f_trim", (-2, 4, -4), (2, 5, -3), "bronze_dark"),
    ])
    cubes += _cubes("cloth_back", [
        ("tabard_b", (-2, 5, 3), (2, 13, 4), "cloth_slate_dark"),
    ])
    # Casque ouvert (visage du crâne visible)
    cubes += _cubes("head", [
        ("helm_top", (-4, 29, -4), (4, 32, 3), "iron_dark"),
        ("helm_crest", (-1, 32, -3), (1, 34, 4), "bronze_dark"),
        ("helm_rim", (-4, 29, -5), (4, 30, -3), "iron"),
        ("helm_nasal", (-1, 26, -4), (1, 30, -3), "iron"),
        ("helm_cheek_l", (3, 26, -4), (4, 30, -2), "iron_dark"),
        ("helm_cheek_r", (-4, 26, -4), (-3, 30, -2), "iron_dark"),
        ("helm_neck", (-4, 26, 2), (4, 30, 4), "iron_dark"),
        ("helm_neck_rim", (-4, 26, 3), (4, 27, 4), "bronze_dark"),
    ])
    # Épaulières, brassards, grèves
    for side, sgn in (("l", 1), ("r", -1)):
        ax0, ax1 = (4, 6) if sgn > 0 else (-6, -4)
        px0, px1 = (4, 9) if sgn > 0 else (-9, -4)
        lx0p, lx1p = (4, 8) if sgn > 0 else (-8, -4)
        cubes += _cubes(f"arm_{side}", [
            (f"pauldron_{side}", (px0, 22, -3), (px1, 25, 3), "iron_dark"),
            (f"pauldron_lame_{side}", (lx0p, 20, -3), (lx1p, 23, 2), "iron"),
            (f"pauldron_rim_{side}", (px0, 24, -3), (px1, 25, 3), "bronze_dark"),
        ])
        cubes += _cubes(f"forearm_{side}", [
            (f"vambrace_{side}", (ax0, 9, -2), (ax1, 14, 2), "iron_dark"),
            (f"vambrace_rim_{side}", (ax0, 12, -2), (ax1, 13, 2), "bronze_dark"),
        ])
        lx0, lx1 = (0, 3) if sgn > 0 else (-3, 0)
        cubes += _cubes(f"shin_{side}", [
            (f"greave_{side}", (lx0, 2, -2), (lx1, 8, 0), "iron_dark"),
            (f"greave_rim_{side}", (lx0, 5, -2), (lx1, 6, 0), "bronze_dark"),
        ])
        cubes += _cubes(f"leg_{side}", [
            (f"cuisse_{side}", (lx0, 9, -2), (lx1, 13, 0), "iron_dark"),
        ])
    _sword(cubes, "sw", "bronze_dark", "blade", "blade_edge", "leather_dark")
    # Bouclier chauffeur : planches, renforts de fer, umbo et rune froide
    cubes += _cubes("shield", [
        ("shield_board", (2, 7, -5), (10, 17, -3), "shield_wood"),
        ("shield_low", (3, 4, -5), (9, 7, -3), "shield_wood"),
        ("shield_tip", (4, 2, -5), (8, 4, -3), "shield_wood"),
        ("shield_rim_top", (2, 16, -6), (10, 18, -2), "iron_dark"),
        ("shield_rim_l", (1, 7, -6), (3, 17, -2), "iron_dark"),
        ("shield_rim_r", (9, 7, -6), (11, 17, -2), "iron_dark"),
        ("shield_rim_low_l", (2, 4, -6), (4, 8, -2), "iron_dark"),
        ("shield_rim_low_r", (8, 4, -6), (10, 8, -2), "iron_dark"),
        ("shield_rim_tip", (4, 1, -6), (8, 4, -2), "iron_dark"),
        ("shield_boss", (5, 8, -6), (7, 11, -4), "bronze_dark"),
        ("shield_rune_v", (5, 11, -6), (7, 15, -5), "bronze"),
        ("shield_rune_h", (4, 12, -6), (8, 13, -5), "bronze"),
        ("shield_strap_top", (4, 11, -3), (8, 12, 0), "leather_dark"),
        ("shield_strap_bot", (4, 7, -3), (8, 8, 0), "leather_dark"),
    ])
    bones = _base_bones() + [
        ("weapon", "hand_r", [-5, 9, 0]),
        ("shield", "forearm_l", [5, 10, -2]),
    ]
    return _spec(bones, cubes)


# ---------------------------------------------------------------------------
# Squelette lancier (2 blocs) : grand squelette, longue lance de chasse
# ---------------------------------------------------------------------------
def squelette_lancier_spec():
    bones = [
        ("body", "root", [0, 16, 0]), ("chest", "body", [0, 18, 0]),
        ("head", "chest", [0, 27, 0]),
        ("arm_l", "chest", [5, 26, 0]), ("forearm_l", "arm_l", [5, 18, 0]),
        ("hand_l", "forearm_l", [5, 11, 0]),
        ("arm_r", "chest", [-5, 26, 0]), ("forearm_r", "arm_r", [-5, 18, 0]),
        ("hand_r", "forearm_r", [-5, 11, 0]),
        ("leg_l", "body", [1.5, 16, 0]), ("shin_l", "leg_l", [1.5, 9, 0]),
        ("foot_l", "shin_l", [1.5, 2, 0]),
        ("leg_r", "body", [-1.5, 16, 0]), ("shin_r", "leg_r", [-1.5, 9, 0]),
        ("foot_r", "shin_r", [-1.5, 2, 0]),
        ("cloth_front", "body", [0, 16, -2]), ("cloth_back", "body", [0, 16, 2]),
        ("weapon", "hand_r", [-5, 11, 0]),
    ]
    cubes = []
    cubes += _cubes("body", [
        ("pelvis", (-3, 15, -2), (3, 18, 2), "bone_dark"),
        ("hip_l", (0, 14, -2), (3, 16, 2), "bone"),
        ("hip_r", (-3, 14, -2), (0, 16, 2), "bone"),
        ("belt", (-4, 16, -3), (4, 18, 3), "leather"),
        ("belt_buckle", (-1, 16, -4), (1, 18, -3), "bronze_dark"),
        ("belt_wrap", (-4, 15, -3), (4, 16, 3), "cloth_ochre"),
    ])
    cubes += _cubes("cloth_front", [
        ("lancier_rag_f1", (-3, 8, -3), (-1, 16, -2), "cloth_ochre"),
        ("lancier_rag_f2", (-1, 6, -3), (1, 16, -2), "cloth_ochre_dark"),
        ("lancier_rag_f3", (1, 9, -3), (3, 16, -2), "cloth_ochre"),
    ])
    cubes += _cubes("cloth_back", [
        ("lancier_rag_b1", (-3, 7, 2), (-1, 16, 3), "cloth_ochre_dark"),
        ("lancier_rag_b2", (-1, 9, 2), (2, 16, 3), "cloth_ochre"),
    ])
    cubes += _cubes("chest", [
        ("spine", (-1, 18, -1), (1, 27, 1), "bone_dark"),
        ("sternum", (-1, 19, -3), (1, 26, -1), "bone"),
        ("rib_l1", (1, 19, -2), (4, 20, 2), "bone"),
        ("rib_l2", (1, 22, -2), (4, 23, 2), "bone"),
        ("rib_l3", (1, 25, -2), (4, 26, 2), "bone"),
        ("rib_r1", (-4, 19, -2), (-1, 20, 2), "bone"),
        ("rib_r2", (-4, 22, -2), (-1, 23, 2), "bone"),
        ("rib_r3", (-4, 25, -2), (-1, 26, 2), "bone"),
        ("collar_l", (0, 26, -2), (4, 27, 0), "bone_dark"),
        ("collar_r", (-4, 26, -2), (0, 27, 0), "bone_dark"),
        ("stitched_mantle", (-5, 24, -3), (5, 27, 3), "leather_dark"),
        ("mantle_trim", (-5, 26, -4), (5, 27, 3), "cloth_ochre"),
        ("skin_cape", (-4, 21, 2), (4, 25, 4), "cloth_ochre_dark"),
        ("chest_badge", (-1, 21, -4), (1, 23, -3), "bronze_dark"),
    ])
    cubes += _cubes("head", [
        ("neck", (-1, 26, -1), (1, 28, 1), "bone_dark"),
        ("neck_knob", (-1, 27, -2), (1, 28, 2), "bone"),
        ("skull", (-3, 28, -3), (3, 34, 3), "skull"),
        ("brow", (-3, 31, -4), (3, 32, -3), "bone_dark"),
        ("cheek_l", (2, 27, -3), (3, 29, -2), "bone_dark"),
        ("cheek_r", (-3, 27, -3), (-2, 29, -2), "bone_dark"),
        ("jaw", (-2, 25, -3), (2, 27, -2), "bone"),
        ("teeth", (-1, 25, -4), (1, 26, -3), "teeth"),
        ("cowl", (-4, 30, 2), (4, 34, 4), "cloth_ochre_dark"),
        ("cowl_rim", (-4, 29, 3), (4, 30, 4), "cloth_ochre"),
        ("circlet", (-3, 31, -3), (3, 32, 3), "bronze_dark"),
        ("circlet_stud", (-1, 31, -4), (1, 33, -3), "bronze"),
    ])
    for side, sgn in (("l", 1), ("r", -1)):
        ax0, ax1 = (4, 6) if sgn > 0 else (-6, -4)
        jx0, jx1 = (4, 7) if sgn > 0 else (-7, -4)
        cubes += _cubes(f"arm_{side}", [
            (f"lancier_shoulder_{side}", (jx0, 25, -2), (jx1, 27, 2), "bone_dark"),
            (f"lancier_upper_arm_{side}", (ax0, 18, -1), (ax1, 26, 1), "bone"),
        ])
        cubes += _cubes(f"forearm_{side}", [
            (f"lancier_forearm_{side}", (ax0, 11, -1), (ax1, 18, 1), "bone"),
            (f"lancier_elbow_{side}", (jx0, 17, -2), (jx1, 19, 2), "bone_dark"),
            (f"lancier_bracer_{side}", (ax0, 11, -2), (ax1, 15, 2), "leather"),
        ])
        cubes += _cubes(f"hand_{side}", [
            (f"lancier_hand_{side}", (ax0, 8, -1), (ax1, 11, 1), "bone_dark"),
            (f"lancier_fingers_{side}", (ax0, 7, -2), (ax1, 9, 0), "bone"),
        ])
        lx0, lx1 = (0, 3) if sgn > 0 else (-3, 0)
        cubes += _cubes(f"leg_{side}", [
            (f"lancier_thigh_{side}", (lx0, 10, -1), (lx1, 16, 1), "bone"),
            (f"lancier_hip_{side}", (lx0, 14, -2), (lx1, 16, 2), "bone_dark"),
            (f"lancier_cuisse_{side}", (lx0, 11, -2), (lx1, 15, 0), "leather"),
        ])
        cubes += _cubes(f"shin_{side}", [
            (f"lancier_shin_{side}", (lx0, 3, -1), (lx1, 9, 1), "bone"),
            (f"lancier_knee_{side}", (lx0, 8, -2), (lx1, 10, 2), "bone_dark"),
            (f"lancier_wrap_{side}", (lx0, 3, -2), (lx1, 6, 2), "cloth_ochre_dark"),
        ])
        cubes += _cubes(f"foot_{side}", [
            (f"lancier_foot_{side}", (lx0, 0, -4), (lx1, 2, 2), "bone_dark"),
            (f"lancier_toe_a_{side}", (lx0, 0, -5), (lx0 + 1, 1, -4), "bone"),
            (f"lancier_toe_b_{side}", (lx1 - 1, 0, -5), (lx1, 1, -4), "bone"),
        ])
    cubes += _cubes("arm_l", [
        ("lancier_pad_l", (3, 25, -2), (8, 28, 2), "leather_dark"),
        ("lancier_pad_l_rim", (3, 27, -2), (8, 28, 2), "bronze_dark"),
    ])
    cubes += _cubes("weapon", [
        ("lancier_shaft", (-6, 0, -1), (-4, 36, 1), "wood"),
        ("lancier_shaft_butt", (-6, 0, -1), (-4, 2, 1), "iron_dark"),
        ("lancier_grip", (-6, 8, -1), (-4, 13, 1), "leather_dark"),
        ("lancier_grip_wrap", (-6, 9, -2), (-4, 11, 2), "leather"),
        ("lancier_socket", (-6, 34, -1), (-4, 37, 1), "iron_dark"),
        ("lancier_socket_trim", (-6, 35, -2), (-4, 36, 2), "bronze_dark"),
        ("lancier_blade", (-6, 37, -1), (-4, 42, 1), "blade"),
        ("lancier_edge", (-5, 37, 1), (-4, 41, 2), "blade_edge"),
        ("lancier_blade_tip", (-6, 42, -1), (-4, 45, 1), "blade_edge"),
        ("lancier_tassel_g", (-7, 32, -1), (-6, 36, 1), "cloth_ochre"),
        ("lancier_tassel_d", (-4, 32, -1), (-3, 35, 1), "cloth_ochre_dark"),
    ])
    return _spec(bones, cubes)


# ---------------------------------------------------------------------------
# Squelette archer (1,5 bloc) : capuche de mousse, carquois, arc ouvré
# ---------------------------------------------------------------------------
def squelette_archer_spec():
    cubes = _base_cubes("cloth_moss", "cloth_moss_dark", "leather")
    cubes += _cubes("chest", [
        ("jerkin", (-4, 16, -3), (4, 22, -2), "leather_dark"),
        ("jerkin_strap", (-4, 20, -3), (4, 22, -2), "leather"),
        ("jerkin_buckle", (-2, 18, -4), (0, 20, -3), "bronze_dark"),
        ("cowl_back", (-4, 22, 2), (4, 25, 4), "cloth_moss_dark"),
        ("cowl_shoulder", (-5, 21, -2), (5, 24, 3), "cloth_moss"),
        ("quiver_strap", (-4, 16, -3), (-2, 23, 3), "leather"),
    ])
    cubes += _cubes("body", [
        ("pouch_belt", (-4, 11, -3), (-2, 14, -2), "leather_dark"),
        ("knife_sheath", (2, 10, -3), (4, 15, -2), "leather_dark"),
    ])
    cubes += _cubes("head", [
        ("hood_top", (-4, 29, -4), (4, 32, 3), "cloth_moss"),
        ("hood_peak", (-2, 32, -2), (2, 34, 1), "cloth_moss_dark"),
        ("hood_back", (-4, 24, 2), (4, 30, 4), "cloth_moss"),
        ("hood_side_l", (3, 25, -3), (4, 30, 3), "cloth_moss_dark"),
        ("hood_side_r", (-4, 25, -3), (-3, 30, 3), "cloth_moss_dark"),
        ("hood_brim", (-4, 29, -5), (4, 30, -4), "cloth_moss_dark"),
        ("hood_trim", (-4, 28, -4), (4, 29, -3), "leather"),
    ])
    for side, sgn in (("l", 1), ("r", -1)):
        ax0, ax1 = (4, 6) if sgn > 0 else (-6, -4)
        px0, px1 = (4, 7) if sgn > 0 else (-7, -4)
        cubes += _cubes(f"arm_{side}", [
            (f"archer_pad_{side}", (px0, 21, -2), (px1, 23, 2), "leather_dark"),
        ])
        cubes += _cubes(f"forearm_{side}", [
            (f"archer_bracer_{side}", (ax0, 9, -2), (ax1, 14, 2), "leather"),
            (f"archer_bracer_rim_{side}", (ax0, 12, -2), (ax1, 13, 2), "cloth_moss_dark"),
        ])
    cubes += _cubes("quiver", [
        ("quiver_bag", (-5, 15, 3), (-2, 23, 5), "leather_dark"),
        ("quiver_rim", (-5, 22, 3), (-2, 24, 5), "leather"),
        ("quiver_band", (-5, 18, 3), (-2, 19, 5), "cloth_moss"),
        ("arrow_1", (-3, 24, 3), (-2, 29, 4), "wood"),
        ("arrow_2", (-5, 24, 4), (-4, 28, 5), "wood"),
        ("fletch_1", (-3, 27, 3), (-2, 30, 4), "arrow_feather"),
        ("fletch_2", (-5, 26, 4), (-4, 29, 5), "arrow_feather"),
    ])
    cubes += _cubes("bow", [
        ("bow_grip", (4, 7, -2), (6, 10, 0), "leather_dark"),
        ("bow_top1", (4, 10, -4), (6, 13, -2), "bow_wood"),
        ("bow_top2", (4, 13, -3), (6, 16, -1), "bow_wood"),
        ("bow_top_tip", (4, 16, -2), (6, 18, 0), "bow_wood"),
        ("bow_bot1", (4, 4, -4), (6, 7, -2), "bow_wood"),
        ("bow_bot2", (4, 1, -3), (6, 4, -1), "bow_wood"),
        ("bow_bot_tip", (4, -1, -2), (6, 1, 0), "bow_wood"),
        ("bow_string", (5, 0, 0), (6, 18, 1), "string_bright"),
        ("bow_wrap_top", (4, 9, -4), (6, 10, -2), "gold_dark"),
        ("bow_wrap_bot", (4, 4, -4), (6, 5, -2), "gold_dark"),
    ])
    cubes += _cubes("arrow", [
        ("arrow_shaft", (5, 9, -15), (6, 10, -1), "arrow_shaft"),
        ("arrow_head", (5, 9, -18), (6, 10, -15), "blade_edge"),
        ("arrow_fletch", (5, 8, -3), (6, 11, -1), "arrow_feather"),
    ])
    bones = _base_bones() + [
        ("quiver", "chest", [-2, 20, 4]),
        ("bow", "hand_l", [5, 9, 0]),
        ("arrow", "chest", [5, 9, 0]),
    ]
    return _spec(bones, cubes)


# ---------------------------------------------------------------------------
# Général squelette (2,5 blocs) : harnois noirci, cape pourpre, grand espadon
# ---------------------------------------------------------------------------
def squelette_general_spec():
    cubes = _base_cubes("cloth_king", "cloth_king_dark", "leather_dark")
    cubes += _cubes("chest", [
        ("harnois_top", (-5, 19, -4), (5, 25, -2), "iron_dark"),
        ("harnois_low", (-4, 15, -4), (4, 19, -2), "iron_dark"),
        ("harnois_ridge", (-1, 16, -5), (1, 24, -4), "iron"),
        ("harnois_back", (-5, 16, 2), (5, 25, 3), "iron_dark"),
        ("harnois_trim_top", (-5, 24, -4), (5, 26, -2), "gold_dark"),
        ("harnois_trim_mid", (-4, 18, -4), (4, 19, -2), "gold_dark"),
        ("harnois_sigil", (-1, 20, -5), (1, 23, -4), "rune_glow"),
        ("gorget", (-4, 24, -3), (4, 26, 3), "iron_dark"),
        ("gorget_trim", (-4, 25, -4), (4, 26, 3), "gold_dark"),
    ])
    cubes += _cubes("body", [
        ("fauld_front", (-4, 10, -4), (4, 15, -2), "iron_dark"),
        ("fauld_trim", (-4, 14, -4), (4, 15, -3), "gold_dark"),
        ("fauld_l", (3, 10, -3), (5, 15, 2), "iron_dark"),
        ("fauld_r", (-5, 10, -3), (-3, 15, 2), "iron_dark"),
        ("tasset_front", (-2, 6, -4), (2, 10, -3), "iron_dark"),
    ])
    cubes += _cubes("cloth_front", [
        ("tabard_king_f", (-2, 3, -4), (2, 10, -3), "cloth_king"),
        ("tabard_king_f_trim", (-2, 3, -4), (2, 4, -3), "gold_dark"),
    ])
    cubes += _cubes("cloth_back", [
        ("tabard_king_b", (-2, 4, 3), (2, 14, 4), "cloth_king_dark"),
    ])
    # Casque ouvert à crête et plumet pourpre (aucune couronne)
    cubes += _cubes("head", [
        ("ghelm_top", (-4, 30, -4), (4, 33, 3), "iron_dark"),
        ("ghelm_rim", (-4, 29, -5), (4, 30, -3), "gold_dark"),
        ("ghelm_nasal", (-1, 26, -4), (1, 30, -3), "iron"),
        ("ghelm_cheek_l", (3, 26, -4), (4, 30, -2), "iron_dark"),
        ("ghelm_cheek_r", (-4, 26, -4), (-3, 30, -2), "iron_dark"),
        ("ghelm_neck", (-4, 26, 2), (4, 32, 4), "iron_dark"),
        ("ghelm_neck_trim", (-4, 26, 3), (4, 27, 4), "gold_dark"),
        ("ghelm_crest", (-1, 33, -4), (1, 35, 4), "iron_dark"),
        ("ghelm_crest_trim", (-1, 34, -4), (1, 35, 4), "gold_dark"),
        ("gplume_1", (-1, 35, -3), (1, 38, 1), "cape"),
        ("gplume_2", (-1, 35, 1), (1, 37, 5), "cape_dark"),
        ("gplume_tail", (0, 31, 4), (1, 35, 6), "cape_dark"),
        ("ghelm_wing_l", (4, 31, -2), (6, 34, 1), "gold_dark"),
        ("ghelm_wing_r", (-6, 31, -2), (-4, 34, 1), "gold_dark"),
    ])
    for side, sgn in (("l", 1), ("r", -1)):
        ax0, ax1 = (4, 6) if sgn > 0 else (-6, -4)
        px0, px1 = (4, 9) if sgn > 0 else (-9, -4)
        lx0p, lx1p = (4, 8) if sgn > 0 else (-8, -4)
        sx0, sx1 = (5, 10) if sgn > 0 else (-10, -5)
        cubes += _cubes(f"arm_{side}", [
            (f"gpauldron_{side}", (px0, 23, -3), (px1, 27, 3), "iron_dark"),
            (f"gpauldron_lame_{side}", (lx0p, 21, -3), (lx1p, 24, 2), "iron"),
            (f"gpauldron_trim_{side}", (px0, 26, -3), (px1, 27, 3), "gold_dark"),
            (f"gpauldron_spike_{side}", (sx0, 26, -2), (sx1, 29, 1), "iron_dark"),
        ])
        cubes += _cubes(f"forearm_{side}", [
            (f"gvambrace_{side}", (ax0, 9, -2), (ax1, 14, 2), "iron_dark"),
            (f"gvambrace_trim_{side}", (ax0, 12, -2), (ax1, 13, 2), "gold_dark"),
        ])
        cubes += _cubes(f"hand_{side}", [
            (f"ggauntlet_{side}", (ax0, 5, -2), (ax1, 9, 1), "iron_dark"),
        ])
        lx0, lx1 = (0, 3) if sgn > 0 else (-3, 0)
        cubes += _cubes(f"leg_{side}", [
            (f"gcuisse_{side}", (lx0, 9, -2), (lx1, 13, 0), "iron_dark"),
            (f"gknee_{side}", (lx0, 7, -3), (lx1, 9, 2), "iron"),
        ])
        cubes += _cubes(f"shin_{side}", [
            (f"ggreave_{side}", (lx0, 2, -2), (lx1, 8, 0), "iron_dark"),
            (f"ggreave_trim_{side}", (lx0, 5, -2), (lx1, 6, 0), "gold_dark"),
        ])
        cubes += _cubes(f"foot_{side}", [
            (f"gsabaton_{side}", (lx0, 0, -5), (lx1, 3, 2), "iron_dark"),
        ])
    # Cape pourpre en lambeaux, découpée en deux os (haut + bas) pour un
    # battement physique décalé, avec col de fourrure sombre.
    cubes += _cubes("cape", [
        ("cape_upper", (-5, 12, 4), (5, 22, 5), "cape"),
        ("cape_fold_l", (-5, 13, 5), (-3, 21, 6), "cape_dark"),
        ("cape_fold_r", (3, 13, 5), (5, 21, 6), "cape_dark"),
        ("cape_shoulder", (-6, 21, 3), (6, 24, 5), "fur_dark"),
        ("cape_clasp", (-2, 22, 5), (2, 24, 6), "gold_dark"),
    ])
    cubes += _cubes("cape_lower", [
        ("cape_lower_main", (-5, 5, 4), (5, 13, 5), "cape"),
        ("cape_lower_fold_l", (-5, 6, 5), (-2, 12, 6), "cape_dark"),
        ("cape_lower_fold_r", (2, 6, 5), (5, 12, 6), "cape_dark"),
        ("cape_tatter_1", (-5, 1, 4), (-3, 5, 5), "cape_dark"),
        ("cape_tatter_2", (-1, 1, 4), (0, 5, 5), "cape"),
        ("cape_tatter_3", (2, 2, 4), (5, 6, 5), "cape_dark"),
    ])
    cubes += _cubes("weapon", [
        ("great_pommel", (-6, 2, -1), (-4, 4, 1), "gold_dark"),
        ("great_grip", (-6, 4, -1), (-4, 10, 1), "leather_dark"),
        ("great_grip_wrap", (-6, 5, -2), (-4, 8, 2), "leather"),
        ("great_guard", (-9, 10, -2), (-1, 12, 2), "gold_dark"),
        ("great_guard_core", (-5, 10, -2), (-4, 12, 2), "iron"),
        ("great_blade", (-7, 12, -1), (-3, 32, -0), "blade_dark"),
        ("great_fuller", (-6, 13, -2), (-5, 30, -1), "iron"),
        ("great_rune", (-5, 16, -2), (-4, 29, -1), "rune_glow"),
        ("great_edge", (-3, 12, -1), (-2, 31, 0), "blade"),
        ("great_tip", (-6, 32, -1), (-4, 36, 0), "blade"),
    ])
    bones = _base_bones() + [
        ("weapon", "hand_r", [-5, 9, 0]),
        ("cape", "chest", [0, 24, 4]),
        ("cape_lower", "cape", [0, 13, 4]),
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


# ---------------------------------------------------------------------------
# Anti-z-fighting : mêmes règles que les coffres (faces coplanaires visibles)
# ---------------------------------------------------------------------------
def _conflicts(spec):
    cubes = spec["cubes"]; out = []
    for a, ca in enumerate(cubes):
        fa, ta = ca["from"], ca["to"]
        for b in range(a + 1, len(cubes)):
            cb = cubes[b]; fb, tb = cb["from"], cb["to"]
            for axis in range(3):
                o1, o2 = [i for i in range(3) if i != axis]
                lo1, hi1 = max(fa[o1], fb[o1]), min(ta[o1], tb[o1])
                lo2, hi2 = max(fa[o2], fb[o2]), min(ta[o2], tb[o2])
                if lo1 >= hi1 or lo2 >= hi2:
                    continue
                for plane in sorted({fa[axis], ta[axis]} & {fb[axis], tb[axis]}):
                    hidden = False
                    for c, cc in enumerate(cubes):
                        if c in (a, b):
                            continue
                        fc, tc = cc["from"], cc["to"]
                        if fc[axis] < plane < tc[axis] and \
                           fc[o1] <= lo1 and tc[o1] >= hi1 and \
                           fc[o2] <= lo2 and tc[o2] >= hi2:
                            hidden = True
                            break
                    if not hidden:
                        out.append((a, b, axis, plane))
    return out


def _volume(c):
    return (c["to"][0] - c["from"][0]) * (c["to"][1] - c["from"][1]) * (c["to"][2] - c["from"][2])


def _shift(c, axis, d):
    c["from"][axis] = round(c["from"][axis] + d, 4)
    c["to"][axis] = round(c["to"][axis] + d, 4)


def resolve_coplanar(spec, step=0.0004):
    """Décale chaque cube d'un epsilon unique (<= 0,03 unité, invisible) :
    plus aucune face n'est strictement coplanaire, donc zéro z-fighting, tout
    en conservant des tailles entières pour l'atlas UV (comme les boss)."""
    cubes = spec["cubes"]
    n = len(cubes)
    for i, c in enumerate(cubes):
        d = round((i - (n - 1) / 2.0) * step, 5)
        for axis in range(3):
            c["from"][axis] = round(c["from"][axis] + d, 5)
            c["to"][axis] = round(c["to"][axis] + d, 5)
    remaining = _conflicts(spec)
    if remaining:
        raise RuntimeError("faces coplanaires irréductibles: %s" % remaining[:6])
    return spec


def coplanar_conflicts(spec):
    return _conflicts(spec)
