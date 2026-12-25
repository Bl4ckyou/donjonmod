"""Animations Blockbench/GeckoLib du Terrifieur (repère éditeur Blockbench).

Le spectre flotte sans jambes : `body` porte l'ensemble, `chest`/`head`/`jaw`
donnent la posture voûtée et l'ouverture de la bouche, le bras gauche (libre)
se lève pour arracher l'âme, tandis que le bras droit garde la fourche basse
et traînante. Les pans `tail_*` et `wisp_*` ondulent comme de la bure prise
dans un courant d'air glacial.

  idle  : flottement lent, tête qui balaie le couloir, robe et brume au vent ;
  fly   : glissement penché, longs lambeaux et brume traînant derrière ;
  drain : tête projetée vers le joueur, mâchoire ouverte, main gauche levée
          et doigts crochus, robe qui s'écarte en spirale ;
  death : effondrement et dissolution du spectre dans le sol.
"""
from __future__ import annotations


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


def _idle():
    t = [0.0, 0.8, 1.6, 2.4, 3.2]
    bones = {
        "body": B(pos=_pos(t, ys=[0.0, 0.30, 0.0, -0.25, 0.0]),
                  rot=_rot(t, [0.6, 0.0, -0.6, 0.0, 0.6], [0.0, 0.5, 0.0, -0.5, 0.0],
                           [0.0, 0.5, 0.0, -0.5, 0.0])),
        "chest": B(rot=_rot(t, [0.8, -0.4, 0.8, -0.4, 0.8], [0, 1.0, 0, -1.0, 0],
                            [-0.6, 0.4, 0.6, -0.4, -0.6]),
                   scale=[(0.0, [1, 1, 1]), (0.8, [1.015, 1.01, 1.015]), (1.6, [1, 1, 1]),
                          (2.4, [1.015, 1.01, 1.015]), (3.2, [1, 1, 1])]),
        "head": B(rot=_rot(t, [-3.0, -1.0, -3.0, -1.0, -3.0],
                           [-14.0, 0.0, 14.0, 0.0, -14.0],
                           [2.0, -1.5, -2.0, 1.5, 2.0])),
        "jaw": B(rot=_rot(t, [-1.5, -4.0, -1.5, -4.0, -1.5])),
        "arm_l": B(rot=_rot(t, [4.0, 9.0, 4.0, 0.0, 4.0], [0, 2, 0, -2, 0],
                            [-6.0, -10.0, -6.0, -3.0, -6.0])),
        "forearm_l": B(rot=_rot(t, [16.0, 22.0, 16.0, 11.0, 16.0])),
        "hand_l": B(rot=_rot(t, [-5.0, 3.0, -5.0, 3.0, -5.0], [0, 4, 0, -4, 0])),
        "tail_front": B(rot=_rot(t, [6.0, 11.0, 6.0, 2.0, 6.0], [0, 3, 0, -3, 0],
                                 [0.0, 1.2, 0.0, -1.2, 0.0])),
        "tail_back": B(rot=_rot(t, [-7.0, -12.0, -7.0, -3.0, -7.0], [0, -3, 0, 3, 0],
                                [0.0, -1.4, 0.0, 1.4, 0.0])),
        "tail_l": B(rot=_rot(t, [2.0, 6.0, 2.0, -1.0, 2.0], [0, 2, 0, -2, 0],
                             [4.0, 9.0, 4.0, 1.0, 4.0])),
        "tail_r": B(rot=_rot(t, [2.0, -1.0, 2.0, 6.0, 2.0], [0, -2, 0, 2, 0],
                             [-4.0, -1.0, -4.0, -9.0, -4.0])),
        "wisp_l": B(rot=_rot(t, [7.0, 14.0, 7.0, 0.0, 7.0], [0, 9, 0, -9, 0],
                             [8.0, 16.0, 8.0, 2.0, 8.0])),
        "wisp_r": B(rot=_rot(t, [7.0, 0.0, 7.0, 14.0, 7.0], [0, -9, 0, 9, 0],
                             [-8.0, -2.0, -8.0, -16.0, -8.0])),
    }
    return A(3.2, True, bones)


