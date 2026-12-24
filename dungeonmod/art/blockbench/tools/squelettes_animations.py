"""Animations Blockbench/GeckoLib des six squelettes (repère éditeur).

Les os tenant une arme, un bouclier ou un arc sont compensés pour garder une
orientation monde lisible (tilt) : on calcule la rotation de l'os `weapon`,
`shield` ou `bow` en soustrayant la chaîne chest -> bras -> avant-bras ->
main. Les animations sont volontairement sobres et médiévales (pas de
cabrioles), calées sur les timings serveur (impact ~0,35-0,5 s).
"""
from __future__ import annotations


def A(length, loop, bones):
    return {"length": float(length), "loop": bool(loop), "bones": bones}


def B(rot=None, pos=None, scale=None):
    d = {}
    if rot is not None:
        d["rotation"] = [(float(t), [round(float(v), 2) for v in r]) for t, r in rot]
    if pos is not None:
        d["position"] = [(float(t), [round(float(v), 2) for v in s]) for t, s in pos]
    if scale is not None:
        d["scale"] = [(float(t), [round(float(v), 3) for v in s]) for t, s in scale]
    return d


def _rot(times, keys):
    """keys : liste de triplets (rx, ry, rz), une entrée par temps."""
    return [(t, list(k)) for t, k in zip(times, keys)]


def _comp(times, desired, chain):
    return [(t, [round(desired[i] - chain[i][0], 2), 0, 0]) for i, t in enumerate(times)]


def _chain(chest_rx, arm_rx, fore_rx, hand_rx=None):
    if hand_rx is None:
        hand_rx = [0] * len(chest_rx)
    return [(chest_rx[i] + arm_rx[i] + fore_rx[i] + hand_rx[i], 0, 0) for i in range(len(chest_rx))]


def _times(length, n=5):
    return [round(length * i / (n - 1), 3) for i in range(n)]


def _idle_generic(weapon_tilt=None, shield_arm=False, bow=False, cape=False,
                  cloth_rx=(2, 3, 2, 3, 2), arms_forward=False):
    times = [0.0, 0.6, 1.2, 1.8, 2.4]
    chest_rx = [-2, -0.6, -2, -0.6, -2]
    chest_ry = [0, 1.2, 0, -1.2, 0]
    bones = {
        "body": B(pos=[(t, [0, 0.16 if i % 2 else -0.16, 0]) for i, t in enumerate(times)]),
        "chest": B(rot=_rot(times, [(chest_rx[i], chest_ry[i], 0) for i in range(5)]),
                   scale=[(times[0], [1, 1, 1]), (times[2], [1.02, 1.015, 1.02]), (times[4], [1, 1, 1])]),
        "head": B(rot=_rot(times, [(2, [0, 5, 0, -5, 0][i], 0) for i in range(5)])),
        "cloth_front": B(rot=_rot(times, [(cloth_rx[i], 0, 1) for i in range(5)])),
        "cloth_back": B(rot=_rot(times, [(-cloth_rx[i], 0, -1) for i in range(5)])),
    }
    if arms_forward:
        al, fl = [76, 78, 76, 78, 76], [-52, -50, -52, -50, -52]
        ar, fr = [76, 78, 76, 78, 76], [-52, -50, -52, -50, -52]
        bones["arm_l"] = B(rot=_rot(times, [(al[i], 0, 4) for i in range(5)]))
        bones["forearm_l"] = B(rot=_rot(times, [(fl[i], 0, 0) for i in range(5)]))
        bones["arm_r"] = B(rot=_rot(times, [(ar[i], 0, -4) for i in range(5)]))
        bones["forearm_r"] = B(rot=_rot(times, [(fr[i], 0, 0) for i in range(5)]))
        bones["barrel"] = B(scale=[(0, [1, 1, 1]), (0.6, [1.015, 1.01, 1.015]), (1.2, [1, 1, 1]),
                                   (1.8, [1.015, 1.01, 1.015]), (2.4, [1, 1, 1])],
                            rot=_rot(times, [(0, 0, 0), (1, 0, 1), (0, 0, 0), (-1, 0, -1), (0, 0, 0)]))
    else:
        ar = [10, 11, 9, 11, 10]
        fr = [20, 22, 19, 22, 20]
        if shield_arm:
            al = [20, 21, 20, 21, 20]
            fl = [55, 56, 55, 56, 55]
        elif bow:
            al = [8, 9, 7, 9, 8]
            fl = [20, 22, 19, 22, 20]
        else:
            al = [8, 9, 7, 9, 8]
            fl = [18, 20, 17, 20, 18]
        bones["arm_l"] = B(rot=_rot(times, [(al[i], 0, -5) for i in range(5)]))
        bones["forearm_l"] = B(rot=_rot(times, [(fl[i], 0, 0) for i in range(5)]))
        bones["arm_r"] = B(rot=_rot(times, [(ar[i], 0, 5) for i in range(5)]))
        bones["forearm_r"] = B(rot=_rot(times, [(fr[i], 0, 0) for i in range(5)]))
        if weapon_tilt is not None:
            bones["weapon"] = B(rot=_comp(times, weapon_tilt, _chain(chest_rx, ar, fr)))
        if shield_arm:
            bones["shield"] = B(rot=_comp(times, [0, 1, 0, 1, 0], _chain(chest_rx, al, fl)))
        if bow:
            bones["bow"] = B(rot=_comp(times, [4, 3, 5, 3, 4], _chain(chest_rx, al, fl)))
    bones["leg_l"] = B(rot=_rot(times, [(0, 0, -2) for _ in times]))
    bones["leg_r"] = B(rot=_rot(times, [(0, 0, 2) for _ in times]))
    if cape:
        bones["cape"] = B(rot=_rot(times, [(-3, 0, 1), (-5, 0, 2), (-3, 0, 0), (-5, 0, -2), (-3, 0, -1)]))
    return A(2.4, True, bones)


