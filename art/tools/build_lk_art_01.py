"""LK-ART-01 build: writes editable SVG sources and renders staged PNG exports.

Run:  D:\\GameDev\\Tools\\PythonAssetEnv\\Scripts\\python.exe art\\tools\\build_lk_art_01.py
Deterministic: fixed seeds, same Inkscape/Pillow versions -> identical bytes on rerun
(verified by qa_lk_art_01.py sha256 manifest).

Outputs stay in art/LK-ART-01/{src,export}; nothing is written to assets/ or game code.
"""
from __future__ import annotations

import json
import shutil
import sys
import tempfile
from pathlib import Path

import numpy as np
from PIL import Image

TOOLS = Path(__file__).resolve().parent
sys.path.insert(0, str(TOOLS))

from lkart.chars import Pose, enemy_ordinary, flower_nature, slime_fire  # noqa: E402
from lkart.fx import (ACTIVATE_FRAMES, EFFECTS, ability_icon, activate_overlay, effect_badge,  # noqa: E402
                      heart_kingdom, impact_fire, projectile_fire, ring_overlay)
from lkart.style import STYLES  # noqa: E402
from lkart.svgkit import postprocess, render_svg  # noqa: E402
from lkart.tiles import FRAGMENT, board_svg  # noqa: E402

ROOT = TOOLS.parents[1]
ART = ROOT / "art" / "LK-ART-01"
SRC = ART / "src"
EXP = ART / "export"
HI = Path(tempfile.gettempdir()) / "opencode" / "lkart_hi"
TMP = Path(tempfile.gettempdir()) / "opencode" / "lkart_tmp"

# display contract used by fragments and previews (see ART_BIBLE.md)
SPRITE_PER_CELL = 1.25   # 256 px source canvas displayed at 1.25 * cell (see ART_BIBLE.md)
GROUND_OFFSET = 0.16     # pivot (128,218) placed 0.16 cell below the cell centre

CELL_FRAGMENT = 160      # 4x3 cells -> 640x480
CELL_BOARD = 102.5       # quiet_path 8x4 in the 1280x720 wide layout -> 820x410


SRC_MAP: dict[str, str] = {}   # src_rel -> exp_rel for every rendered file (used to prune stale sources)


def _render(svg, src_rel: str, exp_rel: str, size, seed: int, grain=0.0, lowfreq=0.0, edge=0.0, hi=2):
    """Render Svg -> hi-res PNG -> postprocess -> export PNG. SVG source is kept byte-identical."""
    SRC_MAP[src_rel] = exp_rel
    src_path = SRC / src_rel
    src_path.parent.mkdir(parents=True, exist_ok=True)
    src_path.write_text(svg.tostring(), encoding="utf-8")
    hi_png = HI / (exp_rel.replace("/", "__")[:-4] + "__hi.png")
    w, h = size if isinstance(size, tuple) else (size, size)
    render_svg(svg.tostring(), hi_png, w * hi, h * hi)
    dst = EXP / exp_rel
    postprocess(hi_png, dst, size, grain=grain, lowfreq=lowfreq, edge=edge, seed=seed)
    return dst


def _seed(base: int, key: str) -> int:
    return base * 131 + sum(ord(c) * (i + 1) for i, c in enumerate(key)) % 100003


def sprite(st, svg, rel_dir, name, key):
    """Standard character sprite post-process (grain + wash + pigment pooling for B/C)."""
    return _render(svg, f"variant_{st.key}/{rel_dir}/{name}.svg", f"variant_{st.key}/{rel_dir}/{name}.png", 256,
                   seed=_seed(st.seed, name + rel_dir), grain=st.grain, lowfreq=st.lowfreq, edge=st.edge)


def compose_fragment(st, bg_png: Path, defender: Path, flower: Path, enemy: Path, out_png: Path):
    """Composite the 4x3 quiet_path fragment: flower (2,1), fire slime (3,1), enemy on the road."""
    cell = CELL_FRAGMENT
    S = round(SPRITE_PER_CELL * cell)
    base = Image.open(bg_png).convert("RGBA")
    W, H = base.size

    def put(sprite_path, cell_col, cell_row, anchor="cell"):
        sp = Image.open(sprite_path).convert("RGBA").resize((S, S), Image.LANCZOS)
        if anchor == "cell":
            cx_, cy_ = (cell_col + 0.5) * cell, (cell_row + 0.5) * cell + GROUND_OFFSET * cell
        else:  # explicit pixel ground point
            cx_, cy_ = cell_col, cell_row
        x = int(round(cx_ - S / 2))
        y = int(round(cy_ - 218 / 256 * S))
        # robust composite: crop the sprite to the part that lands inside the canvas
        x0, y0 = max(0, x), max(0, y)
        x1, y1 = min(W, x + S), min(H, y + S)
        if x1 > x0 and y1 > y0:
            base.alpha_composite(sp.crop((x0 - x, y0 - y, x1 - x, y1 - y)), (x0, y0))

    # far-to-near: flower (back), slime, enemy
    put(flower, 2, 1)
    put(defender, 3, 1)
    put(enemy, 330, 400, anchor="point")
    base.save(out_png, "PNG", optimize=True)


