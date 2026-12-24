#!/usr/bin/env python3
"""Génère les modèles, textures, animations et sources Blockbench des squelettes.

Prérequis : Blockbench ouvert avec le plugin MCP (port 3000).
Usage : python3 art/blockbench/tools/gen_squelettes.py [squelette ...]
"""
from __future__ import annotations

import sys
from pathlib import Path

TOOLS = Path(__file__).resolve().parent
MODULE = TOOLS.parents[2]
REPO = MODULE.parent

sys.path.insert(0, str(TOOLS))

from bb_mcp import call_tool  # noqa: E402
from bb_pipeline import attach_texture, build_model, export_assets, install_animations  # noqa: E402
from squelettes_animations import ANIMATIONS  # noqa: E402
from squelettes_models import SPECS, resolve_coplanar, coplanar_conflicts  # noqa: E402
from squelettes_textures import TEX_SIZE, MAT, paint_from_layout  # noqa: E402

RES = MODULE / "src/main/resources/assets/dungeonmod"
ART = MODULE / "art/blockbench"

CONFIGS = {
    "squelette": ("Squelette", "squelette", (2, 2, (0, 1, 0))),
    "squelette_mini": ("SqueletteMini", "squelette_mini", (1.6, 1.5, (0, 0.5, 0))),
    "squelette_lieutenant": ("SqueletteLieutenant", "squelette_lieutenant", (2.8, 2.4, (0, 1.2, 0))),
    "squelette_lancier": ("SqueletteLancier", "squelette_lancier", (2.4, 3.0, (0, 1.5, 0))),
    "squelette_archer": ("SqueletteArcher", "squelette_archer", (2.2, 2.2, (0, 1.1, 0))),
    "squelette_general": ("SqueletteGeneral", "squelette_general", (3.6, 3.2, (0, 1.6, 0))),
}


def validate(name, spec):
    bone_names = [b["name"] for b in spec["bones"]]
    assert len(bone_names) == len(set(bone_names)), f"{name}: os en double"
    cube_names = [c["name"] for c in spec["cubes"]]
    assert len(cube_names) == len(set(cube_names)), f"{name}: cubes en double"
    for c in spec["cubes"]:
        assert c["bone"] in bone_names, f"{name}: os inconnu {c['bone']}"
        assert c["mat"] in MAT, f"{name}: matériau inconnu {c['mat']}"
        for axis in range(3):
            dv = c["to"][axis] - c["from"][axis]
            assert dv > 0 and abs(dv - round(dv)) < 1e-6, (
                f"{name}/{c['name']}: taille non entière ou nulle sur axe {axis}: {dv}"
            )


def generate(name):
    project, geo_id, bounds = CONFIGS[name]
    spec = resolve_coplanar(SPECS[name]())
    validate(name, spec)
    print(f"=== {name} : projet Blockbench « {project} » ===")
    created = call_tool("create_project", {"name": project, "format": "bedrock"})
    if created.get("isError"):
        raise RuntimeError(created["result"]["content"][0]["text"])

    result = build_model(spec, TEX_SIZE, TEX_SIZE)
    layout = result["layout"]
    print(f"  modèle : {result['cubes']} cubes, {result['groups']} os, UV maxY={result['maxY']}")
    if result["maxY"] > TEX_SIZE:
        raise RuntimeError(f"atlas {TEX_SIZE} trop petit pour {name}: maxY={result['maxY']}")

    tex_path = RES / f"textures/entity/{name}.png"
    glow_path = RES / f"textures/entity/{name}_glowmask.png"
    paint_from_layout(layout, tex_path, glow_path, TEX_SIZE)
    print(f"  textures : {tex_path.relative_to(MODULE)} + glowmask")

    attach_texture(name, tex_path, TEX_SIZE, TEX_SIZE)
    install_animations(ANIMATIONS[name]())
    info = export_assets(
        geo_id,
        RES / f"geo/{name}.geo.json",
        RES / f"animations/{name}.animation.json",
        ART / f"{name}.bbmodel",
        layout,
        tex_w=TEX_SIZE, tex_h=TEX_SIZE,
        visible_width=bounds[0], visible_height=bounds[1], visible_offset=bounds[2],
    )
    print(f"  GeckoLib : {info['bones']} os, {info['cubes']} cubes, animations={info['animations']}")


def main():
    names = sys.argv[1:] or list(CONFIGS.keys())
    for n in names:
        if n not in CONFIGS:
            raise SystemExit(f"modèle inconnu: {n}")
        generate(n)


if __name__ == "__main__":
    main()
