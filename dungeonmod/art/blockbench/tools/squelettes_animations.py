"""Animations Blockbench/GeckoLib des six squelettes du donjon P3.

Chaque variante a une attaque et une gestuelle distinctes et physiquement
lisibles :
  squelette          : taille rapide en diagonale (épée rouillée) ;
  squelette_mini     : amorce puis explosion du tonneau (pas de mêlée) ;
  squelette_lieutenant : coup de bouclier, parade bouclier devant soi,
                         désarmement (bouclier et épée tombent le long du
                         corps) puis garde basse ;
  squelette_lancier  : estoc à deux mains avec jambe avant fléchie et jambe
                         arrière tendue, lance pointée droit devant ;
  squelette_archer   : arc ramené au centre, main droite qui encoche et
                         bande la corde puis relâche ;
  squelette_general  : fendoir vertical lourd, écrasement à deux mains au sol
                         et grand balayage horizontal (3 attaques).
Les os tenant une arme, un bouclier ou l'arc sont orientés dans le repère
monde par compensation matricielle exacte de la chaîne parente : les objets
restent tenus en main, dans le bon sens, sans traverser le corps.
"""
from __future__ import annotations

import math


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


def _times(length, n=5):
    return [round(length * i / (n - 1), 3) for i in range(n)]


def _rot(times, rx, ry=None, rz=None):
    ry = ry or [0] * len(rx)
    rz = rz or [0] * len(rx)
    return [(times[i], [rx[i], ry[i], rz[i]]) for i in range(len(times))]


def _scale_keys(times, vals):
    return [(times[i], vals[i] if isinstance(vals[i], list) else [vals[i]] * 3)
            for i in range(len(times))]


# ---- matrices de rotation (convention Blockbench/GeckoLib : ordre ZYX) ----
# Blockbench applique les os avec THREE.Euler order 'ZYX' et GeckoLib fait de
# même (R = Rz * Ry * Rx) : on compose donc exactement dans cet ordre.
def _m_rx(d):
    r = math.radians(d); c, s = math.cos(r), math.sin(r)
    return ((1, 0, 0), (0, c, -s), (0, s, c))


def _m_ry(d):
    r = math.radians(d); c, s = math.cos(r), math.sin(r)
    return ((c, 0, s), (0, 1, 0), (-s, 0, c))


def _m_rz(d):
    r = math.radians(d); c, s = math.cos(r), math.sin(r)
    return ((c, -s, 0), (s, c, 0), (0, 0, 1))


def _mm(a, b):
    return tuple(tuple(sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)) for i in range(3))


def _mt(a):
    return tuple(tuple(a[j][i] for j in range(3)) for i in range(3))


def _euler(rx, ry, rz):
    return _mm(_m_rz(rz), _mm(_m_ry(ry), _m_rx(rx)))


def _decompose(m):
    """Euler ZYX (rx, ry, rz) tel que m == Rz(rz) * Ry(ry) * Rx(rx)."""
    sy = max(-1.0, min(1.0, -m[2][0]))
    ry = math.degrees(math.asin(sy))
    cy = math.cos(math.radians(ry))
    if abs(cy) > 1e-5:
        rx = math.degrees(math.atan2(m[2][1], m[2][2]))
        rz = math.degrees(math.atan2(m[1][0], m[0][0]))
    else:
        rx = math.degrees(math.atan2(-m[1][2], m[1][1]))
        rz = 0.0
    return rx, ry, rz


# Chaîne d'ancêtres (du plus haut au parent direct) de chaque os porteur
# d'équipement. Les rotations sont lues directement dans les canaux déjà
# définis dans le dict `bones` : aucune recopie manuelle à maintenir.
_BONE_ANCESTORS = {
    "weapon": ("chest", "arm_r", "forearm_r", "hand_r"),
    "shield": ("chest", "arm_l", "forearm_l", "hand_l"),
    "bow": ("chest", "arm_l", "forearm_l", "hand_l"),
    "arrow": ("chest",),
}


def _sample_rot(channel, time):
    keys = channel.get("rotation") if channel else None
    if not keys:
        return (0.0, 0.0, 0.0)
    if time <= keys[0][0]:
        return tuple(keys[0][1])
    if time >= keys[-1][0]:
        return tuple(keys[-1][1])
    for (t0, v0), (t1, v1) in zip(keys, keys[1:]):
        if t0 <= time <= t1:
            a = (time - t0) / (t1 - t0) if t1 > t0 else 0.0
            return tuple(v0[i] + (v1[i] - v0[i]) * a for i in range(3))
    return tuple(keys[-1][1])


def _sample_vec(channel, time):
    keys = channel.get("position") if channel else None
    if not keys:
        return (0.0, 0.0, 0.0)
    if time <= keys[0][0]:
        return tuple(keys[0][1])
    if time >= keys[-1][0]:
        return tuple(keys[-1][1])
    for (t0, v0), (t1, v1) in zip(keys, keys[1:]):
        if t0 <= time <= t1:
            a = (time - t0) / (t1 - t0) if t1 > t0 else 0.0
            return tuple(v0[i] + (v1[i] - v0[i]) * a for i in range(3))
    return tuple(keys[-1][1])


def _rot_point(rot, point, pivot):
    m = _euler(*rot)
    d = [point[i] - pivot[i] for i in range(3)]
    out = [sum(m[i][j] * d[j] for j in range(3)) for i in range(3)]
    return [out[i] + pivot[i] for i in range(3)]


# Pivots (repère modèle) pour placer la flèche de l'archer dans la main droite.
_ARCHER_PIVOTS = {
    "body": (0.0, 13.0, 0.0),
    "chest": (0.0, 15.0, 0.0),
    "arm_r": (5.0, 22.0, 0.0),
    "forearm_r": (5.0, 15.0, 0.0),
    "hand_r": (5.0, 9.0, 0.0),
    "arrow": (-5.0, 9.0, 0.0),
}


def _archer_hand_point(bones, time):
    x = list(_ARCHER_PIVOTS["hand_r"])
    for bn in ("hand_r", "forearm_r", "arm_r", "chest", "body"):
        x = _rot_point(_sample_rot(bones.get(bn), time), x, _ARCHER_PIVOTS[bn])
        pos = _sample_vec(bones.get(bn), time)
        if any(pos):
            x = [x[i] + pos[i] for i in range(3)]
    return x


def _place_arrow(bones, times, des_rx, des_ry=None, des_rz=None):
    """Place l'os `arrow` (enfant de `chest`) entre les mains, avec une
    orientation monde voulue : la flèche suit la main droite qui l'attrape,
    la porte à l'arc, l'encoche et la bande."""
    n = len(times)
    des_ry = des_ry or [0] * n
    des_rz = des_rz or [0] * n
    rots = []
    poss = []
    for i, t in enumerate(times):
        chest_rot = _sample_rot(bones.get("chest"), t)
        rc = _euler(*chest_rot)
        bpos = _sample_vec(bones.get("body"), t)
        base = _rot_point(chest_rot, _ARCHER_PIVOTS["arrow"], _ARCHER_PIVOTS["chest"])
        base = [base[k] + bpos[k] for k in range(3)]
        target = _archer_hand_point(bones, t)
        delta = [target[k] - base[k] for k in range(3)]
        off = [sum(rc[j][k] * delta[j] for j in range(3)) for k in range(3)]
        desired = _euler(des_rx[i], des_ry[i], des_rz[i])
        local = _mm(_mt(rc), desired)
        rx, ry, rz = _decompose(local)
        rots.append((float(t), [round(rx, 2), round(ry, 2), round(rz, 2)]))
        poss.append((float(t), [round(v, 2) for v in off]))
    return B(rot=rots, pos=poss)


