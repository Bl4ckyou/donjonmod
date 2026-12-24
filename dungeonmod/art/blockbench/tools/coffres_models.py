"""Spécifications Blockbench des 4 coffres de récompense du mod.

Repère GeckoLib/Blockbench : Y haut, avant = -Z, 16 unités = 1 block.
Chaque coffre a deux os : `base` (corps fixe) et `lid` (couvercle articulé à
l'arrière, animé open/close). Les modèles sont volontairement riches (pieds
massifs, plinthe, panneaux encadrés, sangles, coins renforcés, poignées,
plaque de serrure à plusieurs niveaux, dôme étagé, emblème, charnières) avec
une identité propre par palier :
  coffre_monstre     : chêne sombre + fer forgé, anneau de portage
  coffre_miniboss    : noyer + fer sombre + laiton, crête et coins renforcés
  coffre_minotaure   : chêne sombre + bronze + os, cornes et gemme rouge
  coffre_roi_gobelin : chêne royal + or + velours pourpre, couronne et émeraude

Les faces coplanaires visibles (z-fighting, deux textures superposées) sont
supprimées par `resolve_coplanar()` : le petit cube fautif est décalé de
quelques centièmes d'unité (invisible) sans changer sa taille entière, ce qui
préserve l'atlas UV.
"""

from __future__ import annotations

TEX_SIZE = 128

def _spec(bones, cubes):
    return {
        "bones": [{"name": n, "parent": p, "pivot": list(pv)} for n, p, pv in bones],
        "cubes": [
            {"bone": b, "name": n, "from": [float(x) for x in fr],
             "to": [float(x) for x in to], "mat": m}
            for b, n, fr, to, m in cubes
        ],
    }

def _cubes(bone, rows):
    return [(bone, name, tuple(fr), tuple(to), mat) for name, fr, to, mat in rows]

# ---------------------------------------------------------------------------
# Parties communes (corps + couvercle) : riches en volume, chaque étage,
# sangle, coin, poignée et emblème est un cube distinct.
# ---------------------------------------------------------------------------

def _base_common(m, corner=True, handles=True):
    """Pieds, plinthe, corps, panneaux, sangles, coins, poignées, serrure."""
    cubes = []
    # Pieds massifs aux quatre coins
    cubes += _cubes("base", [
        ("pied_av_g", (-8, 0, -7), (-5, 3, -4), m["feet"]),
        ("pied_av_d", (5, 0, -7), (8, 3, -4), m["feet"]),
        ("pied_ar_g", (-8, 0, 4), (-5, 3, 7), m["feet"]),
        ("pied_ar_d", (5, 0, 4), (8, 3, 7), m["feet"]),
        ("plinthe", (-7, 2, -6), (7, 4, 6), m["plinth"]),
        ("corps", (-6, 3, -5), (6, 10, 5), m["wood"]),
        # panneaux de bois encadrés devant et derrière
        ("panneau_av", (-4, 4, -6), (4, 9, -4), m["panel"]),
        ("panneau_ar", (-4, 4, 4), (4, 9, 6), m["panel"]),
        # sangles métalliques verticales fines
        ("sangle_av_g", (-6, 2, -7), (-5, 10, -3), m["band"]),
        ("sangle_av_d", (5, 2, -7), (6, 10, -3), m["band"]),
        ("sangle_ar_g", (-6, 2, 3), (-5, 10, 7), m["band"]),
        ("sangle_ar_d", (5, 2, 3), (6, 10, 7), m["band"]),
        # plaque et serrure centrales (plusieurs niveaux de relief)
        ("plaque_serrure", (-3, 4, -7), (3, 9, -3), m["plate"]),
        ("serrure", (-2, 5, -8), (2, 8, -4), m["lock"]),
    ])
    if corner:
        cubes += _cubes("base", [
            ("coin_av_g", (-7, 8, -6), (-5, 10, -4), m["corner"]),
            ("coin_av_d", (5, 8, -6), (7, 10, -4), m["corner"]),
            ("coin_ar_g", (-7, 8, 4), (-5, 10, 6), m["corner"]),
            ("coin_ar_d", (5, 8, 4), (7, 10, 6), m["corner"]),
        ])
    if handles:
        cubes += _cubes("base", [
            ("poignee_g", (-8, 5, -2), (-7, 7, 2), m["handle"]),
            ("attache_hg", (-7, 4, -3), (-5, 6, -1), m["corner"]),
            ("attache_bg", (-7, 4, 1), (-5, 6, 3), m["corner"]),
            ("poignee_d", (7, 5, -2), (8, 7, 2), m["handle"]),
            ("attache_hd", (5, 4, -3), (7, 6, -1), m["corner"]),
            ("attache_bd", (5, 4, 1), (7, 6, 3), m["corner"]),
        ])
    return cubes

