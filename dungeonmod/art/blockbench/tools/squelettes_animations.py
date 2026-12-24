"""Animations Blockbench/GeckoLib des six squelettes (repère éditeur)."""
from __future__ import annotations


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


def _idle(arms_forward=False, shield=False):
    if arms_forward:
        arm_l = [(0, [68, 0, -6]), (1.2, [72, 0, -6]), (2.4, [68, 0, -6])]
        arm_r = [(0, [68, 0, 6]), (1.2, [72, 0, 6]), (2.4, [68, 0, 6])]
        fore_l = [(0, [24, 0, 0]), (2.4, [24, 0, 0])]
        fore_r = [(0, [24, 0, 0]), (2.4, [24, 0, 0])]
    elif shield:
        arm_l = [(0, [42, 0, -10]), (1.2, [46, 0, -10]), (2.4, [42, 0, -10])]
        arm_r = [(0, [10, 0, 8]), (1.2, [14, 0, 8]), (2.4, [10, 0, 8])]
        fore_l = [(0, [58, 0, 0]), (2.4, [58, 0, 0])]
        fore_r = [(0, [34, 0, 0]), (2.4, [34, 0, 0])]
    else:
        arm_l = [(0, [6, 0, -6]), (1.2, [9, 0, -7]), (2.4, [6, 0, -6])]
        arm_r = [(0, [8, 0, 6]), (1.2, [11, 0, 7]), (2.4, [8, 0, 6])]
        fore_l = [(0, [16, 0, 0]), (1.2, [20, 0, 0]), (2.4, [16, 0, 0])]
        fore_r = [(0, [24, 0, 0]), (1.2, [28, 0, 0]), (2.4, [24, 0, 0])]
    return A(2.4, True, {
        "body": B(pos=[(0, [0, 0.2, 0]), (1.2, [0, -0.2, 0]), (2.4, [0, 0.2, 0])]),
        "chest": B(rot=[(0, [-3, 0, 0]), (1.2, [-1.5, 0, 0.8]), (2.4, [-3, 0, 0])],
                   scale=[(0, [1, 1, 1]), (1.2, [1.02, 1.015, 1.02]), (2.4, [1, 1, 1])]),
        "head": B(rot=[(0, [3, 0, 0]), (0.8, [1, 10, -1]), (1.6, [3, 0, 0]),
                       (2.0, [1, -10, 1]), (2.4, [3, 0, 0])]),
        "arm_l": B(rot=arm_l),
        "forearm_l": B(rot=fore_l),
        "arm_r": B(rot=arm_r),
        "forearm_r": B(rot=fore_r),
        "leg_l": B(rot=[(0, [0, 0, -2]), (2.4, [0, 0, -2])]),
        "leg_r": B(rot=[(0, [0, 0, 2]), (2.4, [0, 0, 2])]),
    })


def _walk(arms_forward=False, shield=False, speed=0.8):
    keys = [0.0, 0.2, 0.4, 0.6, 0.8] if speed == 0.8 else [0.0, 0.15, 0.3, 0.45, 0.6]
    k = speed / 0.8
    times = [round(t * k, 3) for t in [0.0, 0.2, 0.4, 0.6, 0.8]]
    leg_l = [26, 4, -20, 10, 26]
    leg_r = [-20, 10, 26, 4, -20]
    shin_l = [-12, -8, -18, -48, -12]
    shin_r = [-18, -48, -12, -8, -18]
    if arms_forward:
        arm_l = [68, 72, 68, 72, 68]
        arm_r = [68, 72, 68, 72, 68]
        fore_l = [24, 26, 24, 26, 24]
        fore_r = [24, 26, 24, 26, 24]
    elif shield:
        arm_l = [42, 44, 42, 44, 42]
        arm_r = [24, 14, 2, 12, 24]
        fore_l = [58, 60, 58, 60, 58]
        fore_r = [34, 28, 24, 28, 34]
    else:
        arm_l = [-20, -6, 22, 8, -20]
        arm_r = [22, 8, -20, -6, 22]
        fore_l = [20, 16, 26, 22, 20]
        fore_r = [28, 24, 34, 30, 28]
    bones = {
        "body": B(pos=[(times[i], [0, 0.5 if i in (1, 3) else 0.0, 0]) for i in range(5)]),
        "chest": B(rot=[(times[i], [-5, [8, 0, -8, 0, 8][i], [2, 0, -2, 0, 2][i]]) for i in range(5)]),
        "head": B(rot=[(times[i], [2, [-4, 0, 4, 0, -4][i], 0]) for i in range(5)]),
        "arm_l": B(rot=[(times[i], [arm_l[i], 0, -6]) for i in range(5)]),
        "forearm_l": B(rot=[(times[i], [fore_l[i], 0, 0]) for i in range(5)]),
        "arm_r": B(rot=[(times[i], [arm_r[i], 0, 6]) for i in range(5)]),
        "forearm_r": B(rot=[(times[i], [fore_r[i], 0, 0]) for i in range(5)]),
        "leg_l": B(rot=[(times[i], [leg_l[i], 0, -2]) for i in range(5)]),
        "shin_l": B(rot=[(times[i], [shin_l[i], 0, 0]) for i in range(5)]),
        "leg_r": B(rot=[(times[i], [leg_r[i], 0, 2]) for i in range(5)]),
        "shin_r": B(rot=[(times[i], [shin_r[i], 0, 0]) for i in range(5)]),
    }
    return A(speed, True, bones)