def _comp_bone(bones, target, times, des_rx, des_ry=None, des_rz=None):
    """Oriente `target` dans le repère monde malgré les rotations parentes.

    Calcule la rotation locale exacte (ordre ZYX) à partir des canaux de
    rotation réellement présents dans `bones` pour la chaîne d'ancêtres.
    """
    n = len(times)
    des_ry = des_ry or [0] * n
    des_rz = des_rz or [0] * n
    ancestors = _BONE_ANCESTORS[target]
    out = []
    for i, t in enumerate(times):
        chain = ((1, 0, 0), (0, 1, 0), (0, 0, 1))
        for anc in ancestors:
            prx, pry, prz = _sample_rot(bones.get(anc), t)
            chain = _mm(chain, _euler(prx, pry, prz))
        desired = _euler(des_rx[i], des_ry[i] if des_ry else 0, des_rz[i] if des_rz else 0)
        local = _mm(_mt(chain), desired)
        rx, ry, rz = _decompose(local)
        out.append((float(t), [round(rx, 2), round(ry, 2), round(rz, 2)]))
    return B(rot=out)


def _bone(times, rx, ry=None, rz=None, pos=None, scale=None):
    return B(rot=_rot(times, rx, ry, rz), pos=pos, scale=scale)


def _cape_idle(times, base=-4, lower=-8):
    return {
        "cape": B(rot=_rot(times, [base, base - 2, base, base - 2, base],
                           [0, 2, 0, -2, 0], [0, 1, 0, -1, 0])),
        "cape_lower": B(rot=_rot(times, [lower, lower - 4, lower, lower - 4, lower],
                                 [0, 4, 0, -4, 0], [0, 1, 0, -1, 0])),
    }


def _idle_normal():
    t = [0.0, 0.6, 1.2, 1.8, 2.4]
    crx = [-2, -0.6, -2, -0.6, -2]; cry = [0, 1.2, 0, -1.2, 0]; crz = [0, 0, 0, 0, 0]
    ar_r = [10, 11, 9, 11, 10]; fr_r = [22, 24, 21, 24, 22]; h_r = [0] * 5
    ar_l = [8, 9, 7, 9, 8]; fr_l = [18, 20, 17, 20, 18]; h_l = [0] * 5
    bones = {
        "body": B(pos=[(t[i], [0, -0.14 if i % 2 == 0 else 0.14, 0]) for i in range(5)]),
        "chest": B(rot=_rot(t, crx, cry, crz)),
        "head": B(rot=_rot(t, [2, 1, 2, 1, 2], [0, 5, 0, -5, 0])),
        "cloth_front": B(rot=_rot(t, [2, 4, 2, 4, 2], [0] * 5, [1] * 5)),
        "cloth_back": B(rot=_rot(t, [-2, -4, -2, -4, -2], [0] * 5, [-1] * 5)),
        "leg_l": B(rot=_rot(t, [0] * 5, [0] * 5, [-2] * 5)),
        "leg_r": B(rot=_rot(t, [0] * 5, [0] * 5, [2] * 5)),
        "arm_r": _bone(t, ar_r, [0] * 5, [5] * 5),
        "forearm_r": _bone(t, fr_r),
        "arm_l": _bone(t, ar_l, [0] * 5, [-5] * 5),
        "forearm_l": _bone(t, fr_l),
    }
    bones["weapon"] = _comp_bone(bones, "weapon", t, [-20, -19, -21, -19, -20], [8, 7, 9, 7, 8])
    return A(2.4, True, bones)


def _idle_lt():
    t = [0.0, 0.6, 1.2, 1.8, 2.4]
    crx = [-2, -0.6, -2, -0.6, -2]; cry = [0, 1.2, 0, -1.2, 0]; crz = [0] * 5
    ar_l = [22, 23, 22, 23, 22]; al_ry = [8, 8, 9, 8, 8]; al_rz = [-6] * 5
    fr_l = [54, 56, 54, 56, 54]; fl_ry = [4] * 5; h_l = [0] * 5
    ar_r = [10, 11, 9, 11, 10]; fr_r = [22, 24, 21, 24, 22]; h_r = [0] * 5
    bones = {
        "body": B(pos=[(t[i], [0, -0.12 if i % 2 == 0 else 0.12, 0]) for i in range(5)]),
        "chest": B(rot=_rot(t, crx, cry, crz)),
        "head": B(rot=_rot(t, [2, 1, 2, 1, 2], [0, 4, 0, -4, 0])),
        "cloth_front": B(rot=_rot(t, [2, 3, 2, 3, 2], [0] * 5, [1] * 5)),
        "cloth_back": B(rot=_rot(t, [-2, -3, -2, -3, -2], [0] * 5, [-1] * 5)),
        "leg_l": B(rot=_rot(t, [0] * 5, [0] * 5, [-3] * 5)),
        "leg_r": B(rot=_rot(t, [0] * 5, [0] * 5, [3] * 5)),
        "arm_l": _bone(t, ar_l, al_ry, al_rz),
        "forearm_l": _bone(t, fr_l, fl_ry),
        "arm_r": _bone(t, ar_r, [0] * 5, [5] * 5),
        "forearm_r": _bone(t, fr_r),
    }
    bones["shield"] = _comp_bone(bones, "shield", t, [0, 1, 0, 1, 0])
    bones["weapon"] = _comp_bone(bones, "weapon", t, [-20, -19, -21, -19, -20], [8, 7, 9, 7, 8])
    return A(2.4, True, bones)


def _idle_lancier():
    t = [0.0, 0.6, 1.2, 1.8, 2.4]
    crx = [-2, -0.6, -2, -0.6, -2]; cry = [0, 1.2, 0, -1.2, 0]; crz = [0] * 5
    ar_r = [6, 7, 5, 7, 6]; fr_r = [16, 18, 15, 18, 16]; h_r = [0] * 5
    ar_l = [8, 9, 7, 9, 8]; fr_l = [18, 20, 17, 20, 18]; h_l = [0] * 5
    bones = {
        "body": B(pos=[(t[i], [0, -0.12 if i % 2 == 0 else 0.12, 0]) for i in range(5)]),
        "chest": B(rot=_rot(t, crx, cry, crz)),
        "head": B(rot=_rot(t, [2, 1, 2, 1, 2], [0, 5, 0, -5, 0])),
        "cloth_front": B(rot=_rot(t, [2, 3, 2, 3, 2], [0] * 5, [1] * 5)),
        "cloth_back": B(rot=_rot(t, [-2, -3, -2, -3, -2], [0] * 5, [-1] * 5)),
        "leg_l": B(rot=_rot(t, [0] * 5, [0] * 5, [-3] * 5)),
        "leg_r": B(rot=_rot(t, [0] * 5, [0] * 5, [3] * 5)),
        "arm_r": _bone(t, ar_r, [0] * 5, [5] * 5),
        "forearm_r": _bone(t, fr_r),
        "arm_l": _bone(t, ar_l, [0] * 5, [-5] * 5),
        "forearm_l": _bone(t, fr_l),
    }
    bones["weapon"] = _comp_bone(bones, "weapon", t, [-6, -5, -7, -5, -6])
    return A(2.4, True, bones)


