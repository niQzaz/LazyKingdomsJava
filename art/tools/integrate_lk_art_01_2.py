"""LK-ART-01.2 — copy the owner-approved manner-B PNGs into assets/art and upsert registry rows.

Idempotent: running it again rewrites the same files and the same registry entries. Approved
registry rows are set to INTEGRATED (never ACCEPTED: the owner's manual check is still pending).
Run with the asset-pipeline Python:
    D:\\GameDev\\Tools\\PythonAssetEnv\\Scripts\\python.exe art/tools/integrate_lk_art_01_2.py
"""
from __future__ import annotations

import json
import shutil
import sys
from pathlib import Path

sys.stdout.reconfigure(encoding="utf-8")
ROOT = Path(__file__).resolve().parents[2]
EXPORT = ROOT / "art" / "LK-ART-01" / "export" / "variant_B"
ASSETS = ROOT / "assets"
REGISTRY = ASSETS / "content" / "asset-registry.json"
NOTE = (
    "LK-ART-01.2 asset registry (schemaVersion 1). The 57 LK-ART-01 / LK-ART-01.1 manner-B PNGs "
    "listed as INTEGRATED exist under assets/art and are loaded by the game (BoardArt/MenuStyle); "
    "they are not ACCEPTED until the owner's manual check of the build. All other entries are "
    "still AWAITING_EXPORT/PROPOSED with no file on disk and always resolve to the procedural "
    "fallback. Import guide: docs/ASSET-PIPELINE.md; full table: docs/ASSET-REGISTRY.md."
)

ANCHOR_GROUND = [128, 218]   # sprites standing on the cell ground (pivot 128,218)
ANCHOR_CENTER = [128, 128]   # centered effects (projectile, impact, badge)
SIZE256 = [256, 256]


def frame_rows(prefix, count, *, category, state, animation, folder, anchor, fallback, region,
               purpose, what):
    rows = []
    for n in range(1, count + 1):
        name = f"{prefix}_{n:02d}"
        rows.append({
            "id": name, "category": category, "kind": "animation_frame",
            "purpose": f"{purpose}: кадр {n} из {count} ({what})", "format": "PNG RGBA",
            "file": f"art/anim/{folder}/{prefix}_{n:02d}.png", "status": "INTEGRATED",
            "state": state, "size": list(SIZE256), "anchor": list(anchor), "scale": 1,
            "region": region, "animation": animation, "fallback": fallback,
            "futureUse": "LK-ART-01.2: загружается BoardArt по полю animation; отсутствие любого кадра — откат на одиночный спрайт/процедуру",
        })
    return rows


NEW_ROWS = [
    *frame_rows("slime_fire_lv01_idle", 6, category="slimes", state="idle", animation="idle_loop6",
                folder="idle_frames", anchor=ANCHOR_GROUND, fallback="procedural:slime:fire:lv01",
                region="slime_fire_lv01_idle",
                purpose="Огненный слайм ур. I: idle-анимация (цикл 6 кадров, 0.13 с/кадр)", what="цикл"),
    *frame_rows("slime_fire_lv01_attack", 7, category="slimes", state="attack", animation="attack_once7",
                folder="attack_frames", anchor=ANCHOR_GROUND, fallback="procedural:slime:fire:lv01",
                region="slime_fire_lv01_attack",
                purpose="Огненный слайм ур. I: one-shot анимация атаки (7 кадров, 0.07 с/кадр)", what="one-shot по выстрелу"),
    *frame_rows("projectile_fire", 4, category="projectiles", state="projectile", animation="projectile_loop4",
                folder="projectile_frames", anchor=ANCHOR_CENTER, fallback="procedural:projectile:fire",
                region="projectile_fire",
                purpose="Огненный снаряд: анимация полёта (цикл 4 кадра, по 2 тика симуляции)", what="цикл"),
    *frame_rows("vfx_impact_fire", 6, category="vfx", state="impact", animation="impact_once6",
                folder="impact_frames", anchor=ANCHOR_CENTER, fallback="procedural:vfx:impact-fire",
                region="vfx_impact_fire",
                purpose="Вспышка попадания Огня: one-shot 6 кадров (2 тика симуляции на кадр, 0.4 с)", what="one-shot по событию Hit/Pulse"),
    *frame_rows("synergy_activation_ignite", 6, category="vfx", state="activation", animation="activation_ignite_once6",
                folder="synergy_activation_ignite_frames", anchor=ANCHOR_GROUND, fallback="procedural:none:activation",
                region="synergy_activation_ignite",
                purpose="Активация одиночной связи «Поджог»: one-shot вспышка 6 кадров × 60 мс = 360 мс", what="one-shot 360 мс"),
    *frame_rows("synergy_activation_combined_ignite_critical", 6, category="vfx", state="activation",
                animation="activation_combined_once6",
                folder="synergy_activation_combined_ignite_critical_frames", anchor=ANCHOR_GROUND,
                fallback="procedural:none:activation", region="synergy_activation_combined_ignite_critical",
                purpose="Активация комбинированной пары «Поджог + Критический удар»: one-shot вспышка 6 кадров × 60 мс = 360 мс",
                what="one-shot 360 мс"),
]

