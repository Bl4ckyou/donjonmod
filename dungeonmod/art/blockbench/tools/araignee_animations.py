"""Animations Blockbench/GeckoLib de l'Araignée de l'Intendant et des minis.

Repère éditeur Blockbench (le pipeline `bb_pipeline` convertit à l'export) :
  - rx > 0 : cabre l'avant vers le haut ; rx < 0 : plonge l'avant vers le bas.
  - rz > 0 : lève les membres côté droit éditeur (+X) / abaisse le côté gauche.
  - ry > 0 : fait avancer les pattes côté droit éditeur vers -Z.

Les pattes suivent une marche diagonale (L0/R1/L2/R3 en phase, l'autre
diagonale en opposition). Les pattes côté gauche étant mirrorées en X dans
Blockbench, chaque rotation Z/Y est multipliée par le côté (`s`) pour que les
deux côtés se lèvent et avancent dans le même sens.
"""
from __future__ import annotations

LEGS = [(side, i) for side in ("l", "r") for i in range(4)]


def A(length, loop, bones):
    return {"length": float(length), "loop": bool(loop), "bones": bones}


def B(rot=None, pos=None, scale=None):
    d = {}
    if rot is not None:
        d["rotation"] = [(float(t), [round(float(v), 2) for v in r]) for t, r in rot]
    if pos is not None:
        d["position"] = [(float(t), [round(float(v), 3) for v in p]) for t, p in pos]
    if scale is not None:
        d["scale"] = [(float(t), [round(float(v), 3) for v in s]) for t, s in scale]
    return d


def _rot(times, rx, ry=None, rz=None):
    ry = ry or [0] * len(rx)
    rz = rz or [0] * len(rx)
    return [(times[i], [rx[i], ry[i], rz[i]]) for i in range(len(times))]


def _pos(times, ys=None, xs=None, zs=None):
    xs = xs or [0] * len(times)
    ys = ys or [0] * len(times)
    zs = zs or [0] * len(times)
    return [(times[i], [xs[i], ys[i], zs[i]]) for i in range(len(times))]


def _scale(times, sx, sy=None, sz=None):
    sy = sy if sy is not None else sx
    sz = sz if sz is not None else sx
    return [(times[i], [sx[i], sy[i], sz[i]]) for i in range(len(times))]


# ---------------------------------------------------------------------------
# Marche / repos des pattes (araignée géante, 3 segments)
# ---------------------------------------------------------------------------

# Durée d'un cycle de marche (s) calée sur la vitesse au sol (~2,1 blocs/s) :
# l'amplitude du balayage des pattes couvre la distance parcourue par cycle.
_WALK_LEN = 0.44
_WALK_T = [round(_WALK_LEN * i / 8.0, 4) for i in range(9)]


def _leg_group(side, idx):
    return (idx + (0 if side == "l" else 1)) % 2


def _walk_legs(amp=1.0):
    """Marche de félin tendue : 9 clés par patte, diagonales décalées,
    amplitude et levée variables pour un mouvement organique."""
    import math
    t = _WALK_T
    bones = {}
    swing_amp = [34.0, 30.0, 33.0, 29.0]
    lift_amp = [16.0, 13.0, 18.0, 14.0]
    bend_amp = [20.0, 15.0, 22.0, 17.0]
    for side, i in LEGS:
        s = 1.0 if side == "l" else -1.0
        grp = _leg_group(side, i)
        base_phase = 0.0 if grp == 0 else 0.5
        phase = base_phase + 0.025 * i + (0.012 if side == "r" else 0.0)
        sw, li, be = [], [], []
        for tt in t:
            th = 2.0 * math.pi * (tt / _WALK_LEN + phase)
            # Pendant la levée (sin > 0), la patte revient de l'arrière vers l'avant.
            sw.append(swing_amp[i] * amp * -math.cos(th))
            lift = max(0.0, math.sin(th))
            li.append(lift_amp[i] * amp * (lift ** 1.15))
            be.append(bend_amp[i] * amp * (lift ** 1.3) + 1.8 * amp * max(0.0, -math.sin(th)) * 0.25)
        a, b, c = f"leg_{side}{i}_a", f"leg_{side}{i}_b", f"leg_{side}{i}_c"
        bones[a] = B(rot=_rot(t, [0.0] * len(t),
                              [-sw[k] * s for k in range(len(t))],
                              [-li[k] * s for k in range(len(t))]))
        bones[b] = B(rot=_rot(t, [0.0] * len(t), [0.0] * len(t),
                              [-be[k] * s for k in range(len(t))]))
        bones[c] = B(rot=_rot(t, [0.0] * len(t), [0.0] * len(t),
                              [-(be[k] * 0.6) * s for k in range(len(t))]))
    return bones


def _idle_legs():
    t = [0.0, 0.6, 1.2, 1.8, 2.4]
    bones = {}
    for side, i in LEGS:
        s = 1.0 if side == "l" else -1.0
        tw = 1.0 if (i % 2 == 0) else -1.0
        a, b, c = f"leg_{side}{i}_a", f"leg_{side}{i}_b", f"leg_{side}{i}_c"
        bones[a] = B(rot=_rot(t, [0.0] * 5,
                              [-2.0 * tw * s, 0.0, 2.0 * tw * s, 0.0, -2.0 * tw * s],
                              [0.0, 1.5, 0.0, -1.0, 0.0]))
        bones[b] = B(rot=_rot(t, [0.0] * 5, [0.0] * 5,
                              [0.0, -2.0, 0.0, 1.5, 0.0]))
        bones[c] = B(rot=_rot(t, [0.0] * 5, [0.0] * 5,
                              [0.0, 1.5, 0.0, -1.0, 0.0]))
    return bones


