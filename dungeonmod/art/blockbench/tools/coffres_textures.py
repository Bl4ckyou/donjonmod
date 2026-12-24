"""Peinture procédurale des atlas 128x128 des quatre coffres de récompense.

Chaque cube reçoit son rectangle UV (Box-UV Blockbench) et sa matière est
peinte pixel par pixel : bois, fer forgé, laiton, bronze, or, os, drap, gemmes
et plaques d'emblème (labyrinthe/cornes du Minotaure, couronne du Roi,
écusson du miniboss). Le rendu reste volontairement sobre, lisible en jeu et
proche de l'identité Minecraft.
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
    "bois_sombre": ((60, 42, 27), (86, 61, 39), (38, 25, 16)),
    "bois_clair": ((78, 55, 35), (108, 78, 49), (52, 36, 22)),
    "bois_sombre_clair": ((72, 50, 32), (100, 72, 45), (48, 32, 20)),
    "bois_noyer": ((46, 33, 25), (68, 49, 36), (30, 20, 15)),
    "bois_noyer_clair": ((58, 42, 31), (84, 62, 46), (38, 26, 19)),
    "bois_royal": ((52, 32, 26), (78, 49, 38), (32, 19, 16)),
    "bois_royal_clair": ((66, 41, 32), (94, 61, 46), (44, 26, 20)),
    "fer": ((100, 108, 114), (142, 152, 158), (68, 74, 80)),
    "fer_sombre": ((54, 60, 66), (84, 92, 98), (34, 38, 42)),
    "laiton": ((150, 114, 58), (204, 164, 94), (104, 76, 36)),
    "laiton_sombre": ((112, 84, 44), (158, 124, 72), (78, 56, 28)),
    "bronze": ((146, 102, 52), (198, 150, 84), (100, 66, 34)),
    "bronze_sombre": ((104, 72, 38), (148, 108, 60), (70, 46, 24)),
    "or": ((196, 150, 48), (248, 210, 104), (138, 98, 30)),
    "or_sombre": ((158, 116, 38), (210, 168, 78), (108, 76, 24)),
    "os": ((184, 174, 144), (224, 214, 182), (142, 132, 104)),
    "tissu_rouge": ((98, 24, 30), (144, 42, 46), (62, 14, 20)),
    "noir": ((18, 16, 16), (34, 30, 28), (8, 7, 7)),
}


def paint_face(img, x0, y0, w, h, mat, seed=0, face="north", cube=""):
    if w <= 0 or h <= 0:
        return
    px = img.load()
    base, light, dark = MATS.get(mat, ((120, 120, 120), (150, 150, 150), (90, 90, 90)))
    emblem = mat in ("embleme_minotaure", "embleme_roi", "embleme_miniboss")
    if emblem:
        paint_emblem(img, x0, y0, w, h, mat, face)
        return
    for yy in range(h):
        for xx in range(w):
            gy = yy / max(1, h - 1)
            gx = xx / max(1, w - 1)
            n = hsh(xx + seed * 13, yy + seed * 7, seed)
            fine = (n % 100) / 100.0
            coarse = (hsh(xx // 2 + seed, yy // 2 + seed) % 100) / 100.0
            col = mix(dark, light, 0.45 - 0.25 * gy + (0.12 if face == "up" else 0.0))
            if mat.startswith("bois"):
                seam = (yy % 4 == 3) or (h <= 4 and yy == h - 1)
                if seam:
                    col = mix(col, dark, 0.55)
                elif yy % 4 == 0:
                    col = mix(col, light, 0.18)
                # veine du bois
                if (n % 17) == 0:
                    col = mix(col, dark, 0.30)
                elif (n % 23) == 0:
                    col = mix(col, light, 0.18)
                if xx == 0 or xx == w - 1:
                    col = mix(col, dark, 0.16)
            elif mat in ("fer", "fer_sombre", "laiton", "laiton_sombre", "bronze", "bronze_sombre", "or", "or_sombre"):
                # métal brossé : stries fines + reflet haut
                if (xx + yy * 3) % 7 == 0:
                    col = mix(col, light, 0.22)
                if fine < 0.12:
                    col = mix(col, dark, 0.22)
                elif fine > 0.88:
                    col = mix(col, light, 0.30)
                if yy == 0:
                    col = mix(col, light, 0.40)
                elif yy == h - 1:
                    col = mix(col, dark, 0.38)
                if mat in ("or", "or_sombre", "laiton", "laiton_sombre", "bronze"):
                    if (xx - yy + seed) % 9 == 0:
                        col = mix(col, (255, 244, 194), 0.25)
                # têtes de rivet aux extrémités des bandes étroites
                if w <= 3 and h >= 5 and yy in (0, h - 1):
                    col = mix(col, light, 0.35)
            elif mat == "os":
                if (xx * 5 + yy * 3 + seed) % 11 == 0:
                    col = mix(col, dark, 0.28)
                if yy == 0:
                    col = mix(col, light, 0.35)
                if coarse > 0.82:
                    col = mix(col, dark, 0.22)
            elif mat == "tissu_rouge":
                weave = (xx % 3 == 0) ^ (yy % 3 == 0)
                col = mix(col, light if weave else dark, 0.16)
                if yy == 0 or yy == h - 1:
                    col = mix(col, dark, 0.25)
            elif mat in ("gemme_rouge", "gemme_verte"):
                if mat == "gemme_rouge":
                    gb, gl, gd = (170, 30, 42), (248, 96, 92), (96, 14, 22)
                else:
                    gb, gl, gd = (38, 156, 98), (112, 230, 160), (20, 86, 54)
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


def _put(img, x0, y0, w, h, u, v, color):
    xx = x0 + int(round(u * (w - 1)))
    yy = y0 + int(round(v * (h - 1)))
    if x0 <= xx < x0 + w and y0 <= yy < y0 + h:
        img.putpixel((xx, yy), (*color, 255))


def _fill(img, x0, y0, w, h, bg, detail=None):
    for yy in range(h):
        for xx in range(w):
            c = bg
            if detail and detail(xx / max(1, w - 1), yy / max(1, h - 1), xx, yy):
                c = detail(xx / max(1, w - 1), yy / max(1, h - 1), xx, yy)
            img.putpixel((x0 + xx, y0 + yy), (*c, 255))


def paint_emblem(img, x0, y0, w, h, mat, face):
    # fond + bord métallique
    if mat == "embleme_minotaure":
        bg, border, accent, glow = (58, 40, 26), (176, 126, 62), (222, 186, 112), (182, 48, 46)
    elif mat == "embleme_roi":
        bg, border, accent, glow = (72, 22, 26), (228, 180, 74), (255, 224, 128), (42, 166, 102)
    else:
        bg, border, accent, glow = (44, 40, 38), (180, 140, 78), (224, 190, 120), (130, 144, 152)
    for yy in range(h):
        for xx in range(w):
            edge = xx == 0 or yy == 0 or xx == w - 1 or yy == h - 1
            seam = (mat == "embleme_roi" and (xx + yy) % 7 == 0) or (mat != "embleme_roi" and yy % 5 == 4)
            c = border if edge else bg
            if edge and (xx + yy) % 5 == 0:
                c = accent
            elif not edge and seam:
                c = mix(bg, (20, 14, 12), 0.35)
            img.putpixel((x0 + xx, y0 + yy), (*c, 255))
    if face != "north":
        return
    # motifs dessinés en coordonnées normalisées (0..1)
    def dot(u, v, c=accent, r=0.055):
        _put(img, x0, y0, w, h, u, v, c)
        for du, dv in ((r, 0), (-r, 0), (0, r), (0, -r)):
            _put(img, x0, y0, w, h, u + du, v + dv, c)

    if mat == "embleme_minotaure":
        # cornes de taureau stylisées + front
        for u, v in ((0.22, 0.32), (0.22, 0.42), (0.28, 0.26), (0.34, 0.40), (0.34, 0.50),
                     (0.78, 0.32), (0.78, 0.42), (0.72, 0.26), (0.66, 0.40), (0.66, 0.50),
                     (0.46, 0.42), (0.54, 0.42), (0.50, 0.50), (0.46, 0.58), (0.54, 0.58),
                     (0.40, 0.66), (0.60, 0.66), (0.50, 0.74)):
            dot(u, v, accent)
        dot(0.42, 0.47, glow)
        dot(0.58, 0.47, glow)
        for u in (0.18, 0.26, 0.34, 0.42, 0.50, 0.58, 0.66, 0.74, 0.82):
            _put(img, x0, y0, w, h, u, 0.86, border)
    elif mat == "embleme_roi":
        # couronne à trois pointes + gemme
        for u, v in ((0.24, 0.56), (0.24, 0.46), (0.24, 0.36),
                     (0.50, 0.50), (0.50, 0.40), (0.50, 0.30),
                     (0.76, 0.56), (0.76, 0.46), (0.76, 0.36)):
            dot(u, v, accent) if u == 0.50 else _put(img, x0, y0, w, h, u, v, accent)
        for u in (0.26, 0.32, 0.38, 0.44, 0.50, 0.56, 0.62, 0.68, 0.74):
            _put(img, x0, y0, w, h, u, 0.66, accent)
        for u in (0.30, 0.38, 0.44, 0.56, 0.62, 0.70):
            _put(img, x0, y0, w, h, u, 0.74, accent)
        _put(img, x0, y0, w, h, 0.50, 0.56, glow)
        _put(img, x0, y0, w, h, 0.36, 0.60, glow)
        _put(img, x0, y0, w, h, 0.64, 0.60, glow)
    else:
        # écusson miniboss : losange + chevrons
        for u, v in ((0.50, 0.28), (0.42, 0.38), (0.58, 0.38), (0.34, 0.48), (0.66, 0.48),
                     (0.26, 0.58), (0.74, 0.58), (0.34, 0.68), (0.66, 0.68), (0.42, 0.78), (0.58, 0.78),
                     (0.50, 0.86)):
            _put(img, x0, y0, w, h, u, v, accent if v != 0.58 else glow)
        for u, v in ((0.50, 0.44), (0.50, 0.54), (0.50, 0.64)):
            _put(img, x0, y0, w, h, u, v, border)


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
