"""Animations Blockbench/GeckoLib des gobelins (repère éditeur Blockbench).

Repère : l'entité regarde vers -Z ; +rx fait pivoter un membre vers l'avant ;
pour les bras/jambes, +rz écarte le membre droit (+X) et -rz écarte le membre
gauche (-X). Le torse est porté par `chest` (les jambes restent plantées) ;
`body` ne sert qu'à la hauteur du bassin calculée par `ground_y()` pour que
les pieds restent au sol quand les genoux fléchissent.

Les animations des miniboss sont construites avec des temps d'anticipation,
d'impact et de récupération lisibles ; l'orientation de la masse est pilotée
par l'os `weapon` pour rester physiquement cohérente.
"""
from __future__ import annotations

import math


def A(length, loop, bones):
    return {"length": float(length), "loop": bool(loop), "bones": bones}


def B(rot=None, pos=None, scale=None):
    d = {}
    if rot is not None:
        d["rotation"] = [(float(t), list(v)) for t, v in rot]
    if pos is not None:
        d["position"] = [(float(t), list(v)) for t, v in pos]
    if scale is not None:
        d["scale"] = [(float(t), list(v)) for t, v in scale]
    return d


def _rad(d):
    return math.radians(d)


def leg_len(hip, knee, l1, l2, ankle_h):
    """Longueur verticale hanche -> semelle pour une jambe (pied à plat)."""
    a = _rad(hip)
    b = _rad(hip + knee)
    return l1 * math.cos(a) + l2 * math.cos(b) + ankle_h


def ground_y(hip_l, knee_l, hip_r, knee_r, pivot, l1, l2, ankle_h):
    """Décalage vertical de `body` pour que le pied porteur touche le sol."""
    length = max(leg_len(hip_l, knee_l, l1, l2, ankle_h),
                 leg_len(hip_r, knee_r, l1, l2, ankle_h))
    return round(length - pivot, 3)


def flat(hip, knee):
    return -(hip + knee)


def w_rx(desired_world_tilt, chain_rx):
    """Rotation X de l'os weapon pour obtenir l'inclinaison monde voulue de la masse."""
    return round(desired_world_tilt - chain_rx, 1)


# ===========================================================================
# Gobelin normal : 1,5 bloc, melee, dague. L1=6 L2=6 H=2 pivot=14
# ===========================================================================
def goblin_animations():
    P, L1, L2, H = 14, 6, 6, 2
    def gy(hl, kl, hr, kr):
        return [0, ground_y(hl, kl, hr, kr, P, L1, L2, H), 0]

    base_hl, base_kl = 4, -10
    base_hr, base_kr = 4, -10
    base_foot_l = flat(base_hl, base_kl)
    base_foot_r = flat(base_hr, base_kr)

    def weapon_base(chest_rx=-6, arm_rx=12, fore_rx=40, hand_rx=2):
        return w_rx(-20, chest_rx + arm_rx + fore_rx + hand_rx)

    anims = {}
    # ---------- idle ----------
    wb = weapon_base()
    anims["idle"] = A(2.8, True, {
        "body": B(pos=[(0, gy(base_hl, base_kl, base_hr, base_kr)),
                       (0.7, gy(base_hl, base_kl, base_hr, base_kr)),
                       (1.4, gy(base_hl, base_kl, base_hr, base_kr)),
                       (2.1, gy(base_hl, base_kl, base_hr, base_kr)),
                       (2.8, gy(base_hl, base_kl, base_hr, base_kr))]),
        "chest": B(rot=[(0, [-6, 0, 0]), (0.7, [-4.5, 0, 0.8]), (1.4, [-6.5, 0, 0]),
                         (2.1, [-4.5, 0, -0.8]), (2.8, [-6, 0, 0])],
                   scale=[(0, [1, 1, 1]), (0.7, [1.025, 1.02, 1.025]), (1.4, [1, 1, 1]),
                          (2.1, [1.025, 1.02, 1.025]), (2.8, [1, 1, 1])]),
        "head": B(rot=[(0, [9, 0, 0]), (0.7, [7, 10, -2]), (1.4, [10, 0, 0]),
                        (2.1, [7, -10, 2]), (2.8, [9, 0, 0])]),
        "jaw": B(rot=[(0, [-2, 0, 0]), (0.7, [-4, 0, 0]), (1.4, [-2, 0, 0]),
                       (2.1, [-4, 0, 0]), (2.8, [-2, 0, 0])]),
        "ear_l": B(rot=[(0, [0, 0, -8]), (0.9, [0, 0, -8]), (1.0, [0, -12, -16]),
                         (1.1, [0, 0, -8]), (2.1, [0, 0, -8]), (2.2, [0, 8, -4]),
                         (2.3, [0, 0, -8]), (2.8, [0, 0, -8])]),
        "ear_r": B(rot=[(0, [0, 0, 8]), (0.4, [0, 0, 8]), (0.5, [0, 12, 16]),
                         (0.6, [0, 0, 8]), (2.4, [0, 0, 8]), (2.5, [0, -8, 4]),
                         (2.6, [0, 0, 8]), (2.8, [0, 0, 8])]),
        "arm_l": B(rot=[(0, [8, 0, -8]), (0.7, [10, 0, -7]), (1.4, [7, 0, -9]),
                         (2.1, [10, 0, -7]), (2.8, [8, 0, -8])]),
        "forearm_l": B(rot=[(0, [16, 0, 0]), (0.7, [19, 0, 0]), (1.4, [15, 0, 0]),
                             (2.1, [19, 0, 0]), (2.8, [16, 0, 0])]),
        "hand_l": B(rot=[(0, [2, 0, 0]), (0.7, [5, 0, 0]), (1.4, [2, 0, 0]),
                          (2.1, [5, 0, 0]), (2.8, [2, 0, 0])]),
        "arm_r": B(rot=[(0, [12, 0, 8]), (0.7, [14, 0, 7]), (1.4, [11, 0, 9]),
                         (2.1, [14, 0, 7]), (2.8, [12, 0, 8])]),
        "forearm_r": B(rot=[(0, [40, 0, 0]), (0.7, [42, 0, 0]), (1.4, [38, 0, 0]),
                             (2.1, [42, 0, 0]), (2.8, [40, 0, 0])]),
        "weapon": B(rot=[(0, [wb, 0, 0]), (0.7, [wb - 2, 0, 1]), (1.4, [wb + 2, 0, 0]),
                          (2.1, [wb - 2, 0, -1]), (2.8, [wb, 0, 0])]),
        "leg_l": B(rot=[(0, [base_hl, 0, -4]), (2.8, [base_hl, 0, -4])]),
        "shin_l": B(rot=[(0, [base_kl, 0, 0]), (2.8, [base_kl, 0, 0])]),
        "foot_l": B(rot=[(0, [base_foot_l, 0, 0]), (2.8, [base_foot_l, 0, 0])]),
        "leg_r": B(rot=[(0, [base_hr, 0, 4]), (2.8, [base_hr, 0, 4])]),
        "shin_r": B(rot=[(0, [base_kr, 0, 0]), (2.8, [base_kr, 0, 0])]),
        "foot_r": B(rot=[(0, [base_foot_r, 0, 0]), (2.8, [base_foot_r, 0, 0])]),
        "cloth_front": B(rot=[(0, [1, 0, 0]), (0.7, [3, 0, 1]), (1.4, [0, 0, 0]),
                               (2.1, [3, 0, -1]), (2.8, [1, 0, 0])]),
        "cloth_back": B(rot=[(0, [-3, 0, 0]), (0.7, [-5, 0, -1]), (1.4, [-2, 0, 0]),
                              (2.1, [-5, 0, 1]), (2.8, [-3, 0, 0])]),
    })

    # ---------- walk (scamper rapide) ----------
    keys = [0.0, 0.2, 0.4, 0.6, 0.8]
    leg_l_pose = [(26, -14), (4, -10), (-20, -16), (12, -55), (26, -14)]
    leg_r_pose = [(-20, -16), (12, -55), (26, -14), (4, -10), (-20, -16)]
    foot_l = [-12, 4, 21, 23, -12]   # dernier = push-off, avant-dernier = swing
    foot_r = [21, 23, -12, 4, 21]
    def wr_chain(arm, fore):
        return -6 + arm + fore
    arm_l_keys = [-22, -8, 22, 8, -22]
    arm_r_keys = [24, 16, 4, 12, 24]
    fore_r_keys = [34, 38, 44, 42, 34]
    anims["walk"] = A(0.8, True, {
        "body": B(pos=[(t, gy(leg_l_pose[i][0], leg_l_pose[i][1], leg_r_pose[i][0], leg_r_pose[i][1]))
                       for i, t in enumerate(keys)]),
        "chest": B(rot=[(0, [-8, 7, -2.5]), (0.2, [-7, 0, 0]), (0.4, [-8, -7, 2.5]),
                         (0.6, [-7, 0, 0]), (0.8, [-8, 7, -2.5])],
                   scale=[(0, [1, 1, 1]), (0.2, [1.015, 1.012, 1.015]), (0.4, [1, 1, 1]),
                          (0.6, [1.015, 1.012, 1.015]), (0.8, [1, 1, 1])]),
        "head": B(rot=[(0, [9, -5, 0]), (0.2, [11, 0, 1]), (0.4, [9, 5, 0]),
                        (0.6, [11, 0, -1]), (0.8, [9, -5, 0])]),
        "jaw": B(rot=[(0, [-5, 0, 0]), (0.4, [-2, 0, 0]), (0.8, [-5, 0, 0])]),
        "ear_l": B(rot=[(0, [0, 0, -6]), (0.2, [0, 0, -14]), (0.4, [0, 0, -2]),
                         (0.6, [0, 0, -14]), (0.8, [0, 0, -6])]),
        "ear_r": B(rot=[(0, [0, 0, 6]), (0.2, [0, 0, 14]), (0.4, [0, 0, 2]),
                         (0.6, [0, 0, 14]), (0.8, [0, 0, 6])]),
        "arm_l": B(rot=[(t, [arm_l_keys[i], 0, -8]) for i, t in enumerate(keys)]),
        "forearm_l": B(rot=[(0, [26, 0, 0]), (0.2, [16, 0, 0]), (0.4, [15, 0, 0]),
                             (0.6, [16, 0, 0]), (0.8, [26, 0, 0])]),
        "hand_l": B(rot=[(0, [6, 0, 0]), (0.4, [-4, 0, 0]), (0.8, [6, 0, 0])]),
        "arm_r": B(rot=[(t, [arm_r_keys[i], 0, 8]) for i, t in enumerate(keys)]),
        "forearm_r": B(rot=[(t, [fore_r_keys[i], 0, 0]) for i, t in enumerate(keys)]),
        "weapon": B(rot=[(t, [w_rx(-18, wr_chain(arm_r_keys[i], fore_r_keys[i])), 0, 0])
                          for i, t in enumerate(keys)]),
        "leg_l": B(rot=[(t, [leg_l_pose[i][0], 0, -4]) for i, t in enumerate(keys)]),
        "shin_l": B(rot=[(t, [leg_l_pose[i][1], 0, 0]) for i, t in enumerate(keys)]),
        "foot_l": B(rot=[(t, [foot_l[i], 0, 0]) for i, t in enumerate(keys)]),
        "leg_r": B(rot=[(t, [leg_r_pose[i][0], 0, 4]) for i, t in enumerate(keys)]),
        "shin_r": B(rot=[(t, [leg_r_pose[i][1], 0, 0]) for i, t in enumerate(keys)]),
        "foot_r": B(rot=[(t, [foot_r[i], 0, 0]) for i, t in enumerate(keys)]),
        "cloth_front": B(rot=[(0, [10, 0, 0]), (0.2, [2, 0, 0]), (0.4, [-8, 0, 0]),
                               (0.6, [2, 0, 0]), (0.8, [10, 0, 0])]),
        "cloth_back": B(rot=[(0, [-8, 0, 0]), (0.2, [-2, 0, 0]), (0.4, [8, 0, 0]),
                              (0.6, [-2, 0, 0]), (0.8, [-8, 0, 0])]),
    })

    # ---------- attack (coup de dague vers l'avant) ----------
    atk_times = [0.0, 0.14, 0.28, 0.42, 0.55, 0.65]
    poses = [
        (base_hl, base_kl, base_hr, base_kr, base_foot_l, base_foot_r),
        (14, -28, 14, -28, 14, 14),
        (22, -40, 22, -40, 18, 18),
        (18, -34, 18, -34, 16, 16),
        (8, -18, 8, -18, 10, 10),
        (base_hl, base_kl, base_hr, base_kr, base_foot_l, base_foot_r),
    ]
    chest_rx = [-6, -4, -18, -14, -8, -6]
    chest_ry = [0, -20, 22, 26, 10, 0]
    arm_r_rx = [12, -25, 88, 70, 28, 12]
    fore_r_rx = [40, 70, 8, 14, 32, 40]
    hand_r_rx = [2, 10, 5, 4, 2, 2]
    anims["attack"] = A(0.65, False, {
        "body": B(pos=[(t, gy(poses[i][0], poses[i][1], poses[i][2], poses[i][3]))
                       for i, t in enumerate(atk_times)]),
        "chest": B(rot=[(t, [chest_rx[i], chest_ry[i], 0]) for i, t in enumerate(atk_times)]),
        "head": B(rot=[(0, [9, 0, 0]), (0.14, [6, 14, 0]), (0.28, [10, -10, 0]),
                        (0.42, [8, -14, 0]), (0.55, [9, -4, 0]), (0.65, [9, 0, 0])]),
        "jaw": B(rot=[(0, [-2, 0, 0]), (0.14, [-8, 0, 0]), (0.28, [-20, 0, 0]),
                       (0.42, [-10, 0, 0]), (0.65, [-2, 0, 0])]),
        "ear_l": B(rot=[(0, [0, 0, -8]), (0.14, [0, 0, -16]), (0.28, [0, 0, -4]),
                         (0.42, [0, 0, -14]), (0.65, [0, 0, -8])]),
        "ear_r": B(rot=[(0, [0, 0, 8]), (0.14, [0, 0, 16]), (0.28, [0, 0, 4]),
                         (0.42, [0, 0, 14]), (0.65, [0, 0, 8])]),
        "arm_l": B(rot=[(0, [8, 0, -8]), (0.14, [40, 0, -12]), (0.28, [-30, 0, -18]),
                         (0.42, [-24, 0, -16]), (0.55, [2, 0, -10]), (0.65, [8, 0, -8])]),
        "forearm_l": B(rot=[(0, [16, 0, 0]), (0.14, [35, 0, 0]), (0.28, [28, 0, 0]),
                             (0.55, [18, 0, 0]), (0.65, [16, 0, 0])]),
        "arm_r": B(rot=[(t, [arm_r_rx[i], 0, 8]) for i, t in enumerate(atk_times)]),
        "forearm_r": B(rot=[(t, [fore_r_rx[i], 0, 0]) for i, t in enumerate(atk_times)]),
        "hand_r": B(rot=[(t, [hand_r_rx[i], 0, 0]) for i, t in enumerate(atk_times)]),
        "weapon": B(rot=[(t, [w_rx(-18 if i in (0, 5) else 30 if i == 1 else -95 if i == 2 else -80 if i == 3 else -45,
                                     chest_rx[i] + arm_r_rx[i] + fore_r_rx[i] + hand_r_rx[i]), 0, 0])
                          for i, t in enumerate(atk_times)]),
        "leg_l": B(rot=[(t, [poses[i][0], 0, -4]) for i, t in enumerate(atk_times)]),
        "shin_l": B(rot=[(t, [poses[i][1], 0, 0]) for i, t in enumerate(atk_times)]),
        "foot_l": B(rot=[(t, [poses[i][4], 0, 0]) for i, t in enumerate(atk_times)]),
        "leg_r": B(rot=[(t, [poses[i][2], 0, 4]) for i, t in enumerate(atk_times)]),
        "shin_r": B(rot=[(t, [poses[i][3], 0, 0]) for i, t in enumerate(atk_times)]),
        "foot_r": B(rot=[(t, [poses[i][5], 0, 0]) for i, t in enumerate(atk_times)]),
        "cloth_front": B(rot=[(0, [1, 0, 0]), (0.14, [6, 0, 0]), (0.28, [-10, 0, 0]),
                               (0.42, [6, 0, 0]), (0.65, [1, 0, 0])]),
        "cloth_back": B(rot=[(0, [-3, 0, 0]), (0.14, [-8, 0, 0]), (0.28, [10, 0, 0]),
                              (0.42, [-4, 0, 0]), (0.65, [-3, 0, 0])]),
    })
    return anims