def _hang_legs(amp=1.0, t=None):
    """Pattes repliées vers le corps, comme accrochées au fil de soie."""
    t = t or [0.0, 0.4, 0.8, 1.2, 1.6]
    bones = {}
    for side, i in LEGS:
        s = 1.0 if side == "l" else -1.0
        w = [2.0, -1.5, 2.5, -1.0, 2.0] if i % 2 == 0 else [-1.5, 2.0, -1.0, 2.5, -1.5]
        a, b, c = f"leg_{side}{i}_a", f"leg_{side}{i}_b", f"leg_{side}{i}_c"
        bones[a] = B(rot=_rot(t, [0.0] * 5,
                              [-6.0 * s * amp + w[0] * s, -8.0 * s * amp + w[1] * s,
                               -6.0 * s * amp + w[2] * s, -8.0 * s * amp + w[3] * s,
                               -6.0 * s * amp + w[4] * s],
                              [-14.0 * s * amp - w[0] * 0.6, -17.0 * s * amp - w[1] * 0.6,
                               -14.0 * s * amp - w[2] * 0.6, -17.0 * s * amp - w[3] * 0.6,
                               -14.0 * s * amp - w[4] * 0.6]))
        bones[b] = B(rot=_rot(t, [0.0] * 5, [0.0] * 5,
                              [-24.0 * s * amp + w[0] * 1.2, -28.0 * s * amp + w[1] * 1.2,
                               -24.0 * s * amp + w[2] * 1.2, -28.0 * s * amp + w[3] * 1.2,
                               -24.0 * s * amp + w[4] * 1.2]))
        bones[c] = B(rot=_rot(t, [0.0] * 5, [0.0] * 5,
                              [-12.0 * s * amp, -15.0 * s * amp, -12.0 * s * amp,
                               -15.0 * s * amp, -12.0 * s * amp]))
    return bones


def _fang_keys(side, times, values):
    """Ouvre/ferme les crochets latéralement (rz opposés gauche/droite)."""
    s = 1.0 if side == "l" else -1.0
    return B(rot=_rot(times, [0.0] * len(times), [0.0] * len(times),
                      [-s * v for v in values]))


def _leg_pose(side, i, t, rz_vals, ry_vals=None, seg="a"):
    s = 1.0 if side == "l" else -1.0
    ry_vals = ry_vals or [0.0] * len(t)
    return B(rot=_rot(t, [0.0] * len(t),
                      [-s * v for v in ry_vals],
                      [-s * v for v in rz_vals]))


# ---------------------------------------------------------------------------
# Araignée géante
# ---------------------------------------------------------------------------

def _boss_idle():
    t = [0.0, 0.6, 1.2, 1.8, 2.4]
    bones = {
        "body": B(pos=_pos(t, ys=[0.0, 0.35, 0.0, -0.15, 0.0]),
                  rot=_rot(t, [0.8, 0.2, 0.8, 0.2, 0.8],
                           [0.0, 1.2, 0.0, -1.2, 0.0],
                           [0.0, 0.8, 0.0, -0.8, 0.0])),
        "thorax": B(rot=_rot(t, [-1.2, 0.0, -1.2, 0.0, -1.2],
                             [0.0, -0.8, 0.0, 0.8, 0.0],
                             [0.0, -0.6, 0.0, 0.6, 0.0])),
        "head": B(rot=_rot(t, [-2.0, 1.0, -2.0, 1.0, -2.0],
                           [-4.5, 0.0, 4.5, 0.0, -4.5],
                           [0.0, 1.0, 0.0, -1.0, 0.0])),
        "abdomen": B(rot=_rot(t, [-1.5, 0.8, -1.5, 0.8, -1.5],
                              [-2.0, 0.0, 2.0, 0.0, -2.0],
                              [0.0, 1.2, 0.0, -1.2, 0.0]),
                     scale=_scale(t, [1.0, 1.035, 1.0, 1.025, 1.0],
                                  [1.0, 1.02, 1.0, 1.015, 1.0],
                                  [1.0, 1.03, 1.0, 1.02, 1.0])),
        "sac": B(pos=_pos(t, ys=[0.0, -0.25, 0.0, 0.1, 0.0]),
                 scale=_scale(t, [1.0, 1.05, 1.0, 1.03, 1.0])),
        "spinneret": B(rot=_rot(t, [-2.0, 0.0, -2.0, 0.0, -2.0],
                                [0.0, 2.0, 0.0, -2.0, 0.0])),
    }
    for side in ("l", "r"):
        bones[f"fang_{side}"] = _fang_keys(side, t, [0.0, 2.5, 0.0, 1.5, 0.0])
        s = 1.0 if side == "l" else -1.0
        bones[f"palp_{side}"] = B(rot=_rot(t, [4.0, -1.0, 4.0, 0.0, 4.0],
                                           [0.0, 3.0 * s, 0.0, -3.0 * s, 0.0],
                                           [0.0, 2.0, 0.0, -2.0, 0.0]))
    bones.update(_idle_legs())
    bones["masque"] = B(rot=_rot(t, [-1.0, 1.2, -1.0, 1.2, -1.0],
                                 [0.0, 0.8, 0.0, -0.8, 0.0],
                                 [0.0, 1.2, 0.0, -1.2, 0.0]))
    bones["cle_lation"] = B(rot=_rot(t, [0.0, 1.0, 0.0, -1.0, 0.0],
                                     [0.0, 12.0, 0.0, -12.0, 0.0],
                                     [0.0, 0.8, 0.0, -0.8, 0.0]))
    for b in ("fil_a", "fil_b", "fil_c", "fil_d"):
        bones[b] = B(scale=[(0.0, [0.0, 0.0, 0.0]), (2.4, [0.0, 0.0, 0.0])])
    return A(2.4, True, bones)


