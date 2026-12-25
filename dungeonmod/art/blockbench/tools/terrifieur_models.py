"""Modèle Blockbench du Terrifieur : grand spectre décharné à la fourche traînante.

Refonte pour coller à l'angoisse d'un Mangemort : silhouette beaucoup plus
fine et haute (~2,5 blocs), longue robe de bure noire réduite à des lambeaux
flottants, capuche profonde et pointue, visage cadavérique rongé de
l'intérieur (pas de sang : chair gris-vert nécrosée et creusée), longs bras
osseux, et surtout sa **fourche en fer rouillé** traînée au sol derrière lui
— ce qui le distingue immédiatement des autres créatures du donjon.

Repère : Y haut, avant = -Z, gauche = +X, 16 unités = 1 bloc.
Tous les cubes ont des dimensions entières pour un dépliage UV exact.
"""
from __future__ import annotations


def _cubes(bone, rows):
    return [(bone, name, tuple(fr), tuple(to), mat) for name, fr, to, mat in rows]


def _spec(bones, cubes):
    out_bones = []
    for b in bones:
        entry = {"name": b[0], "parent": b[1], "pivot": list(b[2])}
        if len(b) > 3 and b[3] is not None:
            entry["rotation"] = list(b[3])
        out_bones.append(entry)
    return {
        "bones": out_bones,
        "cubes": [
            {"bone": b, "name": n, "from": list(fr), "to": list(to), "mat": m}
            for b, n, fr, to, m in cubes
        ],
    }


