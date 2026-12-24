"""Peinture procédurale des atlas 256x256 des six squelettes du donjon P3."""
from __future__ import annotations

from PIL import Image

TEX_SIZE = 256

MAT = {
    "bone": ((196, 186, 154), (228, 218, 188), (142, 132, 106)),
    "bone_dark": ((160, 148, 120), (190, 178, 148), (112, 100, 78)),
    "skull": ((204, 194, 162), (236, 226, 194), (148, 138, 110)),
    "cloth": ((86, 74, 58), (112, 96, 76), (58, 48, 38)),
    "cloth_dark": ((62, 52, 40), (84, 70, 54), (40, 32, 24)),
    "leather": ((96, 62, 40), (126, 84, 54), (66, 40, 26)),
    "leather_dark": ((68, 42, 28), (92, 58, 38), (46, 28, 18)),
    "iron": ((134, 142, 150), (178, 188, 196), (86, 94, 102)),
    "iron_dark": ((74, 80, 90), (108, 116, 126), (46, 50, 58)),
    "rust": ((128, 78, 46), (164, 104, 60), (86, 50, 30)),
    "wood": ((114, 80, 46), (148, 104, 60), (78, 52, 30)),
    "shield_wood": ((98, 66, 38), (134, 92, 52), (66, 42, 24)),
    "shield_iron": ((134, 142, 150), (178, 188, 196), (86, 94, 102)),
    "barrel_wood": ((122, 80, 44), (158, 104, 58), (86, 54, 30)),
    "barrel_hoop": ((76, 80, 86), (116, 122, 130), (48, 52, 58)),
    "string": ((208, 200, 180), (236, 228, 210), (164, 156, 138)),
    "hood": ((48, 74, 50), (72, 106, 72), (30, 46, 32)),
    "hood_dark": ((34, 54, 38), (52, 78, 54), (22, 34, 24)),
    "arrow_feather": ((188, 180, 160), (228, 220, 200), (142, 134, 116)),
    "cloth_blue": ((50, 64, 98), (76, 96, 142), (32, 42, 66)),
    "cloth_blue_dark": ((34, 46, 70), (54, 70, 104), (20, 28, 46)),
    "cloth_ochre": ((142, 100, 56), (178, 128, 72), (100, 68, 36)),
    "cloth_ochre_dark": ((106, 74, 42), (136, 94, 54), (72, 48, 26)),
    "cloth_king": ((98, 26, 32), (142, 44, 48), (64, 14, 20)),
    "cloth_king_dark": ((70, 18, 24), (100, 30, 34), (44, 10, 14)),
    "cape": ((122, 28, 36), (166, 48, 54), (80, 16, 22)),
    "cape_dark": ((84, 18, 24), (114, 32, 38), (54, 10, 16)),
    "gold": ((200, 156, 54), (250, 212, 110), (140, 102, 34)),
    "gold_dark": ((150, 112, 42), (206, 164, 78), (100, 72, 26)),
    "gem": ((46, 170, 106), (128, 238, 172), (24, 94, 58)),
}


def hsh(x, y, seed=0):
    return ((x * 73856093) ^ (y * 19349663) ^ (seed * 83492791)) & 0xFFFFFFFF


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


def _skull_pixel(base, light, dark, u, v, face):
    col = base
    if face == "north":
        eyes = 0.14 <= v <= 0.54 and (u <= 0.36 or u >= 0.64)
        nose = 0.56 <= v <= 0.78 and abs(u - 0.5) <= 0.14
        mouth = v >= 0.82
        if eyes:
            col = mix(dark, (34, 26, 24), 0.72)
        elif nose:
            col = mix(dark, (34, 26, 24), 0.65)
        elif mouth:
            col = mix(light, dark, 0.30) if int(u * 8) % 2 == 0 else mix(dark, (34, 26, 24), 0.55)
    return col


