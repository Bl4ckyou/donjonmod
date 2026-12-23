"""Peinture procédurale des textures 256x256 des gobelins.

Les régions UV sont exactement celles du dépliage Box-UV de Blockbench, donc
les textures collent toujours au modèle exporté. Chaque matériau a sa palette
et ses détails (peau tachetée/cicatrices/peintures de guerre, cuir cousu, tissu
à galons, métal brossé/rouillé, or patiné, os fissuré, bois, pierre, fourrure).
"""
from __future__ import annotations

from PIL import Image

TEX_SIZE = 256

MAT = {
    # ---- gobelin normal ----
    "skin": ((106, 132, 74), (136, 158, 92), (80, 102, 56)),
    "skin_dark": ((82, 106, 60), (104, 128, 74), (60, 80, 44)),
    "skin_head": ((116, 142, 80), (148, 168, 100), (88, 112, 60)),
    "skin_torso": ((104, 130, 72), (132, 154, 90), (78, 100, 55)),
    "skin_light": ((140, 160, 94), (168, 184, 116), (110, 128, 72)),
    "skin_ear": ((102, 126, 70), (130, 150, 86), (76, 96, 52)),
    "skin_ear_inner": ((116, 78, 66), (150, 104, 88), (84, 54, 46)),
    "skin_thrower": ((68, 112, 94), (96, 142, 120), (48, 82, 68)),
    "skin_thrower_dark": ((50, 88, 74), (72, 114, 96), (34, 62, 52)),
    "skin_thrower_torso": ((62, 104, 88), (88, 132, 112), (44, 76, 62)),
    "skin_thrower_head": ((74, 118, 100), (102, 148, 126), (52, 86, 72)),
    "skin_thrower_ear": ((66, 108, 90), (92, 136, 114), (46, 78, 64)),
    "skin_thrower_inner": ((112, 78, 70), (148, 108, 96), (80, 52, 46)),
    "skin_thrower_light": ((96, 138, 116), (124, 166, 142), (70, 104, 88)),
    "eye_amber": ((255, 176, 48), (255, 228, 130), (200, 112, 22)),
    "eye_green": ((154, 228, 74), (212, 250, 142), (92, 160, 40)),
    "eye_dark": ((28, 16, 10), (44, 24, 14), (16, 9, 5)),
    "eye_amber_king": ((255, 168, 36), (255, 232, 140), (196, 98, 18)),
    "mouth": ((38, 12, 16), (64, 22, 26), (22, 7, 10)),
    "tusk": ((204, 194, 156), (232, 224, 192), (162, 150, 114)),
    "bone": ((176, 166, 134), (208, 198, 166), (138, 128, 100)),
    "leather": ((76, 50, 32), (102, 70, 44), (54, 34, 22)),
    "leather_dark": ((54, 36, 24), (74, 50, 34), (38, 24, 16)),
    "leather_ochre": ((138, 102, 54), (168, 130, 72), (102, 74, 38)),
    "cloth": ((90, 60, 44), (116, 80, 58), (64, 42, 30)),
    "cloth_dark": ((66, 44, 34), (86, 58, 44), (46, 30, 24)),
    "cloth_teal": ((48, 78, 94), (66, 102, 120), (34, 56, 70)),
    "cloth_teal_dark": ((32, 56, 70), (46, 76, 92), (22, 38, 50)),
    "cloth_ochre": ((158, 118, 64), (190, 148, 88), (116, 84, 44)),
    "cloth_hood_teal": ((38, 66, 78), (54, 88, 104), (26, 46, 56)),
    "cloth_hood_dark": ((28, 46, 56), (40, 62, 74), (18, 32, 40)),
    "cloth_king": ((112, 28, 34), (158, 46, 48), (72, 16, 22)),
    "cloth_king_dark": ((78, 18, 26), (112, 30, 36), (48, 10, 16)),
    "hair": ((42, 34, 28), (60, 50, 42), (28, 22, 18)),
    "wood": ((66, 42, 26), (90, 60, 38), (46, 28, 16)),
    "iron_rusty": ((94, 88, 82), (122, 114, 106), (64, 58, 54)),
    "iron": ((98, 106, 114), (132, 142, 152), (66, 72, 80)),
    "iron_dark": ((56, 62, 70), (78, 86, 96), (38, 42, 48)),
    "gem_red": ((164, 30, 42), (236, 76, 76), (98, 12, 24)),
    "gold": ((176, 134, 52), (230, 190, 92), (126, 92, 34)),
    "gold_dark": ((132, 98, 42), (178, 140, 64), (92, 66, 26)),
    "fur": ((52, 42, 34), (76, 62, 50), (34, 26, 20)),
    "claw": ((42, 36, 34), (68, 58, 52), (26, 22, 20)),
    "stone": ((104, 102, 96), (130, 128, 120), (78, 76, 72)),
    "stone_light": ((128, 126, 118), (156, 154, 144), (98, 96, 90)),
    # ---- roi gobelin ----
    "skin_king": ((82, 108, 60), (108, 136, 78), (58, 78, 42)),
    "skin_king_dark": ((64, 86, 48), (86, 110, 64), (46, 62, 34)),
    "skin_king_belly": ((108, 122, 76), (136, 150, 96), (82, 94, 58)),
    "skin_king_head": ((88, 114, 64), (116, 142, 84), (64, 84, 46)),
    "skin_king_torso": ((84, 110, 62), (112, 138, 80), (60, 80, 44)),
    "skin_king_ear": ((80, 104, 58), (106, 132, 76), (56, 76, 40)),
    "skin_king_inner": ((116, 76, 64), (154, 106, 90), (82, 52, 44)),
    "skin_king_light": ((112, 136, 80), (142, 164, 102), (86, 106, 60)),
    # ---- grand gobelin (M5) ----
    "skin_big": ((74, 98, 56), (98, 124, 72), (52, 70, 38)),
    "skin_big_dark": ((58, 78, 44), (78, 100, 58), (42, 56, 32)),
    "skin_big_belly": ((96, 108, 70), (124, 136, 88), (72, 82, 54)),
    "skin_big_head": ((80, 104, 58), (104, 128, 76), (58, 76, 42)),
    "skin_big_torso": ((76, 100, 58), (100, 124, 74), (54, 72, 40)),
    "skin_big_ear": ((72, 94, 54), (96, 120, 70), (50, 68, 36)),
    "skin_big_inner": ((108, 72, 60), (142, 98, 82), (76, 48, 40)),
    "skin_big_light": ((100, 124, 74), (128, 150, 94), (78, 96, 56)),
    "eye_amber_big": ((255, 150, 32), (255, 214, 112), (184, 78, 14)),
    "cloth_big": ((88, 56, 34), (120, 80, 46), (58, 34, 22)),
    "cloth_big_dark": ((62, 40, 26), (86, 58, 38), (42, 26, 18)),
}