def _lid_common(m, emblem=True, dome2_top=16, corner=True):
    """Couvercle, liseré, sangles, dôme étagé, emblème, loquet, charnières."""
    cubes = _cubes("lid", [
        ("couvercle", (-7, 9, -6), (7, 14, 6), m["lidwood"]),
        ("dome1", (-6, 13, -5), (6, 15, 5), m["roof1"]),
        ("dome2", (-4, 12, -3), (4, dome2_top, 3), m["roof2"]),
        # liseré métallique à la base du couvercle
        ("liseret_av", (-7, 9, -7), (7, 10, -4), m["band"]),
        ("liseret_ar", (-7, 9, 4), (7, 10, 7), m["band"]),
        ("liseret_g", (-8, 9, -4), (-7, 10, 4), m["band"]),
        ("liseret_d", (7, 9, -4), (8, 10, 4), m["band"]),
        # sangles du couvercle
        ("sangle_l_av_g", (-6, 8, -8), (-5, 13, -3), m["band"]),
        ("sangle_l_av_d", (5, 8, -8), (6, 13, -3), m["band"]),
        ("sangle_l_ar_g", (-6, 8, 3), (-5, 13, 8), m["band"]),
        ("sangle_l_ar_d", (5, 8, 3), (6, 13, 8), m["band"]),
        # loquet suspendu devant la serrure
        ("loquet", (-1, 7, -9), (1, 10, -5), m["latch"]),
        # charnières à l'arrière
        ("charniere_g", (-5, 9, 5), (-3, 12, 8), m["corner"]),
        ("charniere_d", (3, 9, 5), (5, 12, 8), m["corner"]),
    ])
    if emblem:
        cubes += _cubes("lid", [
            ("embleme", (-4, 10, -8), (4, 14, -4), m["emblem"]),
        ])
    else:
        cubes += _cubes("lid", [
            ("plaque_lid", (-2, 11, -7), (2, 14, -4), m["plate"]),
        ])
    if corner:
        cubes += _cubes("lid", [
            ("coin_l_av_g", (-8, 10, -7), (-6, 14, -5), m["corner"]),
            ("coin_l_av_d", (6, 10, -7), (8, 14, -5), m["corner"]),
            ("coin_l_ar_g", (-8, 10, 5), (-6, 14, 7), m["corner"]),
            ("coin_l_ar_d", (6, 10, 5), (8, 14, 7), m["corner"]),
        ])
    return cubes

# ---------------------------------------------------------------------------
# Coffre de salle monstre : chêne sombre + fer forgé, anneau de portage
# ---------------------------------------------------------------------------
def coffre_monstre_spec():
    m = {
        "feet": "fer_sombre", "plinth": "fer_sombre", "wood": "bois_sombre",
        "panel": "bois_clair", "band": "fer", "plate": "fer_sombre",
        "lock": "serrure_fer", "corner": "fer_sombre", "handle": "fer",
        "lidwood": "bois_clair", "roof1": "bois_sombre", "roof2": "fer_sombre",
        "emblem": "fer", "latch": "fer",
    }
    cubes = _base_common(m, corner=False, handles=True)
    cubes += _lid_common(m, emblem=False, dome2_top=16, corner=False)
    cubes += _cubes("lid", [
        ("anneau", (-3, 16, -2), (3, 18, 2), "fer_sombre"),
        ("rivet_anneau_g", (-2, 15, -1), (-1, 16, 1), "fer"),
        ("rivet_anneau_d", (1, 15, -1), (2, 16, 1), "fer"),
    ])
    return _spec([
        ["base", "root", (0, 0, 0)],
        ["lid", "root", (0, 10, 6)],
    ], cubes)

