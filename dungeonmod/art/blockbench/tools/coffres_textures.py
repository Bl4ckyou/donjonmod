"""Peinture procédurale des atlas 128x128 des quatre coffres de récompense.

Chaque cube reçoit son rectangle UV (Box-UV Blockbench) et sa matière est
peinte pixel par pixel : bois à planches, métaux brossés avec biseau et rivets,
os, velours pourpre, gemmes et emblèmes pixel art (taureau du Minotaure,
écusson du miniboss, couronne du Roi). Le rendu reste lisible en jeu, dans
l'identité sobre de Minecraft, tout en étant plus riche que le coffre vanilla.
"""
from __future__ import annotations

from PIL import Image

TEX = 128


def hsh(x, y, seed=0):
    return ((x * 73856093) ^ (y * 19349663) ^ (seed * 83492791)) & 0xFFFFFFFF


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


MATS = {
    # bois : base, reflet, ombre (plus chauds et lisibles que l'ancien set)
    "bois_sombre": ((82, 55, 33), (124, 86, 52), (50, 32, 18)),
    "bois_clair": ((112, 78, 46), (158, 112, 68), (72, 48, 28)),
    "bois_sombre_clair": ((96, 66, 40), (138, 98, 60), (60, 40, 24)),
    "bois_noyer": ((68, 45, 30), (102, 70, 46), (42, 27, 18)),
    "bois_noyer_clair": ((86, 58, 38), (124, 86, 56), (54, 35, 23)),
    "bois_royal": ((70, 40, 30), (106, 64, 46), (44, 24, 18)),
    "bois_royal_clair": ((90, 52, 38), (132, 80, 56), (58, 32, 24)),
    # métaux : base, reflet, ombre
    "fer": ((108, 116, 124), (156, 166, 174), (70, 78, 86)),
    "fer_sombre": ((58, 64, 72), (94, 102, 110), (36, 40, 46)),
    "laiton": ((160, 122, 62), (220, 178, 102), (106, 78, 38)),
    "laiton_sombre": ((120, 90, 46), (170, 134, 78), (80, 58, 30)),
    "bronze": ((154, 108, 56), (214, 164, 94), (102, 68, 36)),
    "bronze_sombre": ((112, 78, 42), (160, 116, 66), (72, 48, 26)),
    "or": ((206, 160, 54), (255, 224, 124), (146, 106, 34)),
    "or_sombre": ((164, 124, 42), (224, 186, 88), (112, 80, 26)),
    "os": ((192, 182, 152), (234, 224, 192), (142, 132, 104)),
    "tissu_rouge": ((118, 24, 32), (172, 46, 54), (74, 12, 20)),
    "noir": ((18, 16, 16), (34, 30, 28), (8, 7, 7)),
    "bois_ebene": ((46, 33, 50), (88, 66, 94), (22, 15, 25)),
    "bois_ebene_clair": ((66, 48, 72), (116, 90, 124), (34, 23, 40)),
    "argent": ((146, 154, 164), (214, 222, 232), (82, 88, 98)),
    "argent_sombre": ((86, 92, 102), (148, 156, 166), (46, 50, 58)),
    "soie_grise": ((148, 146, 138), (214, 212, 202), (80, 78, 74)),
    "gemme_ambre": ((206, 118, 32), (255, 204, 108), (100, 50, 12)),
}

METALS = {
    "fer", "fer_sombre", "laiton", "laiton_sombre",
    "bronze", "bronze_sombre", "or", "or_sombre", "argent", "argent_sombre",
}
WARM_METALS = {"laiton", "laiton_sombre", "bronze", "bronze_sombre", "or", "or_sombre"}

SERRURE_BASE = {
    "serrure_fer": ("fer", None),
    "serrure_laiton": ("laiton", None),
    "serrure_bronze": ("bronze", "gemme_rouge"),
    "serrure_or": ("or", "gemme_verte"),
    "serrure_argent": ("argent", "gemme_ambre"),
}

# Motifs 8x4 pixels des emblèmes frontaux (`.` = fond, autres = palette).
EMBLEM_PATTERNS = {
    "embleme_minotaure": (
        [
            "H......H",
            "HH.BB.HH",
            ".BBBBBB.",
            "..RBBR..",
        ],
        {
            ".": (52, 34, 24),
            "H": (232, 222, 190),
            "B": (206, 158, 90),
            "R": (224, 76, 76),
        },
    ),
    "embleme_miniboss": (
        [
            ".BBBBBB.",
            "BB.ss.BB",
            ".B.ss.B.",
            "..BBBB..",
        ],
        {
            ".": (42, 40, 38),
            "B": (214, 174, 100),
            "s": (156, 170, 182),
        },
    ),
    "embleme_roi": (
        [
            "G..GG..G",
            "GG.GG.GG",
            "GGGGGGGG",
            "gg.EE.gg",
        ],
        {
            ".": (94, 22, 28),
            "G": (250, 212, 100),
            "g": (182, 138, 50),
            "E": (82, 204, 138),
        },
    ),
    "embleme_araignee": (
        [
            "B.GGGG.B",
            ".B.GG.B.",
            ".B.GG.B.",
            "B.GGGG.B",
        ],
        {
            ".": (38, 26, 42),
            "B": (226, 214, 184),
            "G": (255, 178, 72),
        },
    ),
}