def _attack(length=0.6, arm_raise=-110, arm_strike=72, heavy=False):
    keys = [0.0, length * 0.35, length * 0.62, length * 0.80, length]
    arm_r = [8, arm_raise, arm_strike, arm_strike - 18, 8]
    chest_rx = [-3, 12, -16, -12, -3]
    chest_ry = [0, -28, 26, 18, 0]
    fore_r = [24, 46, 10, 16, 24]
    bones = {
        "body": B(pos=[(keys[i], [0, -0.4 if i == 2 else 0.2 if i == 1 else 0.0, 0]) for i in range(5)]),
        "chest": B(rot=[(keys[i], [chest_rx[i], chest_ry[i], 0]) for i in range(5)]),
        "head": B(rot=[(keys[i], [3, [0, 14, -12, -8, 0][i], 0]) for i in range(5)]),
        "arm_r": B(rot=[(keys[i], [arm_r[i], 0, 6]) for i in range(5)]),
        "forearm_r": B(rot=[(keys[i], [fore_r[i], 0, 0]) for i in range(5)]),
        "arm_l": B(rot=[(keys[i], [[-14, 24, -26, -18, -14][i], 0, -8]) for i in range(5)]),
        "forearm_l": B(rot=[(keys[i], [[30, 42, 26, 30, 30][i], 0, 0]) for i in range(5)]),
        "leg_l": B(rot=[(0, [0, 0, -4]), (length * 0.62, [-12, 0, -4]), (length, [0, 0, -4])]),
        "leg_r": B(rot=[(0, [0, 0, 4]), (length * 0.62, [10, 0, 4]), (length, [0, 0, 4])]),
    }
    if heavy:
        bones["arm_l"] = B(rot=[(keys[i], [arm_raise, 0, -6]) for i in range(5)])
        bones["forearm_l"] = B(rot=[(keys[i], [40, 0, 0]) for i in range(5)])
    return A(length, False, bones)


def _death(length=0.85):
    keys = [0.0, 0.25, 0.55, length]
    return A(length, False, {
        "body": B(pos=[(0, [0, 0, 0]), (0.25, [0, 0.6, 0]), (0.55, [0, -0.4, 0]), (length, [0, -1.2, 0])]),
        "chest": B(rot=[(0, [-3, 0, 0]), (0.25, [-14, 6, 0]), (0.55, [44, 12, 8]), (length, [62, 16, 12])]),
        "head": B(rot=[(0, [3, 0, 0]), (0.25, [-12, 0, 0]), (0.55, [28, 10, 12]), (length, [42, 16, 18])]),
        "arm_l": B(rot=[(0, [8, 0, -8]), (0.55, [30, 0, -26]), (length, [42, 0, -32])]),
        "arm_r": B(rot=[(0, [8, 0, 8]), (0.55, [26, 0, 26]), (length, [38, 0, 34])]),
        "leg_l": B(rot=[(0, [0, 0, -4]), (length, [12, 0, -8])]),
        "leg_r": B(rot=[(0, [0, 0, 4]), (length, [10, 0, 8])]),
    })