# ===========================================================================
# Gobelin lanceur : 1,5 bloc, lance des pierres. L1=6 L2=6 H=3 pivot=15
# ===========================================================================
def thrower_animations():
    P, L1, L2, H = 15, 6, 6, 3
    def gy(hl, kl, hr, kr):
        return [0, ground_y(hl, kl, hr, kr, P, L1, L2, H), 0]

    base_hl, base_kl = 8, -18
    base_hr, base_kr = 8, -18
    base_foot_l = flat(base_hl, base_kl)
    base_foot_r = flat(base_hr, base_kr)

    anims = {}
    anims["idle"] = A(3.0, True, {
        "body": B(pos=[(0, gy(base_hl, base_kl, base_hr, base_kr)), (3.0, gy(base_hl, base_kl, base_hr, base_kr))]),
        "chest": B(rot=[(0, [-9, 0, 0]), (0.75, [-7.5, 0, 1]), (1.5, [-9.5, 0, 0]),
                         (2.25, [-7.5, 0, -1]), (3.0, [-9, 0, 0])],
                   scale=[(0, [1, 1, 1]), (0.75, [1.022, 1.02, 1.022]), (1.5, [1, 1, 1]),
                          (2.25, [1.022, 1.02, 1.022]), (3.0, [1, 1, 1])]),
        "head": B(rot=[(0, [12, 0, 0]), (0.75, [10, 13, -2]), (1.5, [13, 0, 0]),
                        (2.25, [10, -13, 2]), (3.0, [12, 0, 0])]),
        "jaw": B(rot=[(0, [-2, 0, 0]), (0.75, [-4, 0, 0]), (1.5, [-2, 0, 0]),
                       (2.25, [-4, 0, 0]), (3.0, [-2, 0, 0])]),
        "hood": B(rot=[(0, [-2, 0, 0]), (0.75, [-1, 0, 1]), (1.5, [-2, 0, 0]),
                        (2.25, [-1, 0, -1]), (3.0, [-2, 0, 0])]),
        "ear_l": B(rot=[(0, [0, 0, -7]), (1.0, [0, 0, -7]), (1.1, [0, -12, -15]),
                         (1.2, [0, 0, -7]), (2.35, [0, 0, -7]), (2.43, [0, 8, -3]),
                         (2.51, [0, 0, -7]), (3.0, [0, 0, -7])]),
        "ear_r": B(rot=[(0, [0, 0, 7]), (0.5, [0, 0, 7]), (0.6, [0, 12, 15]),
                         (0.7, [0, 0, 7]), (2.0, [0, 0, 7]), (2.08, [0, -8, 3]),
                         (2.16, [0, 0, 7]), (3.0, [0, 0, 7])]),
        "arm_l": B(rot=[(0, [8, 0, -8]), (0.75, [10, 0, -7]), (1.5, [7, 0, -9]),
                         (2.25, [10, 0, -7]), (3.0, [8, 0, -8])]),
        "forearm_l": B(rot=[(0, [18, 0, 0]), (1.5, [21, 0, 0]), (3.0, [18, 0, 0])]),
        "arm_r": B(rot=[(0, [14, 0, 8]), (0.75, [17, 0, 7]), (1.5, [12, 0, 9]),
                         (2.25, [17, 0, 7]), (3.0, [14, 0, 8])]),
        "forearm_r": B(rot=[(0, [50, 0, 0]), (0.75, [53, 0, 0]), (1.5, [48, 0, 0]),
                             (2.25, [53, 0, 0]), (3.0, [50, 0, 0])]),
        "hand_r": B(rot=[(0, [-5, 0, 0]), (1.5, [-2, 0, 0]), (3.0, [-5, 0, 0])]),
        "satchel": B(rot=[(0, [0, 0, 0]), (0.75, [3, 0, 1]), (1.5, [0, 0, 0]),
                           (2.25, [3, 0, -1]), (3.0, [0, 0, 0])]),
        "leg_l": B(rot=[(0, [base_hl, 0, -4]), (3.0, [base_hl, 0, -4])]),
        "shin_l": B(rot=[(0, [base_kl, 0, 0]), (3.0, [base_kl, 0, 0])]),
        "foot_l": B(rot=[(0, [base_foot_l, 0, 0]), (3.0, [base_foot_l, 0, 0])]),
        "leg_r": B(rot=[(0, [base_hr, 0, 4]), (3.0, [base_hr, 0, 4])]),
        "shin_r": B(rot=[(0, [base_kr, 0, 0]), (3.0, [base_kr, 0, 0])]),
        "foot_r": B(rot=[(0, [base_foot_r, 0, 0]), (3.0, [base_foot_r, 0, 0])]),
        "cloth_front": B(rot=[(0, [1, 0, 0]), (0.75, [3, 0, 1]), (1.5, [0, 0, 0]),
                               (2.25, [3, 0, -1]), (3.0, [1, 0, 0])]),
        "cloth_back": B(rot=[(0, [-3, 0, 0]), (0.75, [-5, 0, -1]), (1.5, [-2, 0, 0]),
                              (2.25, [-5, 0, 1]), (3.0, [-3, 0, 0])]),
    })

    keys = [0.0, 0.225, 0.45, 0.675, 0.9]
    leg_l_pose = [(24, -14), (4, -12), (-18, -16), (10, -52), (24, -14)]
    leg_r_pose = [(-18, -16), (10, -52), (24, -14), (4, -12), (-18, -16)]
    foot_l = [-10, 8, 22, 22, -10]
    foot_r = [22, 22, -10, 8, 22]
    arm_l_keys = [-18, -6, 18, 6, -18]
    arm_r_keys = [22, 16, 10, 14, 22]
    anims["walk"] = A(0.9, True, {
        "body": B(pos=[(t, gy(leg_l_pose[i][0], leg_l_pose[i][1], leg_r_pose[i][0], leg_r_pose[i][1]))
                       for i, t in enumerate(keys)]),
        "chest": B(rot=[(0, [-11, 6, -2]), (0.225, [-10, 0, 0]), (0.45, [-11, -6, 2]),
                         (0.675, [-10, 0, 0]), (0.9, [-11, 6, -2])],
                   scale=[(0, [1, 1, 1]), (0.225, [1.014, 1.01, 1.014]), (0.45, [1, 1, 1]),
                          (0.675, [1.014, 1.01, 1.014]), (0.9, [1, 1, 1])]),
        "head": B(rot=[(0, [12, -5, 0]), (0.225, [14, 0, 1]), (0.45, [12, 5, 0]),
                        (0.675, [14, 0, -1]), (0.9, [12, -5, 0])]),
        "jaw": B(rot=[(0, [-4, 0, 0]), (0.45, [-1, 0, 0]), (0.9, [-4, 0, 0])]),
        "hood": B(rot=[(0, [-2, 0, 1]), (0.225, [-4, 0, 0]), (0.45, [-2, 0, -1]),
                        (0.675, [-4, 0, 0]), (0.9, [-2, 0, 1])]),
        "ear_l": B(rot=[(0, [0, 0, -6]), (0.225, [0, 0, -14]), (0.45, [0, 0, -2]),
                         (0.675, [0, 0, -14]), (0.9, [0, 0, -6])]),
        "ear_r": B(rot=[(0, [0, 0, 6]), (0.225, [0, 0, 14]), (0.45, [0, 0, 2]),
                         (0.675, [0, 0, 14]), (0.9, [0, 0, 6])]),
        "arm_l": B(rot=[(t, [arm_l_keys[i], 0, -8]) for i, t in enumerate(keys)]),
        "forearm_l": B(rot=[(0, [24, 0, 0]), (0.45, [14, 0, 0]), (0.9, [24, 0, 0])]),
        "arm_r": B(rot=[(t, [arm_r_keys[i], 0, 8]) for i, t in enumerate(keys)]),
        "forearm_r": B(rot=[(0, [44, 0, 0]), (0.225, [52, 0, 0]), (0.45, [58, 0, 0]),
                             (0.675, [52, 0, 0]), (0.9, [44, 0, 0])]),
        "satchel": B(rot=[(0, [5, 0, -1]), (0.225, [-4, 0, 1]), (0.45, [5, 0, 1]),
                           (0.675, [-4, 0, -1]), (0.9, [5, 0, -1])]),
        "leg_l": B(rot=[(t, [leg_l_pose[i][0], 0, -4]) for i, t in enumerate(keys)]),
        "shin_l": B(rot=[(t, [leg_l_pose[i][1], 0, 0]) for i, t in enumerate(keys)]),
        "foot_l": B(rot=[(t, [foot_l[i], 0, 0]) for i, t in enumerate(keys)]),
        "leg_r": B(rot=[(t, [leg_r_pose[i][0], 0, 4]) for i, t in enumerate(keys)]),
        "shin_r": B(rot=[(t, [leg_r_pose[i][1], 0, 0]) for i, t in enumerate(keys)]),
        "foot_r": B(rot=[(t, [foot_r[i], 0, 0]) for i, t in enumerate(keys)]),
        "cloth_front": B(rot=[(0, [9, 0, 0]), (0.225, [2, 0, 0]), (0.45, [-7, 0, 0]),
                               (0.675, [2, 0, 0]), (0.9, [9, 0, 0])]),
        "cloth_back": B(rot=[(0, [-7, 0, 0]), (0.225, [-2, 0, 0]), (0.45, [7, 0, 0]),
                              (0.675, [-2, 0, 0]), (0.9, [-7, 0, 0])]),
    })

    # ---------- throw (lancer par-dessus l'épaule, relâche à 0.50 s) ----------
    tt = [0.0, 0.22, 0.42, 0.50, 0.62, 0.85]
    poses = [
        (base_hl, base_kl, base_hr, base_kr, base_foot_l, base_foot_r),
        (12, -26, 12, -26, 14, 14),
        (4, -12, -4, -10, 8, 6),
        (18, -34, 16, -30, 16, 14),
        (16, -30, 14, -28, 14, 14),
        (base_hl, base_kl, base_hr, base_kr, base_foot_l, base_foot_r),
    ]
    chest_rx = [-9, -8, 8, -16, -20, -9]
    chest_ry = [0, -18, -12, 16, 20, 0]
    arm_r_rx = [14, -35, 220, 105, 65, 14]
    fore_r_rx = [50, 65, 45, 5, 15, 50]
    anims["throw"] = A(0.85, False, {
        "body": B(pos=[(t, gy(poses[i][0], poses[i][1], poses[i][2], poses[i][3]))
                       for i, t in enumerate(tt)]),
        "chest": B(rot=[(t, [chest_rx[i], chest_ry[i], 0]) for i, t in enumerate(tt)]),
        "head": B(rot=[(0, [12, 0, 0]), (0.22, [10, 12, 0]), (0.42, [4, 6, 0]),
                        (0.50, [8, -4, 0]), (0.62, [8, -6, 0]), (0.85, [12, 0, 0])]),
        "jaw": B(rot=[(0, [-2, 0, 0]), (0.22, [-6, 0, 0]), (0.42, [-14, 0, 0]),
                       (0.50, [-24, 0, 0]), (0.62, [-10, 0, 0]), (0.85, [-2, 0, 0])]),
        "hood": B(rot=[(0, [-2, 0, 0]), (0.22, [0, 0, 2]), (0.42, [-6, 0, 0]),
                        (0.50, [4, 0, -2]), (0.62, [-4, 0, 0]), (0.85, [-2, 0, 0])]),
        "ear_l": B(rot=[(0, [0, 0, -7]), (0.22, [0, 0, -14]), (0.42, [0, 0, -4]),
                         (0.50, [0, 0, -15]), (0.62, [0, 0, -6]), (0.85, [0, 0, -7])]),
        "ear_r": B(rot=[(0, [0, 0, 7]), (0.22, [0, 0, 14]), (0.42, [0, 0, 4]),
                         (0.50, [0, 0, 15]), (0.62, [0, 0, 6]), (0.85, [0, 0, 7])]),
        "arm_r": B(rot=[(t, [arm_r_rx[i], 0, 8 if i in (0, 5) else 15 if i in (1, 2) else 4])
                        for i, t in enumerate(tt)]),
        "forearm_r": B(rot=[(t, [fore_r_rx[i], 0, 0]) for i, t in enumerate(tt)]),
        "hand_r": B(rot=[(0, [-5, 0, 0]), (0.22, [-12, 0, 0]), (0.42, [-8, 0, 0]),
                          (0.50, [18, 0, 0]), (0.62, [4, 0, 0]), (0.85, [-5, 0, 0])]),
        "arm_l": B(rot=[(0, [8, 0, -8]), (0.22, [30, 0, -12]), (0.42, [65, 0, -12]),
                         (0.50, [-20, 0, -16]), (0.62, [-26, 0, -14]), (0.85, [8, 0, -8])]),
        "forearm_l": B(rot=[(0, [18, 0, 0]), (0.22, [32, 0, 0]), (0.42, [18, 0, 0]),
                             (0.50, [30, 0, 0]), (0.62, [24, 0, 0]), (0.85, [18, 0, 0])]),
        "satchel": B(rot=[(0, [0, 0, 0]), (0.22, [-10, 0, 4]), (0.42, [8, 0, -4]),
                           (0.50, [-14, 0, 5]), (0.62, [6, 0, -2]), (0.85, [0, 0, 0])]),
        "leg_l": B(rot=[(t, [poses[i][0], 0, -4]) for i, t in enumerate(tt)]),
        "shin_l": B(rot=[(t, [poses[i][1], 0, 0]) for i, t in enumerate(tt)]),
        "foot_l": B(rot=[(t, [poses[i][4], 0, 0]) for i, t in enumerate(tt)]),
        "leg_r": B(rot=[(t, [poses[i][2], 0, 4]) for i, t in enumerate(tt)]),
        "shin_r": B(rot=[(t, [poses[i][3], 0, 0]) for i, t in enumerate(tt)]),
        "foot_r": B(rot=[(t, [poses[i][5], 0, 0]) for i, t in enumerate(tt)]),
        "cloth_front": B(rot=[(0, [1, 0, 0]), (0.22, [5, 0, 0]), (0.42, [-7, 0, 0]),
                               (0.50, [-11, 0, 0]), (0.62, [7, 0, 0]), (0.85, [1, 0, 0])]),
        "cloth_back": B(rot=[(0, [-3, 0, 0]), (0.22, [-8, 0, 0]), (0.42, [7, 0, 0]),
                              (0.50, [12, 0, 0]), (0.62, [-6, 0, 0]), (0.85, [-3, 0, 0])]),
    })
    return anims