def _walk_generic(length=0.8, step_rx=24, weapon_tilt=None, shield_arm=False, bow=False, cape=False,
                  arms_forward=False, tall=False):
    times = _times(length, 5)
    leg_l = [step_rx, step_rx * 0.16, -step_rx * 0.75, step_rx * 0.42, step_rx]
    leg_r = [-step_rx * 0.75, step_rx * 0.42, step_rx, step_rx * 0.16, -step_rx * 0.75]
    shin_l = [-10, -6, -20, -45, -10]
    shin_r = [-20, -45, -10, -6, -20]
    foot_l = [-8, 4, 16, 18, -8]
    foot_r = [16, 18, -8, 4, 16]
    chest_rx = [-4, -1, -4, -1, -4]
    chest_ry = [6, 0, -6, 0, 6]
    chest_rz = [1, 0, -1, 0, 1]
    bones = {
        "body": B(pos=[(t, [0, [0, 0.28, 0, 0.28, 0][i], 0]) for i, t in enumerate(times)]),
        "chest": B(rot=_rot(times, [(chest_rx[i], chest_ry[i], chest_rz[i]) for i in range(5)])),
        "head": B(rot=_rot(times, [(2, [-4, 0, 4, 0, -4][i], 0) for i in range(5)])),
        "cloth_front": B(rot=_rot(times, [([14, 4, -8, 4, 14][i], 0, 1) for i in range(5)])),
        "cloth_back": B(rot=_rot(times, [([-12, -4, 8, -4, -12][i], 0, -1) for i in range(5)])),
        "leg_l": B(rot=_rot(times, [(leg_l[i], 0, -2) for i in range(5)])),
        "shin_l": B(rot=_rot(times, [(shin_l[i], 0, 0) for i in range(5)])),
        "foot_l": B(rot=_rot(times, [(foot_l[i], 0, 0) for i in range(5)])),
        "leg_r": B(rot=_rot(times, [(leg_r[i], 0, 2) for i in range(5)])),
        "shin_r": B(rot=_rot(times, [(shin_r[i], 0, 0) for i in range(5)])),
        "foot_r": B(rot=_rot(times, [(foot_r[i], 0, 0) for i in range(5)])),
    }
    if arms_forward:
        al = [74, 78, 74, 78, 74]
        fl = [-50, -54, -50, -54, -50]
        ar = [74, 78, 74, 78, 74]
        fr = [-50, -54, -50, -54, -50]
        bones["arm_l"] = B(rot=_rot(times, [(al[i], 0, 4) for i in range(5)]))
        bones["forearm_l"] = B(rot=_rot(times, [(fl[i], 0, 0) for i in range(5)]))
        bones["arm_r"] = B(rot=_rot(times, [(ar[i], 0, -4) for i in range(5)]))
        bones["forearm_r"] = B(rot=_rot(times, [(fr[i], 0, 0) for i in range(5)]))
        bones["barrel"] = B(rot=_rot(times, [(0, 3, 2), (0, 0, -2), (0, -3, 2), (0, 0, -2), (0, 3, 2)]),
                            scale=[(times[1], [1, 1, 1]), (times[2], [1.02, 1.03, 1.02]),
                                   (times[3], [1, 1, 1]), (times[4], [1.02, 1.03, 1.02])])
    elif shield_arm:
        al = [20, 23, 20, 23, 20]
        fl = [55, 53, 55, 53, 55]
        bones["arm_l"] = B(rot=_rot(times, [(al[i], 0, -5) for i in range(5)]))
        bones["forearm_l"] = B(rot=_rot(times, [(fl[i], 0, 0) for i in range(5)]))
        bones["shield"] = B(rot=_comp(times, [0, 2, 0, 2, 0], _chain(chest_rx, al, fl)))
        ar = [16, 10, 4, 10, 16]
        fr = [32, 28, 24, 28, 32]
        bones["arm_r"] = B(rot=_rot(times, [(ar[i], 0, 5) for i in range(5)]))
        bones["forearm_r"] = B(rot=_rot(times, [(fr[i], 0, 0) for i in range(5)]))
        if weapon_tilt is not None:
            bones["weapon"] = B(rot=_comp(times, weapon_tilt, _chain(chest_rx, ar, fr)))
    else:
        al = [-18, -4, 18, 4, -18]
        ar = [18, 4, -18, -4, 18]
        fl = [22, 18, 26, 20, 22]
        fr = [26, 20, 30, 24, 26]
        if bow:
            al = [20, 27, 20, 27, 20]
            fl = [42, 46, 42, 46, 42]
        elif tall:
            al = [-12, 0, 12, 2, -12]
            ar = [12, 2, -8, 2, 12]
            fr = [20, 16, 24, 18, 20]
        bones["arm_l"] = B(rot=_rot(times, [(al[i], 0, -5) for i in range(5)]))
        bones["forearm_l"] = B(rot=_rot(times, [(fl[i], 0, 0) for i in range(5)]))
        bones["arm_r"] = B(rot=_rot(times, [(ar[i], 0, 5) for i in range(5)]))
        bones["forearm_r"] = B(rot=_rot(times, [(fr[i], 0, 0) for i in range(5)]))
        if weapon_tilt is not None:
            bones["weapon"] = B(rot=_comp(times, weapon_tilt, _chain(chest_rx, ar, fr)))
        if bow:
            bones["bow"] = B(rot=_comp(times, [0, 3, 0, 3, 0], _chain(chest_rx, al, fl)))
    if cape:
        bones["cape"] = B(rot=_rot(times, [(-8, 0, -2), (-14, 0, 2), (-8, 0, 2), (-14, 0, -2), (-8, 0, -2)]))
    if bow:
        bones["quiver"] = B(rot=_rot(times, [(2, 0, 1), (-2, 0, -1), (2, 0, 1), (-2, 0, -1), (2, 0, 1)]))
    return A(length, True, bones)


