# ASSET_INVENTORY — инвентаризация реестра и staging-набора LK-ART-01

Статус: **инвентаризация на 26.12.2026; эталон LK-ART-01 / LK-ART-01.1 утверждён владельцем (манера B), идёт интеграция LK-ART-01.2**. Разделы 1–6 ниже фиксируют состояние staging до интеграции (0.11.0-dev, коммит `9ad1468`, 83 записи `asset-registry.json`); фактическое состояние после LK-ART-01.2 (число записей, статусы, файлы в `assets/art/`) — в §7 и `docs/LK_ART_01_2_REPORT.md`. Источник истины по составу и путям — `assets/content/asset-registry.json` и `docs/ASSET-REGISTRY.md`.

> Редакция LK-ART-01.1 «Simplified Synergy Visualization»: из экспорта удалены `halo_active_ignite.png`, `halo_combined_ignite_critical.png`, `ring_socket_idle.png` (архив — `art/LK-ART-01/review/legacy/`), добавлены две анимации активации синергии (по 6 кадров + лист), бейджи сделаны компактными (184 px в канве 256). Итог: **75 PNG, 64 SVG**.

Иллюстрации эталона лежат **вне** `assets/` — в `art/LK-ART-01/` (`src/` — редактируемые SVG, `export/` — подготовленные PNG, `qa/` — отчёты проверок, `review/` — доски владельцу). Это сделано намеренно: если положить файл по пути из реестра (`assets/art/...`), `AssetRegistry.resolve` начнёт его находить и поведение игры изменится без утверждения и интеграции.

## 1. Сводка по реестру (83 записи)

| Категория | Записей | Статус в реестре | Покрыто эталоном LK-ART-01 (staging) | Не покрыто |
|---|---|---|---|---|
| `slimes` | 18 | `AWAITING_EXPORT` | 3 (`fire` ур. 1–3) | 15 (`water`, `electric`, `nature`, `dark`, `light` × 3 уровня) |
| `flowers` | 6 | `AWAITING_EXPORT` | 1 (`flower_nature_idle`) + предложения active/combined (вне реестра) | 5 (`fire`, `water`, `lightning`, `dark`, `light`) |
| `enemies` | 5 | `AWAITING_EXPORT` | 1 (`enemy_ordinary_idle`) | 4 (`fast`, `heavy`, `specialist`, `crow`) |
| `heart` | 1 | `AWAITING_EXPORT` | 1 (`heart_kingdom_idle` — предложение в staging) | 0 |
| `terrain` | 4 | `AWAITING_EXPORT` | фрагменты поля и фон 8×4 как staging-предложения (в реестре — тайлы `terrain_grass/path/blocked/heart_glow`, они не экспортировались) | 4 тайла |
| `decorations` | 5 | `AWAITING_EXPORT` | 0 | 5 |
| `projectiles` | 6 | `AWAITING_EXPORT` | 1 (`projectile_fire`) | 5 (`water`, `electric`, `nature`, `dark`, `light`) |
| `vfx` | 10 | `AWAITING_EXPORT` | 1 (`vfx_impact_fire`) + кольца, активация и бейджи синергий как предложения вне реестра | 9 (`impact_water/electric/nature/dark/light`, `chain`, `explosion`, `resonance`, `aura_ring`) |
| `icons` | 12 | `AWAITING_EXPORT` | 1 (`icon_element_fire` ← `icon_ability_ignite.png`) | 11 (`element_water/electric/nature/dark/light`, `heart`, `mana`, `gold`, `synergy_link`, `card_slime`, `card_flower`) |
| `ui` | 14 | `AWAITING_EXPORT` | 0 | 14 ninepatch (кнопки, карточки, панели, вкладки, клетки drag) |
| `fonts` | 2 | `PROPOSED` | 0 | 2 (`font_heading_cormorant`, `font_body_inter` — TTF, нужна проверка лицензии и кириллицы) |
| **Итого** | **83** | `AWAITING_EXPORT` 81 / `PROPOSED` 2 | **8 id реестра** сопоставлены с PNG эталона (вариант B) | **75 записей** без арта |

