"""Modèles Blockbench de l'Araignée de l'Intendant et de ses mini-araignées.

Repère GeckoLib/Bedrock : Y haut, avant = -Z, gauche = +X, 16 unités = 1 bloc.
Comme le Terrifieur, tous les cubes ont des dimensions entières pour un
dépliage UV exact ; le pipeline miroir X de Blockbench est appliqué par
`bb_pipeline.build_model`.

L'araignée géante possède 8 pattes articulées en trois segments (fémur, tibia,
tarse), un corps cuirassé, une tête à 6 yeux luisants et crochets à venin, un
gros abdomen orné d'un sablier doré (glowmask) et une poche à œufs sous
l'abdomen. Les mini-araignées reprennent la même silhouette en plus trapu.
"""
from __future__ import annotations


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


def _cubes(bone, rows):
    return [(bone, name, tuple(fr), tuple(to), mat) for name, fr, to, mat in rows]


def _side_box(bone, name, s, x1, x2, y1, y2, z1, z2, mat):
    """Cube sur le côté s (+1 gauche/+X, -1 droite/-X) ; coordonnées x croissantes en valeur absolue."""
    lo = min(s * x1, s * x2)
    hi = max(s * x1, s * x2)
    return (bone, name, (lo, y1, z1), (hi, y2, z2), mat)


# ===========================================================================
# Araignée géante (boss)
# ===========================================================================

