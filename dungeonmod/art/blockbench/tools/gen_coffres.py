"""Génère les 4 coffres de récompense sous Blockbench (MCP) :

- modèles GeckoLib (.geo.json) avec os `base`/`lid` + animations open/close/idle,
- atlas 128x128 peints procéduralement,
- modèles Java statiques (variante `display`) pour la chute des coffres de boss,
- sources .bbmodel versionnées dans art/blockbench/.

Usage : python3 art/blockbench/tools/gen_coffres.py [coffre_monstre ...]
"""
from __future__ import annotations

import json
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE))

from bb_mcp import call_tool  # noqa: E402
from bb_pipeline import attach_texture, build_model, export_assets, install_animations  # noqa: E402
from coffres_models import SPECS, TEX_SIZE, coffre_animations, coplanar_conflicts, resolve_coplanar  # noqa: E402
from coffres_textures import paint_atlas  # noqa: E402

ROOT = HERE.parents[3]  # dépôt (dossier contenant dungeonmod/)
MOD = ROOT / "dungeonmod"
ASSETS = MOD / "src/main/resources/assets/dungeonmod"
ART = MOD / "art/blockbench"


def _java_display_model(spec, layout, tex_id, tex_size):
    scale = 16.0 / tex_size
    elements = []
    for c in spec["cubes"]:
        info = layout[c["name"]]
        u, v = info["uv"]
        dx, dy, dz = info["size"]
        u, v = int(round(u)), int(round(v))
        dx, dy, dz = int(round(dx)), int(round(dy)), int(round(dz))
        rects = {
            "up": (u + dz, v, dx, dz),
            "down": (u + dz + dx, v, dx, dz),
            "east": (u, v + dz, dz, dy),
            "north": (u + dz, v + dz, dx, dy),
            "west": (u + dz + dx, v + dz, dz, dy),
            "south": (u + 2 * dz + dx, v + dz, dx, dy),
        }
        faces = {}
        for face, (rx, ry, rw, rh) in rects.items():
            faces[face] = {
                "uv": [round(rx * scale, 4), round(ry * scale, 4),
                       round((rx + rw) * scale, 4), round((ry + rh) * scale, 4)],
                "texture": "#0",
            }
        fx, fy, fz = c["from"]
        tx, ty, tz = c["to"]
        elements.append({
            "from": [fx + 8, fy, fz + 8],
            "to": [tx + 8, ty, tz + 8],
            "faces": faces,
        })
    return {
        "textures": {
            "0": f"dungeonmod:block/{tex_id}",
            "particle": f"dungeonmod:block/{tex_id}",
        },
        "elements": elements,
    }


def generate(name):
    spec = resolve_coplanar(SPECS[name]())
    conflicts = coplanar_conflicts(spec)
    if conflicts:
        raise RuntimeError(f"{name}: faces coplanaires visibles (z-fighting): {conflicts[:8]}")
    print(f"=== {name} : projet Blockbench « {name} » ===")
    created = call_tool("create_project", {"name": name, "format": "bedrock"})
    if created.get("isError"):
        raise RuntimeError(created["result"]["content"][0]["text"])

    result = build_model(spec, TEX_SIZE, TEX_SIZE)
    layout = result["layout"]
    print(f"  modèle : {result['cubes']} cubes, {result['groups']} os, UV maxY={result['maxY']}")
    if result["maxY"] > TEX_SIZE:
        raise RuntimeError(f"atlas {TEX_SIZE} trop petit pour {name}: maxY={result['maxY']}")

    tex_path = ASSETS / f"textures/block/{name}.png"
    paint_atlas(layout, tex_path)
    print(f"  texture peinte : {tex_path.relative_to(MOD)}")

    attach_texture(name, tex_path, TEX_SIZE, TEX_SIZE)
    install_animations(coffre_animations(name.replace("coffre_", "")))

    info = export_assets(
        name,
        ASSETS / f"geo/{name}.geo.json",
        ASSETS / f"animations/{name}.animation.json",
        ART / f"{name}.bbmodel",
        layout,
        tex_w=TEX_SIZE, tex_h=TEX_SIZE,
        visible_width=2, visible_height=1.5, visible_offset=(0, 0.5, 0),
    )
    print(f"  GeckoLib : {info['bones']} os, {info['cubes']} cubes, animations={info['animations']}")

    java_model = _java_display_model(spec, layout, name, TEX_SIZE)
    java_path = ASSETS / f"models/block/{name}_display.json"
    java_path.parent.mkdir(parents=True, exist_ok=True)
    java_path.write_text(json.dumps(java_model, indent=2) + "\n", encoding="utf-8")
    print(f"  modèle Java display : {java_path.relative_to(MOD)}")


def main():
    names = sys.argv[1:] or list(SPECS.keys())
    for name in names:
        generate(name)


if __name__ == "__main__":
    main()
