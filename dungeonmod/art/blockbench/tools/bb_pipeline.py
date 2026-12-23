"""Pipeline réutilisable pour créer des entités GeckoLib dans Blockbench.

Convention de coordonnées
-------------------------
Les specs Python (os, cubes) sont écrites dans le repère « exporté » Bedrock /
GeckoLib : Y vers le haut, avant = -Z, gauche de l'entité = +X. Le pipeline
applique automatiquement le miroir X de Blockbench au moment de créer le projet,
puis reconstruit le `.geo.json` final dans le même repère que les specs.
Les animations sont écrites dans le repère éditeur de Blockbench (le même que
les générateurs historiques Cyclope/Minotaure) : rx > 0 fait pivoter un membre
vers l'avant, rz > 0 penche vers +X, etc. Aucune conversion n'est appliquée :
Blockbench exporte ensuite les rotations dans le bon sens pour GeckoLib.

Un exemple complet et commenté : `art/blockbench/tools/gen_gobelins.py`.
"""
from __future__ import annotations

import json
import os
from pathlib import Path

from bb_mcp import create_texture_from_png, eval_js, export_model


def _clean_float(v):
    v = round(float(v), 4)
    return int(v) if v == int(v) else v


def mirror_bone_x(spec):
    """Retourne une spec prête pour Blockbench (miroir X des pivots/cubes)."""
    bones = []
    for b in spec["bones"]:
        nb = dict(b)
        px, py, pz = b["pivot"]
        nb["pivot"] = [-px, py, pz]
        bones.append(nb)
    cubes = []
    for c in spec["cubes"]:
        nc = dict(c)
        fx, fy, fz = c["from"]
        tx, ty, tz = c["to"]
        nc["from"] = [-tx, fy, fz]
        nc["to"] = [-fx, ty, tz]
        cubes.append(nc)
    return {"bones": bones, "cubes": cubes}


def build_model(spec, tex_w=256, tex_h=256):
    """Remplace le contenu du projet Blockbench courant par le modèle `spec`.

    Retourne le layout UV (nom de cube -> uv/mat/size) à passer au peintre.
    """
    bb_spec = mirror_bone_x(spec)
    js = r"""
(() => {
  try {
    Undo.initEdit({elements: [], outliner: [], animations: [], textures: []});
    Project.texture_width = %d;
    Project.texture_height = %d;
    const spec = %s;
    for (const e of [...Project.elements]) { try { e.remove(); } catch(_){} }
    for (const g of [...Project.groups]) { try { g.remove(); } catch(_){} }
    for (const a of [...Project.animations]) { try { a.remove(); } catch(_){} }
    const groups = {};
    for (const b of spec.bones) {
      const parent = b.parent === "root" ? "root" : groups[b.parent];
      const g = new Group({name: b.name, origin: b.pivot});
      if (b.rotation) g.rotation = b.rotation;
      g.addTo(parent);
      g.init();
      groups[b.name] = g;
    }
    const TEX = %d, TEXH = %d, PAD = 1;
    let cx = PAD, cy = PAD, rowH = 0, maxY = 0;
    const layout = {};
    for (const c of spec.cubes) {
      const dx = c.to[0] - c.from[0], dy = c.to[1] - c.from[1], dz = c.to[2] - c.from[2];
      const bw = 2 * (dx + dz), bh = dy + dz;
      if (bw + 2 * PAD > TEX) throw new Error("cube trop grand pour la texture: " + c.name + " " + bw);
      if (cx + bw + PAD > TEX) { cx = PAD; cy += rowH + PAD; rowH = 0; }
      if (cy + bh + PAD > TEXH) throw new Error("texture pleine au cube: " + c.name + " y=" + cy);
      const uv = [cx, cy];
      cx += bw + PAD;
      rowH = Math.max(rowH, bh);
      maxY = Math.max(maxY, cy + bh);
      const cube = new Cube({name: c.name, from: c.from, to: c.to, origin: c.origin || [0, 0, 0]});
      cube.addTo(groups[c.bone]);
      cube.init();
      cube.uv_offset = uv;
      cube.box_uv = true;
      cube.autouv = 0;
      layout[c.name] = {uv, mat: c.mat, size: [dx, dy, dz], bone: c.bone, name: c.name};
    }
    Undo.finishEdit("build model");
    Canvas.updateAll();
    return JSON.stringify({ok: true, maxY, cubes: Project.elements.length,
                           groups: Project.groups.length, layout});
  } catch (e) { return JSON.stringify({err: String(e), stack: (e.stack || "").slice(0, 800)}); }
})()
""" % (tex_w, tex_h, json.dumps(bb_spec), tex_w, tex_h)
    result = eval_js(js)
    if result.get("err"):
        raise RuntimeError(f"build_model: {result['err']}\n{result.get('stack', '')}")
    return result