def araignee_spec():
    bones = [
        ("body", "root", [0, 10, 0]),
        ("thorax", "body", [0, 11, -1]),
        ("head", "thorax", [0, 10, -6]),
        ("fang_l", "head", [2, 8, -8]),
        ("fang_r", "head", [-2, 8, -8]),
        ("palp_l", "head", [3, 8, -7]),
        ("palp_r", "head", [-3, 8, -7]),
        ("abdomen", "body", [0, 11, 3]),
        ("spinneret", "abdomen", [0, 7, 14]),
        ("sac", "abdomen", [0, 4, 8]),
        # Histoire de l'Intendant : demi-masque de porcelaine fissuré et
        # clé de remontoir de boîte à musique plantée dans l'abdomen.
        ("masque", "head", [1, 10, -11]),
        ("cle_lation", "abdomen", [0, 18, 9]),
        # Fil de soie modèle : chaîne de 4 segments qui se déploie et ondule
        # dans l'animation `descend` (assez long pour traverser le plafond).
        ("fil_a", "abdomen", [0, 18, 8]),
        ("fil_b", "fil_a", [0, 42, 8]),
        ("fil_c", "fil_b", [0, 66, 8]),
        ("fil_d", "fil_c", [0, 88, 8]),
    ]
    # 4 paires de pattes : z d'attache du devant vers l'arrière.
    leg_z = [-6, -3, 1, 4]
    for side, s in (("l", 1), ("r", -1)):
        for i, z0 in enumerate(leg_z):
            bones += [
                (f"leg_{side}{i}_a", "thorax", [s * 4, 11, z0]),
                (f"leg_{side}{i}_b", f"leg_{side}{i}_a", [s * 11, 13, z0]),
                (f"leg_{side}{i}_c", f"leg_{side}{i}_b", [s * 16, 6, z0]),
            ]

    cubes = []

    # ------------------------------------------------------------------
    # Thorax cuirassé
    # ------------------------------------------------------------------
    cubes += _cubes("thorax", [
        ("thorax_core", (-4, 8, -5), (4, 14, 0), "chitine"),
        ("thorax_top", (-3, 14, -4), (3, 16, -1), "chitine_clair"),
        ("thorax_under", (-3, 6, -4), (3, 8, 0), "chitine_dark"),
        ("thorax_side_l", (4, 9, -4), (5, 13, -1), "chitine_dark"),
        ("thorax_side_r", (-5, 9, -4), (-4, 13, -1), "chitine_dark"),
        ("thorax_waist", (-3, 9, 0), (3, 13, 3), "chitine_dark"),
        ("thorax_collar", (-2, 9, -7), (2, 12, -5), "chitine_dark"),
        ("thorax_brow", (-3, 13, -6), (3, 15, -4), "chitine_clair"),
        ("thorax_plate_l", (-2, 16, -3), (-1, 17, -1), "marquage"),
        ("thorax_plate_r", (1, 16, -3), (2, 17, -1), "marquage"),
        ("thorax_plate_c", (-1, 16, -4), (1, 17, -2), "chitine_clair"),
        ("thorax_spine_l", (3, 15, -3), (4, 16, -2), "chitine_dark"),
        ("thorax_spine_r", (-4, 15, -3), (-3, 16, -2), "chitine_dark"),
        ("thorax_flank_l", (4, 11, -3), (5, 12, 0), "chitine"),
        ("thorax_flank_r", (-5, 11, -3), (-4, 12, 0), "chitine"),
    ])

    # ------------------------------------------------------------------
    # Tête : 6 yeux luisants, plaque frontale, chélicères
    # ------------------------------------------------------------------
    cubes += _cubes("head", [
        ("head_core", (-3, 7, -9), (3, 12, -6), "chitine_dark"),
        ("head_face", (-2, 8, -10), (2, 11, -9), "chitine"),
        ("head_clypeus", (-1, 8, -10), (1, 9, -9), "chitine_clair"),
        ("head_brow", (-3, 11, -10), (3, 12, -8), "chitine_dark"),
        ("head_cheek_l", (2, 7, -9), (3, 10, -7), "chitine"),
        ("head_cheek_r", (-3, 7, -9), (-2, 10, -7), "chitine"),
        ("head_chelicera", (-2, 6, -10), (2, 8, -8), "chitine_dark"),
        ("head_chelicera_l", (1, 6, -10), (2, 7, -9), "chitine"),
        ("head_chelicera_r", (-2, 6, -10), (-1, 7, -9), "chitine"),
        ("head_pore_l", (1, 6, -10), (2, 7, -9), "venin"),
        ("head_pore_r", (-2, 6, -10), (-1, 7, -9), "venin"),
        # yeux (débordent devant la face, glowmask) : 2 grands + 4 petits
        ("eye_l_big", (1, 9, -11), (2, 10, -10), "oeil"),
        ("eye_r_big", (-2, 9, -11), (-1, 10, -10), "oeil"),
        ("eye_l_top", (2, 10, -11), (3, 11, -10), "oeil"),
        ("eye_r_top", (-3, 10, -11), (-2, 11, -10), "oeil"),
        ("eye_l_low", (2, 8, -11), (3, 9, -10), "oeil"),
        ("eye_r_low", (-3, 8, -11), (-2, 9, -10), "oeil"),
        ("eye_l_side", (3, 9, -10), (4, 10, -9), "oeil"),
        ("eye_r_side", (-4, 9, -10), (-3, 10, -9), "oeil"),
        ("head_cicatrice", (-1, 12, -9), (1, 13, -8), "cicatrice"),
    ])

    # ------------------------------------------------------------------
    # Demi-masque de porcelaine fissuré (œil luisant + larme de teal),
    # rubans noués autour du crâne : trace du temps où elle était la muse
    # de l'Intendant, à jamais liée à son piano.
    # ------------------------------------------------------------------
    cubes += _cubes("masque", [
        ("masque_plat_a", (0, 9, -12), (1, 12, -11), "porcelaine"),
        ("masque_plat_b", (1, 11, -12), (3, 12, -11), "porcelaine"),
        ("masque_plat_c", (2, 10, -12), (3, 11, -11), "porcelaine"),
        ("masque_plat_d", (1, 9, -12), (2, 10, -11), "porcelaine_ombre"),
        ("masque_oeil", (1, 10, -12), (2, 11, -11), "oeil"),
        ("masque_larme", (1, 8, -12), (2, 9, -11), "larme"),
        ("masque_joue_a", (0, 8, -12), (1, 9, -11), "porcelaine_ombre"),
        ("masque_joue_b", (1, 7, -12), (3, 8, -11), "porcelaine_ombre"),
        ("masque_haut", (0, 12, -11), (3, 13, -10), "porcelaine_clair"),
        ("masque_or_bord", (3, 9, -12), (4, 12, -11), "or_ancien"),
        ("masque_or_haut", (0, 12, -12), (3, 13, -11), "or_ancien"),
        ("masque_or_menton", (1, 6, -12), (3, 7, -11), "or_ancien"),
        ("masque_fissure_a", (2, 11, -13), (3, 12, -12), "porcelaine_ombre"),
        ("masque_fissure_b", (1, 9, -13), (2, 10, -12), "porcelaine_ombre"),
        ("masque_eclat", (3, 12, -12), (4, 13, -11), "porcelaine_ombre"),
        ("masque_ruban_a", (3, 10, -11), (4, 11, -8), "ruban"),
        ("masque_ruban_b", (3, 9, -8), (4, 10, -6), "ruban_sombre"),
        ("masque_noeud", (3, 9, -7), (4, 11, -6), "ruban_or"),
    ])

    # Crochets à venin
    for side, s in (("l", 1), ("r", -1)):
        b = f"fang_{side}"
        cubes += [
            _side_box(b, f"fang_base_{side}", s, 1, 3, 5, 8, -10, -8, "chitine_dark"),
            _side_box(b, f"fang_mid_{side}", s, 1, 2, 3, 5, -11, -9, "chitine"),
            _side_box(b, f"fang_tip_{side}", s, 1, 2, 1, 3, -11, -10, "venin"),
            _side_box(b, f"fang_tip_edge_{side}", s, 1, 2, 0, 1, -11, -10, "venin_clair"),
        ]

    # Pédipalpes recourbés
    for side, s in (("l", 1), ("r", -1)):
        b = f"palp_{side}"
        cubes += [
            _side_box(b, f"palp_base_{side}", s, 3, 4, 6, 8, -9, -7, "chitine"),
            _side_box(b, f"palp_mid_{side}", s, 4, 5, 5, 7, -10, -8, "chitine_clair"),
            _side_box(b, f"palp_tip_{side}", s, 4, 5, 4, 5, -11, -9, "chitine_dark"),
        ]

    # ------------------------------------------------------------------
    # Pattes : fémur, tibia (avec genou), tarse et griffe
    # ------------------------------------------------------------------
    for side, s in (("l", 1), ("r", -1)):
        for i, z0 in enumerate(leg_z):
            a = f"leg_{side}{i}_a"
            b = f"leg_{side}{i}_b"
            c = f"leg_{side}{i}_c"
            reach = 20 if i in (0, 3) else 19
            cubes += [
                _side_box(a, f"coxa_{side}{i}", s, 4, 7, 11, 14, z0 - 1, z0 + 1, "chitine_dark"),
                _side_box(a, f"femur_{side}{i}", s, 7, 10, 12, 14, z0 - 1, z0 + 1, "chitine"),
                _side_box(a, f"femur_band_{side}{i}", s, 8, 9, 14, 15, z0 - 1, z0 + 1, "marquage"),
                _side_box(a, f"femur_spur_{side}{i}", s, 6, 8, 14, 15, z0, z0 + 1, "chitine_dark"),
                _side_box(b, f"knee_{side}{i}", s, 10, 12, 14, 16, z0 - 1, z0 + 1, "chitine_dark"),
                _side_box(b, f"knee_cap_{side}{i}", s, 11, 12, 16, 17, z0 - 1, z0 + 1, "chitine_clair"),
                _side_box(b, f"tibia_up_{side}{i}", s, 10, 13, 12, 15, z0 - 1, z0 + 1, "chitine"),
                _side_box(b, f"tibia_mid_{side}{i}", s, 13, 15, 9, 13, z0 - 1, z0 + 1, "chitine_clair"),
                _side_box(b, f"tibia_low_{side}{i}", s, 14, 16, 7, 10, z0 - 1, z0 + 1, "chitine"),
                _side_box(b, f"tibia_ring_{side}{i}", s, 13, 14, 11, 12, z0 - 1, z0 + 1, "chitine_dark"),
                _side_box(b, f"tibia_spine_{side}{i}", s, 12, 14, 15, 16, z0 - 1, z0 + 1, "chitine_dark"),
                _side_box(c, f"tarsus_up_{side}{i}", s, 16, 17, 4, 8, z0 - 1, z0 + 1, "chitine"),
                _side_box(c, f"tarsus_mid_{side}{i}", s, 17, 18, 1, 5, z0 - 1, z0 + 1, "chitine_clair"),
                _side_box(c, f"tarsus_band_{side}{i}", s, 17, 18, 3, 4, z0 - 1, z0 + 1, "marquage"),
                _side_box(c, f"foot_{side}{i}", s, 18, reach, 0, 2, z0 - 1, z0 + 1, "chitine_dark"),
                _side_box(c, f"claw_{side}{i}", s, reach - 1, reach + 1, 0, 1, z0, z0 + 1, "chitine_clair"),
                # épines acérées sur le tibia (silhouette plus menaçante)
                _side_box(b, f"tibia_epine_a_{side}{i}", s, 11, 13, 16, 17, z0, z0 + 1, "chitine_dark"),
                _side_box(b, f"tibia_epine_b_{side}{i}", s, 13, 15, 13, 14, z0, z0 + 1, "chitine_dark"),
                _side_box(b, f"tibia_epine_c_{side}{i}", s, 14, 15, 10, 11, z0, z0 + 1, "chitine_dark"),
                _side_box(c, f"tarse_epine_{side}{i}", s, 16, 17, 6, 7, z0, z0 + 1, "chitine_dark"),
            ]
    # Ruban de velours pourpre déchiré, noué à la patte arrière gauche.
    cubes += _cubes("leg_l2_b", [
        ("ruban_dessus", (12, 15, 0), (14, 16, 2), "ruban"),
        ("ruban_avant", (11, 12, -1), (13, 14, 0), "ruban_sombre"),
        ("ruban_noeud", (12, 12, -2), (14, 14, -1), "ruban_or"),
        ("ruban_queue_a", (12, 5, -2), (13, 12, -1), "ruban_sombre"),
        ("ruban_queue_b", (13, 7, -3), (14, 11, -2), "ruban"),
        ("ruban_queue_c", (12, 4, -2), (13, 6, -1), "ruban"),
        ("ruban_lisere", (12, 8, -2), (13, 9, -1), "or_ancien"),
    ])
    # Cicatrices et impacts anciens sur le thorax.
    cubes += _cubes("thorax", [
        ("thorax_cicatrice_a", (2, 16, -4), (3, 17, -2), "cicatrice"),
        ("thorax_cicatrice_b", (-4, 14, -3), (-3, 15, -1), "cicatrice"),
        ("thorax_seve", (3, 14, -4), (4, 15, -3), "seve"),
        # flèche brisée fichée dans le flanc gauche
        ("fleche_entree", (5, 12, -3), (6, 13, -2), "seve"),
        ("fleche_tige_a", (5, 13, -3), (6, 14, -2), "bois_fleche"),
        ("fleche_tige_b", (6, 14, -3), (7, 15, -2), "bois_fleche"),
        ("fleche_tige_c", (7, 15, -4), (8, 16, -3), "bois_fleche"),
        ("fleche_penne_a", (7, 16, -4), (8, 17, -3), "plume_sombre"),
        ("fleche_penne_b", (8, 15, -3), (9, 16, -2), "plume_sombre"),
    ])

    # ------------------------------------------------------------------
    # Abdomen volumineux, sablier doré arrière, poche à œufs
    # ------------------------------------------------------------------
    cubes += _cubes("abdomen", [
        ("abdomen_front", (-3, 9, 2), (3, 13, 5), "chitine_dark"),
        ("abdomen_core", (-5, 8, 4), (5, 15, 13), "chitine"),
        ("abdomen_belly", (-4, 5, 5), (4, 8, 12), "chitine_dark"),
        ("abdomen_top", (-4, 15, 5), (4, 17, 12), "chitine_clair"),
        ("abdomen_crest", (-2, 17, 6), (2, 18, 11), "chitine"),
        ("abdomen_side_l", (5, 9, 6), (6, 14, 11), "chitine_dark"),
        ("abdomen_side_r", (-6, 9, 6), (-5, 14, 11), "chitine_dark"),
        ("abdomen_rear", (-3, 9, 13), (3, 14, 16), "chitine"),
        ("abdomen_rear_cap", (-2, 10, 16), (2, 13, 17), "chitine_dark"),
        ("abdomen_flank_l1", (4, 10, 5), (5, 12, 7), "chitine"),
        ("abdomen_flank_r1", (-5, 10, 5), (-4, 12, 7), "chitine"),
        ("abdomen_flank_l2", (4, 11, 9), (5, 13, 11), "chitine_clair"),
        ("abdomen_flank_r2", (-5, 11, 9), (-4, 13, 11), "chitine_clair"),
        # marquages dorsaux en os/disques
        ("mark_dorsal_l", (-4, 17, 7), (-3, 18, 10), "marquage"),
        ("mark_dorsal_r", (3, 17, 7), (4, 18, 10), "marquage"),
        ("mark_front_l", (-3, 17, 5), (-2, 18, 6), "marquage"),
        ("mark_front_r", (2, 17, 5), (3, 18, 6), "marquage"),
        ("mark_rear_l", (-2, 17, 11), (-1, 18, 13), "marquage"),
        ("mark_rear_r", (1, 17, 11), (2, 18, 13), "marquage"),
        # sablier luisant sur la face arrière (5 paliers)
        ("hourglass_top", (-3, 12, 17), (3, 13, 18), "sablier"),
        ("hourglass_up1", (-2, 11, 17), (2, 12, 18), "sablier"),
        ("hourglass_mid", (-1, 9, 17), (1, 11, 18), "sablier"),
        ("hourglass_low1", (-2, 8, 17), (2, 9, 18), "sablier"),
        ("hourglass_bottom", (-3, 7, 17), (3, 8, 18), "sablier"),
        ("hourglass_core", (-1, 10, 18), (1, 11, 19), "sablier_clair"),
        # piquants dorsaux et cicatrices profondes
        ("abdomen_piquant_l1", (4, 16, 6), (5, 18, 7), "chitine_dark"),
        ("abdomen_piquant_l2", (4, 16, 9), (5, 18, 10), "chitine_dark"),
        ("abdomen_piquant_r1", (-5, 16, 6), (-4, 18, 7), "chitine_dark"),
        ("abdomen_piquant_r2", (-5, 16, 9), (-4, 18, 10), "chitine_dark"),
        ("abdomen_piquant_rear", (-1, 15, 15), (1, 17, 16), "chitine_dark"),
        ("abdomen_cicatrice_a", (-4, 18, 5), (-3, 19, 7), "cicatrice"),
        ("abdomen_cicatrice_b", (3, 18, 9), (4, 19, 11), "cicatrice"),
        ("abdomen_seve_a", (-3, 18, 7), (-2, 19, 9), "seve"),
        ("abdomen_seve_b", (2, 18, 8), (3, 19, 10), "seve"),
        ("abdomen_balafre", (5, 14, 8), (6, 15, 10), "cicatrice"),
        ("abdomen_balafre_b", (-6, 14, 5), (-5, 15, 7), "cicatrice"),
        # éclat de lame brisée planté dans le dos
        ("lame_entree", (-4, 17, 11), (-3, 18, 12), "seve"),
        ("lame_eclat_a", (-4, 18, 11), (-3, 19, 12), "acier_brise"),
        ("lame_eclat_b", (-4, 19, 12), (-3, 21, 13), "acier_brise"),
        ("lame_eclat_c", (-5, 19, 12), (-4, 20, 13), "acier_brise"),
        # flèche fichée dans le flanc droit
        ("fleche2_entree", (-7, 12, 8), (-6, 13, 9), "seve"),
        ("fleche2_tige_a", (-8, 13, 8), (-7, 14, 9), "bois_fleche"),
        ("fleche2_tige_b", (-9, 14, 9), (-8, 15, 10), "bois_fleche"),
        ("fleche2_penne_a", (-9, 15, 9), (-8, 16, 10), "plume_sombre"),
        ("fleche2_penne_b", (-10, 16, 10), (-8, 17, 11), "plume_sombre"),
    ])

    # Clé de remontoir de la boîte à musique, toujours plantée dans son dos.
    cubes += _cubes("cle_lation", [
        ("cle_socle", (-2, 18, 8), (2, 19, 10), "or_ancien"),
        ("cle_bague", (-1, 19, 8), (1, 20, 10), "lation_sombre"),
        ("cle_tige", (-1, 20, 8), (1, 24, 9), "or_ancien"),
        ("cle_anneau_g", (-3, 24, 7), (-1, 26, 10), "or_ancien"),
        ("cle_anneau_d", (1, 24, 7), (3, 26, 10), "or_ancien"),
        ("cle_anneau_haut", (-1, 25, 7), (1, 26, 10), "or_ancien"),
        ("cle_anneau_bas", (-1, 23, 7), (1, 24, 10), "or_ancien"),
        ("cle_ruban", (-2, 19, 9), (-1, 21, 10), "ruban_sombre"),
    ])

    cubes += _cubes("spinneret", [
        ("spinneret_base", (-2, 6, 13), (2, 8, 15), "chitine_dark"),
        ("spinneret_l", (1, 5, 14), (2, 7, 18), "soie_sombre"),
        ("spinneret_r", (-2, 5, 14), (-1, 7, 18), "soie_sombre"),
        ("spinneret_tip_l", (1, 5, 18), (2, 6, 19), "soie"),
        ("spinneret_tip_r", (-2, 5, 18), (-1, 6, 19), "soie"),
    ])

    cubes += _cubes("sac", [
        ("sac_core", (-3, 2, 6), (3, 5, 11), "soie"),
        ("sac_front", (-2, 3, 5), (2, 5, 7), "soie_clair"),
        ("sac_back", (-2, 3, 10), (2, 5, 12), "soie_sombre"),
        ("sac_vein_l", (1, 2, 7), (2, 3, 10), "veine"),
        ("sac_vein_r", (-2, 2, 7), (-1, 3, 10), "veine"),
    ])

    cubes += _cubes("fil_a", [("fil_a_1", (0, 18, 8), (1, 42, 9), "soie_clair")])
    cubes += _cubes("fil_b", [("fil_b_1", (-1, 42, 8), (0, 66, 9), "soie")])
    cubes += _cubes("fil_c", [("fil_c_1", (0, 66, 8), (1, 88, 9), "soie_clair")])
    cubes += _cubes("fil_d", [("fil_d_1", (-1, 88, 8), (0, 108, 9), "soie"),
                              ("fil_d_2", (0, 108, 8), (1, 112, 9), "soie_clair")])

    return _spec(bones, cubes)