def _boss_walk():
    t = _WALK_T
    n = len(t)
    import math
    # Deux impulsions par cycle : le corps monte sur l'appui, descend au passage.
    bob = [0.6 + 0.85 * abs(math.sin(2 * math.pi * (tt / _WALK_LEN))) for tt in t]
    roll = [2.6 * math.sin(2 * math.pi * tt / _WALK_LEN) for tt in t]
    yaw = [2.2 * math.sin(2 * math.pi * tt / _WALK_LEN + 0.4) for tt in t]
    abd = [4.2 * math.sin(2 * math.pi * tt / _WALK_LEN - 0.55) for tt in t]
    bones = {
        "body": B(pos=_pos(t, ys=bob),
                  rot=_rot(t, [0.8] * n, yaw, roll)),
        "thorax": B(rot=_rot(t, [1.1 * math.sin(4 * math.pi * tt / _WALK_LEN) for tt in t],
                             [1.2 * math.sin(2 * math.pi * tt / _WALK_LEN + 0.9) for tt in t])),
        "head": B(rot=_rot(t, [-2.4 + 1.6 * math.sin(4 * math.pi * tt / _WALK_LEN) for tt in t],
                           [-4.5 * math.sin(2 * math.pi * tt / _WALK_LEN + 0.3) for tt in t],
                           [1.0 * math.sin(2 * math.pi * tt / _WALK_LEN) for tt in t])),
        "abdomen": B(rot=_rot(t, [-2.2 + 1.6 * math.sin(4 * math.pi * tt / _WALK_LEN + 0.5) for tt in t],
                              abd,
                              [1.2 * math.sin(2 * math.pi * tt / _WALK_LEN + 1.0) for tt in t])),
        "spinneret": B(rot=_rot(t, [-3.0 + 1.8 * math.sin(4 * math.pi * tt / _WALK_LEN) for tt in t],
                                [3.4 * math.sin(2 * math.pi * tt / _WALK_LEN + 1.2) for tt in t])),
        "sac": B(pos=_pos(t, ys=[0.18 * math.sin(4 * math.pi * tt / _WALK_LEN) for tt in t])),
    }
    for side in ("l", "r"):
        bones[f"fang_{side}"] = _fang_keys(side, t, [1.8 * (0.5 + 0.5 * math.sin(4 * math.pi * tt / _WALK_LEN)) for tt in t])
        sgn = 1.0 if side == "l" else -1.0
        bones[f"palp_{side}"] = B(rot=_rot(t, [5.0 + 3.0 * math.sin(4 * math.pi * tt / _WALK_LEN) for tt in t],
                                           [4.5 * sgn * math.sin(2 * math.pi * tt / _WALK_LEN) for tt in t]))
    bones.update(_walk_legs(1.0))
    bones["masque"] = B(rot=_rot(t, [-1.6 + 1.0 * math.sin(4 * math.pi * tt / _WALK_LEN) for tt in t],
                                 [1.4 * math.sin(2 * math.pi * tt / _WALK_LEN + 0.3) for tt in t],
                                 [1.4 * math.sin(2 * math.pi * tt / _WALK_LEN) for tt in t]))
    bones["cle_lation"] = B(rot=_rot(t, [0.0] * n,
                                     [28.0 * math.sin(2 * math.pi * tt / _WALK_LEN) for tt in t],
                                     [0.0] * n))
    for b in ("fil_a", "fil_b", "fil_c", "fil_d"):
        bones[b] = B(scale=[(0.0, [0.0, 0.0, 0.0]), (_WALK_LEN, [0.0, 0.0, 0.0])])
    return A(_WALK_LEN, True, bones)


def _boss_descend():
    t = [0.0, 0.4, 0.8, 1.2, 1.6]
    bones = {
        "body": B(pos=_pos(t, ys=[0.0, 0.25, 0.0, -0.2, 0.0]),
                  rot=_rot(t, [-3.0, -1.0, -3.0, -1.0, -3.0],
                           [0.0, 4.0, 0.0, -4.0, 0.0],
                           [0.0, 2.0, 0.0, -2.0, 0.0])),
        "thorax": B(rot=_rot(t, [-2.0, 0.0, -2.0, 0.0, -2.0],
                             [0.0, -2.0, 0.0, 2.0, 0.0])),
        "head": B(rot=_rot(t, [-12.0, -9.0, -12.0, -10.0, -12.0],
                           [-4.0, 0.0, 4.0, 0.0, -4.0])),
        "abdomen": B(rot=_rot(t, [-5.0, -2.0, -5.0, -2.0, -5.0],
                              [-4.0, 0.0, 4.0, 0.0, -4.0]),
                     scale=_scale(t, [1.0, 1.04, 1.0, 1.035, 1.0])),
        "sac": B(pos=_pos(t, ys=[0.0, -0.3, 0.0, 0.15, 0.0])),
        "spinneret": B(rot=_rot(t, [-6.0, -3.0, -6.0, -3.0, -6.0])),
    }
    for side in ("l", "r"):
        bones[f"fang_{side}"] = _fang_keys(side, t, [6.0, 11.0, 6.0, 9.0, 6.0])
        s = 1.0 if side == "l" else -1.0
        bones[f"palp_{side}"] = B(rot=_rot(t, [-6.0, -2.0, -6.0, -2.0, -6.0],
                                           [0.0, 4.0 * s, 0.0, -4.0 * s, 0.0]))
    bones.update(_hang_legs(1.0, t))
    bones["masque"] = B(rot=_rot(t, [-3.0, -2.0, -3.0, -2.0, -3.0],
                                 [0.0, 1.5, 0.0, -1.5, 0.0],
                                 [2.0, 3.0, 2.0, 3.0, 2.0]))
    bones["cle_lation"] = B(rot=_rot(t, [0.0, 2.0, 0.0, -2.0, 0.0],
                                     [0.0, 9.0, 0.0, -9.0, 0.0],
                                     [0.0, 1.0, 0.0, -1.0, 0.0]))
    # Fil de soie déployé : chaque segment ondule avec un décalage de phase,
    # comme une corde vivante qui se tend et se détend sous le poids du corps.
    _tt = [0.0, 0.2, 0.4, 0.6, 0.8, 1.0, 1.2, 1.4, 1.6]
    import math as _m
    for idx, b in enumerate(("fil_a", "fil_b", "fil_c", "fil_d")):
        sg = 1.0 if idx % 2 == 0 else -1.0
        ph = idx * 0.9
        amp = 1.4 + idx * 1.1
        bones[b] = B(rot=_rot(_tt,
                              [0.7 * amp * _m.sin(2 * _m.pi * tt / 1.6 + ph) for tt in _tt],
                              [0.0] * len(_tt),
                              [sg * amp * _m.sin(2 * _m.pi * tt / 1.6 + 0.5 + ph) for tt in _tt]),
                     scale=[(0.0, [1.0, 1.0, 1.0]), (1.6, [1.0, 1.0, 1.0])])
    return A(1.6, True, bones)