def _idle_archer():
    t = [0.0, 0.6, 1.2, 1.8, 2.4]
    crx = [-2, -0.6, -2, -0.6, -2]; cry = [0, 1.2, 0, -1.2, 0]; crz = [0] * 5
    ar_l = [10, 11, 9, 11, 10]; al_ry = [4] * 5; al_rz = [-5] * 5
    fr_l = [22, 24, 21, 24, 22]; fl_ry = [2] * 5; h_l = [0] * 5
    ar_r = [8, 9, 7, 9, 8]; fr_r = [18, 20, 17, 20, 18]; h_r = [0] * 5
    bones = {
        "body": B(pos=[(t[i], [0, -0.12 if i % 2 == 0 else 0.12, 0]) for i in range(5)]),
        "chest": B(rot=_rot(t, crx, cry, crz)),
        "head": B(rot=_rot(t, [2, 1, 2, 1, 2], [0, 5, 0, -5, 0])),
        "cloth_front": B(rot=_rot(t, [1, 2, 1, 2, 1], [0] * 5, [1] * 5)),
        "cloth_back": B(rot=_rot(t, [-1, -2, -1, -2, -1], [0] * 5, [-1] * 5)),
        "leg_l": B(rot=_rot(t, [0] * 5, [0] * 5, [-3] * 5)),
        "leg_r": B(rot=_rot(t, [0] * 5, [0] * 5, [3] * 5)),
        "arm_l": _bone(t, ar_l, al_ry, al_rz),
        "forearm_l": _bone(t, fr_l, fl_ry),
        "arm_r": _bone(t, ar_r, [0] * 5, [5] * 5),
        "forearm_r": _bone(t, fr_r),
        "quiver": B(rot=_rot(t, [1, 0, 1, 0, 1], [0, 1, 0, -1, 0])),
    }
    bones["bow"] = _comp_bone(bones, "bow", t, [4, 3, 5, 3, 4])
    bones["arrow"] = B(scale=[(0.0, [0, 0, 0]), (2.4, [0, 0, 0])])
    return A(2.4, True, bones)


def _idle_general():
    t = [0.0, 0.6, 1.2, 1.8, 2.4]
    crx = [-2, -0.6, -2, -0.6, -2]; cry = [0, 1.2, 0, -1.2, 0]; crz = [0] * 5
    ar_r = [14, 15, 13, 15, 14]; fr_r = [30, 32, 29, 32, 30]; h_r = [0] * 5
    ar_l = [10, 11, 9, 11, 10]; fr_l = [24, 26, 23, 26, 24]; h_l = [0] * 5
    bones = {
        "body": B(pos=[(t[i], [0, -0.15 if i % 2 == 0 else 0.15, 0]) for i in range(5)]),
        "chest": B(rot=_rot(t, crx, cry, crz)),
        "head": B(rot=_rot(t, [2, 1, 2, 1, 2], [0, 4, 0, -4, 0])),
        "cloth_front": B(rot=_rot(t, [2, 3, 2, 3, 2], [0] * 5, [1] * 5)),
        "cloth_back": B(rot=_rot(t, [-2, -4, -2, -4, -2], [0] * 5, [-1] * 5)),
        "leg_l": B(rot=_rot(t, [0] * 5, [0] * 5, [-3] * 5)),
        "leg_r": B(rot=_rot(t, [0] * 5, [0] * 5, [3] * 5)),
        "arm_r": _bone(t, ar_r, [0] * 5, [6] * 5),
        "forearm_r": _bone(t, fr_r),
        "arm_l": _bone(t, ar_l, [0] * 5, [-6] * 5),
        "forearm_l": _bone(t, fr_l),
    }
    bones.update(_cape_idle(t))
    bones["weapon"] = _comp_bone(bones, "weapon", t, [-28, -26, -29, -26, -28], [8, 7, 9, 7, 8])
    return A(2.4, True, bones)


def _idle_mini():
    t = [0.0, 0.6, 1.2, 1.8, 2.4]
    crx = [-3, -1, -3, -1, -3]; cry = [0, 1.5, 0, -1.5, 0]; crz = [0] * 5
    al = [76, 78, 76, 78, 76]; ar = [76, 78, 76, 78, 76]
    fl = [-52, -50, -52, -50, -52]; fr = [-52, -50, -52, -50, -52]
    bones = {
        "body": B(pos=[(t[i], [0, -0.18 if i % 2 == 0 else 0.18, 0]) for i in range(5)]),
        "chest": B(rot=_rot(t, crx, cry, crz)),
        "head": B(rot=_rot(t, [3, 1, 3, 1, 3], [0, 5, 0, -5, 0])),
        "cloth_front": B(rot=_rot(t, [3, 5, 3, 5, 3], [0] * 5, [1] * 5)),
        "cloth_back": B(rot=_rot(t, [-3, -5, -3, -5, -3], [0] * 5, [-1] * 5)),
        "leg_l": B(rot=_rot(t, [0] * 5, [0] * 5, [-3] * 5)),
        "leg_r": B(rot=_rot(t, [0] * 5, [0] * 5, [3] * 5)),
        "arm_l": _bone(t, al, [0] * 5, [6] * 5),
        "forearm_l": _bone(t, fl),
        "arm_r": _bone(t, ar, [0] * 5, [-6] * 5),
        "forearm_r": _bone(t, fr),
        "barrel": B(rot=_rot(t, [0, 1, 0, -1, 0], [0] * 5, [0, 1, 0, -1, 0]),
                    scale=[(0, [1, 1, 1]), (0.6, [1.015, 1.01, 1.015]), (1.2, [1, 1, 1]),
                           (1.8, [1.015, 1.01, 1.015]), (2.4, [1, 1, 1])]),
    }
    return A(2.4, True, bones)


def _walk_common(t, step=24, bob=0.25, heavy=False):
    ll = [step, step * 0.16, -step * 0.75, step * 0.42, step]
    lr = [-step * 0.75, step * 0.42, step, step * 0.16, -step * 0.75]
    sl = [-10, -6, -20, -45, -10]
    sr = [-20, -45, -10, -6, -20]
    fl = [-8, 4, 16, 18, -8]
    fr = [16, 18, -8, 4, 16]
    crx = [-4, -1, -4, -1, -4]; cry = [6, 0, -6, 0, 6]; crz = [1, 0, -1, 0, 1]
    bones = {
        "body": B(pos=[(t[i], [0, [0, bob, 0, bob, 0][i], 0]) for i in range(5)]),
        "chest": B(rot=_rot(t, crx, cry, crz)),
        "head": B(rot=_rot(t, [2] * 5, [-4, 0, 4, 0, -4])),
        "cloth_front": B(rot=_rot(t, [12, 4, -6, 4, 12] if not heavy else [10, 3, -4, 3, 10], [0] * 5, [1] * 5)),
        "cloth_back": B(rot=_rot(t, [-10, -4, 7, -4, -10], [0] * 5, [-1] * 5)),
        "leg_l": B(rot=_rot(t, ll, [0] * 5, [-2] * 5)),
        "shin_l": B(rot=_rot(t, sl)),
        "foot_l": B(rot=_rot(t, fl)),
        "leg_r": B(rot=_rot(t, lr, [0] * 5, [2] * 5)),
        "shin_r": B(rot=_rot(t, sr)),
        "foot_r": B(rot=_rot(t, fr)),
    }
    return bones, (crx, cry, crz), (sl, sr)


def _walk_normal():
    t = _times(0.8, 5)
    bones, chest, _ = _walk_common(t, 24)
    ar_r = [18, 4, -16, -4, 18]; fr_r = [26, 20, 30, 24, 26]
    ar_l = [-16, -4, 18, 4, -16]; fr_l = [22, 18, 26, 20, 22]
    bones["arm_r"] = _bone(t, ar_r, [0] * 5, [5] * 5)
    bones["forearm_r"] = _bone(t, fr_r)
    bones["arm_l"] = _bone(t, ar_l, [0] * 5, [-5] * 5)
    bones["forearm_l"] = _bone(t, fr_l)
    bones["weapon"] = _comp_bone(bones, "weapon", t, [-20, -24, -20, -16, -20], [6, 4, 8, 4, 6])
    return A(0.8, True, bones)


