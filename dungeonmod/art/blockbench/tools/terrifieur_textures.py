"""Peinture procédurale de l'atlas 256x256 et du glowmask du Terrifieur.

DA donjon médiéval sombre : bure noire bleutée aux plis profonds et bords
effilochés, capuche d'ombre, peau cadavérique gris-vert, métal argenté terni
et patiné, lueurs froides d'âme (yeux, gemmes et runes) dans le glowmask.
"""
from __future__ import annotations

from PIL import Image

TEX_SIZE = 256

MAT = {
    # Bure noire bleutée, plus sombre et plus spectrale
    "robe": ((27, 30, 40), (54, 60, 78), (12, 13, 19)),
    "robe_dark": ((17, 19, 27), (35, 39, 52), (7, 8, 12)),
    "robe_trim": ((40, 44, 58), (76, 82, 102), (18, 20, 28)),
    "robe_inner": ((7, 8, 12), (16, 18, 24), (2, 3, 5)),
    "wisp": ((22, 34, 42), (48, 72, 82), (8, 13, 17)),
    "wisp_dark": ((12, 20, 26), (28, 44, 52), (4, 8, 11)),
    # Peau cadavérique gris-vert, rongée de l'intérieur (sans sang)
    "pale_skin": ((136, 146, 130), (190, 198, 180), (76, 84, 74)),
    "pale_dark": ((96, 106, 94), (140, 148, 134), (50, 58, 52)),
    "pale_light": ((164, 172, 156), (214, 220, 204), (102, 112, 100)),
    "rot": ((36, 46, 36), (74, 90, 68), (10, 16, 10)),
    # Ombre / gouffre
    "void": ((5, 6, 9), (15, 17, 24), (1, 2, 3)),
    # Lueurs froides d'âme (glowmask)
    "soul_glow": ((66, 222, 194), (226, 255, 248), (12, 108, 94)),
    "silver_runes": ((46, 174, 160), (176, 252, 238), (16, 74, 68)),
    # Argent très terni
    "silver": ((98, 106, 114), (170, 178, 186), (48, 54, 62)),
    "silver_dark": ((58, 64, 72), (108, 116, 126), (26, 30, 36)),
    # Fourche : bois noirci et fer rongé de rouille
    "wood_dark": ((34, 25, 18), (62, 44, 28), (14, 10, 7)),
    "iron_rust": ((62, 64, 68), (128, 132, 138), (24, 24, 26)),
    "iron_dark": ((42, 46, 52), (84, 90, 98), (18, 20, 24)),
    "leather": ((76, 54, 36), (118, 84, 54), (38, 26, 18)),
    "leather_dark": ((48, 32, 22), (78, 54, 36), (24, 16, 12)),
}
FULL_GLOW = {"soul_glow", "silver_runes"}


def hsh(x, y, seed=0):
    return ((x * 73856093) ^ (y * 19349663) ^ (seed * 83492791)) & 0xFFFFFFFF


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return (
        int(round(a[0] + (b[0] - a[0]) * t)),
        int(round(a[1] + (b[1] - a[1]) * t)),
        int(round(a[2] + (b[2] - a[2]) * t)),
    )


def _bevel(col, xx, yy, w, h, light, dark):
    if yy == 0:
        col = mix(col, light, 0.30)
    if xx == 0:
        col = mix(col, light, 0.15)
    if yy == h - 1:
        col = mix(col, dark, 0.42)
    if xx == w - 1:
        col = mix(col, dark, 0.24)
    if (xx == 0 or xx == w - 1) and (yy == 0 or yy == h - 1):
        col = mix(col, dark, 0.30)
    return col