SYNERGY_SPRITES = [
    ("ring_aura_ignite", "synergy_ring", "active", "art/synergy/ring_aura_ignite.png", ANCHOR_GROUND,
     "procedural:synergy:ring:ignite:outer",
     "Кольцо синергии (active): «Поджог», 1 связь — 1 кольцо под слизнем (контур 102×27 px канвы)",
     "Рисуется под слизнем при ровно одной связи IGNITE; отсутствие файла — процедурный эллипс того же контура"),
    ("ring_aura_critical", "synergy_ring", "active", "art/synergy/ring_aura_critical.png", ANCHOR_GROUND,
     "procedural:synergy:ring:critical:outer",
     "Кольцо синергии (active): «Критический удар», 1 связь — 1 кольцо под слизнем",
     "Рисуется под слизнем при ровно одной связи CRITICAL; отсутствие файла — процедурный эллипс того же контура"),
    ("ring_combined_ignite_critical", "synergy_ring", "combined", "art/synergy/ring_combined_ignite_critical.png", ANCHOR_GROUND,
     "procedural:synergy:ring:combined:outer_inner",
     "Кольцо синергии (combined): пара «Поджог + Критический удар» — внешнее кольцо (102×27) и внутреннее (66×17)",
     "Рисуется под слизнем при паре IGNITE+CRITICAL; для прочих combined-пар — временные процедурные эллипсы (LK-ART-02)"),
    ("badge_ignite", "synergy_badge", "active", "art/synergy/badge_ignite.png", ANCHOR_CENTER,
     "procedural:synergy:badge:ignite", "Компактный бейдж эффекта «Поджог» у основания слизня (24 px при спрайте 128 px)",
     "Расположение: ±58° у основания; отсутствие файла — процедурный кружок цвета эффекта"),
    ("badge_critical", "synergy_badge", "active", "art/synergy/badge_critical.png", ANCHOR_CENTER,
     "procedural:synergy:badge:critical", "Компактный бейдж эффекта «Критический удар» у основания слизня",
     "Расположение: ±58° у основания; отсутствие файла — процедурный кружок цвета эффекта"),
    ("badge_chain", "synergy_badge", "active", "art/synergy/badge_chain.png", ANCHOR_CENTER,
     "procedural:synergy:badge:chain", "Компактный бейдж эффекта «Цепь» у основания слизня (временное кольцо — LK-ART-02)",
     "Расположение: ±58° у основания; отсутствие файла — процедурный кружок цвета эффекта"),
    ("badge_explosion", "synergy_badge", "active", "art/synergy/badge_explosion.png", ANCHOR_CENTER,
     "procedural:synergy:badge:explosion", "Компактный бейдж эффекта «Взрыв» у основания слизня (временное кольцо — LK-ART-02)",
     "Расположение: ±58° у основания; отсутствие файла — процедурный кружок цвета эффекта"),
    ("badge_vampirism", "synergy_badge", "active", "art/synergy/badge_vampirism.png", ANCHOR_CENTER,
     "procedural:synergy:badge:vampirism", "Компактный бейдж эффекта «Вампиризм» у основания слизня (временное кольцо — LK-ART-02)",
     "Расположение: ±58° у основания; отсутствие файла — процедурный кружок цвета эффекта"),
    ("badge_gold_vein", "synergy_badge", "active", "art/synergy/badge_gold_vein.png", ANCHOR_CENTER,
     "procedural:synergy:badge:gold-vein", "Компактный бейдж эффекта «Золотая жила» у основания слизня (временное кольцо — LK-ART-02)",
     "Расположение: ±58° у основания; отсутствие файла — процедурный кружок цвета эффекта"),
    ("badge_pure_resonance", "synergy_badge", "active", "art/synergy/badge_pure_resonance.png", ANCHOR_CENTER,
     "procedural:synergy:badge:pure-resonance", "Компактный бейдж эффекта «Чистый резонанс» у основания слизня (временное кольцо — LK-ART-02)",
     "Расположение: ±58° у основания; отсутствие файла — процедурный кружок цвета эффекта"),
    ("flower_nature_active_ignite", "sprite", "active_ignite", "art/flowers/flower_nature_active_ignite.png", ANCHOR_GROUND,
     "procedural:flower:nature:idle", "Цветок природы, состояние active: ненавязчивый акцент кромки при связи «Поджог» (кольцо под цветком не рисуется)",
     "Используется как акцент вместо flower_nature_idle, пока цветок участвует в связи IGNITE; отсутствие файла — flower_nature_idle/процедура"),
    ("flower_nature_combined_ignite_critical", "sprite", "combined_ignite_critical", "art/flowers/flower_nature_combined_ignite_critical.png", ANCHOR_GROUND,
     "procedural:flower:nature:idle", "Цветок природы, состояние combined: акцент при паре «Поджог + Критический удар» на связанном слизне",
     "Используется как акцент, пока цветок связан со слизнем в состоянии combined ignite+critical; отсутствие файла — flower_nature_idle/процедура"),
]
for _id, _kind, _state, _file, _anchor, _fb, _purpose, _future in SYNERGY_SPRITES:
    _cat = "flowers" if _kind == "sprite" else "vfx"
    NEW_ROWS.append({
        "id": _id, "category": _cat, "kind": _kind, "purpose": _purpose, "format": "PNG RGBA",
        "file": _file, "status": "INTEGRATED", "state": _state, "size": list(SIZE256),
        "anchor": list(_anchor), "scale": 1, "region": _id, "fallback": _fb, "futureUse": _future,
    })