def _metal_color(mat, base, light, dark, xx, yy, w, h, gx, gy, seed, fine):
    col = mix(dark, light, 0.55 - 0.35 * gy)
    # brossage horizontal discret
    if yy % 3 == 0:
        col = mix(col, light, 0.06)
    elif yy % 3 == 2:
        col = mix(col, dark, 0.05)
    # reflet vertical doux
    band = abs(gx - 0.32)
    if band < 0.16:
        col = mix(col, light, (0.16 - band) * 0.9)
    if mat in WARM_METALS and (xx + yy * 2 + seed) % 11 == 0:
        col = mix(col, (255, 246, 204), 0.22)
    # biseau 1 px
    if yy == 0:
        col = mix(col, light, 0.30)
    elif yy == h - 1:
        col = mix(col, dark, 0.28)
    if xx == 0:
        col = mix(col, light, 0.16)
    elif xx == w - 1:
        col = mix(col, dark, 0.18)
    # rivets aux coins des faces assez grandes
    if w >= 4 and h >= 4 and xx in (1, w - 2) and yy in (1, h - 2):
        col = mix(col, light, 0.42) if (xx + yy) % 2 else mix(col, dark, 0.32)
    # patine très légère
    if fine > 0.94:
        col = mix(col, dark, 0.10)
    elif fine < 0.04:
        col = mix(col, light, 0.08)
    return col


def paint_lock(img, x0, y0, w, h, mat):
    base_mat, gem_mat = SERRURE_BASE[mat]
    paint_face(img, x0, y0, w, h, base_mat, face="south", cube=mat)
    px = img.load()
    base, light, dark = MATS[base_mat]
    for yy in range(h):
        for xx in range(w):
            u = (xx + 0.5) / max(1, w)
            v = (yy + 0.5) / max(1, h)
            col = mix(base, light, 0.45 - 0.30 * v)
            c = None
            if xx in (0, w - 1) or yy in (0, h - 1):
                col = mix(dark, base, 0.35)
            elif gem_mat is not None:
                if abs(u - 0.5) * 1.0 + abs(v - 0.55) * 0.8 <= 0.34:
                    if gem_mat == "gemme_rouge":
                        gb, gl, gd = (176, 32, 44), (250, 100, 96), (104, 16, 24)
                    elif gem_mat == "gemme_ambre":
                        gb, gl, gd = (208, 120, 34), (255, 204, 108), (102, 52, 12)
                    else:
                        gb, gl, gd = (40, 160, 102), (116, 234, 164), (22, 90, 56)
                    c = gl if (xx + yy) % 2 == 0 else gb
                    if xx == int(w * 0.35) and yy == int(h * 0.35):
                        c = mix(gl, (255, 255, 255), 0.45)
                elif abs(u - 0.5) <= 0.10 and v >= 0.55:
                    c = dark
            else:
                if abs(u - 0.5) <= 0.13 and 0.22 <= v <= 0.62:
                    c = (20, 16, 14)
                elif (u - 0.5) ** 2 * (w / h) ** 2 + (v - 0.72) ** 2 <= 0.035:
                    c = (20, 16, 14)
            if c is not None:
                col = c
            px[x0 + xx, y0 + yy] = (*col, 255)


def _emblem_pixel(img, x0, y0, w, h, mat, face):
    pattern, palette = EMBLEM_PATTERNS[mat]
    bg = palette["."]
    px = img.load()
    if face != "north":
        for yy in range(h):
            for xx in range(w):
                edge = xx == 0 or yy == 0 or xx == w - 1 or yy == h - 1
                col = mix(bg, (0, 0, 0), 0.35) if edge else bg
                px[x0 + xx, y0 + yy] = (*col, 255)
        return
    ph, pw = len(pattern), len(pattern[0])
    for yy in range(h):
        for xx in range(w):
            gx = min(pw - 1, int(xx * pw / max(1, w)))
            gy = min(ph - 1, int(yy * ph / max(1, h)))
            col = palette[pattern[gy][gx]]
            px[x0 + xx, y0 + yy] = (*col, 255)