# ===========================================================================
# Mini-araignée (créature du boss)
# ===========================================================================

def araignee_mini_spec():
    bones = [
        ("body", "root", [0, 6, 0]),
        ("head", "body", [0, 6, -4]),
        ("fang_l", "head", [1, 5, -6]),
        ("fang_r", "head", [-1, 5, -6]),
        ("abdomen", "body", [0, 6, 2]),
    ]
    leg_z = [-4, -2, 1, 3]
    for side, s in (("l", 1), ("r", -1)):
        for i, z0 in enumerate(leg_z):
            bones += [
                (f"leg_{side}{i}_a", "body", [s * 2, 6, z0]),
                (f"leg_{side}{i}_b", f"leg_{side}{i}_a", [s * 6, 7, z0]),
            ]

    cubes = []
    cubes += _cubes("body", [
        ("body_core", (-3, 4, -3), (3, 8, 1), "chitine"),
        ("body_top", (-2, 8, -2), (2, 9, 0), "chitine_clair"),
        ("body_under", (-2, 2, -2), (2, 4, 1), "chitine_dark"),
        ("body_spine_l", (2, 7, -2), (3, 8, -1), "chitine_dark"),
        ("body_spine_r", (-3, 7, -2), (-2, 8, -1), "chitine_dark"),
        ("body_mark_c", (-1, 9, -2), (1, 10, -1), "marquage"),
    ])
    cubes += _cubes("head", [
        ("head_core", (-2, 4, -6), (2, 8, -4), "chitine_dark"),
        ("head_face", (-1, 5, -7), (1, 7, -6), "chitine"),
        ("head_chelicera", (-1, 4, -7), (1, 5, -5), "chitine_dark"),
        ("eye_l_big", (1, 6, -8), (2, 7, -7), "oeil"),
        ("eye_r_big", (-2, 6, -8), (-1, 7, -7), "oeil"),
        ("eye_l_low", (1, 5, -8), (2, 6, -7), "oeil"),
        ("eye_r_low", (-2, 5, -8), (-1, 6, -7), "oeil"),
    ])
    for side, s in (("l", 1), ("r", -1)):
        cubes += [
            _side_box(f"fang_{side}", f"fang_{side}", s, 1, 2, 2, 5, -7, -5, "chitine_dark"),
            _side_box(f"fang_{side}", f"fang_tip_{side}", s, 1, 2, 1, 2, -7, -6, "venin"),
        ]
        for i, z0 in enumerate(leg_z):
            a = f"leg_{side}{i}_a"
            b = f"leg_{side}{i}_b"
            reach = 12 if i in (0, 3) else 11
            cubes += [
                _side_box(a, f"coxa_{side}{i}", s, 2, 4, 5, 7, z0 - 1, z0 + 1, "chitine_dark"),
                _side_box(a, f"femur_{side}{i}", s, 4, 6, 6, 8, z0 - 1, z0 + 1, "chitine"),
                _side_box(a, f"femur_band_{side}{i}", s, 5, 6, 8, 9, z0 - 1, z0 + 1, "marquage"),
                _side_box(b, f"knee_{side}{i}", s, 6, 7, 7, 9, z0 - 1, z0 + 1, "chitine_dark"),
                _side_box(b, f"tibia_{side}{i}", s, 7, 9, 3, 8, z0 - 1, z0 + 1, "chitine"),
                _side_box(b, f"tarsus_{side}{i}", s, 9, 10, 1, 4, z0 - 1, z0 + 1, "chitine_clair"),
                _side_box(b, f"foot_{side}{i}", s, 10, reach, 0, 2, z0 - 1, z0 + 1, "chitine_dark"),
                _side_box(b, f"claw_{side}{i}", s, reach - 1, reach + 1, 0, 1, z0, z0 + 1, "chitine_clair"),
            ]
    cubes += _cubes("abdomen", [
        ("abdomen_core", (-4, 4, 2), (4, 9, 9), "chitine"),
        ("abdomen_belly", (-3, 2, 3), (3, 4, 8), "chitine_dark"),
        ("abdomen_top", (-3, 9, 3), (3, 10, 8), "chitine_clair"),
        ("abdomen_rear", (-2, 5, 9), (2, 8, 11), "chitine_dark"),
        ("abdomen_mark_l", (-3, 10, 4), (-2, 11, 7), "marquage"),
        ("abdomen_mark_r", (2, 10, 4), (3, 11, 7), "marquage"),
        ("hourglass_top", (-2, 8, 11), (2, 9, 12), "sablier"),
        ("hourglass_mid", (-1, 6, 11), (1, 8, 12), "sablier"),
        ("hourglass_bottom", (-2, 5, 11), (2, 6, 12), "sablier"),
        ("spinneret", (-1, 3, 10), (1, 5, 12), "soie_sombre"),
        ("mini_ruban", (3, 8, 3), (4, 10, 5), "ruban_sombre"),
        ("mini_ruban_b", (4, 8, 4), (5, 9, 5), "ruban"),
        ("mini_balafre", (-3, 9, 5), (-2, 10, 7), "cicatrice"),
    ])
    return _spec(bones, cubes)