NEW_ROWS.append({
    "id": "terrain_board_quiet_path", "category": "terrain", "kind": "background",
    "purpose": "Фон поля 8×4 (клетки травы + тропа маршрута quiet_path / synergy_garden), растягивается на сетку; остальные маршруты — процедурный фон",
    "format": "PNG RGBA", "file": "art/terrain/board_quiet_path_b_bg.png", "status": "INTEGRATED",
    "state": "default", "size": [820, 410], "anchor": [410, 205], "scale": 1,
    "region": "terrain_board_quiet_path", "fallback": "procedural:terrain:grid",
    "futureUse": "LK-ART-01.2: рисуется только если маршрут и blocked совпадают с quiet_path; иначе клетки/тропа рисуются процедурно (ShapeRenderer)",
})

# export relative path -> assets-relative path (all approved variant_B files that go into the game)
COPIES = {
    "slimes/slime_fire_lv01_idle.png": "art/slimes/slime_fire_lv01_idle.png",
    "slimes/slime_fire_lv02_idle.png": "art/slimes/slime_fire_lv02_idle.png",
    "slimes/slime_fire_lv03_idle.png": "art/slimes/slime_fire_lv03_idle.png",
    "flowers/flower_nature_idle.png": "art/flowers/flower_nature_idle.png",
    "enemies/enemy_ordinary_idle.png": "art/enemies/enemy_ordinary_idle.png",
    "heart/heart_kingdom_idle.png": "art/heart/heart_kingdom_idle.png",
    "icons/icon_ability_ignite.png": "art/icons/icon_element_fire.png",
    "projectiles/projectile_fire.png": "art/projectiles/projectile_fire.png",
    "vfx/vfx_impact_fire.png": "art/vfx/vfx_impact_fire.png",
    "synergy/flower_nature_active_ignite.png": "art/flowers/flower_nature_active_ignite.png",
    "synergy/flower_nature_combined_ignite_critical.png": "art/flowers/flower_nature_combined_ignite_critical.png",
    "terrain/board_quiet_path_B_bg.png": "art/terrain/board_quiet_path_b_bg.png",
}
for rel, dst in list(COPIES.items()):
    if rel.startswith("synergy/") and (rel.split("/")[1].startswith("badge_") or rel.split("/")[1].startswith("ring_")):
        COPIES[rel] = "art/synergy/" + rel.split("/")[1]