# ---------------------------------------------------------------------------
# Coffre miniboss : noyer, fer sombre, laiton, crête et coins renforcés
# ---------------------------------------------------------------------------
def coffre_miniboss_spec():
    m = {
        "feet": "fer_sombre", "plinth": "fer_sombre", "wood": "bois_noyer",
        "panel": "bois_noyer_clair", "band": "laiton", "plate": "fer_sombre",
        "lock": "serrure_laiton", "corner": "fer_sombre", "handle": "laiton",
        "lidwood": "bois_noyer_clair", "roof1": "fer_sombre", "roof2": "bois_noyer_clair",
        "emblem": "embleme_miniboss", "latch": "laiton",
    }
    cubes = _base_common(m)
    cubes += _lid_common(m, emblem=True, dome2_top=16)
    cubes += _cubes("lid", [
        ("crete", (-4, 16, -2), (4, 18, 2), "laiton"),
        ("finial", (-2, 17, -1), (2, 19, 1), "laiton_sombre"),
        ("stud_ag", (-7, 14, -6), (-5, 15, -4), "laiton"),
        ("stud_ad", (5, 14, -6), (7, 15, -4), "laiton"),
        ("stud_rg", (-7, 14, 4), (-5, 15, 6), "laiton"),
        ("stud_rd", (5, 14, 4), (7, 15, 6), "laiton"),
    ])
    return _spec([
        ["base", "root", (0, 0, 0)],
        ["lid", "root", (0, 10, 6)],
    ], cubes)

# ---------------------------------------------------------------------------
# Coffre du Minotaure : bronze, os, cornes, gemme rouge
# ---------------------------------------------------------------------------
def coffre_minotaure_spec():
    m = {
        "feet": "bronze_sombre", "plinth": "bronze_sombre", "wood": "bois_sombre",
        "panel": "bois_sombre_clair", "band": "bronze", "plate": "bronze_sombre",
        "lock": "serrure_bronze", "corner": "bronze", "handle": "bronze",
        "lidwood": "bois_sombre_clair", "roof1": "bronze", "roof2": "bronze_sombre",
        "emblem": "embleme_minotaure", "latch": "bronze",
    }
    cubes = _base_common(m)
    cubes += _lid_common(m, emblem=True, dome2_top=16)
    cubes += _cubes("lid", [
        # cornes d'os recourbées
        ("corne_g1", (-7, 13, -6), (-5, 16, -4), "os"),
        ("corne_g2", (-8, 16, -7), (-6, 18, -5), "os"),
        ("corne_d1", (5, 13, -6), (7, 16, -4), "os"),
        ("corne_d2", (6, 16, -7), (8, 18, -5), "os"),
        # petits ergots de bronze sur le dôme
        ("ergot_ag", (-5, 15, -4), (-4, 16, -3), "bronze"),
        ("ergot_ad", (4, 15, -4), (5, 16, -3), "bronze"),
        ("ergot_rg", (-5, 15, 3), (-4, 16, 4), "bronze"),
        ("ergot_rd", (4, 15, 3), (5, 16, 4), "bronze"),
    ])
    return _spec([
        ["base", "root", (0, 0, 0)],
        ["lid", "root", (0, 10, 6)],
    ], cubes)

# ---------------------------------------------------------------------------
# Coffre du Roi Gobelin : or, velours rouge, couronne et émeraude
# ---------------------------------------------------------------------------
def coffre_roi_gobelin_spec():
    m = {
        "feet": "or_sombre", "plinth": "or_sombre", "wood": "bois_royal",
        "panel": "bois_royal_clair", "band": "or", "plate": "or_sombre",
        "lock": "serrure_or", "corner": "or", "handle": "or",
        "lidwood": "bois_royal_clair", "roof1": "or", "roof2": "or_sombre",
        "emblem": "embleme_roi", "latch": "or",
    }
    cubes = _base_common(m)
    cubes += _lid_common(m, emblem=True, dome2_top=15)
    cubes += _cubes("lid", [
        # velours pourpre : coussin du dessus et retombées latérales
        ("coussin", (-4, 14, -3), (4, 17, 3), "tissu_rouge"),
        ("drap_g", (-8, 9, -4), (-7, 13, 4), "tissu_rouge"),
        ("drap_d", (7, 9, -4), (8, 13, 4), "tissu_rouge"),
        # couronne d'or autour du coussin
        ("couronne_av", (-4, 17, -3), (4, 18, -2), "or"),
        ("couronne_ar", (-4, 17, 2), (4, 18, 3), "or"),
        ("couronne_g", (-4, 17, -2), (-3, 18, 2), "or"),
        ("couronne_d", (3, 17, -2), (4, 18, 2), "or"),
        # pointes de la couronne
        ("pointe_g", (-3, 18, -3), (-2, 19, -2), "or"),
        ("pointe_c", (-1, 18, -3), (1, 20, -2), "or_sombre"),
        ("pointe_d", (2, 18, -3), (3, 19, -2), "or"),
        # émeraude de la couronne
        ("gemme_couronne", (-1, 17, -4), (1, 19, -3), "gemme_verte"),
    ])
    return _spec([
        ["base", "root", (0, 0, 0)],
        ["lid", "root", (0, 10, 6)],
    ], cubes)

