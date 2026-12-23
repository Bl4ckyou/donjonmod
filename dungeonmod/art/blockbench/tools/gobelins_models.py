"""Modèles 3D Blockbench des trois gobelins (coordonnées exportées GeckoLib).

Repère : Y haut, avant = -Z, gauche de l'entité = +X, 16 unités = 1 bloc.
- gobelin normal (~1.9 bloc) : vert mousse, grand nez crochu, longues oreilles,
  pagne de cuir et dague rouillée.
- gobelin lanceur (~2 blocs) : peau vert-bleu, capuche et écharpe, besace de
  pierres dans le dos.
- Roi Gobelin (~3 blocs après mise à l'échelle 0.84) : brute massive, couronne
  dorée à pointes, cape pourpre déchirée, épaulière de fer à pointes, masse
  d'armes royale.
"""
from __future__ import annotations


def _cubes(bone, rows):
    return [(bone, name, tuple(fr), tuple(to), mat) for name, fr, to, mat in rows]


def _spec(bones, cubes):
    return {
        "bones": [{"name": n, "parent": p, "pivot": pv} for n, p, pv in bones],
        "cubes": [
            {"bone": b, "name": n, "from": list(fr), "to": list(to), "mat": m}
            for b, n, fr, to, m in cubes
        ],
    }