def paint_rect(px, x0, y0, w, h, mat, face):
    w, h = int(round(w)), int(round(h))
    if w <= 0 or h <= 0:
        return
    base, light, dark = MAT.get(mat, ((120, 120, 120), (150, 150, 150), (90, 90, 90)))
    for yy in range(h):
        for xx in range(w):
            gy = (yy + 0.5) / max(1, h)
            gx = (xx + 0.5) / max(1, w)
            n = hsh(xx + x0 * 3, yy + y0 * 5)
            fine = (n % 100) / 100.0
            col = mix(dark, light, 0.55 - 0.30 * gy)
            if mat == "skull":
                col = _skull_pixel(base, light, dark, gx, gy, face)
                if (xx + yy * 2) % 7 == 0:
                    col = mix(col, dark, 0.22)
            elif mat in ("bone", "bone_dark"):
                if fine > 0.90:
                    col = mix(col, dark, 0.24)
                elif fine < 0.08:
                    col = mix(col, light, 0.18)
                if (xx * 5 + yy * 3) % 17 == 0:
                    col = mix(col, dark, 0.35)
                if yy == 0 or yy == h - 1:
                    col = mix(col, dark if yy == h - 1 else light, 0.26)
            elif mat in ("iron", "iron_dark", "shield_iron", "barrel_hoop"):
                col = mix(dark, light, 0.58 - 0.30 * gy)
                if yy % 3 == 0:
                    col = mix(col, light, 0.10)
                if abs(gx - 0.30) < 0.12:
                    col = mix(col, light, 0.22)
                if yy == 0:
                    col = mix(col, light, 0.32)
                elif yy == h - 1:
                    col = mix(col, dark, 0.32)
                if (xx + yy * 2) % 13 == 0:
                    col = mix(col, (244, 248, 255), 0.30)
            elif mat in ("gold", "gold_dark"):
                col = mix(dark, light, 0.62 - 0.32 * gy)
                if abs(gx - 0.32) < 0.14:
                    col = mix(col, (255, 244, 190), 0.28)
                if yy == 0:
                    col = mix(col, light, 0.35)
                elif yy == h - 1:
                    col = mix(col, dark, 0.32)
            elif mat in ("rust",):
                col = mix(dark, base, 0.55 + 0.25 * (fine - 0.5))
                if fine > 0.72:
                    col = mix(col, (92, 58, 36), 0.40)
                elif fine < 0.24:
                    col = mix(col, light, 0.30)
            elif mat in ("wood", "shield_wood", "barrel_wood"):
                col = mix(dark, light, 0.52 - 0.22 * gy)
                if w >= 4 or h >= 6:
                    if (xx + 2) % 5 == 0:
                        col = mix(col, dark, 0.34)
                    elif (xx + 2) % 5 == 1:
                        col = mix(col, light, 0.14)
                if mat == "barrel_wood" and yy in (0, h - 2):
                    col = mix(col, dark, 0.35)
                if fine > 0.93:
                    col = mix(col, dark, 0.20)
            elif mat in ("cloth", "cloth_dark", "hood", "hood_dark", "cloth_blue", "cloth_blue_dark",
                         "cloth_ochre", "cloth_ochre_dark", "cloth_king", "cloth_king_dark",
                         "cape", "cape_dark"):
                col = mix(dark, light, 0.52 - 0.26 * abs(gx - 0.45) * 2)
                if (xx + yy) % 4 == 0 or (xx - yy) % 4 == 0:
                    col = mix(col, light, 0.12)
                if yy == 0 or yy == h - 1:
                    col = mix(col, dark, 0.28)
                if mat in ("cape", "cape_dark") and yy > h - 3 and (xx + yy) % 3 == 0:
                    col = mix(col, dark, 0.42)
            elif mat in ("leather", "leather_dark"):
                col = mix(dark, light, 0.48 - 0.22 * gy)
                if (xx + yy * 2) % 6 == 0:
                    col = mix(col, dark, 0.24)
                if yy == 0:
                    col = mix(col, light, 0.22)
                elif yy == h - 1:
                    col = mix(col, dark, 0.32)
            elif mat == "gem":
                d = abs(gx - 0.35) + abs(gy - 0.32)
                col = mix(light, base, min(1.0, d * 1.7))
                if gx == 0.25 and gy == 0.25:
                    col = (255, 255, 255)
                if gx < 0.08 or gy < 0.08 or gx > 0.92 or gy > 0.92:
                    col = mix(dark, col, 0.35)
            elif mat == "string":
                col = mix(base, light, 0.5)
            elif mat == "arrow_feather":
                col = mix(dark, light, 0.55) if (yy % 2 == 0) else mix(base, dark, 0.25)
            else:
                col = mix(dark, light, 0.55 - 0.25 * gy + (fine - 0.5) * 0.1)
            px[x0 + xx, y0 + yy] = (*col, 255)


def paint_from_layout(layout, out_path, size=TEX_SIZE):
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    px = img.load()
    for name, info in layout.items():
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
            paint_rect(px, rx, ry, rw, rh, mat, face)
    out_path.parent.mkdir(parents=True, exist_ok=True)
    img.save(out_path)
    return img