def _add_weapon_idle(anims):
    anims["idle"]["bones"]["weapon"] = B(rot=[(0, [0, 0, 0]), (2.4, [0, 0, 0])])
    anims["walk"]["bones"]["weapon"] = B(rot=[(0, [6, 0, 0]), (0.4, [-6, 0, 0]), (0.8, [6, 0, 0])])
    return anims


def squelette_animations():
    anims = {"idle": _idle(), "walk": _walk(), "attack": _attack(), "death": _death()}
    return _add_weapon_idle(anims)


def mini_animations():
    anims = {
        "idle": _idle(arms_forward=True),
        "walk": _walk(arms_forward=True, speed=0.6),
        "death": _death(),
        "fuse": A(0.5, False, {
            "body": B(pos=[(0, [0, 0, 0]), (0.1, [0.4, 0.2, 0]), (0.2, [-0.4, 0.1, 0]),
                           (0.3, [0.4, 0.2, 0]), (0.4, [-0.4, 0.1, 0]), (0.5, [0, 0.2, 0])]),
            "chest": B(rot=[(0, [-4, 0, 0]), (0.1, [-8, 8, 6]), (0.2, [-8, -8, -6]),
                            (0.3, [-8, 8, 6]), (0.4, [-8, -8, -6]), (0.5, [-4, 0, 0])]),
            "head": B(rot=[(0, [0, 0, 0]), (0.1, [8, 0, 12]), (0.2, [8, 0, -12]),
                           (0.3, [8, 0, 12]), (0.4, [8, 0, -12]), (0.5, [0, 0, 0])]),
            "arm_l": B(rot=[(0, [68, 0, -6]), (0.25, [82, 0, -10]), (0.5, [68, 0, -6])]),
            "arm_r": B(rot=[(0, [68, 0, 6]), (0.25, [82, 0, 10]), (0.5, [68, 0, 6])]),
            "barrel": B(scale=[(0, [1, 1, 1]), (0.2, [1.12, 1.08, 1.12]), (0.35, [1.22, 1.16, 1.22]),
                               (0.5, [1.35, 1.25, 1.35])]),
        }),
    }
    return anims


def lieutenant_animations():
    anims = {
        "idle": _idle(shield=True),
        "walk": _walk(shield=True),
        "attack": _attack(arm_raise=-95, arm_strike=68, heavy=True),
        "death": _death(),
        "parry": A(0.35, False, {
            "chest": B(rot=[(0, [-3, 0, 0]), (0.12, [8, -10, 0]), (0.25, [-2, 4, 0]), (0.35, [-3, 0, 0])]),
            "arm_l": B(rot=[(0, [42, 0, -10]), (0.12, [20, 0, -18]), (0.25, [48, 0, -8]), (0.35, [42, 0, -10])]),
            "forearm_l": B(rot=[(0, [58, 0, 0]), (0.12, [38, 0, 0]), (0.25, [64, 0, 0]), (0.35, [58, 0, 0])]),
            "head": B(rot=[(0, [3, 0, 0]), (0.12, [-8, -6, 0]), (0.35, [3, 0, 0])]),
            "leg_l": B(rot=[(0, [0, 0, -4]), (0.12, [-6, 0, -8]), (0.35, [0, 0, -4])]),
            "leg_r": B(rot=[(0, [0, 0, 4]), (0.12, [-6, 0, 8]), (0.35, [0, 0, 4])]),
        }),
        "disarm": A(0.6, False, {
            "chest": B(rot=[(0, [-3, 0, 0]), (0.16, [18, 16, -6]), (0.35, [8, 10, -4]), (0.6, [0, 0, 0])]),
            "head": B(rot=[(0, [3, 0, 0]), (0.16, [-18, 14, 6]), (0.4, [6, 8, 4]), (0.6, [0, 0, 0])]),
            "arm_l": B(rot=[(0, [42, 0, -10]), (0.16, [-20, 0, -56]), (0.38, [26, 0, -28]), (0.6, [66, 0, -8])]),
            "forearm_l": B(rot=[(0, [58, 0, 0]), (0.16, [12, 0, 0]), (0.38, [42, 0, 0]), (0.6, [16, 0, 0])]),
            "arm_r": B(rot=[(0, [10, 0, 8]), (0.16, [-24, 0, 18]), (0.6, [86, 0, 6])]),
            "forearm_r": B(rot=[(0, [34, 0, 0]), (0.16, [16, 0, 0]), (0.6, [20, 0, 0])]),
        }),
        "disarmed": A(1.2, True, {
            "body": B(pos=[(0, [0, 0, 0]), (0.6, [0, -0.3, 0]), (1.2, [0, 0, 0])]),
            "chest": B(rot=[(0, [4, 0, 0]), (0.6, [7, 0, 1]), (1.2, [4, 0, 0])]),
            "head": B(rot=[(0, [10, 0, 0]), (0.6, [16, 4, 0]), (1.2, [10, 0, 0])]),
            "arm_l": B(rot=[(0, [70, 0, -8]), (0.6, [74, 0, -10]), (1.2, [70, 0, -8])]),
            "forearm_l": B(rot=[(0, [16, 0, 0]), (1.2, [16, 0, 0])]),
            "arm_r": B(rot=[(0, [86, 0, 6]), (1.2, [86, 0, 6])]),
            "forearm_r": B(rot=[(0, [20, 0, 0]), (1.2, [20, 0, 0])]),
        }),
    }
    return _add_weapon_idle(anims)