def _attack_generic(length=0.65, heavy=False, shield_arm=False):
    times = _times(length, 5)
    chest_rx = [-2, 9, -15, -10, -2]
    chest_ry = [0, -24, 22, 16, 0]
    ar = [10, -40, 96, 72, 10]
    fr = [20, 74, 12, 24, 20]
    al = [8, 22, -16, -12, 8]
    fl = [18, 40, 24, 28, 18]
    desired = [-18, 46, -112, -92, -18]
    bones = {
        "body": B(pos=[(t, [0, [0, 0.35, -0.35, -0.15, 0][i], [0, 0.2, -0.4, -0.2, 0][i]])
                       for i, t in enumerate(times)]),
        "chest": B(rot=_rot(times, [(chest_rx[i], chest_ry[i], 0) for i in range(5)])),
        "head": B(rot=_rot(times, [(2, [0, 14, -12, -8, 0][i], 0) for i in range(5)])),
        "arm_r": B(rot=_rot(times, [(ar[i], 0, 5) for i in range(5)])),
        "forearm_r": B(rot=_rot(times, [(fr[i], 0, 0) for i in range(5)])),
        "weapon": B(rot=_comp(times, desired, _chain(chest_rx, ar, fr))),
        "arm_l": B(rot=_rot(times, [(al[i], 0, -5) for i in range(5)])),
        "forearm_l": B(rot=_rot(times, [(fl[i], 0, 0) for i in range(5)])),
        "leg_l": B(rot=_rot(times, [(0, 0, -4), (-8, 0, -4), (6, 0, -4), (4, 0, -4), (0, 0, -4)])),
        "leg_r": B(rot=_rot(times, [(0, 0, 4), (-8, 0, 4), (6, 0, 4), (4, 0, 4), (0, 0, 4)])),
        "cloth_front": B(rot=_rot(times, [(0, 0, 1), (8, 0, 1), (-12, 0, 1), (-6, 0, 1), (0, 0, 1)])),
        "cloth_back": B(rot=_rot(times, [(0, 0, -1), (-8, 0, -1), (12, 0, -1), (6, 0, -1), (0, 0, -1)])),
    }
    if shield_arm:
        al = [20, 27, 16, 20, 20]
        fl = [55, 61, 50, 54, 55]
        bones["arm_l"] = B(rot=_rot(times, [(al[i], 0, -5) for i in range(5)]))
        bones["forearm_l"] = B(rot=_rot(times, [(fl[i], 0, 0) for i in range(5)]))
        bones["shield"] = B(rot=_comp(times, [0, -6, 8, 2, 0], _chain(chest_rx, al, fl)))
    return A(length, False, bones)