def attach_texture(name, png_path, tex_w=256, tex_h=256):
    """Crée la texture dans Blockbench, l'assigne au projet et à tous les cubes."""
    eval_js("Project.texture_width=%d; Project.texture_height=%d; true;" % (tex_w, tex_h))
    res = create_texture_from_png(name, str(png_path), tex_w, tex_h)
    if res.get("isError"):
        raise RuntimeError(f"create_texture: {res['result']['content'][0]['text']}")
    js = r"""
(() => {
  const tex = Texture.all.filter(Boolean).slice(-1)[0];
  if (!tex) return JSON.stringify({err: "aucune texture créée"});
  tex.select();
  for (const c of Project.elements) {
    if (c.applyTexture) c.applyTexture(tex, true);
  }
  Canvas.updateAll();
  return JSON.stringify({ok: true, uuid: tex.uuid, w: tex.width, h: tex.height});
})()
"""
    result = eval_js(js)
    if not isinstance(result, dict) or result.get("err"):
        raise RuntimeError(f"attach_texture: {result}")
    return result


def _convert_rotation(v):
    # Les specs sont déjà en coordonnées éditeur Blockbench (comme les scripts
    # historiques Cyclope/Minotaure) : on transmet telles quelles.
    return list(v)


def _convert_position(v):
    return list(v)


def install_animations(anim_specs):
    """Installe les animations dans Blockbench et retourne le JSON compilé.

    `anim_specs` : {nom: {"length": secondes, "loop": bool, "bones": {
        os: {"rotation": [(t, [rx,ry,rz]), ...], "position": [...], "scale": [...]}
    }}}
    """
    cleaned = []
    for name, a in anim_specs.items():
        bones = {}
        for bone, channels in a["bones"].items():
            b = {}
            for channel, keys in channels.items():
                conv = {"rotation": _convert_rotation, "position": _convert_position}.get(channel)
                b[channel] = [[float(t), conv(v) if conv else v] for t, v in keys]
            bones[bone] = b
        cleaned.append({
            "name": name,
            "length": float(a["length"]),
            "loop": bool(a.get("loop", False)),
            "bones": bones,
        })
    js = r"""
(() => {
  try {
    Undo.initEdit({animations: []});
    for (const old of [...Project.animations]) { try { old.remove(); } catch(_){} }
    const specs = %s;
    for (const spec of specs) {
      const anim = new Animation({name: spec.name, loop: spec.loop ? 'loop' : 'once', length: spec.length});
      anim.add();
      for (const [boneName, chans] of Object.entries(spec.bones)) {
        const g = Project.groups.find(x => x.name === boneName);
        if (!g) continue;
        const ba = anim.getBoneAnimator(g);
        if (!ba) continue;
        for (const [channel, keys] of Object.entries(chans)) {
          for (const [t, v] of keys) {
            const kf = new Keyframe({channel, time: t, data_points: [{x: v[0], y: v[1], z: v[2]}]}, undefined, ba);
            ba.pushKeyframe(kf);
          }
        }
      }
    }
    Undo.finishEdit("install animations");
    Canvas.updateAll();
    return JSON.stringify({ok: true, names: Project.animations.map(a => a.name)});
  } catch (e) { return JSON.stringify({err: String(e), stack: (e.stack || "").slice(0, 800)}); }
})()
""" % json.dumps(cleaned)
    result = eval_js(js)
    if result.get("err"):
        raise RuntimeError(f"install_animations: {result['err']}\n{result.get('stack', '')}")
    return result


def _face_uv(u, v, w, h, d):
    return {
        "up": {"uv": [u + d, v], "uv_size": [w, d]},
        "down": {"uv": [u + d + w, v], "uv_size": [w, -d]},
        "east": {"uv": [u, v + d], "uv_size": [d, h]},
        "north": {"uv": [u + d, v + d], "uv_size": [w, h]},
        "west": {"uv": [u + d + w, v + d], "uv_size": [d, h]},
        "south": {"uv": [u + 2 * d + w, v + d], "uv_size": [w, h]},
    }