Полный перечень id по категориям:
- `slimes`: `slime_{fire,water,electric,nature,dark,light}_lv0{1,2,3}_idle`;
- `flowers`: `flower_{fire,water,lightning,nature,dark,light}_idle`;
- `enemies`: `enemy_{ordinary,fast,heavy,specialist,crow}_idle`;
- `heart`: `heart_kingdom_idle`;
- `terrain`: `terrain_{grass,path,blocked,heart_glow}`;
- `decorations`: `deco_{oak_tree,berry_bush,stone_arch,lantern_post,mushroom_cluster}`;
- `projectiles`: `projectile_{fire,water,electric,nature,dark,light}`;
- `vfx`: `vfx_impact_{fire,water,electric,nature,dark,light}`, `vfx_chain`, `vfx_explosion`, `vfx_resonance`, `vfx_aura_ring`;
- `icons`: `icon_element_{fire,water,electric,nature,dark,light}`, `icon_heart`, `icon_mana`, `icon_gold`, `icon_synergy_link`, `icon_card_slime`, `icon_card_flower`;
- `ui`: `ui_button_primary_{default,pressed}`, `ui_button_secondary_{default,pressed}`, `ui_card_slime_{default,selected}`, `ui_card_flower_{default,selected}`, `ui_panel_{parchment,wood}`, `ui_tab_{default,selected}`, `ui_cell_drag_{valid,invalid}`;
- `fonts`: `font_heading_cormorant`, `font_body_inter`.

## 2. Сопоставление 8 id реестра с эталоном

Путь реестра — `assets/<file>`; сейчас файлов по этим путям нет (поэтому игра рисует процедурный fallback). Staging-файлы лежат в `art/LK-ART-01/export/`.

| id реестра | `file` в реестре | Статус | Эталон B (`export/…`) | Другие исполнения | Примечание |
|---|---|---|---|---|---|
| `slime_fire_lv01_idle` | `art/slimes/slime_fire_lv01_idle.png` | `AWAITING_EXPORT` | `variant_B/slimes/slime_fire_lv01_idle.png` | `variant_A/…`, `variant_C/…` | 256×256, пивот `[128,218]` |
| `slime_fire_lv02_idle` | `art/slimes/slime_fire_lv02_idle.png` | `AWAITING_EXPORT` | `variant_B/slimes/slime_fire_lv02_idle.png` | — | только B |
| `slime_fire_lv03_idle` | `art/slimes/slime_fire_lv03_idle.png` | `AWAITING_EXPORT` | `variant_B/slimes/slime_fire_lv03_idle.png` | — | только B |
| `enemy_ordinary_idle` | `art/enemies/enemy_ordinary_idle.png` | `AWAITING_EXPORT` | `variant_B/enemies/enemy_ordinary_idle.png` | `variant_A/…`, `variant_C/…` | 256×256 |
| `flower_nature_idle` | `art/flowers/flower_nature_idle.png` | `AWAITING_EXPORT` | `variant_B/flowers/flower_nature_idle.png` | `variant_A/…`, `variant_C/…` | 256×256 |
| `projectile_fire` | `art/projectiles/projectile_fire.png` | `AWAITING_EXPORT` | `variant_B/projectiles/projectile_fire.png` | — | 256×256; кадр 1 из 4 |
| `vfx_impact_fire` | `art/vfx/vfx_impact_fire.png` | `AWAITING_EXPORT` | `variant_B/vfx/vfx_impact_fire.png` | — | 256×256; герой-кадр 2 из 6 |
| `icon_element_fire` | `art/icons/icon_element_fire.png` | `AWAITING_EXPORT` | `variant_B/icons/icon_ability_ignite.png` | — | 256×256; имя файла эталона — рабочее, при продвижении переименовывается в `icon_element_fire.png` |

