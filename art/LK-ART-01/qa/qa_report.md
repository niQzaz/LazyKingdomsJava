# LK-ART-01 — машинные проверки (QA)

> Сгенерировано `art/tools/qa_lk_art_01.py`. Это технические проверки пикселей, а не визуальная приёмка: модель не просматривает изображения. Итоговую художественную оценку даёт владелец по доскам `review/`.

## Сводка

| Проверка | Статус | Детали |
|---|---|---|
| FILES | PASS | 75 PNG; dimensions/mode as expected |
| ZERO_RGB_UNDER_ALPHA | PASS | RGB==0 wherever alpha==0 |
| CLIPPING | PASS | no opaque content within 2 px of a sprite canvas edge |
| PIVOT_GROUND | PASS | 13/13 ground sprites touch y=218..230 with shadow near x=128 |
| REGISTRY_DEFAULTS | PASS | 8 registry ids mapped; defaults size [256,256] anchor [128,218] unchanged |
| ANIMATION_FRAMES | PASS | idle 6, attack 7, projectile 4, impact 6, synergy activation 2x6 frames; all distinct |
| SYNERGY_NO_ARCS | PASS | no halo_*/ring_socket_idle files; ring overlays have 0 alpha above y=128 (nothing floats over the unit) |
| RING_TWO_LAYERS | PASS | combined ring = outer solid ring + inner pattern ring; single rings have no inner ring |
| ACTIVATION_TRANSIENT | PASS | activation: 6 distinct frames x 60 ms = 360 ms, alpha fades monotonically to <=8% of frame 1, never above y=128 |
| BADGE_COMPACT | PASS | badge bbox 184 px of 256 (was 200 px, 78% of canvas) |

Файлов в `export/`: **75**. Замечаний: **0**.

## Пивот и контакт с землёй (256×256, пивот 128,218)

| Файл | bbox (alpha>16) | низ bbox | тень cx | смещение низа от пивота | OK |
|---|---|---|---|---|---|
| `variant_A/slimes/slime_fire_lv01_idle.png` | [67, 54, 188, 226] | 226 | 127.5 | 8 | да |
| `variant_B/slimes/slime_fire_lv01_idle.png` | [66, 53, 189, 226] | 226 | 127.5 | 8 | да |
| `variant_C/slimes/slime_fire_lv01_idle.png` | [66, 52, 189, 226] | 226 | 127.5 | 8 | да |
| `variant_B/slimes/slime_fire_lv02_idle.png` | [61, 35, 194, 226] | 226 | 127.5 | 8 | да |
| `variant_B/slimes/slime_fire_lv03_idle.png` | [52, 21, 211, 226] | 226 | 127.5 | 8 | да |
| `variant_A/enemies/enemy_ordinary_idle.png` | [60, 97, 195, 226] | 226 | 127.5 | 8 | да |
| `variant_B/enemies/enemy_ordinary_idle.png` | [60, 97, 195, 226] | 226 | 127.5 | 8 | да |
| `variant_C/enemies/enemy_ordinary_idle.png` | [55, 82, 201, 226] | 226 | 127.5 | 8 | да |
| `variant_A/flowers/flower_nature_idle.png` | [64, 64, 182, 226] | 226 | 127.5 | 8 | да |
| `variant_B/flowers/flower_nature_idle.png` | [60, 64, 199, 226] | 226 | 127.5 | 8 | да |
| `variant_C/flowers/flower_nature_idle.png` | [60, 64, 199, 226] | 226 | 127.5 | 8 | да |
| `variant_B/synergy/flower_nature_active_ignite.png` | [34, 28, 221, 226] | 226 | 127.5 | 8 | да |
| `variant_B/synergy/flower_nature_combined_ignite_critical.png` | [33, 27, 222, 226] | 226 | 127.5 | 8 | да |

## Силуэты и узнаваемость (вариант B, alpha>64)