# ---------------------------------------------------------------------------
# Gobelin normal
# ---------------------------------------------------------------------------
def goblin_spec():
    bones = [
        ("body", "root", [0, 14, 0]),
        ("chest", "body", [0, 23, 0]),
        ("head", "chest", [0, 27, -1]),
        ("jaw", "head", [0, 27, -4]),
        ("ear_l", "head", [5.5, 28, -1]),
        ("ear_r", "head", [-5.5, 28, -1]),
        ("arm_l", "chest", [6, 22, 0]),
        ("forearm_l", "arm_l", [7, 14, 0]),
        ("hand_l", "forearm_l", [7, 8, 0]),
        ("arm_r", "chest", [-6, 22, 0]),
        ("forearm_r", "arm_r", [-7, 14, 0]),
        ("hand_r", "forearm_r", [-7, 8, 0]),
        ("weapon", "hand_r", [-7, 7, -1]),
        ("leg_l", "body", [3, 14, 0]),
        ("shin_l", "leg_l", [3, 8, 0]),
        ("foot_l", "shin_l", [3, 2, 0]),
        ("leg_r", "body", [-3, 14, 0]),
        ("shin_r", "leg_r", [-3, 8, 0]),
        ("foot_r", "shin_r", [-3, 2, 0]),
        ("cloth_front", "body", [0, 15, -4]),
        ("cloth_back", "body", [0, 15, 4]),
    ]
    cubes = []
    cubes += _cubes("body", [
        ("pelvis", [-5, 13, -4], [5, 18, 4], "skin_dark"),
        ("belt", [-6, 15, -5], [6, 18, 5], "leather"),
        ("buckle", [-1.5, 16, -6], [1.5, 18, -5], "bone"),
        ("belt_pouch", [4, 13, -5.5], [7, 17, -4.5], "leather_dark"),
    ])
    cubes += _cubes("chest", [
        ("torso", [-6, 17, -5], [6, 24, 5], "skin_torso"),
        ("back_hump", [-5, 21, 3], [5, 25, 6], "skin_dark"),
    ])
    cubes += _cubes("head", [
        ("neck", [-2.5, 21, -2.5], [2.5, 24, 2.5], "skin_dark"),
        ("skull", [-5.5, 23, -5.5], [5.5, 30, 3.5], "skin_head"),
        ("brow", [-5.5, 28, -6.5], [5.5, 30, -5.5], "skin_dark"),
        ("hair_tuft", [-2, 29, 3], [2, 31, 5], "hair"),
        ("nose_bridge", [-1, 26, -7.5], [1, 29, -5.5], "skin_head"),
        ("nose_big", [-2, 25, -9.5], [2, 28, -7.5], "skin_light"),
        ("cheek_l", [4, 24, -6.5], [6, 27, -5.5], "skin_dark"),
        ("cheek_r", [-6, 24, -6.5], [-4, 27, -5.5], "skin_dark"),
        ("eye_l", [1.5, 26, -6.5], [4.5, 28, -5.5], "eye_amber"),
        ("eye_r", [-4.5, 26, -6.5], [-1.5, 28, -5.5], "eye_amber"),
        ("pupil_l", [2.5, 26, -7.5], [3.5, 28, -6.5], "eye_dark"),
        ("pupil_r", [-3.5, 26, -7.5], [-2.5, 28, -6.5], "eye_dark"),
    ])
    cubes += _cubes("jaw", [
        ("jaw_main", [-4.5, 21, -7], [4.5, 24, -4], "skin_dark"),
        ("mouth", [-3.5, 22, -7.5], [3.5, 23, -6.5], "mouth"),
        ("tusk_l", [2.5, 23, -8], [4.5, 26, -6], "tusk"),
        ("tusk_r", [-4.5, 23, -8], [-2.5, 26, -6], "tusk"),
        ("tooth_low", [-0.5, 23, -7.5], [0.5, 24, -6.5], "bone"),
    ])
    cubes += _cubes("ear_l", [
        ("ear_base_l", [5, 26, -2], [9, 29, 1], "skin_ear"),
        ("ear_mid_l", [9, 27, -1], [13, 30, 1], "skin_ear"),
        ("ear_tip_l", [13, 28, -1], [17, 30, 0], "skin_ear"),
        ("ear_inner_l", [6, 27, -2.5], [8, 29, -1.5], "skin_ear_inner"),
    ])
    cubes += _cubes("ear_r", [
        ("ear_base_r", [-9, 26, -2], [-5, 29, 1], "skin_ear"),
        ("ear_mid_r", [-13, 27, -1], [-9, 30, 1], "skin_ear"),
        ("ear_tip_r", [-17, 28, -1], [-13, 30, 0], "skin_ear"),
        ("ear_inner_r", [-8, 27, -2.5], [-6, 29, -1.5], "skin_ear_inner"),
    ])
    cubes += _cubes("arm_l", [
        ("shoulder_l", [5, 18, -3], [9, 23, 2], "skin"),
        ("upper_arm_l", [6, 12, -2], [9, 19, 2], "skin_dark"),
    ])
    cubes += _cubes("forearm_l", [
        ("forearm_l", [6, 8, -2], [9, 14, 2], "skin"),
        ("wrap_l", [5.5, 10, -2.5], [9.5, 12, 2.5], "leather"),
    ])
    cubes += _cubes("hand_l", [
        ("hand_l", [6, 4, -3], [9, 8, 2], "skin_dark"),
        ("claw_l1", [6, 2, -3], [7, 4, -1], "claw"),
        ("claw_l2", [8, 2, -2], [9, 4, 0], "claw"),
        ("claw_l3", [6, 2, 0], [7, 4, 2], "claw"),
        ("thumb_l", [9, 5, -2], [10, 7, 0], "skin_dark"),
    ])
    cubes += _cubes("arm_r", [
        ("shoulder_r", [-9, 18, -3], [-5, 23, 2], "skin"),
        ("upper_arm_r", [-9, 12, -2], [-6, 19, 2], "skin_dark"),
    ])
    cubes += _cubes("forearm_r", [
        ("forearm_r", [-9, 8, -2], [-6, 14, 2], "skin"),
        ("wrap_r", [-9.5, 10, -2.5], [-5.5, 12, 2.5], "leather"),
    ])
    cubes += _cubes("hand_r", [
        ("hand_r", [-9, 4, -3], [-6, 8, 2], "skin_dark"),
        ("claw_r1", [-7, 2, -3], [-6, 4, -1], "claw"),
        ("claw_r2", [-9, 2, -2], [-8, 4, 0], "claw"),
        ("claw_r3", [-7, 2, 0], [-6, 4, 2], "claw"),
        ("thumb_r", [-10, 5, -2], [-9, 7, 0], "skin_dark"),
    ])
    cubes += _cubes("weapon", [
        ("dagger_handle", [-8, 4, -2], [-6, 9, 0], "wood"),
        ("dagger_guard", [-9, 9, -2.5], [-5, 10, -0.5], "iron_rusty"),
        ("dagger_blade", [-7.5, 10, -2], [-6.5, 16, -1], "iron_rusty"),
        ("dagger_tip", [-8, 16, -3], [-6, 18, -1], "iron_rusty"),
    ])
    cubes += _cubes("leg_l", [
        ("thigh_l", [0, 8, -3], [5, 15, 3], "skin_dark"),
    ])
    cubes += _cubes("shin_l", [
        ("shin_l", [1, 2, -2], [4, 8, 2], "skin"),
        ("ankle_wrap_l", [0.5, 4, -2.5], [4.5, 6, 2.5], "leather"),
    ])
    cubes += _cubes("foot_l", [
        ("foot_l", [1, 0, -5], [5, 2, 3], "skin_dark"),
        ("toe_l1", [1, 0, -7], [2, 2, -5], "claw"),
        ("toe_l2", [3, 0, -7], [4, 2, -5], "claw"),
    ])
    cubes += _cubes("leg_r", [
        ("thigh_r", [-5, 8, -3], [0, 15, 3], "skin_dark"),
    ])
    cubes += _cubes("shin_r", [
        ("shin_r", [-4, 2, -2], [-1, 8, 2], "skin"),
        ("ankle_wrap_r", [-4.5, 4, -2.5], [-0.5, 6, 2.5], "leather"),
    ])
    cubes += _cubes("foot_r", [
        ("foot_r", [-5, 0, -5], [-1, 2, 3], "skin_dark"),
        ("toe_r1", [-4, 0, -7], [-3, 2, -5], "claw"),
        ("toe_r2", [-2, 0, -7], [-1, 2, -5], "claw"),
    ])
    cubes += _cubes("cloth_front", [
        ("rag_front_l", [1, 5, -5], [4, 15, -4], "cloth"),
        ("rag_front_c", [-1, 4, -5], [1, 15, -4], "cloth_dark"),
        ("rag_front_r", [-4, 6, -5], [-1, 14, -4], "cloth"),
    ])
    cubes += _cubes("cloth_back", [
        ("rag_back_l", [0, 5, 4], [4, 14, 5], "cloth_dark"),
        ("rag_back_r", [-4, 6, 4], [0, 15, 5], "cloth"),
    ])
    return _spec(bones, cubes)