def _fly():
    t = [0.0, 0.6, 1.2, 1.8, 2.4]
    bones = {
        "body": B(pos=_pos(t, ys=[0.0, 0.25, 0.0, -0.20, 0.0]),
                  rot=_rot(t, [-4.0, -3.0, -4.0, -3.0, -4.0],
                           [0.0, 0.8, 0.0, -0.8, 0.0],
                           [0.0, 0.8, 0.0, -0.8, 0.0])),
        "chest": B(rot=_rot(t, [-2.0, -1.0, -2.0, -1.0, -2.0], [0, 1.2, 0, -1.2, 0]),
                   scale=[(0, [1, 1, 1]), (0.6, [1.014, 1.008, 1.014]), (1.2, [1, 1, 1]),
                          (1.8, [1.014, 1.008, 1.014]), (2.4, [1, 1, 1])]),
        "head": B(rot=_rot(t, [4.0, 5.0, 4.0, 3.0, 4.0], [-4.0, 0.0, 4.0, 0.0, -4.0])),
        "jaw": B(rot=_rot(t, [-2.0, -5.0, -2.0, -5.0, -2.0])),
        "arm_l": B(rot=_rot(t, [-4.0, -8.0, -4.0, 0.0, -4.0], [0, 2, 0, -2, 0],
                            [-9.0, -13.0, -9.0, -6.0, -9.0])),
        "forearm_l": B(rot=_rot(t, [18.0, 24.0, 18.0, 14.0, 18.0])),
        "hand_l": B(rot=_rot(t, [-6.0, 0.0, -6.0, 0.0, -6.0])),
        "tail_front": B(rot=_rot(t, [-8.0, -12.0, -8.0, -5.0, -8.0],
                                 [0, 3, 0, -3, 0], [0.0, 1.2, 0.0, -1.2, 0.0])),
        "tail_back": B(rot=_rot(t, [-14.0, -19.0, -14.0, -10.0, -14.0],
                                [0, -3, 0, 3, 0], [0.0, -1.2, 0.0, 1.2, 0.0])),
        "tail_l": B(rot=_rot(t, [-7.0, -11.0, -7.0, -4.0, -7.0], [0, 2, 0, -2, 0],
                             [7.0, 11.0, 7.0, 4.0, 7.0])),
        "tail_r": B(rot=_rot(t, [-7.0, -4.0, -7.0, -11.0, -7.0], [0, -2, 0, 2, 0],
                             [-7.0, -4.0, -7.0, -11.0, -7.0])),
        "wisp_l": B(rot=_rot(t, [-8.0, -14.0, -8.0, -3.0, -8.0], [0, 10, 0, -10, 0],
                             [9.0, 16.0, 9.0, 3.0, 9.0])),
        "wisp_r": B(rot=_rot(t, [-8.0, -3.0, -8.0, -14.0, -8.0], [0, -10, 0, 10, 0],
                             [-9.0, -3.0, -9.0, -16.0, -9.0])),
    }
    return A(2.4, True, bones)


def _drain():
    t = [0.0, 0.5, 1.0, 1.5, 2.0]
    bones = {
        "body": B(pos=_pos(t, ys=[0.10, 0.38, 0.10, 0.34, 0.10]),
                  rot=_rot(t, [-4.0, -2.0, -4.0, -2.0, -4.0], [0.0, 0.8, 0.0, -0.8, 0.0])),
        "chest": B(rot=_rot(t, [-5.0, -2.5, -5.0, -2.5, -5.0],
                            [-1.5, 0.0, 1.5, 0.0, -1.5]),
                   scale=[(0.0, [1.0, 1.0, 1.0]), (0.5, [1.05, 1.03, 1.05]), (1.0, [1.0, 1.0, 1.0]),
                          (1.5, [1.05, 1.03, 1.05]), (2.0, [1.0, 1.0, 1.0])]),
        "head": B(rot=_rot(t, [-14.0, -21.0, -14.0, -19.0, -14.0],
                           [-4.0, 0.0, 4.0, 0.0, -4.0],
                           [0.0, 1.0, 0.0, -1.0, 0.0])),
        "jaw": B(rot=_rot(t, [-14.0, -24.0, -14.0, -21.0, -14.0])),
        # La main gauche libre se lève pour agripper l'âme ; la droite garde la fourche.
        "arm_l": B(rot=_rot(t, [48.0, 58.0, 48.0, 44.0, 48.0], [0, 3, 0, -3, 0],
                            [-8.0, -12.0, -8.0, -5.0, -8.0])),
        "forearm_l": B(rot=_rot(t, [24.0, 32.0, 24.0, 20.0, 24.0], [0, -3, 0, 3, 0])),
        "hand_l": B(rot=_rot(t, [-16.0, -25.0, -16.0, -10.0, -16.0], [0, 5, 0, -5, 0])),
        "tail_front": B(rot=_rot(t, [12.0, 19.0, 12.0, 8.0, 12.0], [0, 4, 0, -4, 0],
                                 [0.0, 1.6, 0.0, -1.6, 0.0])),
        "tail_back": B(rot=_rot(t, [-15.0, -22.0, -15.0, -11.0, -15.0], [0, -4, 0, 4, 0],
                                [0.0, -1.8, 0.0, 1.8, 0.0])),
        "tail_l": B(rot=_rot(t, [5.0, 11.0, 5.0, 0.0, 5.0], [0, 3, 0, -3, 0],
                             [-11.0, -18.0, -11.0, -7.0, -11.0])),
        "tail_r": B(rot=_rot(t, [5.0, 0.0, 5.0, 11.0, 5.0], [0, -3, 0, 3, 0],
                             [11.0, 7.0, 11.0, 18.0, 11.0])),
        "wisp_l": B(rot=_rot(t, [9.0, 17.0, 9.0, 1.0, 9.0], [0, 12, 0, -12, 0],
                             [18.0, 27.0, 18.0, 10.0, 18.0])),
        "wisp_r": B(rot=_rot(t, [9.0, 1.0, 9.0, 17.0, 9.0], [0, -12, 0, 12, 0],
                             [-18.0, -10.0, -18.0, -27.0, -18.0])),
    }
    return A(2.0, True, bones)