def lancier_animations():
    anims = {
        "idle": _idle(),
        "walk": _walk(),
        "death": _death(),
        "thrust": A(0.65, False, {
            "body": B(pos=[(0, [0, 0, 0]), (0.25, [0, 0, 0.6]), (0.38, [0, 0, -1.4]), (0.65, [0, 0, 0])]),
            "chest": B(rot=[(0, [-3, 0, 0]), (0.25, [-8, 16, 0]), (0.38, [-22, -12, 0]), (0.65, [-3, 0, 0])]),
            "head": B(rot=[(0, [3, 0, 0]), (0.25, [0, -10, 0]), (0.38, [8, 6, 0]), (0.65, [3, 0, 0])]),
            "arm_r": B(rot=[(0, [8, 0, 6]), (0.25, [-56, 0, 18]), (0.38, [82, 0, 4]), (0.65, [8, 0, 6])]),
            "forearm_r": B(rot=[(0, [24, 0, 0]), (0.25, [82, 0, 0]), (0.38, [8, 0, 0]), (0.65, [24, 0, 0])]),
            "arm_l": B(rot=[(0, [8, 0, -6]), (0.25, [-40, 0, -18]), (0.38, [58, 0, -10]), (0.65, [8, 0, -6])]),
            "forearm_l": B(rot=[(0, [18, 0, 0]), (0.25, [70, 0, 0]), (0.38, [12, 0, 0]), (0.65, [18, 0, 0])]),
            "leg_l": B(rot=[(0, [0, 0, -4]), (0.38, [-22, 0, -6]), (0.65, [0, 0, -4])]),
            "leg_r": B(rot=[(0, [0, 0, 4]), (0.38, [20, 0, 6]), (0.65, [0, 0, 4])]),
            "weapon": B(rot=[(0, [-68, 0, 0]), (0.25, [-86, 0, 0]), (0.38, [0, 0, 0]), (0.65, [-68, 0, 0])]),
        }),
    }
    return anims


def archer_animations():
    anims = {
        "idle": _idle(),
        "walk": _walk(),
        "death": _death(),
        "shoot": A(0.75, False, {
            "chest": B(rot=[(0, [-3, 0, 0]), (0.2, [-5, 20, 0]), (0.45, [-8, -12, 0]), (0.75, [-3, 0, 0])]),
            "head": B(rot=[(0, [3, 0, 0]), (0.2, [0, -14, 0]), (0.45, [2, 8, 0]), (0.75, [3, 0, 0])]),
            "arm_l": B(rot=[(0, [8, 0, -6]), (0.2, [86, 0, -4]), (0.45, [88, 0, -4]), (0.75, [8, 0, -6])]),
            "forearm_l": B(rot=[(0, [16, 0, 0]), (0.2, [6, 0, 0]), (0.45, [4, 0, 0]), (0.75, [16, 0, 0])]),
            "arm_r": B(rot=[(0, [10, 0, 6]), (0.2, [78, 0, 22]), (0.36, [92, 0, 24]), (0.45, [54, 0, 30]), (0.75, [10, 0, 6])]),
            "forearm_r": B(rot=[(0, [24, 0, 0]), (0.2, [82, 0, 0]), (0.45, [46, 0, 0]), (0.75, [24, 0, 0])]),
            "bow": B(rot=[(0, [0, 0, 0]), (0.2, [-10, 0, 0]), (0.75, [0, 0, 0])]),
        }),
    }
    return anims