def _death_generic(length=0.9, weapon=False, shield=False, bow=False, cape=False, cloth=True):
    times = _times(length, 4)
    chest_rx = [-2, 16, 48, 62]
    bones = {
        "body": B(pos=[(0, [0, 0.2, 0]), (times[1], [0, -0.2, 0]), (times[2], [0, -0.8, 0]), (times[3], [0, -1.4, 0])]),
        "chest": B(rot=_rot(times, [(chest_rx[i], [0, 8, 12, 16][i], [0, 4, 8, 12][i]) for i in range(4)])),
        "head": B(rot=_rot(times, [(2, 0, 0), (-8, 4, 4), (26, 8, 10), (40, 12, 16)])),
        "arm_l": B(rot=_rot(times, [(8, 0, -5), (24, 0, -14), (44, 0, -22), (58, 0, -28)])),
        "forearm_l": B(rot=_rot(times, [(18, 0, 0), (30, 0, 0), (20, 0, 0), (12, 0, 0)])),
        "arm_r": B(rot=_rot(times, [(10, 0, 5), (26, 0, 14), (46, 0, 22), (60, 0, 28)])),
        "forearm_r": B(rot=_rot(times, [(20, 0, 0), (32, 0, 0), (22, 0, 0), (14, 0, 0)])),
        "leg_l": B(rot=_rot(times, [(0, 0, -2), (10, 0, -6), (22, 0, -10), (30, 0, -12)])),
        "shin_l": B(rot=_rot(times, [(0, 0, 0), (-14, 0, 0), (-32, 0, 0), (-44, 0, 0)])),
        "leg_r": B(rot=_rot(times, [(0, 0, 2), (6, 0, 6), (18, 0, 10), (26, 0, 12)])),
        "shin_r": B(rot=_rot(times, [(0, 0, 0), (-10, 0, 0), (-26, 0, 0), (-38, 0, 0)])),
    }
    if cloth:
        bones["cloth_front"] = B(rot=_rot(times, [(0, 0, 1), (10, 0, 1), (30, 0, 1), (42, 0, 1)]))
        bones["cloth_back"] = B(rot=_rot(times, [(0, 0, -1), (-8, 0, -1), (-20, 0, -1), (-30, 0, -1)]))
    if weapon:
        ar = [10, 26, 46, 60]
        fr = [20, 32, 22, 14]
        bones["weapon"] = B(rot=_comp(times, [-18, 10, 45, 60], _chain(chest_rx, ar, fr)))
    if shield:
        al = [20, 30, 40, 52]
        fl = [55, 40, 24, 14]
        bones["shield"] = B(rot=_comp(times, [0, 20, 45, 60], _chain(chest_rx, al, fl)))
    if bow:
        al = [8, 20, 34, 44]
        fl = [20, 26, 18, 12]
        bones["bow"] = B(rot=_comp(times, [4, 20, 40, 52], _chain(chest_rx, al, fl)))
    if cape:
        bones["cape"] = B(rot=_rot(times, [(-3, 0, 0), (-12, 0, 4), (-24, 0, 8), (-32, 0, 12)]))
    return A(length, False, bones)


# ---------------------------------------------------------------------------
# Variantes
# ---------------------------------------------------------------------------
def squelette_animations():
    anims = {
        "idle": _idle_generic(weapon_tilt=[-18, -17, -19, -17, -18]),
        "walk": _walk_generic(0.8, 24, weapon_tilt=[-18, -14, -18, -22, -18]),
        "attack": _attack_generic(0.65, shield_arm=False),
        "death": _death_generic(0.9, weapon=True),
    }
    return anims


