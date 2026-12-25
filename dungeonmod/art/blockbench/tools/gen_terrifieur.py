#!/usr/bin/env python3
"""Génère le modèle, les textures, les animations et la source Blockbench du Terrifieur.

Prérequis : Blockbench ouvert avec le plugin MCP (port 3000).
Usage : python3 art/blockbench/tools/gen_terrifieur.py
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
from squelettes_models import resolve_coplanar  # noqa: E402
from terrifieur_animations import ANIMATIONS  # noqa: E402
from terrifieur_models import terrifieur_spec  # noqa: E402
from terrifieur_textures import MAT, TEX_SIZE, paint_from_layout  # noqa: E402

RES = MODULE / "src/main/resources/assets/dungeonmod"
ART = MODULE / "art/blockbench"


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


def generate():
    name = "terrifieur"
    spec = resolve_coplanar(terrifieur_spec())
    validate(name, spec)
    print(f"=== {name} : projet Blockbench « Terrifieur » ===")
    created = call_tool("create_project", {"name": "Terrifieur", "format": "bedrock"})
    if created.get("isError"):
        raise RuntimeError(created["result"]["content"][0]["text"])

    result = build_model(spec, TEX_SIZE, TEX_SIZE)
    layout = result["layout"]
    print(f"  modèle : {result['cubes']} cubes, {result['groups']} os, UV maxY={result['maxY']}")
    if result["maxY"] > TEX_SIZE:
        raise RuntimeError(f"atlas {TEX_SIZE} trop petit pour {name}: maxY={result['maxY']}")

    tex_path = RES / "textures/entity/terrifieur.png"
    glow_path = RES / "textures/entity/terrifieur_glowmask.png"
    paint_from_layout(layout, tex_path, glow_path, TEX_SIZE)
    print(f"  textures : {tex_path.relative_to(MODULE)} + glowmask")

    attach_texture(name, tex_path, TEX_SIZE, TEX_SIZE)
    install_animations(ANIMATIONS[name]())
    info = export_assets(
        "terrifieur",
        RES / "geo/terrifieur.geo.json",
        RES / "animations/terrifieur.animation.json",
        ART / "terrifieur.bbmodel",
        layout,
        tex_w=TEX_SIZE, tex_h=TEX_SIZE,
        visible_width=2.2, visible_height=3.0, visible_offset=(0, 1.5, 0),
    )
    print(f"  GeckoLib : {info['bones']} os, {info['cubes']} cubes, animations={info['animations']}")


if __name__ == "__main__":
    generate()