def _walk_lieutenant():
    t = _times(0.8, 5)
    bones, chest, _ = _walk_common(t, 20)
    al = [22, 25, 22, 25, 22]; alry = [8] * 5; alrz = [-6] * 5
    fl = [52, 56, 52, 56, 52]; flry = [4] * 5
    ar = [16, 10, 4, 10, 16]; fr = [30, 26, 24, 26, 30]
    bones["arm_l"] = _bone(t, al, alry, alrz)
    bones["forearm_l"] = _bone(t, fl, flry)
    bones["arm_r"] = _bone(t, ar, [0] * 5, [5] * 5)
    bones["forearm_r"] = _bone(t, fr)
    bones["shield"] = _comp_bone(bones, "shield", t, [0, 2, 0, 2, 0])
    bones["weapon"] = _comp_bone(bones, "weapon", t, [-20, -24, -20, -16, -20], [4, 4, 6, 4, 4])
    return A(0.8, True, bones)


def _walk_lancier():
    t = _times(0.85, 5)
    bones, chest, _ = _walk_common(t, 22, bob=0.3, heavy=True)
    ar = [12, 2, -8, 2, 12]; fr = [20, 16, 24, 18, 20]
    al = [-12, 0, 12, 2, -12]; fl = [20, 18, 24, 20, 20]
    bones["arm_r"] = _bone(t, ar, [0] * 5, [5] * 5)
    bones["forearm_r"] = _bone(t, fr)
    bones["arm_l"] = _bone(t, al, [0] * 5, [-5] * 5)
    bones["forearm_l"] = _bone(t, fl)
    bones["weapon"] = _comp_bone(bones, "weapon", t, [-6, -3, -6, -9, -6])
    return A(0.85, True, bones)


def _walk_archer():
    t = _times(0.8, 5)
    bones, chest, _ = _walk_common(t, 22)
    al = [20, 26, 20, 26, 20]; alry = [4] * 5; alrz = [-5] * 5
    fl = [38, 44, 38, 44, 38]; flry = [2] * 5
    ar = [16, 4, -16, -4, 16]; fr = [24, 20, 28, 22, 24]
    bones["arm_l"] = _bone(t, al, alry, alrz)
    bones["forearm_l"] = _bone(t, fl, flry)
    bones["arm_r"] = _bone(t, ar, [0] * 5, [5] * 5)
    bones["forearm_r"] = _bone(t, fr)
    bones["bow"] = _comp_bone(bones, "bow", t, [2, 4, 2, 4, 2])
    bones["arrow"] = B(scale=[(0.0, [0, 0, 0]), (0.8, [0, 0, 0])])
    bones["quiver"] = B(rot=_rot(t, [2, -2, 2, -2, 2], [0, 2, 0, -2, 0], [0, 1, 0, -1, 0]))
    return A(0.8, True, bones)


def _walk_general():
    t = _times(0.95, 5)
    bones, chest, _ = _walk_common(t, 18, bob=0.35, heavy=True)
    ar = [14, 10, 14, 18, 14]; fr = [32, 28, 30, 36, 32]
    al = [10, 18, 10, 2, 10]; fl = [24, 28, 24, 20, 24]
    bones["arm_r"] = _bone(t, ar, [0] * 5, [6] * 5)
    bones["forearm_r"] = _bone(t, fr)
    bones["arm_l"] = _bone(t, al, [0] * 5, [-6] * 5)
    bones["forearm_l"] = _bone(t, fl)
    bones["weapon"] = _comp_bone(bones, "weapon", t, [-30, -26, -30, -34, -30], [6, 4, 8, 4, 6])
    bones["cape"] = B(rot=_rot(t, [-12, -18, -12, -18, -12], [0, 4, 0, -4, 0], [0, 2, 0, -2, 0]))
    bones["cape_lower"] = B(rot=_rot(t, [-20, -30, -20, -30, -20], [0, 7, 0, -7, 0], [0, 2, 0, -2, 0]))
    return A(0.95, True, bones)


def _walk_mini():
    t = _times(0.6, 5)
    bones, chest, _ = _walk_common(t, 26, bob=0.18)
    al = [74, 78, 74, 78, 74]; ar = [74, 78, 74, 78, 74]
    fl = [-50, -54, -50, -54, -50]; fr = [-50, -54, -50, -54, -50]
    bones["arm_l"] = _bone(t, al, [0] * 5, [6] * 5)
    bones["forearm_l"] = _bone(t, fl)
    bones["arm_r"] = _bone(t, ar, [0] * 5, [-6] * 5)
    bones["forearm_r"] = _bone(t, fr)
    bones["barrel"] = B(rot=_rot(t, [0] * 5, [3, 0, -3, 0, 3], [2, -2, 2, -2, 2]),
                        scale=[(t[1], [1, 1, 1]), (t[2], [1.02, 1.03, 1.02]), (t[3], [1, 1, 1]), (t[4], [1.02, 1.03, 1.02])])
    return A(0.6, True, bones)


# ---------------------------------------------------------------------------
# Attaques distinctes
# ---------------------------------------------------------------------------
def _attack_normal():
    """Taille rapide en diagonale : lame levée à droite, fend vers la gauche."""
    L = 0.62
    t = [0.0, 0.18, 0.35, 0.48, 0.62]
    crx = [-2, 6, -14, -10, -2]; cry = [0, 26, -26, -18, 0]; crz = [0, 4, -4, -2, 0]
    hrx = [2, -3, 7, 5, 2]; hry = [0, -18, 16, 11, 0]
    ar_r = [10, -15, 80, 45, 10]; ar_ry = [0, 0, 0, 0, 0]; ar_rz = [5, -40, 4, 4, 5]
    fr_r = [22, 90, 18, 30, 22]
    ar_l = [8, 12, 18, 14, 8]; ar_l_ry = [0, 0, 0, 0, 0]; ar_l_rz = [-5, -8, -10, -8, -5]
    fr_l = [18, 25, 20, 22, 18]
    bones = {
        "body": B(pos=[(t[i], [0, [0, 0.15, -0.35, -0.2, 0][i], [0, 0.05, -0.12, -0.08, 0][i]])
                       for i in range(5)]),
        "chest": B(rot=_rot(t, crx, cry, crz)),
        "head": B(rot=_rot(t, hrx, hry)),
        "arm_r": _bone(t, ar_r, ar_ry, ar_rz),
        "forearm_r": _bone(t, fr_r),
        "arm_l": _bone(t, ar_l, ar_l_ry, ar_l_rz),
        "forearm_l": _bone(t, fr_l),
        "leg_l": B(rot=_rot(t, [0, -4, 8, 5, 0] if False else [0, -4, 8, 5, 0], [0] * 5, [-3] * 5)),
        "shin_l": B(rot=_rot(t, [0, -2, -10, -8, 0])),
        "foot_l": B(rot=_rot(t, [0, 0, 2, 2, 0])),
        "leg_r": B(rot=_rot(t, [0, 4, -8, -5, 0], [0] * 5, [3] * 5)),
        "shin_r": B(rot=_rot(t, [0, -2, -6, -4, 0])),
        "foot_r": B(rot=_rot(t, [0, 0, 10, 6, 0])),
        "cloth_front": B(rot=_rot(t, [2, 5, 6, 4, 2], [0] * 5, [1] * 5)),
        "cloth_back": B(rot=_rot(t, [-2, -8, 10, 5, -2], [0] * 5, [-1] * 5)),
    }
    bones["weapon"] = _comp_bone(bones, "weapon", t,
                                 [-20, 35, -125, -145, -20], [8, 0, 0, 0, 8], [0, 40, 35, 45, 0])
    return A(L, False, bones)