def terrifieur_spec():
    bones = [
        ("body", "root", [0, 24, 0]),
        ("chest", "body", [0, 33, 0]),
        ("head", "chest", [0, 38, 0]),
        ("jaw", "head", [0, 38, -2]),
        ("arm_l", "chest", [4, 34, 0]),
        ("forearm_l", "arm_l", [5, 25, 0]),
        ("hand_l", "forearm_l", [5, 15, 0]),
        ("arm_r", "chest", [-4, 34, 0]),
        ("forearm_r", "arm_r", [-5, 25, 0]),
        ("hand_r", "forearm_r", [-5, 15, 0]),
        # La fourche est tenue dans la main droite et inclinée pour traîner au sol.
        ("fourche", "hand_r", [-5, 15, 0.5], [-26, 0, -10]),
        ("tail_front", "body", [0, 22, -2]),
        ("tail_back", "body", [0, 22, 2]),
        ("tail_l", "body", [4, 22, 0]),
        ("tail_r", "body", [-4, 22, 0]),
        ("wisp_l", "tail_l", [5, 6, 0]),
        ("wisp_r", "tail_r", [-5, 6, 0]),
    ]
    cubes = []

    # ------------------------------------------------------------------
    # Torse fin et voûté : bure noire superposée, taille étranglée, chaînes
    # ------------------------------------------------------------------
    cubes += _cubes("body", [
        ("robe_core", (-4, 20, -2.5), (4, 35, 2.5), "robe_dark"),
        ("robe_belly", (-3.5, 21, -3), (3.5, 30, 2), "robe"),
        ("robe_flank_l", (3.5, 20, -2), (4.5, 34, 2), "robe_dark"),
        ("robe_flank_r", (-4.5, 20, -2), (-3.5, 34, 2), "robe_dark"),
        ("robe_back_core", (-3.5, 20, 2.5), (3.5, 34, 3.5), "robe_dark"),
        ("robe_back_fold", (-1.5, 18, 3.5), (1.5, 33, 4.5), "robe"),
        ("front_placket_l", (-4, 21, -3), (-1, 34, -2), "robe"),
        ("front_placket_r", (1, 22, -3), (4, 34, -2), "robe_dark"),
        ("front_placket_edge", (-1, 20, -3), (1, 35, -2), "robe_trim"),
        ("waist_sash", (-4, 24, -3), (4, 26, 3), "robe_trim"),
        ("sash_buckle", (-1, 24, -4), (1, 26, -3), "silver_dark"),
        ("sash_gem", (-1, 25, -5), (1, 26, -4), "soul_glow"),
        ("chain_l_a", (-2, 20, -4), (-1, 24, -3), "silver_dark"),
        ("chain_l_b", (-2, 17, -4), (-1, 20, -3), "silver"),
        ("chain_r_a", (1, 19, -4), (2, 24, -3), "silver_dark"),
        ("chain_r_b", (1, 16, -4), (2, 19, -3), "silver"),
        ("soul_charm", (-1, 14, -4), (1, 16, -3), "silver"),
        ("soul_charm_gem", (-1, 15, -5), (1, 16, -4), "soul_glow"),
        ("robe_inner_shadow", (-2, 16, -1), (2, 21, 1), "robe_inner"),
        ("thin_rag_l", (3, 17, -2), (4, 22, -1), "robe_dark"),
        ("thin_rag_r", (-4, 18, -2), (-3, 22, -1), "robe_dark"),
    ])

    # ------------------------------------------------------------------
    # Capeline étroite et collet, lambeaux d'épaules
    # ------------------------------------------------------------------
    cubes += _cubes("chest", [
        ("mantle_core", (-5, 33, -3), (5, 36, 3), "robe_dark"),
        ("mantle_top", (-4, 35, -4), (4, 37, 4), "robe"),
        ("mantle_l", (4, 32, -3), (6, 36, 3), "robe"),
        ("mantle_r", (-6, 32, -3), (-4, 36, 3), "robe"),
        ("mantle_trim_l", (4, 35, -4), (6, 36, 4), "robe_trim"),
        ("mantle_trim_r", (-6, 35, -4), (-4, 36, 4), "robe_trim"),
        ("shoulder_rag_l1", (4, 27, -3), (5, 33, -1), "robe_dark"),
        ("shoulder_rag_l2", (5, 26, 0), (6, 32, 2), "robe"),
        ("shoulder_rag_l3", (3, 28, 2), (5, 34, 4), "robe_dark"),
        ("shoulder_rag_r1", (-5, 27, -3), (-4, 33, -1), "robe_dark"),
        ("shoulder_rag_r2", (-6, 26, 0), (-5, 32, 2), "robe"),
        ("shoulder_rag_r3", (-5, 28, 2), (-3, 34, 4), "robe_dark"),
        ("cowl_back", (-4, 36, 1), (4, 39, 4), "robe_dark"),
        ("cowl_l", (2, 36, -2), (5, 38, 3), "robe"),
        ("cowl_r", (-5, 36, -2), (-2, 38, 3), "robe"),
        ("cowl_front_l", (2, 36, -4), (4, 37, -2), "robe_dark"),
        ("cowl_front_r", (-4, 36, -4), (-2, 37, -2), "robe_dark"),
        ("collar_clasp", (-1, 35, -5), (1, 36, -4), "silver_dark"),
        ("collar_gem", (-1, 35, -6), (1, 36, -5), "soul_glow"),
        ("collar_rune_l", (2, 35, -5), (3, 36, -4), "silver_runes"),
        ("collar_rune_r", (-3, 35, -5), (-2, 36, -4), "silver_runes"),
        ("back_rag_l", (1, 29, 3), (3, 35, 4), "robe"),
        ("back_rag_r", (-3, 29, 3), (-1, 35, 4), "robe_dark"),
    ])

    # ------------------------------------------------------------------
    # Tête : visage émacié rongé par l'angoisse dans une haute capuche
    # ------------------------------------------------------------------
    cubes += _cubes("head", [
        ("neck", (-1, 36, -1), (1, 39, 1), "pale_dark"),
        ("face_skull", (-2.5, 39, -3), (2.5, 44, -2), "pale_skin"),
        ("mouth_cavity", (-1.5, 37, -3), (1.5, 39, -2), "void"),
        ("upper_lip", (-1.5, 39, -4), (1.5, 40, -3), "pale_dark"),
        ("nostril", (-0.5, 39, -4), (0.5, 40, -3), "void"),
        ("brow_ridge", (-3, 42, -4), (3, 43, -3), "pale_dark"),
        ("socket_l", (0.5, 40, -4), (1.5, 42, -3), "void"),
        ("socket_r", (-1.5, 40, -4), (-0.5, 42, -3), "void"),
        ("eye_l", (0.5, 40, -5), (1.5, 41, -4), "soul_glow"),
        ("eye_r", (-1.5, 40, -5), (-0.5, 41, -4), "soul_glow"),
        ("nose_bridge", (-0.5, 40, -4), (0.5, 42, -3), "pale_light"),
        ("cheek_l", (1.5, 40, -4), (2.5, 41, -3), "pale_dark"),
        ("cheek_r", (-2.5, 39, -4), (-1.5, 41, -3), "pale_dark"),
        ("rot_cheek_l", (1.5, 39, -4), (2.5, 40, -3), "rot"),
        ("rot_temple_l", (1.5, 42, -4), (2.5, 44, -3), "rot"),
        ("temple_strand_r", (-3, 42, -3.5), (-2, 44, -2.5), "pale_dark"),
        # Haute capuche pointue
        ("hood_back_main", (-4, 35, 0), (4, 45, 4), "robe_dark"),
        ("hood_top", (-3.5, 44, -2), (3.5, 47, 4), "robe"),
        ("hood_peak", (-2, 46, 0), (2, 48, 4), "robe_dark"),
        ("hood_peak_tip", (-1, 47, 3), (1, 49, 6), "robe_dark"),
        ("hood_side_l", (2, 37, -3), (4, 45, 3), "robe_dark"),
        ("hood_side_r", (-4, 37, -3), (-2, 45, 3), "robe_dark"),
        ("hood_brow_l", (1.5, 43, -4), (3.5, 46, -2), "robe"),
        ("hood_brow_r", (-3.5, 43, -4), (-1.5, 46, -2), "robe"),
        ("hood_brim", (-3.5, 45, -4), (3.5, 47, -2), "robe_dark"),
        ("hood_band", (-3.5, 44, -4), (3.5, 45, -3), "silver_dark"),
        ("hood_sigil", (-1, 44, -5), (1, 45, -4), "silver_runes"),
        ("hood_inner_l", (1.5, 38, -3), (2.5, 44, 0), "robe_inner"),
        ("hood_inner_r", (-2.5, 38, -3), (-1.5, 44, 0), "robe_inner"),
        ("hood_inner_back", (-3, 37, -1), (3, 44, 1), "robe_inner"),
        ("hood_drape_l", (3, 30, -2), (4, 39, 3), "robe"),
        ("hood_drape_r", (-4, 30, -2), (-3, 39, 3), "robe"),
        ("hood_tatter_l", (3, 26, -1), (4, 31, 2), "robe_dark"),
        ("hood_tatter_r", (-4, 26, -1), (-3, 31, 2), "robe_dark"),
        ("hood_front_rag_l", (2, 37, -4), (3, 42, -2), "robe_dark"),
        ("hood_front_rag_r", (-3, 37, -4), (-2, 42, -2), "robe_dark"),
    ])

    cubes += _cubes("jaw", [
        ("jaw_bone", (-1.5, 36, -3), (1.5, 38, -2), "pale_skin"),
        ("chin_tip", (-1, 35, -3), (1, 36, -2), "pale_skin"),
        ("lower_lip", (-1.5, 38, -4), (1.5, 39, -3), "pale_dark"),
        ("rot_jaw_r", (-1.5, 36, -4), (-0.5, 38, -3), "rot"),
        ("rot_chin", (-0.5, 35, -4), (0.5, 36, -3), "rot"),
    ])

    # ------------------------------------------------------------------
    # Bras allongés, manches en lambeaux et grandes mains osseuses
    # ------------------------------------------------------------------
    for side, sgn in (("l", 1), ("r", -1)):
        def X(a, b, s=sgn):
            lo, hi = sorted((a * s, b * s))
            return lo, hi

        def rc(bone, name, fx, fy, fz, tx, ty, tz, mat, s=sgn):
            lo, hi = X(fx, tx, s)
            return (bone, name, (lo, fy, fz), (hi, ty, tz), mat)

        cubes += [
            rc(f"arm_{side}", f"shoulder_sleeve_{side}", 3.5, 32, -2, 5.5, 36, 2, "robe"),
            rc(f"arm_{side}", f"upper_sleeve_{side}", 4, 25, -2, 6, 33, 2, "robe_dark"),
            rc(f"arm_{side}", f"upper_fold_{side}", 4, 27, -3, 5, 31, -2, "robe_trim"),
            rc(f"arm_{side}", f"upper_drape_{side}", 5, 22, -1, 6, 28, 2, "robe"),
            rc(f"forearm_{side}", f"fore_sleeve_{side}", 4, 16, -2, 6, 25, 2, "robe"),
            rc(f"forearm_{side}", f"fore_fold_{side}", 4, 19, -3, 5, 23, -2, "robe_trim"),
            rc(f"forearm_{side}", f"cuff_{side}", 4, 15, -2, 6, 17, 2, "robe_dark"),
            rc(f"forearm_{side}", f"sleeve_tatter_{side}_a", 4, 12, -2, 5, 16, -1, "robe_dark"),
            rc(f"forearm_{side}", f"sleeve_tatter_{side}_b", 5, 11, 0, 6, 16, 2, "robe"),
            rc(f"forearm_{side}", f"sleeve_tatter_{side}_c", 4, 13, 1, 5, 17, 2, "robe_trim"),
            rc(f"hand_{side}", f"palm_{side}", 4, 12, -1, 6, 15, 1, "pale_skin"),
            rc(f"hand_{side}", f"finger_{side}_1", 4, 9, -2, 5, 12, -1, "pale_dark"),
            rc(f"hand_{side}", f"finger_{side}_2", 5, 8, -1, 6, 12, 0, "pale_skin"),
            rc(f"hand_{side}", f"finger_{side}_3", 6, 9, 0, 7, 12, 1, "pale_dark"),
            rc(f"hand_{side}", f"thumb_{side}", 3, 11, 0, 4, 13, 1, "pale_skin"),
            rc(f"hand_{side}", f"knuckle_{side}", 4, 14, -2, 6, 15, -1, "pale_dark"),
        ]

    # ------------------------------------------------------------------
    # Fourche en bois noirci à tête de fer rouillé, traînée au sol
    # (géométrie verticale autour du pivot de la main, inclinée par l'os)
    # ------------------------------------------------------------------
    cubes += _cubes("fourche", [
        ("fourche_shaft_top", (-5.5, 16, 0), (-4.5, 33, 1), "wood_dark"),
        ("fourche_shaft_mid", (-5.5, 4, 0), (-4.5, 16, 1), "wood_dark"),
        ("fourche_shaft_low", (-5.5, -3, 0), (-4.5, 4, 1), "wood_dark"),
        ("fourche_wrap_a", (-6, 13, -1), (-4, 16, 2), "leather_dark"),
        ("fourche_wrap_b", (-6, 8, -1), (-4, 10, 2), "leather"),
        ("fourche_cap", (-5.5, 33, 0), (-4.5, 34, 1), "iron_dark"),
        ("fourche_rag_a", (-6, 1, 1), (-5, 6, 2), "robe_trim"),
        ("fourche_rag_b", (-5, -2, 1), (-4, 3, 2), "robe_dark"),
        ("fourche_socket", (-6, -5, -1), (-4, -2, 2), "iron_rust"),
        ("fourche_fork_base", (-8, -5, -1), (-2, -4, 2), "iron_dark"),
        ("fourche_tine_l", (-8, -11, -1), (-7, -4, 0), "iron_rust"),
        ("fourche_tine_c", (-5.5, -13, -1), (-4.5, -4, 0), "iron_rust"),
        ("fourche_tine_r", (-3, -11, -1), (-2, -4, 0), "iron_rust"),
        ("fourche_tine_barb_l", (-9, -10, -1), (-8, -9, 0), "iron_rust"),
        ("fourche_tine_barb_r", (-2, -10, -1), (-1, -9, 0), "iron_rust"),
    ])

    # ------------------------------------------------------------------
    # Bas de robe : longs lambeaux effilés et volutes de brume froide
    # ------------------------------------------------------------------
    cubes += _cubes("tail_front", [
        ("hem_front_c", (-1.5, 10, -3), (1.5, 22, -1), "robe"),
        ("hem_front_l", (1.5, 13, -3), (3.5, 22, -1), "robe_dark"),
        ("hem_front_r", (-3.5, 13, -3), (-1.5, 22, -1), "robe_dark"),
        ("hem_tatter_f1", (-1, 4, -3), (1, 10, -1), "robe_dark"),
        ("hem_tatter_f2", (1, 6, -3), (3, 12, -1), "robe"),
        ("hem_tatter_f3", (-3, 7, -3), (-1, 13, -1), "robe_dark"),
        ("hem_tatter_f4", (-1, 8, -2), (1, 13, -1), "robe"),
    ])
    cubes += _cubes("tail_back", [
        ("hem_back_c", (-2, 8, 2), (2, 22, 4), "robe_dark"),
        ("hem_back_l", (2, 11, 2), (4, 22, 4), "robe"),
        ("hem_back_r", (-4, 10, 2), (-2, 22, 4), "robe"),
        ("hem_tatter_b1", (-1.5, 3, 2), (0.5, 9, 4), "robe_dark"),
        ("hem_tatter_b2", (0.5, 4, 2), (2.5, 10, 4), "robe"),
        ("hem_tatter_b3", (-3.5, 5, 2), (-1.5, 11, 4), "robe_dark"),
        ("hem_tatter_b4", (2.5, 6, 2), (4.5, 12, 4), "robe"),
    ])
    cubes += _cubes("tail_l", [
        ("robe_side_l", (3, 10, -1), (5, 22, 2), "robe_dark"),
        ("side_tatter_l", (4, 6, -1), (6, 12, 1), "robe"),
    ])
    cubes += _cubes("tail_r", [
        ("robe_side_r", (-5, 10, -1), (-3, 22, 2), "robe_dark"),
        ("side_tatter_r", (-6, 6, -1), (-4, 12, 1), "robe"),
    ])
    cubes += _cubes("wisp_l", [
        ("wisp_l_1", (5, 1, -1), (6, 6, 1), "wisp"),
        ("wisp_l_2", (4, 2, 0), (5, 7, 1), "wisp_dark"),
        ("wisp_l_3", (6, 0, -1), (7, 5, 0), "wisp_dark"),
    ])
    cubes += _cubes("wisp_r", [
        ("wisp_r_1", (-6, 1, -1), (-5, 6, 1), "wisp"),
        ("wisp_r_2", (-5, 2, 0), (-4, 7, 1), "wisp_dark"),
        ("wisp_r_3", (-7, 0, -1), (-6, 5, 0), "wisp_dark"),
    ])

    return _spec(bones, cubes)
