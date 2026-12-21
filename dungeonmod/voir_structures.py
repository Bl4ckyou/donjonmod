#!/usr/bin/env python3
"""Génère structures_viz.html : visualiseur isométrique des structures NBT du donjon."""
import colorsys
import gzip
import hashlib
import json
import os
import struct
import sys
import webbrowser

BASE = os.path.dirname(os.path.abspath(__file__))
STRUCT_DIR = os.path.join(BASE, "src", "main", "resources", "test_structures")
OUT_HTML = os.path.join(BASE, "structures_viz.html")

# Structures ajoutées depuis l'archive (badge « nouveau »).
NEW_NBT = {
    "air.nbt", "camp_central_1.nbt", "camp_central_2.nbt", "camp_central_3.nbt",
    "camp_central_4.nbt", "campement_3_ferme.nbt", "campement_3_ouvert.nbt",
    "dalle_gobelin_marchand.nbt", "piano.nbt", "porte_donjon.nbt",
    "porte_gobelin_ferme.nbt", "porte_gobelin_ouverte.nbt", "salle_arbre.nbt",
    "salle_chapelle.nbt", "salle_chapelle_2_ouverte.nbt", "salle_chapelle_2_ouvertes.nbt",
    "salle_chapelle_ferme.nbt", "salle_chapelle_ouverte.nbt", "salle_crypte.nbt",
    "salle_fin.nbt", "salle_fin2.nbt", "salle_intendant_1.nbt", "salle_intendant_2.nbt",
    "salle_intendant_3.nbt", "salle_orc.nbt", "salle_prison_centrale.nbt",
    "salle_trone_gobelin_1.nbt", "salle_trone_gobelin_2.nbt", "temple.nbt",
    "temple_ferme.nbt", "temple_ouvert.nbt", "temples.nbt",
}


# ---------------------------------------------------------------------------
# Parseur NBT minimal (sans dépendance externe)
# ---------------------------------------------------------------------------

class NbtReader:
    def __init__(self, data):
        self.data = data
        self.pos = 0

    def read(self, n):
        out = self.data[self.pos:self.pos + n]
        if len(out) != n:
            raise ValueError("NBT tronqué")
        self.pos += n
        return out

    def unpack(self, fmt, size):
        return struct.unpack(fmt, self.read(size))[0]

    def string(self):
        n = self.unpack(">H", 2)
        return self.read(n).decode("utf-8", errors="replace")

    def payload(self, tag):
        if tag == 1:
            return self.unpack(">b", 1)
        if tag == 2:
            return self.unpack(">h", 2)
        if tag == 3:
            return self.unpack(">i", 4)
        if tag == 4:
            return self.unpack(">q", 8)
        if tag == 5:
            return self.unpack(">f", 4)
        if tag == 6:
            return self.unpack(">d", 8)
        if tag == 7:
            n = self.unpack(">i", 4)
            return self.read(max(0, n))
        if tag == 8:
            return self.string()
        if tag == 9:
            elem = self.unpack(">B", 1)
            n = self.unpack(">i", 4)
            if elem == 0 or n <= 0:
                return []
            return [self.payload(elem) for _ in range(n)]
        if tag == 10:
            out = {}
            while True:
                t = self.unpack(">B", 1)
                if t == 0:
                    break
                name = self.string()
                out[name] = self.payload(t)
            return out
        if tag == 11:
            n = self.unpack(">i", 4)
            return list(struct.unpack(f">{n}i", self.read(4 * max(0, n)))) if n > 0 else []
        if tag == 12:
            n = self.unpack(">i", 4)
            return list(struct.unpack(f">{n}q", self.read(8 * max(0, n)))) if n > 0 else []
        raise ValueError(f"Tag NBT inconnu: {tag}")


def read_nbt(path):
    with gzip.open(path, "rb") as f:
        data = f.read()
    r = NbtReader(data)
    tag = r.unpack(">B", 1)
    if tag == 0:
        return {}
    if tag != 10:
        raise ValueError(f"Racine NBT inattendue: {tag}")
    r.string()  # nom de la racine
    return r.payload(10)