def _attack_lieutenant():
    """Coup de bouclier : pavois ramené puis poussé droit devant, épaules dedans."""
    L = 0.65
    t = [0.0, 0.16, 0.32, 0.46, 0.65]
    crx = [-2, 4, -16, -12, -2]; cry = [0, -16, 22, 16, 0]; crz = [0, -2, 3, 2, 0]
    al = [22, 16, 72, 60, 22]; al_ry = [8, 8, 0, 4, 8]; al_rz = [-6, -6, -8, -8, -6]
    fl = [54, 58, 14, 20, 54]; fl_ry = [4, 4, 0, 2, 4]
    ar = [10, 18, 28, 20, 10]; ar_ry = [0] * 5; ar_rz = [5, 12, 8, 6, 5]
    fr = [22, 26, 32, 24, 22]
    bones = {
        "body": B(pos=[(t[i], [0, [0, 0.25, -0.75, -0.5, 0][i], [0, 0.05, -0.2, -0.12, 0][i]])
                       for i in range(5)]),
        "chest": B(rot=_rot(t, crx, cry, crz)),
        "head": B(rot=_rot(t, [2, 0, 4, 2, 2], [0, 10, -12, -8, 0])),
        "arm_l": _bone(t, al, al_ry, al_rz),
        "forearm_l": _bone(t, fl, fl_ry),
        "arm_r": _bone(t, ar, ar_ry, ar_rz),
        "forearm_r": _bone(t, fr),
        "leg_l": B(rot=_rot(t, [0, -6, 26, 18, 0], [0] * 5, [-3] * 5)),
        "shin_l": B(rot=_rot(t, [0, -2, -20, -14, 0])),
        "foot_l": B(rot=_rot(t, [0, 2, 4, 2, 0])),
        "leg_r": B(rot=_rot(t, [0, 6, -20, -14, 0], [0] * 5, [3] * 5)),
        "shin_r": B(rot=_rot(t, [0, -2, -6, -4, 0])),
        "foot_r": B(rot=_rot(t, [0, 0, 16, 10, 0])),
        "cloth_front": B(rot=_rot(t, [2, 4, 4, 3, 2], [0] * 5, [1] * 5)),
        "cloth_back": B(rot=_rot(t, [-2, -8, 10, 5, -2], [0] * 5, [-1] * 5)),
    }
    bones["shield"] = _comp_bone(bones, "shield", t, [-2, -4, -10, -6, -2])
    bones["weapon"] = _comp_bone(bones, "weapon", t, [-20, -16, -14, -14, -20], [8] * 5)
    return A(L, False, bones)


def _parry_lieutenant():
    """Parade : le pavois monte se planter au centre devant, corps derrière."""
    L = 0.42
    t = [0.0, 0.12, 0.24, 0.42]
    crx = [-2, 4, 2, -2]; cry = [0, -6, -2, 0]; crz = [0, 2, 1, 0]
    al = [22, 56, 62, 22]; al_ry = [8, 18, 20, 8]; al_rz = [-6, -10, -10, -6]
    fl = [54, 32, 28, 54]; fl_ry = [4, 4, 4, 4]
    ar = [10, 6, 8, 10]; ar_ry = [0] * 4; ar_rz = [5, 8, 6, 5]
    fr = [22, 28, 26, 22]
    bones = {
        "body": B(pos=[(0, [0, 0, 0]), (0.12, [0, 0.15, -0.08]), (0.24, [0, 0.08, -0.05]),
                       (0.42, [0, 0, 0])]),
        "chest": B(rot=_rot(t, crx, cry, crz)),
        "head": B(rot=_rot(t, [2, -2, 0, 2], [0, 4, 2, 0])),
        "arm_l": _bone(t, al, al_ry, al_rz),
        "forearm_l": _bone(t, fl, fl_ry),
        "arm_r": _bone(t, ar, ar_ry, ar_rz),
        "forearm_r": _bone(t, fr),
        "leg_l": B(rot=_rot(t, [0, -4, -4, 0], [0] * 4, [-4] * 4)),
        "shin_l": B(rot=_rot(t, [0, -4, -4, -2])),
        "foot_l": B(rot=_rot(t, [0, 2, 2, 0])),
        "leg_r": B(rot=_rot(t, [0, -4, -4, 0], [0] * 4, [4] * 4)),
        "shin_r": B(rot=_rot(t, [0, -4, -4, -2])),
        "foot_r": B(rot=_rot(t, [0, 2, 2, 0])),
        "cloth_front": B(rot=_rot(t, [2, 4, 2, 2], [0] * 4, [1] * 4)),
        "cloth_back": B(rot=_rot(t, [-2, -5, -3, -2], [0] * 4, [-1] * 4)),
    }
    bones["shield"] = _comp_bone(bones, "shield", t, [-2, 10, 6, -2])
    bones["weapon"] = _comp_bone(bones, "weapon", t, [-20, -22, -20, -20], [8] * 4)
    return A(L, False, bones)


def _disarm_lieutenant():
    """Bouclier et épée écartés puis rabattus le long du corps (garde basse)."""
    L = 0.65
    t = [0.0, 0.16, 0.36, 0.65]
    crx = [-2, 10, 6, 4]; cry = [0, 12, 4, 0]; crz = [0, 3, 1, 0]
    al = [22, -18, 14, 6]; al_ry = [8, 0, 4, 0]; al_rz = [-6, 28, 22, 18]
    fl = [54, 20, 14, 12]; fl_ry = [4, 0, 0, 0]
    ar = [10, -24, 18, 4]; ar_ry = [0, 0, 0, 0]; ar_rz = [5, -32, -24, -18]
    fr = [22, 16, 12, 10]
    bones = {
        "body": B(pos=[(0, [0, 0, 0]), (0.16, [0, 0.35, 0.05]), (0.36, [0, 0.2, -0.1]),
                       (0.65, [0, 0, -0.15])]),
        "chest": B(rot=_rot(t, crx, cry, crz)),
        "head": B(rot=_rot(t, [2, -6, 4, 8], [0, 8, 2, 0])),
        "arm_l": _bone(t, al, al_ry, al_rz),
        "forearm_l": _bone(t, fl, fl_ry),
        "arm_r": _bone(t, ar, ar_ry, ar_rz),
        "forearm_r": _bone(t, fr),
        "leg_l": B(rot=_rot(t, [0, -8, 4, 0], [0] * 4, [-3] * 4)),
        "shin_l": B(rot=_rot(t, [0, -4, 0, 0])),
        "foot_l": B(rot=_rot(t, [0, 0, 0, 0])),
        "leg_r": B(rot=_rot(t, [0, 8, -4, 0], [0] * 4, [3] * 4)),
        "shin_r": B(rot=_rot(t, [0, -4, 0, 0])),
        "foot_r": B(rot=_rot(t, [0, 0, 0, 0])),
        "cloth_front": B(rot=_rot(t, [2, 8, 4, 2], [0] * 4, [1] * 4)),
        "cloth_back": B(rot=_rot(t, [-2, -8, -4, -2], [0] * 4, [-1] * 4)),
    }
    bones["shield"] = _comp_bone(bones, "shield", t,
                                 [-2, -25, -10, -4], [-8, -35, -14, -10], [-4, -15, -8, -6])
    bones["weapon"] = _comp_bone(bones, "weapon", t,
                                 [-20, 25, -95, -130], [8, 4, 0, 0], [0, -45, -22, -12])
    return A(L, False, bones)