EMISSIVE = {"eye_amber_king", "eye_amber_big", "gem_red"}

SCAR_NAMES = {
    "ribcage": 2, "skull": 1, "chest_l": 1, "shoulder_l": 1, "shoulder_r": 1,
    "upper_arm_l": 1, "upper_arm_r": 1, "forearm_l": 1, "forearm_r": 1,
    "thigh_l": 1, "thigh_r": 1, "torso": 1, "belly": 1,
}

RUST = (108, 68, 40)
DRIED_BLOOD = (78, 26, 24)


def hsh(x, y):
    return ((x * 73856093) ^ (y * 19349663) ^ 0x9E3779B9) & 0xFFFFFFFF


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return (
        int(round(a[0] + (b[0] - a[0]) * t)),
        int(round(a[1] + (b[1] - a[1]) * t)),
        int(round(a[2] + (b[2] - a[2]) * t)),
    )


def paint_rect(px, x0, y0, w, h, mat, name, face):
    w, h = int(round(w)), int(round(h))
    if w <= 0 or h <= 0:
        return
    base, light, dark = MAT.get(mat, ((120, 120, 120), (150, 150, 150), (90, 90, 90)))
    seed = hsh(x0 * 7 + 13, y0 * 11 + 5)
    top_bonus = 0.10 if face == "up" else (-0.16 if face == "down" else 0.0)

    for yy in range(y0, y0 + h):
        for xx in range(x0, x0 + w):
            lx, ly = xx - x0, yy - y0
            gy = ly / max(1, h - 1)
            # dégradé vertical doux + bruit fin déterministe
            t = 0.5 - gy * 0.55 + top_bonus
            col = mix(dark, light, t)
            fine = (hsh(xx * 3 + 1, yy * 5 + 7) % 100) / 100.0
            if fine < 0.18:
                col = mix(col, dark, 0.12)
            elif fine > 0.84:
                col = mix(col, light, 0.12)
            coarse = hsh(xx // 3 + seed, yy // 3 + (seed >> 7)) % 100

            if mat in ("eye_amber", "eye_green", "eye_amber_king"):
                # oeil lumineux : centre clair, bord plus sombre
                cx = abs(lx - (w - 1) / 2.0) / max(1.0, w / 2.0)
                cy = abs(ly - (h - 1) / 2.0) / max(1.0, h / 2.0)
                d = max(cx, cy)
                col = mix(light, base, min(1.0, d * 1.15))
                if d > 0.82:
                    col = mix(col, dark, 0.55)
                if lx == w // 3 and ly == h // 3:
                    col = (255, 250, 215)
            elif mat == "eye_dark":
                col = mix(dark, base, 0.45)
            elif mat == "gem_red":
                d = abs(lx - (w - 1) * 0.35) / max(1, w) + abs(ly - (h - 1) * 0.3) / max(1, h)
                col = mix(light, base, min(1.0, d * 1.5))
                if lx == 0 or ly == 0 or lx == w - 1 or ly == h - 1:
                    col = mix(dark, col, 0.25)
                if w >= 3 and h >= 3 and lx == max(1, w // 3) and ly == max(1, h // 4):
                    col = (255, 190, 190)
            elif mat.startswith("skin"):
                # peau : taches, pores, verrues
                if coarse < 14:
                    col = mix(col, light, 0.16)
                elif coarse > 88:
                    col = mix(col, dark, 0.22)
                if coarse > 95:
                    col = mix(col, (74, 92, 58), 0.30)
                if (lx * 7 + ly * 3 + seed) % 23 == 0:
                    col = mix(col, dark, 0.35)
                if ly == 0:
                    col = mix(col, light, 0.22)
                elif ly == h - 1:
                    col = mix(col, dark, 0.30)
                if mat in ("skin_ear", "skin_thrower_ear", "skin_king_ear") and ly > h // 2:
                    col = mix(col, (122, 76, 68), 0.18)
                if mat == "skin_thrower_head" and face in ("north", "south"):
                    # marques de peinture de guerre blanches sur les tempes
                    if gy < 0.32 and (lx <= 1 or lx >= w - 2):
                        col = mix(col, (214, 202, 168), 0.46)
                    if gy > 0.62 and (lx + ly) % 3 == 0 and (lx < 3 or lx > w - 4):
                        col = mix(col, (214, 202, 168), 0.38)
                if mat in ("skin_ear_inner", "skin_thrower_inner", "skin_king_inner"):
                    if ly % 3 == 1:
                        col = mix(col, dark, 0.24)
                    if (lx + ly) % 5 == 0:
                        col = mix(col, light, 0.20)
                if mat == "skin_light":
                    if coarse < 22:
                        col = mix(col, light, 0.25)
                if mat == "skin_torso" or mat == "skin_thrower_torso":
                    # bretelle de cuir en diagonale (faces avant/arrière)
                    if face in ("north", "south") and w >= 5 and h >= 5:
                        diag = lx - ly * (w - 1) / max(1, h - 1)
                        if abs(diag - (w - 1) * 0.15) < 1.1:
                            col = mix(MAT["leather"][0], MAT["leather"][1], (hsh(xx, yy) % 100) / 100.0)
                            if (lx + 2 * ly) % 5 == 0:
                                col = mix(col, MAT["leather"][1], 0.55)
                        elif abs(diag - (w - 1) * 0.15) < 1.9:
                            col = mix(col, dark, 0.40)
                    if mat == "skin_torso" and face == "north" and w >= 6:
                        # ventre plus clair
                        if abs(lx - (w - 1) / 2.0) < w * 0.28 and gy > 0.35:
                            col = mix(col, (146, 158, 102), 0.36)
                        # petite cicatrice en travers de la poitrine
                        if ly == h - 3 and 1 < lx < w - 2 and lx % 3 != 0:
                            col = mix(col, (126, 86, 70), 0.40)
                    if mat == "skin_thrower_torso":
                        # peinture de guerre os / ocre sur les flancs
                        if face in ("north", "south") and (lx <= 1 or lx >= w - 2) and ly % 4 != 0:
                            col = mix(col, (206, 194, 160), 0.46)
                        if face in ("north", "south") and abs(ly - h // 2) <= 0 and 1 < lx < w - 2:
                            col = mix(col, (158, 118, 64), 0.40)
                if mat == "skin_king_belly":
                    if gy > 0.25 and abs(lx - (w - 1) / 2.0) < w * 0.34:
                        col = mix(col, light, 0.30)
                    if ly > h // 2 and ly % 4 == 0:
                        col = mix(col, dark, 0.28)
                    if face == "north" and abs(lx - (w - 1) / 2.0) <= 1 and ly == int(h * 0.45):
                        col = mix(col, dark, 0.55)
                if mat == "skin_king_head":
                    # peinture de guerre pourpre sur les joues et le front
                    if face in ("north", "south"):
                        if gy > 0.52 and (lx < max(1, w // 6) or lx >= w - max(1, w // 6)):
                            col = mix(col, (120, 30, 34), 0.55)
                        if abs(lx - (w - 1) / 2.0) < 0.8 and ly < max(1, h // 3) and ly % 2 == 1:
                            col = mix(col, (120, 30, 34), 0.50)
                if mat == "skin_big_head":
                    # peinture de guerre blanche sur les tempes et le front
                    if face in ("north", "south"):
                        if gy < 0.34 and (lx <= 1 or lx >= w - 2):
                            col = mix(col, (206, 192, 156), 0.48)
                        if gy > 0.58 and (lx < max(1, w // 5) or lx >= w - max(1, w // 5)) and (lx + ly) % 2 == 0:
                            col = mix(col, (206, 192, 156), 0.42)
                if mat == "skin_big_torso":
                    # trois griffures de peinture de guerre de chaque côté du torse
                    if face in ("north", "south") and w >= 8:
                        for s in range(3):
                            sx = 2 + s * 2
                            if (lx == sx or lx == w - 1 - sx) and 2 < ly < h - 3:
                                col = mix(col, (202, 188, 152), 0.44)
                        if (lx + ly * 2 + seed) % 19 == 0:
                            col = mix(col, DRIED_BLOOD, 0.46)
                if mat == "skin_king_torso":
                    # balafres de guerre rouges et cicatrices
                    if face in ("north", "south") and w >= 8:
                        for s in range(3):
                            sx = (seed // 5 + s * 37) % max(1, w - 4) + 1
                            sy = (seed // 11 + s * 13) % max(1, h - 5) + 1
                            if (lx - sx) == (ly - sy) // 2 or (lx - sx) == (ly - sy) // 2 + 1:
                                col = mix(col, DRIED_BLOOD, 0.58)
                            if (lx - sx) == (ly - sy) // 2 and ly - sy == 0:
                                col = mix(col, (206, 194, 160), 0.45)
            elif mat in ("tusk", "bone", "claw"):
                if mat == "claw":
                    col = mix(dark, base, gy * 0.7)
                    if lx == w // 2:
                        col = mix(col, light, 0.22)
                else:
                    if ly % 5 == 2 and lx % 4 != 0:
                        col = mix(col, dark, 0.34)
                    elif coarse < 10:
                        col = mix(col, (132, 106, 68), 0.30)
                    if gy > 0.65:
                        col = mix(col, (152, 132, 92), 0.28)
            elif mat in ("leather", "leather_dark", "leather_ochre"):
                if coarse > 84:
                    col = mix(col, dark, 0.30)
                elif coarse < 10:
                    col = mix(col, light, 0.18)
                if ly == 0 or ly == h - 1:
                    col = mix(col, dark, 0.28)
                if ly == 1 and (lx % 3 == 1):
                    col = mix(col, (188, 154, 100), 0.45)
                if lx == 0 or lx == w - 1:
                    col = mix(col, dark, 0.26)
                if (lx * 3 + ly * 7 + seed) % 31 == 0:
                    col = mix(col, dark, 0.25)
            elif mat.startswith("cloth"):
                weave = (lx + ly) % 2 == 0
                if weave:
                    col = mix(col, dark, 0.07)
                if coarse > 86:
                    col = mix(col, dark, 0.26)
                elif coarse < 8:
                    col = mix(col, light, 0.16)
                # plis verticaux
                if lx % 5 == 0 and gy > 0.2:
                    col = mix(col, dark, 0.24)
                is_king = mat.startswith("cloth_king")
                is_teal = mat.startswith("cloth_teal") or mat.startswith("cloth_hood")
                if is_king:
                    trim = (134, 98, 40)
                    # galon or discret sur les bords (pas de damier) et bas effiloché
                    if w >= 5 and (lx == 0 or lx == w - 1):
                        col = mix(trim, (214, 174, 84), 0.42 + 0.12 * (ly % 3 == 0))
                    if ly >= h - 1:
                        if (lx + seed) % 4 == 0:
                            col = mix(col, dark, 0.50)
                        else:
                            col = mix(trim, (206, 166, 78), 0.34)
                    # liseré clair juste à l'intérieur du galon
                    if w >= 7 and (lx == 1 or lx == w - 2) and ly % 4 == 1:
                        col = mix(col, (196, 158, 76), 0.30)
                    # petit motif central (rune / losange) sur les faces avant/arrière
                    if face in ("north", "south") and w >= 5 and h >= 6:
                        cx = (w - 1) / 2.0
                        cy = int(h * 0.42)
                        if abs(lx - cx) <= 0.6 and abs(ly - cy) <= 2:
                            col = mix(col, (206, 168, 82), 0.52)
                        if abs(lx - cx) <= 1.6 and abs(ly - cy) == 3:
                            col = mix(col, (206, 168, 82), 0.38)
                    # plis et taches / sang séché sur la cape
                    if (lx + ly * 2 + seed) % 17 == 0:
                        col = mix(col, dark, 0.35)
                    if coarse > 93:
                        col = mix(col, DRIED_BLOOD, 0.45)
                elif is_teal:
                    trim = (186, 158, 104)
                    if mat == "cloth_hood_teal":
                        fold = 6
                        if lx % fold == 0:
                            col = mix(col, dark, 0.26)
                        if ly == 0:
                            col = mix(col, light, 0.20)
                    else:
                        if w >= 4 and (lx == 0 or lx == w - 1):
                            col = mix(col, trim, 0.30 + 0.12 * ((lx + ly) % 2))
                        if ly >= h - 2:
                            col = mix(col, dark, 0.38)
                        if face in ("north", "south") and w >= 5 and ly % 7 == 2:
                            col = mix(col, trim, 0.24)
                else:
                    # loques brunes
                    if ly >= h - 2:
                        col = mix(col, dark, 0.45)
                        if (lx + seed) % 3 == 0:
                            col = mix(col, (40, 26, 20), 0.35)
                    if lx % 7 == 3 and gy > 0.3:
                        col = mix(col, dark, 0.28)
            elif mat in ("gold", "gold_dark"):
                shine = (lx * 2 + (h - 1 - ly) * 3 + seed) % 11
                if shine < 3:
                    col = mix(col, light, 0.42)
                elif coarse > 86:
                    col = mix(col, dark, 0.30)
                if lx == 0 or ly == 0:
                    col = mix(base, light, 0.45)
                elif lx == w - 1 or ly == h - 1:
                    col = mix(base, dark, 0.55)
                if mat == "gold_dark" and coarse < 12:
                    col = mix(col, (74, 108, 88), 0.36)  # patine verte
                if coarse > 96:
                    col = mix(col, RUST, 0.40)
            elif mat in ("iron", "iron_dark", "iron_rusty"):
                if mat == "iron_rusty":
                    if coarse < 24:
                        col = mix(col, RUST, 0.52)
                    elif coarse > 88:
                        col = mix(col, (138, 132, 122), 0.25)
                elif mat == "iron_dark":
                    if coarse < 10:
                        col = mix(col, RUST, 0.38)
                    elif coarse > 92:
                        col = mix(col, DRIED_BLOOD, 0.30)
                if lx == 0 or ly == 0:
                    col = mix(base, light, 0.50)
                elif lx == w - 1 or ly == h - 1:
                    col = mix(base, dark, 0.60)
                if face in ("north", "south") and ly == h // 2 and w >= 4:
                    col = mix(col, dark, 0.22)
                if mat == "iron_dark" and (lx - ly + seed) % 13 == 0:
                    col = mix(col, light, 0.22)
            elif mat == "wood":
                if face in ("up", "down"):
                    d = abs(lx - (w - 1) / 2.0) + abs(ly - (h - 1) / 2.0)
                    if int(d) % 2 == 0:
                        col = mix(col, dark, 0.24)
                else:
                    if (lx + (ly // 4) + seed) % 3 == 0:
                        col = mix(col, dark, 0.26)
                    elif (lx + (ly // 5)) % 5 == 0:
                        col = mix(col, light, 0.18)
                    if (lx * 5 + ly * 3 + seed) % 37 == 0:
                        col = mix(col, dark, 0.45)
            elif mat in ("stone", "stone_light"):
                if coarse < 18:
                    col = mix(col, dark, 0.32)
                elif coarse > 86:
                    col = mix(col, light, 0.24)
                if (lx + ly * 2 + seed) % 11 == 0 or (lx * 2 - ly + seed) % 13 == 0:
                    col = mix(col, dark, 0.36)
                if ly == 0:
                    col = mix(col, light, 0.28)
                elif ly == h - 1:
                    col = mix(col, dark, 0.32)
            elif mat == "fur":
                strand = hsh(xx // 2 + seed, yy + 3) % 100
                if strand < 24:
                    col = mix(col, dark, 0.32)
                elif strand > 80:
                    col = mix(col, light, 0.30)
                if ly % 3 == 0:
                    col = mix(col, dark, 0.22)
            elif mat == "hair":
                if ly % 3 == 0:
                    col = mix(col, light, 0.24)
                if lx % 2 == 0 and ly % 4 == 1:
                    col = mix(col, dark, 0.30)
            elif mat == "mouth":
                if gy > 0.45 and abs(lx - (w - 1) / 2.0) < w * 0.30:
                    col = mix(col, (112, 34, 42), 0.45)
                if ly == 0:
                    col = mix(col, (16, 5, 8), 0.45)

            # cicatrices diagonales sur les grosses pièces de peau
            if name in SCAR_NAMES and mat.startswith("skin") and face in ("north", "south"):
                for s in range(SCAR_NAMES[name]):
                    sx = (seed + s * 29) % max(1, w - 3)
                    sy = (seed // 7 + s * 17) % max(1, h - 4)
                    if (lx - sx) == (ly - sy) // 2 or (lx - sx - 1) == (ly - sy) // 2:
                        col = mix(col, (130, 78, 66), 0.50)
                    if (lx - sx) == (ly - sy) // 2 and ly - sy in (0, 3):
                        col = mix(col, dark, 0.42)

            px[xx, yy] = (*col, 255)


def paint_from_layout(layout, out_path, glow_path=None, size=TEX_SIZE):
    img = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    px = img.load()
    glow = Image.new("RGBA", (size, size), (0, 0, 0, 0)) if glow_path else None
    gpx = glow.load() if glow else None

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
            paint_rect(px, rx, ry, rw, rh, mat, name, face)
            if glow is not None and mat in EMISSIVE and rw > 0 and rh > 0:
                for yy in range(ry, ry + rh):
                    for xx in range(rx, rx + rw):
                        gpx[xx, yy] = (255, 255, 255, 255)

    img.save(out_path)
    if glow is not None:
        glow.save(glow_path)