def lieutenant_animations():
    anims = {
        "idle": _idle_generic(weapon_tilt=[-18, -17, -19, -17, -18], shield_arm=True),
        "walk": _walk_generic(0.8, 20, weapon_tilt=[-18, -14, -18, -22, -18], shield_arm=True),
        "attack": _attack_generic(0.65, shield_arm=True),
        "death": _death_generic(0.9, weapon=True, shield=True),
        "parry": A(0.38, False, {
            "chest": B(rot=[(0, [-2, 0, 0]), (0.12, [5, -8, 2]), (0.24, [-3, 4, -1]), (0.38, [-2, 0, 0])]),
            "head": B(rot=[(0, [2, 0, 0]), (0.12, [-6, -5, 0]), (0.38, [2, 0, 0])]),
            "arm_l": B(rot=[(0, [20, 0, -5]), (0.12, [8, 0, -10]), (0.24, [28, 0, -4]), (0.38, [20, 0, -5])]),
            "forearm_l": B(rot=[(0, [55, 0, 0]), (0.12, [42, 0, 0]), (0.24, [62, 0, 0]), (0.38, [55, 0, 0])]),
            "shield": B(rot=_comp([0.0, 0.12, 0.24, 0.38], [0, -8, 6, 0],
                _chain([-2, 5, -3, -2], [20, 8, 28, 20], [55, 42, 62, 55]))),
            "arm_r": B(rot=[(0, [10, 0, 5]), (0.12, [2, 0, 10]), (0.38, [10, 0, 5])]),
            "forearm_r": B(rot=[(0, [20, 0, 0]), (0.12, [30, 0, 0]), (0.38, [20, 0, 0])]),
            "leg_l": B(rot=[(0, [0, 0, -4]), (0.12, [-6, 0, -8]), (0.38, [0, 0, -4])]),
            "leg_r": B(rot=[(0, [0, 0, 4]), (0.12, [-6, 0, 8]), (0.38, [0, 0, 4])]),
        }),
        "disarm": A(0.65, False, {
            "body": B(pos=[(0, [0, 0, 0]), (0.16, [0, 0.1, 0.35]), (0.36, [0, -0.1, 0.15]), (0.65, [0, -0.15, 0])]),
            "chest": B(rot=[(0, [-2, 0, 0]), (0.16, [14, 16, -6]), (0.36, [6, 8, -3]), (0.65, [2, 0, 0])]),
            "head": B(rot=[(0, [2, 0, 0]), (0.16, [-14, 12, 6]), (0.4, [6, 8, 4]), (0.65, [8, 0, 0])]),
            "arm_l": B(rot=[(0, [20, 0, -5]), (0.16, [-20, 0, -26]), (0.36, [35, 0, -14]), (0.65, [70, 0, -6])]),
            "forearm_l": B(rot=[(0, [55, 0, 0]), (0.16, [15, 0, 0]), (0.36, [26, 0, 0]), (0.65, [10, 0, 0])]),
            "shield": B(rot=_comp([0.0, 0.16, 0.36, 0.65], [0, 50, 70, 95],
                _chain([-2, 14, 6, 2], [20, -20, 35, 70], [55, 15, 26, 10]))),
            "arm_r": B(rot=[(0, [10, 0, 5]), (0.16, [-22, 0, 12]), (0.65, [76, 0, 5])]),
            "forearm_r": B(rot=[(0, [20, 0, 0]), (0.16, [12, 0, 0]), (0.65, [12, 0, 0])]),
        }),
        "disarmed": A(1.2, True, {
            "body": B(pos=[(0, [0, -0.1, 0]), (0.6, [0, -0.3, 0]), (1.2, [0, -0.1, 0])]),
            "chest": B(rot=[(0, [4, 0, 1]), (0.6, [7, 0, 1.5]), (1.2, [4, 0, 1])]),
            "head": B(rot=[(0, [8, 0, 0]), (0.6, [12, 4, 0]), (1.2, [8, 0, 0])]),
            "arm_l": B(rot=[(0, [70, 0, -6]), (0.6, [74, 0, -8]), (1.2, [70, 0, -6])]),
            "forearm_l": B(rot=[(0, [10, 0, 0]), (1.2, [10, 0, 0])]),
            "shield": B(rot=_comp([0.0, 0.6, 1.2], [95, 100, 95],
                _chain([4, 7, 4], [70, 74, 70], [10, 10, 10]))),
            "arm_r": B(rot=[(0, [76, 0, 5]), (1.2, [76, 0, 5])]),
            "forearm_r": B(rot=[(0, [12, 0, 0]), (1.2, [12, 0, 0])]),
            "cloth_front": B(rot=[(0, [2, 0, 1]), (0.6, [5, 0, 1]), (1.2, [2, 0, 1])]),
            "cloth_back": B(rot=[(0, [-2, 0, -1]), (1.2, [-2, 0, -1])]),
        }),
    }
    return anims