def _disarmed_lieutenant():
    t = [0.0, 0.6, 1.2]
    bones = {
        "body": B(pos=[(0, [0, -0.15, 0]), (0.6, [0, -0.2, 0]), (1.2, [0, -0.15, 0])]),
        "chest": B(rot=_rot(t, [4, 6, 4], [0, 2, 0], [0, 1, 0])),
        "head": B(rot=_rot(t, [8, 10, 8], [0, 1, 0])),
        "arm_l": _bone(t, [6, 8, 6], [0, 0, 0], [18, 20, 18]),
        "forearm_l": _bone(t, [12, 14, 12]),
        "arm_r": _bone(t, [4, 6, 4], [0, 0, 0], [-18, -20, -18]),
        "forearm_r": _bone(t, [10, 12, 10]),
        "leg_l": B(rot=_rot(t, [0] * 3, [0] * 3, [-3] * 3)),
        "leg_r": B(rot=_rot(t, [0] * 3, [0] * 3, [3] * 3)),
        "cloth_front": B(rot=_rot(t, [3, 5, 3], [0] * 3, [1] * 3)),
        "cloth_back": B(rot=_rot(t, [-3, -5, -3], [0] * 3, [-1] * 3)),
    }
    bones["shield"] = _comp_bone(bones, "shield", t,
                                 [-4, -3, -4], [-10, -12, -10], [-6, -8, -6])
    bones["weapon"] = _comp_bone(bones, "weapon", t,
                                 [-130, -127, -130], [0, 0, 0], [-12, -14, -12])
    return A(1.2, True, bones)


def _thrust_lancier():
    """Estoc à deux mains : fente jambe gauche devant, droite tendue derrière."""
    L = 0.65
    t = [0.0, 0.18, 0.38, 0.50, 0.65]
    crx = [-2, 6, -18, -12, -2]; cry = [0, -14, 10, 6, 0]; crz = [0] * 5
    ar = [6, -25, 76, 64, 6]; ar_ry = [5, -10, -24, -18, 5]; ar_rz = [5, 8, 2, 4, 5]
    fr = [16, 72, 22, 26, 16]
    al = [8, 18, 86, 74, 8]; al_ry = [-5, 4, 8, 10, -5]; al_rz = [-5, -8, -6, -6, -5]
    fl = [18, 62, 4, 12, 18]
    bones = {
        "body": B(pos=[(t[i], [0, [0, 0.25, -0.8, -0.55, 0][i], [0, 0.0, -0.45, -0.35, 0][i]])
                       for i in range(5)]),
        "chest": B(rot=_rot(t, crx, cry, crz)),
        "head": B(rot=_rot(t, [2, 0, 6, 4, 2], [0, 10, -6, -4, 0])),
        "arm_r": _bone(t, ar, ar_ry, ar_rz),
        "forearm_r": _bone(t, fr),
        "arm_l": _bone(t, al, al_ry, al_rz),
        "forearm_l": _bone(t, fl),
        "leg_l": B(rot=_rot(t, [0, -6, 28, 22, 0], [0] * 5, [-4] * 5)),
        "shin_l": B(rot=_rot(t, [0, -8, -32, -26, 0])),
        "foot_l": B(rot=_rot(t, [0, 4, 4, 4, 0])),
        "leg_r": B(rot=_rot(t, [0, 8, -24, -18, 0], [0] * 5, [4] * 5)),
        "shin_r": B(rot=_rot(t, [0, -4, -8, -6, 0])),
        "foot_r": B(rot=_rot(t, [0, 0, 26, 20, 0])),
        "cloth_front": B(rot=_rot(t, [2, 4, 4, 3, 2], [0] * 5, [1] * 5)),
        "cloth_back": B(rot=_rot(t, [-2, -8, 10, 6, -2], [0] * 5, [-1] * 5)),
    }
    bones["weapon"] = _comp_bone(bones, "weapon", t,
                                 [-6, 10, -88, -86, -6])
    return A(L, False, bones)


def _shoot_archer():
    """Tir : main droite au carquois, flèche portée à l'arc centré devant,
    encoche, bande la corde jusqu'au menton puis lâche."""
    L = 0.8
    t = [0.0, 0.14, 0.26, 0.38, 0.48, 0.58, 0.70, 0.80]
    crx = [-2, 2, 0, -4, -4, -4, -2, -2]
    cry = [0, -10, -6, -4, -4, -4, -2, 0]
    crz = [0] * 8
    hrx = [2, 0, 0, 0, 0, 0, 1, 2]
    hry = [0, 10, 6, 4, 4, 4, 2, 0]
    al = [10, 30, 58, 88, 88, 88, 82, 10]
    al_ry = [4, -2, -10, -16, -16, -16, -14, 4]
    al_rz = [-5, -3, -1, 0, 0, 0, 0, -5]
    fl = [22, 18, 10, 0, 0, 0, 4, 22]
    fl_ry = [2, 1, 0, 0, 0, 0, 0, 2]
    ar = [10, -190, 85, 90, 50, 50, 45, 10]
    ar_ry = [0, 20, -10, 25, 50, 50, 30, 0]
    ar_rz = [5, 20, 20, 30, 10, 10, 10, 5]
    fr = [18, 120, 100, 25, 100, 100, 150, 18]
    bones = {
        "body": B(pos=[(0.0, [0, 0, 0]), (0.14, [0, 0, 0]), (0.26, [0, 0, 0]), (0.38, [0, 0, 0]),
                       (0.48, [0, 0, 0]), (0.58, [0, 0, 0]), (0.70, [0, 0, 0]), (0.8, [0, 0, 0])]),
        "chest": B(rot=_rot(t, crx, cry, crz)),
        "head": B(rot=_rot(t, hrx, hry)),
        "arm_l": _bone(t, al, al_ry, al_rz),
        "forearm_l": _bone(t, fl, fl_ry),
        "arm_r": _bone(t, ar, ar_ry, ar_rz),
        "forearm_r": _bone(t, fr),
        "leg_l": B(rot=_rot(t, [0, 0, -2, -3, -3, -3, -2, 0], [0] * 8, [-6, -6, -7, -8, -8, -8, -6, -6])),
        "shin_l": B(rot=_rot(t, [0, 0, 2, 4, 4, 4, 2, 0])),
        "foot_l": B(rot=_rot(t, [0] * 8)),
        "leg_r": B(rot=_rot(t, [0, 0, 2, 3, 3, 3, 2, 0], [0] * 8, [6, 6, 7, 8, 8, 8, 6, 6])),
        "shin_r": B(rot=_rot(t, [0, 0, 2, 4, 4, 4, 2, 0])),
        "foot_r": B(rot=_rot(t, [0] * 8)),
        "cloth_front": B(rot=_rot(t, [1, 1, 2, 1, 2, 1, 2, 1], [0] * 8, [1] * 8)),
        "cloth_back": B(rot=_rot(t, [-1, -2, -4, -5, -4, -5, -3, -1], [0] * 8, [-1] * 8)),
        "quiver": B(rot=_rot(t, [1, 2, -2, -4, -3, -4, 3, 1], [0, -1, 1, 2, 2, 2, -1, 0])),
    }
    bones["bow"] = _comp_bone(bones, "bow", t, [4, 2, 0, 0, 0, 0, -2, 4])
    bones["arrow"] = _place_arrow(bones, t, [0, -90, 20, 0, 0, 0, 0, 0])
    bones["arrow"]["scale"] = [(0.0, [0, 0, 0]), (0.10, [0, 0, 0]), (0.14, [1, 1, 1]),
                               (0.68, [1, 1, 1]), (0.70, [0, 0, 0]), (0.80, [0, 0, 0])]
    return A(L, False, bones)