# ---------------------------------------------------------------------------
# Gobelin lanceur de pierres
# ---------------------------------------------------------------------------
def thrower_spec():
    bones = [
        ("body", "root", [0, 15, 0]),
        ("chest", "body", [0, 24, 0]),
        ("head", "chest", [0, 28, -1]),
        ("jaw", "head", [0, 30, -4]),
        ("ear_l", "head", [5, 33, -1]),
        ("ear_r", "head", [-5, 33, -1]),
        ("hood", "head", [0, 35, 0]),
        ("arm_l", "chest", [5, 22, 0]),
        ("forearm_l", "arm_l", [7, 14, 0]),
        ("hand_l", "forearm_l", [7, 8, 0]),
        ("arm_r", "chest", [-5, 22, 0]),
        ("forearm_r", "arm_r", [-7, 14, 0]),
        ("hand_r", "forearm_r", [-7, 8, 0]),
        ("satchel", "body", [0, 20, 5]),
        ("leg_l", "body", [3, 15, 0]),
        ("shin_l", "leg_l", [3, 9, 0]),
        ("foot_l", "shin_l", [3, 3, 0]),
        ("leg_r", "body", [-3, 15, 0]),
        ("shin_r", "leg_r", [-3, 9, 0]),
        ("foot_r", "shin_r", [-3, 3, 0]),
        ("cloth_front", "body", [0, 17, -4]),
        ("cloth_back", "body", [0, 17, 4]),
    ]
    cubes = []
    cubes += _cubes("body", [
        ("pelvis", [-4, 13, -4], [4, 18, 4], "skin_thrower_dark"),
        ("belt", [-5, 16, -5], [5, 18, 5], "leather"),
        ("belt_pouch", [2, 14, -5], [5, 17, -4], "leather_ochre"),
        ("belt_pebble", [1, 15, -6], [3, 17, -5], "stone_light"),
    ])
    cubes += _cubes("chest", [
        ("torso", [-5, 18, -4], [5, 25, 4], "skin_thrower_torso"),
        ("back_hump", [-4, 22, 3], [4, 26, 6], "skin_thrower_dark"),
        ("scarf", [-5, 23, -5], [5, 25, 5], "cloth_teal"),
    ])
    cubes += _cubes("head", [
        ("neck", [-2, 25, -2], [2, 28, 2], "skin_thrower_dark"),
        ("skull", [-5, 28, -5], [5, 35, 3], "skin_thrower_head"),
        ("brow", [-5, 33, -6], [5, 35, -5], "skin_thrower_dark"),
        ("nose_bridge", [-1, 31, -7], [1, 34, -5], "skin_thrower"),
        ("nose_big", [-2, 30, -8], [2, 33, -6], "skin_thrower_light"),
        ("eye_l", [1.5, 32, -6], [4.5, 34, -5], "eye_green"),
        ("eye_r", [-4.5, 32, -6], [-1.5, 34, -5], "eye_green"),
        ("pupil_l", [2.5, 32, -7], [3.5, 34, -6], "eye_dark"),
        ("pupil_r", [-3.5, 32, -7], [-2.5, 34, -6], "eye_dark"),
    ])
    cubes += _cubes("jaw", [
        ("jaw_main", [-4, 27, -7], [4, 30, -3], "skin_thrower_dark"),
        ("mouth", [-3, 28, -7.5], [3, 29, -6.5], "mouth"),
        ("tusk_l", [2, 29, -8], [3, 32, -7], "tusk"),
        ("tusk_r", [-3, 29, -8], [-2, 32, -7], "tusk"),
    ])
    cubes += _cubes("ear_l", [
        ("ear_base_l", [5, 31, -2], [8, 34, 0], "skin_thrower_ear"),
        ("ear_mid_l", [8, 32, -1], [12, 35, 0], "skin_thrower_ear"),
        ("ear_tip_l", [12, 33, -1], [16, 35, 0], "skin_thrower_ear"),
        ("ear_inner_l", [5.5, 32, -2.5], [7.5, 34, -1.5], "skin_thrower_inner"),
    ])
    cubes += _cubes("ear_r", [
        ("ear_base_r", [-8, 31, -2], [-5, 34, 0], "skin_thrower_ear"),
        ("ear_mid_r", [-12, 32, -1], [-8, 35, 0], "skin_thrower_ear"),
        ("ear_tip_r", [-16, 33, -1], [-12, 35, 0], "skin_thrower_ear"),
        ("ear_inner_r", [-7.5, 32, -2.5], [-5.5, 34, -1.5], "skin_thrower_inner"),
    ])
    cubes += _cubes("hood", [
        ("hood_top", [-5, 34, -5], [5, 36, 4], "cloth_hood_teal"),
        ("hood_back", [-4, 29, 3], [4, 35, 5], "cloth_hood_teal"),
        ("hood_flap_l", [5, 30, -1], [6, 35, 4], "cloth_hood_teal"),
        ("hood_flap_r", [-6, 30, -1], [-5, 35, 4], "cloth_hood_teal"),
        ("hood_tail", [-2, 28, 5], [2, 33, 7], "cloth_hood_dark"),
    ])
    cubes += _cubes("arm_l", [
        ("shoulder_l", [4, 18, -3], [8, 23, 2], "skin_thrower"),
        ("upper_arm_l", [5, 12, -2], [8, 19, 2], "skin_thrower_dark"),
    ])
    cubes += _cubes("forearm_l", [
        ("forearm_l", [5, 8, -2], [8, 14, 2], "skin_thrower"),
        ("wrap_l", [4.5, 10, -2.5], [8.5, 12, 2.5], "cloth_ochre"),
    ])
    cubes += _cubes("hand_l", [
        ("hand_l", [5, 4, -3], [8, 8, 2], "skin_thrower_dark"),
        ("claw_l1", [5, 2, -3], [6, 4, -1], "claw"),
        ("claw_l2", [7, 2, -2], [8, 4, 0], "claw"),
        ("claw_l3", [5, 2, 0], [6, 4, 2], "claw"),
    ])
    cubes += _cubes("arm_r", [
        ("shoulder_r", [-8, 18, -3], [-4, 23, 2], "skin_thrower"),
        ("upper_arm_r", [-8, 12, -2], [-5, 19, 2], "skin_thrower_dark"),
    ])
    cubes += _cubes("forearm_r", [
        ("forearm_r", [-8, 8, -2], [-5, 14, 2], "skin_thrower"),
        ("wrap_r", [-8.5, 10, -2.5], [-4.5, 12, 2.5], "cloth_ochre"),
    ])
    cubes += _cubes("hand_r", [
        ("hand_r", [-8, 4, -3], [-5, 8, 2], "skin_thrower_dark"),
        ("claw_r1", [-6, 2, -3], [-5, 4, -1], "claw"),
        ("claw_r2", [-8, 2, -2], [-7, 4, 0], "claw"),
        ("claw_r3", [-6, 2, 0], [-5, 4, 2], "claw"),
    ])
    cubes += _cubes("satchel", [
        ("bag", [-4, 10, 4], [4, 18, 8], "leather_dark"),
        ("bag_flap", [-4, 16, 8], [4, 19, 9], "leather_ochre"),
        ("bag_strap", [-1, 18, 4], [2, 23, 5], "leather"),
        ("bag_rock1", [-3, 18, 4.5], [0, 21, 7.5], "stone"),
        ("bag_rock2", [0, 18, 5], [3, 20, 8], "stone_light"),
        ("bag_rock3", [1, 20, 5], [4, 22, 8], "stone"),
    ])
    cubes += _cubes("leg_l", [
        ("thigh_l", [0, 9, -3], [5, 16, 3], "skin_thrower_dark"),
    ])
    cubes += _cubes("shin_l", [
        ("shin_l", [1, 3, -2], [4, 9, 2], "skin_thrower"),
        ("wrap_leg_l", [0.5, 5, -2.5], [4.5, 7, 2.5], "cloth_ochre"),
    ])
    cubes += _cubes("foot_l", [
        ("foot_l", [1, 0, -5], [5, 3, 3], "skin_thrower_dark"),
        ("toe_l1", [1, 0, -7], [2, 2, -5], "claw"),
        ("toe_l2", [4, 0, -7], [5, 2, -5], "claw"),
    ])
    cubes += _cubes("leg_r", [
        ("thigh_r", [-5, 9, -3], [0, 16, 3], "skin_thrower_dark"),
    ])
    cubes += _cubes("shin_r", [
        ("shin_r", [-4, 3, -2], [-1, 9, 2], "skin_thrower"),
        ("wrap_leg_r", [-4.5, 5, -2.5], [-0.5, 7, 2.5], "cloth_ochre"),
    ])
    cubes += _cubes("foot_r", [
        ("foot_r", [-5, 0, -5], [-1, 3, 3], "skin_thrower_dark"),
        ("toe_r1", [-5, 0, -7], [-4, 2, -5], "claw"),
        ("toe_r2", [-2, 0, -7], [-1, 2, -5], "claw"),
    ])
    cubes += _cubes("cloth_front", [
        ("rag_front_l", [-3, 6, -5], [0, 16, -4], "cloth_teal_dark"),
        ("rag_front_r", [0, 5, -5], [3, 17, -4], "cloth_teal"),
    ])
    cubes += _cubes("cloth_back", [
        ("rag_back_l", [-4, 3, 4], [-1, 13, 5], "cloth_teal"),
        ("rag_back_r", [1, 4, 4], [4, 12, 5], "cloth_teal_dark"),
    ])
    return _spec(bones, cubes)


