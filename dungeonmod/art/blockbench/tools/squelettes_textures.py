"""Peinture procédurale des atlas 256x256 et glowmasks des six squelettes.

DA donjon médiéval sombre du mod : os anciens et fissurés, acier noirci,
fer rouillé, cuir cousu, étoffes mates (mousse, ardoise, ocre, pourpre),
bronze/or ternis, lueurs froides dans les orbites et les runes. Le rendu
privilégie de grandes plages lisibles, des biseaux nets et des détails
contrôlés (coutures, rivets, lames, planches, plumes) pour rester cohérent
avec les boss et les gobelins.
"""
from __future__ import annotations

from PIL import Image

TEX_SIZE = 256

# base, reflet, ombre
MAT = {
    "bone": ((168, 152, 124), (224, 210, 180), (88, 74, 56)),
    "bone_dark": ((130, 114, 90), (178, 160, 128), (62, 50, 36)),
    "skull": ((178, 162, 132), (234, 220, 188), (92, 78, 58)),
    "teeth": ((196, 184, 158), (240, 232, 208), (118, 106, 84)),
    "cloth": ((86, 74, 58), (126, 108, 84), (48, 40, 30)),
    "cloth_dark": ((62, 54, 44), (92, 80, 64), (34, 28, 22)),
    "cloth_moss": ((54, 76, 52), (90, 118, 76), (26, 40, 26)),
    "cloth_moss_dark": ((36, 50, 38), (60, 80, 58), (20, 28, 22)),
    "cloth_slate": ((60, 76, 92), (98, 118, 136), (28, 38, 48)),
    "cloth_slate_dark": ((38, 50, 62), (62, 78, 94), (20, 26, 34)),
    "cloth_ochre": ((124, 94, 54), (170, 128, 74), (68, 48, 26)),
    "cloth_ochre_dark": ((82, 62, 36), (114, 86, 50), (46, 32, 18)),
    "cloth_king": ((104, 26, 34), (158, 48, 54), (52, 10, 16)),
    "cloth_king_dark": ((72, 16, 24), (108, 30, 36), (36, 8, 12)),
    "cape": ((114, 24, 34), (172, 50, 56), (58, 10, 18)),
    "cape_dark": ((78, 14, 22), (112, 30, 36), (38, 8, 12)),
    "leather": ((94, 60, 36), (136, 90, 54), (48, 30, 18)),
    "leather_dark": ((66, 40, 24), (98, 64, 40), (34, 20, 12)),
    "fur_dark": ((56, 50, 44), (92, 82, 72), (28, 24, 20)),
    "iron": ((88, 96, 104), (170, 182, 192), (42, 46, 52)),
    "iron_dark": ((54, 60, 68), (118, 128, 138), (24, 26, 32)),
    "blade": ((116, 126, 136), (210, 222, 232), (56, 62, 70)),
    "blade_dark": ((80, 88, 98), (150, 162, 174), (36, 42, 50)),
    "blade_edge": ((174, 186, 198), (244, 250, 255), (98, 108, 118)),
    "rust": ((118, 70, 40), (174, 106, 58), (66, 36, 20)),
    "rust_edge": ((148, 92, 50), (200, 132, 74), (86, 48, 26)),
    "bronze": ((102, 82, 44), (168, 138, 78), (52, 40, 20)),
    "bronze_dark": ((74, 60, 34), (124, 102, 56), (38, 30, 16)),
    "gold_dark": ((126, 98, 42), (212, 174, 92), (64, 46, 18)),
    "shield_wood": ((108, 74, 42), (152, 106, 58), (56, 36, 20)),
    "wood": ((108, 74, 42), (158, 112, 62), (58, 38, 20)),
    "barrel_wood": ((118, 78, 42), (164, 108, 58), (62, 38, 20)),
    "barrel_hoop": ((60, 64, 70), (116, 122, 130), (32, 34, 38)),
    "barrel_top": ((88, 60, 34), (130, 88, 50), (50, 32, 16)),
    "rope": ((128, 106, 70), (174, 148, 102), (76, 60, 36)),
    "string": ((168, 158, 132), (212, 202, 176), (108, 98, 80)),
    "arrow_feather": ((142, 130, 112), (198, 186, 162), (88, 78, 64)),
    "bow_wood": ((132, 94, 52), (188, 142, 84), (78, 52, 28)),
    "arrow_shaft": ((166, 144, 102), (212, 194, 150), (100, 82, 56)),
    "string_bright": ((212, 204, 184), (248, 242, 226), (146, 138, 118)),
    "gem_red": ((126, 20, 32), (222, 66, 70), (64, 8, 14)),
    "rune_glow": ((82, 198, 184), (192, 250, 240), (26, 92, 88)),
    "fuse_ember": ((236, 128, 36), (255, 228, 144), (150, 52, 12)),
}