SPECS = {
    "coffre_monstre": coffre_monstre_spec,
    "coffre_miniboss": coffre_miniboss_spec,
    "coffre_minotaure": coffre_minotaure_spec,
    "coffre_roi_gobelin": coffre_roi_gobelin_spec,
}

# ---------------------------------------------------------------------------
# Anti-z-fighting : détecte les faces coplanaires visibles et décale
# légèrement (0,05 unité, invisible) le petit cube fautif le long de l'axe
# concerné. Les tailles restent entières pour garder l'atlas UV intact.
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
                planes = sorted({fa[axis], ta[axis]} & {fb[axis], tb[axis]})
                for plane in planes:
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

def resolve_coplanar(spec, eps=0.05, max_steps=400):
    cubes = spec["cubes"]
    offsets = [eps, -eps, 3 * eps, -3 * eps, 6 * eps, -6 * eps]
    for _ in range(max_steps):
        conf = _conflicts(spec)
        if not conf:
            return spec
        a, b, axis, plane = conf[0]
        order = [a, b] if _volume(cubes[a]) <= _volume(cubes[b]) else [b, a]
        best = None
        for idx in order:
            for d in offsets:
                _shift(cubes[idx], axis, d)
                n = len(_conflicts(spec))
                _shift(cubes[idx], axis, -d)
                if best is None or n < best[0]:
                    best = (n, idx, d)
                if n < len(conf):
                    break
            if best and best[0] < len(conf):
                break
        _shift(cubes[best[1]], axis, best[2])
    raise RuntimeError("faces coplanaires irréductibles: %s" % _conflicts(spec)[:6])

def coplanar_conflicts(spec):
    return _conflicts(spec)

def coffre_animations(style: str):
    def A(length, loop, bones):
        return {"length": float(length), "loop": bool(loop), "bones": bones}
    def B(rot):
        return {"rotation": [(float(t), list(v)) for t, v in rot]}
    if style == "monstre":
        open_rot = [(0.0, [0, 0, 0]), (0.16, [63, 0, 0]), (0.28, [57, 0, 0])]
        close_rot = [(0.0, [57, 0, 0]), (0.10, [22, 0, 0]), (0.22, [0, 0, 0])]
        lo, lc = 0.28, 0.22
    elif style == "miniboss":
        open_rot = [(0.0, [0, 0, 0]), (0.17, [69, 0, 0]), (0.26, [61, 0, 0]), (0.34, [65, 0, 0])]
        close_rot = [(0.0, [65, 0, 0]), (0.12, [24, 0, 0]), (0.26, [0, 0, 0])]
        lo, lc = 0.34, 0.26
    elif style == "minotaure":
        open_rot = [(0.0, [0, 0, 0]), (0.13, [18, 0, 0]), (0.27, [71, 0, 0]), (0.35, [60, 0, 0]), (0.42, [65, 0, 0])]
        close_rot = [(0.0, [65, 0, 0]), (0.14, [28, 0, 0]), (0.30, [0, 0, 0])]
        lo, lc = 0.42, 0.30
    else:
        open_rot = [(0.0, [0, 0, 0]), (0.15, [68, 0, 0]), (0.23, [60, 0, 0]), (0.31, [66, 0, 0]), (0.38, [63, 0, 0])]
        close_rot = [(0.0, [63, 0, 0]), (0.13, [22, 0, 0]), (0.28, [0, 0, 0])]
        lo, lc = 0.38, 0.28
    return {
        "idle": A(1.0, True, {"lid": B([(0.0, [0, 0, 0]), (1.0, [0, 0, 0])])}),
        "open": A(lo, False, {"lid": B(open_rot)}),
        "close": A(lc, False, {"lid": B(close_rot)}),
    }