# ===========================================================================
# Grand Gobelin & Roi Gobelin : L1=10 L2=7 H=4 pivot=21
# ===========================================================================
def king_animations():
    P, L1, L2, H = 21, 10, 7, 4
    def gy(hl, kl, hr, kr):
        return [0, ground_y(hl, kl, hr, kr, P, L1, L2, H), 0]

    # Pose de base : trapu, jambes légèrement fléchies, masse tenue verticale
    # devant à droite, main gauche en garde.
    BHL, BKL = 6, -16
    BHR, BKR = 6, -16
    BFL = flat(BHL, BKL)
    BFR = flat(BHR, BKR)
    CH_RX, CH_RY = -5, 0
    ARM_L, FOR_L, HND_L = 12, 28, 0
    ARM_R, FOR_R, HND_R = 18, 32, 0
    WR = w_rx(0, CH_RX + ARM_R + FOR_R + HND_R)

    base_body = B(pos=[(0, gy(BHL, BKL, BHR, BKR))])

    anims = {}

    # ---------- idle (respiration, regard, clignements, oreilles, cape) ----------
    def blink(t0):
        return [(t0, [1, 1, 1]), (t0 + 0.08, [1, 0.08, 1]), (t0 + 0.18, [1, 1, 1])]
    anims["idle"] = A(3.6, True, {
        "body": B(pos=[(t, gy(BHL, BKL, BHR, BKR)) for t in [0, 0.9, 1.8, 2.7, 3.6]]),
        "chest": B(rot=[(0, [-5, 0, 0]), (0.9, [-3.2, 0, 0.8]), (1.8, [-5.5, 0, 0]),
                        (2.7, [-3.2, 0, -0.8]), (3.6, [-5, 0, 0])],
                   scale=[(0, [1, 1, 1]), (0.9, [1.03, 1.025, 1.03]), (1.8, [1, 1, 1]),
                          (2.7, [1.03, 1.025, 1.03]), (3.6, [1, 1, 1])]),
        "head": B(rot=[(0, [9, 0, 0]), (0.9, [7, 11, -2]), (1.8, [10, 0, 0]),
                        (2.7, [7, -11, 2]), (3.6, [9, 0, 0])]),
        "jaw": B(rot=[(0, [-2, 0, 0]), (0.9, [-5, 0, 0]), (1.8, [-2, 0, 0]),
                       (2.7, [-5, 0, 0]), (3.6, [-2, 0, 0])]),
        "eye_l": B(scale=sorted(blink(0) + blink(1.65) + blink(3.25))),
        "eye_r": B(scale=sorted(blink(0) + blink(1.65) + blink(3.25))),
        "ear_l": B(rot=[(0, [0, 0, -6]), (1.0, [0, 0, -6]), (1.12, [0, -8, -14]),
                         (1.24, [0, 0, -6]), (2.5, [0, 0, -6]), (2.6, [0, 6, -2]),
                         (2.7, [0, 0, -6]), (3.6, [0, 0, -6])]),
        "ear_r": B(rot=[(0, [0, 0, 6]), (0.45, [0, 0, 6]), (0.57, [0, 8, 14]),
                         (0.69, [0, 0, 6]), (2.1, [0, 0, 6]), (2.2, [0, -6, 2]),
                         (2.3, [0, 0, 6]), (3.6, [0, 0, 6])]),
        "crown": B(rot=[(0, [0, 0, 0]), (0.9, [0.6, 0, 0.5]), (1.8, [-0.4, 0, 0]),
                         (2.7, [0.6, 0, -0.5]), (3.6, [0, 0, 0])]),
        "arm_l": B(rot=[(0, [ARM_L, 0, -10]), (0.9, [ARM_L + 2, 0, -9.5]),
                         (1.8, [ARM_L - 1, 0, -11]), (2.7, [ARM_L + 2, 0, -9.5]),
                         (3.6, [ARM_L, 0, -10])]),
        "forearm_l": B(rot=[(0, [FOR_L, 0, 0]), (0.9, [FOR_L + 3, 0, 0]),
                             (1.8, [FOR_L - 2, 0, 0]), (2.7, [FOR_L + 3, 0, 0]),
                             (3.6, [FOR_L, 0, 0])]),
        "hand_l": B(rot=[(0, [HND_L, 0, 0]), (0.9, [HND_L + 4, 0, 0]),
                          (1.8, [HND_L, 0, 0]), (3.6, [HND_L, 0, 0])]),
        "arm_r": B(rot=[(0, [ARM_R, 0, 10]), (0.9, [ARM_R + 2, 0, 9.5]),
                         (1.8, [ARM_R - 1, 0, 11]), (2.7, [ARM_R + 2, 0, 9.5]),
                         (3.6, [ARM_R, 0, 10])]),
        "forearm_r": B(rot=[(0, [FOR_R, 0, 0]), (0.9, [FOR_R + 2, 0, 0]),
                             (1.8, [FOR_R - 2, 0, 0]), (2.7, [FOR_R + 2, 0, 0]),
                             (3.6, [FOR_R, 0, 0])]),
        "hand_r": B(rot=[(0, [HND_R, 0, 0]), (1.8, [HND_R, 0, 0]), (3.6, [HND_R, 0, 0])]),
        "weapon": B(rot=[(0, [WR, 0, -10]),
                          (0.9, [w_rx(1, CH_RX + ARM_R + 2 + FOR_R + 2), 0, -9.5]),
                          (1.8, [w_rx(-1, CH_RX - 1 + ARM_R - 1 + FOR_R - 2), 0, -11]),
                          (2.7, [w_rx(1, CH_RX + ARM_R + 2 + FOR_R + 2), 0, -9.5]),
                          (3.6, [WR, 0, -10])]),
        "pauldron_l": B(rot=[(0, [0.5, 0, 0.4]), (0.9, [-0.5, 0, 0.8]),
                              (1.8, [0.5, 0, -0.4]), (2.7, [-0.5, 0, -0.8]),
                              (3.6, [0.5, 0, 0.4])]),
        "pauldron_r": B(rot=[(0, [0.5, 0, -0.4]), (0.9, [-0.5, 0, -0.8]),
                              (1.8, [0.5, 0, 0.4]), (2.7, [-0.5, 0, 0.8]),
                              (3.6, [0.5, 0, -0.4])]),
        "leg_l": B(rot=[(0, [BHL, 0, -5]), (3.6, [BHL, 0, -5])]),
        "shin_l": B(rot=[(0, [BKL, 0, 0]), (3.6, [BKL, 0, 0])]),
        "foot_l": B(rot=[(0, [BFL, 0, 0]), (3.6, [BFL, 0, 0])]),
        "leg_r": B(rot=[(0, [BHR, 0, 5]), (3.6, [BHR, 0, 5])]),
        "shin_r": B(rot=[(0, [BKR, 0, 0]), (3.6, [BKR, 0, 0])]),
        "foot_r": B(rot=[(0, [BFR, 0, 0]), (3.6, [BFR, 0, 0])]),
        "cloth_front": B(rot=[(0, [1, 0, 0]), (0.9, [3, 0, 1.5]), (1.8, [0, 0, 0]),
                               (2.7, [3, 0, -1.5]), (3.6, [1, 0, 0])]),
        "cloth_back": B(rot=[(0, [-4, 0, 0]), (0.9, [-6, 0, -2]), (1.8, [-3, 0, 0]),
                              (2.7, [-6, 0, 2]), (3.6, [-4, 0, 0])]),
        "cape_tip": B(rot=[(0, [-3, 0, 0]), (1.1, [-6, 0, -2.5]), (2.0, [-2, 0, 0]),
                            (2.9, [-6, 0, 2.5]), (3.6, [-3, 0, 0])]),
    })

    # ---------- walk (pas lourds, masse portée haute) ----------
    wk = [0.0, 0.35, 0.7, 1.05, 1.4]
    lp = [(24, -14), (2, -14), (-20, -16), (12, -52), (24, -14)]
    rp = [(-20, -16), (12, -52), (24, -14), (2, -14), (-20, -16)]
    fl = [-10, 12, 20, 24, -10]
    fr = [20, 24, -10, 12, 20]
    arm_l_w = [-22, -8, 22, 8, -22]
    arm_r_w = [24, 18, 8, 14, 24]
    fore_r_w = [32, 34, 36, 35, 32]
    chest_rx_w = [-7, -6, -7, -6, -7]
    w_world_w = [-2, 0, 2, 0, -2]
    anims["walk"] = A(1.4, True, {
        "body": B(pos=[(t, gy(lp[i][0], lp[i][1], rp[i][0], rp[i][1])) for i, t in enumerate(wk)]),
        "chest": B(rot=[(0, [-7, 6, -2.5]), (0.35, [-6, 0, 0]), (0.7, [-7, -6, 2.5]),
                         (1.05, [-6, 0, 0]), (1.4, [-7, 6, -2.5])],
                   scale=[(0, [1, 1, 1]), (0.35, [1.015, 1.012, 1.015]), (0.7, [1, 1, 1]),
                          (1.05, [1.015, 1.012, 1.015]), (1.4, [1, 1, 1])]),
        "head": B(rot=[(0, [9, -5, 0]), (0.35, [11, 0, 1]), (0.7, [9, 5, 0]),
                        (1.05, [11, 0, -1]), (1.4, [9, -5, 0])]),
        "jaw": B(rot=[(0, [-5, 0, 0]), (0.35, [-2, 0, 0]), (0.7, [-5, 0, 0]),
                       (1.05, [-2, 0, 0]), (1.4, [-5, 0, 0])]),
        "eye_l": B(scale=[(0, [1, 1, 1]), (0.64, [1, 1, 1]), (0.72, [1, 0.1, 1]),
                           (0.8, [1, 1, 1]), (1.4, [1, 1, 1])]),
        "eye_r": B(scale=[(0, [1, 1, 1]), (0.64, [1, 1, 1]), (0.72, [1, 0.1, 1]),
                           (0.8, [1, 1, 1]), (1.4, [1, 1, 1])]),
        "ear_l": B(rot=[(0, [0, 0, -5]), (0.35, [0, 0, -12]), (0.7, [0, 0, 0]),
                         (1.05, [0, 0, -12]), (1.4, [0, 0, -5])]),
        "ear_r": B(rot=[(0, [0, 0, 5]), (0.35, [0, 0, 12]), (0.7, [0, 0, 0]),
                         (1.05, [0, 0, 12]), (1.4, [0, 0, 5])]),
        "crown": B(rot=[(0, [1, 0, 1]), (0.35, [-1, 0, 0]), (0.7, [1, 0, -1]),
                         (1.05, [-1, 0, 0]), (1.4, [1, 0, 1])]),
        "arm_l": B(rot=[(t, [arm_l_w[i], 0, -10]) for i, t in enumerate(wk)]),
        "forearm_l": B(rot=[(0, [26, 0, 0]), (0.35, [18, 0, 0]), (0.7, [22, 0, 0]),
                             (1.05, [18, 0, 0]), (1.4, [26, 0, 0])]),
        "hand_l": B(rot=[(0, [6, 0, 0]), (0.7, [-4, 0, 0]), (1.4, [6, 0, 0])]),
        "arm_r": B(rot=[(t, [arm_r_w[i], 0, 10]) for i, t in enumerate(wk)]),
        "forearm_r": B(rot=[(t, [fore_r_w[i], 0, 0]) for i, t in enumerate(wk)]),
        "weapon": B(rot=[(t, [w_rx(w_world_w[i], chest_rx_w[i] + arm_r_w[i] + fore_r_w[i]), 0, -10])
                          for i, t in enumerate(wk)]),
        "pauldron_l": B(rot=[(0, [-3, 0, 2]), (0.35, [2, 0, 0]), (0.7, [3, 0, -2]),
                              (1.05, [-2, 0, 0]), (1.4, [-3, 0, 2])]),
        "pauldron_r": B(rot=[(0, [3, 0, -2]), (0.35, [-2, 0, 0]), (0.7, [-3, 0, 2]),
                              (1.05, [2, 0, 0]), (1.4, [3, 0, -2])]),
        "leg_l": B(rot=[(t, [lp[i][0], 0, -5]) for i, t in enumerate(wk)]),
        "shin_l": B(rot=[(t, [lp[i][1], 0, 0]) for i, t in enumerate(wk)]),
        "foot_l": B(rot=[(t, [fl[i], 0, 0]) for i, t in enumerate(wk)]),
        "leg_r": B(rot=[(t, [rp[i][0], 0, 5]) for i, t in enumerate(wk)]),
        "shin_r": B(rot=[(t, [rp[i][1], 0, 0]) for i, t in enumerate(wk)]),
        "foot_r": B(rot=[(t, [fr[i], 0, 0]) for i, t in enumerate(wk)]),
        "cloth_front": B(rot=[(0, [9, 0, 1]), (0.35, [2, 0, 0]), (0.7, [-7, 0, -1]),
                               (1.05, [2, 0, 0]), (1.4, [9, 0, 1])]),
        "cloth_back": B(rot=[(0, [-8, 0, -1]), (0.35, [-4, 0, 0]), (0.7, [6, 0, 1]),
                              (1.05, [-4, 0, 0]), (1.4, [-8, 0, -1])]),
        "cape_tip": B(rot=[(0, [-4, 0, -2]), (0.35, [5, 0, 0]), (0.7, [8, 0, 2]),
                            (1.05, [-6, 0, 0]), (1.4, [-4, 0, -2])]),
    })

    # ---------- roar (rugissement) ----------
    rt = [0.0, 0.20, 0.45, 0.75, 1.10, 1.50]
    rposes = [
        (BHL, BKL, BHR, BKR, BFL, BFR),
        (20, -40, 20, -40, 20, 20),
        (6, -14, 6, -14, 8, 8),
        (7, -16, 7, -16, 9, 9),
        (8, -18, 8, -18, 10, 10),
        (BHL, BKL, BHR, BKR, BFL, BFR),
    ]
    c_rx = [-5, -12, 10, 8, -4, -5]
    a_l = [12, 25, -10, -8, 8, 12]
    a_r = [18, 20, -5, -3, 12, 18]
    f_l = [28, 50, 25, 26, 28, 28]
    f_r = [32, 50, 35, 34, 34, 32]
    anims["roar"] = A(1.5, False, {
        "body": B(pos=[(t, gy(rposes[i][0], rposes[i][1], rposes[i][2], rposes[i][3]))
                       for i, t in enumerate(rt)]),
        "chest": B(rot=[(t, [c_rx[i], 0, 0]) for i, t in enumerate(rt)],
                   scale=[(0, [1, 1, 1]), (0.20, [0.97, 0.95, 0.97]), (0.45, [1.07, 1.08, 1.07]),
                          (0.75, [1.05, 1.05, 1.05]), (1.10, [1, 1, 1]), (1.50, [1, 1, 1])]),
        "head": B(rot=[(0, [9, 0, 0]), (0.20, [-2, 0, 0]), (0.45, [28, 0, 0]),
                        (0.75, [26, 0, 2]), (1.10, [4, 0, 0]), (1.50, [9, 0, 0])]),
        "jaw": B(rot=[(0, [-2, 0, 0]), (0.20, [-8, 0, 0]), (0.45, [-38, 0, 0]),
                       (0.75, [-34, 0, 0]), (1.10, [-6, 0, 0]), (1.50, [-2, 0, 0])]),
        "eye_l": B(scale=[(0, [1, 1, 1]), (0.45, [1.16, 1.18, 1]), (0.75, [1.13, 1.15, 1]),
                           (1.10, [1, 1, 1]), (1.50, [1, 1, 1])]),
        "eye_r": B(scale=[(0, [1, 1, 1]), (0.45, [1.16, 1.18, 1]), (0.75, [1.13, 1.15, 1]),
                           (1.10, [1, 1, 1]), (1.50, [1, 1, 1])]),
        "ear_l": B(rot=[(0, [0, 0, -6]), (0.20, [0, 0, 4]), (0.45, [0, 0, -18]),
                         (0.75, [0, 0, -16]), (1.10, [0, 0, -7]), (1.50, [0, 0, -6])]),
        "ear_r": B(rot=[(0, [0, 0, 6]), (0.20, [0, 0, -4]), (0.45, [0, 0, 18]),
                         (0.75, [0, 0, 16]), (1.10, [0, 0, 7]), (1.50, [0, 0, 6])]),
        "crown": B(rot=[(0, [0, 0, 0]), (0.20, [-2, 0, 0]), (0.45, [4, 0, 0]),
                         (0.75, [3, 0, 0]), (1.10, [0, 0, 0]), (1.50, [0, 0, 0])]),
        "arm_l": B(rot=[(0, [12, 0, -10]), (0.20, [25, 0, -4]), (0.45, [-10, 0, -62]),
                         (0.75, [-8, 0, -58]), (1.10, [10, 0, -22]), (1.50, [12, 0, -10])]),
        "forearm_l": B(rot=[(0, [28, 0, 0]), (0.20, [50, 0, 0]), (0.45, [25, 0, 0]),
                             (0.75, [26, 0, 0]), (1.10, [20, 0, 0]), (1.50, [28, 0, 0])]),
        "hand_l": B(rot=[(0, [0, 0, 0]), (0.45, [-18, 0, 0]), (0.75, [-14, 0, 0]),
                          (1.10, [0, 0, 0]), (1.50, [0, 0, 0])]),
        "arm_r": B(rot=[(0, [18, 0, 10]), (0.20, [20, 0, 4]), (0.45, [-5, 0, 55]),
                         (0.75, [-3, 0, 52]), (1.10, [14, 0, 22]), (1.50, [18, 0, 10])]),
        "forearm_r": B(rot=[(0, [32, 0, 0]), (0.20, [50, 0, 0]), (0.45, [35, 0, 0]),
                             (0.75, [34, 0, 0]), (1.10, [34, 0, 0]), (1.50, [32, 0, 0])]),
        "weapon": B(rot=[(0, [WR, 0, -10]), (0.20, [w_rx(15, c_rx[1] + a_r[1] + f_r[1]), 0, -4]),
                          (0.45, [w_rx(-20, c_rx[2] + a_r[2] + f_r[2]), 0, -55]),
                          (0.75, [w_rx(-16, c_rx[3] + a_r[3] + f_r[3]), 0, -52]),
                          (1.10, [w_rx(-5, c_rx[4] + a_r[4] + f_r[4]), 0, -22]),
                          (1.50, [WR, 0, -10])]),
        "pauldron_l": B(rot=[(0, [0.5, 0, 0.4]), (0.20, [-4, 0, 4]), (0.45, [6, 0, -8]),
                              (0.75, [4, 0, -6]), (1.10, [0, 0, 0]), (1.50, [0.5, 0, 0.4])]),
        "pauldron_r": B(rot=[(0, [0.5, 0, -0.4]), (0.20, [-4, 0, -4]), (0.45, [6, 0, 8]),
                              (0.75, [4, 0, 6]), (1.10, [0, 0, 0]), (1.50, [0.5, 0, -0.4])]),
        "leg_l": B(rot=[(t, [rposes[i][0], 0, -5]) for i, t in enumerate(rt)]),
        "shin_l": B(rot=[(t, [rposes[i][1], 0, 0]) for i, t in enumerate(rt)]),
        "foot_l": B(rot=[(t, [rposes[i][4], 0, 0]) for i, t in enumerate(rt)]),
        "leg_r": B(rot=[(t, [rposes[i][2], 0, 5]) for i, t in enumerate(rt)]),
        "shin_r": B(rot=[(t, [rposes[i][3], 0, 0]) for i, t in enumerate(rt)]),
        "foot_r": B(rot=[(t, [rposes[i][5], 0, 0]) for i, t in enumerate(rt)]),
        "cloth_front": B(rot=[(0, [1, 0, 0]), (0.20, [7, 0, 0]), (0.45, [-9, 0, 0]),
                               (0.75, [-7, 0, 0]), (1.10, [2, 0, 0]), (1.50, [1, 0, 0])]),
        "cloth_back": B(rot=[(0, [-4, 0, 0]), (0.20, [5, 0, 0]), (0.45, [-22, 0, 0]),
                              (0.75, [-18, 0, 0]), (1.10, [-4, 0, 0]), (1.50, [-4, 0, 0])]),
        "cape_tip": B(rot=[(0, [-3, 0, 0]), (0.20, [8, 0, 0]), (0.45, [-26, 0, 0]),
                            (0.85, [10, 0, 0]), (1.2, [-8, 0, 0]), (1.5, [-3, 0, 0])]),
    })

    # ---------- smash (coup de masse écrasant au sol devant lui) ----------
    st = [0.0, 0.25, 0.45, 0.60, 0.72, 0.88, 1.08, 1.40]
    sp = [
        (BHL, BKL, BHR, BKR, BFL, BFR),
        (20, -40, 20, -40, 20, 20),
        (8, -18, 8, -18, 10, 10),
        (16, -32, 16, -32, 16, 16),
        (30, -56, 30, -56, 26, 26),
        (32, -60, 32, -60, 28, 28),
        (16, -32, 16, -32, 16, 16),
        (BHL, BKL, BHR, BKR, BFL, BFR),
    ]
    ch_rx = [-5, -2, 12, -2, -28, -30, -12, -5]
    ch_ry = [0, -8, -18, -4, 10, 12, 5, 0]
    ch_rz = [0, 0, 0, 0, 4, 3, 1, 0]
    arm_r_s = [18, 120, 200, 150, 55, 50, 32, 18]
    fore_r_s = [32, 28, 35, 22, 10, 12, 24, 32]
    hand_r_s = [0, 4, 10, 4, 5, 5, 2, 0]
    world_s = [0, -15, 25, -35, -120, -112, -45, 0]
    arm_l_s = [12, 42, 58, 30, -35, -32, -10, 12]
    fore_l_s = [28, 35, 40, 28, 20, 22, 26, 28]
    anims["smash"] = A(1.4, False, {
        "body": B(pos=[(t, gy(sp[i][0], sp[i][1], sp[i][2], sp[i][3])) for i, t in enumerate(st)]),
        "chest": B(rot=[(t, [ch_rx[i], ch_ry[i], ch_rz[i]]) for i, t in enumerate(st)],
                   scale=[(0, [1, 1, 1]), (0.45, [1.04, 1.03, 1.04]), (0.72, [0.98, 0.96, 0.98]),
                          (0.88, [0.98, 0.97, 0.98]), (1.4, [1, 1, 1])]),
        "head": B(rot=[(0, [9, 0, 0]), (0.25, [0, 8, 0]), (0.45, [-8, 10, 0]),
                        (0.60, [4, 2, 0]), (0.72, [18, -4, 0]), (0.88, [16, -6, 0]),
                        (1.08, [10, -2, 0]), (1.40, [9, 0, 0])]),
        "jaw": B(rot=[(0, [-2, 0, 0]), (0.25, [-4, 0, 0]), (0.45, [-10, 0, 0]),
                       (0.72, [-25, 0, 0]), (0.88, [-18, 0, 0]), (1.08, [-6, 0, 0]),
                       (1.40, [-2, 0, 0])]),
        "eye_l": B(scale=[(0, [1, 1, 1]), (0.45, [1.08, 1.08, 1]), (0.72, [1.15, 1.1, 1]),
                           (1.08, [1, 1, 1]), (1.4, [1, 1, 1])]),
        "eye_r": B(scale=[(0, [1, 1, 1]), (0.45, [1.08, 1.08, 1]), (0.72, [1.15, 1.1, 1]),
                           (1.08, [1, 1, 1]), (1.4, [1, 1, 1])]),
        "ear_l": B(rot=[(0, [0, 0, -6]), (0.45, [0, 0, -16]), (0.60, [0, 0, -2]),
                         (0.72, [0, 0, 6]), (0.88, [0, 0, -10]), (1.08, [0, 0, -8]),
                         (1.4, [0, 0, -6])]),
        "ear_r": B(rot=[(0, [0, 0, 6]), (0.45, [0, 0, 16]), (0.60, [0, 0, 2]),
                         (0.72, [0, 0, -6]), (0.88, [0, 0, 10]), (1.08, [0, 0, 8]),
                         (1.4, [0, 0, 6])]),
        "crown": B(rot=[(0, [0, 0, 0]), (0.45, [-3, 0, 3]), (0.72, [3, 0, -3]),
                         (0.88, [2, 0, -2]), (1.4, [0, 0, 0])]),
        "arm_r": B(rot=[(t, [arm_r_s[i], 0, 10 if i in (0, 7) else 16 if i in (1, 2) else 6])
                        for i, t in enumerate(st)]),
        "forearm_r": B(rot=[(t, [fore_r_s[i], 0, 0]) for i, t in enumerate(st)]),
        "hand_r": B(rot=[(t, [hand_r_s[i], 0, 0]) for i, t in enumerate(st)]),
        "weapon": B(rot=[(t, [w_rx(world_s[i], ch_rx[i] + arm_r_s[i] + fore_r_s[i] + hand_r_s[i]), 0,
                                   0 if i not in (1, 2) else 8])
                          for i, t in enumerate(st)]),
        "arm_l": B(rot=[(t, [arm_l_s[i], 0, -10 if i in (0, 7) else -18 if i in (1, 2) else -30 if i in (4, 5) else -16])
                        for i, t in enumerate(st)]),
        "forearm_l": B(rot=[(t, [fore_l_s[i], 0, 0]) for i, t in enumerate(st)]),
        "hand_l": B(rot=[(0, [0, 0, 0]), (0.45, [-10, 0, 0]), (0.72, [12, 0, 0]),
                          (0.88, [6, 0, 0]), (1.4, [0, 0, 0])]),
        "pauldron_l": B(rot=[(0, [0.5, 0, 0.4]), (0.45, [-6, 0, -6]), (0.72, [8, 0, 6]),
                              (0.88, [4, 0, 3]), (1.4, [0.5, 0, 0.4])]),
        "pauldron_r": B(rot=[(0, [0.5, 0, -0.4]), (0.45, [-8, 0, 6]), (0.72, [10, 0, -6]),
                              (0.88, [6, 0, -3]), (1.4, [0.5, 0, -0.4])]),
        "leg_l": B(rot=[(t, [sp[i][0], 0, -5]) for i, t in enumerate(st)]),
        "shin_l": B(rot=[(t, [sp[i][1], 0, 0]) for i, t in enumerate(st)]),
        "foot_l": B(rot=[(t, [sp[i][4], 0, 0]) for i, t in enumerate(st)]),
        "leg_r": B(rot=[(t, [sp[i][2], 0, 5]) for i, t in enumerate(st)]),
        "shin_r": B(rot=[(t, [sp[i][3], 0, 0]) for i, t in enumerate(st)]),
        "foot_r": B(rot=[(t, [sp[i][5], 0, 0]) for i, t in enumerate(st)]),
        "cloth_front": B(rot=[(0, [1, 0, 0]), (0.45, [6, 0, 0]), (0.72, [-14, 0, 0]),
                               (0.88, [-8, 0, 0]), (1.08, [4, 0, 0]), (1.4, [1, 0, 0])]),
        "cloth_back": B(rot=[(0, [-4, 0, 0]), (0.45, [8, 0, 0]), (0.72, [-18, 0, 0]),
                              (0.88, [-10, 0, 0]), (1.08, [2, 0, 0]), (1.4, [-4, 0, 0])]),
        "cape_tip": B(rot=[(0, [-3, 0, 0]), (0.5, [10, 0, 0]), (0.78, [-24, 0, 0]),
                            (1.0, [-10, 0, 0]), (1.2, [2, 0, 0]), (1.4, [-3, 0, 0])]),
    })

    # ---------- slam (ecrasement a deux mains au sol, au centre) ----------
    lt = [0.0, 0.30, 0.55, 0.68, 0.86, 1.02, 1.30, 1.80]
    lp2 = [
        (BHL, BKL, BHR, BKR, BFL, BFR),
        (20, -40, 20, -40, 20, 20),
        (6, -12, 6, -12, 6, 6),
        (12, -24, 12, -24, 12, 12),
        (34, -62, 34, -62, 28, 28),
        (32, -58, 32, -58, 26, 26),
        (16, -32, 16, -32, 16, 16),
        (BHL, BKL, BHR, BKR, BFL, BFR),
    ]
    l_ch_rx = [-5, -3, 14, 2, -34, -30, -10, -5]
    l_arm_r = [18, 105, 205, 150, 50, 46, 28, 18]
    l_fore_r = [32, 35, 30, 22, 12, 14, 26, 32]
    l_hand_r = [0, 4, 5, 2, 5, 5, 2, 0]
    l_world = [0, -10, 35, 0, -120, -112, -40, 0]
    l_arm_l = [12, 105, 200, 150, 50, 46, 28, 12]
    l_fore_l = [28, 30, 35, 25, 18, 20, 26, 28]
    l_arm_l_rz = [-10, 4, 18, 10, 14, 12, -2, -10]
    anims["slam"] = A(1.8, False, {
        "body": B(pos=[(t, gy(lp2[i][0], lp2[i][1], lp2[i][2], lp2[i][3])) for i, t in enumerate(lt)]),
        "chest": B(rot=[(t, [l_ch_rx[i], 0, 0]) for i, t in enumerate(lt)],
                   scale=[(0, [1, 1, 1]), (0.55, [1.04, 1.03, 1.04]), (0.86, [0.97, 0.95, 0.97]),
                          (1.02, [0.98, 0.96, 0.98]), (1.8, [1, 1, 1])]),
        "head": B(rot=[(0, [9, 0, 0]), (0.30, [4, 0, 0]), (0.55, [-8, 0, 0]),
                        (0.68, [0, 0, 0]), (0.86, [22, 0, 0]), (1.02, [18, 0, 0]),
                        (1.30, [10, 0, 0]), (1.80, [9, 0, 0])]),
        "jaw": B(rot=[(0, [-2, 0, 0]), (0.30, [-6, 0, 0]), (0.55, [-16, 0, 0]),
                       (0.68, [-10, 0, 0]), (0.86, [-30, 0, 0]), (1.02, [-20, 0, 0]),
                       (1.30, [-6, 0, 0]), (1.80, [-2, 0, 0])]),
        "eye_l": B(scale=[(0, [1, 1, 1]), (0.55, [1.12, 1.12, 1]), (0.86, [1.16, 1.1, 1]),
                           (1.3, [1, 1, 1]), (1.8, [1, 1, 1])]),
        "eye_r": B(scale=[(0, [1, 1, 1]), (0.55, [1.12, 1.12, 1]), (0.86, [1.16, 1.1, 1]),
                           (1.3, [1, 1, 1]), (1.8, [1, 1, 1])]),
        "ear_l": B(rot=[(0, [0, 0, -6]), (0.55, [0, 0, -14]), (0.68, [0, 0, -4]),
                         (0.86, [0, 0, 8]), (1.02, [0, 0, -10]), (1.30, [0, 0, -8]),
                         (1.80, [0, 0, -6])]),
        "ear_r": B(rot=[(0, [0, 0, 6]), (0.55, [0, 0, 14]), (0.68, [0, 0, 4]),
                         (0.86, [0, 0, -8]), (1.02, [0, 0, 10]), (1.30, [0, 0, 8]),
                         (1.80, [0, 0, 6])]),
        "crown": B(rot=[(0, [0, 0, 0]), (0.55, [-4, 0, 0]), (0.86, [5, 0, 0]),
                        (1.02, [3, 0, 0]), (1.8, [0, 0, 0])]),
        "arm_r": B(rot=[(t, [l_arm_r[i], 0, 10 if i in (0, 7) else 12])
                        for i, t in enumerate(lt)]),
        "forearm_r": B(rot=[(t, [l_fore_r[i], 0, 0]) for i, t in enumerate(lt)]),
        "hand_r": B(rot=[(t, [l_hand_r[i], 0, 0]) for i, t in enumerate(lt)]),
        "weapon": B(rot=[(t, [w_rx(l_world[i], l_ch_rx[i] + l_arm_r[i] + l_fore_r[i] + l_hand_r[i]), 0, 0])
                          for i, t in enumerate(lt)]),
        "arm_l": B(rot=[(t, [l_arm_l[i], 0, l_arm_l_rz[i]]) for i, t in enumerate(lt)]),
        "forearm_l": B(rot=[(t, [l_fore_l[i], 0, 0]) for i, t in enumerate(lt)]),
        "hand_l": B(rot=[(0, [0, 0, 0]), (0.55, [-12, 0, 0]), (0.86, [14, 0, 0]),
                          (1.02, [8, 0, 0]), (1.8, [0, 0, 0])]),
        "pauldron_l": B(rot=[(0, [0.5, 0, 0.4]), (0.55, [-8, 0, -4]), (0.86, [10, 0, 6]),
                              (1.02, [6, 0, 4]), (1.8, [0.5, 0, 0.4])]),
        "pauldron_r": B(rot=[(0, [0.5, 0, -0.4]), (0.55, [-8, 0, 4]), (0.86, [10, 0, -6]),
                              (1.02, [6, 0, -4]), (1.8, [0.5, 0, -0.4])]),
        "leg_l": B(rot=[(t, [lp2[i][0], 0, -5]) for i, t in enumerate(lt)]),
        "shin_l": B(rot=[(t, [lp2[i][1], 0, 0]) for i, t in enumerate(lt)]),
        "foot_l": B(rot=[(t, [lp2[i][4], 0, 0]) for i, t in enumerate(lt)]),
        "leg_r": B(rot=[(t, [lp2[i][2], 0, 5]) for i, t in enumerate(lt)]),
        "shin_r": B(rot=[(t, [lp2[i][3], 0, 0]) for i, t in enumerate(lt)]),
        "foot_r": B(rot=[(t, [lp2[i][5], 0, 0]) for i, t in enumerate(lt)]),
        "cloth_front": B(rot=[(0, [1, 0, 0]), (0.55, [6, 0, 0]), (0.86, [-16, 0, 0]),
                               (1.02, [-8, 0, 0]), (1.3, [3, 0, 0]), (1.8, [1, 0, 0])]),
        "cloth_back": B(rot=[(0, [-4, 0, 0]), (0.55, [10, 0, 0]), (0.86, [-22, 0, 0]),
                              (1.02, [-12, 0, 0]), (1.3, [2, 0, 0]), (1.8, [-4, 0, 0])]),
        "cape_tip": B(rot=[(0, [-3, 0, 0]), (0.6, [12, 0, 0]), (0.92, [-28, 0, 0]),
                            (1.12, [-12, 0, 0]), (1.35, [4, 0, 0]), (1.8, [-3, 0, 0])]),
    })

    # ---------- stomp (coup de pied au sol, appui sur la jambe droite) ----------
    tt2 = [0.0, 0.20, 0.40, 0.50, 0.62, 0.85, 1.05]
    tp = [
        (BHL, BKL, BHR, BKR, BFL, BFR),
        (28, -52, 2, -14, 24, 12),
        (72, -86, 0, -14, 10, 12),
        (10, -20, 4, -14, 8, 10),
        (14, -28, 6, -16, 14, 10),
        (10, -22, 6, -16, 12, 10),
        (BHL, BKL, BHR, BKR, BFL, BFR),
    ]
    t_ch_rx = [-5, -6, -2, -14, -16, -8, -5]
    t_ch_rz = [0, -4, -8, 2, 1, 0, 0]
    t_ch_ry = [0, 3, 6, 0, 0, 0, 0]
    anims["stomp"] = A(1.05, False, {
        "body": B(pos=[(t, gy(tp[i][0], tp[i][1], tp[i][2], tp[i][3])) for i, t in enumerate(tt2)]),
        "chest": B(rot=[(t, [t_ch_rx[i], t_ch_ry[i], t_ch_rz[i]]) for i, t in enumerate(tt2)]),
        "head": B(rot=[(0, [9, 0, 0]), (0.20, [8, -2, 3]), (0.40, [4, -4, 6]),
                        (0.50, [10, 0, 0]), (0.62, [8, 0, 0]), (1.05, [9, 0, 0])]),
        "jaw": B(rot=[(0, [-2, 0, 0]), (0.20, [-6, 0, 0]), (0.40, [-10, 0, 0]),
                       (0.50, [-22, 0, 0]), (0.62, [-12, 0, 0]), (1.05, [-2, 0, 0])]),
        "eye_l": B(scale=[(0, [1, 1, 1]), (0.40, [1.12, 1.12, 1]), (0.50, [1.16, 1.1, 1]),
                           (0.8, [1, 1, 1]), (1.05, [1, 1, 1])]),
        "eye_r": B(scale=[(0, [1, 1, 1]), (0.40, [1.12, 1.12, 1]), (0.50, [1.16, 1.1, 1]),
                           (0.8, [1, 1, 1]), (1.05, [1, 1, 1])]),
        "ear_l": B(rot=[(0, [0, 0, -6]), (0.40, [0, 0, 4]), (0.50, [0, 0, -14]),
                         (0.62, [0, 0, -6]), (1.05, [0, 0, -6])]),
        "ear_r": B(rot=[(0, [0, 0, 6]), (0.40, [0, 0, -4]), (0.50, [0, 0, 14]),
                         (0.62, [0, 0, 6]), (1.05, [0, 0, 6])]),
        "crown": B(rot=[(0, [0, 0, 0]), (0.40, [-2, 0, 2]), (0.50, [3, 0, -2]),
                         (0.62, [1, 0, 0]), (1.05, [0, 0, 0])]),
        "arm_l": B(rot=[(0, [12, 0, -10]), (0.20, [4, 0, -24]), (0.40, [-10, 0, -36]),
                         (0.50, [6, 0, -26]), (0.62, [4, 0, -22]), (0.85, [8, 0, -14]),
                         (1.05, [12, 0, -10])]),
        "forearm_l": B(rot=[(0, [28, 0, 0]), (0.40, [20, 0, 0]), (0.50, [14, 0, 0]),
                             (1.05, [28, 0, 0])]),
        "arm_r": B(rot=[(0, [18, 0, 10]), (0.20, [12, 0, 22]), (0.40, [10, 0, 30]),
                         (0.50, [16, 0, 20]), (0.62, [14, 0, 18]), (0.85, [16, 0, 12]),
                         (1.05, [18, 0, 10])]),
        "forearm_r": B(rot=[(0, [32, 0, 0]), (0.40, [36, 0, 0]), (0.50, [28, 0, 0]),
                             (1.05, [32, 0, 0])]),
        "weapon": B(rot=[(0, [WR, 0, -10]), (0.20, [w_rx(4, t_ch_rx[1] + 12 + 34), 0, -22]),
                          (0.40, [w_rx(10, t_ch_rx[2] + 10 + 36), 0, -30]),
                          (0.50, [w_rx(-4, t_ch_rx[3] + 16 + 28), 0, -20]),
                          (0.62, [w_rx(0, t_ch_rx[4] + 14 + 30), 0, -18]),
                          (1.05, [WR, 0, -10])]),
        "pauldron_l": B(rot=[(0, [0.5, 0, 0.4]), (0.40, [-4, 0, 4]), (0.50, [8, 0, -6]),
                              (0.62, [4, 0, -2]), (1.05, [0.5, 0, 0.4])]),
        "pauldron_r": B(rot=[(0, [0.5, 0, -0.4]), (0.40, [-4, 0, -4]), (0.50, [8, 0, 6]),
                              (0.62, [4, 0, 2]), (1.05, [0.5, 0, -0.4])]),
        "leg_l": B(rot=[(t, [tp[i][0], 0, -5]) for i, t in enumerate(tt2)]),
        "shin_l": B(rot=[(t, [tp[i][1], 0, 0]) for i, t in enumerate(tt2)]),
        "foot_l": B(rot=[(t, [tp[i][4], 0, 0]) for i, t in enumerate(tt2)]),
        "leg_r": B(rot=[(t, [tp[i][2], 0, 5]) for i, t in enumerate(tt2)]),
        "shin_r": B(rot=[(t, [tp[i][3], 0, 0]) for i, t in enumerate(tt2)]),
        "foot_r": B(rot=[(t, [tp[i][5], 0, 0]) for i, t in enumerate(tt2)]),
        "cloth_front": B(rot=[(0, [1, 0, 0]), (0.40, [8, 0, 2]), (0.50, [-14, 0, -2]),
                               (0.62, [8, 0, 0]), (0.85, [2, 0, 0]), (1.05, [1, 0, 0])]),
        "cloth_back": B(rot=[(0, [-4, 0, 0]), (0.40, [8, 0, 2]), (0.50, [-22, 0, -2]),
                              (0.62, [-8, 0, 0]), (0.85, [-2, 0, 0]), (1.05, [-4, 0, 0])]),
        "cape_tip": B(rot=[(0, [-3, 0, 0]), (0.45, [10, 0, 2]), (0.58, [-26, 0, -2]),
                            (0.75, [-8, 0, 0]), (0.95, [2, 0, 0]), (1.05, [-3, 0, 0])]),
    })

    # ---------- death (effondrement sur les genoux puis affaissement avant) ----------
    dt = [0.0, 0.15, 0.42, 0.72, 1.0]
    dpose = [
        (BHL, BKL, BHR, BKR, BFL, BFR),
        (10, -24, 10, -24, 14, 14),
        (20, -115, 20, -115, 55, 55),
        (22, -118, 22, -118, 58, 58),
        (24, -118, 24, -118, 58, 58),
    ]
    # body y manuel pour l'agenouillement (genoux au sol)
    death_body_y = [gy(BHL, BKL, BHR, BKR)[1], gy(10, -24, 10, -24)[1], -8.0, -8.4, -8.6]
    d_ch_rx = [-5, 14, -15, -48, -54]
    d_arm_l = [12, -20, 24, 34, 36]
    d_arm_r = [18, -15, 22, 30, 32]
    d_fore_l = [28, 15, 20, 10, 8]
    d_fore_r = [32, 25, 20, 12, 10]
    anims["death"] = A(1.0, False, {
        "body": B(rot=[(0, [0, 0, 0]), (0.42, [-6, 0, 0]), (0.72, [-12, 0, 0]), (1.0, [-14, 0, 0])],
                  pos=[(t, [0, death_body_y[i], 0]) for i, t in enumerate(dt)]),
        "chest": B(rot=[(t, [d_ch_rx[i], 0, 0]) for i, t in enumerate(dt)]),
        "head": B(rot=[(0, [9, 0, 0]), (0.15, [20, 0, 0]), (0.42, [-4, 0, 4]),
                        (0.72, [-20, 0, 8]), (1.0, [-22, 0, 10])]),
        "jaw": B(rot=[(0, [-2, 0, 0]), (0.15, [-25, 0, 0]), (0.42, [-12, 0, 0]),
                       (0.72, [-16, 0, 0]), (1.0, [-18, 0, 0])]),
        "eye_l": B(scale=[(0, [1, 1, 1]), (0.15, [1.14, 1.16, 1]), (0.42, [0.9, 0.55, 1]),
                           (0.72, [0.12, 0.06, 1]), (1.0, [0.08, 0.04, 1])]),
        "eye_r": B(scale=[(0, [1, 1, 1]), (0.15, [1.14, 1.16, 1]), (0.42, [0.9, 0.55, 1]),
                           (0.72, [0.12, 0.06, 1]), (1.0, [0.08, 0.04, 1])]),
        "ear_l": B(rot=[(0, [0, 0, -6]), (0.15, [0, 0, -16]), (0.42, [0, 0, 0]),
                         (0.72, [0, 0, 16]), (1.0, [0, 0, 18])]),
        "ear_r": B(rot=[(0, [0, 0, 6]), (0.15, [0, 0, 16]), (0.42, [0, 0, 0]),
                         (0.72, [0, 0, -16]), (1.0, [0, 0, -18])]),
        "crown": B(rot=[(0, [0, 0, 0]), (0.15, [-4, 0, 2]), (0.42, [6, 0, -4]),
                         (0.72, [10, 0, -8]), (1.0, [12, 0, -10])]),
        "arm_l": B(rot=[(t, [d_arm_l[i], 0, -10 if i == 0 else -32 if i == 1 else -18])
                        for i, t in enumerate(dt)]),
        "forearm_l": B(rot=[(t, [d_fore_l[i], 0, 0]) for i, t in enumerate(dt)]),
        "hand_l": B(rot=[(0, [0, 0, 0]), (0.15, [-18, 0, 0]), (0.72, [10, 0, 0]),
                          (1.0, [12, 0, 0])]),
        "arm_r": B(rot=[(t, [d_arm_r[i], 0, 10 if i == 0 else 30 if i == 1 else 16])
                        for i, t in enumerate(dt)]),
        "forearm_r": B(rot=[(t, [d_fore_r[i], 0, 0]) for i, t in enumerate(dt)]),
        "weapon": B(rot=[(0, [WR, 0, -10]), (0.15, [w_rx(45, d_ch_rx[1] + d_arm_r[1] + d_fore_r[1]), 0, -10]),
                          (0.42, [w_rx(70, d_ch_rx[2] + d_arm_r[2] + d_fore_r[2]), 0, 0]),
                          (0.72, [w_rx(85, d_ch_rx[3] + d_arm_r[3] + d_fore_r[3]), 0, 8]),
                          (1.0, [w_rx(88, d_ch_rx[4] + d_arm_r[4] + d_fore_r[4]), 0, 10])]),
        "pauldron_l": B(rot=[(0, [0.5, 0, 0.4]), (0.15, [-6, 0, 0]), (0.72, [10, 0, 6]),
                              (1.0, [10, 0, 8])]),
        "pauldron_r": B(rot=[(0, [0.5, 0, -0.4]), (0.15, [-6, 0, 0]), (0.72, [10, 0, -6]),
                              (1.0, [10, 0, -8])]),
        "leg_l": B(rot=[(t, [dpose[i][0], 0, -5]) for i, t in enumerate(dt)]),
        "shin_l": B(rot=[(t, [dpose[i][1], 0, 0]) for i, t in enumerate(dt)]),
        "foot_l": B(rot=[(t, [dpose[i][4], 0, 0]) for i, t in enumerate(dt)]),
        "leg_r": B(rot=[(t, [dpose[i][2], 0, 5]) for i, t in enumerate(dt)]),
        "shin_r": B(rot=[(t, [dpose[i][3], 0, 0]) for i, t in enumerate(dt)]),
        "foot_r": B(rot=[(t, [dpose[i][5], 0, 0]) for i, t in enumerate(dt)]),
        "cloth_front": B(rot=[(0, [1, 0, 0]), (0.15, [8, 0, 0]), (0.42, [14, 0, 0]),
                               (0.72, [10, 0, 0]), (1.0, [8, 0, 0])]),
        "cloth_back": B(rot=[(0, [-4, 0, 0]), (0.15, [-10, 0, 0]), (0.42, [-4, 0, 0]),
                              (0.72, [-14, 0, 0]), (1.0, [-16, 0, 0])]),
        "cape_tip": B(rot=[(0, [-3, 0, 0]), (0.25, [-18, 0, 6]), (0.52, [8, 0, 0]),
                            (0.78, [-6, 0, 0]), (1.0, [-8, 0, 0])]),
    })
    # ---------- thrône : assis, levée et appel des serviteurs ----------
    sit_hl, sit_kl, sit_hf = 80, -80, 0
    sit_body = gy(sit_hl, sit_kl, sit_hl, sit_kl)
    sit_chest = -4
    sit_arm_l, sit_rz_l, sit_fore_l = 25, -20, 55
    sit_arm_r, sit_rz_r, sit_fore_r = 25, 18, 50
    sit_weapon_x = w_rx(0, sit_chest + sit_arm_r + sit_fore_r)
    anims["throne_sit"] = A(3.6, True, {
        "body": B(pos=[(t, sit_body) for t in [0, 0.9, 1.8, 2.7, 3.6]]),
        "chest": B(rot=[(0, [-4, 0, 0]), (0.9, [-2.5, 0, 0.7]), (1.8, [-4.5, 0, 0]),
                        (2.7, [-2.5, 0, -0.7]), (3.6, [-4, 0, 0])],
                   scale=[(0, [1, 1, 1]), (0.9, [1.03, 1.025, 1.03]), (1.8, [1, 1, 1]),
                          (2.7, [1.03, 1.025, 1.03]), (3.6, [1, 1, 1])]),
        "head": B(rot=[(0, [8, 0, 0]), (0.9, [6, 10, -2]), (1.8, [9, 0, 0]),
                        (2.7, [6, -10, 2]), (3.6, [8, 0, 0])]),
        "jaw": B(rot=[(0, [-2, 0, 0]), (0.9, [-4, 0, 0]), (1.8, [-2, 0, 0]),
                       (2.7, [-4, 0, 0]), (3.6, [-2, 0, 0])]),
        "eye_l": B(scale=sorted(blink(0) + blink(1.7) + blink(3.25))),
        "eye_r": B(scale=sorted(blink(0) + blink(1.7) + blink(3.25))),
        "ear_l": B(rot=[(0, [0, 0, -6]), (1.05, [0, 0, -6]), (1.17, [0, -8, -14]),
                         (1.29, [0, 0, -6]), (2.6, [0, 0, -6]), (2.7, [0, 6, -2]),
                         (2.8, [0, 0, -6]), (3.6, [0, 0, -6])]),
        "ear_r": B(rot=[(0, [0, 0, 6]), (0.45, [0, 0, 6]), (0.57, [0, 8, 14]),
                         (0.69, [0, 0, 6]), (2.1, [0, 0, 6]), (2.2, [0, -6, 2]),
                         (2.3, [0, 0, 6]), (3.6, [0, 0, 6])]),
        "crown": B(rot=[(0, [0, 0, 0]), (0.9, [0.6, 0, 0.5]), (1.8, [-0.4, 0, 0]),
                         (2.7, [0.6, 0, -0.5]), (3.6, [0, 0, 0])]),
        "arm_l": B(rot=[(0, [sit_arm_l, 0, sit_rz_l]), (0.9, [sit_arm_l + 1.5, 0, sit_rz_l]),
                         (1.8, [sit_arm_l - 1, 0, sit_rz_l - 1]), (2.7, [sit_arm_l + 1.5, 0, sit_rz_l]),
                         (3.6, [sit_arm_l, 0, sit_rz_l])]),
        "forearm_l": B(rot=[(0, [sit_fore_l, 0, 0]), (0.9, [sit_fore_l + 2, 0, 0]),
                             (1.8, [sit_fore_l - 1, 0, 0]), (2.7, [sit_fore_l + 2, 0, 0]),
                             (3.6, [sit_fore_l, 0, 0])]),
        "hand_l": B(rot=[(0, [-8, 0, 0]), (1.8, [-4, 0, 0]), (3.6, [-8, 0, 0])]),
        "arm_r": B(rot=[(0, [sit_arm_r, 0, sit_rz_r]), (0.9, [sit_arm_r + 1.5, 0, sit_rz_r]),
                         (1.8, [sit_arm_r - 1, 0, sit_rz_r + 1]), (2.7, [sit_arm_r + 1.5, 0, sit_rz_r]),
                         (3.6, [sit_arm_r, 0, sit_rz_r])]),
        "forearm_r": B(rot=[(0, [sit_fore_r, 0, 0]), (0.9, [sit_fore_r + 2, 0, 0]),
                             (1.8, [sit_fore_r - 1, 0, 0]), (2.7, [sit_fore_r + 2, 0, 0]),
                             (3.6, [sit_fore_r, 0, 0])]),
        "hand_r": B(rot=[(0, [0, 0, 0]), (3.6, [0, 0, 0])]),
        "weapon": B(rot=[(0, [sit_weapon_x, 0, -sit_rz_r]),
                          (0.9, [w_rx(1, -2.5 + sit_arm_r + 1.5 + sit_fore_r + 2), 0, -sit_rz_r]),
                          (1.8, [w_rx(-1, -4.5 + sit_arm_r - 1 + sit_fore_r - 1), 0, -sit_rz_r - 1]),
                          (2.7, [w_rx(1, -2.5 + sit_arm_r + 1.5 + sit_fore_r + 2), 0, -sit_rz_r]),
                          (3.6, [sit_weapon_x, 0, -sit_rz_r])]),
        "pauldron_l": B(rot=[(0, [0.5, 0, 0.4]), (0.9, [-0.5, 0, 0.8]),
                              (1.8, [0.5, 0, -0.4]), (2.7, [-0.5, 0, -0.8]),
                              (3.6, [0.5, 0, 0.4])]),
        "pauldron_r": B(rot=[(0, [0.5, 0, -0.4]), (0.9, [-0.5, 0, -0.8]),
                              (1.8, [0.5, 0, 0.4]), (2.7, [-0.5, 0, 0.8]),
                              (3.6, [0.5, 0, -0.4])]),
        "leg_l": B(rot=[(0, [sit_hl, 0, -10]), (3.6, [sit_hl, 0, -10])]),
        "shin_l": B(rot=[(0, [sit_kl, 0, 0]), (3.6, [sit_kl, 0, 0])]),
        "foot_l": B(rot=[(0, [sit_hf, 0, 0]), (3.6, [sit_hf, 0, 0])]),
        "leg_r": B(rot=[(0, [sit_hl, 0, 10]), (3.6, [sit_hl, 0, 10])]),
        "shin_r": B(rot=[(0, [sit_kl, 0, 0]), (3.6, [sit_kl, 0, 0])]),
        "foot_r": B(rot=[(0, [sit_hf, 0, 0]), (3.6, [sit_hf, 0, 0])]),
        "cloth_front": B(rot=[(0, [2, 0, 0]), (0.9, [4, 0, 1]), (1.8, [1, 0, 0]),
                               (2.7, [4, 0, -1]), (3.6, [2, 0, 0])]),
        "cloth_back": B(rot=[(0, [-4, 0, 0]), (0.9, [-6, 0, -2]), (1.8, [-3, 0, 0]),
                              (2.7, [-6, 0, 2]), (3.6, [-4, 0, 0])]),
        "cape_tip": B(rot=[(0, [-3, 0, 0]), (1.1, [-5, 0, -2]), (2.0, [-2, 0, 0]),
                            (2.9, [-5, 0, 2]), (3.6, [-3, 0, 0])]),
    })

    # throne_rise : 60 ticks (0 -> assis, 48 -> impact/appel, 60 -> debout idle)
    r_times = [0.0, 0.35, 0.60, 0.95, 1.35, 1.90, 2.40, 2.65, 3.00]
    r_legs = [
        (80, -80, 80, -80, 0, 0),      # assis
        (80, -80, 80, -80, 0, 0),      # penché en avant
        (55, -65, 55, -65, 10, 10),    # se soulève
        (20, -35, 20, -35, 15, 15),    # presque debout
        (6, -16, 6, -16, 10, 10),      # debout
        (6, -14, 6, -14, 8, 8),        # appel : jambes ancrées
        (18, -34, 18, -34, 16, 16),    # impact de l'appel
        (16, -30, 16, -30, 14, 14),
        (6, -16, 6, -16, 10, 10),      # retour pose idle
    ]
    r_ch_rx = [-4, -20, -25, -15, -2, 10, -22, -16, -5]
    r_ch_ry = [0, 0, 0, 0, 0, 0, 8, 5, 0]
    r_head = [8, 2, 4, 6, 8, 18, 10, 8, 9]
    r_jaw = [-2, -4, -6, -8, -10, -26, -32, -18, -2]
    r_arm_l = [25, 35, 38, 42, 30, 20, -22, -14, 12]
    r_arm_l_rz = [-20, -22, -22, -18, -14, -62, -46, -36, -10]
    r_fore_l = [55, 45, 42, 35, 28, 22, 26, 30, 28]
    r_arm_r = [25, 35, 55, 95, 145, 170, 72, 78, 18]
    r_arm_r_rz = [18, 18, 16, 14, 12, 12, 8, 8, 10]
    r_fore_r = [50, 45, 40, 32, 26, 26, 12, 14, 32]
    r_hand_r = [0, 0, 0, 2, 4, 4, 5, 5, 0]
    r_world = [0, 0, 10, 20, 25, 15, -100, -88, 0]
    anims["throne_rise"] = A(3.0, False, {
        "body": B(pos=[(t, gy(r_legs[i][0], r_legs[i][1], r_legs[i][2], r_legs[i][3]))
                       for i, t in enumerate(r_times)]),
        "chest": B(rot=[(t, [r_ch_rx[i], r_ch_ry[i], 0]) for i, t in enumerate(r_times)],
                   scale=[(0, [1, 1, 1]), (0.35, [0.98, 0.96, 0.98]), (0.95, [1.02, 1.02, 1.02]),
                          (1.35, [1.04, 1.03, 1.04]), (1.90, [1.07, 1.08, 1.07]),
                          (2.40, [0.97, 0.95, 0.97]), (2.65, [0.99, 0.97, 0.99]), (3.0, [1, 1, 1])]),
        "head": B(rot=[(t, [r_head[i], 0, 0]) for i, t in enumerate(r_times)]),
        "jaw": B(rot=[(t, [r_jaw[i], 0, 0]) for i, t in enumerate(r_times)]),
        "eye_l": B(scale=[(0, [1, 1, 1]), (1.35, [1, 1, 1]), (1.55, [1, 0.1, 1]),
                           (1.7, [1, 1, 1]), (1.90, [1.14, 1.16, 1]), (2.4, [1.2, 1.14, 1]),
                           (2.75, [1, 1, 1]), (3.0, [1, 1, 1])]),
        "eye_r": B(scale=[(0, [1, 1, 1]), (1.35, [1, 1, 1]), (1.55, [1, 0.1, 1]),
                           (1.7, [1, 1, 1]), (1.90, [1.14, 1.16, 1]), (2.4, [1.2, 1.14, 1]),
                           (2.75, [1, 1, 1]), (3.0, [1, 1, 1])]),
        "ear_l": B(rot=[(0, [0, 0, -6]), (0.35, [0, 0, 2]), (1.35, [0, 0, -8]),
                         (1.90, [0, 0, -18]), (2.40, [0, 0, 8]), (2.65, [0, 0, -10]),
                         (3.0, [0, 0, -6])]),
        "ear_r": B(rot=[(0, [0, 0, 6]), (0.35, [0, 0, -2]), (1.35, [0, 0, 8]),
                         (1.90, [0, 0, 18]), (2.40, [0, 0, -8]), (2.65, [0, 0, 10]),
                         (3.0, [0, 0, 6])]),
        "crown": B(rot=[(0, [0, 0, 0]), (0.35, [-3, 0, 0]), (1.35, [0, 0, 0]),
                         (1.90, [-4, 0, 0]), (2.40, [5, 0, 0]), (2.65, [3, 0, 0]),
                         (3.0, [0, 0, 0])]),
        "arm_l": B(rot=[(t, [r_arm_l[i], 0, r_arm_l_rz[i]]) for i, t in enumerate(r_times)]),
        "forearm_l": B(rot=[(t, [r_fore_l[i], 0, 0]) for i, t in enumerate(r_times)]),
        "hand_l": B(rot=[(0, [-8, 0, 0]), (0.95, [-4, 0, 0]), (1.90, [-16, 0, 0]),
                          (2.40, [12, 0, 0]), (2.65, [6, 0, 0]), (3.0, [0, 0, 0])]),
        "arm_r": B(rot=[(t, [r_arm_r[i], 0, r_arm_r_rz[i]]) for i, t in enumerate(r_times)]),
        "forearm_r": B(rot=[(t, [r_fore_r[i], 0, 0]) for i, t in enumerate(r_times)]),
        "hand_r": B(rot=[(t, [r_hand_r[i], 0, 0]) for i, t in enumerate(r_times)]),
        "weapon": B(rot=[(t, [w_rx(r_world[i], r_ch_rx[i] + r_arm_r[i] + r_fore_r[i] + r_hand_r[i]),
                                   0, -r_arm_r_rz[i]]) for i, t in enumerate(r_times)]),
        "pauldron_l": B(rot=[(0, [0.5, 0, 0.4]), (0.35, [-4, 0, 4]), (1.90, [-8, 0, -4]),
                              (2.40, [10, 0, 6]), (2.65, [6, 0, 4]), (3.0, [0.5, 0, 0.4])]),
        "pauldron_r": B(rot=[(0, [0.5, 0, -0.4]), (0.35, [-4, 0, -4]), (1.90, [-8, 0, 4]),
                              (2.40, [10, 0, -6]), (2.65, [6, 0, -4]), (3.0, [0.5, 0, -0.4])]),
        "leg_l": B(rot=[(t, [r_legs[i][0], 0, -10 if i < 5 else -5]) for i, t in enumerate(r_times)]),
        "shin_l": B(rot=[(t, [r_legs[i][1], 0, 0]) for i, t in enumerate(r_times)]),
        "foot_l": B(rot=[(t, [r_legs[i][4], 0, 0]) for i, t in enumerate(r_times)]),
        "leg_r": B(rot=[(t, [r_legs[i][2], 0, 10 if i < 5 else 5]) for i, t in enumerate(r_times)]),
        "shin_r": B(rot=[(t, [r_legs[i][3], 0, 0]) for i, t in enumerate(r_times)]),
        "foot_r": B(rot=[(t, [r_legs[i][5], 0, 0]) for i, t in enumerate(r_times)]),
        "cloth_front": B(rot=[(0, [2, 0, 0]), (0.35, [8, 0, 0]), (1.35, [4, 0, 0]),
                               (1.90, [-4, 0, 0]), (2.40, [-14, 0, 0]), (2.65, [-8, 0, 0]),
                               (3.0, [1, 0, 0])]),
        "cloth_back": B(rot=[(0, [-4, 0, 0]), (0.35, [6, 0, 0]), (1.35, [2, 0, 0]),
                              (1.90, [8, 0, 0]), (2.40, [-24, 0, 0]), (2.65, [-12, 0, 0]),
                              (3.0, [-4, 0, 0])]),
        "cape_tip": B(rot=[(0, [-3, 0, 0]), (0.5, [8, 0, 0]), (1.5, [-4, 0, 0]),
                            (2.0, [12, 0, 0]), (2.55, [-28, 0, 0]), (2.8, [-8, 0, 0]),
                            (3.0, [-3, 0, 0])]),
    })

    # summon : 28 ticks (0.7 s = impact, appel de la 2e vague de serviteurs)
    su_times = [0.0, 0.22, 0.50, 0.70, 0.95, 1.40]
    su_legs = [
        (BHL, BKL, BHR, BKR, BFL, BFR),
        (12, -24, 12, -24, 12, 12),
        (6, -14, 6, -14, 8, 8),
        (18, -34, 18, -34, 16, 16),
        (16, -30, 16, -30, 14, 14),
        (BHL, BKL, BHR, BKR, BFL, BFR),
    ]
    su_ch = [-5, -8, 10, -24, -18, -5]
    su_head = [9, 6, 18, 12, 10, 9]
    su_jaw = [-2, -6, -22, -32, -20, -2]
    su_arm_r = [18, 95, 170, 75, 82, 18]
    su_arm_r_rz = [10, 16, 14, 8, 8, 10]
    su_fore_r = [32, 34, 28, 12, 14, 32]
    su_arm_l = [12, 34, 20, -22, -16, 12]
    su_arm_l_rz = [-10, -26, -60, -44, -36, -10]
    su_fore_l = [28, 36, 22, 26, 28, 28]
    su_world = [0, 15, 15, -100, -88, 0]
    anims["summon"] = A(1.4, False, {
        "body": B(pos=[(t, gy(su_legs[i][0], su_legs[i][1], su_legs[i][2], su_legs[i][3]))
                       for i, t in enumerate(su_times)]),
        "chest": B(rot=[(t, [su_ch[i], 0, 0]) for i, t in enumerate(su_times)],
                   scale=[(0, [1, 1, 1]), (0.22, [0.98, 0.96, 0.98]), (0.50, [1.05, 1.05, 1.05]),
                          (0.70, [0.97, 0.95, 0.97]), (0.95, [0.99, 0.97, 0.99]), (1.4, [1, 1, 1])]),
        "head": B(rot=[(t, [su_head[i], 0, 0]) for i, t in enumerate(su_times)]),
        "jaw": B(rot=[(t, [su_jaw[i], 0, 0]) for i, t in enumerate(su_times)]),
        "eye_l": B(scale=[(0, [1, 1, 1]), (0.50, [1.12, 1.14, 1]), (0.70, [1.18, 1.12, 1]),
                           (1.0, [1, 1, 1]), (1.4, [1, 1, 1])]),
        "eye_r": B(scale=[(0, [1, 1, 1]), (0.50, [1.12, 1.14, 1]), (0.70, [1.18, 1.12, 1]),
                           (1.0, [1, 1, 1]), (1.4, [1, 1, 1])]),
        "ear_l": B(rot=[(0, [0, 0, -6]), (0.22, [0, 0, 2]), (0.50, [0, 0, -18]),
                         (0.70, [0, 0, 8]), (0.95, [0, 0, -10]), (1.4, [0, 0, -6])]),
        "ear_r": B(rot=[(0, [0, 0, 6]), (0.22, [0, 0, -2]), (0.50, [0, 0, 18]),
                         (0.70, [0, 0, -8]), (0.95, [0, 0, 10]), (1.4, [0, 0, 6])]),
        "crown": B(rot=[(0, [0, 0, 0]), (0.22, [-2, 0, 0]), (0.50, [-4, 0, 0]),
                         (0.70, [5, 0, 0]), (0.95, [3, 0, 0]), (1.4, [0, 0, 0])]),
        "arm_r": B(rot=[(t, [su_arm_r[i], 0, su_arm_r_rz[i]]) for i, t in enumerate(su_times)]),
        "forearm_r": B(rot=[(t, [su_fore_r[i], 0, 0]) for i, t in enumerate(su_times)]),
        "hand_r": B(rot=[(0, [0, 0, 0]), (0.50, [4, 0, 0]), (0.70, [5, 0, 0]),
                          (0.95, [5, 0, 0]), (1.4, [0, 0, 0])]),
        "weapon": B(rot=[(t, [w_rx(su_world[i], su_ch[i] + su_arm_r[i] + su_fore_r[i]), 0,
                                   -su_arm_r_rz[i]]) for i, t in enumerate(su_times)]),
        "arm_l": B(rot=[(t, [su_arm_l[i], 0, su_arm_l_rz[i]]) for i, t in enumerate(su_times)]),
        "forearm_l": B(rot=[(t, [su_fore_l[i], 0, 0]) for i, t in enumerate(su_times)]),
        "hand_l": B(rot=[(0, [0, 0, 0]), (0.50, [-16, 0, 0]), (0.70, [12, 0, 0]),
                          (0.95, [6, 0, 0]), (1.4, [0, 0, 0])]),
        "pauldron_l": B(rot=[(0, [0.5, 0, 0.4]), (0.50, [-6, 0, -4]), (0.70, [10, 0, 6]),
                              (0.95, [6, 0, 4]), (1.4, [0.5, 0, 0.4])]),
        "pauldron_r": B(rot=[(0, [0.5, 0, -0.4]), (0.50, [-6, 0, 4]), (0.70, [10, 0, -6]),
                              (0.95, [6, 0, -4]), (1.4, [0.5, 0, -0.4])]),
        "leg_l": B(rot=[(t, [su_legs[i][0], 0, -5]) for i, t in enumerate(su_times)]),
        "shin_l": B(rot=[(t, [su_legs[i][1], 0, 0]) for i, t in enumerate(su_times)]),
        "foot_l": B(rot=[(t, [su_legs[i][4], 0, 0]) for i, t in enumerate(su_times)]),
        "leg_r": B(rot=[(t, [su_legs[i][2], 0, 5]) for i, t in enumerate(su_times)]),
        "shin_r": B(rot=[(t, [su_legs[i][3], 0, 0]) for i, t in enumerate(su_times)]),
        "foot_r": B(rot=[(t, [su_legs[i][5], 0, 0]) for i, t in enumerate(su_times)]),
        "cloth_front": B(rot=[(0, [1, 0, 0]), (0.50, [-4, 0, 0]), (0.70, [-14, 0, 0]),
                               (0.95, [-8, 0, 0]), (1.4, [1, 0, 0])]),
        "cloth_back": B(rot=[(0, [-4, 0, 0]), (0.50, [8, 0, 0]), (0.70, [-24, 0, 0]),
                              (0.95, [-12, 0, 0]), (1.4, [-4, 0, 0])]),
        "cape_tip": B(rot=[(0, [-3, 0, 0]), (0.55, [10, 0, 0]), (0.80, [-28, 0, 0]),
                            (1.05, [-10, 0, 0]), (1.4, [-3, 0, 0])]),
    })

    return anims


def big_goblin_animations():
    """Mêmes animations que le Roi, filtrées sur les os présents du Grand Gobelin."""
    from gobelins_models import big_spec
    bones = {b["name"] for b in big_spec()["bones"]}
    out = {}
    keep = ("idle", "walk", "roar", "smash", "slam", "stomp", "death")
    for name, a in king_animations().items():
        if name not in keep:
            continue
        out[name] = {
            "length": a["length"],
            "loop": a["loop"],
            "bones": {b: ch for b, ch in a["bones"].items() if b in bones},
        }
    return out


ANIMATIONS = {
    "goblin": goblin_animations,
    "goblin_thrower": thrower_animations,
    "goblin_king": king_animations,
    "goblin_big": big_goblin_animations,
}