| Пара | IoU | Доля изменившихся пикселей | Δ среднего RGB | Площадь A / B, px |
|---|---|---|---|---|
| fire lv01 vs lv02 | 0.747 | 0.253 | 1.7 | 13157 / 17606 |
| fire lv02 vs lv03 | 0.786 | 0.214 | 3.9 | 17606 / 22071 |
| fire lv01 vs lv03 | 0.596 | 0.404 | 5.0 | 13157 / 22071 |
| fire lv01 vs enemy | 0.684 | 0.316 | 41.7 | 13157 / 13026 |
| fire lv01 vs flower | 0.527 | 0.473 | 40.3 | 13157 / 9541 |
| enemy vs flower | 0.358 | 0.642 | 25.0 | 13026 / 9541 |

| Ассет | bbox | Ш×В | Доля сторон | Изломов верхней кромки (зигзаг) | Заполнение bbox |
|---|---|---|---|---|---|
| fire lv01 | [67, 53, 188, 223] | 122×171 | 0.713 | 3 | 0.631 |
| fire lv02 | [61, 37, 194, 223] | 134×187 | 0.717 | 6 | 0.703 |
| fire lv03 | [53, 23, 211, 223] | 159×201 | 0.791 | 8 | 0.691 |
| enemy | [60, 97, 195, 223] | 136×127 | 1.071 | 9 | 0.754 |
| flower | [60, 64, 199, 224] | 140×161 | 0.87 | 9 | 0.423 |

## Различие исполнений A/B/C (средняя |ΔRGB|/255)

| Ассет | A–B | B–C | A–C |
|---|---|---|---|
| slimes/slime_fire_lv01_idle.png | 0.0779 | 0.0269 | 0.0848 |
| enemies/enemy_ordinary_idle.png | 0.0574 | 0.0222 | 0.0625 |
| flowers/flower_nature_idle.png | 0.0766 | 0.0316 | 0.0873 |
| terrain/board_fragment_quiet_path_*.png | 0.0556 | 0.0183 | 0.0587 |

## Прокси детализации при уменьшении (вариант B)

`edge_density` — средний градиент яркости внутри непрозрачной маски (0..1); `luma_std` — контраст тона внутри маски. Падение на 48/40 px — сигнал, какие детали могут исчезнуть; окончательный вывод — по доскам `03_scale_check.png`.

| Ассет | 128 px | 96 px | 64 px | 48 px | 40 px | 32 px |
|---|---|---|---|---|---|---|
| slime_lv01 | 0.080 / 58 | 0.098 / 57 | 0.129 / 56 | 0.150 / 55 | 0.165 / 53 | 0.179 / 50 |
| slime_lv02 | 0.103 / 60 | 0.121 / 59 | 0.146 / 57 | 0.160 / 54 | 0.164 / 51 | 0.168 / 47 |
| slime_lv03 | 0.121 / 65 | 0.139 / 64 | 0.162 / 61 | 0.170 / 58 | 0.172 / 56 | 0.176 / 51 |
| enemy | 0.080 / 47 | 0.094 / 46 | 0.114 / 44 | 0.122 / 42 | 0.129 / 40 | 0.128 / 37 |
| flower | 0.137 / 71 | 0.162 / 70 | 0.199 / 67 | 0.221 / 65 | 0.231 / 61 | 0.245 / 57 |
| ability_icon | 0.098 / 73 | 0.115 / 73 | 0.129 / 70 | 0.132 / 67 | 0.132 / 65 | 0.138 / 62 |
| badge_ignite | 0.088 / 72 | 0.105 / 71 | 0.137 / 69 | 0.167 / 68 | 0.184 / 66 | 0.202 / 64 |
| projectile | 0.116 / 77 | 0.143 / 76 | 0.185 / 74 | 0.216 / 71 | 0.230 / 68 | 0.244 / 64 |

## Контраст к фонам (вариант B): средний / p95 WCAG-контраст ядра и доля пикселей ядра с контрастом < 1.5

Среднее показывает общий тон; p95 — наличие сильных акцентов (чернильный контур, блик, светящиеся глаза), которые удерживают силуэт. Низкое среднее при высоком p95 = тёмный/светлый акцент на фоне, средний тон близок к фону.