def _boss_bite():
    t = [0.0, 0.12, 0.28, 0.45, 0.62, 0.8]
    bones = {
        "body": B(pos=_pos(t, ys=[0.0, 0.35, -0.55, 0.15, 0.1, 0.0],
                          zs=[0.0, 1.2, -2.4, -1.0, 0.15, 0.0]),
                  rot=_rot(t, [0.0, 5.0, -7.0, 3.0, 1.0, 0.0],
                           [0.0, 0.0, 0.0, 0.0, 0.0, 0.0],
                           [0.0, -2.0, 2.5, -1.0, 0.0, 0.0])),
        "thorax": B(rot=_rot(t, [0.0, 3.0, -4.0, 2.0, 0.0, 0.0])),
        "head": B(rot=_rot(t, [0.0, 9.0, -17.0, -6.0, 3.0, 0.0],
                           [0.0, -4.0, 4.0, 0.0, 0.0, 0.0])),
        "abdomen": B(rot=_rot(t, [0.0, 3.0, 8.0, 4.0, 1.0, 0.0],
                              [0.0, 3.0, -4.0, 0.0, 0.0, 0.0]),
                     scale=_scale(t, [1.0, 1.02, 0.98, 1.02, 1.0, 1.0])),
        "spinneret": B(rot=_rot(t, [0.0, -5.0, 8.0, 2.0, 0.0, 0.0])),
    }
    for side in ("l", "r"):
        bones[f"fang_{side}"] = _fang_keys(side, t, [0.0, 16.0, 24.0, -6.0, 2.0, 0.0])
        s = 1.0 if side == "l" else -1.0
        bones[f"palp_{side}"] = B(rot=_rot(t, [0.0, 12.0, -16.0, 4.0, 0.0, 0.0],
                                           [0.0, 8.0 * s, 0.0, -6.0 * s, 0.0, 0.0]))
    # Pattes avant levées pour la frappe, pattes arrière ancrées.
    for side, i in LEGS:
        s = 1.0 if side == "l" else -1.0
        a, b, c = f"leg_{side}{i}_a", f"leg_{side}{i}_b", f"leg_{side}{i}_c"
        if i <= 1:
            k = 1.0 if i == 0 else 0.7
            bones[a] = _leg_pose(side, i, t,
                                 [0.0, 14.0 * k, 22.0 * k, 6.0 * k, 0.0, 0.0],
                                 [0.0, 10.0 * k, 22.0 * k, 8.0 * k, 0.0, 0.0], "a")
            bones[b] = _leg_pose(side, i, t,
                                 [0.0, 16.0 * k, 26.0 * k, 8.0 * k, 0.0, 0.0], None, "b")
            bones[c] = _leg_pose(side, i, t,
                                 [0.0, 10.0 * k, 16.0 * k, 4.0 * k, 0.0, 0.0], None, "c")
        else:
            bones[a] = _leg_pose(side, i, t,
                                 [0.0, -3.0, -5.0, -2.0, 0.0, 0.0],
                                 [0.0, -4.0, -8.0, -2.0, 0.0, 0.0], "a")
            bones[b] = _leg_pose(side, i, t,
                                 [0.0, 4.0, 7.0, 2.0, 0.0, 0.0], None, "b")
    bones["masque"] = B(rot=_rot(t, [0.0, 4.0, -5.0, -2.0, 1.0, 0.0],
                                 [0.0, -1.5, 2.0, 0.0, 0.0, 0.0],
                                 [0.0, -3.0, 4.0, 2.0, 0.0, 0.0]))
    bones["cle_lation"] = B(rot=_rot(t, [0.0, 2.0, -3.0, 1.0, 0.0, 0.0],
                                     [0.0, 16.0, -26.0, 12.0, 0.0, 0.0],
                                     [0.0, 0.0, 0.0, 0.0, 0.0, 0.0]))
    for b in ("fil_a", "fil_b", "fil_c", "fil_d"):
        bones[b] = B(scale=[(0.0, [0.0, 0.0, 0.0]), (0.8, [0.0, 0.0, 0.0])])
    return A(0.8, False, bones)


def _boss_pounce():
    t = [0.0, 0.14, 0.32, 0.52, 0.76, 0.92]
    bones = {
        "body": B(pos=_pos(t, ys=[0.0, 0.6, 3.2, 3.6, 1.4, -0.2],
                          zs=[0.0, 1.4, -4.8, -6.2, -2.0, 0.0]),
                  rot=_rot(t, [0.0, 5.0, -8.0, -6.0, 3.0, 1.0],
                           [0.0, 0.0, 0.0, 0.0, 0.0, 0.0],
                           [0.0, -2.0, 3.0, 2.0, -1.0, 0.0])),
        "thorax": B(rot=_rot(t, [0.0, 3.0, -4.0, -3.0, 2.0, 0.0])),
        "head": B(rot=_rot(t, [0.0, 6.0, -14.0, -12.0, 4.0, 0.0],
                           [0.0, -3.0, 3.0, 0.0, 0.0, 0.0])),
        "abdomen": B(rot=_rot(t, [0.0, 5.0, 10.0, 8.0, 2.0, 0.0],
                              [0.0, 2.0, -3.0, -2.0, 0.0, 0.0])),
        "spinneret": B(rot=_rot(t, [0.0, -6.0, 10.0, 8.0, 0.0, 0.0])),
    }
    for side in ("l", "r"):
        bones[f"fang_{side}"] = _fang_keys(side, t, [0.0, 12.0, 22.0, 22.0, 4.0, 0.0])
        s = 1.0 if side == "l" else -1.0
        bones[f"palp_{side}"] = B(rot=_rot(t, [0.0, 10.0, -8.0, -10.0, 4.0, 0.0],
                                           [0.0, 6.0 * s, 0.0, 0.0, 0.0, 0.0]))
    # Pattes tendues pendant le bond, puis repliées à l'atterrissage.
    for side, i in LEGS:
        s = 1.0 if side == "l" else -1.0
        a, b, c = f"leg_{side}{i}_a", f"leg_{side}{i}_b", f"leg_{side}{i}_c"
        fwd = 1.25 if i <= 1 else -1.0
        bones[a] = _leg_pose(side, i, t,
                             [0.0, 10.0, 20.0, 18.0, 6.0, 0.0],
                             [0.0, 8.0 * fwd, 18.0 * fwd, 16.0 * fwd, 5.0 * fwd, 0.0], "a")
        bones[b] = _leg_pose(side, i, t,
                             [0.0, 12.0, 10.0, 8.0, 8.0, 0.0], None, "b")
        bones[c] = _leg_pose(side, i, t,
                             [0.0, 6.0, 4.0, 3.0, 4.0, 0.0], None, "c")
    bones["masque"] = B(rot=_rot(t, [0.0, 3.0, -4.0, -3.0, 2.0, 0.0],
                                 [0.0, 0.0, 0.0, 0.0, 0.0, 0.0],
                                 [0.0, -4.0, 5.0, 4.0, -1.0, 0.0]))
    bones["cle_lation"] = B(rot=_rot(t, [0.0, 2.0, -4.0, -2.0, 2.0, 0.0],
                                     [0.0, 22.0, -42.0, -26.0, 10.0, 0.0],
                                     [0.0, 0.0, 0.0, 0.0, 0.0, 0.0]))
    for b in ("fil_a", "fil_b", "fil_c", "fil_d"):
        bones[b] = B(scale=[(0.0, [0.0, 0.0, 0.0]), (0.92, [0.0, 0.0, 0.0])])
    return A(0.92, False, bones)