def _smash_general():
    """Fendoir vertical lourd : grand espadon levé puis abattu devant."""
    L = 0.85
    t = [0.0, 0.24, 0.44, 0.58, 0.85]
    crx = [-2, 10, -22, -16, -2]; cry = [0, 16, -14, -10, 0]; crz = [0, 3, -3, -2, 0]
    ar = [14, 150, 58, 40, 14]; ar_ry = [6, 0, 0, 0, 6]; ar_rz = [6, 8, 4, 4, 6]
    fr = [30, 10, 24, 28, 30]
    al = [10, 26, 20, 16, 10]; al_ry = [0] * 5; al_rz = [-6, -20, -24, -18, -6]
    fl = [24, 34, 28, 26, 24]
    bones = {
        "body": B(pos=[(t[i], [0, [0, 0.2, -0.4, -0.25, 0][i], [0, 0.12, -0.35, -0.2, 0][i]])
                       for i in range(5)]),
        "chest": B(rot=_rot(t, crx, cry, crz)),
        "head": B(rot=_rot(t, [2, -4, 8, 5, 2], [0, -12, 10, 6, 0])),
        "arm_r": _bone(t, ar, ar_ry, ar_rz),
        "forearm_r": _bone(t, fr),
        "arm_l": _bone(t, al, al_ry, al_rz),
        "forearm_l": _bone(t, fl),
        "leg_l": B(rot=_rot(t, [0, -6, 20, 14, 0], [0] * 5, [-4] * 5)),
        "shin_l": B(rot=_rot(t, [0, -4, -16, -12, 0])),
        "foot_l": B(rot=_rot(t, [0, 2, 4, 4, 2])),
        "leg_r": B(rot=_rot(t, [0, 6, -16, -12, 0], [0] * 5, [4] * 5)),
        "shin_r": B(rot=_rot(t, [0, -2, -8, -6, 0])),
        "foot_r": B(rot=_rot(t, [0, 0, 18, 12, 0])),
        "cloth_front": B(rot=_rot(t, [2, 5, 2, 2, 2], [0] * 5, [1] * 5)),
        "cloth_back": B(rot=_rot(t, [-2, -10, 10, 4, -2], [0] * 5, [-1] * 5)),
        "cape": B(rot=_rot(t, [-4, -14, -28, -18, -4], [0, 4, -3, -2, 0], [0, 2, -2, -1, 0])),
        "cape_lower": B(rot=_rot(t, [-6, -22, -42, -28, -6], [0, 6, -5, -3, 0], [0, 3, -3, -2, 0])),
    }
    bones["weapon"] = _comp_bone(bones, "weapon", t,
                                 [-28, 25, -118, -130, -28], [8, 0, 0, 0, 8], [0, 25, 10, 15, 0])
    return A(L, False, bones)


def _slam_general():
    """Écrasement à deux mains : montée bras levés puis impact au sol devant."""
    L = 1.0
    t = [0.0, 0.26, 0.52, 0.68, 1.0]
    crx = [-2, 14, -34, -24, -2]; cry = [0] * 5; crz = [0] * 5
    al = [10, 150, 70, 60, 10]; al_ry = [0, 20, 30, 24, 0]; al_rz = [-6, 40, -10, -8, -6]
    fl = [24, 0, 5, 12, 24]
    ar = [14, 152, 66, 58, 14]; ar_ry = [0] * 5; ar_rz = [6, 8, -4, -4, 6]
    fr = [30, -12, 18, 24, 30]
    bones = {
        "body": B(pos=[(t[i], [0, [0, 1.0, -0.55, -0.4, 0][i], [0, 0.1, -0.15, 0, 0][i]])
                       for i in range(5)]),
        "chest": B(rot=_rot(t, crx, cry, crz)),
        "head": B(rot=_rot(t, [2, 10, -12, -6, 2])),
        "arm_l": _bone(t, al, al_ry, al_rz),
        "forearm_l": _bone(t, fl),
        "arm_r": _bone(t, ar, ar_ry, ar_rz),
        "forearm_r": _bone(t, fr),
        "leg_l": B(rot=_rot(t, [0, 6, 18, 12, 0], [0] * 5, [-4] * 5)),
        "shin_l": B(rot=_rot(t, [0, -10, -26, -18, 0])),
        "foot_l": B(rot=_rot(t, [0, 4, 14, 8, 0])),
        "leg_r": B(rot=_rot(t, [0, 6, 18, 12, 0], [0] * 5, [4] * 5)),
        "shin_r": B(rot=_rot(t, [0, -10, -26, -18, 0])),
        "foot_r": B(rot=_rot(t, [0, 4, 14, 8, 0])),
        "cloth_front": B(rot=_rot(t, [2, -2, 4, 3, 2], [0] * 5, [1] * 5)),
        "cloth_back": B(rot=_rot(t, [-2, 6, -12, -6, -2], [0] * 5, [-1] * 5)),
        "cape": B(rot=_rot(t, [-4, -18, -34, -20, -4], [0, 3, 0, -2, 0], [0, 1, -1, -1, 0])),
        "cape_lower": B(rot=_rot(t, [-6, -28, -48, -32, -6], [0, 5, 0, -3, 0], [0, 2, -2, -1, 0])),
    }
    bones["weapon"] = _comp_bone(bones, "weapon", t,
                                 [-28, 20, -112, -118, -28], [8, 0, 0, 0, 8], [0, 5, 0, 0, 0])
    return A(L, False, bones)


def _sweep_general():
    """Grand balayage horizontal : lame parties à droite puis fauchant à gauche."""
    L = 0.8
    t = [0.0, 0.22, 0.40, 0.54, 0.8]
    crx = [-2, 4, -12, -8, -2]; cry = [0, 28, -28, -20, 0]; crz = [0, 3, -3, -2, 0]
    ar = [14, 35, 78, 60, 14]; ar_ry = [6, 0, 0, 0, 6]; ar_rz = [6, 22, 4, 4, 6]
    fr = [30, 50, 18, 24, 30]
    al = [10, 26, 18, 16, 10]; al_ry = [0] * 5; al_rz = [-6, -24, -20, -14, -6]
    fl = [24, 32, 26, 24, 24]
    bones = {
        "body": B(pos=[(t[i], [0, [0, 0.1, -0.25, -0.15, 0][i], [0, 0.15, -0.3, -0.2, 0][i]])
                       for i in range(5)]),
        "chest": B(rot=_rot(t, crx, cry, crz)),
        "head": B(rot=_rot(t, [2] * 5, [0, -20, 20, 14, 0])),
        "arm_r": _bone(t, ar, ar_ry, ar_rz),
        "forearm_r": _bone(t, fr),
        "arm_l": _bone(t, al, al_ry, al_rz),
        "forearm_l": _bone(t, fl),
        "leg_l": B(rot=_rot(t, [0, -4, 10, 6, 0], [0] * 5, [-6, -8, -12, -10, -6])),
        "shin_l": B(rot=_rot(t, [0, -4, -12, -8, 0])),
        "foot_l": B(rot=_rot(t, [0, 2, 8, 6, 0], [0] * 5, [4, 5, 6, 5, 4])),
        "leg_r": B(rot=_rot(t, [0, 4, -6, -4, 0], [0] * 5, [6, 10, 14, 12, 6])),
        "shin_r": B(rot=_rot(t, [0, -4, -8, -6, 0])),
        "foot_r": B(rot=_rot(t, [0, 2, 8, 6, 0], [0] * 5, [-4, -5, -6, -5, -4])),
        "cloth_front": B(rot=_rot(t, [2, 5, 2, 2, 2], [0] * 5, [1] * 5)),
        "cloth_back": B(rot=_rot(t, [-2, -10, 12, 5, -2], [0] * 5, [-1] * 5)),
        "cape": B(rot=_rot(t, [-4, -14, -22, -16, -4], [0, -12, 18, 10, 0], [0, 2, -2, -1, 0])),
        "cape_lower": B(rot=_rot(t, [-6, -20, -34, -24, -6], [0, -20, 30, 18, 0], [0, 3, -3, -2, 0])),
    }
    bones["weapon"] = _comp_bone(bones, "weapon", t,
                                 [-28, -88, -88, -86, -28], [8, 85, -55, -95, 8], [0, 0, 0, 0, 0])
    return A(L, False, bones)


