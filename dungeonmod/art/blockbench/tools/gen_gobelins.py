#!/usr/bin/env python3
"""Génère les modèles, textures, animations et sources Blockbench des gobelins.

Prérequis : Blockbench ouvert avec le plugin MCP (serveur HTTP sur le port 3000).
Lancement depuis n'importe où :
    python3 art/blockbench/tools/gen_gobelins.py            # les 3 modèles
    python3 art/blockbench/tools/gen_gobelins.py gobelin_king
"""
from __future__ import annotations

import sys
from pathlib import Path

TOOLS = Path(__file__).resolve().parent
MODULE = TOOLS.parents[2]   # .../dungeonmod (racine Gradle, contient src/ et art/)
REPO = MODULE.parent        # racine du dépôt git (contient README.md)

sys.path.insert(0, str(TOOLS))

from bb_mcp import call_tool, eval_js  # noqa: E402
from bb_pipeline import attach_texture, build_model, export_assets, install_animations  # noqa: E402
from gobelins_animations import ANIMATIONS  # noqa: E402
from gobelins_models import SPECS  # noqa: E402
from gobelins_textures import MAT, TEX_SIZE, paint_from_layout  # noqa: E402

RES = MODULE / "src/main/resources/assets/dungeonmod"
ART = MODULE / "art/blockbench"

CONFIGS = {
    "goblin": {
        "project": "Gobelin",
        "texture": RES / "textures/entity/goblin_1.png",
        "geo": RES / "geo/goblin.geo.json",
        "anim": RES / "animations/goblin.animation.json",
        "bbmodel": ART / "gobelin.bbmodel",
        "geo_id": "gobelin",
        "bounds": (2, 3, (0, 1, 0)),
    },
    "goblin_thrower": {
        "project": "GobelinLanceur",
        "texture": RES / "textures/entity/goblin_2.png",
        "geo": RES / "geo/goblin_thrower.geo.json",
        "anim": RES / "animations/goblin_thrower.animation.json",
        "bbmodel": ART / "gobelin_lanceur.bbmodel",
        "geo_id": "gobelin_lanceur",
        "bounds": (2, 3, (0, 1, 0)),
    },
    "goblin_king": {
        "project": "RoiGobelin",
        "texture": RES / "textures/entity/goblin_king.png",
        "glow": RES / "textures/entity/goblin_king_glowmask.png",
        "geo": RES / "geo/goblin_king.geo.json",
        "anim": RES / "animations/goblin_king.animation.json",
        "bbmodel": ART / "roi_gobelin.bbmodel",
        "geo_id": "gobelin_roi",
        "bounds": (3, 3.8, (0, 1.7, 0)),
    },
    "goblin_big": {
        "project": "GrandGobelin",
        "texture": RES / "textures/entity/goblin_big.png",
        "glow": RES / "textures/entity/goblin_big_glowmask.png",
        "geo": RES / "geo/goblin_big.geo.json",
        "anim": RES / "animations/goblin_big.animation.json",
        "bbmodel": ART / "grand_gobelin.bbmodel",
        "geo_id": "grand_gobelin",
        "bounds": (3, 3.8, (0, 1.7, 0)),
    },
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
    cfg = CONFIGS[name]
    spec = SPECS[name]()
    validate(name, spec)
    print(f"=== {name} : projet Blockbench « {cfg['project']} » ===")
    created = call_tool("create_project", {"name": cfg["project"], "format": "bedrock"})
    if created.get("isError"):
        raise RuntimeError(f"create_project: {created['result']['content'][0]['text']}")

    result = build_model(spec, TEX_SIZE, TEX_SIZE)
    layout = result["layout"]
    print(f"  modèle construit : {result['cubes']} cubes, {result['groups']} os, UV maxY={result['maxY']}")

    cfg["texture"].parent.mkdir(parents=True, exist_ok=True)
    paint_from_layout(layout, str(cfg["texture"]), str(cfg["glow"]) if "glow" in cfg else None, TEX_SIZE)
    print(f"  texture peinte : {cfg['texture'].relative_to(REPO)}")

    attach_texture(cfg["texture"].stem, cfg["texture"], TEX_SIZE, TEX_SIZE)
    install_animations(ANIMATIONS[name]())

    vw, vh, voff = cfg["bounds"]
    info = export_assets(
        cfg["geo_id"], cfg["geo"], cfg["anim"], cfg["bbmodel"], layout,
        tex_w=TEX_SIZE, tex_h=TEX_SIZE, visible_width=vw, visible_height=vh, visible_offset=voff,
    )
    print(f"  exporté : {info['bones']} os, {info['cubes']} cubes, animations={info['animations']}")
    print(f"  -> {Path(info['geo']).relative_to(REPO)}")
    print(f"  -> {Path(info['anim']).relative_to(REPO)}")
    print(f"  -> {Path(info['bbmodel']).relative_to(REPO)}")


def main():
    names = sys.argv[1:] or list(CONFIGS.keys())
    for name in names:
        if name not in CONFIGS:
            raise SystemExit(f"modèle inconnu: {name} (choix: {', '.join(CONFIGS)})")
        generate(name)


if __name__ == "__main__":
    main()
