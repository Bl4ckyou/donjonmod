"""Spécifications Blockbench des 4 coffres de récompense du mod.

Repère GeckoLib/Blockbench : Y haut, avant = -Z, 16 unités = 1 block.
Chaque coffre a deux os : `base` (corps fixe) et `lid` (couvercle articulé à
l'arrière, animé open/close). La silhouette reste celle d'un coffre Minecraft
(corps 14x14, couvercle légèrement débordant, toit à peine galbé) : seules
quelques fioritures sont ajoutées, par palier, pour ne pas dépayser à côté des
coffres, tonneaux et autres blocs vanilla :
  coffre_monstre     : chêne sombre + fer forgé, sangles, coins et serrure
  coffre_miniboss    : noyer + fer sombre + laiton, écusson et crête
  coffre_minotaure   : chêne sombre + bronze + os, cornes et gemme rouge
  coffre_roi_gobelin : chêne royal + or + velours, couronne et émeraude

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

def _chest_core(m, base_corners=True, lid_corners=False, emblem=True, bands=True):
    """Silhouette de coffre Minecraft (corps 14x14, couvercle légèrement
    débordant) et fioritures communes : sangles, coins, plaque, serrure,
    loquet et toit légèrement galbé."""
    cubes = []
    cubes += _cubes("base", [
        ("corps", (-7, 0, -7), (7, 9, 7), m["wood"]),
        ("plaque_serrure", (-2, 4, -8), (2, 7, -6), m["plate"]),
        ("serrure", (-1, 4, -8.5), (1, 7, -6.5), m["lock"]),
    ])
    if bands:
        cubes += _cubes("base", [
            ("sangle_av_g", (-6, 0, -8), (-5, 8, -6), m["band"]),
            ("sangle_av_d", (5, 0, -8), (6, 8, -6), m["band"]),
            ("sangle_ar_g", (-6, 0, 6), (-5, 8, 8), m["band"]),
            ("sangle_ar_d", (5, 0, 6), (6, 8, 8), m["band"]),
        ])
    if base_corners:
        cubes += _cubes("base", [
            ("coin_ag", (-7.5, 0, -7.5), (-4.5, 2, -4.5), m["corner"]),
            ("coin_ad", (4.5, 0, -7.5), (7.5, 2, -4.5), m["corner"]),
            ("coin_rg", (-7.5, 0, 4.5), (-4.5, 2, 7.5), m["corner"]),
            ("coin_rd", (4.5, 0, 4.5), (7.5, 2, 7.5), m["corner"]),
        ])

    cubes += _cubes("lid", [
        ("couvercle", (-7.5, 8, -7.5), (7.5, 14, 7.5), m["lidwood"]),
        ("toit", (-6, 13, -6), (6, 15, 6), m["top"]),
        ("loquet", (-1, 7, -9), (1, 10, -6.5), m["latch"]),
    ])
    if bands:
        cubes += _cubes("lid", [
            ("sangle_l_av_g", (-6, 8, -8), (-5, 14, -6), m["band"]),
            ("sangle_l_av_d", (5, 8, -8), (6, 14, -6), m["band"]),
            ("sangle_l_ar_g", (-6, 8, 6), (-5, 14, 8), m["band"]),
            ("sangle_l_ar_d", (5, 8, 6), (6, 14, 8), m["band"]),
        ])
    if lid_corners:
        cubes += _cubes("lid", [
            ("coin_l_ag", (-8, 11, -8), (-5, 14, -5), m["corner"]),
            ("coin_l_ad", (5, 11, -8), (8, 14, -5), m["corner"]),
            ("coin_l_rg", (-8, 11, 5), (-5, 14, 8), m["corner"]),
            ("coin_l_rd", (5, 11, 5), (8, 14, 8), m["corner"]),
        ])
    if emblem:
        cubes += _cubes("lid", [
            ("embleme", (-4, 9, -8), (4, 13, -5), m["emblem"]),
        ])
    return cubes

# ---------------------------------------------------------------------------
# Coffre de salle monstre : chêne sombre + fer forgé, sobre mais renforcé
# ---------------------------------------------------------------------------
def coffre_monstre_spec():
    m = {
        "wood": "bois_sombre", "lidwood": "bois_sombre", "top": "bois_sombre",
        "band": "fer", "plate": "fer_sombre", "lock": "serrure_fer",
        "corner": "fer_sombre", "latch": "fer", "emblem": "fer",
    }
    cubes = _chest_core(m, base_corners=True, lid_corners=False, emblem=False)
    cubes += _cubes("lid", [
        ("bande_toit", (-1, 15, -6), (1, 16, 6), "fer_sombre"),
    ])
    return _spec([
        ["base", "root", (0, 0, 0)],
        ["lid", "root", (0, 9, 7.5)],
    ], cubes)

# ---------------------------------------------------------------------------
# Coffre miniboss : noyer + fer sombre + laiton, écusson et crête
# ---------------------------------------------------------------------------
def coffre_miniboss_spec():
    m = {
        "wood": "bois_noyer", "lidwood": "bois_noyer_clair", "top": "bois_noyer_clair",
        "band": "laiton", "plate": "fer_sombre", "lock": "serrure_laiton",
        "corner": "fer_sombre", "latch": "laiton", "emblem": "embleme_miniboss",
    }
    cubes = _chest_core(m, base_corners=True, lid_corners=True, emblem=True)
    cubes += _cubes("lid", [
        ("crete", (-3, 15, -2), (3, 16, 2), "laiton"),
        ("finial", (-1, 16, -1), (1, 17, 1), "laiton_sombre"),
    ])
    return _spec([
        ["base", "root", (0, 0, 0)],
        ["lid", "root", (0, 9, 7.5)],
    ], cubes)

# ---------------------------------------------------------------------------
# Coffre du Minotaure : chêne sombre + bronze, cornes d'os et gemme rouge
# ---------------------------------------------------------------------------
def coffre_minotaure_spec():
    m = {
        "wood": "bois_sombre", "lidwood": "bois_sombre_clair", "top": "bois_sombre_clair",
        "band": "bronze", "plate": "bronze_sombre", "lock": "serrure_bronze",
        "corner": "bronze_sombre", "latch": "bronze", "emblem": "embleme_minotaure",
    }
    cubes = _chest_core(m, base_corners=True, lid_corners=True, emblem=True)
    cubes += _cubes("lid", [
        # deux petites cornes d'os recourbées sur les coins avant du toit
        ("corne_g1", (-4, 14, -5), (-2, 16, -3), "os"),
        ("corne_g2", (-5, 16, -6), (-3, 18, -4), "os"),
        ("corne_d1", (2, 14, -5), (4, 16, -3), "os"),
        ("corne_d2", (3, 16, -6), (5, 18, -4), "os"),
        ("ergot_g", (-5, 15, 1), (-4, 16, 2), "bronze"),
        ("ergot_d", (4, 15, 1), (5, 16, 2), "bronze"),
    ])
    return _spec([
        ["base", "root", (0, 0, 0)],
        ["lid", "root", (0, 9, 7.5)],
    ], cubes)

# ---------------------------------------------------------------------------
# Coffre du Roi Gobelin : chêne royal + or, velours, couronne et émeraude
# ---------------------------------------------------------------------------
def coffre_roi_gobelin_spec():
    m = {
        "wood": "bois_royal", "lidwood": "bois_royal_clair", "top": "bois_royal_clair",
        "band": "or", "plate": "or_sombre", "lock": "serrure_or",
        "corner": "or_sombre", "latch": "or", "emblem": "embleme_roi",
    }
    cubes = _chest_core(m, base_corners=True, lid_corners=True, emblem=True)
    cubes += _cubes("lid", [
        ("coussin", (-2, 15, -1), (2, 16, 1), "tissu_rouge"),
        ("couronne_av", (-3, 15, -2), (3, 16, -1), "or"),
        ("couronne_ar", (-3, 15, 1), (3, 16, 2), "or"),
        ("couronne_g", (-3, 15, -1), (-2, 16, 1), "or"),
        ("couronne_d", (2, 15, -1), (3, 16, 1), "or"),
        ("pointe_avg", (-3, 16, -2), (-2, 18, -1), "or"),
        ("pointe_avc", (-1, 16, -2), (1, 19, -1), "or_sombre"),
        ("pointe_avd", (2, 16, -2), (3, 18, -1), "or"),
        ("pointe_arg", (-3, 16, 1), (-2, 18, 2), "or"),
        ("pointe_arc", (-1, 16, 1), (1, 19, 2), "or_sombre"),
        ("pointe_ard", (2, 16, 1), (3, 18, 2), "or"),
    ])
    return _spec([
        ["base", "root", (0, 0, 0)],
        ["lid", "root", (0, 9, 7.5)],
    ], cubes)

# ---------------------------------------------------------------------------
# Coffre de l'Araignée de l'Intendant : ébène pourpre, argent, os et sablier d'ambre
# ---------------------------------------------------------------------------
def coffre_araignee_spec():
    m = {
        "wood": "bois_ebene", "lidwood": "bois_ebene_clair", "top": "bois_ebene_clair",
        "band": "argent", "plate": "argent_sombre", "lock": "serrure_argent",
        "corner": "os", "latch": "argent", "emblem": "embleme_araignee",
    }
    cubes = _chest_core(m, base_corners=True, lid_corners=True, emblem=True)
    cubes += _cubes("lid", [
        # pattes d'araignée rampantes sur les angles du couvercle
        ("patte_avg1", (-7, 10, -6), (-4, 11, -4), "argent_sombre"),
        ("patte_avg2", (-8, 9, -4), (-6, 10, -2), "argent_sombre"),
        ("patte_avd1", (4, 10, -6), (7, 11, -4), "argent_sombre"),
        ("patte_avd2", (6, 9, -4), (8, 10, -2), "argent_sombre"),
        ("patte_arg1", (-7, 10, 4), (-4, 11, 6), "argent_sombre"),
        ("patte_arg2", (-8, 9, 6), (-6, 10, 8), "argent_sombre"),
        ("patte_ard1", (4, 10, 4), (7, 11, 6), "argent_sombre"),
        ("patte_ard2", (6, 9, 6), (8, 10, 8), "argent_sombre"),
        # toile grise aux quatre coins
        ("soie_avg", (-8, 8, -8), (-6, 10, -6), "soie_grise"),
        ("soie_avd", (6, 8, -8), (8, 10, -6), "soie_grise"),
        ("soie_arg", (-8, 8, 6), (-6, 10, 8), "soie_grise"),
        ("soie_ard", (6, 8, 6), (8, 10, 8), "soie_grise"),
        # sablier d'ambre en couronnement du couvercle
        ("sablier_socle", (-2, 15, -1), (2, 16, 1), "argent_sombre"),
        ("sablier_cristal", (-1, 16, -1), (1, 18, 1), "gemme_ambre"),
    ])
    return _spec([
        ["base", "root", (0, 0, 0)],
        ["lid", "root", (0, 9, 7.5)],
    ], cubes)

SPECS = {
    "coffre_monstre": coffre_monstre_spec,
    "coffre_miniboss": coffre_miniboss_spec,
    "coffre_minotaure": coffre_minotaure_spec,
    "coffre_roi_gobelin": coffre_roi_gobelin_spec,
    "coffre_araignee": coffre_araignee_spec,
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
    elif style == "araignee":
        open_rot = [(0.0, [0, 0, 0]), (0.14, [72, 0, 0]), (0.26, [61, 0, 0]), (0.34, [66, 0, 0])]
        close_rot = [(0.0, [66, 0, 0]), (0.12, [24, 0, 0]), (0.26, [0, 0, 0])]
        lo, lc = 0.34, 0.26
    else:
        open_rot = [(0.0, [0, 0, 0]), (0.15, [68, 0, 0]), (0.23, [60, 0, 0]), (0.31, [66, 0, 0]), (0.38, [63, 0, 0])]
        close_rot = [(0.0, [63, 0, 0]), (0.13, [22, 0, 0]), (0.28, [0, 0, 0])]
        lo, lc = 0.38, 0.28
    return {
        "idle": A(1.0, True, {"lid": B([(0.0, [0, 0, 0]), (1.0, [0, 0, 0])])}),
        "open": A(lo, False, {"lid": B(open_rot)}),
        "close": A(lc, False, {"lid": B(close_rot)}),
    }