# ---------------------------------------------------------------------------
# Couleurs / formes des blocs
# ---------------------------------------------------------------------------

DYES = {
    "white": "#e8e9e9", "orange": "#f07613", "magenta": "#bd44b3",
    "light_blue": "#3aafd9", "yellow": "#f8c627", "lime": "#70b919",
    "pink": "#ed8dac", "gray": "#3e4447", "light_gray": "#8e8e86",
    "cyan": "#158991", "purple": "#792aac", "blue": "#35399d",
    "brown": "#724728", "green": "#546d1b", "red": "#a12722",
    "black": "#141519",
}

SKIP_BLOCKS = {"air", "cave_air", "void_air", "structure_void", "barrier", "light", "moving_piston"}


def hsl_hex(h, s, l):
    r, g, b = colorsys.hls_to_rgb((h % 360) / 360.0, l, s)
    return "#%02x%02x%02x" % (int(r * 255), int(g * 255), int(b * 255))


def block_visual(name):
    """Retourne [nom court, couleur, hauteur, largeur, alpha] ou None si invisible."""
    base = name.split(":")[-1]
    if base in SKIP_BLOCKS:
        return None
    if base.startswith("potted_"):
        base_color = "#8a6a4a"
        return [base, base_color, 0.55, 0.55, 1.0]

    color = None
    lower = base.lower()

    # Couleurs de laine / béton / terre cuite / verre teinté
    for dye in sorted(DYES, key=len, reverse=True):
        if lower.startswith(dye + "_"):
            color = DYES[dye]
            if "terracotta" in lower:
                color = "#9c6b4e"
            elif "concrete" in lower:
                # éclaircit légèrement le béton par rapport à la laine
                r, g, b = (int(color[i:i + 2], 16) for i in (1, 3, 5))
                color = "#%02x%02x%02x" % (min(255, int(r * 1.05 + 8)), min(255, int(g * 1.05 + 8)), min(255, int(b * 1.05 + 8)))
            break

    if color is None:
        if lower in ("water", "bubble_column"):
            color = "#3b82f6"
        elif lower == "lava":
            color = "#f97316"
        elif "deepslate" in lower or "blackstone" in lower or "basalt" in lower or "ancient_debris" in lower:
            color = "#3f3f46"
        elif any(k in lower for k in ("stone", "andesite", "diorite", "granite", "tuff", "cobble", "gravel", "clay")):
            color = {"andesite": "#7f8282", "diorite": "#c9c9c4", "granite": "#9b6a5b"}.get(lower, "#7b7f82")
        elif "bedrock" in lower or "obsidian" in lower:
            color = "#27272a"
        elif "brick" in lower:
            color = "#9b5a44"
        elif "terracotta" in lower:
            color = "#9c6b4e"
        elif "sand" in lower or "sandstone" in lower or "end_stone" in lower:
            color = "#d8c58a"
        elif "oak" in lower or "spruce" in lower or "birch" in lower or "jungle" in lower or "acacia" in lower or "dark_oak" in lower or "mangrove" in lower or "cherry" in lower or "bamboo" in lower:
            if "log" in lower or "wood" in lower:
                color = "#6b4f32"
            elif "leaves" in lower:
                color = "#4c8b36"
            else:
                color = "#a77b4f"
        elif "log" in lower or "wood" in lower:
            color = "#6b4f32"
        elif "planks" in lower:
            color = "#b08a5a"
        elif "leaves" in lower or "moss" in lower or "grass" in lower or "vine" in lower or "fern" in lower or "bush" in lower:
            color = "#4f8a3a"
        elif "dirt" in lower or "mud" in lower or "podzol" in lower or "coarse" in lower:
            color = "#6f5136"
        elif "snow" in lower or "powder_snow" in lower:
            color = "#eef3f6"
        elif "ice" in lower:
            color = "#9ad6ea"
        elif "torch" in lower or "lantern" in lower or "glowstone" in lower or "sea_lantern" in lower or "shroomlight" in lower or "candle" in lower or "fire" in lower:
            color = "#ffb347"
        elif "redstone" in lower:
            color = "#b91c1c"
        elif "gold" in lower or "gilded" in lower:
            color = "#d4af37"
        elif "iron" in lower or "anvil" in lower or "chain" in lower or "hopper" in lower or "cauldron" in lower:
            color = "#9aa3ab"
        elif "diamond" in lower:
            color = "#4fd1c5"
        elif "emerald" in lower:
            color = "#34d399"
        elif "copper" in lower:
            color = "#b87333"
        elif "quartz" in lower or "calcite" in lower:
            color = "#e7e1d4"
        elif "prismarine" in lower:
            color = "#4e9a8f"
        elif "netherrack" in lower or "crimson" in lower:
            color = "#7f2f34"
        elif "warped" in lower:
            color = "#2b8b83"
        elif "purpur" in lower:
            color = "#a879a8"
        elif "wool" in lower or "carpet" in lower:
            color = "#d8d8d8"
        elif "glass" in lower:
            color = "#bfe8ff"
        elif "chest" in lower or "barrel" in lower or "crafting" in lower or "fletching" in lower or "smithing" in lower:
            color = "#a6763f"
        elif "bookshelf" in lower:
            color = "#7b5b3a"
        elif "copper_bulb" in lower:
            color = "#e0a35a"
        elif "ladder" in lower:
            color = "#9a7446"
        elif "rail" in lower:
            color = "#7c858c"
        elif "flower" in lower or "tulip" in lower or "poppy" in lower or "dandelion" in lower or "orchid" in lower or "daisy" in lower or "cornflower" in lower or "lily" in lower or "rose" in lower:
            color = "#e8798c"
        elif "sapling" in lower or "azalea" in lower:
            color = "#5f9e46"
        else:
            h = int(hashlib.md5(base.encode()).hexdigest()[:6], 16)
            color = hsl_hex(h % 360, 0.42, 0.52)

    height, width, alpha = 1.0, 1.0, 1.0
    if lower in ("water", "bubble_column", "lava"):
        height = 0.86
        alpha = 0.72 if lower != "lava" else 1.0
    elif "carpet" in lower or "pressure_plate" in lower or lower.endswith("_rail") or lower == "rail" or "redstone_wire" in lower or "tripwire" in lower:
        height = 0.12
    elif "slab" in lower:
        height = 0.5
    elif "snow" in lower and "layer" in lower:
        height = 0.15
    elif lower in ("torch", "wall_torch", "soul_torch", "redstone_torch", "lantern", "soul_lantern") or "candle" in lower:
        height, width = 0.6, 0.22
    elif "flower_pot" in lower or "potted_" in lower:
        height, width = 0.45, 0.45
    elif "flower" in lower or "tulip" in lower or "poppy" in lower or "dandelion" in lower or "sapling" in lower or "mushroom" in lower:
        height, width = 0.45, 0.3
    elif "button" in lower or "lever" in lower:
        height, width = 0.25, 0.35
    elif "door" in lower:
        height, width = 1.0, 0.3
    elif "pane" in lower or "bars" in lower or lower.endswith("fence"):
        height, width = 1.0, 0.2
    if "glass" in lower and "pane" not in lower:
        alpha = 0.35

    short = base.replace("minecraft:", "")
    return [short, color, round(height, 2), round(width, 2), round(alpha, 2)]