def lancier_animations():
    anims = {
        "idle": _idle_generic(weapon_tilt=[-8, -7, -9, -7, -8]),
        "walk": _walk_generic(0.85, 22, weapon_tilt=[-8, -4, -8, -12, -8], tall=True),
        "death": _death_generic(0.95, weapon=True),
        "thrust": A(0.65, False, {
            "body": B(pos=[(0, [0, 0, 0]), (0.22, [0, 0, 0.6]), (0.38, [0, 0, -1.2]),
                            (0.52, [0, 0, -0.5]), (0.65, [0, 0, 0])]),
            "chest": B(rot=[(0, [-2, 0, 0]), (0.22, [6, -18, 0]), (0.38, [-16, 16, 0]),
                            (0.52, [-10, 10, 0]), (0.65, [-2, 0, 0])]),
            "head": B(rot=[(0, [2, 0, 0]), (0.22, [0, 10, 0]), (0.38, [8, -8, 0]), (0.65, [2, 0, 0])]),
            "arm_r": B(rot=[(0, [6, 0, 5]), (0.22, [-32, 0, 12]), (0.38, [88, 0, 3]),
                            (0.52, [70, 0, 5]), (0.65, [6, 0, 5])]),
            "forearm_r": B(rot=[(0, [15, 0, 0]), (0.22, [70, 0, 0]), (0.38, [8, 0, 0]),
                                (0.52, [20, 0, 0]), (0.65, [15, 0, 0])]),
            "weapon": B(rot=_comp([0.0, 0.22, 0.38, 0.52, 0.65], [-8, 2, -88, -84, -8],
                _chain([-2, 6, -16, -10, -2], [6, -32, 88, 70, 6], [15, 70, 8, 20, 15]))),
            "arm_l": B(rot=[(0, [8, 0, -5]), (0.22, [-30, 0, -12]), (0.38, [62, 0, -8]),
                            (0.52, [48, 0, -5]), (0.65, [8, 0, -5])]),
            "forearm_l": B(rot=[(0, [18, 0, 0]), (0.22, [60, 0, 0]), (0.38, [10, 0, 0]),
                                (0.52, [20, 0, 0]), (0.65, [18, 0, 0])]),
            "leg_l": B(rot=[(0, [0, 0, -4]), (0.22, [12, 0, -4]), (0.38, [-18, 0, -4]),
                            (0.52, [-10, 0, -4]), (0.65, [0, 0, -4])]),
            "leg_r": B(rot=[(0, [0, 0, 4]), (0.22, [12, 0, 4]), (0.38, [-16, 0, 4]),
                            (0.52, [-8, 0, 4]), (0.65, [0, 0, 4])]),
            "cloth_front": B(rot=[(0, [2, 0, 1]), (0.38, [-18, 0, 1]), (0.65, [2, 0, 1])]),
            "cloth_back": B(rot=[(0, [-2, 0, -1]), (0.38, [20, 0, -1]), (0.65, [-2, 0, -1])]),
        }),
    }
    return anims


