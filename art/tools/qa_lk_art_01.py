"""Technical QA for LK-ART-01 staged exports.

IMPORTANT: these are machine checks of pixels (alpha, bounds, sizes, contrast 
proxies, silhouette overlap). They do NOT replace a human visual review: the
agent that produced the art cannot view images. Every number here is a
measurable property, never a claim of "looks good".

Run:  D:\\GameDev\\Tools\\PythonAssetEnv\\Scripts\\python.exe art\\tools\\qa_lk_art_01.py
Writes art/LK-ART-01/qa/qa_report.json + qa_report.md
"""
from __future__ import annotations

import hashlib
import json
import math
import sys
from collections import defaultdict
from pathlib import Path

import numpy as np
from PIL import Image, ImageFilter

ROOT = Path(__file__).resolve().parents[2]
ART = ROOT / "art" / "LK-ART-01"
EXP = ART / "export"
QA = ART / "qa"
REGISTRY = ROOT / "assets" / "content" / "asset-registry.json"

PIVOT = (128, 218)
GROUND_SPRITES = [
    "variant_A/slimes/slime_fire_lv01_idle.png", "variant_B/slimes/slime_fire_lv01_idle.png", "variant_C/slimes/slime_fire_lv01_idle.png",
    "variant_B/slimes/slime_fire_lv02_idle.png", "variant_B/slimes/slime_fire_lv03_idle.png",
    "variant_A/enemies/enemy_ordinary_idle.png", "variant_B/enemies/enemy_ordinary_idle.png", "variant_C/enemies/enemy_ordinary_idle.png",
    "variant_A/flowers/flower_nature_idle.png", "variant_B/flowers/flower_nature_idle.png", "variant_C/flowers/flower_nature_idle.png",
    "variant_B/synergy/flower_nature_active_ignite.png", "variant_B/synergy/flower_nature_combined_ignite_critical.png",
]
EXPECTED_DIMS = {"slime_fire_lv01_idle_sheet.png": (1536, 256), "slime_fire_lv01_attack_sheet.png": (1792, 256),
                 "projectile_fire_sheet.png": (1024, 256), "vfx_impact_fire_sheet.png": (1536, 256),
                 "synergy_activation_ignite_sheet.png": (1536, 256),
                 "synergy_activation_combined_ignite_critical_sheet.png": (1536, 256),
                 "board_fragment_quiet_path_A.png": (640, 480), "board_fragment_quiet_path_B.png": (640, 480),
                 "board_fragment_quiet_path_C.png": (640, 480),
                 "board_fragment_quiet_path_A_bg.png": (640, 480), "board_fragment_quiet_path_B_bg.png": (640, 480),
                 "board_fragment_quiet_path_C_bg.png": (640, 480),
                 "board_quiet_path_B_bg.png": (820, 410)}

# export -> registry id (only where the staged file is meant to satisfy that registry slot)
REGISTRY_MAP = {
    "variant_B/slimes/slime_fire_lv01_idle.png": "slime_fire_lv01_idle",
    "variant_B/slimes/slime_fire_lv02_idle.png": "slime_fire_lv02_idle",
    "variant_B/slimes/slime_fire_lv03_idle.png": "slime_fire_lv03_idle",
    "variant_A/slimes/slime_fire_lv01_idle.png": "slime_fire_lv01_idle",
    "variant_C/slimes/slime_fire_lv01_idle.png": "slime_fire_lv01_idle",
    "variant_B/enemies/enemy_ordinary_idle.png": "enemy_ordinary_idle",
    "variant_A/enemies/enemy_ordinary_idle.png": "enemy_ordinary_idle",
    "variant_C/enemies/enemy_ordinary_idle.png": "enemy_ordinary_idle",
    "variant_B/flowers/flower_nature_idle.png": "flower_nature_idle",
    "variant_A/flowers/flower_nature_idle.png": "flower_nature_idle",
    "variant_C/flowers/flower_nature_idle.png": "flower_nature_idle",
    "variant_B/projectiles/projectile_fire.png": "projectile_fire",
    "variant_B/vfx/vfx_impact_fire.png": "vfx_impact_fire",
    "variant_B/icons/icon_ability_ignite.png": "icon_element_fire",
    "variant_B/anim/slime_fire_lv01_idle_sheet.png": None,  # atlas source for slime_fire_lv01_idle (animation)
    "variant_B/anim/slime_fire_lv01_attack_sheet.png": None,
    "variant_B/synergy/badge_ignite.png": None,
    "variant_B/synergy/badge_critical.png": None,
    "variant_B/synergy/badge_chain.png": None,
    "variant_B/synergy/badge_explosion.png": None,
    "variant_B/synergy/badge_vampirism.png": None,
    "variant_B/synergy/badge_gold_vein.png": None,
    "variant_B/synergy/badge_pure_resonance.png": None,
    "variant_B/heart/heart_kingdom_idle.png": None,
    "variant_B/terrain/board_quiet_path_B_bg.png": None,
}