def _robe_pixel(xx, yy, w, h, base, light, dark, seed, trim=False, inner=False):
    gx = (xx + 0.5) / max(1, w)
    gy = (yy + 0.5) / max(1, h)
    col = mix(dark, light, 0.58 - 0.34 * gy)
    col = mix(col, base, 0.25)
    # grands plis verticaux irréguliers (bure lourde)
    fold_phase = (gx * (2.6 if w < 8 else 3.6) + 0.13 + (seed % 5) * 0.04) % 1.0
    if fold_phase < 0.16:
        col = mix(col, dark, 0.36)
    elif fold_phase < 0.26:
        col = mix(col, light, 0.13)
    elif fold_phase > 0.84:
        col = mix(col, light, 0.16)
    elif fold_phase > 0.90:
        col = mix(col, dark, 0.22)
    # trame discrète 2x2
    if ((xx // 2) + (yy // 2)) % 2 == 0:
        col = mix(col, light, 0.055)
    # déchirures et franges effilochées sur les bords bas / côtés
    if yy >= h - 2:
        col = mix(col, dark, 0.34)
    if yy == h - 1 and (xx + seed) % 3 == 0:
        col = mix(col, (8, 9, 12), 0.48)
    if w >= 4 and xx == 0 and (yy + seed) % 5 == 0:
        col = mix(col, dark, 0.38)
    # taches d'usure larges
    coarse = hsh(xx // 3 + seed, yy // 3 + seed * 2, seed) % 100
    if coarse < 10:
        col = mix(col, dark, 0.20)
    elif coarse > 93:
        col = mix(col, light, 0.13)
    if inner:
        col = mix(col, (5, 6, 9), 0.50)
    if trim:
        # galon de bure plus clair avec reflet froid sur les lisières
        if xx <= 1 or yy <= 1:
            col = mix(col, light, 0.24)
        if (xx + yy + seed) % 7 == 0:
            col = mix(col, (108, 126, 140), 0.28)
    return _bevel(col, xx, yy, w, h, light, dark)


def _wisp_pixel(xx, yy, w, h, base, light, dark, seed):
    gx = (xx + 0.5) / max(1, w)
    gy = (yy + 0.5) / max(1, h)
    # brume froide qui s'effiloche vers le bas
    col = mix(light, base, min(1.0, gy * 0.85))
    col = mix(col, dark, max(0.0, (gy - 0.55) * 1.15))
    streak = hsh(xx // 2 + seed, yy + seed * 3) % 100
    if streak < 18:
        col = mix(col, light, 0.26)
    elif streak > 84:
        col = mix(col, dark, 0.28)
    if (xx + seed) % 4 == 0 and gy > 0.25:
        col = mix(col, light, 0.10)
    if yy == h - 1 and (xx + seed) % 2 == 0:
        col = mix(col, (8, 14, 16), 0.30)
    return _bevel(col, xx, yy, w, h, light, dark)


def _skin_pixel(xx, yy, w, h, base, light, dark, seed, pale=False):
    gx = (xx + 0.5) / max(1, w)
    gy = (yy + 0.5) / max(1, h)
    col = mix(dark, light, 0.62 - 0.34 * gy)
    col = mix(col, base, 0.26)
    # modelé osseux : tempes/contours plus sombres, arêtes claires
    if gx < 0.20 or gx > 0.80:
        col = mix(col, dark, 0.24)
    if abs(gx - 0.5) < 0.14 and gy < 0.55 and pale:
        col = mix(col, light, 0.18)
    # veines bleu-vert très discrètes et taches cadavériques
    coarse = hsh(xx // 2 + seed, yy // 2 + seed * 3, seed) % 100
    if coarse < 12:
        col = mix(col, (116, 134, 124), 0.24)
    elif coarse > 90:
        col = mix(col, dark, 0.20)
    if w >= 4 and h >= 4 and hsh(xx + seed, yy * 2 + seed, seed + 3) % 31 == 0:
        col = mix(col, (60, 76, 64), 0.46)
    # veines noirâtres de décomposition intérieure (pas de sang)
    if w >= 4 and h >= 4 and (xx + yy * 2 + seed) % 13 == 0 and gy > 0.15:
        col = mix(col, (20, 28, 22), 0.50)
    if pale:
        col = mix(col, light, 0.12)
    return _bevel(col, xx, yy, w, h, light, dark)


def _metal_pixel(xx, yy, w, h, base, light, dark, seed):
    gx = (xx + 0.5) / max(1, w)
    gy = (yy + 0.5) / max(1, h)
    col = mix(dark, light, 0.62 - 0.34 * gy)
    col = mix(col, base, 0.28)
    band = abs(gx - (0.30 + 0.08 * (1.0 - gy)))
    if band < 0.10:
        col = mix(col, light, 0.28)
    elif band < 0.18:
        col = mix(col, light, 0.10)
    if (yy + seed) % 4 == 0:
        col = mix(col, dark, 0.10)
    # patine vert-de-gris et piqûres d'oxydation
    edge = gx < 0.22 or gx > 0.78 or gy > 0.74
    coarse = (hsh(xx // 2 + seed, yy // 2 + seed, seed) % 100) / 100.0
    if coarse < (0.24 if edge else 0.07):
        col = mix(col, (54, 104, 92), 0.36)
    if (xx + yy + seed) % 13 == 0:
        col = mix(col, light, 0.30)
    return _bevel(col, xx, yy, w, h, light, dark)


def _soul_pixel(xx, yy, w, h, base, light, dark, seed, rune=False):
    gx = (xx + 0.5) / max(1, w)
    gy = (yy + 0.5) / max(1, h)
    if rune:
        # motif de rune : lignes claires froides sur fond sombre
        line = (xx == w // 2 and 1 <= yy <= h - 2) or \
               (yy == h // 2 and 1 <= xx <= w - 2) or \
               ((xx == 1 or xx == w - 2) and (yy == 1 or yy == h - 2))
        col = mix(dark, base, 0.55) if not line else mix(base, light, 0.85)
        if not line and (xx + yy) % 2 == 0:
            col = mix(col, base, 0.35)
        return col
    # orbe d'âme : cœur blanc-vert, halo cyan, bord sombre
    d = abs(gx - 0.5) + abs(gy - 0.5)
    col = mix(light, base, min(1.0, d * 1.65))
    if d < 0.22:
        col = mix(col, (250, 255, 250), 0.75)
    if d > 0.72:
        col = mix(col, dark, 0.60)
    if (xx + yy) % 3 == 0 and d < 0.48:
        col = mix(col, light, 0.22)
    return col


def _wood_pixel(xx, yy, w, h, base, light, dark, seed, face):
    gx = (xx + 0.5) / max(1, w)
    gy = (yy + 0.5) / max(1, h)
    col = mix(dark, light, 0.46 - 0.22 * gy)
    col = mix(col, base, 0.30)
    # veinage sombre le long du fût
    grain = hsh(xx * 3 + seed, yy // 3 + seed, seed) % 100
    if grain < 16:
        col = mix(col, dark, 0.34)
    elif grain > 88:
        col = mix(col, light, 0.18)
    if (xx + yy + seed) % 11 == 0:
        col = mix(col, dark, 0.26)
    return _bevel(col, xx, yy, w, h, light, dark)


def _rust_pixel(xx, yy, w, h, base, light, dark, seed):
    gx = (xx + 0.5) / max(1, w)
    gy = (yy + 0.5) / max(1, h)
    col = mix(dark, light, 0.58 - 0.30 * gy)
    col = mix(col, base, 0.26)
    # piqûres de rouille brun-orangé et vert-de-gris, sans sang
    c = hsh(xx // 2 + seed, yy // 2 + seed * 3, seed) % 100
    if c < 26:
        col = mix(col, (116, 70, 38), 0.42)
    elif c > 82:
        col = mix(col, (58, 92, 82), 0.32)
    if (xx + seed) % 5 == 0 and gy > 0.15:
        col = mix(col, dark, 0.20)
    if (xx + yy + seed) % 17 == 0:
        col = mix(col, light, 0.34)
    return _bevel(col, xx, yy, w, h, light, dark)


def _rot_pixel(xx, yy, w, h, base, light, dark, seed):
    gx = (xx + 0.5) / max(1, w)
    gy = (yy + 0.5) / max(1, h)
    col = mix(dark, base, 0.48)
    # chairs nécrosées, crevasses et petits creux noirs
    c = hsh(xx * 5 + seed, yy * 3 + seed * 2, seed) % 100
    if c < 24:
        col = mix(col, dark, 0.55)
    elif c > 84:
        col = mix(col, light, 0.26)
    if (xx + yy * 2 + seed) % 9 == 0:
        col = mix(col, (4, 7, 5), 0.55)
    if w >= 3 and h >= 3 and (xx == 1 or xx == w - 2) and gy > 0.25 and gy < 0.8:
        col = mix(col, (6, 10, 7), 0.32)
    return _bevel(col, xx, yy, w, h, light, dark)


def paint_rect(px, gpx, x0, y0, w, h, mat, face, seed):
    w, h = int(round(w)), int(round(h))
    if w <= 0 or h <= 0:
        return
    base, light, dark = MAT[mat]
    glow = False
    for yy in range(h):
        for xx in range(w):
            if mat in ("robe", "robe_dark", "robe_trim", "robe_inner"):
                col = _robe_pixel(xx, yy, w, h, base, light, dark, seed,
                                  trim=(mat == "robe_trim"), inner=(mat == "robe_inner"))
            elif mat in ("wisp", "wisp_dark"):
                col = _wisp_pixel(xx, yy, w, h, base, light, dark, seed)
            elif mat in ("pale_skin", "pale_dark", "pale_light"):
                col = _skin_pixel(xx, yy, w, h, base, light, dark, seed,
                                  pale=(mat == "pale_light"))
            elif mat == "void":
                v = (hsh(xx + seed, yy * 2 + seed, seed) % 100) / 100.0
                col = mix(dark, base, 0.25 + 0.35 * v)
            elif mat in ("wood_dark",):
                col = _wood_pixel(xx, yy, w, h, base, light, dark, seed, face)
            elif mat in ("iron_rust",):
                col = _rust_pixel(xx, yy, w, h, base, light, dark, seed)
            elif mat == "rot":
                col = _rot_pixel(xx, yy, w, h, base, light, dark, seed)
            elif mat in ("leather", "leather_dark"):
                col = mix(dark, light, 0.48 - 0.22 * ((yy + 0.5) / max(1, h)))
                if hsh(xx // 2 + seed, yy // 2 + seed, seed) % 17 == 0:
                    col = mix(col, dark, 0.24)
                if w >= 4 and (xx == 1 or xx == w - 2) and 1 < yy < h - 2 and yy % 2 == 0:
                    col = mix(col, (146, 120, 82), 0.40)
                col = _bevel(col, xx, yy, w, h, light, dark)
            elif mat in ("silver", "silver_dark"):
                col = _metal_pixel(xx, yy, w, h, base, light, dark, seed)
            elif mat == "soul_glow":
                col = _soul_pixel(xx, yy, w, h, base, light, dark, seed, rune=False)
                glow = True
            elif mat == "silver_runes":
                col = _soul_pixel(xx, yy, w, h, base, light, dark, seed, rune=True)
                glow = True
            else:
                col = mix(dark, light, 0.55 - 0.25 * ((yy + 0.5) / max(1, h)))
                col = _bevel(col, xx, yy, w, h, light, dark)
            px[x0 + xx, y0 + yy] = (*col, 255)
            if gpx is not None and (glow or mat in FULL_GLOW):
                if mat == "soul_glow":
                    gcol = (188, 255, 244, 255)
                else:
                    gcol = (148, 246, 230, 255)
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