def archer_animations():
    anims = {
        "idle": _idle_generic(bow=True, cloth_rx=(1, 2, 1, 2, 1)),
        "walk": _walk_generic(0.8, 22, bow=True),
        "death": _death_generic(0.9, bow=True),
        "shoot": A(0.8, False, {
            "chest": B(rot=[(0, [-2, 0, 0]), (0.18, [-4, 14, 0]), (0.36, [-5, 4, 0]),
                            (0.46, [-2, -4, 0]), (0.8, [-2, 0, 0])]),
            "head": B(rot=[(0, [2, 0, 0]), (0.18, [0, -12, 0]), (0.46, [2, 6, 0]), (0.8, [2, 0, 0])]),
            "arm_l": B(rot=[(0, [8, 0, -5]), (0.18, [78, 0, -4]), (0.36, [80, 0, -3]),
                            (0.46, [78, 0, -4]), (0.8, [8, 0, -5])]),
            "forearm_l": B(rot=[(0, [20, 0, 0]), (0.18, [6, 0, 0]), (0.36, [4, 0, 0]),
                                (0.46, [8, 0, 0]), (0.8, [20, 0, 0])]),
            "bow": B(rot=_comp([0.0, 0.18, 0.36, 0.46, 0.8], [4, 0, 0, -2, 4],
                _chain([-2, -4, -5, -2, -2], [8, 78, 80, 78, 8], [20, 6, 4, 8, 20]))),
            "arm_r": B(rot=[(0, [10, 0, 5]), (0.18, [76, 0, 18]), (0.36, [92, 0, 22]),
                            (0.46, [62, 0, 26]), (0.8, [10, 0, 5])]),
            "forearm_r": B(rot=[(0, [20, 0, 0]), (0.18, [88, 0, 0]), (0.36, [96, 0, 0]),
                                (0.46, [48, 0, 0]), (0.8, [20, 0, 0])]),
            "leg_l": B(rot=[(0, [0, 0, -4]), (0.46, [-5, 0, -6]), (0.8, [0, 0, -4])]),
            "leg_r": B(rot=[(0, [0, 0, 4]), (0.46, [5, 0, 6]), (0.8, [0, 0, 4])]),
            "quiver": B(rot=[(0, [2, 0, 1]), (0.18, [-4, 0, 2]), (0.46, [4, 0, -2]), (0.8, [2, 0, 1])]),
        }),
    }
    return anims


def mini_animations():
    anims = {
        "idle": _idle_generic(arms_forward=True, cloth_rx=(3, 5, 3, 5, 3)),
        "walk": _walk_generic(0.6, 26, arms_forward=True),
        "death": _death_generic(0.8),
        "fuse": A(0.5, False, {
            "body": B(pos=[(0, [0, 0, 0]), (0.125, [0.35, 0.15, 0]), (0.25, [-0.35, 0.1, 0]),
                           (0.375, [0.3, 0.15, 0]), (0.5, [-0.2, 0.1, 0])]),
            "chest": B(rot=[(0, [-3, 0, 0]), (0.125, [-8, 8, 5]), (0.25, [-8, -8, -5]),
                            (0.375, [-8, 8, 5]), (0.5, [-6, -4, -2])]),
            "head": B(rot=[(0, [3, 0, 0]), (0.125, [8, 0, 10]), (0.25, [8, 0, -10]),
                           (0.375, [8, 0, 10]), (0.5, [6, 0, -6])]),
            "arm_l": B(rot=[(0, [76, 0, 4]), (0.25, [84, 0, 8]), (0.5, [78, 0, 4])]),
            "forearm_l": B(rot=[(0, [-52, 0, 0]), (0.25, [-42, 0, 0]), (0.5, [-52, 0, 0])]),
            "arm_r": B(rot=[(0, [76, 0, -4]), (0.25, [84, 0, -8]), (0.5, [78, 0, -4])]),
            "forearm_r": B(rot=[(0, [-52, 0, 0]), (0.25, [-42, 0, 0]), (0.5, [-52, 0, 0])]),
            "barrel": B(scale=[(0, [1, 1, 1]), (0.2, [1.08, 1.05, 1.08]), (0.35, [1.16, 1.1, 1.16]),
                                (0.5, [1.28, 1.18, 1.28])],
                         rot=[(0, [0, 0, 0]), (0.125, [0, 10, 4]), (0.25, [0, -10, -4]),
                              (0.375, [0, 8, 4]), (0.5, [0, -4, -2])]),
        }),
    }
    return anims