def make_sheet(frames, cols, out_png: Path, rows=1):
    fw, fh = Image.open(frames[0]).size
    sheet = Image.new("RGBA", (fw * cols, fh * rows), (0, 0, 0, 0))
    for i, f in enumerate(frames):
        im = Image.open(f).convert("RGBA")
        sheet.paste(im, ((i % cols) * fw, (i // cols) * fh))
    sheet.save(out_png, "PNG", optimize=True)
    return out_png


IDLE_POSES = [
    Pose(sx=1.000, sy=1.000, sway=0.00, glow=1.00),
    Pose(sx=0.988, sy=1.030, sway=0.55, glow=1.05),
    Pose(sx=0.982, sy=1.045, sway=0.95, glow=1.10),
    Pose(sx=0.992, sy=1.022, sway=0.35, blink=1.0, glow=1.00),
    Pose(sx=1.028, sy=0.968, sway=-0.55, glow=0.95),
    Pose(sx=1.012, sy=0.986, sway=-0.25, glow=0.98),
]
ATTACK_POSES = [
    Pose(sx=1.035, sy=0.955, sway=-0.30, narrow=0.50, charge=0.45, mouth=2, glow=1.10),
    Pose(sx=1.060, sy=0.925, sway=-0.10, narrow=0.90, charge=1.00, mouth=2, glow=1.25),
    Pose(sx=0.950, sy=1.065, sway=0.30, burst=0.75, mouth=1, glow=1.35, attack_fx=True),
    Pose(sx=0.965, sy=1.040, sway=-0.40, burst=1.00, mouth=1, glow=1.20, attack_fx=True),
    Pose(sx=1.020, sy=0.978, sway=-0.50, burst=0.35, mouth=0, glow=1.05, attack_fx=True),
    Pose(sx=0.995, sy=1.012, sway=0.30, burst=0.0, mouth=0, glow=1.00),
    Pose(sx=1.004, sy=0.995, sway=0.10, glow=1.00),
]
IMPACT_FRAMES = 6
PROJECTILE_FRAMES = 4


def main():
    if TMP.exists():
        shutil.rmtree(TMP)
    TMP.mkdir(parents=True, exist_ok=True)
    HI.mkdir(parents=True, exist_ok=True)
    manifest = {"tools": {"inkscape": "1.4.4", "pillow": "13.0.0", "numpy": "2.4.6"},
                "sprite_per_cell": SPRITE_PER_CELL, "ground_offset": GROUND_OFFSET,
                "animations": {"idle": {"frames": len(IDLE_POSES), "fps": 8, "loop": True, "pivot": [128, 218]},
                               "attack": {"frames": len(ATTACK_POSES), "fps": 12.5, "loop": False, "pivot": [128, 218]},
                               "impact": {"frames": IMPACT_FRAMES, "fps": 16.67, "loop": False, "pivot": [128, 128], "hero_frame": 2},
                               "projectile": {"frames": PROJECTILE_FRAMES, "fps": 10, "loop": True, "pivot": [128, 128]},
                               # LK-ART-01.1: transient synergy activation pulse (replaces the persistent halo arcs)
                               "synergy_activation": {"frames": ACTIVATE_FRAMES, "fps": 16.67, "loop": False,
                                                      "ms": ACTIVATE_FRAMES * 60, "anchor": [128, 216]}},
                "files": []}

    def note(path: Path):
        manifest["files"].append(str(path.relative_to(ART)).replace("\\", "/"))

    # ------------------------------------------------------------------ variants A, B, C
    for key, st in STYLES.items():
        sp = f"variant_{key}"
        slime = sprite(st, slime_fire(st, 1), "slimes", "slime_fire_lv01_idle", "slime")
        note(slime)
        enemy = sprite(st, enemy_ordinary(st), "enemies", "enemy_ordinary_idle", "enemy")
        note(enemy)
        flower = sprite(st, flower_nature(st), "flowers", "flower_nature_idle", "flower")
        note(flower)
        # board fragment background + composite
        bg = board_svg(st, FRAGMENT, CELL_FRAGMENT, seed=11)
        bg_rel = f"{sp}/terrain/board_fragment_quiet_path_{key}_bg.png"
        _render(bg, f"{sp}/terrain/board_fragment_quiet_path_{key}_bg.svg", bg_rel, (640, 480),
                seed=_seed(st.seed, "fragment"), grain=st.grain * 0.55, lowfreq=st.lowfreq * 0.7, edge=0.0, hi=2)
        frag = EXP / f"{sp}/terrain/board_fragment_quiet_path_{key}.png"
        compose_fragment(st, EXP / bg_rel, slime, flower, enemy, frag)
        note(EXP / bg_rel); note(frag)

        if key == "B":
            # tiers 2 and 3, same pivot and canvas
            for tier in (2, 3):
                p = sprite(st, slime_fire(st, tier), "slimes", f"slime_fire_lv0{tier}_idle", f"slime{tier}")
                note(p)

            # idle animation
            idle_frames = []
            for i, pose in enumerate(IDLE_POSES):
                p = _render(slime_fire(st, 1, pose), f"{sp}/anim/slime_fire_lv01_idle_{i + 1:02d}.svg",
                            f"{sp}/anim/idle_frames/slime_fire_lv01_idle_{i + 1:02d}.png", 256,
                            seed=_seed(st.seed, f"idle{i}"), grain=st.grain, lowfreq=st.lowfreq, edge=st.edge)
                idle_frames.append(p); note(p)
            note(make_sheet(idle_frames, 6, EXP / f"{sp}/anim/slime_fire_lv01_idle_sheet.png"))

            # attack animation
            atk_frames = []
            for i, pose in enumerate(ATTACK_POSES):
                p = _render(slime_fire(st, 1, pose), f"{sp}/anim/slime_fire_lv01_attack_{i + 1:02d}.svg",
                            f"{sp}/anim/attack_frames/slime_fire_lv01_attack_{i + 1:02d}.png", 256,
                            seed=_seed(st.seed, f"attack{i}"), grain=st.grain, lowfreq=st.lowfreq, edge=st.edge)
                atk_frames.append(p); note(p)
            note(make_sheet(atk_frames, 7, EXP / f"{sp}/anim/slime_fire_lv01_attack_sheet.png"))

            # projectile (4-frame spin loop, frame 1 is the registry still)
            proj_frames = []
            for i in range(PROJECTILE_FRAMES):
                p = _render(projectile_fire(st, phase_deg=-i * 15.0), f"{sp}/projectiles/projectile_fire_{i + 1:02d}.svg",
                            f"{sp}/anim/projectile_frames/projectile_fire_{i + 1:02d}.png", 256,
                            seed=_seed(st.seed, f"proj{i}"), grain=st.grain * 0.8, lowfreq=st.lowfreq * 0.6, edge=st.edge)
                proj_frames.append(p); note(p)
            (EXP / f"{sp}/projectiles").mkdir(parents=True, exist_ok=True)
            (EXP / f"{sp}/vfx").mkdir(parents=True, exist_ok=True)
            shutil.copyfile(proj_frames[0], EXP / f"{sp}/projectiles/projectile_fire.png")
            note(EXP / f"{sp}/projectiles/projectile_fire.png")
            note(make_sheet(proj_frames, PROJECTILE_FRAMES, EXP / f"{sp}/projectiles/projectile_fire_sheet.png"))

            # impact VFX (6 frames, frame index 1 is the hero still)
            imp_frames = []
            for i in range(IMPACT_FRAMES):
                p = _render(impact_fire(st, i), f"{sp}/vfx/vfx_impact_fire_{i + 1:02d}.svg",
                            f"{sp}/anim/impact_frames/vfx_impact_fire_{i + 1:02d}.png", 256,
                            seed=_seed(st.seed, f"imp{i}"), grain=st.grain * 0.7, lowfreq=st.lowfreq * 0.5, edge=st.edge)
                imp_frames.append(p); note(p)
            shutil.copyfile(imp_frames[1], EXP / f"{sp}/vfx/vfx_impact_fire.png")
            note(EXP / f"{sp}/vfx/vfx_impact_fire.png")
            note(make_sheet(imp_frames, IMPACT_FRAMES, EXP / f"{sp}/vfx/vfx_impact_fire_sheet.png"))

            # ability icon
            p = _render(ability_icon(st, "ignite"), f"{sp}/icons/icon_ability_ignite.svg", f"{sp}/icons/icon_ability_ignite.png",
                        256, seed=_seed(st.seed, "ability"), grain=st.grain * 0.8, lowfreq=st.lowfreq * 0.6, edge=st.edge)
            note(p)

            # effect badges (all 7 synergy effects)
            for eff in EFFECTS:
                p = _render(effect_badge(st, eff), f"{sp}/synergy/badge_{eff}.svg", f"{sp}/synergy/badge_{eff}.png",
                            256, seed=_seed(st.seed, "badge" + eff), grain=st.grain * 0.7, lowfreq=st.lowfreq * 0.5, edge=st.edge)
                note(p)
            # badges at small icon size are rendered by Lanczos downsample of the 256 export (see QA / boards)

            # synergy ground rings (LK-ART-01.1: only for linked units; no idle socket, no persistent arcs)
            overlays = {
                "ring_aura_ignite": ring_overlay(st, [("ignite", "solid")]),
                "ring_aura_critical": ring_overlay(st, [("critical", "dot")]),
                "ring_combined_ignite_critical": ring_overlay(st, [("ignite", "solid"), ("critical", "dot")]),
            }
            for name, svg in overlays.items():
                p = _render(svg, f"{sp}/synergy/{name}.svg", f"{sp}/synergy/{name}.png", 256,
                            seed=_seed(st.seed, name), grain=st.grain * 0.6, lowfreq=st.lowfreq * 0.4, edge=st.edge)
                note(p)
            # transient synergy activation pulse: 6 frames x 60 ms = 360 ms, one-shot, fades to zero
            for aname, effects in (("synergy_activation_ignite", ["ignite"]),
                                   ("synergy_activation_combined_ignite_critical", ["ignite", "critical"])):
                fr = []
                for i in range(ACTIVATE_FRAMES):
                    p = _render(activate_overlay(st, effects, i), f"{sp}/anim/{aname}_{i + 1:02d}.svg",
                                f"{sp}/anim/{aname}_frames/{aname}_{i + 1:02d}.png", 256,
                                seed=_seed(st.seed, f"{aname}{i}"), grain=st.grain * 0.7, lowfreq=st.lowfreq * 0.5, edge=st.edge)
                    fr.append(p); note(p)
                note(make_sheet(fr, ACTIVATE_FRAMES, EXP / f"{sp}/anim/{aname}_sheet.png"))
            # awakened flower states
            p = _render(flower_nature(st, accent=EFFECTS["ignite"]["base"], glow=1.0), f"{sp}/synergy/flower_nature_active_ignite.svg",
                        f"{sp}/synergy/flower_nature_active_ignite.png", 256, seed=_seed(st.seed, "flower_act"), grain=st.grain, lowfreq=st.lowfreq, edge=st.edge)
            note(p)
            p = _render(flower_nature(st, accent="#F9C868", glow=1.1), f"{sp}/synergy/flower_nature_combined_ignite_critical.svg",
                        f"{sp}/synergy/flower_nature_combined_ignite_critical.png", 256, seed=_seed(st.seed, "flower_comb"), grain=st.grain, lowfreq=st.lowfreq, edge=st.edge)
            note(p)

            # heart (for board preview and future heart_kingdom_idle)
            p = _render(heart_kingdom(st), f"{sp}/heart/heart_kingdom_idle.svg", f"{sp}/heart/heart_kingdom_idle.png", 256,
                        seed=_seed(st.seed, "heart"), grain=st.grain * 0.8, lowfreq=st.lowfreq * 0.5, edge=st.edge)
            note(p)

    # full board background for the 1280x720 preview (recommended variant B)
    from lkart.tiles import QUIET_PATH
    st = STYLES["B"]
    bgB = board_svg(st, QUIET_PATH, CELL_BOARD, seed=23, vignette=True)
    p = _render(bgB, "variant_B/terrain/board_quiet_path_B_bg.svg", "variant_B/terrain/board_quiet_path_B_bg.png",
                (int(8 * CELL_BOARD), int(4 * CELL_BOARD)), seed=_seed(st.seed, "boardB"), grain=st.grain * 0.5, lowfreq=st.lowfreq * 0.6, edge=0.0, hi=2)
    note(p)

    # dedupe manifest, stable order
    manifest["files"] = sorted(set(manifest["files"]))
    # prune stale files so src/ and export/ equal the manifest (retired LK-ART-01 socket/halo overlays are removed)
    keep = set(manifest["files"])                       # paths relative to art/LK-ART-01, e.g. export/variant_B/...
    removed = []
    for p in sorted(SRC.rglob("*.svg")):                # src is kept iff this build rendered it into the manifest
        rel = p.relative_to(SRC).as_posix()
        if rel not in SRC_MAP or "export/" + SRC_MAP[rel] not in keep:
            removed.append("src/" + rel); p.unlink()
    for p in sorted(EXP.rglob("*")):                    # export equals the manifest exactly
        if p.is_file():
            rel = p.relative_to(ART).as_posix()
            if rel not in keep:
                p.unlink(); removed.append(rel)
    for d in sorted([d for d in SRC.rglob("*") if d.is_dir()] + [d for d in EXP.rglob("*") if d.is_dir()], reverse=True):
        if not any(d.iterdir()):
            d.rmdir()
    (ART / "qa").mkdir(parents=True, exist_ok=True)
    (ART / "qa" / "build_manifest.json").write_text(json.dumps(manifest, ensure_ascii=False, indent=2), encoding="utf-8")
    for r in removed:
        print("PRUNED", r)
    print(f"BUILD OK: {len(manifest['files'])} files in export/")


if __name__ == "__main__":
    main()