Важно: `heart_kingdom_idle` есть в реестре (`art/heart/heart_kingdom_idle.png`), но в QA-таблицу 8 id не входит — в эталоне это вспомогательный ассет для превью (`variant_B/heart/heart_kingdom_idle.png`), а не заявленный к продвижению.

## 3. Staging-файлы эталона вне реестра (предложения)

Эти PNG не имеют прямых записей в `asset-registry.json`. Для подключения потребуется отдельное решение владельца и, при необходимости, новые записи реестра (валидатор допускает до 512 записей; добавление id — отдельная задача с тестами `AssetRegistryTest`). Сейчас они лежат только в staging.

| Группа | Файлы (`art/LK-ART-01/export/variant_B/…`) | Назначение |
|---|---|---|
| Анимации | `anim/idle_frames/slime_fire_lv01_idle_0{1..6}.png`, `anim/attack_frames/slime_fire_lv01_attack_0{1..7}.png`, `anim/projectile_frames/projectile_fire_0{1..4}.png`, `anim/impact_frames/vfx_impact_fire_0{1..6}.png`, `anim/synergy_activation_ignite_frames/synergy_activation_ignite_0{1..6}.png`, `anim/synergy_activation_combined_ignite_critical_frames/synergy_activation_combined_ignite_critical_0{1..6}.png` | Покадровые PNG 256×256 (активация синергии — 6 кадров × 60 мс = 360 мс, one-shot, пивот `[128,216]`) |
| Листы | `anim/slime_fire_lv01_idle_sheet.png` (1536×256), `anim/slime_fire_lv01_attack_sheet.png` (1792×256), `projectiles/projectile_fire_sheet.png` (1024×256), `vfx/vfx_impact_fire_sheet.png` (1536×256), `anim/synergy_activation_ignite_sheet.png` (1536×256), `anim/synergy_activation_combined_ignite_critical_sheet.png` (1536×256) | Горизонтальные полосы кадров |
| Бейджи (7) | `synergy/badge_{ignite,critical,chain,explosion,vampirism,gold_vein,pure_resonance}.png` | Компактные медальоны эффектов синергии, 256×256 (содержимое 184×185 px); на поле — 24–28 px у основания юнита |
| Кольца синергии | `synergy/ring_aura_ignite.png`, `ring_aura_critical.png`, `ring_combined_ignite_critical.png` | Оверлеи под юнитом (центр `(128,216)`), 256×256; только при активной связи. `ring_socket_idle` и `halo_*` удалены из экспорта (LK-ART-01.1) |
| Цветок active/combined | `synergy/flower_nature_active_ignite.png`, `synergy/flower_nature_combined_ignite_critical.png` | Состояния цветка (только акцент и аура, без кольца) |
| Сердце | `heart/heart_kingdom_idle.png` | Кандидат на `heart_kingdom_idle` |
| Террейн | `terrain/board_fragment_quiet_path_B_bg.png` (640×480), `board_fragment_quiet_path_B.png` (640×480), `board_quiet_path_B_bg.png` (820×410) | Фрагмент 4×3, композит, фон поля 8×4 для превью; а также `variant_A|C/terrain/board_fragment_quiet_path_A|C[_bg].png` |

## 4. Правила именования и размещения (проект для продвижения)