for n in range(1, 7):
    COPIES[f"anim/idle_frames/slime_fire_lv01_idle_{n:02d}.png"] = f"art/anim/idle_frames/slime_fire_lv01_idle_{n:02d}.png"
    COPIES[f"anim/impact_frames/vfx_impact_fire_{n:02d}.png"] = f"art/anim/impact_frames/vfx_impact_fire_{n:02d}.png"
    COPIES[f"anim/synergy_activation_ignite_frames/synergy_activation_ignite_{n:02d}.png"] = f"art/anim/synergy_activation_ignite_frames/synergy_activation_ignite_{n:02d}.png"
    COPIES[f"anim/synergy_activation_combined_ignite_critical_frames/synergy_activation_combined_ignite_critical_{n:02d}.png"] = f"art/anim/synergy_activation_combined_ignite_critical_frames/synergy_activation_combined_ignite_critical_{n:02d}.png"
for n in range(1, 8):
    COPIES[f"anim/attack_frames/slime_fire_lv01_attack_{n:02d}.png"] = f"art/anim/attack_frames/slime_fire_lv01_attack_{n:02d}.png"
for n in range(1, 5):
    COPIES[f"anim/projectile_frames/projectile_fire_{n:02d}.png"] = f"art/anim/projectile_frames/projectile_fire_{n:02d}.png"
for name in ["badge_chain", "badge_critical", "badge_explosion", "badge_gold_vein", "badge_ignite",
             "badge_pure_resonance", "badge_vampirism", "ring_aura_critical", "ring_aura_ignite",
             "ring_combined_ignite_critical"]:
    COPIES[f"synergy/{name}.png"] = f"art/synergy/{name}.png"

APPROVED_EXISTING = {
    "slime_fire_lv01_idle", "slime_fire_lv02_idle", "slime_fire_lv03_idle", "flower_nature_idle",
    "enemy_ordinary_idle", "heart_kingdom_idle", "projectile_fire", "vfx_impact_fire", "icon_element_fire",
}
EXISTING_UPDATES = {
    "slime_fire_lv01_idle": ("Слизень стихии «Огонь» ур. I: основной спрайт (карточка, ghost, статичный fallback idle-анимации)", "LK-ART-01.2: интегрировано (BoardRenderer/MenuStyle); idle-анимация — idle_loop6, атака — attack_once7"),
    "slime_fire_lv02_idle": ("Слизень стихии «Огонь» ур. II: спрайт на поле и в карточке", "LK-ART-01.2: интегрировано (BoardRenderer/MenuStyle); анимации для ур. II не экспортировались — статичный спрайт"),
    "slime_fire_lv03_idle": ("Слизень стихии «Огонь» ур. III: спрайт на поле и в карточке", "LK-ART-01.2: интегрировано (BoardRenderer/MenuStyle); анимации для ур. III не экспортировались — статичный спрайт"),
    "flower_nature_idle": ("Цветок стихии «Природа»: спрайт на поле и в карточке (базовое состояние)", "LK-ART-01.2: интегрировано; акценты active/combined — flower_nature_active_ignite / flower_nature_combined_ignite_critical"),
    "enemy_ordinary_idle": ("Враг «Обычный»: спрайт на маршруте (остальные типы врагов — процедурный fallback)", "LK-ART-01.2: интегрировано в BoardRenderer; hitbox/HP-бар — по метрикам превью"),
    "heart_kingdom_idle": ("Сердце королевства в финишной клетке маршрута", "LK-ART-01.2: интегрировано в BoardRenderer (финишная клетка)"),
    "projectile_fire": ("Снаряд стихии «Огонь», основной спрайт (кадр анимации полёта projectile_loop4)", "LK-ART-01.2: интегрировано как fallback/иконка; анимация полёта — projectile_fire_01..04"),
    "vfx_impact_fire": ("Вспышка попадания Огня, основной спрайт (герой-кадр анимации impact_once6)", "LK-ART-01.2: интегрировано как статичный fallback/reduced-motion кадр; анимация — vfx_impact_fire_01..06"),
    "icon_element_fire": ("Иконка огненной способности «Поджог» (icon_ability_ignite): маркер горения врага на поле", "LK-ART-01.2: интегрировано в BoardRenderer (маркер burning у HP-бара); в реестре — icon_element_fire"),
}


