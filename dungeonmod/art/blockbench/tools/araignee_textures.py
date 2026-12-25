"""Peinture procédurale des atlas de l'Araignée de l'Intendant et des minis.

DA donjon médiéval sombre : chitine d'un violet-noir profond aux reflets froids,
marquages d'os ivoire, yeux et sablier dorsal embrasés d'un or cuivré, venin
vert acide sur les crochets, soie grise et poche à œufs laiteuse. Le glowmask
isole les yeux, le sablier, les veines de l'œuf et les pointes de venin.
"""
from __future__ import annotations

from PIL import Image

MAT = {
    "chitine": ((31, 21, 43), (86, 60, 114), (10, 6, 16)),
    "chitine_clair": ((47, 33, 66), (124, 92, 154), (18, 11, 28)),
    "chitine_dark": ((18, 12, 26), (54, 36, 76), (6, 3, 10)),
    "marquage": ((108, 92, 68), (176, 154, 118), (48, 38, 26)),
    "oeil": ((236, 118, 22), (255, 240, 176), (120, 42, 6)),
    "venin": ((88, 162, 42), (204, 252, 112), (34, 76, 16)),
    "venin_clair": ((160, 218, 88), (242, 255, 188), (68, 114, 28)),
    "sablier": ((192, 42, 24), (255, 148, 74), (86, 14, 8)),
    "sablier_clair": ((252, 164, 76), (255, 238, 190), (152, 76, 26)),
    "soie": ((172, 168, 156), (236, 234, 222), (98, 94, 86)),
    "soie_clair": ((204, 200, 188), (250, 248, 238), (124, 120, 110)),
    "soie_sombre": ((102, 100, 94), (164, 160, 148), (50, 48, 46)),
    "veine": ((176, 58, 50), (255, 150, 110), (88, 18, 18)),
    # Histoire : porcelaine fissurée, or terni, rubans de velours, bois de flèche
    "porcelaine": ((158, 148, 130), (216, 206, 186), (80, 70, 56)),
    "porcelaine_clair": ((188, 178, 158), (236, 228, 210), (104, 94, 78)),
    "porcelaine_ombre": ((104, 94, 80), (158, 146, 128), (48, 40, 32)),
    "or_ancien": ((136, 98, 38), (236, 194, 106), (68, 46, 18)),
    "lation_sombre": ((88, 66, 36), (158, 124, 72), (44, 30, 14)),
    "ruban": ((112, 22, 34), (194, 58, 68), (54, 8, 14)),
    "ruban_sombre": ((64, 12, 22), (122, 34, 42), (28, 4, 8)),
    "ruban_or": ((150, 112, 44), (244, 206, 118), (76, 52, 20)),
    "bois_fleche": ((82, 60, 36), (138, 106, 66), (38, 26, 14)),
    "plume_sombre": ((40, 38, 50), (96, 92, 114), (16, 14, 22)),
    "acier_brise": ((108, 116, 126), (192, 202, 214), (52, 58, 66)),
    "cicatrice": ((30, 18, 26), (104, 54, 42), (9, 5, 9)),
    "seve": ((128, 68, 26), (232, 148, 58), (58, 26, 10)),
    "larme": ((44, 140, 160), (176, 246, 250), (16, 62, 78)),
}
SIZE = 256
SIZE_MINI = 128

GLOW = {
    "oeil": (255, 208, 116, 255),
    "venin": (182, 255, 120, 255),
    "venin_clair": (214, 255, 164, 255),
    "sablier": (255, 150, 78, 255),
    "sablier_clair": (255, 212, 152, 255),
    "veine": (255, 116, 96, 255),
    "seve": (255, 168, 78, 255),
    "larme": (128, 238, 252, 255),
}


def hsh(x, y, seed=0):
    return ((x * 73856093) ^ (y * 19349663) ^ (seed * 83492791)) & 0xFFFFFFFF


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def _bevel(col, xx, yy, w, h, light, dark):
    if yy == 0:
        col = mix(col, light, 0.32)
    if xx == 0:
        col = mix(col, light, 0.15)
    if yy == h - 1:
        col = mix(col, dark, 0.46)
    if xx == w - 1:
        col = mix(col, dark, 0.26)
    if (xx in (0, w - 1)) and (yy in (0, h - 1)):
        col = mix(col, dark, 0.32)
    return col