| Файл | Трава | Тропа | Тёмный фон (#263B2D) | Пергамент |
|---|---|---|---|---|
| `slime_fire_lv01_idle.png` | 3.26 / 8.74 (ниже 1.5: 33%) | 3.33 / 8.95 (ниже 1.5: 31%) | 3.77 / 8.77 (ниже 1.5: 24%) | 4.88 / 13.34 (ниже 1.5: 11%) |
| `slime_fire_lv02_idle.png` | 3.51 / 8.74 (ниже 1.5: 32%) | 3.59 / 8.96 (ниже 1.5: 31%) | 3.72 / 8.97 (ниже 1.5: 26%) | 5.23 / 13.34 (ниже 1.5: 15%) |
| `slime_fire_lv03_idle.png` | 3.80 / 8.71 (ниже 1.5: 35%) | 3.88 / 8.93 (ниже 1.5: 35%) | 3.87 / 9.36 (ниже 1.5: 37%) | 5.64 / 13.30 (ниже 1.5: 19%) |
| `enemy_ordinary_idle.png` | 5.50 / 9.89 (ниже 1.5: 2%) | 5.64 / 10.13 (ниже 1.5: 2%) | 2.09 / 3.60 (ниже 1.5: 37%) | 8.38 / 15.09 (ниже 1.5: 1%) |
| `flower_nature_idle.png` | 4.00 / 8.41 (ниже 1.5: 34%) | 4.08 / 8.62 (ниже 1.5: 34%) | 4.12 / 9.65 (ниже 1.5: 39%) | 5.85 / 12.84 (ниже 1.5: 29%) |
| `flower_nature_active_ignite.png` | 3.99 / 8.38 (ниже 1.5: 35%) | 4.07 / 8.59 (ниже 1.5: 35%) | 4.20 / 9.71 (ниже 1.5: 40%) | 5.84 / 12.79 (ниже 1.5: 31%) |
| `projectile_fire.png` | 3.51 / 8.77 (ниже 1.5: 40%) | 3.57 / 8.99 (ниже 1.5: 41%) | 5.35 / 10.94 (ниже 1.5: 29%) | 4.94 / 13.38 (ниже 1.5: 45%) |
| `vfx_impact_fire.png` | 3.27 / 8.87 (ниже 1.5: 36%) | 3.31 / 9.09 (ниже 1.5: 38%) | 6.49 / 11.81 (ниже 1.5: 26%) | 4.37 / 13.53 (ниже 1.5: 56%) |
| `icon_ability_ignite.png` | 3.62 / 8.54 (ниже 1.5: 37%) | 3.68 / 8.75 (ниже 1.5: 39%) | 4.64 / 10.07 (ниже 1.5: 34%) | 5.20 / 13.03 (ниже 1.5: 34%) |
| `heart_kingdom_idle.png` | 2.72 / 8.54 (ниже 1.5: 51%) | 2.78 / 8.75 (ниже 1.5: 47%) | 4.29 / 8.29 (ниже 1.5: 19%) | 4.08 / 13.03 (ниже 1.5: 11%) |
| `badge_ignite.png` | 5.19 / 8.85 (ниже 1.5: 20%) | 5.30 / 9.07 (ниже 1.5: 20%) | 3.33 / 10.07 (ниже 1.5: 55%) | 7.75 / 13.51 (ниже 1.5: 20%) |
| `badge_critical.png` | 6.10 / 8.88 (ниже 1.5: 13%) | 6.25 / 9.10 (ниже 1.5: 13%) | 2.46 / 7.60 (ниже 1.5: 70%) | 9.24 / 13.56 (ниже 1.5: 9%) |
| `badge_chain.png` | 6.00 / 8.86 (ниже 1.5: 18%) | 6.14 / 9.08 (ниже 1.5: 18%) | 2.80 / 8.89 (ниже 1.5: 69%) | 9.04 / 13.52 (ниже 1.5: 13%) |
| `badge_explosion.png` | 6.11 / 8.86 (ниже 1.5: 11%) | 6.25 / 9.08 (ниже 1.5: 10%) | 2.38 / 6.35 (ниже 1.5: 69%) | 9.25 / 13.52 (ниже 1.5: 5%) |
| `badge_vampirism.png` | 5.18 / 8.84 (ниже 1.5: 17%) | 5.30 / 9.06 (ниже 1.5: 17%) | 3.52 / 11.23 (ниже 1.5: 54%) | 7.70 / 13.50 (ниже 1.5: 14%) |
| `badge_gold_vein.png` | 5.13 / 8.95 (ниже 1.5: 24%) | 5.24 / 9.17 (ниже 1.5: 24%) | 3.96 / 11.15 (ниже 1.5: 54%) | 7.56 / 13.65 (ниже 1.5: 27%) |
| `badge_pure_resonance.png` | 5.70 / 8.95 (ниже 1.5: 17%) | 5.83 / 9.18 (ниже 1.5: 17%) | 3.59 / 10.96 (ниже 1.5: 63%) | 8.44 / 13.67 (ниже 1.5: 23%) |

## Анимации (листы кадров)

| Лист | Кадров | Ширина кадра | Различных кадров | Средняя альфа по кадрам, % | |Δalpha| между соседними кадрами |
|---|---|---|---|---|---|
| `slime_fire_lv01_idle_sheet.png` | 6 | 256 | 6 | [19.92, 20.3, 20.5, 20.19, 19.8, 19.87] | [1.883, 1.119, 1.701, 3.468, 1.352] |
| `slime_fire_lv01_attack_sheet.png` | 7 | 256 | 7 | [19.3, 18.66, 30.8, 32.32, 27.2, 20.06, 19.91] | [3.371, 34.126, 6.869, 17.9, 19.403, 1.087] |
| `projectile_fire_sheet.png` | 4 | 256 | 4 | [27.26, 27.26, 27.26, 27.26] | [23.334, 23.327, 23.334] |
| `vfx_impact_fire_sheet.png` | 6 | 256 | 6 | [20.81, 18.72, 19.84, 11.56, 5.05, 1.64] | [15.878, 18.641, 40.946, 27.374, 11.343] |
| `synergy_activation_ignite_sheet.png` | 6 | 256 | 6 | [9.48, 8.44, 6.37, 3.11, 1.35, 0.24] | [11.538, 11.224, 11.228, 5.254, 2.847] |
| `synergy_activation_combined_ignite_critical_sheet.png` | 6 | 256 | 6 | [12.32, 11.11, 8.7, 4.93, 2.27, 0.45] | [13.321, 13.621, 13.457, 8.022, 4.692] |

## Язык синергий LK-ART-01.1 (без постоянных дуг)

Кольца лежат под юнитом (центр 128,216): проверяется, что выше середины канвы (y<128) нет ни одного пикселя, а у комбинированного кольца есть внутренний слой (тёмная подложка внутреннего кольца в боковых полосах |x−128| 40..70, |y−216|≤13).

| Кольцо | bbox (alpha>16) | max alpha при y<128 | max alpha при y<170 | ink внутренней зоны, px | непрозрачных px |
|---|---|---|---|---|---|
| `ring_aura_ignite.png` | [17, 181, 238, 251] | 0 | 0 | 0 | 5207 |
| `ring_aura_critical.png` | [17, 179, 238, 252] | 0 | 0 | 34 | 6267 |
| `ring_combined_ignite_critical.png` | [17, 181, 238, 251] | 0 | 0 | 256 | 8159 |

| Сравнение | Площадь \|Δalpha\|>64, px | Средняя \|Δalpha\| |
|---|---|---|
| combined vs `ring_aura_ignite` | 3251 | 10.16 |
| combined vs `ring_aura_critical` | 5589 | 14.67 |

Кратковременная активация (6 кадров × 60 мс = 360 мс, one-shot; после неё остаётся только постоянное кольцо):

| Лист | Кадров | Сумма альфы по кадрам (1→6) | Затухание последний/первый | min верх bbox | Различных кадров | мс |
|---|---|---|---|---|---|---|
| `synergy_activation_ignite` | 6 | [6211.9, 5532.9, 4173.8, 2041.4, 886.6, 154.8] | 0.0249 | 159 | 6 | 360 |
| `synergy_activation_combined_ignite_critical` | 6 | [8071.4, 7279.4, 5699.9, 3229.4, 1490.4, 297.2] | 0.0368 | 159 | 6 | 360 |

Компактные бейджи (256×256; было 200 px = 78 % канвы, стало 184 px = 72 %):

| Бейдж | bbox (alpha>16) | Ш×В | Доля канвы | Непрозрачных px |
|---|---|---|---|---|
| `badge_ignite.png` | [36, 36, 219, 220] | 184×185 | 0.719 | 26600 |
| `badge_critical.png` | [36, 36, 219, 220] | 184×185 | 0.719 | 26600 |
| `badge_chain.png` | [36, 36, 219, 220] | 184×185 | 0.719 | 26600 |
| `badge_explosion.png` | [36, 36, 219, 220] | 184×185 | 0.719 | 26600 |
| `badge_vampirism.png` | [36, 36, 219, 220] | 184×185 | 0.719 | 26600 |
| `badge_gold_vein.png` | [36, 36, 219, 220] | 184×185 | 0.719 | 26600 |
| `badge_pure_resonance.png` | [36, 36, 219, 220] | 184×185 | 0.719 | 26600 |

Запрещённые постоянные оверлеи (`halo_*`, `ring_socket_idle*`) в экспорте: **0**.

## Сопоставление с реестром

Всего записей в `assets/content/asset-registry.json`: **83** (decorations: 5, enemies: 5, flowers: 6, fonts: 2, heart: 1, icons: 12, projectiles: 6, slimes: 18, terrain: 4, ui: 14, vfx: 10).
LK-ART-01 покрывает эталонными файлами **8** id: `enemy_ordinary_idle`, `flower_nature_idle`, `icon_element_fire`, `projectile_fire`, `slime_fire_lv01_idle`, `slime_fire_lv02_idle`, `slime_fire_lv03_idle`, `vfx_impact_fire`. Статусы в реестре не менялись: все записи по-прежнему `AWAITING_EXPORT`/`PROPOSED`, файлы лежат в `art/LK-ART-01/export/`, не в `assets/`.

| Экспорт | id реестра | Файл реестра | Статус реестра |
|---|---|---|---|
| `variant_B/slimes/slime_fire_lv01_idle.png` | `slime_fire_lv01_idle` | `art/slimes/slime_fire_lv01_idle.png` | AWAITING_EXPORT |
| `variant_B/slimes/slime_fire_lv02_idle.png` | `slime_fire_lv02_idle` | `art/slimes/slime_fire_lv02_idle.png` | AWAITING_EXPORT |
| `variant_B/slimes/slime_fire_lv03_idle.png` | `slime_fire_lv03_idle` | `art/slimes/slime_fire_lv03_idle.png` | AWAITING_EXPORT |
| `variant_A/slimes/slime_fire_lv01_idle.png` | `slime_fire_lv01_idle` | `art/slimes/slime_fire_lv01_idle.png` | AWAITING_EXPORT |
| `variant_C/slimes/slime_fire_lv01_idle.png` | `slime_fire_lv01_idle` | `art/slimes/slime_fire_lv01_idle.png` | AWAITING_EXPORT |
| `variant_B/enemies/enemy_ordinary_idle.png` | `enemy_ordinary_idle` | `art/enemies/enemy_ordinary_idle.png` | AWAITING_EXPORT |
| `variant_A/enemies/enemy_ordinary_idle.png` | `enemy_ordinary_idle` | `art/enemies/enemy_ordinary_idle.png` | AWAITING_EXPORT |
| `variant_C/enemies/enemy_ordinary_idle.png` | `enemy_ordinary_idle` | `art/enemies/enemy_ordinary_idle.png` | AWAITING_EXPORT |
| `variant_B/flowers/flower_nature_idle.png` | `flower_nature_idle` | `art/flowers/flower_nature_idle.png` | AWAITING_EXPORT |
| `variant_A/flowers/flower_nature_idle.png` | `flower_nature_idle` | `art/flowers/flower_nature_idle.png` | AWAITING_EXPORT |
| `variant_C/flowers/flower_nature_idle.png` | `flower_nature_idle` | `art/flowers/flower_nature_idle.png` | AWAITING_EXPORT |
| `variant_B/projectiles/projectile_fire.png` | `projectile_fire` | `art/projectiles/projectile_fire.png` | AWAITING_EXPORT |
| `variant_B/vfx/vfx_impact_fire.png` | `vfx_impact_fire` | `art/vfx/vfx_impact_fire.png` | AWAITING_EXPORT |
| `variant_B/icons/icon_ability_ignite.png` | `icon_element_fire` | `art/icons/icon_element_fire.png` | AWAITING_EXPORT |