def paint_face(img, x0, y0, w, h, mat, seed=0, face="north", cube=""):
    if w <= 0 or h <= 0:
        return
    px = img.load()
    if mat in SERRURE_BASE:
        if face == "north":
            paint_lock(img, x0, y0, w, h, mat)
        else:
            paint_face(img, x0, y0, w, h, SERRURE_BASE[mat][0], seed, face, cube)
        return
    if mat in EMBLEM_PATTERNS:
        _emblem_pixel(img, x0, y0, w, h, mat, face)
        return
    base, light, dark = MATS.get(mat, ((120, 120, 120), (150, 150, 150), (90, 90, 90)))
    for yy in range(h):
        for xx in range(w):
            gy = yy / max(1, h - 1)
            gx = xx / max(1, w - 1)
            n = hsh(xx + seed * 13, yy + seed * 7, seed)
            fine = (n % 100) / 100.0
            if mat.startswith("bois"):
                col = mix(dark, light, 0.50 - 0.25 * gy)
                if h >= 6:
                    seam = yy % 4 == 0
                elif h >= 3:
                    seam = yy == h // 2
                else:
                    seam = False
                if seam:
                    col = mix(col, dark, 0.50)
                elif h >= 6 and yy % 4 == 1:
                    col = mix(col, light, 0.16)
                if (hsh(xx // 2 + seed, yy, seed) % 9) == 0:
                    col = mix(col, dark, 0.16)
                if (hsh(xx // 3 + seed, yy + seed, seed) % 11) == 0:
                    col = mix(col, light, 0.12)
                if yy == 0:
                    col = mix(col, light, 0.24)
                elif yy == h - 1:
                    col = mix(col, dark, 0.30)
                if xx == 0:
                    col = mix(col, light, 0.10)
                elif xx == w - 1:
                    col = mix(col, dark, 0.16)
            elif mat in METALS:
                col = _metal_color(mat, base, light, dark, xx, yy, w, h, gx, gy, seed, fine)
            elif mat == "os":
                col = mix(dark, light, 0.55 - 0.30 * gy)
                if (xx * 5 + yy * 3 + seed) % 11 == 0:
                    col = mix(col, dark, 0.28)
                if yy == 0:
                    col = mix(col, light, 0.35)
                if fine > 0.86:
                    col = mix(col, dark, 0.18)
            elif mat == "tissu_rouge":
                col = mix(dark, light, 0.52 - 0.30 * abs(gx - 0.45) * 2)
                if (xx + yy) % 4 == 0 or (xx - yy) % 4 == 0:
                    col = mix(col, light, 0.14)
                if yy == 0 or yy == h - 1:
                    col = mix(col, dark, 0.25)
                if xx == 0 or xx == w - 1:
                    col = mix(col, dark, 0.15)
            elif mat in ("gemme_rouge", "gemme_verte", "gemme_ambre"):
                if mat == "gemme_rouge":
                    gb, gl, gd = (170, 30, 42), (248, 96, 92), (96, 14, 22)
                elif mat == "gemme_ambre":
                    gb, gl, gd = (206, 118, 32), (255, 204, 108), (100, 50, 12)
                else:
                    gb, gl, gd = (44, 168, 104), (124, 236, 168), (22, 92, 56)
                d = abs(xx - (w - 1) * 0.35) / max(1, w) + abs(yy - (h - 1) * 0.32) / max(1, h)
                col = mix(gl, gb, min(1.0, d * 1.6))
                if xx == 0 or yy == 0 or xx == w - 1 or yy == h - 1:
                    col = mix(gd, col, 0.35)
                if w >= 2 and h >= 2 and xx == max(0, w // 3) and yy == max(0, h // 3):
                    col = mix(gl, (255, 255, 255), 0.5)
            elif mat == "noir":
                col = mix(dark, base, 0.35 + 0.3 * gy)
            else:
                col = mix(dark, light, 0.5 - 0.2 * gy + (fine - 0.5) * 0.15)
            px[x0 + xx, y0 + yy] = (*col, 255)


def paint_atlas(layout, out_path):
    img = Image.new("RGBA", (TEX, TEX), (0, 0, 0, 0))
    for idx, (name, info) in enumerate(layout.items()):
        u, v = info["uv"]
        dx, dy, dz = info["size"]
        mat = info["mat"]
        dx, dy, dz = int(round(dx)), int(round(dy)), int(round(dz))
        u, v = int(round(u)), int(round(v))
        rects = [
            ("up", u + dz, v, dx, dz),
            ("down", u + dz + dx, v, dx, dz),
            ("east", u, v + dz, dz, dy),
            ("north", u + dz, v + dz, dx, dy),
            ("west", u + dz + dx, v + dz, dz, dy),
            ("south", u + 2 * dz + dx, v + dz, dx, dy),
        ]
        for face, fu, fv, fw, fh in rects:
            paint_face(img, fu, fv, fw, fh, mat, seed=idx + 1, face=face, cube=name)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    img.save(out_path)
    return img
