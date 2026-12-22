#!/usr/bin/env python3
"""Génère carte_donjon.html : aperçu autonome et interactif de la Carte du donjon.

Réutilise exactement les PNG pixel-art du mod (parchemin, badge, icônes, brume,
boutons) encodés en base64. Rendu canvas 1:1 en pixels logiques (2x écran, sans
lissage) pour un rendu pixel-art net, sans flou. Les liaisons d'adjacence suivent
la même logique cellule-par-cellule que DungeonVisualizer (owner map).
"""
import base64
import json
import os

BASE = os.path.dirname(os.path.abspath(__file__))
TEX = os.path.join(BASE, "src", "main", "resources", "assets", "dungeonmod", "textures")
MAP = os.path.join(TEX, "gui", "map")
OUT = os.path.join(BASE, "carte_donjon.html")


def data_url(path):
    with open(path, "rb") as f:
        return "data:image/png;base64," + base64.b64encode(f.read()).decode("ascii")


def load_assets():
    assets = {
        "bg": data_url(os.path.join(MAP, "background.png")),
        "fog": data_url(os.path.join(MAP, "fog.png")),
        "badge": data_url(os.path.join(MAP, "badge.png")),
        "player": data_url(os.path.join(MAP, "player.png")),
        "tab": data_url(os.path.join(MAP, "tab.png")),
        "tabSel": data_url(os.path.join(MAP, "tab_selected.png")),
        "wellBtn": data_url(os.path.join(MAP, "well_button.png")),
        "wellBtnHover": data_url(os.path.join(MAP, "well_button_hover.png")),
        "close": data_url(os.path.join(TEX, "gui", "common", "close.png")),
    }
    icons = {}
    for f in sorted(os.listdir(MAP)):
        if f.startswith("icon_") and f.endswith(".png"):
            icons[f[5:-4]] = data_url(os.path.join(MAP, f))
    assets["icons"] = icons
    return assets


# Données d'exemple : salles découvertes (comme un payload DungeonMapPayload)
# x, z, w, d, level, typeKey ; les composites sont déjà regroupés en une salle.
ROOMS = [
    # Niveau I : départ -> taverne -> puits -> camp central -> garde-manger
    {"x": 2, "z": 4, "w": 1, "d": 1, "level": 0, "typeKey": "D", "discovered": True},
    {"x": 3, "z": 4, "w": 1, "d": 1, "level": 0, "typeKey": "C1", "discovered": True},
    {"x": 4, "z": 4, "w": 1, "d": 1, "level": 0, "typeKey": "C1", "discovered": True},
    {"x": 5, "z": 4, "w": 2, "d": 2, "level": 0, "typeKey": "T1", "discovered": True},
    {"x": 7, "z": 4, "w": 1, "d": 1, "level": 0, "typeKey": "C1", "discovered": True},
    {"x": 8, "z": 4, "w": 1, "d": 1, "level": 0, "typeKey": "puit", "discovered": True},
    {"x": 8, "z": 5, "w": 1, "d": 1, "level": 0, "typeKey": "C1", "discovered": True},
    {"x": 8, "z": 6, "w": 1, "d": 1, "level": 0, "typeKey": "I2", "discovered": True},
    {"x": 9, "z": 6, "w": 2, "d": 2, "level": 0, "typeKey": "CC1", "discovered": True},
    {"x": 8, "z": 7, "w": 1, "d": 1, "level": 0, "typeKey": "C1", "discovered": True},
    {"x": 7, "z": 7, "w": 1, "d": 1, "level": 0, "typeKey": "GardeManger", "discovered": True},
    # Niveau II : puits -> arbre -> monstre / miniboss
    {"x": 3, "z": 4, "w": 1, "d": 1, "level": 1, "typeKey": "puit", "discovered": True},
    {"x": 4, "z": 4, "w": 1, "d": 1, "level": 1, "typeKey": "C1", "discovered": True},
    {"x": 5, "z": 4, "w": 2, "d": 2, "level": 1, "typeKey": "Arbre", "discovered": True},
    {"x": 7, "z": 5, "w": 1, "d": 1, "level": 1, "typeKey": "C1", "discovered": True},
    {"x": 8, "z": 5, "w": 1, "d": 1, "level": 1, "typeKey": "M1", "discovered": True},
    {"x": 7, "z": 6, "w": 1, "d": 1, "level": 1, "typeKey": "C1", "discovered": True},
    {"x": 8, "z": 6, "w": 1, "d": 1, "level": 1, "typeKey": "M5", "discovered": True},
]

