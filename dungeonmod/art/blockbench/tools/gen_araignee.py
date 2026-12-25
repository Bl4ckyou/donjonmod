#!/usr/bin/env python3
"""Génère modèles, textures, animations et sources Blockbench des araignées.

Prérequis : Blockbench ouvert avec le plugin MCP (port 3000).
Usage : python3 art/blockbench/tools/gen_araignee.py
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
from coffres_models import coplanar_conflicts  # noqa: E402
from araignee_animations import ANIMATIONS  # noqa: E402
from araignee_models import araignee_spec, araignee_mini_spec  # noqa: E402
from araignee_textures import MAT, SIZE, SIZE_MINI, paint_from_layout  # noqa: E402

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


def decorrelate(spec):
    """Décale chaque cube d'un epsilon unique (≤ 0,03 unité, invisible) en
    conservant ses dimensions entières : deux faces ne sont ainsi jamais
    exactement coplanaires (pas de z-fighting), sans déformer le modèle."""
    for i, c in enumerate(spec["cubes"]):
        d = i * 0.0001
        for axis in range(3):
            c["from"][axis] = round(c["from"][axis] + d, 4)
            c["to"][axis] = round(c["to"][axis] + d, 4)
    return spec


def generate(key, project_name, spec_fn, size, visible):
    spec = decorrelate(spec_fn())
    conflicts = coplanar_conflicts(spec)
    if conflicts:
        raise RuntimeError(f"{key}: faces coplanaires irréductibles: {conflicts[:6]}")
    validate(key, spec)
    print(f"=== {key} : projet Blockbench « {project_name} » ===")
    created = call_tool("create_project", {"name": project_name, "format": "bedrock"})
    if created.get("isError"):
        raise RuntimeError(created["result"]["content"][0]["text"])

    result = build_model(spec, size, size)
    layout = result["layout"]
    print(f"  modèle : {result['cubes']} cubes, {result['groups']} os, UV maxY={result['maxY']}")
    if result["maxY"] > size:
        raise RuntimeError(f"atlas {size} trop petit pour {key}: maxY={result['maxY']}")

    tex_path = RES / f"textures/entity/{key}.png"
    glow_path = RES / f"textures/entity/{key}_glowmask.png"
    paint_from_layout(layout, tex_path, glow_path, size)
    print(f"  textures : {tex_path.relative_to(MODULE)} + glowmask")

    attach_texture(key, tex_path, size, size)
    install_animations(ANIMATIONS[key]())
    info = export_assets(
        key,
        RES / f"geo/{key}.geo.json",
        RES / f"animations/{key}.animation.json",
        ART / f"{key}.bbmodel",
        layout,
        tex_w=size, tex_h=size,
        visible_width=visible[0], visible_height=visible[1], visible_offset=visible[2],
    )
    print(f"  GeckoLib : {info['bones']} os, {info['cubes']} cubes, animations={info['animations']}")


def generate_all():
    generate("araignee", "Araignee de l'Intendant", araignee_spec, SIZE,
             (3.6, 7.5, (0, 3.3, 0)))
    generate("araignee_mini", "Araignee mini", araignee_mini_spec, SIZE_MINI,
             (1.8, 0.9, (0, 0.35, 0)))


if __name__ == "__main__":
    generate_all()