def _chitine(xx, yy, w, h, base, light, dark, seed, clair=False):
    gx = (xx + 0.5) / max(1, w)
    gy = (yy + 0.5) / max(1, h)
    col = mix(dark, light, (0.62 if clair else 0.50) - 0.36 * gy)
    col = mix(col, base, 0.30)
    # plaques superposées : liserés sombres et reflets d'arête
    if h >= 5:
        if yy % 3 == 0:
            col = mix(col, dark, 0.36)
        elif yy % 3 == 1:
            col = mix(col, light, 0.13)
    # reflet spéculaire doux sur la courbure
    if abs(gx - 0.34) < 0.14 and gy < 0.62:
        col = mix(col, light, 0.18)
    # micro-pores et éclats de chitine
    c = hsh(xx // 2 + seed, yy // 2 + seed * 3, seed) % 100
    if c < 11:
        col = mix(col, dark, 0.28)
    elif c > 91:
        col = mix(col, light, 0.14)
    if w >= 4 and h >= 4 and (xx + yy + seed) % 17 == 0:
        col = mix(col, light, 0.20)
    return _bevel(col, xx, yy, w, h, light, dark)


def _marking(xx, yy, w, h, base, light, dark, seed):
    gy = (yy + 0.5) / max(1, h)
    col = mix(dark, light, 0.56 - 0.28 * gy)
    col = mix(col, base, 0.34)
    # craquelures d'ivoire / d'os et stries poussiéreuses
    if (xx + yy * 2 + seed) % 13 == 0:
        col = mix(col, dark, 0.44)
    if hsh(xx // 2 + seed, yy + seed, seed) % 19 == 0:
        col = mix(col, dark, 0.26)
    if hsh(xx + seed, yy // 2 + seed, seed) % 29 == 0:
        col = mix(col, light, 0.22)
    return _bevel(col, xx, yy, w, h, light, dark)


def _silk(xx, yy, w, h, base, light, dark, seed):
    gy = (yy + 0.5) / max(1, h)
    gx = (xx + 0.5) / max(1, w)
    col = mix(dark, light, 0.55 - 0.30 * gy)
    col = mix(col, base, 0.32)
    # filaments soyeux
    if (xx + seed) % 3 == 0:
        col = mix(col, light, 0.14)
    if hsh(xx // 2 + seed, yy // 2 + seed, seed) % 11 == 0:
        col = mix(col, dark, 0.24)
    if abs(gx - 0.4) < 0.18:
        col = mix(col, light, 0.12)
    return _bevel(col, xx, yy, w, h, light, dark)


def _porcelain(xx, yy, w, h, base, light, dark, seed, clair=False):
    gx = (xx + 0.5) / max(1, w)
    gy = (yy + 0.5) / max(1, h)
    col = mix(dark, light, (0.72 if clair else 0.62) - 0.30 * gy)
    col = mix(col, base, 0.34)
    # émail brillant : reflet spéculaire en haut à gauche
    if (0.18 < gx < 0.55 and gy < 0.42) or (xx == 0 and yy < h - 1):
        col = mix(col, (255, 255, 250), 0.30)
    # crasse dans les creux et micro-fissures
    if (xx + yy * 2 + seed) % 11 == 0:
        col = mix(col, dark, 0.30)
    if hsh(xx // 2 + seed, yy // 2 + seed, seed) % 23 == 0:
        col = mix(col, (92, 82, 68), 0.32)
    if yy == h - 1:
        col = mix(col, dark, 0.42)
    return _bevel(col, xx, yy, w, h, light, dark)


def _metal_old(xx, yy, w, h, base, light, dark, seed):
    gx = (xx + 0.5) / max(1, w)
    gy = (yy + 0.5) / max(1, h)
    col = mix(dark, light, 0.62 - 0.36 * gy)
    col = mix(col, base, 0.30)
    band = abs(gx - (0.30 + 0.10 * (1.0 - gy)))
    if band < 0.12:
        col = mix(col, light, 0.30)
    if (xx + yy + seed) % 9 == 0:
        col = mix(col, dark, 0.26)
    if hsh(xx // 2 + seed, yy // 2 + seed, seed) % 17 == 0:
        col = mix(col, (58, 96, 84), 0.22)
    return _bevel(col, xx, yy, w, h, light, dark)


def _cloth(xx, yy, w, h, base, light, dark, seed, pale=False):
    gx = (xx + 0.5) / max(1, w)
    gy = (yy + 0.5) / max(1, h)
    col = mix(dark, light, 0.55 - 0.25 * abs(gx - 0.42) * 2.0)
    col = mix(col, base, 0.30)
    if (xx + yy) % 3 == 0 or (xx - yy) % 3 == 0:
        col = mix(col, light, 0.16)
    if h >= 4 and yy == h - 1:
        col = mix(col, dark, 0.42)
    return _bevel(col, xx, yy, w, h, light, dark)


def _scar(xx, yy, w, h, base, light, dark, seed):
    gy = (yy + 0.5) / max(1, h)
    col = mix(dark, base, 0.45 + 0.25 * gy)
    if (xx + yy * 2 + seed) % 5 == 0:
        col = mix(col, light, 0.55)
    if hsh(xx + seed, yy * 2 + seed, seed) % 7 == 0:
        col = mix(col, (16, 8, 12), 0.60)
    return _bevel(col, xx, yy, w, h, light, dark)


def _glow(xx, yy, w, h, base, light, dark, seed):
    gx = (xx + 0.5) / max(1, w)
    gy = (yy + 0.5) / max(1, h)
    # cœur incandescent, bords plus sombres
    d = abs(gx - 0.45) * 0.9 + abs(gy - 0.42) * 0.9
    col = mix(light, base, min(1.0, d * 1.2))
    col = mix(col, dark, max(0.0, min(1.0, d * 0.75 - 0.25)))
    if hsh(xx + seed, yy + seed, seed) % 5 == 0:
        col = mix(col, light, 0.28)
    return _bevel(col, xx, yy, w, h, light, dark)


def paint_rect(px, gpx, x0, y0, w, h, mat, seed):
    w, h = int(round(w)), int(round(h))
    if w <= 0 or h <= 0:
        return
    base, light, dark = MAT[mat]
    for yy in range(h):
        for xx in range(w):
            if mat in ("chitine", "chitine_clair", "chitine_dark"):
                col = _chitine(xx, yy, w, h, base, light, dark, seed, mat == "chitine_clair")
            elif mat == "marquage":
                col = _marking(xx, yy, w, h, base, light, dark, seed)
            elif mat in ("soie", "soie_clair", "soie_sombre"):
                col = _silk(xx, yy, w, h, base, light, dark, seed)
            elif mat in ("porcelaine", "porcelaine_clair", "porcelaine_ombre"):
                col = _porcelain(xx, yy, w, h, base, light, dark, seed, mat == "porcelaine_clair")
            elif mat in ("or_ancien", "lation_sombre", "acier_brise", "ruban_or"):
                col = _metal_old(xx, yy, w, h, base, light, dark, seed)
            elif mat in ("ruban", "ruban_sombre", "plume_sombre"):
                col = _cloth(xx, yy, w, h, base, light, dark, seed)
            elif mat == "bois_fleche":
                col = mix(dark, light, 0.55 - 0.30 * ((yy + 0.5) / max(1, h)))
                if (xx + seed) % 3 == 0:
                    col = mix(col, dark, 0.35)
                col = _bevel(col, xx, yy, w, h, light, dark)
            elif mat == "cicatrice":
                col = _scar(xx, yy, w, h, base, light, dark, seed)
            else:
                col = _glow(xx, yy, w, h, base, light, dark, seed)
            px[x0 + xx, y0 + yy] = (*col, 255)
            if gpx is not None and mat in GLOW:
                gpx[x0 + xx, y0 + yy] = GLOW[mat]


def paint_from_layout(layout, out_path, glow_path=None, size=SIZE):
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
            paint_rect(px, gpx, rx, ry, rw, rh, mat, idx + 1)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    img.save(out_path)
    if glow is not None:
        glow.save(glow_path)
    return img