# ---------------------------------------------------------------------------
# Roi Gobelin (chef / miniboss)
# ---------------------------------------------------------------------------
def king_spec():
    bones = [
        ("body", "root", [0, 22, 0]),
        ("chest", "body", [0, 32, 0]),
        ("head", "chest", [0, 41, -1]),
        ("jaw", "head", [0, 46, -6]),
        ("eye_l", "head", [4.5, 48, -9.5]),
        ("eye_r", "head", [-4.5, 48, -9.5]),
        ("ear_l", "head", [8, 48, -2]),
        ("ear_r", "head", [-8, 48, -2]),
        ("crown", "head", [0, 51, 0]),
        ("arm_l", "chest", [13, 40, 0]),
        ("pauldron_l", "arm_l", [14, 40, 0]),
        ("forearm_l", "arm_l", [16, 24, 0]),
        ("hand_l", "forearm_l", [16, 13, 0]),
        ("arm_r", "chest", [-13, 40, 0]),
        ("pauldron_r", "arm_r", [-14, 40, 0]),
        ("forearm_r", "arm_r", [-16, 24, 0]),
        ("hand_r", "forearm_r", [-16, 13, 0]),
        ("weapon", "hand_r", [-16, 10, -1]),
        ("leg_l", "body", [8, 21, 0]),
        ("shin_l", "leg_l", [8, 11, 0]),
        ("foot_l", "shin_l", [8, 4, 0]),
        ("leg_r", "body", [-8, 21, 0]),
        ("shin_r", "leg_r", [-8, 11, 0]),
        ("foot_r", "shin_r", [-8, 4, 0]),
        ("cloth_front", "body", [0, 23, -6]),
        ("cloth_back", "body", [0, 23, 6]),
        ("cape_tip", "cloth_back", [0, 10, 7]),
    ]
    cubes = []
    cubes += _cubes("body", [
        ("pelvis", [-9, 19, -6], [9, 27, 6], "skin_king_dark"),
        ("belt", [-10, 22, -7], [10, 26, 7], "leather"),
        ("buckle", [-3, 23, -8], [3, 27, -7], "gold"),
        ("buckle_gem", [-1, 24, -9], [1, 26, -8], "gem_red"),
        ("belt_skull_l", [-9, 22, -8], [-5, 26, -7], "bone"),
        ("belt_skull_r", [5, 22, -8], [9, 26, -7], "bone"),
    ])
    cubes += _cubes("chest", [
        ("belly", [-10, 25, -7], [10, 35, 7], "skin_king_belly"),
        ("ribcage", [-12, 32, -8], [12, 43, 8], "skin_king_torso"),
        ("back_hump", [-9, 40, 2], [9, 44, 8], "skin_king_dark"),
        ("fur_collar", [-12, 40, -8], [12, 43, 8], "fur"),
        ("harness", [-12, 35, -9], [12, 38, -8], "leather"),
        ("emblem_plate", [-4, 33, -9], [4, 41, -8], "gold"),
        ("emblem_gem", [-2, 35, -10], [2, 39, -9], "gem_red"),
        ("tooth_neck_l", [-9, 37, -9], [-7, 42, -8], "bone"),
        ("tooth_neck_c", [-1, 36, -9], [1, 42, -8], "bone"),
        ("tooth_neck_r", [7, 37, -9], [9, 42, -8], "bone"),
        ("back_harness", [-12, 35, 8], [12, 38, 9], "leather_dark"),
    ])
    cubes += _cubes("head", [
        ("neck", [-5, 40, -4], [5, 44, 4], "skin_king_dark"),
        ("skull", [-8, 43, -8], [8, 52, 5], "skin_king_head"),
        ("mane", [-6, 46, 5], [6, 54, 8], "hair"),
        ("brow", [-8, 51, -9], [8, 53, -8], "skin_king_dark"),
        ("cheek_l", [7, 45, -9], [9, 49, -7], "skin_king"),
        ("cheek_r", [-9, 45, -9], [-7, 49, -7], "skin_king"),
        ("nose_bridge", [-2, 48, -10], [2, 52, -8], "skin_king_light"),
        ("nose_big", [-4, 45, -12], [4, 49, -10], "skin_king_light"),
        ("nose_tip", [-3, 44, -13], [3, 47, -11], "skin_king"),
        ("nostril_l", [0.5, 45, -13.5], [1.5, 46, -12.5], "eye_dark"),
        ("nostril_r", [-1.5, 45, -13.5], [-0.5, 46, -12.5], "eye_dark"),
    ])
    cubes += _cubes("eye_l", [
        ("eye_ball_l", [2, 47, -10], [6, 50, -9], "eye_amber_king"),
        ("pupil_l", [3.5, 48, -10.5], [4.5, 50, -9.5], "eye_dark"),
    ])
    cubes += _cubes("eye_r", [
        ("eye_ball_r", [-6, 47, -10], [-2, 50, -9], "eye_amber_king"),
        ("pupil_r", [-4.5, 48, -10.5], [-3.5, 50, -9.5], "eye_dark"),
    ])
    cubes += _cubes("jaw", [
        ("jaw_main", [-7, 42, -11], [7, 46, -4], "skin_king_dark"),
        ("mouth", [-5, 44, -11.5], [5, 45, -10.5], "mouth"),
        ("tooth_low_c", [-1, 45, -11.5], [1, 47, -10.5], "bone"),
        ("tooth_low_l", [2, 45, -11.5], [3, 46, -10.5], "bone"),
        ("tooth_low_r", [-3, 45, -11.5], [-2, 46, -10.5], "bone"),
        ("tusk_l", [5, 45, -12.5], [7, 51, -10.5], "tusk"),
        ("tusk_r", [-7, 45, -12.5], [-5, 51, -10.5], "tusk"),
        ("beard", [-2, 38, -10], [2, 42, -8], "hair"),
    ])
    cubes += _cubes("ear_l", [
        ("ear_base_l", [8, 46, -4], [12, 51, -1], "skin_king_ear"),
        ("ear_mid_l", [12, 48, -3], [16, 52, -1], "skin_king_ear"),
        ("ear_tip_l", [16, 50, -2], [19, 53, -1], "skin_king_ear"),
        ("ear_inner_l", [9, 47, -4.5], [11, 50, -3.5], "skin_king_inner"),
        ("earring_l", [10, 44, -3], [12, 46, -2], "gold"),
    ])
    cubes += _cubes("ear_r", [
        ("ear_base_r", [-12, 46, -4], [-8, 51, -1], "skin_king_ear"),
        ("ear_mid_r", [-16, 48, -3], [-12, 52, -1], "skin_king_ear"),
        ("ear_tip_r", [-19, 50, -2], [-16, 53, -1], "skin_king_ear"),
        ("ear_inner_r", [-11, 47, -4.5], [-9, 50, -3.5], "skin_king_inner"),
        ("earring_r", [-12, 44, -3], [-10, 46, -2], "gold"),
    ])
    cubes += _cubes("crown", [
        ("crown_band", [-9, 51, -9], [9, 54, 6], "gold"),
        ("crown_plate", [-5, 50, -10], [5, 54, -9], "gold_dark"),
        ("crown_gem", [-2, 51, -11], [2, 54, -10], "gem_red"),
        ("crown_spike_c", [-2, 54, -9], [2, 57, -5], "gold"),
        ("crown_spike_l", [4, 54, -8], [7, 56, -5], "gold_dark"),
        ("crown_spike_r", [-7, 54, -8], [-4, 56, -5], "gold_dark"),
        ("crown_spike_sl", [8, 54, -3], [11, 56, 0], "gold_dark"),
        ("crown_spike_sr", [-11, 54, -3], [-8, 56, 0], "gold_dark"),
        ("crown_spike_b", [-2, 54, 2], [2, 56, 5], "gold"),
    ])
    cubes += _cubes("arm_l", [
        ("shoulder_l", [10, 34, -5], [19, 42, 5], "skin_king"),
        ("upper_arm_l", [12, 24, -4], [20, 36, 4], "skin_king_dark"),
        ("armlet_l", [11, 29, -5], [21, 32, 5], "gold_dark"),
    ])
    cubes += _cubes("pauldron_l", [
        ("pauldron_l", [9, 40, -6], [21, 47, 7], "iron_dark"),
        ("pauldron_trim_l", [8.5, 39.5, -6.5], [21.5, 41.5, 7.5], "gold"),
        ("pauldron_spike_l1", [12, 47, -4], [15, 50, -1], "iron_dark"),
        ("pauldron_spike_l2", [17, 47, 0], [20, 52, 3], "iron_dark"),
        ("pauldron_spike_l3", [13, 46, 4], [16, 49, 7], "iron_dark"),
    ])
    cubes += _cubes("forearm_l", [
        ("forearm_l", [12, 14, -4], [20, 25, 4], "skin_king"),
        ("bracer_l", [11, 15, -5], [21, 20, 5], "iron_dark"),
        ("bracer_trim_l", [10.5, 19, -5.5], [21.5, 21, 5.5], "gold_dark"),
        ("bracer_spike_l1", [21, 16, -3], [24, 18, 0], "iron_dark"),
        ("bracer_spike_l2", [21, 16, 2], [24, 18, 5], "iron_dark"),
    ])
    cubes += _cubes("hand_l", [
        ("hand_l", [13, 7, -4], [20, 14, 4], "skin_king_dark"),
        ("finger_l1", [13, 4, -4], [15, 7, -1], "skin_king_dark"),
        ("finger_l2", [15, 4, -2], [17, 7, 1], "skin_king_dark"),
        ("finger_l3", [17, 4, 0], [19, 7, 3], "skin_king_dark"),
        ("thumb_l", [20, 8, -2], [22, 11, 1], "skin_king_dark"),
    ])
    cubes += _cubes("arm_r", [
        ("shoulder_r", [-19, 34, -5], [-10, 42, 5], "skin_king"),
        ("upper_arm_r", [-20, 24, -4], [-12, 36, 4], "skin_king_dark"),
        ("armlet_r", [-21, 29, -5], [-11, 32, 5], "leather"),
    ])
    cubes += _cubes("pauldron_r", [
        ("pauldron_r", [-20, 40, -5], [-10, 46, 6], "fur"),
        ("pauldron_r_band", [-20.5, 40, -5.5], [-9.5, 42, 6.5], "leather_dark"),
        ("pauldron_bone_r1", [-19, 46, -2], [-16, 50, 1], "bone"),
        ("pauldron_bone_r2", [-15, 46, 1], [-12, 49, 4], "bone"),
    ])
    cubes += _cubes("forearm_r", [
        ("forearm_r", [-20, 14, -4], [-12, 25, 4], "skin_king"),
        ("bracer_r", [-21, 15, -5], [-11, 20, 5], "leather_dark"),
        ("bracer_stud_r1", [-22, 16, -4], [-21, 19, -1], "iron_dark"),
        ("bracer_stud_r2", [-22, 16, 1], [-21, 19, 4], "iron_dark"),
    ])
    cubes += _cubes("hand_r", [
        ("hand_r", [-20, 7, -4], [-13, 14, 4], "skin_king_dark"),
        ("finger_r1", [-19, 4, -4], [-17, 7, -1], "skin_king_dark"),
        ("finger_r2", [-17, 4, -2], [-15, 7, 1], "skin_king_dark"),
        ("finger_r3", [-15, 4, 0], [-13, 7, 3], "skin_king_dark"),
        ("thumb_r", [-22, 8, -2], [-20, 11, 1], "skin_king_dark"),
    ])
    cubes += _cubes("weapon", [
        ("mace_handle", [-17, 2, -2], [-15, 24, 0], "wood"),
        ("mace_pommel", [-18, 0, -3], [-14, 3, 1], "gold"),
        ("mace_grip", [-17.5, 7, -2.5], [-14.5, 13, 0.5], "leather_dark"),
        ("mace_collar", [-18, 23, -4], [-14, 26, 2], "gold"),
        ("mace_core", [-20, 26, -5], [-12, 34, 3], "iron_dark"),
        ("mace_band", [-21, 26, -6], [-11, 29, 4], "gold"),
        ("mace_spike_top", [-17.5, 34, -2], [-14.5, 38, 1], "iron_dark"),
        ("mace_spike_front", [-18, 29, -9], [-14, 32, -5], "iron_dark"),
        ("mace_spike_back", [-18, 29, 3], [-14, 32, 7], "iron_dark"),
        ("mace_spike_left", [-25, 29, -3], [-20, 32, 1], "iron_dark"),
        ("mace_spike_right", [-12, 29, -3], [-7, 32, 1], "iron_dark"),
    ])
    cubes += _cubes("leg_l", [
        ("thigh_l", [3, 11, -4], [12, 22, 5], "skin_king_dark"),
    ])
    cubes += _cubes("shin_l", [
        ("shin_l", [4, 4, -3], [12, 12, 4], "skin_king"),
        ("shin_plate_l", [4, 5, -5], [12, 11, -3], "iron_dark"),
        ("shin_wrap_l", [3.5, 7, -3.5], [12.5, 9, 4.5], "leather"),
    ])
    cubes += _cubes("foot_l", [
        ("foot_l", [3, 0, -6], [12, 4, 5], "skin_king_dark"),
        ("toe_l1", [4, 0, -8], [7, 2, -6], "claw"),
        ("toe_l2", [8, 0, -8], [11, 2, -6], "claw"),
    ])
    cubes += _cubes("leg_r", [
        ("thigh_r", [-12, 11, -4], [-3, 22, 5], "skin_king_dark"),
    ])
    cubes += _cubes("shin_r", [
        ("shin_r", [-12, 4, -3], [-4, 12, 4], "skin_king"),
        ("shin_plate_r", [-12, 5, -5], [-4, 11, -3], "iron_dark"),
        ("shin_wrap_r", [-12.5, 7, -3.5], [-3.5, 9, 4.5], "leather"),
    ])
    cubes += _cubes("foot_r", [
        ("foot_r", [-12, 0, -6], [-3, 4, 5], "skin_king_dark"),
        ("toe_r1", [-11, 0, -8], [-8, 2, -6], "claw"),
        ("toe_r2", [-7, 0, -8], [-4, 2, -6], "claw"),
    ])
    cubes += _cubes("cloth_front", [
        ("tabard_c", [-3, 5, -8], [3, 22, -7], "cloth_king"),
        ("tabard_l", [3, 8, -7], [7, 20, -6], "cloth_king_dark"),
        ("tabard_r", [-7, 7, -7], [-3, 19, -6], "cloth_king_dark"),
    ])
    cubes += _cubes("cloth_back", [
        ("cape_upper_c", [-4, 10, 7], [5, 22, 8], "cloth_king"),
        ("cape_upper_l", [5, 12, 7], [11, 21, 8], "cloth_king_dark"),
        ("cape_upper_r", [-10, 11, 7], [-4, 20, 8], "cloth_king_dark"),
    ])
    cubes += _cubes("cape_tip", [
        ("cape_tip_c", [-4, 0, 7], [4, 10, 8], "cloth_king"),
        ("cape_tip_l", [4, 1, 7], [9, 10, 8], "cloth_king_dark"),
        ("cape_tip_r", [-9, 0, 7], [-4, 9, 8], "cloth_king_dark"),
    ])
    return _spec(bones, cubes)