def _boss_web():
    t = [0.0, 0.15, 0.35, 0.55, 0.8, 1.0]
    bones = {
        "body": B(pos=_pos(t, ys=[0.0, 0.2, 0.5, 0.3, 0.1, 0.0]),
                  rot=_rot(t, [0.0, 4.0, 8.0, 6.0, 2.0, 0.0],
                           [0.0, 0.0, 0.0, 0.0, 0.0, 0.0],
                           [0.0, -1.0, -2.0, 1.0, 0.5, 0.0])),
        "thorax": B(rot=_rot(t, [0.0, -2.0, -4.0, -3.0, -1.0, 0.0])),
        "head": B(rot=_rot(t, [0.0, -4.0, -9.0, -6.0, -2.0, 0.0],
                           [0.0, 3.0, 5.0, 2.0, 0.0, 0.0])),
        "abdomen": B(rot=_rot(t, [0.0, -8.0, -16.0, -13.0, -4.0, 0.0],
                              [0.0, 2.0, 4.0, 1.0, 0.0, 0.0]),
                     scale=_scale(t, [1.0, 1.04, 1.12, 1.06, 1.02, 1.0])),
        "spinneret": B(pos=_pos(t, zs=[0.0, 0.7, 1.4, 1.2, 0.4, 0.0]),
                       rot=_rot(t, [0.0, -8.0, -16.0, -12.0, -4.0, 0.0])),
        "sac": B(scale=_scale(t, [1.0, 1.05, 1.12, 1.06, 1.0, 1.0])),
    }
    for side in ("l", "r"):
        bones[f"fang_{side}"] = _fang_keys(side, t, [0.0, 8.0, 16.0, 12.0, 4.0, 0.0])
        s = 1.0 if side == "l" else -1.0
        bones[f"palp_{side}"] = B(rot=_rot(t, [0.0, 6.0, 10.0, 8.0, 2.0, 0.0],
                                           [0.0, 4.0 * s, 0.0, -4.0 * s, 0.0, 0.0]))
    for side, i in LEGS:
        spread = 8.0 if i == 0 else (-8.0 if i == 3 else 0.0)
        a = f"leg_{side}{i}_a"
        bones[a] = _leg_pose(side, i, t,
                             [0.0, 5.0, 8.0, 6.0, 2.0, 0.0],
                             [0.0, spread * 0.5, spread, spread * 0.8, 0.0, 0.0], "a")
    bones["masque"] = B(rot=_rot(t, [-1.0, -2.0, -3.0, -2.0, -1.0, 0.0],
                                 [0.0, 0.0, 0.0, 0.0, 0.0, 0.0],
                                 [0.0, 1.0, 2.0, 1.0, 0.0, 0.0]))
    bones["cle_lation"] = B(rot=_rot(t, [0.0, 1.0, 2.0, 1.0, 0.0, 0.0],
                                     [0.0, 10.0, 26.0, 15.0, 5.0, 0.0],
                                     [0.0, 0.0, 0.0, 0.0, 0.0, 0.0]))
    for b in ("fil_a", "fil_b", "fil_c", "fil_d"):
        bones[b] = B(scale=[(0.0, [0.0, 0.0, 0.0]), (1.0, [0.0, 0.0, 0.0])])
    return A(1.0, False, bones)