1. **Реестр — источник id и пути.** Для записей реестра целевой путь всегда `assets/<file>` (например `assets/art/slimes/slime_fire_lv01_idle.png`). Имя файла совпадает с `id` + `.png`; для шрифтов — путь и имя из `file`.
2. **Staging:** `art/LK-ART-01/src/variant_<X>/<group>/<name>.svg` — редактируемый исходник; `art/LK-ART-01/export/variant_<X>/<group>/<name>.png` — экспорт. Имя PNG в export соответствует имени SVG; отклонения (рабочее `icon_ability_ignite.png` для id `icon_element_fire`) фиксируются в таблице §2 и устраняются при продвижении.
3. **Продвижение** (только после утверждения владельцем): PNG копируется из `art/LK-ART-01/export/variant_B/...` в `assets/art/<category>/<id>.png`, затем `status` записи поднимается по шагам (§`docs/ASSET-PIPELINE.md`, §9). Никакие файлы не переименовываются «на месте» в `assets/`.
4. **Новые ассеты** (вне 83 записей): сначала решение о записи в реестре (id, category, kind, size, anchor, fallback), затем staging в том же формате. Для кадров и листов анимаций потребуется поле/схема (сейчас `animation` зарезервировано) — отдельная задача.
5. **Размеры и якорь:** спрайты 256×256, `anchor [128,218]`, прозрачный фон, RGB=0 под alpha=0, поля ≥2 px; ninepatch UI — 256×256 с полями, задаваемыми при интеграции; шрифты — TTF/OTF с проверкой кириллицы и лицензии.
6. **Секреты/чужие ассеты:** в репозиторий не попадают изображения без лицензии; в эталоне весь арт сгенерирован кодом проекта (`art/tools/lkart/`).

## 5. Инвентаризация LK-ART-01 (файлы)

| Место | Содержимое | Количество |
|---|---|---|
| `art/LK-ART-01/export/` | 15 PNG для A/B/C (по 5: слайм ур. 1, враг, цветок, фрагмент `_bg` + композит) + 60 PNG варианта B (ур. 2–3 — 2; 23 кадра анимаций + 2 листа idle/attack — 25; 12 кадров активации синергии + 2 листа — 14; снаряд + лист — 2; попадание + лист — 2; иконка — 1; 7 бейджей + 3 кольца + 2 состояния цветка — 12; сердце — 1; фон 8×4 — 1) | **75 PNG** |
| `art/LK-ART-01/src/` | Редактируемые SVG-исходники: по 4 у A и C (слайм, враг, цветок, фон фрагмента), 56 у B (то же + ур. 2–3, кадры анимаций, листовые источники, 12 кадров активации, иконка, 7 бейджей, 3 кольца, 2 состояния цветка, сердце, фон 8×4). Композитные фрагменты и листы собираются в Pillow из PNG | **64 SVG** |
| `art/LK-ART-01/qa/` | `build_manifest.json`, `qa_report.json`, `qa_report.md` | 3 |
| `art/LK-ART-01/review/` | 10 досок PNG (включая `14_synergy_before_after.png`) + 4 GIF-превью + `index.html`; архив LK-ART-01 — `review/legacy/` (6 файлов: старые доски 06/07/08 и оверлеи `halo_*`, `ring_socket_idle`) | 15 + 6 |
| `art/tools/` | `build_lk_art_01.py`, `qa_lk_art_01.py`, `make_review_boards.py`, `review_preview.py`, пакет `lkart/` (`palette.py`, `style.py`, `svgkit.py`, `chars.py`, `tiles.py`, `fx.py`, `__init__.py`) | 11 |

Сводка QA: 10/10 машинных проверок PASS, 0 замечаний, 75 файлов. Детали — `art/LK-ART-01/qa/qa_report.md`.

## 6. Проверка инвентаря

```powershell
# состав реестра
(Get-Content assets/content/asset-registry.json -Raw | ConvertFrom-Json).entries.Count   # 83
# фактический экспорт
(Get-ChildItem art/LK-ART-01/export -Recurse -Filter *.png).Count                        # 75
(Get-ChildItem art/LK-ART-01/src -Recurse -Filter *.svg).Count                           # 64
# машинный QA (перегенерирует qa_report.*)
& 'D:\GameDev\Tools\PythonAssetEnv\Scripts\python.exe' art\tools\qa_lk_art_01.py
```

Ограничение: это инвентаризация путей и статусов, а не визуальная приёмка; см. `docs/VISUAL_QA_CHECKLIST.md`.