def load_structure(path):
    root = read_nbt(path)
    size = [int(v) for v in root.get("size", [0, 0, 0])]
    if len(size) < 3:
        size = (size + [0, 0, 0])[:3]
    palette_raw = root.get("palette", []) or []
    palette = []
    palette_names = []
    for entry in palette_raw:
        name = entry.get("Name", "minecraft:stone") if isinstance(entry, dict) else str(entry)
        palette_names.append(name)
        vis = block_visual(name)
        palette.append(vis if vis is not None else ["air", "#000000", 0, 0, 0])

    blocks = []
    for b in root.get("blocks", []) or []:
        try:
            x, y, z = (int(v) for v in b.get("pos", [0, 0, 0]))
            state = int(b.get("state", 0))
        except Exception:
            continue
        if state < 0 or state >= len(palette):
            continue
        vis = palette[state]
        if vis is None or vis[0] in SKIP_BLOCKS or vis[2] <= 0:
            continue
        blocks.append([x, y, z, state])

    entities = root.get("entities", []) or []
    return {
        "name": os.path.basename(path),
        "size": size,
        "palette": palette,
        "blocks": blocks,
        "entities": len(entities),
        "bytes": os.path.getsize(path),
    }


def build_data():
    files = sorted(f for f in os.listdir(STRUCT_DIR) if f.lower().endswith(".nbt"))
    hashes = {}
    for f in files:
        with open(os.path.join(STRUCT_DIR, f), "rb") as fh:
            hashes.setdefault(hashlib.md5(fh.read()).hexdigest(), []).append(f)
    structures = []
    for f in files:
        path = os.path.join(STRUCT_DIR, f)
        try:
            s = load_structure(path)
        except Exception as e:
            print(f"[skip] {f}: {e}")
            continue
        with open(path, "rb") as fh:
            h = hashlib.md5(fh.read()).hexdigest()
        dups = [x for x in hashes.get(h, []) if x != f]
        s["new"] = f in NEW_NBT
        s["duplicateOf"] = dups[0] if dups else None
        structures.append(s)
    return structures