SPECS = {
    "goblin": goblin_spec,
    "goblin_thrower": thrower_spec,
    "goblin_king": king_spec,
}


# ---------------------------------------------------------------------------
# Grand Gobelin (miniboss de la salle M5) : brute massif sans couronne,
# sans cape ni or, peau olive sombre, peintures de guerre blanches et massue
# de fer. Dérivé du squelette du Roi pour garder la même qualité de rig.
# ---------------------------------------------------------------------------
def big_spec():
    import copy
    k = copy.deepcopy(king_spec())
    drop_bones = {"crown", "cloth_back", "cape_tip"}
    drop_cubes = {
        "buckle_gem", "emblem_gem", "earring_l", "earring_r",
        "pauldron_bone_r1", "pauldron_bone_r2",
    }
    mat_map = {
        "skin_king": "skin_big",
        "skin_king_dark": "skin_big_dark",
        "skin_king_belly": "skin_big_belly",
        "skin_king_head": "skin_big_head",
        "skin_king_torso": "skin_big_torso",
        "skin_king_ear": "skin_big_ear",
        "skin_king_inner": "skin_big_inner",
        "skin_king_light": "skin_big_light",
        "eye_amber_king": "eye_amber_big",
        "cloth_king": "cloth_big",
        "cloth_king_dark": "cloth_big_dark",
        "gold": "iron_dark",
        "gold_dark": "iron_rusty",
    }
    bones = []
    for b in k["bones"]:
        if b["name"] in drop_bones:
            continue
        if b["name"] == "ear_l":
            pass
        bones.append(b)
    cubes = []
    for c in k["cubes"]:
        if c["bone"] in drop_bones or c["name"] in drop_cubes:
            continue
        c["mat"] = mat_map.get(c["mat"], c["mat"])
        cubes.append(c)
    return {"bones": bones, "cubes": cubes}


SPECS["goblin_big"] = big_spec