def _boss_spawn():
    t = [0.0, 0.2, 0.4, 0.6, 0.8, 1.0]
    bones = {
        "body": B(pos=_pos(t, ys=[0.0, -0.6, -1.1, -1.0, -0.6, 0.0]),
                  rot=_rot(t, [0.0, 3.0, 5.0, 4.0, 2.0, 0.0],
                           [0.0, 0.0, 0.0, 0.0, 0.0, 0.0],
                           [0.0, 2.5, -2.5, 2.5, -1.0, 0.0])),
        "thorax": B(rot=_rot(t, [0.0, -1.0, -2.0, -1.0, 0.0, 0.0])),
        "head": B(rot=_rot(t, [0.0, -5.0, -9.0, -6.0, -2.0, 0.0],
                           [0.0, 3.0, 0.0, -3.0, 0.0, 0.0])),
        "abdomen": B(rot=_rot(t, [0.0, -5.0, -10.0, -8.0, -4.0, 0.0],
                              [0.0, 3.0, 0.0, -3.0, 0.0, 0.0]),
                     scale=_scale(t, [1.0, 1.12, 1.28, 1.21, 1.1, 1.0],
                                  [1.0, 1.08, 1.18, 1.14, 1.06, 1.0],
                                  [1.0, 1.10, 1.22, 1.17, 1.08, 1.0])),
        "sac": B(pos=_pos(t, ys=[0.0, -0.4, -0.7, -0.5, -0.2, 0.0]),
                 scale=_scale(t, [1.0, 1.2, 1.42, 1.32, 1.15, 1.0])),
        "spinneret": B(rot=_rot(t, [0.0, -4.0, -8.0, -6.0, -2.0, 0.0])),
    }
    for side in ("l", "r"):
        bones[f"fang_{side}"] = _fang_keys(side, t, [0.0, 6.0, 12.0, 8.0, 4.0, 0.0])
        s = 1.0 if side == "l" else -1.0
        bones[f"palp_{side}"] = B(rot=_rot(t, [0.0, -4.0, -6.0, -4.0, 0.0, 0.0],
                                           [0.0, 5.0 * s, 0.0, -5.0 * s, 0.0, 0.0]))
    for side, i in LEGS:
        spread = -6.0 if i <= 1 else 5.0
        a, b = f"leg_{side}{i}_a", f"leg_{side}{i}_b"
        bones[a] = _leg_pose(side, i, t,
                             [0.0, 4.0, 7.0, 6.0, 3.0, 0.0],
                             [0.0, spread * 0.5, spread, spread * 0.7, 0.0, 0.0], "a")
        bones[b] = _leg_pose(side, i, t,
                             [0.0, 3.0, 5.0, 4.0, 2.0, 0.0], None, "b")
    bones["masque"] = B(rot=_rot(t, [0.0, 2.0, 4.0, 3.0, 1.0, 0.0],
                                 [0.0, 0.0, 0.0, 0.0, 0.0, 0.0],
                                 [0.0, -2.0, -3.0, -2.0, -1.0, 0.0]))
    bones["cle_lation"] = B(rot=_rot(t, [0.0, 1.0, 2.0, 1.0, 0.0, 0.0],
                                     [0.0, 62.0, 132.0, 86.0, 36.0, 0.0],
                                     [0.0, 0.0, 0.0, 0.0, 0.0, 0.0]))
    for b in ("fil_a", "fil_b", "fil_c", "fil_d"):
        bones[b] = B(scale=[(0.0, [0.0, 0.0, 0.0]), (1.2, [0.0, 0.0, 0.0])])
    return A(1.2, False, bones)


def _boss_rage():
    t = [0.0, 0.15, 0.3, 0.5, 0.75, 1.0]
    bones = {
        "body": B(pos=_pos(t, ys=[0.0, 1.0, 1.9, 1.7, 0.9, 0.0]),
                  rot=_rot(t, [0.0, 8.0, 15.0, 13.0, 7.0, 0.0],
                           [0.0, 0.0, 0.0, 0.0, 0.0, 0.0],
                           [0.0, -3.0, 3.0, -3.0, 2.0, 0.0])),
        "thorax": B(rot=_rot(t, [0.0, 3.0, -4.0, -3.0, -1.0, 0.0])),
        "head": B(rot=_rot(t, [0.0, 9.0, 16.0, 14.0, 8.0, 0.0],
                           [0.0, -4.0, 4.0, -3.0, 0.0, 0.0])),
        "abdomen": B(rot=_rot(t, [0.0, -10.0, -18.0, -16.0, -9.0, 0.0],
                              [0.0, 5.0, -5.0, 4.0, 0.0, 0.0]),
                     scale=_scale(t, [1.0, 1.06, 1.14, 1.10, 1.04, 1.0])),
        "spinneret": B(rot=_rot(t, [0.0, -8.0, -14.0, -10.0, -4.0, 0.0])),
        "sac": B(scale=_scale(t, [1.0, 1.08, 1.16, 1.10, 1.04, 1.0])),
    }
    for side in ("l", "r"):
        bones[f"fang_{side}"] = _fang_keys(side, t, [0.0, 14.0, 24.0, 20.0, 10.0, 0.0])
        s = 1.0 if side == "l" else -1.0
        bones[f"palp_{side}"] = B(rot=_rot(t, [0.0, 10.0, 16.0, 12.0, 6.0, 0.0],
                                           [0.0, 8.0 * s, 0.0, -8.0 * s, 0.0, 0.0]))
    for side, i in LEGS:
        s = 1.0 if side == "l" else -1.0
        a, b, c = f"leg_{side}{i}_a", f"leg_{side}{i}_b", f"leg_{side}{i}_c"
        if i <= 1:
            k = 1.0 if i == 0 else 0.75
            bones[a] = _leg_pose(side, i, t,
                                 [0.0, 16.0 * k, 26.0 * k, 22.0 * k, 10.0 * k, 0.0],
                                 [0.0, 8.0 * k, 14.0 * k, 10.0 * k, 4.0 * k, 0.0], "a")
            bones[b] = _leg_pose(side, i, t,
                                 [0.0, 14.0 * k, 24.0 * k, 18.0 * k, 8.0 * k, 0.0], None, "b")
            bones[c] = _leg_pose(side, i, t,
                                 [0.0, 8.0 * k, 14.0 * k, 10.0 * k, 4.0 * k, 0.0], None, "c")
        else:
            bones[a] = _leg_pose(side, i, t,
                                 [0.0, 2.0, 4.0, 3.0, 1.0, 0.0],
                                 [0.0, -3.0, -6.0, -4.0, 0.0, 0.0], "a")
            bones[b] = _leg_pose(side, i, t,
                                 [0.0, 4.0, 7.0, 5.0, 2.0, 0.0], None, "b")
    bones["masque"] = B(rot=_rot(t, [0.0, 6.0, 10.0, 8.0, 4.0, 0.0],
                                 [0.0, -2.0, 2.0, 0.0, 0.0, 0.0],
                                 [0.0, -4.0, 5.0, -4.0, 2.0, 0.0]))
    bones["cle_lation"] = B(rot=_rot(t, [0.0, 2.0, 4.0, 2.0, 0.0, 0.0],
                                     [0.0, 82.0, 172.0, 122.0, 52.0, 0.0],
                                     [0.0, 0.0, 0.0, 0.0, 0.0, 0.0]))
    for b in ("fil_a", "fil_b", "fil_c", "fil_d"):
        bones[b] = B(scale=[(0.0, [0.0, 0.0, 0.0]), (1.3, [0.0, 0.0, 0.0])])
    return A(1.3, False, bones)