def main():
    missing = [rel for rel in COPIES if not (EXPORT / rel).is_file()]
    if missing:
        raise SystemExit(f"missing approved exports: {missing}")
    data = json.loads(REGISTRY.read_text(encoding="utf-8"))
    entries = data["entries"]
    by_id = {e["id"]: e for e in entries}
    for old in APPROVED_EXISTING:
        if old not in by_id:
            raise SystemExit(f"registry row missing: {old}")
        row = by_id[old]
        purpose, future = EXISTING_UPDATES[old]
        row["status"] = "INTEGRATED"
        row["purpose"] = purpose
        row["futureUse"] = future
        if old in ("projectile_fire", "vfx_impact_fire", "icon_element_fire"):
            # Centred-on-canvas art: measured centre pivot, not the ground pivot of standing sprites.
            row["anchor"] = list(ANCHOR_CENTER)
    new_ids = [r["id"] for r in NEW_ROWS]
    if len(set(new_ids)) != len(new_ids):
        raise SystemExit("duplicate new id in script")
    for row in NEW_ROWS:
        if row["id"] in by_id:
            by_id[row["id"]].update(row)
        else:
            entries.append(row)
            by_id[row["id"]] = row
    data["note"] = NOTE
    for rel, dst in COPIES.items():
        target = ASSETS / dst
        target.parent.mkdir(parents=True, exist_ok=True)
        shutil.copyfile(EXPORT / rel, target)
    # validation mirroring AssetRegistry.parse (schemaVersion 1)
    import re
    cats = {"slimes", "flowers", "enemies", "heart", "terrain", "decorations", "projectiles", "vfx", "ui", "icons", "fonts"}
    statuses = {"PROPOSED", "PLACEHOLDER", "AWAITING_EXPORT", "AVAILABLE", "INTEGRATED", "VERIFIED", "ACCEPTED"}
    seen = set()
    present = 0
    for e in entries:
        assert re.fullmatch(r"[a-z][a-z0-9_]{1,63}", e["id"]), e["id"]
        assert e["id"] not in seen, e["id"]
        seen.add(e["id"])
        assert e["category"] in cats and e["kind"] and re.fullmatch(r"[a-z][a-z0-9_]{0,31}", e["kind"]), e["id"]
        assert e["status"] in statuses and 0 < len(e["fallback"]) <= 160, e["id"]
        assert re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9_.\-/]{0,127}\.(png|ttf|otf)", e["file"]) and ".." not in e["file"], e["id"]
        w, h = e.get("size", [256, 256])
        ax, ay = e.get("anchor", [128, 218])
        assert 8 <= w <= 4096 and 8 <= h <= 4096 and 0 <= ax <= w and 0 <= ay <= h, e["id"]
        assert 0 < e.get("scale", 1) <= 8, e["id"]
        assert 0 < len(e.get("state", "idle")) <= 32 and 0 < len(e.get("region", e["id"])) <= 64, e["id"]
        exists = (ASSETS / e["file"]).is_file()
        assert exists == (e["status"] == "INTEGRATED"), f"status/file mismatch: {e['id']} ({e['status']}, exists={exists})"
        present += exists
    assert present == 9 + len(NEW_ROWS), (present, len(NEW_ROWS))
    data["entries"] = entries
    # Keep the hand-maintained layout: one compact JSON entry per line, so diffs stay readable.
    out = ["{", f'  "schemaVersion": {data["schemaVersion"]},', f'  "note": {json.dumps(NOTE, ensure_ascii=False)},',
           f'  "defaults": {json.dumps(data["defaults"], ensure_ascii=False)},', '  "entries": [']
    out.append(",\n".join("    " + json.dumps(e, ensure_ascii=False, separators=(",", ":")) for e in entries))
    out += ["  ]", "}"]
    REGISTRY.write_text("\n".join(out) + "\n", encoding="utf-8", newline="\n")
    print(f"OK copied {len(COPIES)} PNG, registry entries {len(entries)}, INTEGRATED/present {present}, new rows {len(NEW_ROWS)}")


if __name__ == "__main__":
    main()
