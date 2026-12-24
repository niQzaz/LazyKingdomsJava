# Реестр ассетов LK-07A.3a.1 (Storybook Fantasy, 0.11.0-dev)

Статус: **инфраструктура реестра реализована и покрыта тестами; сами PNG/TTF-ассеты из Figma не получены**.
Источник истины: `assets/content/asset-registry.json` (schemaVersion 1). Этот документ — человекочитаемая таблица, сгенерированная из JSON; при расхождении верен JSON.

Важно: поле `status` — это состояние рабочего процесса, а не доказательство наличия файла. Фактическое наличие проверяется при резолве (`AssetRegistry.resolve`): если файла нет или он не читается, возвращается `State.FALLBACK` и заявленный процедурный fallback. Ни одна запись не имеет статуса `AVAILABLE`, `INTEGRATED`, `VERIFIED` или `ACCEPTED`.

## Сводка

| Категория | Записей | Статусы |
|---|---:|---|
| Слизни (`slimes`) | 18 | AWAITING_EXPORT: 18 |
| Цветки (`flowers`) | 6 | AWAITING_EXPORT: 6 |
| Враги (`enemies`) | 5 | AWAITING_EXPORT: 5 |
| Сердце (`heart`) | 1 | AWAITING_EXPORT: 1 |
| Тайлы местности (`terrain`) | 4 | AWAITING_EXPORT: 4 |
| Декор (`decorations`) | 5 | AWAITING_EXPORT: 5 |
| Снаряды (`projectiles`) | 6 | AWAITING_EXPORT: 6 |
| VFX (`vfx`) | 10 | AWAITING_EXPORT: 10 |
| UI (ninepatch) (`ui`) | 14 | AWAITING_EXPORT: 14 |
| Иконки (`icons`) | 12 | AWAITING_EXPORT: 12 |
| Шрифты (`fonts`) | 2 | PROPOSED: 2 |
| **Всего** | **83** | AWAITING_EXPORT: 81, PROPOSED: 2 |

Проверка в приложении: подпись `asset-status` в широкой компоновке тестового сада показывает `PNG: 0 / 83` и `PNG не найдены — процедурный fallback` (см. `evidence/lk07a3a1/screenshots/lk31-asset-fallback.png`). После реального импорта счётчик изменится на число реально найденных файлов; статусы в JSON при этом нужно поднимать вручную по процедуре `docs/ASSET-PIPELINE.md`.

## Формат и pivot

- Формат: `PNG RGBA` (для шрифтов — `TTF`/`OTF`); значения по умолчанию — `256×256`, якорь (pivot) в координатах исходника от левого верхнего угла `[128, 218]`, масштаб `1.0`.
- libGDX использует начало координат снизу слева, поэтому `anchorYLibGdx = height − anchorY = 256 − 218 = 38`; методы `AssetRegistry.Entry.originX(centreX)` / `originY(centreY)` переводят центр клетки в нижний левый угол спрайта с учётом масштаба.
- Для ninepatch `ui_*` якорь не используется при растяжении (важны поля ninepatch, которые задаёт будущий skin); для шрифтов размер/pivot не заданы (`—`).
- Колонка «Pivot (top-left)» ниже: `[x, y]` от левого верхнего угла; для ninepatch указан формальный якорь из реестра.

## Таблица записей