def _boss_death():
    t = [0.0, 0.25, 0.5, 0.75, 1.0]
    bones = {
        "body": B(pos=_pos(t, ys=[0.0, -1.4, -2.8, -4.2, -5.4]),
                  rot=_rot(t, [0.0, -6.0, -12.0, -17.0, -22.0],
                           [0.0, 0.0, 0.0, 0.0, 0.0],
                           [0.0, 4.0, 7.0, 9.0, 10.0]),
                  scale=_scale(t, [1.0, 1.0, 0.98, 0.94, 0.88])),
        "thorax": B(rot=_rot(t, [0.0, -3.0, -6.0, -8.0, -10.0])),
        "head": B(rot=_rot(t, [0.0, -8.0, -16.0, -24.0, -32.0],
                           [0.0, 4.0, 0.0, -4.0, 0.0])),
        "abdomen": B(rot=_rot(t, [0.0, 5.0, 10.0, 14.0, 16.0],
                              [0.0, 3.0, -3.0, 3.0, 0.0]),
                     scale=_scale(t, [1.0, 0.97, 0.9, 0.82, 0.7],
                                  [1.0, 0.96, 0.88, 0.78, 0.65],
                                  [1.0, 0.98, 0.92, 0.85, 0.75])),
        "sac": B(scale=_scale(t, [1.0, 0.95, 0.85, 0.72, 0.55])),
        "spinneret": B(rot=_rot(t, [0.0, 6.0, 12.0, 18.0, 22.0])),
    }
    for side in ("l", "r"):
        bones[f"fang_{side}"] = _fang_keys(side, t, [0.0, 6.0, 12.0, 16.0, 18.0])
        s = 1.0 if side == "l" else -1.0
        bones[f"palp_{side}"] = B(rot=_rot(t, [0.0, 6.0, 12.0, 16.0, 20.0],
                                           [0.0, -3.0 * s, 0.0, 3.0 * s, 0.0]))
        for side2, i in [(side, 0), (side, 1), (side, 2), (side, 3)]:
            a, b, c = f"leg_{side2}{i}_a", f"leg_{side2}{i}_b", f"leg_{side2}{i}_c"
            k = 0.85 + 0.05 * i
            bones[a] = _leg_pose(side2, i, t,
                                 [-x * k for x in (0.0, 8.0, 16.0, 24.0, 30.0)],
                                 [-x * k for x in (0.0, 2.0, 4.0, 6.0, 8.0)], "a")
            bones[b] = _leg_pose(side2, i, t,
                                 [-x * k for x in (0.0, 10.0, 25.0, 40.0, 55.0)], None, "b")
            bones[c] = _leg_pose(side2, i, t,
                                 [-x * k for x in (0.0, 8.0, 18.0, 28.0, 36.0)], None, "c")
    bones["masque"] = B(pos=_pos(t, ys=[0.0, 0.0, -0.3, -1.8, -4.5],
                                 zs=[0.0, 0.0, 0.4, 1.2, 2.0]),
                        rot=_rot(t, [0.0, 4.0, 10.0, 28.0, 42.0],
                                 [0.0, 0.0, 0.0, 0.0, 0.0],
                                 [0.0, -4.0, -8.0, 12.0, 22.0]))
    bones["cle_lation"] = B(pos=_pos(t, ys=[0.0, 0.0, -0.2, -0.8, -2.4]),
                            rot=_rot(t, [0.0, 4.0, 10.0, 22.0, 38.0],
                                     [0.0, 8.0, 0.0, -6.0, 0.0],
                                     [0.0, 0.0, 0.0, 0.0, 0.0]))
    for b in ("fil_a", "fil_b", "fil_c", "fil_d"):
        bones[b] = B(scale=[(0.0, [0.0, 0.0, 0.0]), (1.6, [0.0, 0.0, 0.0])])
    return A(1.6, False, bones)


# ---------------------------------------------------------------------------
# Mini-araignée
# ---------------------------------------------------------------------------

def _mini_walk():
    import math
    LEN = 0.32
    t = [round(LEN * i / 8.0, 4) for i in range(9)]
    n = len(t)
    bones = {
        "body": B(pos=_pos(t, ys=[0.25 + 0.55 * abs(math.sin(2 * math.pi * tt / LEN)) for tt in t]),
                  rot=_rot(t, [0.5] * n,
                           [2.4 * math.sin(2 * math.pi * tt / LEN) for tt in t],
                           [2.6 * math.sin(2 * math.pi * tt / LEN + 0.3) for tt in t])),
        "head": B(rot=_rot(t, [-2.0 + 1.4 * math.sin(4 * math.pi * tt / LEN) for tt in t],
                           [-4.0 * math.sin(2 * math.pi * tt / LEN) for tt in t])),
        "abdomen": B(rot=_rot(t, [-2.0 + 1.4 * math.sin(4 * math.pi * tt / LEN + 0.5) for tt in t],
                              [6.0 * math.sin(2 * math.pi * tt / LEN - 0.3) for tt in t])),
    }
    for side, i in LEGS:
        s = 1.0 if side == "l" else -1.0
        grp = _leg_group(side, i)
        phase = (0.0 if grp == 0 else 0.5) + 0.03 * i
        a, b = f"leg_{side}{i}_a", f"leg_{side}{i}_b"
        sw, li, be = [], [], []
        for tt in t:
            th = 2.0 * math.pi * (tt / LEN + phase)
            sw.append(-32.0 * math.cos(th))
            lift = max(0.0, math.sin(th))
            li.append(22.0 * (lift ** 1.15))
            be.append(25.0 * (lift ** 1.3) + 2.5 * max(0.0, -math.sin(th)) * 0.35)
        bones[a] = B(rot=_rot(t, [0.0] * n,
                              [-v * s for v in sw], [-v * s for v in li]))
        bones[b] = B(rot=_rot(t, [0.0] * n, [0.0] * n, [-v * s for v in be]))
        bones[f"fang_{side}"] = _fang_keys(side, t,
            [1.0 + 0.8 * math.sin(4 * math.pi * tt / LEN) for tt in t])
    return A(LEN, True, bones)