def _fuse_mini():
    t = [0.0, 0.125, 0.25, 0.375, 0.5]
    bones = {
        "body": B(pos=[(0, [0, 0, 0]), (0.125, [0.35, 0.15, 0]), (0.25, [-0.35, 0.1, 0]),
                       (0.375, [0.3, 0.15, 0]), (0.5, [-0.2, 0.1, 0])]),
        "chest": B(rot=_rot(t, [-3, -8, -8, -8, -6], [0, 8, -8, 8, -4], [0, 5, -5, 5, -2])),
        "head": B(rot=_rot(t, [3, 8, 8, 8, 6], [0] * 5, [0, 10, -10, 10, -6])),
        "arm_l": B(rot=_rot(t, [76, 80, 80, 80, 78], [0] * 5, [6, 10, 6, 10, 6])),
        "forearm_l": B(rot=_rot(t, [-52, -46, -46, -46, -52])),
        "arm_r": B(rot=_rot(t, [76, 80, 80, 80, 78], [0] * 5, [-6, -10, -6, -10, -6])),
        "forearm_r": B(rot=_rot(t, [-52, -46, -46, -46, -52])),
        "barrel": B(rot=_rot(t, [0, 4, -4, 4, 0], [0, 10, -10, 8, -4], [0, 4, -4, 4, -2]),
                    scale=[(0, [1, 1, 1]), (0.2, [1.08, 1.05, 1.08]), (0.35, [1.16, 1.1, 1.16]),
                           (0.5, [1.28, 1.18, 1.28])]),
    }
    return A(0.5, False, bones)


def _death_skeleton(weapon=False, shield=False, bow=False, cape=False, mini=False):
    L = 0.9 if not mini else 0.8
    t = [0.0, 0.22, 0.52, L]
    crx = [-2, 10, 38, 55]; cry = [0, 4, 8, 10]; crz = [0, 4, 10, 16]
    ar_r = [10, 24, 44, 58]; ar_ry = [0, 6, 10, 14]; ar_rz = [5, 12, 18, 22]
    fr_r = [22, 30, 20, 12]
    ar_l = [8, 22, 40, 54]; ar_ry = [0, -6, -10, -14]; ar_rz = [-5, -12, -18, -22]
    fr_l = [18, 28, 20, 12]
    bones = {
        "body": B(pos=[(0, [0, 0, 0]), (t[1], [0, -0.2, 0.1]), (t[2], [0, -1.0, 0.3]), (t[3], [0, -1.8, 0.4])]),
        "chest": B(rot=_rot(t, crx, cry, crz)),
        "head": B(rot=_rot(t, [2, -6, 24, 38], [0, 4, 8, 12], [0, 4, 10, 16])),
        "arm_l": _bone(t, ar_l, ar_ry, ar_rz),
        "forearm_l": _bone(t, fr_l),
        "arm_r": _bone(t, ar_r, ar_ry, ar_rz),
        "forearm_r": _bone(t, fr_r),
        "leg_l": B(rot=_rot(t, [0, 10, 20, 28], [0] * 4, [-2, -6, -10, -12])),
        "shin_l": B(rot=_rot(t, [0, -12, -28, -40])),
        "foot_l": B(rot=_rot(t, [0, 4, 10, 12])),
        "leg_r": B(rot=_rot(t, [0, 6, 16, 24], [0] * 4, [2, 6, 10, 12])),
        "shin_r": B(rot=_rot(t, [0, -10, -24, -36])),
        "foot_r": B(rot=_rot(t, [0, 4, 10, 12])),
    }
    if not mini:
        bones["cloth_front"] = B(rot=_rot(t, [2, 8, 12, 16], [0] * 4, [1] * 4))
        bones["cloth_back"] = B(rot=_rot(t, [-2, -8, -14, -18], [0] * 4, [-1] * 4))
    if weapon:
        bones["weapon"] = _comp_bone(bones, "weapon", t, [-20, 12, -55, -118], [5, 10, 8, 6], [0, 0, -4, -6])
    if shield:
        bones["shield"] = _comp_bone(bones, "shield", t, [0, 15, 35, 55], [0, 6, 8, 10], [0, 0, -4, -6])
    if bow:
        bones["bow"] = _comp_bone(bones, "bow", t, [4, 20, 45, 70])
        bones["arrow"] = B(scale=[(0.0, [0, 0, 0]), (L, [0, 0, 0])])
    if cape:
        bones["cape"] = B(rot=_rot(t, [-4, -18, -30, -38], [0, 4, 8, 10], [0, 2, 4, 5]))
        bones["cape_lower"] = B(rot=_rot(t, [-6, -28, -46, -56], [0, 6, 12, 14], [0, 2, 4, 6]))
    if mini:
        bones["barrel"] = B(rot=_rot(t, [0, 10, 30, 50], [0, 4, 8, 10], [0, 3, 6, 8]),
                            scale=[(0, [1, 1, 1]), (t[2], [0.95, 0.95, 0.95]), (t[3], [0.9, 0.9, 0.9])])
    return A(L, False, bones)


def squelette_animations():
    return {
        "idle": _idle_normal(), "walk": _walk_normal(),
        "attack": _attack_normal(), "death": _death_skeleton(weapon=True),
    }


def lieutenant_animations():
    return {
        "idle": _idle_lt(), "walk": _walk_lieutenant(),
        "attack": _attack_lieutenant(), "parry": _parry_lieutenant(),
        "disarm": _disarm_lieutenant(), "disarmed": _disarmed_lieutenant(),
        "death": _death_skeleton(weapon=True, shield=True),
    }


def lancier_animations():
    return {
        "idle": _idle_lancier(), "walk": _walk_lancier(),
        "thrust": _thrust_lancier(), "death": _death_skeleton(weapon=True),
    }


def archer_animations():
    return {
        "idle": _idle_archer(), "walk": _walk_archer(),
        "shoot": _shoot_archer(), "death": _death_skeleton(bow=True),
    }


def mini_animations():
    return {
        "idle": _idle_mini(), "walk": _walk_mini(),
        "fuse": _fuse_mini(), "death": _death_skeleton(mini=True),
    }


def general_animations():
    return {
        "idle": _idle_general(), "walk": _walk_general(),
        "smash": _smash_general(), "slam": _slam_general(), "sweep": _sweep_general(),
        "death": _death_skeleton(weapon=True, cape=True),
    }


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