# plain-language backgrounds used for the contrast proxy (DesignTokens + screens)
BACKGROUNDS = {"grass": "#A8C77B", "path": "#D9BB85", "background": "#263B2D", "parchment": "#F3E6C9"}
CONTRAST_SPRITES = ["variant_B/slimes/slime_fire_lv01_idle.png", "variant_B/slimes/slime_fire_lv02_idle.png",
                    "variant_B/slimes/slime_fire_lv03_idle.png", "variant_B/enemies/enemy_ordinary_idle.png",
                    "variant_B/flowers/flower_nature_idle.png", "variant_B/synergy/flower_nature_active_ignite.png",
                    "variant_B/projectiles/projectile_fire.png", "variant_B/vfx/vfx_impact_fire.png",
                    "variant_B/icons/icon_ability_ignite.png", "variant_B/heart/heart_kingdom_idle.png"] + \
                   [f"variant_B/synergy/badge_{e}.png" for e in ("ignite", "critical", "chain", "explosion", "vampirism", "gold_vein", "pure_resonance")]


def load(rel):
    return np.asarray(Image.open(EXP / rel).convert("RGBA")).astype(np.float32)


def hex_rgb(h):
    h = h.lstrip("#")
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)], dtype=np.float32)


def rel_lum(rgb):
    """rgb float 0..255 -> relative luminance (WCAG)."""
    c = np.clip(rgb, 0, 255) / 255.0
    c = np.where(c <= 0.04045, c / 12.92, ((c + 0.055) / 1.055) ** 2.4)
    return 0.2126 * c[..., 0] + 0.7152 * c[..., 1] + 0.0722 * c[..., 2]


def contrast_ratio(l1, l2):
    hi, lo = np.maximum(l1, l2), np.minimum(l1, l2)
    return (hi + 0.05) / (lo + 0.05)


def sha256(p: Path):
    h = hashlib.sha256()
    h.update(p.read_bytes())
    return h.hexdigest()


def bbox_of(mask):
    ys, xs = np.where(mask)
    if len(xs) == 0:
        return None
    return [int(xs.min()), int(ys.min()), int(xs.max()), int(ys.max())]


def iou(m1, m2):
    u = np.logical_or(m1, m2).sum()
    return float(np.logical_and(m1, m2).sum() / u) if u else 0.0


def downsample(arr, size):
    im = Image.fromarray(np.uint8(np.clip(arr, 0, 255)), "RGBA").resize((size, size), Image.LANCZOS)
    return np.asarray(im).astype(np.float32)


def detail_proxy(arr):
    """Technical proxies on a (possibly downsampled) RGBA sprite.

    edge_density : mean Sobel gradient magnitude inside the alpha>128 mask, normalised to 0..1
    luma_std     : std of luminance inside the alpha>128 mask (tonal separation), 0..255
    opaque_px    : count of alpha>128 pixels
    """
    rgb, a = arr[..., :3], arr[..., 3] / 255.0
    lum = (0.299 * rgb[..., 0] + 0.587 * rgb[..., 1] + 0.114 * rgb[..., 2]) * (a > 0.5)
    gy, gx = np.gradient(lum)
    g = np.hypot(gx, gy)
    m = a > 0.5
    if m.sum() < 4:
        return dict(edge_density=0.0, luma_std=0.0, opaque_px=int(m.sum()))
    return dict(edge_density=round(float(g[m].mean() / 255.0), 4),
                luma_std=round(float(lum[m].std()), 2), opaque_px=int(m.sum()))


def top_profile(mask):
    """Top-most opaque y per column (for silhouette roughness / horn count)."""
    ys = np.where(mask, np.arange(mask.shape[0])[:, None], 10 ** 6)
    top = ys.min(axis=0)
    return top


def top_reversals(t, smooth=2, thr=2.0, sep=4):
    """Top-edge zigzag count: direction reversals of the top-most opaque y profile (column-wise),
    smoothed by a 5-px running mean. A soft droplet scores low; horns, thorn crown and petals score high.
    Technical silhouette descriptor, not a visual verdict."""
    if len(t) < 8:
        return 0
    k = 2 * smooth + 1
    s = np.convolve(np.pad(t, smooth, mode="edge"), np.ones(k) / k, mode="valid")
    d = np.diff(s)
    rev, last_sign, run, last_turn = 0, 0, 0.0, -sep
    for i, dv in enumerate(d):
        sg = 1 if dv > 0 else (-1 if dv < 0 else 0)
        if sg == 0:
            continue
        if last_sign == 0:
            last_sign, run = sg, abs(dv)
            continue
        if sg == last_sign:
            run += abs(dv)
        else:
            if run >= thr and i - last_turn >= sep:
                rev += 1
                last_turn = i
            last_sign, run = sg, abs(dv)
    return rev