def _mini_idle():
    t = [0.0, 0.5, 1.0, 1.5, 2.0]
    bones = {
        "body": B(pos=_pos(t, ys=[0.0, 0.22, 0.0, -0.08, 0.0]),
                  rot=_rot(t, [0.8, 0.2, 0.8, 0.2, 0.8],
                           [0.0, 1.5, 0.0, -1.5, 0.0],
                           [0.0, 1.0, 0.0, -1.0, 0.0])),
        "head": B(rot=_rot(t, [-2.0, 1.0, -2.0, 1.0, -2.0],
                           [-5.0, 0.0, 5.0, 0.0, -5.0])),
        "abdomen": B(rot=_rot(t, [-1.5, 0.8, -1.5, 0.8, -1.5],
                              [-2.0, 0.0, 2.0, 0.0, -2.0]),
                     scale=_scale(t, [1.0, 1.05, 1.0, 1.03, 1.0])),
    }
    for side, i in LEGS:
        s = 1.0 if side == "l" else -1.0
        tw = 1.0 if (i % 2 == 0) else -1.0
        a, b = f"leg_{side}{i}_a", f"leg_{side}{i}_b"
        bones[a] = B(rot=_rot(t, [0.0] * 5,
                              [-2.5 * tw * s, 0.0, 2.5 * tw * s, 0.0, -2.5 * tw * s],
                              [0.0, 1.5, 0.0, -1.0, 0.0]))
        bones[b] = B(rot=_rot(t, [0.0] * 5, [0.0] * 5,
                              [0.0, -2.0, 0.0, 1.5, 0.0]))
        bones[f"fang_{side}"] = _fang_keys(side, t, [0.0, 2.5, 0.0, 1.5, 0.0])
    return A(2.0, True, bones)


def _mini_attack():
    t = [0.0, 0.12, 0.26, 0.42, 0.58, 0.72]
    bones = {
        "body": B(pos=_pos(t, ys=[0.0, 0.3, -0.3, 0.1, 0.05, 0.0],
                          zs=[0.0, 0.8, -1.6, -0.7, 0.1, 0.0]),
                  rot=_rot(t, [0.0, 5.0, -8.0, 3.0, 1.0, 0.0],
                           [0.0, 0.0, 0.0, 0.0, 0.0, 0.0],
                           [0.0, -2.0, 3.0, -1.0, 0.0, 0.0])),
        "head": B(rot=_rot(t, [0.0, 8.0, -18.0, -6.0, 3.0, 0.0],
                           [0.0, -4.0, 4.0, 0.0, 0.0, 0.0])),
        "abdomen": B(rot=_rot(t, [0.0, 3.0, 8.0, 4.0, 1.0, 0.0])),
    }
    for side, i in LEGS:
        a, b = f"leg_{side}{i}_a", f"leg_{side}{i}_b"
        if i <= 1:
            bones[a] = _leg_pose(side, i, t,
                                 [0.0, 12.0, 20.0, 6.0, 0.0, 0.0],
                                 [0.0, 10.0, 20.0, 8.0, 0.0, 0.0], "a")
            bones[b] = _leg_pose(side, i, t,
                                 [0.0, 14.0, 24.0, 8.0, 0.0, 0.0], None, "b")
        else:
            bones[a] = _leg_pose(side, i, t,
                                 [0.0, -3.0, -5.0, -2.0, 0.0, 0.0],
                                 [0.0, -4.0, -8.0, -2.0, 0.0, 0.0], "a")
        bones[f"fang_{side}"] = _fang_keys(side, t, [0.0, 16.0, 24.0, -6.0, 2.0, 0.0])
    return A(0.72, False, bones)


def _mini_death():
    t = [0.0, 0.22, 0.45, 0.7, 0.9]
    bones = {
        "body": B(pos=_pos(t, ys=[0.0, -0.6, -1.3, -2.1, -2.8]),
                  rot=_rot(t, [0.0, -8.0, -18.0, -28.0, -38.0],
                           [0.0, 0.0, 0.0, 0.0, 0.0],
                           [0.0, 8.0, 16.0, 24.0, 30.0]),
                  scale=_scale(t, [1.0, 0.98, 0.92, 0.82, 0.68])),
        "head": B(rot=_rot(t, [0.0, -8.0, -16.0, -26.0, -34.0])),
        "abdomen": B(rot=_rot(t, [0.0, 5.0, 10.0, 15.0, 18.0]),
                     scale=_scale(t, [1.0, 0.96, 0.88, 0.78, 0.62])),
    }
    for side, i in LEGS:
        a, b = f"leg_{side}{i}_a", f"leg_{side}{i}_b"
        bones[a] = _leg_pose(side, i, t,
                             [0.0, 8.0, 18.0, 28.0, 36.0],
                             [0.0, 2.0, 4.0, 6.0, 8.0], "a")
        bones[b] = _leg_pose(side, i, t,
                             [0.0, 10.0, 26.0, 42.0, 58.0], None, "b")
        bones[f"fang_{side}"] = _fang_keys(side, t, [0.0, 6.0, 12.0, 16.0, 18.0])
    return A(0.9, False, bones)


# ---------------------------------------------------------------------------
# Exports
# ---------------------------------------------------------------------------

ANIMATIONS = {
    "araignee": lambda: {
        "idle": _boss_idle(),
        "walk": _boss_walk(),
        "descend": _boss_descend(),
        "bite": _boss_bite(),
        "pounce": _boss_pounce(),
        "web": _boss_web(),
        "spawn": _boss_spawn(),
        "rage": _boss_rage(),
        "death": _boss_death(),
    },
    "araignee_mini": lambda: {
        "idle": _mini_idle(),
        "walk": _mini_walk(),
        "attack": _mini_attack(),
        "death": _mini_death(),
    },
}