def general_animations():
    anims = {
        "idle": _idle(),
        "walk": _walk(speed=0.95),
        "death": _death(1.1),
        "smash": _attack(length=0.85, arm_raise=-125, arm_strike=78, heavy=True),
        "slam": A(1.0, False, {
            "body": B(pos=[(0, [0, 0, 0]), (0.25, [0, 1.4, 0]), (0.48, [0, -0.8, 0]), (0.7, [0, -0.4, 0]), (1.0, [0, 0, 0])]),
            "chest": B(rot=[(0, [-3, 0, 0]), (0.25, [22, 0, 0]), (0.48, [-34, 0, 0]), (1.0, [-3, 0, 0])]),
            "head": B(rot=[(0, [3, 0, 0]), (0.25, [18, 0, 0]), (0.48, [-16, 0, 0]), (1.0, [3, 0, 0])]),
            "arm_l": B(rot=[(0, [8, 0, -6]), (0.25, [-150, 0, -12]), (0.48, [70, 0, -14]), (1.0, [8, 0, -6])]),
            "arm_r": B(rot=[(0, [8, 0, 6]), (0.25, [-150, 0, 12]), (0.48, [70, 0, 14]), (1.0, [8, 0, 6])]),
            "forearm_l": B(rot=[(0, [20, 0, 0]), (0.25, [40, 0, 0]), (0.48, [12, 0, 0]), (1.0, [20, 0, 0])]),
            "forearm_r": B(rot=[(0, [24, 0, 0]), (0.25, [40, 0, 0]), (0.48, [12, 0, 0]), (1.0, [24, 0, 0])]),
            "leg_l": B(rot=[(0, [0, 0, -4]), (0.25, [-14, 0, -8]), (0.48, [18, 0, -8]), (1.0, [0, 0, -4])]),
            "leg_r": B(rot=[(0, [0, 0, 4]), (0.25, [-14, 0, 8]), (0.48, [18, 0, 8]), (1.0, [0, 0, 4])]),
            "cape": B(rot=[(0, [0, 0, 0]), (0.25, [24, 0, 0]), (0.48, [-18, 0, 0]), (1.0, [0, 0, 0])]),
            "weapon": B(rot=[(0, [0, 0, 0]), (0.25, [160, 0, 0]), (0.48, [-80, 0, 0]), (1.0, [0, 0, 0])]),
        }),
        "summon": A(0.9, False, {
            "chest": B(rot=[(0, [-3, 0, 0]), (0.3, [14, 0, 0]), (0.6, [-8, 0, 0]), (0.9, [-3, 0, 0])]),
            "head": B(rot=[(0, [3, 0, 0]), (0.3, [-18, 0, 0]), (0.9, [3, 0, 0])]),
            "arm_l": B(rot=[(0, [8, 0, -6]), (0.3, [110, 0, -34]), (0.6, [80, 0, -20]), (0.9, [8, 0, -6])]),
            "arm_r": B(rot=[(0, [8, 0, 6]), (0.3, [110, 0, 34]), (0.6, [80, 0, 20]), (0.9, [8, 0, 6])]),
        }),
    }
    anims["smash"] = _attack(length=0.85, arm_raise=-125, arm_strike=78, heavy=True)
    anims["smash"]["bones"]["weapon"] = B(rot=[(0, [0, 0, 0]), (0.3, [160, 0, 0]), (0.55, [-90, 0, 0]), (0.85, [0, 0, 0])])
    anims["smash"]["bones"]["cape"] = B(rot=[(0, [0, 0, 0]), (0.3, [14, 0, 0]), (0.55, [-16, 0, 0]), (0.85, [0, 0, 0])])
    return anims


ANIMATIONS = {
    "squelette": squelette_animations,
    "squelette_mini": mini_animations,
    "squelette_lieutenant": lieutenant_animations,
    "squelette_lancier": lancier_animations,
    "squelette_archer": archer_animations,
    "squelette_general": general_animations,
}