GLOW_FULL = {"rune_glow", "fuse_ember"}
EYE_GLOW = (196, 250, 238, 255)


def hsh(x, y, seed=0):
    return ((x * 73856093) ^ (y * 19349663) ^ (seed * 83492791)) & 0xFFFFFFFF


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def _bevel(col, xx, yy, w, h, light, dark):
    if yy == 0:
        col = mix(col, light, 0.28)
    if xx == 0:
        col = mix(col, light, 0.16)
    if yy == h - 1:
        col = mix(col, dark, 0.34)
    if xx == w - 1:
        col = mix(col, dark, 0.24)
    if (xx == 0 or xx == w - 1) and (yy == 0 or yy == h - 1):
        col = mix(col, dark, 0.28)
    return col


def _bone_base(xx, yy, w, h, base, light, dark, seed):
    gx = (xx + 0.5) / max(1, w)
    gy = (yy + 0.5) / max(1, h)
    col = mix(dark, light, 0.62 - 0.30 * gy)
    col = mix(col, base, 0.22)
    # variations larges (pas de grain pixel par pixel)
    coarse = (hsh(xx // 2 + seed * 3, yy // 2 + seed * 5) % 100) / 100.0
    if coarse < 0.14:
        col = mix(col, light, 0.16)
    elif coarse > 0.86:
        col = mix(col, dark, 0.20)
    # fissures fines déterministes
    if min(w, h) >= 4 and hsh(xx + seed, yy // 2 + seed, seed + 2) % 17 == 0:
        col = mix(col, dark, 0.38)
    # tache d'âge brune
    if hsh(xx // 2 + seed, yy // 2 + seed * 2, seed + 7) % 23 == 0:
        col = mix(col, (110, 78, 48), 0.28)
    return col


def _skull_pixel(xx, yy, w, h, base, light, dark, seed, face):
    col = _bevel(_bone_base(xx, yy, w, h, base, light, dark, seed), xx, yy, w, h, light, dark)
    if face != "north":
        return col, False
    gx = (xx + 0.5) / max(1, w)
    gy = (yy + 0.5) / max(1, h)
    eyes = 0.14 <= gy <= 0.52 and (0.04 <= gx <= 0.38 or 0.62 <= gx <= 0.96)
    nose = 0.54 <= gy <= 0.72 and abs(gx - 0.5) <= 0.17
    mouth = gy >= 0.78
    glow = False
    if eyes:
        col = mix((18, 14, 12), dark, 0.28)
        # une braise froide par orbite (centre de l'œil)
        if 0.24 <= gy <= 0.42 and ((0.14 <= gx <= 0.28) or (0.72 <= gx <= 0.86)):
            col = mix((36, 108, 104), (150, 230, 218), 0.45)
            glow = True
    elif nose:
        col = mix((20, 16, 14), dark, 0.30)
    elif mouth:
        if 0.84 <= gy <= 0.94 and int(gx * 10) % 2 == 1:
            col = mix((22, 18, 16), dark, 0.30)
        else:
            col = mix(light, dark, 0.22)
    return col, glow


def _teeth_pixel(xx, yy, w, h, base, light, dark, seed):
    col = mix(base, light, 0.25 + 0.25 * (1.0 - (yy + 0.5) / max(1, h)))
    if h >= 2 and yy == 0:
        col = mix(col, light, 0.30)
    if w >= 2 and (xx + seed) % 2 == 1 and xx < w - 1:
        col = mix(col, dark, 0.45)
    if yy == h - 1:
        col = mix(col, dark, 0.35)
    return col


def _metal_pixel(xx, yy, w, h, base, light, dark, seed, rust_chance=0.055, patina=False):
    gx = (xx + 0.5) / max(1, w)
    gy = (yy + 0.5) / max(1, h)
    col = mix(dark, light, 0.64 - 0.36 * gy)
    col = mix(col, base, 0.28)
    # bande de reflet nette
    band = abs(gx - (0.30 + 0.08 * (1.0 - gy)))
    if band < 0.10:
        col = mix(col, light, 0.26)
    elif band < 0.18:
        col = mix(col, light, 0.10)
    # stries d'acier brossé discrètes
    if (yy + seed) % 4 == 0:
        col = mix(col, dark, 0.10)
    # éclat / rayure nette
    if hsh(xx * 3 + seed, yy * 5 + seed, seed) % 29 == 0:
        col = mix(col, light, 0.34)
    # rouille localisée (plutôt bords et coins)
    edge = gx < 0.18 or gx > 0.82 or gy > 0.78
    if (hsh(xx // 2 + seed * 2, yy // 2 + seed * 3, seed) % 100) / 100.0 < rust_chance * (1.7 if edge else 0.4):
        col = mix(col, (132, 72, 40) if not patina else (58, 104, 88), 0.48)
    if patina and (gx < 0.20 or gy > 0.82) and (xx + yy + seed) % 3 == 0:
        col = mix(col, (56, 104, 90), 0.32)
    # rivets nets dans les angles des grandes plaques
    if w >= 5 and h >= 5:
        for rx, ry in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
            if abs(xx - rx) + abs(yy - ry) <= 0:
                col = mix(col, dark, 0.45)
            elif abs(xx - rx) + abs(yy - ry) == 1:
                col = mix(col, light, 0.28)
    return _bevel(col, xx, yy, w, h, light, dark)


def _cloth_pixel(xx, yy, w, h, base, light, dark, seed, ornate=False):
    gx = (xx + 0.5) / max(1, w)
    gy = (yy + 0.5) / max(1, h)
    col = mix(dark, light, 0.60 - 0.26 * abs(gx - 0.45) * 2 - 0.10 * gy)
    col = mix(col, base, 0.25)
    # grands plis verticaux
    if w >= 4:
        fold = (gx * 3.0 + 0.25) % 1.0
        if fold < 0.18:
            col = mix(col, dark, 0.26)
        elif fold > 0.78:
            col = mix(col, light, 0.16)
    # trame discrète 2x2
    if ((xx // 2) + (yy // 2)) % 2 == 0:
        col = mix(col, light, 0.06)
    # franges effilochées en bas
    if yy >= h - 2:
        col = mix(col, dark, 0.34)
    if yy == h - 1 and (xx + seed) % 2 == 0:
        col = mix(col, (20, 16, 14), 0.42)
    # taches / salissures larges
    if hsh(xx // 3 + seed, yy // 2 + seed * 2, seed) % 19 == 0:
        col = mix(col, dark, 0.22)
    if ornate and gy > 0.82 and 0.14 <= gx <= 0.86:
        col = mix(col, (184, 148, 74), 0.42)
    return _bevel(col, xx, yy, w, h, light, dark)


def _leather_pixel(xx, yy, w, h, base, light, dark, seed):
    gx = (xx + 0.5) / max(1, w)
    gy = (yy + 0.5) / max(1, h)
    col = mix(dark, light, 0.58 - 0.26 * gy)
    col = mix(col, base, 0.22)
    if hsh(xx // 2 + seed, yy // 2 + seed * 3, seed) % 17 == 0:
        col = mix(col, dark, 0.22)
    # couture claire sur les bords
    if w >= 4 and h >= 4:
        if (xx == 1 or xx == w - 2) and 1 < yy < h - 2 and yy % 2 == 0:
            col = mix(col, (178, 146, 94), 0.55)
        if (yy == 1 or yy == h - 2) and 1 < xx < w - 2 and xx % 2 == 0:
            col = mix(col, (178, 146, 94), 0.48)
    return _bevel(col, xx, yy, w, h, light, dark)


def _wood_pixel(xx, yy, w, h, base, light, dark, seed, vertical=False, shield=False, face=""):
    gx = (xx + 0.5) / max(1, w)
    gy = (yy + 0.5) / max(1, h)
    col = mix(dark, light, 0.60 - 0.24 * gy)
    col = mix(col, base, 0.22)
    if vertical:
        if (xx + seed) % 3 == 0:
            col = mix(col, dark, 0.40)
        elif (xx + seed) % 3 == 1:
            col = mix(col, light, 0.10)
    else:
        if (yy + seed) % 4 == 0:
            col = mix(col, dark, 0.40)
        elif (yy + seed) % 4 == 1:
            col = mix(col, light, 0.12)
    # veines
    if hsh(xx // 2 + seed, yy + seed) % 15 == 0:
        col = mix(col, dark, 0.22)
    if hsh(xx + seed * 2, yy // 2 + seed) % 19 == 0:
        col = mix(col, light, 0.14)
    # clous/éclats de coin
    if w >= 5 and h >= 5:
        for px_, py_ in ((1, 1), (w - 2, 1), (1, h - 2), (w - 2, h - 2)):
            if xx == px_ and yy == py_:
                col = mix(col, (36, 32, 28), 0.42)
    if shield and face == "north":
        # motif peint usé : losange + barre centrale (écu de donjon)
        d = abs(gx - 0.5) + abs(gy - 0.50)
        if abs(d - 0.24) < 0.045:
            col = mix(col, (118, 102, 70), 0.38)
        if abs(gx - 0.5) < 0.045 and 0.22 <= gy <= 0.78:
            col = mix(col, (118, 102, 70), 0.34)
    return _bevel(col, xx, yy, w, h, light, dark)


def paint_rect(px, gpx, x0, y0, w, h, mat, face, seed):
    w, h = int(round(w)), int(round(h))
    if w <= 0 or h <= 0:
        return
    base, light, dark = MAT.get(mat, ((120, 120, 120), (150, 150, 150), (90, 90, 90)))
    for yy in range(h):
        for xx in range(w):
            glow = False
            if mat == "skull":
                col, glow = _skull_pixel(xx, yy, w, h, base, light, dark, seed, face)
            elif mat in ("bone", "bone_dark"):
                col = _bevel(_bone_base(xx, yy, w, h, base, light, dark, seed), xx, yy, w, h, light, dark)
            elif mat == "teeth":
                col = _teeth_pixel(xx, yy, w, h, base, light, dark, seed)
            elif mat in ("iron", "iron_dark", "blade", "blade_dark", "blade_edge", "barrel_hoop"):
                col = _metal_pixel(xx, yy, w, h, base, light, dark, seed,
                                   rust_chance=0.12 if mat == "barrel_hoop" else 0.055)
                if mat == "blade_edge" and xx >= w - 1:
                    col = mix(col, light, 0.45)
            elif mat in ("rust", "rust_edge"):
                coarse = (hsh(xx // 2 + seed, yy // 2 + seed * 2) % 100) / 100.0
                col = mix(dark, base, 0.58)
                if coarse > 0.58:
                    col = mix(col, light, 0.30)
                elif coarse < 0.22:
                    col = mix(col, dark, 0.32)
                if hsh(xx + seed, yy // 2 + seed) % 13 == 0:
                    col = mix(col, (72, 42, 24), 0.38)
                col = _bevel(col, xx, yy, w, h, light, dark)
            elif mat in ("bronze", "bronze_dark", "gold_dark"):
                col = _metal_pixel(xx, yy, w, h, base, light, dark, seed, rust_chance=0.04, patina=True)
                if mat == "gold_dark" and (xx * 2 + yy) % 11 == 0:
                    col = mix(col, (236, 204, 116), 0.28)
            elif mat in ("leather", "leather_dark"):
                col = _leather_pixel(xx, yy, w, h, base, light, dark, seed)
            elif mat == "fur_dark":
                fine = (hsh(xx + seed * 3, yy * 5 + seed) % 100) / 100.0
                col = mix(dark, light, 0.38 + 0.30 * fine)
                if hsh(xx // 2 + seed, yy + seed) % 11 == 0:
                    col = mix(col, dark, 0.34)
                if yy == h - 1:
                    col = mix(col, dark, 0.36)
                col = _bevel(col, xx, yy, w, h, light, dark)
            elif mat in ("wood", "bow_wood", "arrow_shaft", "barrel_wood", "barrel_top", "shield_wood"):
                col = _wood_pixel(xx, yy, w, h, base, light, dark, seed,
                                  vertical=(mat in ("barrel_wood", "wood")),
                                  shield=(mat == "shield_wood"), face=face)
                if mat == "barrel_top":
                    if xx < 1 or yy < 1 or xx >= w - 1 or yy >= h - 1:
                        col = mix(col, (84, 84, 86), 0.55)
            elif mat in ("cloth", "cloth_dark", "cloth_moss", "cloth_moss_dark", "cloth_slate",
                         "cloth_slate_dark", "cloth_ochre", "cloth_ochre_dark", "cloth_king",
                         "cloth_king_dark", "cape", "cape_dark"):
                ornate = mat in ("cloth_king", "cape")
                col = _cloth_pixel(xx, yy, w, h, base, light, dark, seed, ornate=ornate)
            elif mat == "gem_red":
                d = abs((xx + 0.5) / max(1, w) - 0.35) + abs((yy + 0.5) / max(1, h) - 0.32)
                col = mix(light, base, min(1.0, d * 1.5))
                if xx == w // 3 and yy == h // 3:
                    col = (255, 214, 206)
                if xx == 0 or yy == 0 or xx >= w - 1 or yy >= h - 1:
                    col = mix(dark, col, 0.35)
            elif mat in ("rune_glow", "fuse_ember"):
                gx = (xx + 0.5) / max(1, w)
                gy = (yy + 0.5) / max(1, h)
                d = abs(gx - 0.5) + abs(gy - 0.5)
                col = mix(base, light, max(0.15, 1.0 - d * 1.5))
                if (xx + yy) % 3 == 0:
                    col = mix(col, light, 0.25)
                glow = True
            elif mat == "rope":
                col = mix(dark, light, 0.28 + 0.40 * (((xx + yy * 2 + seed) % 4) / 3.0))
                col = _bevel(col, xx, yy, w, h, light, dark)
            elif mat in ("string", "string_bright"):
                col = mix(base, light, 0.55 if (yy + seed) % 4 != 0 else 0.20)
                col = _bevel(col, xx, yy, w, h, light, dark)
            elif mat == "arrow_feather":
                col = mix(dark, light, 0.58) if (xx + yy + seed) % 2 == 0 else mix(base, dark, 0.26)
                if xx == 0 or xx == w - 1:
                    col = mix(col, light, 0.25)
            else:
                col = _bevel(mix(dark, light, 0.55 - 0.25 * ((yy + 0.5) / max(1, h))), xx, yy, w, h, light, dark)
            px[x0 + xx, y0 + yy] = (*col, 255)
            if gpx is not None and (glow or mat in GLOW_FULL):
                gcol = (255, 204, 126, 255) if mat == "fuse_ember" else (158, 238, 226, 255)
                gpx[x0 + xx, y0 + yy] = gcol


def paint_from_layout(layout, out_path, glow_path=None, size=TEX_SIZE):
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    glow = Image.new("RGBA", (size, size), (0, 0, 0, 0)) if glow_path else None
    px = img.load()
    gpx = glow.load() if glow else None
    for idx, (name, info) in enumerate(layout.items()):
        x0, y0 = info["uv"]
        dx, dy, dz = (int(round(v)) for v in info["size"])
        mat = info["mat"]
        rects = [
            ("up", x0 + dz, y0, dx, dz),
            ("down", x0 + dz + dx, y0, dx, dz),
            ("east", x0, y0 + dz, dz, dy),
            ("north", x0 + dz, y0 + dz, dx, dy),
            ("west", x0 + dz + dx, y0 + dz, dz, dy),
            ("south", x0 + 2 * dz + dx, y0 + dz, dx, dy),
        ]
        for face, rx, ry, rw, rh in rects:
            paint_rect(px, gpx, rx, ry, rw, rh, mat, face, idx + 1)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    img.save(out_path)
    if glow is not None:
        glow.save(glow_path)
    return img