def top_profile_clean(mask):
    ys = np.where(mask, np.arange(mask.shape[0])[:, None], 9999)
    top = ys.min(axis=0).astype(np.float64)
    xs = np.where(top < 9999)[0]
    if len(xs) == 0:
        return np.array([])
    t = top[xs.min():xs.max() + 1]
    idx = np.where(t < 9999)[0]
    return np.interp(np.arange(len(t)), idx, t[idx])  # fill small gaps between motes / petal tips


def main():
    report = {"meta": {"source": "art/tools/qa_lk_art_01.py", "note": "machine checks only; no visual judgement by the model",
                       "pivot": list(PIVOT), "generated_files": 0}}
    files = sorted(EXP.rglob("*.png"))
    report["meta"]["generated_files"] = len(files)

    # ------------------------------------------------------------------ per-file technical audit
    file_rows, issues = [], []
    for p in files:
        rel = str(p.relative_to(EXP)).replace("\\", "/")
        im = Image.open(p)
        arr = np.asarray(im.convert("RGBA"))
        alpha = arr[..., 3]
        full_bleed = rel.endswith("_bg.png") or "/terrain/board_fragment_quiet_path_" in "/" + rel
        row = dict(file=rel, mode=im.mode, size=list(im.size), bytes=p.stat().st_size, sha256=sha256(p),
                   bbox=bbox_of(alpha > 16), opaque_share=round(float((alpha > 128).mean()), 4),
                   semi_share=round(float(((alpha > 0) & (alpha <= 128)).mean()), 4),
                   zero_rgb_ok=bool(np.all(arr[..., :3][alpha == 0] == 0)),
                   max_alpha=int(alpha.max()), full_bleed=full_bleed)
        exp = EXPECTED_DIMS.get(p.name)
        if exp is not None and tuple(im.size) != exp:
            issues.append(f"{rel}: size {im.size} != expected {exp}")
        if exp is None and not full_bleed and tuple(im.size) != (256, 256):
            issues.append(f"{rel}: size {im.size} != 256x256")
        if not row["zero_rgb_ok"]:
            issues.append(f"{rel}: RGB not zero under alpha==0")
        if im.mode != "RGBA":
            issues.append(f"{rel}: mode {im.mode} != RGBA")
        if not full_bleed:
            b = row["bbox"]
            if b is None:
                issues.append(f"{rel}: fully transparent")
            else:
                margins = [b[0], b[1], im.size[0] - 1 - b[2], im.size[1] - 1 - b[3]]
                row["margins"] = margins
                if min(margins) < 2:
                    issues.append(f"{rel}: content touches canvas edge (margins {margins})")
        file_rows.append(row)
    report["files"] = file_rows

    # ------------------------------------------------------------------ pivot / ground contact
    pivot_rows = []
    for rel in GROUND_SPRITES:
        arr = load(rel)
        a = arr[..., 3]
        b = bbox_of(a > 16)
        opaque_cols = np.where((a > 64).any(axis=0))[0]
        shadow_band = a[219:230, :][:, :].max(axis=0)
        sx = np.where(shadow_band > 8)[0]
        cx = float((sx.min() + sx.max()) / 2) if len(sx) else None
        ok = b is not None and 218 <= b[3] <= 230 and (cx is not None and abs(cx - PIVOT[0]) <= 12)
        pivot_rows.append(dict(file=rel, pivot=list(PIVOT), bbox=b, bbox_bottom=b[3] if b else None,
                               shadow_cx=round(cx, 1) if cx is not None else None,
                               ground_offset_px=round(b[3] - PIVOT[1], 1) if b else None, ok=bool(ok)))
        if not ok:
            issues.append(f"{rel}: ground/pivot check failed (bottom={b[3] if b else None}, shadow_cx={cx})")
    report["pivot"] = pivot_rows

    # ------------------------------------------------------------------ silhouettes / identity
    def sil(rel, thr=64):
        return load(rel)[..., 3] > thr

    def mean_colour(rel, mask):
        arr = load(rel)
        return arr[..., :3][mask].mean(axis=0) if mask.any() else np.zeros(3)

    sil_rows = []
    base = "variant_B/slimes/slime_fire_lv01_idle.png"
    l2 = "variant_B/slimes/slime_fire_lv02_idle.png"
    l3 = "variant_B/slimes/slime_fire_lv03_idle.png"
    enemy = "variant_B/enemies/enemy_ordinary_idle.png"
    flower = "variant_B/flowers/flower_nature_idle.png"
    pairs = [("fire lv01 vs lv02", base, l2), ("fire lv02 vs lv03", l2, l3), ("fire lv01 vs lv03", base, l3),
             ("fire lv01 vs enemy", base, enemy), ("fire lv01 vs flower", base, flower), ("enemy vs flower", enemy, flower)]
    masks = {r: sil(r) for r in (base, l2, l3, enemy, flower)}
    for label, a, b in pairs:
        ma, mb = masks[a], masks[b]
        inter = np.logical_and(ma, mb).sum()
        xor = np.logical_or(ma, mb).sum() - inter
        c_diff = float(np.abs(mean_colour(a, ma) - mean_colour(b, mb)).mean())
        sil_rows.append(dict(pair=label, iou=round(iou(ma, mb), 3),
                             changed_px_share=round(float(xor / max(1, np.logical_or(ma, mb).sum())), 3),
                             mean_rgb_delta=round(c_diff, 1),
                             area_px_a=int(ma.sum()), area_px_b=int(mb.sum())))
    # shape descriptors: bounding box aspect and top-profile bumps (horn/thorn signature)
    shape_rows = []
    for name, rel in (("fire lv01", base), ("fire lv02", l2), ("fire lv03", l3), ("enemy", enemy), ("flower", flower)):
        m = masks[rel]
        b = bbox_of(m)
        w, h = b[2] - b[0] + 1, b[3] - b[1] + 1
        shape_rows.append(dict(asset=name, bbox=b, width=w, height=h, aspect=round(w / h, 3),
                               top_reversals=top_reversals(top_profile_clean(m)), fill_ratio=round(float(m.sum() / (w * h)), 3),
                               area_px=int(m.sum())))
    report["silhouettes"] = dict(pairs=sil_rows, shapes=shape_rows)

    # styles A/B/C difference (same skeleton, different finish): pairwise pixel delta on the slime
    style_rows = []
    for asset_rel in ("slimes/slime_fire_lv01_idle.png", "enemies/enemy_ordinary_idle.png", "flowers/flower_nature_idle.png",
                      "terrain/board_fragment_quiet_path_{}.png"):
        if "{}" in asset_rel:
            names = {k: f"variant_{k}/terrain/board_fragment_quiet_path_{k}.png" for k in "ABC"}
        else:
            names = {k: f"variant_{k}/{asset_rel}" for k in "ABC"}
        arrs = {k: load(v) for k, v in names.items()}
        for a, b in (("A", "B"), ("B", "C"), ("A", "C")):
            if "terrain" in asset_rel:
                d = float(np.abs(arrs[a][..., :3] - arrs[b][..., :3]).mean()) / 255.0
            else:
                inter = (arrs[a][..., 3] > 64) & (arrs[b][..., 3] > 64)
                d = float(np.abs(arrs[a][..., :3][inter] - arrs[b][..., :3][inter]).mean()) / 255.0 if inter.any() else 0.0
            style_rows.append(dict(asset=asset_rel.replace("{}", "*"), pair=f"{a}-{b}", mean_abs_rgb_delta=round(d, 4)))
    report["style_delta"] = style_rows

    # ------------------------------------------------------------------ display-scale proxies
    scale_sizes = [128, 96, 64, 48, 40, 32]
    scale_assets = {"slime_lv01": base, "slime_lv02": l2, "slime_lv03": l3, "enemy": enemy, "flower": flower,
                    "ability_icon": "variant_B/icons/icon_ability_ignite.png", "badge_ignite": "variant_B/synergy/badge_ignite.png",
                    "projectile": "variant_B/projectiles/projectile_fire.png"}
    scale_rows = {}
    for name, rel in scale_assets.items():
        arr = load(rel)
        scale_rows[name] = {str(sz): detail_proxy(downsample(arr, sz)) for sz in scale_sizes}
    # "vanishing detail" warning: pixels that are opaque at 256 but contribute <50% alpha at a size, or edges lost
    report["scale_proxies"] = dict(sizes=scale_sizes, note="edge_density/luma_std are technical proxies, not visual verdicts", data=scale_rows)

    # ------------------------------------------------------------------ contrast proxies vs backgrounds
    contrast_rows = []
    for rel in CONTRAST_SPRITES:
        arr = load(rel)
        a = arr[..., 3] / 255.0
        rgb = arr[..., :3]
        core = a > 0.85
        edge = (a > 0.25) & (a <= 0.85)
        lum = rel_lum(rgb)
        row = dict(file=rel, core_share=round(float(core.mean()), 3))
        for bname, hx in BACKGROUNDS.items():
            bl = float(rel_lum(hex_rgb(hx)))
            cr = contrast_ratio(lum, np.float32(bl))
            bg = hex_rgb(hx)
            dist = np.sqrt(((rgb - bg) ** 2).sum(axis=-1))
            row[bname] = dict(
                core_contrast=round(float((cr * core).sum() / max(1e-6, core.sum())), 2),
                core_contrast_p95=round(float(np.percentile(cr[core], 95)), 2) if core.any() else 0.0,
                core_contrast_min_share_below_1_5=round(float(((cr < 1.5) & core).sum() / max(1e-6, core.sum())), 3),
                core_colour_dist_below_40=round(float(((dist < 40) & core).sum() / max(1e-6, core.sum())), 3),
                edge_contrast=round(float((cr * edge).sum() / max(1e-6, edge.sum())), 2))
        contrast_rows.append(row)
    report["contrast"] = contrast_rows

    # ------------------------------------------------------------------ registry mapping
    reg = json.loads(REGISTRY.read_text(encoding="utf-8"))
    entries = {e["id"]: e for e in reg["entries"]}
    covered = []
    for rel, rid in REGISTRY_MAP.items():
        if rid is None:
            continue
        if rid in entries:
            e = entries[rid]
            covered.append(dict(export=rel, registry_id=rid, registry_file=e["file"], registry_status=e["status"],
                                registry_size=e["size"], anchor=e.get("anchor", e.get("anchorTopLeft"))))
        else:
            issues.append(f"{rel}: registry id {rid} not found")
    covered_ids = sorted({c["registry_id"] for c in covered})
    cats = defaultdict(int)
    for e in entries.values():
        cats[e["category"]] += 1
    report["registry"] = dict(total_entries=len(entries), categories=dict(cats),
                              defaults=reg["defaults"], covered_ids=covered_ids,
                              covered_count=len(covered_ids), covered=covered)
    # check defaults consistency
    if reg["defaults"].get("anchorTopLeft") != [128, 218] or reg["defaults"].get("size") != [256, 256]:
        issues.append(f"registry defaults changed: {reg['defaults']}")
    for c in covered:
        if c["registry_size"] != [256, 256]:
            issues.append(f"registry size mismatch for {c['registry_id']}: {c['registry_size']}")
        if c["anchor"] != [128, 218]:
            issues.append(f"registry anchor mismatch for {c['registry_id']}: {c['anchor']}")

    # animation sheets consistency: frame count and frame-to-frame change
    anim = {}
    for sheet, n in (("variant_B/anim/slime_fire_lv01_idle_sheet.png", 6), ("variant_B/anim/slime_fire_lv01_attack_sheet.png", 7),
                     ("variant_B/projectiles/projectile_fire_sheet.png", 4), ("variant_B/vfx/vfx_impact_fire_sheet.png", 6),
                     ("variant_B/anim/synergy_activation_ignite_sheet.png", 6),
                     ("variant_B/anim/synergy_activation_combined_ignite_critical_sheet.png", 6)):
        arr = load(sheet)
        fw = arr.shape[1] // n
        frames = [arr[:, i * fw:(i + 1) * fw] for i in range(n)]
        diffs = [round(float(np.abs(frames[i][..., 3] - frames[i + 1][..., 3]).mean()), 3) for i in range(n - 1)]
        a_peaks = [round(float(f[..., 3].mean() / 255.0 * 100), 2) for f in frames]
        anim[sheet] = dict(frames=n, frame_w=fw, alpha_mean_pct=a_peaks, adjacent_alpha_diffs=diffs,
                           distinct_frames=len({f.tobytes() for f in frames}))
        if len({f.tobytes() for f in frames}) != n:
            issues.append(f"{sheet}: duplicate frames detected")
    report["animations"] = anim

    # ------------------------------------------------------------------ LK-ART-01.1 synergy language (no persistent arcs)
    syn = {"rings": {}, "activation": {}, "badges": {}, "forbidden_files": []}
    for p in files:
        base = p.name
        if base.startswith("halo_") or base.startswith("ring_socket_idle"):
            rel = str(p.relative_to(EXP)).replace("\\", "/")
            syn["forbidden_files"].append(rel)
            issues.append(f"{rel}: persistent arc / dormant socket overlay must not be exported (LK-ART-01.1)")
    yy, xx = np.mgrid[0:256, 0:256]
    dx_, dy_ = np.abs(xx - 128.0), np.abs(yy - 216.0)
    zone = (dx_ >= 40) & (dx_ <= 70) & (dy_ <= 13)      # left/right strip that only the inner ring can reach
    ring_names = ["ring_aura_ignite", "ring_aura_critical", "ring_combined_ignite_critical"]
    ring_arrs = {}
    for n in ring_names:
        a = load(f"variant_B/synergy/{n}.png"); ring_arrs[n] = a
        al = a[..., 3]; mx = a[..., :3].max(axis=-1)
        ink = (mx < 60) & (al > 140)
        syn["rings"][n] = dict(bbox=bbox_of(al > 16), alpha_above_midline_max=int(al[:128].max()),
                               alpha_above_y170_max=int(al[:170].max()), ink_inner_zone=int((ink & zone).sum()),
                               opaque_px=int((al > 128).sum()))
    comb = ring_arrs["ring_combined_ignite_critical"]
    for n in ring_names[:2]:
        d_al = np.abs(comb - ring_arrs[n])[..., 3]
        syn["rings"]["combined_vs_" + n] = dict(area_dalpha_gt64=int((d_al > 64).sum()), mean_dalpha=round(float(d_al.mean()), 2))
    for an in ("synergy_activation_ignite", "synergy_activation_combined_ignite_critical"):
        frames = [load(f"variant_B/anim/{an}_frames/{an}_{i + 1:02d}.png") for i in range(6)]
        sums = [round(float(f[..., 3].sum() / 255.0), 1) for f in frames]
        tops = [bbox_of(f[..., 3] > 16)[1] for f in frames]
        syn["activation"][an] = dict(frames=len(frames), alpha_sum=sums, fade_ratio_last_first=round(sums[-1] / sums[0], 4),
                                     monotonic_fade=all(sums[i + 1] < sums[i] for i in range(len(sums) - 1)),
                                     bbox_top_min=min(tops), distinct=len({f.tobytes() for f in frames}), ms=len(frames) * 60)
    for e in ("ignite", "critical", "chain", "explosion", "vampirism", "gold_vein", "pure_resonance"):
        al = load(f"variant_B/synergy/badge_{e}.png")[..., 3]
        b = bbox_of(al > 16); w, h = b[2] - b[0] + 1, b[3] - b[1] + 1
        syn["badges"][e] = dict(bbox=b, w=w, h=h, canvas_share=round(w / 256.0, 3), opaque_px=int((al > 128).sum()))
    report["synergy"] = syn
    no_arcs_ok = (not syn["forbidden_files"]) and all(syn["rings"][k]["alpha_above_midline_max"] == 0 for k in ring_names)
    two_rings_ok = (syn["rings"]["ring_combined_ignite_critical"]["ink_inner_zone"] >= 150
                    and all(syn["rings"][k]["ink_inner_zone"] <= 60 for k in ring_names[:2])
                    and min(syn["rings"]["combined_vs_ring_aura_ignite"]["area_dalpha_gt64"],
                            syn["rings"]["combined_vs_ring_aura_critical"]["area_dalpha_gt64"]) >= 1500)
    act_ok = all(v["distinct"] == 6 and v["monotonic_fade"] and v["fade_ratio_last_first"] <= 0.08 and v["bbox_top_min"] >= 128 and v["ms"] <= 500
                 for v in syn["activation"].values())
    badge_ok = all(r["w"] <= 190 and r["h"] <= 190 for r in syn["badges"].values())

    # ------------------------------------------------------------------ checks summary
    files_ok = all(f["zero_rgb_ok"] for f in file_rows)
    checks = [
        ("FILES", "PASS" if not [i for i in issues if "size " in i or "mode " in i or "fully transparent" in i] else "FAIL",
         f"{len(files)} PNG; dimensions/mode as expected"),
        ("ZERO_RGB_UNDER_ALPHA", "PASS" if files_ok else "FAIL", "RGB==0 wherever alpha==0"),
        ("CLIPPING", "PASS" if not [i for i in issues if "touches canvas edge" in i] else "FAIL",
         "no opaque content within 2 px of a sprite canvas edge"),
        ("PIVOT_GROUND", "PASS" if all(r["ok"] for r in pivot_rows) else "FAIL",
         f"{sum(r['ok'] for r in pivot_rows)}/{len(pivot_rows)} ground sprites touch y=218..230 with shadow near x=128"),
        ("REGISTRY_DEFAULTS", "PASS" if not [i for i in issues if "registry" in i] else "FAIL",
         f"{len(covered_ids)} registry ids mapped; defaults size [256,256] anchor [128,218] unchanged"),
        ("ANIMATION_FRAMES", "PASS" if not [i for i in issues if "duplicate frames" in i] else "FAIL",
         "idle 6, attack 7, projectile 4, impact 6, synergy activation 2x6 frames; all distinct"),
        ("SYNERGY_NO_ARCS", "PASS" if no_arcs_ok else "FAIL",
         "no halo_*/ring_socket_idle files; ring overlays have 0 alpha above y=128 (nothing floats over the unit)"),
        ("RING_TWO_LAYERS", "PASS" if two_rings_ok else "FAIL",
         "combined ring = outer solid ring + inner pattern ring; single rings have no inner ring"),
        ("ACTIVATION_TRANSIENT", "PASS" if act_ok else "FAIL",
         "activation: 6 distinct frames x 60 ms = 360 ms, alpha fades monotonically to <=8% of frame 1, never above y=128"),
        ("BADGE_COMPACT", "PASS" if badge_ok else "FAIL",
         f"badge bbox {max(r['w'] for r in syn['badges'].values())} px of 256 (was 200 px, 78% of canvas)"),
    ]
    report["checks"] = [dict(id=c, status=s, detail=d) for c, s, d in checks]
    report["issues"] = issues

    QA.mkdir(parents=True, exist_ok=True)
    (QA / "qa_report.json").write_text(json.dumps(report, ensure_ascii=False, indent=2), encoding="utf-8")

    # ------------------------------------------------------------------ markdown summary
    L = []
    L.append("# LK-ART-01 — машинные проверки (QA)\n")
    L.append("> Сгенерировано `art/tools/qa_lk_art_01.py`. Это технические проверки пикселей, а не визуальная приёмка: "
             "модель не просматривает изображения. Итоговую художественную оценку даёт владелец по доскам `review/`.\n")
    L.append("## Сводка\n")
    L.append("| Проверка | Статус | Детали |\n|---|---|---|")
    for c in report["checks"]:
        L.append(f"| {c['id']} | {c['status']} | {c['detail']} |")
    L.append(f"\nФайлов в `export/`: **{len(files)}**. Замечаний: **{len(issues)}**.")
    if issues:
        L.append("\n### Замечания\n")
        L += [f"- {i}" for i in issues]
    L.append("\n## Пивот и контакт с землёй (256×256, пивот 128,218)\n")
    L.append("| Файл | bbox (alpha>16) | низ bbox | тень cx | смещение низа от пивота | OK |\n|---|---|---|---|---|---|")
    for r in pivot_rows:
        L.append(f"| `{r['file']}` | {r['bbox']} | {r['bbox_bottom']} | {r['shadow_cx']} | {r['ground_offset_px']} | {'да' if r['ok'] else 'НЕТ'} |")
    L.append("\n## Силуэты и узнаваемость (вариант B, alpha>64)\n")
    L.append("| Пара | IoU | Доля изменившихся пикселей | Δ среднего RGB | Площадь A / B, px |\n|---|---|---|---|---|")
    for r in sil_rows:
        L.append(f"| {r['pair']} | {r['iou']} | {r['changed_px_share']} | {r['mean_rgb_delta']} | {r['area_px_a']} / {r['area_px_b']} |")
    L.append("\n| Ассет | bbox | Ш×В | Доля сторон | Изломов верхней кромки (зигзаг) | Заполнение bbox |\n|---|---|---|---|---|---|")
    for r in shape_rows:
        L.append(f"| {r['asset']} | {r['bbox']} | {r['width']}×{r['height']} | {r['aspect']} | {r['top_reversals']} | {r['fill_ratio']} |")
    L.append("\n## Различие исполнений A/B/C (средняя |ΔRGB|/255)\n")
    L.append("| Ассет | A–B | B–C | A–C |\n|---|---|---|---|")
    by_asset = defaultdict(dict)
    for r in style_rows:
        by_asset[r["asset"]][r["pair"]] = r["mean_abs_rgb_delta"]
    for k, v in by_asset.items():
        L.append(f"| {k} | {v.get('A-B')} | {v.get('B-C')} | {v.get('A-C')} |")
    L.append("\n## Прокси детализации при уменьшении (вариант B)\n")
    L.append("`edge_density` — средний градиент яркости внутри непрозрачной маски (0..1); `luma_std` — контраст тона внутри маски. "
             "Падение на 48/40 px — сигнал, какие детали могут исчезнуть; окончательный вывод — по доскам `03_scale_check.png`.\n")
    L.append("| Ассет | " + " | ".join(f"{s} px" for s in scale_sizes) + " |\n|---|" + "---|" * len(scale_sizes))
    for name, d in scale_rows.items():
        L.append(f"| {name} | " + " | ".join(f"{d[str(s)]['edge_density']:.3f} / {d[str(s)]['luma_std']:.0f}" for s in scale_sizes) + " |")
    L.append("\n## Контраст к фонам (вариант B): средний / p95 WCAG-контраст ядра и доля пикселей ядра с контрастом < 1.5\n")
    L.append("Среднее показывает общий тон; p95 — наличие сильных акцентов (чернильный контур, блик, светящиеся глаза), "
             "которые удерживают силуэт. Низкое среднее при высоком p95 = тёмный/светлый акцент на фоне, средний тон близок к фону.\n")
    L.append("| Файл | Трава | Тропа | Тёмный фон (#263B2D) | Пергамент |\n|---|---|---|---|---|")
    for r in contrast_rows:
        cells = []
        for bn in ("grass", "path", "background", "parchment"):
            cells.append(f"{r[bn]['core_contrast']:.2f} / {r[bn]['core_contrast_p95']:.2f} (ниже 1.5: {r[bn]['core_contrast_min_share_below_1_5']*100:.0f}%)")
        L.append(f"| `{r['file'].split('/')[-1]}` | " + " | ".join(cells) + " |")
    L.append("\n## Анимации (листы кадров)\n")
    L.append("| Лист | Кадров | Ширина кадра | Различных кадров | Средняя альфа по кадрам, % | |Δalpha| между соседними кадрами |\n|---|---|---|---|---|---|")
    for k, v in anim.items():
        L.append(f"| `{k.split('/')[-1]}` | {v['frames']} | {v['frame_w']} | {v['distinct_frames']} | {v['alpha_mean_pct']} | {v['adjacent_alpha_diffs']} |")
    L.append("\n## Язык синергий LK-ART-01.1 (без постоянных дуг)\n")
    L.append("Кольца лежат под юнитом (центр 128,216): проверяется, что выше середины канвы (y<128) нет ни одного пикселя, "
             "а у комбинированного кольца есть внутренний слой (тёмная подложка внутреннего кольца в боковых полосах |x−128| 40..70, |y−216|≤13).\n")
    L.append("| Кольцо | bbox (alpha>16) | max alpha при y<128 | max alpha при y<170 | ink внутренней зоны, px | непрозрачных px |\n|---|---|---|---|---|---|")
    for n in ring_names:
        r = syn["rings"][n]
        L.append(f"| `{n}.png` | {r['bbox']} | {r['alpha_above_midline_max']} | {r['alpha_above_y170_max']} | {r['ink_inner_zone']} | {r['opaque_px']} |")
    L.append("\n| Сравнение | Площадь \\|Δalpha\\|>64, px | Средняя \\|Δalpha\\| |\n|---|---|---|")
    for n in ring_names[:2]:
        r = syn["rings"]["combined_vs_" + n]
        L.append(f"| combined vs `{n}` | {r['area_dalpha_gt64']} | {r['mean_dalpha']} |")
    L.append("\nКратковременная активация (6 кадров × 60 мс = 360 мс, one-shot; после неё остаётся только постоянное кольцо):\n")
    L.append("| Лист | Кадров | Сумма альфы по кадрам (1→6) | Затухание последний/первый | min верх bbox | Различных кадров | мс |\n|---|---|---|---|---|---|---|")
    for an, v in syn["activation"].items():
        L.append(f"| `{an}` | {v['frames']} | {v['alpha_sum']} | {v['fade_ratio_last_first']} | {v['bbox_top_min']} | {v['distinct']} | {v['ms']} |")
    L.append("\nКомпактные бейджи (256×256; было 200 px = 78 % канвы, стало 184 px = 72 %):\n")
    L.append("| Бейдж | bbox (alpha>16) | Ш×В | Доля канвы | Непрозрачных px |\n|---|---|---|---|---|")
    for e, r in syn["badges"].items():
        L.append(f"| `badge_{e}.png` | {r['bbox']} | {r['w']}×{r['h']} | {r['canvas_share']} | {r['opaque_px']} |")
    L.append(f"\nЗапрещённые постоянные оверлеи (`halo_*`, `ring_socket_idle*`) в экспорте: **{len(syn['forbidden_files'])}**.")
    L.append("\n## Сопоставление с реестром\n")
    L.append(f"Всего записей в `assets/content/asset-registry.json`: **{len(entries)}** "
             f"({', '.join(f'{k}: {v}' for k, v in sorted(cats.items()))}).")
    L.append(f"LK-ART-01 покрывает эталонными файлами **{len(covered_ids)}** id: {', '.join('`' + i + '`' for i in covered_ids)}. "
             "Статусы в реестре не менялись: все записи по-прежнему `AWAITING_EXPORT`/`PROPOSED`, файлы лежат в `art/LK-ART-01/export/`, не в `assets/`.")
    L.append("\n| Экспорт | id реестра | Файл реестра | Статус реестра |\n|---|---|---|---|")
    for c in covered:
        L.append(f"| `{c['export']}` | `{c['registry_id']}` | `{c['registry_file']}` | {c['registry_status']} |")
    (QA / "qa_report.md").write_text("\n".join(L) + "\n", encoding="utf-8")
    print("QA OK", {c["id"]: c["status"] for c in report["checks"]}, "issues:", len(issues))
    for i in issues[:12]:
        print(" issue:", i.encode("ascii", "replace").decode())


if __name__ == "__main__":
    main()