def general_animations():
    anims = {
        "idle": _idle_generic(weapon_tilt=[-28, -26, -29, -26, -28], cape=True, cloth_rx=(2, 4, 2, 4, 2)),
        "walk": _walk_generic(0.95, 18, weapon_tilt=[-30, -26, -30, -34, -30], cape=True, tall=True),
        "death": _death_generic(1.1, weapon=True, cape=True),
        "smash": _attack_generic(0.85, heavy=True),
        "slam": A(1.0, False, {
            "body": B(pos=[(0, [0, 0, 0]), (0.28, [0, 1.2, 0]), (0.52, [0, -0.6, 0]),
                            (0.68, [0, -0.3, 0]), (1.0, [0, 0, 0])]),
            "chest": B(rot=[(0, [-2, 0, 0]), (0.28, [14, 0, 0]), (0.52, [-34, 0, 0]),
                            (0.68, [-22, 0, 0]), (1.0, [-2, 0, 0])]),
            "head": B(rot=[(0, [2, 0, 0]), (0.28, [10, 0, 0]), (0.52, [-14, 0, 0]), (1.0, [2, 0, 0])]),
            "arm_l": B(rot=[(0, [10, 0, -5]), (0.28, [152, 0, -10]), (0.52, [96, 0, -12]),
                            (0.68, [80, 0, -8]), (1.0, [10, 0, -5])]),
            "forearm_l": B(rot=[(0, [24, 0, 0]), (0.28, [-10, 0, 0]), (0.52, [10, 0, 0]),
                                (0.68, [22, 0, 0]), (1.0, [24, 0, 0])]),
            "arm_r": B(rot=[(0, [14, 0, 5]), (0.28, [152, 0, 10]), (0.52, [96, 0, 12]),
                            (0.68, [80, 0, 8]), (1.0, [14, 0, 0])]),
            "forearm_r": B(rot=[(0, [30, 0, 0]), (0.28, [-10, 0, 0]), (0.52, [10, 0, 0]),
                                (0.68, [24, 0, 0]), (1.0, [30, 0, 0])]),
            "weapon": B(rot=_comp([0.0, 0.28, 0.52, 0.68, 1.0], [-28, 10, -112, -92, -28],
                _chain([-2, 14, -34, -22, -2], [14, 152, 96, 80, 14], [30, -10, 10, 24, 30]))),
            "leg_l": B(rot=[(0, [0, 0, -4]), (0.28, [-14, 0, -8]), (0.52, [18, 0, -8]),
                            (0.68, [10, 0, -6]), (1.0, [0, 0, -4])]),
            "leg_r": B(rot=[(0, [0, 0, 4]), (0.28, [-14, 0, 8]), (0.52, [18, 0, 8]),
                            (0.68, [10, 0, 6]), (1.0, [0, 0, 4])]),
            "shin_l": B(rot=[(0, [0, 0, 0]), (0.28, [12, 0, 0]), (0.52, [-22, 0, 0]), (1.0, [0, 0, 0])]),
            "shin_r": B(rot=[(0, [0, 0, 0]), (0.28, [12, 0, 0]), (0.52, [-22, 0, 0]), (1.0, [0, 0, 0])]),
            "cape": B(rot=[(0, [-3, 0, 0]), (0.28, [26, 0, 0]), (0.52, [-20, 0, 0]),
                           (0.68, [-12, 0, 0]), (1.0, [-3, 0, 0])]),
            "cloth_front": B(rot=[(0, [2, 0, 1]), (0.28, [-12, 0, 1]), (0.52, [20, 0, 1]), (1.0, [2, 0, 1])]),
            "cloth_back": B(rot=[(0, [-2, 0, -1]), (0.28, [12, 0, -1]), (0.52, [-18, 0, -1]), (1.0, [-2, 0, -1])]),
        }),
    }
    anims["smash"]["bones"]["cape"] = B(rot=[(0, [-3, 0, 0]), (0.3, [16, 0, 2]), (0.55, [-18, 0, -2]), (0.85, [-3, 0, 0])])
    anims["smash"]["bones"]["cloth_front"] = B(rot=[(0, [2, 0, 1]), (0.3, [-10, 0, 1]), (0.55, [16, 0, 1]), (0.85, [2, 0, 1])])
    anims["smash"]["bones"]["cloth_back"] = B(rot=[(0, [-2, 0, -1]), (0.3, [12, 0, -1]), (0.55, [-16, 0, -1]), (0.85, [-2, 0, -1])])
    return anims


def _filtered(anims, variant):
    from squelettes_models import SPECS
    bones = {b["name"] for b in SPECS[variant]()["bones"]}
    out = {}
    for name, anim in anims.items():
        out[name] = A(anim["length"], anim["loop"],
                      {b: ch for b, ch in anim["bones"].items() if b in bones})
    return out


ANIMATIONS = {
    "squelette": lambda: _filtered(squelette_animations(), "squelette"),
    "squelette_mini": lambda: _filtered(mini_animations(), "squelette_mini"),
    "squelette_lieutenant": lambda: _filtered(lieutenant_animations(), "squelette_lieutenant"),
    "squelette_lancier": lambda: _filtered(lancier_animations(), "squelette_lancier"),
    "squelette_archer": lambda: _filtered(archer_animations(), "squelette_archer"),
    "squelette_general": lambda: _filtered(general_animations(), "squelette_general"),
}