def export_assets(geo_id, geo_path, anim_path, bbmodel_path, layout, tex_w=256, tex_h=256,
                  visible_width=2, visible_height=3, visible_offset=(0, 1, 0)):
    """Écrit le `.geo.json`, l'`.animation.json` et le `.bbmodel` source."""
    code = ("JSON.stringify({els:Project.elements.map(e=>({name:e.name,from:e.from,to:e.to,uv:e.uv_offset,"
            "parent:e.parent&&e.parent.name})), groups:Project.groups.map(g=>({name:g.name,origin:g.origin,"
            "rotation:g.rotation,parent:g.parent&&g.parent.name}))})")
    obj = eval_js(code)
    raw_geo = export_model(codec_id="bedrock", max_content_length=2_000_000)
    bbgeo = json.loads(raw_geo["content"])["minecraft:geometry"][0]
    bbrot = {b["name"]: b.get("rotation") for b in bbgeo["bones"]}

    bones = []
    groups = obj["groups"]
    els_by_parent = {}
    for e in obj["els"]:
        els_by_parent.setdefault(e["parent"], []).append(e)
    for g in groups:
        bone = {"name": g["name"]}
        p = g.get("parent")
        if p and p != "root" and any(x["name"] == p for x in groups):
            bone["parent"] = p
        bone["pivot"] = [_clean_float(-g["origin"][0]), _clean_float(g["origin"][1]), _clean_float(g["origin"][2])]
        rot = bbrot.get(g["name"])
        if rot and any(abs(v) > 1e-6 for v in rot):
            bone["rotation"] = rot
        cubes = []
        for e in els_by_parent.get(g["name"], []):
            info = layout[e["name"]]
            fx, fy, fz = e["from"]
            tx, ty, tz = e["to"]
            # Blockbench exporte en miroir X : on remet dans le repère GeckoLib
            origin = [_clean_float(-tx), _clean_float(fy), _clean_float(fz)]
            size = [_clean_float(tx - fx), _clean_float(ty - fy), _clean_float(tz - fz)]
            u, v = e["uv"]
            dx, dy, dz = size
            cubes.append({
                "origin": origin,
                "size": size,
                "uv": _face_uv(u, v, dx, dy, dz),
                "name": e["name"],
                "material_instance": info["mat"],
            })
        if cubes:
            bone["cubes"] = cubes
        bones.append(bone)

    geo = {
        "format_version": "1.12.0",
        "minecraft:geometry": [{
            "description": {
                "identifier": f"geometry.{geo_id}",
                "texture_width": tex_w,
                "texture_height": tex_h,
                "visible_bounds_width": visible_width,
                "visible_bounds_height": visible_height,
                "visible_bounds_offset": list(visible_offset),
            },
            "bones": bones,
        }],
    }
    Path(geo_path).parent.mkdir(parents=True, exist_ok=True)
    Path(geo_path).write_text(json.dumps(geo, indent=2) + "\n", encoding="utf-8")

    raw_anim = eval_js("JSON.stringify(AnimationCodec.codecs.bedrock.compileFile(Project.animations))")
    if isinstance(raw_anim, str):
        raw_anim = json.loads(raw_anim)
    Path(anim_path).parent.mkdir(parents=True, exist_ok=True)
    Path(anim_path).write_text(json.dumps(raw_anim, indent=2) + "\n", encoding="utf-8")

    raw_bb = export_model(codec_id="project", max_content_length=2_000_000)
    Path(bbmodel_path).parent.mkdir(parents=True, exist_ok=True)
    Path(bbmodel_path).write_text(raw_bb["content"], encoding="utf-8")

    return {
        "bones": len(bones),
        "cubes": sum(len(b.get("cubes", [])) for b in bones),
        "animations": list(raw_anim.get("animations", {}).keys()),
        "geo": str(geo_path),
        "anim": str(anim_path),
        "bbmodel": str(bbmodel_path),
    }


def create_project(name, format_id="bedrock"):
    from bb_mcp import call_tool
    return call_tool("create_project", {"name": name, "format": format_id})