WELLS = [
    {"id": 0, "x": 8, "z": 4, "w": 1, "d": 1, "level": 0, "typeKey": "puit", "discovered": True},
    {"id": 1, "x": 3, "z": 4, "w": 1, "d": 1, "level": 1, "typeKey": "puit", "discovered": True},
]

ROOM_NAMES = {
    "T1": "Taverne", "Ca1": "Campement", "CC1": "Camp central", "Int1": "Intendant",
    "PrisonC1": "Prison centrale", "Chapelle1": "Chapelle", "Crypte1": "Crypte",
    "Bib1": "Bibliothèque", "Fin1": "Salle Fin", "TroneG1": "Trône gobelin",
    "D": "Départ", "puit": "Puits", "PuitDJ": "Puits donjon", "PuitG": "Puits gobelin",
    "GardeManger": "Garde-manger", "Arbre": "Arbre", "Temple": "Temple", "Centrale": "Centrale",
    "M1": "Monstre 1", "M5": "Miniboss gobelin", "Ogre": "Cyclope",
}

TEMPLATE = r"""<!DOCTYPE html>
<html lang="fr">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>DonjonCraft — Carte du donjon</title>
<style>
  html, body { margin: 0; height: 100%; background: #171310; color: #e8d4b0;
    font-family: "Courier New", monospace; }
  .wrap { min-height: 100%; display: flex; flex-direction: column; align-items: center;
    justify-content: center; gap: 14px; padding: 20px; box-sizing: border-box; }
  .frame { padding: 10px; background: #2a2118; border: 2px solid #4a3520;
    box-shadow: 0 18px 50px rgba(0,0,0,.55); }
  canvas { display: block; width: 720px; height: 440px; image-rendering: pixelated;
    image-rendering: crisp-edges; cursor: grab; }
  canvas.dragging { cursor: grabbing; }
  .hint { margin: 0; font-size: 13px; color: #b9a382; text-align: center; max-width: 720px; }
  .hint b { color: #f0d3a7; }
  .msg { min-height: 18px; font-size: 13px; color: #e6c681; }
</style>
</head>
<body>
<div class="wrap">
  <div class="frame"><canvas id="map" width="720" height="440"></canvas></div>
  <p class="hint"><b>Molette</b> : zoomer / dézoomer &nbsp;·&nbsp; <b>Glisser</b> : déplacer &nbsp;·&nbsp; <b>Double-clic</b> : réinitialiser la vue &nbsp;·&nbsp; <b>Cliquer un puits</b> : voyager (démo) &nbsp;·&nbsp; onglets : changer d'étage</p>
  <div class="msg" id="msg"></div>
</div>
<script>
const ASSETS = __ASSETS__;
const ROOMS = __ROOMS__;
const WELLS = __WELLS__;
const NAMES = __NAMES__;

const BG_W = 360, BG_H = 220, MAP_X = 15, MAP_Y = 31, MAP_W = 222, MAP_H = 171;
const PANEL_X = 250, PANEL_Y = 32, PANEL_W = 95;
const BADGE_SIZE = 22, ICON_SIZE = 16;
const PARCHMENT = "#f0d3a7";
const FOG_PALETTE = null;

const canvas = document.getElementById("map");
const ctx = canvas.getContext("2d");
ctx.imageSmoothingEnabled = false;

let floor = 0;
let player = { x: 2, z: 4, level: 0 };
let zoom = 1.0, panX = 0, panY = 0, dragging = false, lastX = 0, lastY = 0;
let hoverWell = null, hoverRoom = null;
let wellHits = [], tabHits = [], mapLayout = null;
let currentPlayerLevel = 0;
const msg = document.getElementById("msg");

const images = {};
function loadImage(src) {
  return new Promise((resolve, reject) => {
    const img = new Image();
    img.onload = () => resolve(img);
    img.onerror = reject;
    img.src = src;
  });
}

async function preload() {
  images.bg = await loadImage(ASSETS.bg);
  images.fog = await loadImage(ASSETS.fog);
  images.badge = await loadImage(ASSETS.badge);
  images.player = await loadImage(ASSETS.player);
  images.tab = await loadImage(ASSETS.tab);
  images.tabSel = await loadImage(ASSETS.tabSel);
  images.wellBtn = await loadImage(ASSETS.wellBtn);
  images.wellBtnHover = await loadImage(ASSETS.wellBtnHover);
  images.close = await loadImage(ASSETS.close);
  images.icons = {};
  for (const [k, v] of Object.entries(ASSETS.icons)) images.icons[k] = await loadImage(v);
  // lecture des pixels de la brume (64x64) pour le calque sans flou
  const off = document.createElement("canvas");
  off.width = 64; off.height = 64;
  const octx = off.getContext("2d");
  octx.drawImage(images.fog, 0, 0);
  images.fogPixels = octx.getImageData(0, 0, 64, 64).data;
}

function roomsOnFloor(level) {
  return ROOMS.filter(r => r.level === level && r.discovered);
}

function bounds(rooms) {
  let minX = Infinity, minZ = Infinity, maxX = -Infinity, maxZ = -Infinity;
  for (const r of rooms) {
    minX = Math.min(minX, r.x); minZ = Math.min(minZ, r.z);
    maxX = Math.max(maxX, r.x + r.w - 1); maxZ = Math.max(maxZ, r.z + r.d - 1);
  }
  return { minX, minZ, maxX, maxZ };
}

function levelKnown(level) { return roomsOnFloor(level).length > 0; }

function layout() {
  const rooms = roomsOnFloor(floor);
  const b = bounds(rooms.length ? rooms : ROOMS);
  const gridW = Math.max(1, b.maxX - b.minX + 1);
  const gridH = Math.max(1, b.maxZ - b.minZ + 1);
  const fit = Math.min((MAP_W - 10) / (gridW + 1), (MAP_H - 10) / (gridH + 1));
  const base = Math.min(Math.max(fit, 22.0), 28.0);
  const cell = Math.max(4.0, base * zoom);
  const contentW = gridW * cell, contentH = gridH * cell;
  let ox, oy;
  if (contentW > MAP_W - 6) {
    ox = MAP_X + MAP_W / 2 - (player.x - b.minX + 0.5) * cell + panX;
  } else {
    ox = MAP_X + MAP_W / 2 - contentW / 2 + panX;
  }
  if (contentH > MAP_H - 6) {
    oy = MAP_Y + MAP_H / 2 - (player.z - b.minZ + 0.5) * cell + panY;
  } else {
    oy = MAP_Y + MAP_H / 2 - contentH / 2 + panY;
  }
  return { ...b, gridW, gridH, cell, ox, oy };
}

function iconKey(rt) {
  switch (rt) {
    case "D": return "depart";
    case "T1": case "T2": case "T3": case "T4": return "taverne";
    case "Ca1": case "Ca2": case "Ca3": case "Ca4": return "camp";
    case "CC1": case "CC2": case "CC3": case "CC4": return "camp_central";
    case "Int1": case "Int2": case "Int3": return "intendant";
    case "Shop": return "shop";
    case "Bib1": case "Bib2": return "bibli";
    case "Centrale": return "centrale";
    case "Temple": return "temple";
    case "Chapelle1": case "Chapelle2": return "chapelle";
    case "Crypte1": case "Crypte2": return "crypte";
    case "Jardin": return "jardin";
    case "Arbre": return "arbre";
    case "Prison": return "prison";
    case "PrisonC1": case "PrisonC2": case "PrisonC3": case "PrisonC4": return "prison_c";
    case "puit": case "PuitDJ": case "PuitG": return "puits";
    case "Fin1": case "Fin2": return "fin";
    case "Loot1": return "loot";
    case "Lootdj1": case "Lootdj2": case "Lootdj3": return "loot_dj";
    case "TresorG": return "tresor";
    case "GardeManger": return "garde_manger";
    case "Fontaine": return "fontaine";
    case "Statue": return "statue";
    case "MarchandNoir": return "marche_noir";
    case "Orc": return "orc";
    case "Ogre": return "cyclope";
    case "M1": case "M2": case "M3": case "M4": return "monstre";
    case "M5": return "miniboss";
    case "MJ1": case "MJ2": case "MJ3": case "MJ4": case "MJ5": return "monstre_dj";
    case "TroneG1": case "TroneG2": return "trone";
    case "MG1": case "MG2": case "MG3": return "maison";
    case "PorteGob": return "portegob";
    case "MarchG": return "marchand";
    case "ArmG": return "armurerie";
    default: return null;
  }
}

function roomName(rt) { return NAMES[rt] || rt; }

function isWell(r) { return r.typeKey === "puit" || r.typeKey === "PuitDJ" || r.typeKey === "PuitG"; }

function clipToBadge(cx, cy, tx, ty, half) {
  const dx = tx - cx, dy = ty - cy;
  if (dx === 0 && dy === 0) return [cx, cy];
  let s = Infinity;
  if (dx !== 0) s = Math.min(s, half / Math.abs(dx));
  if (dy !== 0) s = Math.min(s, half / Math.abs(dy));
  return [cx + dx * s, cy + dy * s];
}

// Tracé d'encre continu aux angles arrondis, inspiré des liens SVG de DonjonViz
function strokeInk(points) {
  if (points.length < 2) return;
  ctx.save();
  ctx.lineCap = "round";
  ctx.lineJoin = "round";
  ctx.strokeStyle = "rgba(74, 54, 34, 0.92)";
  ctx.lineWidth = 2.6;
  ctx.beginPath();
  ctx.moveTo(points[0][0], points[0][1]);
  for (let i = 1; i < points.length; i++) ctx.lineTo(points[i][0], points[i][1]);
  ctx.stroke();
  ctx.restore();
}

// Construit les liaisons exactement comme DonjonViz : chaque cellule d'empreinte
// appartient à une salle (owner map) ; deux cellules voisines (haut/bas, gauche/droite)
// de salles différentes donnent un segment entre leurs CENTRES. Les grandes salles
// occupent toute leur empreinte : un couloir qui touche un bord se branche donc sur
// la bonne cellule d'entrée, et les angles restent naturels.
function buildCellLinks(rooms) {
  const owner = new Map();
  for (const r of rooms) {
    for (let dz = 0; dz < r.d; dz++) for (let dx = 0; dx < r.w; dx++) {
      owner.set((r.x + dx) + "," + (r.z + dz), r);
    }
  }
  const links = [];
  const seen = new Set();
  for (const [key, a] of owner) {
    const [cx, cz] = key.split(",").map(Number);
    for (const [nx, nz] of [[cx + 1, cz], [cx, cz + 1]]) {
      const b = owner.get(nx + "," + nz);
      if (!b || a === b) continue;
      const id = Math.min(rooms.indexOf(a), rooms.indexOf(b)) + "|"
               + Math.max(rooms.indexOf(a), rooms.indexOf(b)) + "|" + cx + "," + cz;
      if (seen.has(id)) continue;
      seen.add(id);
      links.push({
        a, b,
        ax: cx + 0.5, az: cz + 0.5,
        bx: nx + 0.5, bz: nz + 0.5,
      });
    }
  }
  return links;
}

// Bayer 4x4 pour un bord de révélation en pixels nets (aucun flou)
const BAYER = [
  [0, 8, 2, 10], [12, 4, 14, 6], [3, 11, 1, 9], [15, 7, 13, 5]
];

function cellSet(rooms) {
  const set = new Set();
  for (const r of rooms) for (let dz = 0; dz < r.d; dz++)
    for (let dx = 0; dx < r.w; dx++) set.add((r.x + dx) + "," + (r.z + dz));
  return set;
}

function drawFogLayer(lay, rooms) {
  const cells = cellSet(rooms);
  const fog = images.fogPixels;
  const off = document.createElement("canvas");
  off.width = MAP_W; off.height = MAP_H;
  const octx = off.getContext("2d");
  const img = octx.createImageData(MAP_W, MAP_H);
  const data = img.data;
  const feather = 0.45;
  for (let py = 0; py < MAP_H; py++) {
    const cy = MAP_Y + py + 0.5;
    const cellZ = (cy - lay.oy) / lay.cell + lay.minZ;
    const baseZ = Math.floor(cellZ);
    for (let px = 0; px < MAP_W; px++) {
      const cx = MAP_X + px + 0.5;
      const cellX = (cx - lay.ox) / lay.cell + lay.minX;
      const baseX = Math.floor(cellX);
      let best2 = feather * feather;
      for (let oz = -1; oz <= 1; oz++) {
        const cz = baseZ + oz;
        for (let ox = -1; ox <= 1; ox++) {
          const ccx = baseX + ox;
          if (!cells.has(ccx + "," + cz)) continue;
          const dx = Math.max(0, Math.max(ccx - cellX, cellX - (ccx + 1)));
          const dz = Math.max(0, Math.max(cz - cellZ, cellZ - (cz + 1)));
          const d2 = dx * dx + dz * dz;
          if (d2 < best2) best2 = d2;
        }
      }
      let revealed = false;
      if (best2 < feather * feather) {
        const dist = Math.sqrt(best2);
        if (dist < 0.20) revealed = true;
        else {
          const level = (1 - (dist - 0.20) / (feather - 0.20)) * 16;
          revealed = level > BAYER[py & 3][px & 3];
        }
      }
      const idx = (py * MAP_W + px) * 4;
      if (revealed) {
        data[idx + 3] = 0;
      } else {
        const fx = px & 63, fy = py & 63;
        const fi = (fy * 64 + fx) * 4;
        data[idx] = fog[fi]; data[idx + 1] = fog[fi + 1]; data[idx + 2] = fog[fi + 2]; data[idx + 3] = 255;
      }
    }
  }
  octx.putImageData(img, 0, 0);
  ctx.drawImage(off, MAP_X, MAP_Y);
}

function drawBackground() {
  ctx.imageSmoothingEnabled = false;
  ctx.drawImage(images.bg, 0, 0, BG_W, BG_H);
  ctx.drawImage(images.close, 4, 4, 38, 11);
  ctx.fillStyle = PARCHMENT;
  ctx.font = "bold 10px 'Courier New', monospace";
  ctx.textAlign = "center";
  ctx.textBaseline = "middle";
  ctx.fillText("Carte du donjon", BG_W / 2, 13);
  ctx.textAlign = "left";
  ctx.textBaseline = "alphabetic";
}

function drawTabs(mouseX, mouseY) {
  tabHits = [];
  let slot = 0;
  ctx.font = "bold 8px 'Courier New', monospace";
  ctx.textAlign = "center";
  ctx.textBaseline = "middle";
  for (let i = 0; i < 2; i++) {
    if (!levelKnown(i)) continue;
    const tx = PANEL_X + 2 + slot * 47;
    const ty = PANEL_Y + 16;
    slot++;
    const sel = floor === i;
    const img = sel ? images.tabSel : images.tab;
    ctx.drawImage(img, tx, ty, 44, 16);
    ctx.fillStyle = sel ? "#ffffff" : PARCHMENT;
    ctx.fillText(i === 0 ? "Niv. I" : "Niv. II", tx + 22, ty + 8.5);
    tabHits.push({ x: tx, y: ty, w: 44, h: 16, floor: i });
  }
  ctx.fillStyle = "#5a3a22";
  ctx.font = "bold 9px 'Courier New', monospace";
  ctx.fillText("Puits", PANEL_X + PANEL_W / 2, PANEL_Y + 56);
  ctx.textAlign = "left";
  ctx.textBaseline = "alphabetic";
}

function drawWellPanel(mouseX, mouseY) {
  wellHits = [];
  const wells = WELLS.filter(w => w.discovered && w.level === floor)
    .sort((a, b) => a.x - b.x || a.z - b.z);
  const startY = PANEL_Y + 66;
  ctx.font = "bold 8px 'Courier New', monospace";
  ctx.textAlign = "center";
  ctx.textBaseline = "middle";
  if (!wells.length) {
    ctx.fillStyle = "#5a3a22";
    ctx.fillText("Aucun puits", PANEL_X + PANEL_W / 2, startY + 10);
    ctx.fillText("découvert", PANEL_X + PANEL_W / 2, startY + 22);
    ctx.textAlign = "left"; ctx.textBaseline = "alphabetic";
    return;
  }
  wells.forEach((w, idx) => {
    const bx = PANEL_X + 2, by = startY + idx * 18;
    const hover = mouseX >= bx && mouseX < bx + 92 && mouseY >= by && mouseY < by + 16;
    ctx.drawImage(hover ? images.wellBtnHover : images.wellBtn, bx, by, 92, 16);
    ctx.fillStyle = hover ? "#ffffff" : PARCHMENT;
    ctx.fillText(roomName(w.typeKey), bx + 46, by + 8.5);
    wellHits.push({ x: bx, y: by, w: 92, h: 16, well: w });
  });
  ctx.textAlign = "left"; ctx.textBaseline = "alphabetic";
}

function render() {
  ctx.setTransform(2, 0, 0, 2, 0, 0);
  ctx.imageSmoothingEnabled = false;
  ctx.clearRect(0, 0, BG_W, BG_H);
  drawBackground();

  const rooms = roomsOnFloor(floor);
  const lay = layout();
  mapLayout = lay;
  hoverWell = null; hoverRoom = null;

  ctx.save();
  ctx.beginPath();
  ctx.rect(MAP_X, MAP_Y, MAP_W, MAP_H);
  ctx.clip();

  // brume + révélation pixel-art sans flou (dither net)
  drawFogLayer(lay, rooms);

  // chemins d'encre : même modèle que DonjonViz — un segment entre les centres
  // de chaque paire de cellules adjacentes (owner map), links derrière les badges.
  const half = BADGE_SIZE / 2 + 1.5;
  function roomCenter(r) {
    return [ lay.ox + (r.x - lay.minX + r.w / 2) * lay.cell,
             lay.oy + (r.z - lay.minZ + r.d / 2) * lay.cell ];
  }
  function cellPoint(cx, cz) {
    return [ lay.ox + (cx - lay.minX) * lay.cell,
             lay.oy + (cz - lay.minZ) * lay.cell ];
  }
  for (const link of buildCellLinks(rooms)) {
    const [ax, ay] = cellPoint(link.ax, link.az);
    const [bx, by] = cellPoint(link.bx, link.bz);
    let sx = ax, sy = ay, ex = bx, ey = by;
    if (iconKey(link.a.typeKey)) {
      const [cx, cy] = roomCenter(link.a);
      [sx, sy] = clipToBadge(cx, cy, bx, by, half);
    }
    if (iconKey(link.b.typeKey)) {
      const [cx, cy] = roomCenter(link.b);
      [ex, ey] = clipToBadge(cx, cy, ax, ay, half);
    }
    strokeInk([[sx, sy], [ex, ey]]);
  }

  // badges des salles importantes (1 par salle / composite)
  for (const r of rooms) {
    const key = iconKey(r.typeKey);
    if (!key || !images.icons[key]) continue;
    const cx = lay.ox + (r.x - lay.minX + r.w / 2) * lay.cell;
    const cy = lay.oy + (r.z - lay.minZ + r.d / 2) * lay.cell;
    const ix = Math.round(cx - BADGE_SIZE / 2);
    const iy = Math.round(cy - BADGE_SIZE / 2);
    ctx.fillStyle = "rgba(0,0,0,0.27)";
    ctx.fillRect(ix + 1, iy + 2, BADGE_SIZE, BADGE_SIZE);
    ctx.drawImage(images.badge, ix, iy, BADGE_SIZE, BADGE_SIZE);
    ctx.drawImage(images.icons[key], ix + 3, iy + 3, ICON_SIZE, ICON_SIZE);
    const mx = mouseXLabel[0], my = mouseXLabel[1];
    if (mx >= ix && mx < ix + BADGE_SIZE && my >= iy && my < iy + BADGE_SIZE) {
      hoverRoom = r;
      if (isWell(r)) {
        const w = WELLS.find(w => w.discovered && w.level === r.level && w.x === r.x && w.z === r.z);
        if (w) hoverWell = w;
      }
    }
    if (isWell(r)) {
      const w = WELLS.find(w => w.discovered && w.level === r.level && w.x === r.x && w.z === r.z);
      if (w) wellHits.push({ x: ix - 2, y: iy - 2, w: BADGE_SIZE + 4, h: BADGE_SIZE + 4, well: w });
    }
  }

  // marqueur joueur 16x16 net
  if (player.level === floor) {
    const pcx = lay.ox + (player.x - lay.minX + 0.5) * lay.cell;
    const pcy = lay.oy + (player.z - lay.minZ + 0.5) * lay.cell;
    ctx.drawImage(images.player, Math.round(pcx - 8), Math.round(pcy - 8), 16, 16);
  }
  ctx.restore();

  drawTabs(mouseXLabel[0], mouseXLabel[1]);
  drawWellPanel(mouseXLabel[0], mouseXLabel[1]);

  // infobulle simple en haut à gauche de la carte
  if (hoverWell) {
    msg.textContent = roomName(hoverWell.typeKey) + " — clic pour voyager (démo)";
  } else if (hoverRoom) {
    msg.textContent = roomName(hoverRoom.typeKey);
  } else {
    msg.textContent = "";
  }
}

// position souris en coordonnées logiques du canvas
let mouseXLabel = [0, 0];
function toLogical(ev) {
  const rect = canvas.getBoundingClientRect();
  return [ (ev.clientX - rect.left) * (BG_W / rect.width),
           (ev.clientY - rect.top) * (BG_H / rect.height) ];
}

canvas.addEventListener("mousemove", ev => {
  mouseXLabel = toLogical(ev);
  if (dragging) {
    const [mx, my] = mouseXLabel;
    panX += mx - lastX; panY += my - lastY;
    lastX = mx; lastY = my;
    panX = Math.max(-MAP_W * 2, Math.min(MAP_W * 2, panX));
    panY = Math.max(-MAP_H * 2, Math.min(MAP_H * 2, panY));
  }
  render();
});
canvas.addEventListener("mousedown", ev => {
  const [mx, my] = toLogical(ev);
  mouseXLabel = [mx, my];
  // onglets
  for (const t of tabHits) {
    if (mx >= t.x && mx < t.x + t.w && my >= t.y && my < t.y + t.h) {
      floor = t.floor; panX = 0; panY = 0; render(); return;
    }
  }
  // puits
  for (const h of wellHits) {
    if (mx >= h.x && mx < h.x + h.w && my >= h.y && my < h.y + h.h) {
      travelToWell(h.well); return;
    }
  }
  if (mx >= MAP_X && mx < MAP_X + MAP_W && my >= MAP_Y && my < MAP_Y + MAP_H) {
    dragging = true; lastX = mx; lastY = my;
    canvas.classList.add("dragging");
  }
});
window.addEventListener("mouseup", () => { dragging = false; canvas.classList.remove("dragging"); });
canvas.addEventListener("dblclick", () => { zoom = 1.0; panX = 0; panY = 0; render(); });
canvas.addEventListener("wheel", ev => {
  const [mx, my] = toLogical(ev);
  if (mx < MAP_X || mx >= MAP_X + MAP_W || my < MAP_Y || my >= MAP_Y + MAP_H) return;
  ev.preventDefault();
  const before = layout();
  const gx = (mx - before.ox) / before.cell;
  const gz = (my - before.oy) / before.cell;
  const factor = ev.deltaY < 0 ? 1.18 : 1 / 1.18;
  zoom = Math.max(0.6, Math.min(6.0, zoom * factor));
  const after = layout();
  panX += mx - (after.ox + gx * after.cell);
  panY += my - (after.oy + gz * after.cell);
  render();
}, { passive: false });

function travelToWell(w) {
  player = { x: w.x, z: w.z, level: w.level };
  msg.textContent = "Voyage vers " + roomName(w.typeKey) + " (démo)";
  render();
}

preload().then(render);
</script>
</body>
</html>
"""


def main():
    assets = load_assets()
    html = (TEMPLATE
            .replace("__ASSETS__", json.dumps(assets))
            .replace("__ROOMS__", json.dumps(ROOMS))
            .replace("__WELLS__", json.dumps(WELLS))
            .replace("__NAMES__", json.dumps(ROOM_NAMES, ensure_ascii=False)))
    with open(OUT, "w", encoding="utf-8") as f:
        f.write(html)
    print("Aperçu HTML généré :", os.path.relpath(OUT, BASE), f"({len(html)//1024} Ko)")


if __name__ == "__main__":
    main()