| ID | Категория | Назначение | Формат | Размер | Pivot (top-left) | Fallback | Статус | Дальнейшее использование |
|---|---|---|---|---|---|---|---|---|
| `slime_fire_lv01_idle` | slimes | Слизень стихии «Огонь» уровня 01: спрайт на поле, в карточке и инспекции | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:slime:fire:lv01` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный слизень в BoardRenderer/MenuStyle после получения PNG |
| `slime_fire_lv02_idle` | slimes | Слизень стихии «Огонь» уровня 02: спрайт на поле, в карточке и инспекции | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:slime:fire:lv02` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный слизень в BoardRenderer/MenuStyle после получения PNG |
| `slime_fire_lv03_idle` | slimes | Слизень стихии «Огонь» уровня 03: спрайт на поле, в карточке и инспекции | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:slime:fire:lv03` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный слизень в BoardRenderer/MenuStyle после получения PNG |
| `slime_water_lv01_idle` | slimes | Слизень стихии «Вода» уровня 01: спрайт на поле, в карточке и инспекции | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:slime:water:lv01` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный слизень в BoardRenderer/MenuStyle после получения PNG |
| `slime_water_lv02_idle` | slimes | Слизень стихии «Вода» уровня 02: спрайт на поле, в карточке и инспекции | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:slime:water:lv02` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный слизень в BoardRenderer/MenuStyle после получения PNG |
| `slime_water_lv03_idle` | slimes | Слизень стихии «Вода» уровня 03: спрайт на поле, в карточке и инспекции | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:slime:water:lv03` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный слизень в BoardRenderer/MenuStyle после получения PNG |
| `slime_electric_lv01_idle` | slimes | Слизень стихии «Молния» уровня 01: спрайт на поле, в карточке и инспекции | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:slime:electric:lv01` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный слизень в BoardRenderer/MenuStyle после получения PNG |
| `slime_electric_lv02_idle` | slimes | Слизень стихии «Молния» уровня 02: спрайт на поле, в карточке и инспекции | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:slime:electric:lv02` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный слизень в BoardRenderer/MenuStyle после получения PNG |
| `slime_electric_lv03_idle` | slimes | Слизень стихии «Молния» уровня 03: спрайт на поле, в карточке и инспекции | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:slime:electric:lv03` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный слизень в BoardRenderer/MenuStyle после получения PNG |
| `slime_nature_lv01_idle` | slimes | Слизень стихии «Природа» уровня 01: спрайт на поле, в карточке и инспекции | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:slime:nature:lv01` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный слизень в BoardRenderer/MenuStyle после получения PNG |
| `slime_nature_lv02_idle` | slimes | Слизень стихии «Природа» уровня 02: спрайт на поле, в карточке и инспекции | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:slime:nature:lv02` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный слизень в BoardRenderer/MenuStyle после получения PNG |
| `slime_nature_lv03_idle` | slimes | Слизень стихии «Природа» уровня 03: спрайт на поле, в карточке и инспекции | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:slime:nature:lv03` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный слизень в BoardRenderer/MenuStyle после получения PNG |
| `slime_dark_lv01_idle` | slimes | Слизень стихии «Тьма» уровня 01: спрайт на поле, в карточке и инспекции | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:slime:dark:lv01` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный слизень в BoardRenderer/MenuStyle после получения PNG |
| `slime_dark_lv02_idle` | slimes | Слизень стихии «Тьма» уровня 02: спрайт на поле, в карточке и инспекции | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:slime:dark:lv02` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный слизень в BoardRenderer/MenuStyle после получения PNG |
| `slime_dark_lv03_idle` | slimes | Слизень стихии «Тьма» уровня 03: спрайт на поле, в карточке и инспекции | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:slime:dark:lv03` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный слизень в BoardRenderer/MenuStyle после получения PNG |
| `slime_light_lv01_idle` | slimes | Слизень стихии «Свет» уровня 01: спрайт на поле, в карточке и инспекции | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:slime:light:lv01` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный слизень в BoardRenderer/MenuStyle после получения PNG |
| `slime_light_lv02_idle` | slimes | Слизень стихии «Свет» уровня 02: спрайт на поле, в карточке и инспекции | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:slime:light:lv02` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный слизень в BoardRenderer/MenuStyle после получения PNG |
| `slime_light_lv03_idle` | slimes | Слизень стихии «Свет» уровня 03: спрайт на поле, в карточке и инспекции | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:slime:light:lv03` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный слизень в BoardRenderer/MenuStyle после получения PNG |
| `flower_fire_idle` | flowers | Цветок стихии «Огонь»: спрайт на поле, в карточке и инспекции | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:flower:fire` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный цветок в BoardRenderer/MenuStyle после получения PNG |
| `flower_water_idle` | flowers | Цветок стихии «Вода»: спрайт на поле, в карточке и инспекции | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:flower:water` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный цветок в BoardRenderer/MenuStyle после получения PNG |
| `flower_lightning_idle` | flowers | Цветок стихии «Молния»: спрайт на поле, в карточке и инспекции | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:flower:electric` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный цветок в BoardRenderer/MenuStyle после получения PNG |
| `flower_nature_idle` | flowers | Цветок стихии «Природа»: спрайт на поле, в карточке и инспекции | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:flower:nature` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный цветок в BoardRenderer/MenuStyle после получения PNG |
| `flower_dark_idle` | flowers | Цветок стихии «Тьма»: спрайт на поле, в карточке и инспекции | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:flower:dark` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный цветок в BoardRenderer/MenuStyle после получения PNG |
| `flower_light_idle` | flowers | Цветок стихии «Свет»: спрайт на поле, в карточке и инспекции | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:flower:light` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный цветок в BoardRenderer/MenuStyle после получения PNG |
| `enemy_ordinary_idle` | enemies | Враг «Обычный»: спрайт на маршруте | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:enemy:ordinary` | AWAITING_EXPORT | LK-07A.3a.2/LK-10: заменить процедурного врага в BoardRenderer |
| `enemy_fast_idle` | enemies | Враг «Быстрый»: спрайт на маршруте | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:enemy:fast` | AWAITING_EXPORT | LK-07A.3a.2/LK-10: заменить процедурного врага в BoardRenderer |
| `enemy_heavy_idle` | enemies | Враг «Тяжёлый»: спрайт на маршруте | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:enemy:heavy` | AWAITING_EXPORT | LK-07A.3a.2/LK-10: заменить процедурного врага в BoardRenderer |
| `enemy_specialist_idle` | enemies | Враг «Специалист»: спрайт на маршруте | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:enemy:specialist` | AWAITING_EXPORT | LK-07A.3a.2/LK-10: заменить процедурного врага в BoardRenderer |
| `enemy_crow_idle` | enemies | Враг «Ворон»: спрайт на маршруте | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:enemy:crow` | AWAITING_EXPORT | LK-07A.3a.2/LK-10: заменить процедурного врага в BoardRenderer |
| `heart_kingdom_idle` | heart | Сердце королевства: объект у конца маршрута | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:heart:kingdom` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурное сердце в BoardRenderer |
| `terrain_grass` | terrain | Тайл травы (строительная клетка) | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:terrain:grass` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный тайл в BoardRenderer |
| `terrain_path` | terrain | Тайл дороги (маршрут врагов) | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:terrain:path` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный тайл в BoardRenderer |
| `terrain_blocked` | terrain | Тайл заблокированной клетки | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:terrain:blocked` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный тайл в BoardRenderer |
| `terrain_heart_glow` | terrain | Тайл/свечение у сердца королевства | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:heart:glow` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный тайл в BoardRenderer |
| `deco_oak_tree` | decorations | Дуб-декорация: декор карты (не влияет на правила) | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:deco:oak-tree` | AWAITING_EXPORT | LK-07A.3a.2/LK-09: декор после интеграции спрайтов; пока не рисуется |
| `deco_berry_bush` | decorations | Ягодный куст: декор карты (не влияет на правила) | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:deco:berry-bush` | AWAITING_EXPORT | LK-07A.3a.2/LK-09: декор после интеграции спрайтов; пока не рисуется |
| `deco_stone_arch` | decorations | Каменная арка: декор карты (не влияет на правила) | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:deco:stone-arch` | AWAITING_EXPORT | LK-07A.3a.2/LK-09: декор после интеграции спрайтов; пока не рисуется |
| `deco_lantern_post` | decorations | Фонарный столб: декор карты (не влияет на правила) | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:deco:lantern-post` | AWAITING_EXPORT | LK-07A.3a.2/LK-09: декор после интеграции спрайтов; пока не рисуется |
| `deco_mushroom_cluster` | decorations | Группа грибов: декор карты (не влияет на правила) | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:deco:mushroom-cluster` | AWAITING_EXPORT | LK-07A.3a.2/LK-09: декор после интеграции спрайтов; пока не рисуется |
| `projectile_fire` | projectiles | Снаряд стихии «Огонь»: спрайт в полёте | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:projectile:fire` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный снаряд в BoardRenderer |
| `projectile_water` | projectiles | Снаряд стихии «Вода»: спрайт в полёте | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:projectile:water` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный снаряд в BoardRenderer |
| `projectile_electric` | projectiles | Снаряд стихии «Молния»: спрайт в полёте | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:projectile:electric` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный снаряд в BoardRenderer |
| `projectile_nature` | projectiles | Снаряд стихии «Природа»: спрайт в полёте | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:projectile:nature` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный снаряд в BoardRenderer |
| `projectile_dark` | projectiles | Снаряд стихии «Тьма»: спрайт в полёте | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:projectile:dark` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный снаряд в BoardRenderer |
| `projectile_light` | projectiles | Снаряд стихии «Свет»: спрайт в полёте | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:projectile:light` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный снаряд в BoardRenderer |
| `vfx_impact_fire` | vfx | Вспышка попадания Огня: эффект в точке попадания/ауры | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:vfx:impact-fire` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный импульс/эффект в BoardRenderer |
| `vfx_impact_water` | vfx | Вспышка попадания Воды: эффект в точке попадания/ауры | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:vfx:impact-water` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный импульс/эффект в BoardRenderer |
| `vfx_impact_electric` | vfx | Вспышка попадания Молнии: эффект в точке попадания/ауры | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:vfx:impact-electric` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный импульс/эффект в BoardRenderer |
| `vfx_impact_nature` | vfx | Вспышка попадания Природы: эффект в точке попадания/ауры | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:vfx:impact-nature` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный импульс/эффект в BoardRenderer |
| `vfx_impact_dark` | vfx | Вспышка попадания Тьмы: эффект в точке попадания/ауры | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:vfx:impact-dark` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный импульс/эффект в BoardRenderer |
| `vfx_impact_light` | vfx | Вспышка попадания Света: эффект в точке попадания/ауры | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:vfx:impact-light` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный импульс/эффект в BoardRenderer |
| `vfx_chain` | vfx | Эффект цепной молнии: эффект в точке попадания/ауры | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:vfx:chain` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный импульс/эффект в BoardRenderer |
| `vfx_explosion` | vfx | Эффект взрыва: эффект в точке попадания/ауры | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:vfx:explosion` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный импульс/эффект в BoardRenderer |
| `vfx_resonance` | vfx | Эффект чистого резонанса: эффект в точке попадания/ауры | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:vfx:resonance` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный импульс/эффект в BoardRenderer |
| `vfx_aura_ring` | vfx | Кольцо ауры/радиуса: эффект в точке попадания/ауры | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:vfx:aura-ring` | AWAITING_EXPORT | LK-07A.3a.2: заменить процедурный импульс/эффект в BoardRenderer |
| `ui_button_primary_default` | ui | Фон основной кнопки (CTA), состояние default | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:ui:button_primary_default` | AWAITING_EXPORT | LK-07A.3a.2: ninepatch из PNG (ninepatch основной кнопки); fallback — процедурная отрисовка DesignTokens |
| `ui_button_primary_pressed` | ui | Фон основной кнопки (CTA), состояние pressed | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:ui:button_primary_pressed` | AWAITING_EXPORT | LK-07A.3a.2: ninepatch из PNG (ninepatch нажатой основной кнопки); fallback — процедурная отрисовка DesignTokens |
| `ui_button_secondary_default` | ui | Фон вторичной кнопки (Назад/Отмена/Продать), состояние default | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:ui:button_secondary_default` | AWAITING_EXPORT | LK-07A.3a.2: ninepatch из PNG (ninepatch вторичной кнопки); fallback — процедурная отрисовка DesignTokens |
| `ui_button_secondary_pressed` | ui | Фон вторичной кнопки, состояние pressed | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:ui:button_secondary_pressed` | AWAITING_EXPORT | LK-07A.3a.2: ninepatch из PNG (ninepatch нажатой вторичной кнопки); fallback — процедурная отрисовка DesignTokens |
| `ui_card_slime_default` | ui | Фон карточки слизня, обычное состояние | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:ui:card_slime_default` | AWAITING_EXPORT | LK-07A.3a.2: ninepatch из PNG (ninepatch карточки слизня); fallback — процедурная отрисовка DesignTokens |
| `ui_card_slime_selected` | ui | Фон выбранной карточки слизня (не только цветом: рамка + подпись «Выбрано») | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:ui:card_slime_selected` | AWAITING_EXPORT | LK-07A.3a.2: ninepatch из PNG (ninepatch выбранной карточки слизня); fallback — процедурная отрисовка DesignTokens |
| `ui_card_flower_default` | ui | Фон карточки цветка, обычное состояние | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:ui:card_flower_default` | AWAITING_EXPORT | LK-07A.3a.2: ninepatch из PNG (ninepatch карточки цветка); fallback — процедурная отрисовка DesignTokens |
| `ui_card_flower_selected` | ui | Фон выбранной карточки цветка | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:ui:card_flower_selected` | AWAITING_EXPORT | LK-07A.3a.2: ninepatch из PNG (ninepatch выбранной карточки цветка); fallback — процедурная отрисовка DesignTokens |
| `ui_panel_parchment` | ui | Пергаментная панель (инспекция/результаты) | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:ui:panel_parchment` | AWAITING_EXPORT | LK-07A.3a.2: ninepatch из PNG (ninepatch пергаментной панели); fallback — процедурная отрисовка DesignTokens |
| `ui_panel_wood` | ui | Тёмная деревянная панель HUD и нижней строки | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:ui:panel_wood` | AWAITING_EXPORT | LK-07A.3a.2: ninepatch из PNG (ninepatch деревянной панели); fallback — процедурная отрисовка DesignTokens |
| `ui_tab_default` | ui | Вкладка «Слизни»/«Цветы», обычное состояние (компактная компоновка) | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:ui:tab_default` | AWAITING_EXPORT | LK-07A.3a.2: ninepatch из PNG (ninepatch вкладки); fallback — процедурная отрисовка DesignTokens |
| `ui_tab_selected` | ui | Выбранная вкладка (компактная компоновка) | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:ui:tab_selected` | AWAITING_EXPORT | LK-07A.3a.2: ninepatch из PNG (ninepatch выбранной вкладки); fallback — процедурная отрисовка DesignTokens |
| `ui_cell_drag_valid` | ui | Подсветка допустимой клетки при перетаскивании/прогнозе | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:ui:cell_drag_valid` | AWAITING_EXPORT | LK-07A.3a.2: ninepatch из PNG (ninepatch-подсветка допустимой клетки); fallback — процедурная отрисовка DesignTokens |
| `ui_cell_drag_invalid` | ui | Подсветка недопустимой клетки при перетаскивании/прогнозе | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:ui:cell_drag_invalid` | AWAITING_EXPORT | LK-07A.3a.2: ninepatch из PNG (ninepatch-подсветка недопустимой клетки); fallback — процедурная отрисовка DesignTokens |
| `icon_element_fire` | icons | Иконка стихии Огонь | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:icon:element_fire` | AWAITING_EXPORT | LK-07A.3a.2: иконка из PNG (иконка стихии в карточках/инспекции); fallback — процедурная иконка |
| `icon_element_water` | icons | Иконка стихии Вода | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:icon:element_water` | AWAITING_EXPORT | LK-07A.3a.2: иконка из PNG (иконка стихии в карточках/инспекции); fallback — процедурная иконка |
| `icon_element_electric` | icons | Иконка стихии Молния | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:icon:element_electric` | AWAITING_EXPORT | LK-07A.3a.2: иконка из PNG (иконка стихии в карточках/инспекции); fallback — процедурная иконка |
| `icon_element_nature` | icons | Иконка стихии Природа | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:icon:element_nature` | AWAITING_EXPORT | LK-07A.3a.2: иконка из PNG (иконка стихии в карточках/инспекции); fallback — процедурная иконка |
| `icon_element_dark` | icons | Иконка стихии Тьма | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:icon:element_dark` | AWAITING_EXPORT | LK-07A.3a.2: иконка из PNG (иконка стихии в карточках/инспекции); fallback — процедурная иконка |
| `icon_element_light` | icons | Иконка стихии Свет | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:icon:element_light` | AWAITING_EXPORT | LK-07A.3a.2: иконка из PNG (иконка стихии в карточках/инспекции); fallback — процедурная иконка |
| `icon_heart` | icons | Иконка сердца королевства | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:icon:heart` | AWAITING_EXPORT | LK-07A.3a.2: иконка из PNG (иконка HUD/инспекции); fallback — процедурная иконка |
| `icon_mana` | icons | Иконка маны | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:icon:mana` | AWAITING_EXPORT | LK-07A.3a.2: иконка из PNG (иконка HUD/карточек); fallback — процедурная иконка |
| `icon_gold` | icons | Иконка золота | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:icon:gold` | AWAITING_EXPORT | LK-07A.3a.2: иконка из PNG (иконка HUD/результатов); fallback — процедурная иконка |
| `icon_synergy_link` | icons | Иконка активной синергии/связи | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:icon:synergy_link` | AWAITING_EXPORT | LK-07A.3a.2: иконка из PNG (иконка инспекции/прогноза); fallback — процедурная иконка |
| `icon_card_slime` | icons | Ролевая иконка карточки слизня | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:icon:card_slime` | AWAITING_EXPORT | LK-07A.3a.2: иконка из PNG (иконка карточки); fallback — процедурная иконка |
| `icon_card_flower` | icons | Ролевая иконка карточки цветка | PNG RGBA | 256×256 | [128, 218] (libGDX Y=38) | `procedural:icon:card_flower` | AWAITING_EXPORT | LK-07A.3a.2: иконка из PNG (иконка карточки); fallback — процедурная иконка |
| `font_heading_cormorant` | fonts | Заголовочный шрифт Storybook Fantasy (Cormorant Garamond SemiBold), кириллица обязательна | TTF | — | — | `assets/ui/nunito.fnt (Nunito OFL, bundled)` | PROPOSED | LK-07A.3a.2: подключить после проверки лицензии (OFL) и покрытия кириллицы; fallback — assets/ui/nunito.fnt |
| `font_body_inter` | fonts | Основной шрифт интерфейса Storybook Fantasy (Inter Regular), кириллица обязательна | TTF | — | — | `assets/ui/nunito.fnt (Nunito OFL, bundled)` | PROPOSED | LK-07A.3a.2: подключить после проверки лицензии (OFL) и покрытия кириллицы; fallback — assets/ui/nunito.fnt |

## Правила изменения статусов

1. `PROPOSED` — шрифт или ассет только предложен (например, Cormorant Garamond / Inter); файла нет.
2. `AWAITING_EXPORT` — макет/имя файла и метаданные заведены, экспорт из Figma ещё не получен.
3. `AVAILABLE` — реальный файл получен, проверен по формату/размеру/якорю и добавлен в `assets/`; до интеграции в рендер.
4. `INTEGRATED` — файл реально используется кодом (не только найден) и это подтверждено smoke-кадром.
5. `VERIFIED` / `ACCEPTED` — только после проверок и приёмки владельцем; в `.3a.1` не выставляются.

Любой пропуск статуса запрещён; запись без реального файла не может быть выше `AWAITING_EXPORT`/`PROPOSED`.