# ---------------------------------------------------------------------------
# Template HTML
# ---------------------------------------------------------------------------

HTML_TEMPLATE = r'''<!DOCTYPE html>
<html lang="fr">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Visualiseur NBT – DonjonCraft</title>
<style>
  :root { --bg:#0d1117; --panel:#161b22; --panel2:#1f2630; --line:#30363d; --text:#e6edf3; --muted:#8b949e; --gold:#f0c040; --green:#3fb950; --blue:#58a6ff; }
  * { box-sizing: border-box; }
  body { margin:0; background:var(--bg); color:var(--text); font-family: system-ui, -apple-system, "Segoe UI", sans-serif; }
  header { position:sticky; top:0; z-index:20; background:rgba(13,17,23,.96); backdrop-filter:blur(8px); border-bottom:1px solid var(--line); padding:14px 22px; }
  h1 { margin:0 0 4px; font-size:20px; color:var(--gold); }
  .sub { color:var(--muted); font-size:13px; margin-bottom:10px; }
  .toolbar { display:flex; gap:10px; flex-wrap:wrap; align-items:center; }
  input[type=search] { background:var(--panel); border:1px solid var(--line); color:var(--text); border-radius:8px; padding:9px 12px; min-width:260px; outline:none; }
  input[type=search]:focus { border-color:var(--blue); }
  .btn { background:var(--panel); border:1px solid var(--line); color:var(--text); border-radius:8px; padding:8px 12px; cursor:pointer; font-size:13px; }
  .btn:hover { background:var(--panel2); border-color:#555; }
  .btn.active { background:#2d3b4f; border-color:var(--blue); color:#fff; }
  .count { color:var(--muted); font-size:13px; margin-left:auto; }
  main { padding:18px 22px 40px; }
  .grid { display:grid; grid-template-columns:repeat(auto-fill, minmax(235px, 1fr)); gap:14px; }
  .card { background:var(--panel); border:1px solid var(--line); border-radius:12px; overflow:hidden; cursor:pointer; transition:transform .12s, border-color .12s; position:relative; }
  .card:hover { transform:translateY(-2px); border-color:var(--gold); }
  .card canvas { width:100%; height:190px; display:block; background:radial-gradient(circle at 50% 40%, #1d2634, #0b0f15); }
  .card-body { padding:9px 11px 11px; }
  .fname { font-size:13px; font-weight:650; white-space:nowrap; overflow:hidden; text-overflow:ellipsis; }
  .meta { color:var(--muted); font-size:11.5px; margin-top:4px; line-height:1.45; }
  .badges { display:flex; gap:5px; flex-wrap:wrap; margin-bottom:5px; min-height:18px; }
  .badge { font-size:10px; font-weight:700; text-transform:uppercase; letter-spacing:.4px; border-radius:99px; padding:2px 7px; }
  .badge.new { background:#1f4d2b; color:#7ee787; }
  .badge.dup { background:#4a3a12; color:#f0c040; }
  .badge.dim { background:#263142; color:#8fb7ff; }
  #empty { display:none; color:var(--muted); padding:40px; text-align:center; }
  /* Modal */
  #modal { position:fixed; inset:0; background:rgba(0,0,0,.78); z-index:100; display:none; align-items:center; justify-content:center; padding:18px; }
  #modal.open { display:flex; }
  .dialog { width:min(1120px, 100%); max-height:96vh; overflow:auto; background:var(--panel); border:1px solid #444c56; border-radius:14px; box-shadow:0 20px 70px rgba(0,0,0,.65); }
  .dialog-head { display:flex; align-items:center; gap:10px; padding:13px 16px; border-bottom:1px solid var(--line); position:sticky; top:0; background:var(--panel); z-index:2; }
  .dialog-head h2 { font-size:17px; margin:0; flex:1; overflow:hidden; text-overflow:ellipsis; white-space:nowrap; }
  .dialog-canvas-wrap { background:radial-gradient(circle at 50% 38%, #1d2634, #080b10); }
  #bigCanvas { width:100%; height:min(62vh, 660px); display:block; }
  .controls { display:flex; gap:14px; flex-wrap:wrap; align-items:center; padding:11px 16px; border-top:1px solid var(--line); }
  .controls label { font-size:13px; color:var(--muted); display:flex; gap:7px; align-items:center; }
  input[type=range] { accent-color:var(--gold); width:150px; }
  .info { padding:0 16px 15px; color:var(--muted); font-size:12.5px; line-height:1.6; }
  .legend { display:flex; flex-wrap:wrap; gap:5px 10px; margin-top:8px; max-height:110px; overflow:auto; }
  .swatch { display:inline-flex; align-items:center; gap:5px; background:#0f141a; border:1px solid var(--line); padding:2px 7px; border-radius:6px; font-size:11px; color:#cfd8e3; }
  .swatch i { width:10px; height:10px; border-radius:2px; display:inline-block; }
  .warn { color:#f0c040; }
  @media (max-width:600px) { main { padding:12px; } header { padding:10px 12px; } .count { width:100%; margin-left:0; } }
</style>
</head>
<body>
<header>
  <h1>🏗️ Visualiseur NBT – DonjonCraft</h1>
  <div class="sub">Clique sur une structure pour l'agrandir, tourner la vue et explorer les couches. Rendu isométrique approximatif basé sur les couleurs des blocs.</div>
  <div class="toolbar">
    <input id="search" type="search" placeholder="Rechercher une structure (ex. chapelle, gobelin, temple…)">
    <button class="btn active" id="allBtn">Toutes</button>
    <button class="btn" id="newBtn">Nouvelles seulement</button>
    <button class="btn" id="dupBtn">Sans doublons</button>
    <span class="count" id="count"></span>
  </div>
</header>
<main>
  <div class="grid" id="grid"></div>
  <div id="empty">Aucune structure ne correspond à ce filtre.</div>
</main>
<div id="modal">
  <div class="dialog" role="dialog" aria-modal="true">
    <div class="dialog-head">
      <h2 id="modalTitle"></h2>
      <button class="btn" id="copyBtn">Copier le nom</button>
      <button class="btn" id="closeBtn">Fermer ✕</button>
    </div>
    <div class="dialog-canvas-wrap"><canvas id="bigCanvas" width="1100" height="680"></canvas></div>
    <div class="controls">
      <label>Couche Y : <input id="layerSlider" type="range" min="0" max="0" value="0"> <b id="layerVal">0</b></label>
      <label><input id="cutOnly" type="checkbox"> Coupe seule</label>
      <button class="btn" id="rotBtn">↻ Tourner 90°</button>
    </div>
    <div class="info" id="modalInfo"></div>
  </div>
</div>
<script>
const STRUCTURES = __DATA__;

const $ = (id) => document.getElementById(id);
const grid = $("grid");
let filterMode = "all"; // all | new | nodup
let query = "";
let current = null;
let currentRot = 0;
let currentLayer = 0;
let currentCut = false;

function shade(hex, f) {
  const n = parseInt(hex.slice(1), 16);
  let r = (n >> 16) & 255, g = (n >> 8) & 255, b = n & 255;
  r = Math.max(0, Math.min(255, Math.round(r * f)));
  g = Math.max(0, Math.min(255, Math.round(g * f)));
  b = Math.max(0, Math.min(255, Math.round(b * f)));
  return `rgb(${r},${g},${b})`;
}

function rotateBlock(x, z, rot, sx, sz) {
  rot = ((rot % 4) + 4) % 4;
  if (rot === 0) return [x, z];
  if (rot === 1) return [z, sx - 1 - x];
  if (rot === 2) return [sx - 1 - x, sz - 1 - z];
  return [sz - 1 - z, x];
}

function drawStructure(canvas, s, opts = {}) {
  const ctx = canvas.getContext("2d");
  const W = canvas.width, H = canvas.height;
  ctx.clearRect(0, 0, W, H);
  const [sx, sy, sz] = s.size;
  const rot = ((opts.rot || 0) % 4 + 4) % 4;
  const layer = opts.layer == null ? sy - 1 : opts.layer;
  const cutOnly = !!opts.cutOnly;
  const dsx = (rot % 2 === 0) ? sx : sz;
  const dsz = (rot % 2 === 0) ? sz : sx;

  const visible = [];
  const occ = new Set();
  for (const b of s.blocks) {
    const [x, y, z, state] = b;
    if (!cutOnly && y > layer) continue;
    if (cutOnly && y !== layer) continue;
    if (state >= s.palette.length) continue;
    const p = s.palette[state];
    if (!p || p[2] <= 0) continue;
    let [rx, rz] = rotateBlock(x, z, rot, sx, sz);
    visible.push([rx, y, rz, state]);
    occ.add(rx + "," + y + "," + rz);
  }
  if (!visible.length) {
    ctx.fillStyle = "#8b949e";
    ctx.font = "15px system-ui, sans-serif";
    ctx.textAlign = "center";
    ctx.fillText("Structure vide", W / 2, H / 2);
    return;
  }

  const pad = Math.max(8, Math.min(W, H) * 0.045);
  const tile = Math.max(3, Math.min(
    (W - pad * 2) / ((dsx + dsz) / 2 + 0.6),
    (H - pad * 2) / ((dsx + dsz) / 4 + sy / 2 + 0.4),
    64
  ));
  const originX = W / 2 + (dsz - dsx) * tile / 4;
  const centerY = ((dsx + dsz) * tile / 4 - sy * tile / 2) / 2;
  const originY = H / 2 - centerY;

  const proj = (rx, ry, rz) => [
    originX + (rx - rz) * tile / 2,
    originY + (rx + rz) * tile / 4 - ry * tile / 2
  ];

  visible.sort((a, b) => (a[0] + a[2] - b[0] - b[2]) || (a[1] - b[1]));

  for (const [rx, y, rz, state] of visible) {
    const p = s.palette[state];
    const color = p[1], h = p[2], w = p[3], alpha = p[4];
    const off = (1 - w) / 2;
    const x0 = rx + off, x1 = rx + off + w;
    const z0 = rz + off, z1 = rz + off + w;
    const y0 = y, y1 = y + h;
    const topVisible = !occ.has(rx + "," + (y + 1) + "," + rz);
    const xVisible = !occ.has((rx + 1) + "," + y + "," + rz);
    const zVisible = !occ.has(rx + "," + y + "," + (rz + 1));

    ctx.globalAlpha = alpha;
    // Face +X
    if (xVisible) {
      const a = proj(x1, y1, z0), b = proj(x1, y1, z1), c = proj(x1, y0, z1), d = proj(x1, y0, z0);
      ctx.beginPath(); ctx.moveTo(a[0], a[1]); ctx.lineTo(b[0], b[1]); ctx.lineTo(c[0], c[1]); ctx.lineTo(d[0], d[1]); ctx.closePath();
      ctx.fillStyle = shade(color, 0.68); ctx.fill();
    }
    // Face +Z
    if (zVisible) {
      const a = proj(x0, y1, z1), b = proj(x1, y1, z1), c = proj(x1, y0, z1), d = proj(x0, y0, z1);
      ctx.beginPath(); ctx.moveTo(a[0], a[1]); ctx.lineTo(b[0], b[1]); ctx.lineTo(c[0], c[1]); ctx.lineTo(d[0], d[1]); ctx.closePath();
      ctx.fillStyle = shade(color, 0.52); ctx.fill();
    }
    // Face dessus
    if (topVisible) {
      const a = proj(x0, y1, z0), b = proj(x1, y1, z0), c = proj(x1, y1, z1), d = proj(x0, y1, z1);
      ctx.beginPath(); ctx.moveTo(a[0], a[1]); ctx.lineTo(b[0], b[1]); ctx.lineTo(c[0], c[1]); ctx.lineTo(d[0], d[1]); ctx.closePath();
      ctx.fillStyle = shade(color, 1.08); ctx.fill();
    }
    ctx.globalAlpha = 1;
  }
}

const observer = new IntersectionObserver((entries) => {
  for (const e of entries) {
    if (!e.isIntersecting) continue;
    const c = e.target;
    if (c.dataset.rendered === "1") continue;
    c.dataset.rendered = "1";
    const s = STRUCTURES[Number(c.dataset.idx)];
    requestAnimationFrame(() => drawStructure(c, s, {rot: 0}));
  }
}, {rootMargin: "160px"});

function fmtBytes(n) {
  if (n < 1024) return n + " o";
  return (n / 1024).toFixed(1).replace(".", ",") + " Ko";
}

function makeCard(s, idx) {
  const card = document.createElement("div");
  card.className = "card";
  card.dataset.idx = idx;
  card.dataset.name = s.name.toLowerCase();
  card.dataset.new = s.new ? "1" : "0";
  card.dataset.dup = s.duplicateOf ? "1" : "0";
  const canvas = document.createElement("canvas");
  canvas.width = 470; canvas.height = 380;
  canvas.dataset.idx = idx;
  const body = document.createElement("div");
  body.className = "card-body";
  const badges = document.createElement("div");
  badges.className = "badges";
  if (s.new) badges.innerHTML += '<span class="badge new">Nouveau</span>';
  if (s.duplicateOf) badges.innerHTML += '<span class="badge dup" title="Identique à ' + s.duplicateOf + '">Doublon</span>';
  badges.innerHTML += '<span class="badge dim">' + s.size.join("×") + '</span>';
  const fname = document.createElement("div");
  fname.className = "fname"; fname.textContent = s.name; fname.title = s.name;
  const meta = document.createElement("div");
  meta.className = "meta";
  meta.textContent = s.blocks.length.toLocaleString("fr-FR") + " blocs" +
    (s.entities ? " · " + s.entities + " entité" + (s.entities > 1 ? "s" : "") : "") +
    " · " + fmtBytes(s.bytes);
  body.append(badges, fname, meta);
  card.append(canvas, body);
  card.addEventListener("click", () => openModal(idx));
  observer.observe(canvas);
  return card;
}

const cards = STRUCTURES.map((s, i) => makeCard(s, i));
for (const c of cards) grid.appendChild(c);

function applyFilter() {
  let shown = 0;
  for (const c of cards) {
    const nameOk = !query || c.dataset.name.includes(query);
    const modeOk = filterMode === "all" ||
      (filterMode === "new" && c.dataset.new === "1") ||
      (filterMode === "nodup" && c.dataset.dup === "0");
    const vis = nameOk && modeOk;
    c.style.display = vis ? "" : "none";
    if (vis) shown++;
  }
  $("count").textContent = shown + " / " + STRUCTURES.length + " structures";
  $("empty").style.display = shown ? "none" : "block";
}

$("search").addEventListener("input", (e) => { query = e.target.value.trim().toLowerCase(); applyFilter(); });
for (const [id, mode] of [["allBtn", "all"], ["newBtn", "new"], ["dupBtn", "nodup"]]) {
  $(id).addEventListener("click", () => {
    filterMode = mode;
    for (const b of ["allBtn", "newBtn", "dupBtn"]) $(b).classList.toggle("active", b === id);
    applyFilter();
  });
}

function renderModal() {
  if (!current) return;
  const s = current;
  drawStructure($("bigCanvas"), s, {rot: currentRot, layer: currentLayer, cutOnly: currentCut});
  $("layerVal").textContent = (currentLayer + 1) + " / " + s.size[1];
  $("layerSlider").value = currentLayer;
}

function openModal(idx) {
  current = STRUCTURES[idx];
  currentRot = 0;
  currentCut = false;
  currentLayer = Math.max(0, current.size[1] - 1);
  $("cutOnly").checked = false;
  $("layerSlider").min = 0;
  $("layerSlider").max = Math.max(0, current.size[1] - 1);
  $("modalTitle").textContent = current.name;
  $("copyBtn").textContent = "Copier le nom";
  let info = current.size.join(" × ") + " blocs · " + current.blocks.length.toLocaleString("fr-FR") + " blocs pleins · " +
    current.entities + " entité(s) · " + fmtBytes(current.bytes);
  if (current.duplicateOf) info += ' · <span class="warn">Contenu identique à ' + current.duplicateOf + '</span>';
  const paletteItems = current.palette.filter(p => p[2] > 0 && p[0] !== "air");
  const legend = paletteItems.map(p => '<span class="swatch"><i style="background:' + p[1] + '"></i>' + p[0] + '</span>').join("");
  $("modalInfo").innerHTML = info + '<div class="legend">' + legend + '</div>';
  renderModal();
  $("modal").classList.add("open");
}

$("closeBtn").addEventListener("click", () => $("modal").classList.remove("open"));
$("modal").addEventListener("click", (e) => { if (e.target === $("modal")) $("modal").classList.remove("open"); });
document.addEventListener("keydown", (e) => { if (e.key === "Escape") $("modal").classList.remove("open"); });
$("layerSlider").addEventListener("input", (e) => { currentLayer = Number(e.target.value); renderModal(); });
$("cutOnly").addEventListener("change", (e) => { currentCut = e.target.checked; renderModal(); });
$("rotBtn").addEventListener("click", () => { currentRot = (currentRot + 1) % 4; renderModal(); });
$("copyBtn").addEventListener("click", async () => {
  if (!current) return;
  try {
    await navigator.clipboard.writeText(current.name);
    $("copyBtn").textContent = "Copié ✓";
    setTimeout(() => $("copyBtn").textContent = "Copier le nom", 1400);
  } catch (err) {
    const ta = document.createElement("textarea");
    ta.value = current.name; document.body.appendChild(ta); ta.select(); document.execCommand("copy"); ta.remove();
    $("copyBtn").textContent = "Copié ✓";
    setTimeout(() => $("copyBtn").textContent = "Copier le nom", 1400);
  }
});

applyFilter();
</script>
</body>
</html>
'''


def main():
    args = sys.argv[1:]
    no_open = "--no-open" in args
    print("Lecture des structures NBT…")
    data = build_data()
    html = HTML_TEMPLATE.replace("__DATA__", json.dumps(data, ensure_ascii=False, separators=(",", ":")))
    with open(OUT_HTML, "w", encoding="utf-8") as f:
        f.write(html)
    size = os.path.getsize(OUT_HTML)
    print(f"{len(data)} structures -> {OUT_HTML} ({size / 1024:.0f} Ko)")
    if not no_open:
        webbrowser.open("file://" + os.path.abspath(OUT_HTML))


if __name__ == "__main__":
    main()