def _death():
    t = [0.0, 0.25, 0.5, 0.75, 1.0]
    bones = {
        "body": B(pos=_pos(t, ys=[0.0, -1.0, -2.6, -4.2, -5.5]),
                  rot=_rot(t, [0.0, -7.0, -13.0, -19.0, -25.0],
                           [0.0, 2.0, 0.0, -2.0, 0.0]),
                  scale=[(0.0, [1, 1, 1]), (0.25, [1.02, 0.94, 1.02]), (0.5, [0.95, 0.82, 0.95]),
                         (0.75, [0.78, 0.58, 0.78]), (1.0, [0.45, 0.25, 0.45])]),
        "chest": B(rot=_rot(t, [0.0, -5.0, -11.0, -17.0, -23.0]),
                   scale=[(0.0, [1, 1, 1]), (0.5, [1.02, 0.92, 1.02]), (1.0, [0.85, 0.6, 0.85])]),
        "head": B(rot=_rot(t, [0.0, -9.0, -20.0, -33.0, -43.0],
                           [0.0, 4.0, 0.0, -4.0, 0.0])),
        "jaw": B(rot=_rot(t, [-8.0, -18.0, -28.0, -34.0, -38.0])),
        "arm_l": B(rot=_rot(t, [0.0, -7.0, -13.0, -19.0, -25.0],
                            [-7.0, -14.0, -20.0, -25.0, -29.0])),
        "forearm_l": B(rot=_rot(t, [12.0, 7.0, 0.0, -10.0, -20.0])),
        "hand_l": B(rot=_rot(t, [-4.0, -8.0, -4.0, -10.0, -14.0])),
        "tail_front": B(rot=_rot(t, [6.0, 0.0, -8.0, -16.0, -22.0], [0, 3, 0, -3, 0])),
        "tail_back": B(rot=_rot(t, [-7.0, -2.0, 4.0, 10.0, 16.0], [0, -3, 0, 3, 0])),
        "tail_l": B(rot=_rot(t, [4.0, 0.0, -6.0, -10.0, -15.0],
                             [4.0, 8.0, 12.0, 17.0, 22.0])),
        "tail_r": B(rot=_rot(t, [4.0, 0.0, -6.0, -10.0, -15.0],
                             [-4.0, -8.0, -12.0, -17.0, -22.0])),
        "wisp_l": B(rot=_rot(t, [6.0, 0.0, -8.0, -14.0, -18.0], [0, 10, 0, -10, 0],
                             [8.0, 14.0, 18.0, 22.0, 26.0]),
                    scale=[(0.0, [1, 1, 1]), (0.5, [1, 1, 1]), (1.0, [0.4, 0.35, 0.4])]),
        "wisp_r": B(rot=_rot(t, [6.0, 0.0, -8.0, -14.0, -18.0], [0, -10, 0, 10, 0],
                             [-8.0, -14.0, -18.0, -22.0, -26.0]),
                    scale=[(0.0, [1, 1, 1]), (0.5, [1, 1, 1]), (1.0, [0.4, 0.35, 0.4])]),
    }
    return A(1.0, False, bones)


ANIMATIONS = {
    "terrifieur": lambda: {
        "idle": _idle(),
        "fly": _fly(),
        "drain": _drain(),
        "death": _death(),
    }
}
