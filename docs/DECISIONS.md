# DECISIONS — журнал решений
| ID | Статус | Решение и причина |
|---|---|---|
| D01 | ACCEPTED (требования) | Новая самостоятельная Java/libGDX реализация; старый Unity Git не менять |
| D02 | ACCEPTED (требования) | Android, landscape, русский, offline, без монетизации и сети |
| D03 | ACCEPTED (требования) | Клетки вокруг фиксированной дороги; разные карты, общая симуляция |
| D04 | PROPOSED | Один эффект ауры; priority/distance/row/col/id. Расширяемый registry, не стек в P0 |
| D05 | PROPOSED | Шесть цветов вместо четырёх, чтобы сохранить шесть оригинальных направленных пар |
| D06 | PROPOSED | 8 уровней и 6 артефактов цель; 6/3 аварийный минимум, приоритет законченного цикла |
| D07 | PROPOSED | Мана/золото/биомасса/семена, упрощённая лаборатория; никаких премиальных валют |
| D08 | PROPOSED | Вампиризм лечит Сердце с лимитом (если защитники не получают урон) |
| D09 | PROPOSED | JDK17, libGDX 1.14.2, AGP8.11.0, Gradle8.13, API36, min26; подтвердить на сборке |
| D10 | PROPOSED | Fixed tick 30Hz; deterministic order, RNG seed; тесты на разном render FPS |
| D11 | PROPOSED | JSON version + backup, награда и receipt в одном сохранении; незавершённый бой можно сбросить |
| D12 | PROPOSED | Legacy сохраняет открытые виды и рекорды, сбрасывает уровни/кампанию/ресурсы; уточнить баланс |
| D13 | PROPOSED | Резерв 12 часов; первый APK на LK-01, GDX-Liftoff reference, ручной исходный каркас до локальной проверки |
| D14 | FACT | Новый репозиторий публичный; не публиковать приватный исходный код/личные сведения, не менять видимость без разрешения |
| D15 | OPEN | Google Play Console, владелец/верификация/тестировщики; требования преподавателя/Box2D |
| D16 | PROPOSED | applicationId com.niqzaz.lazykingdoms, подтвердить до первой публикации |

Каждое существенное изменение: дата, ID, альтернативы, причина, последствия, статус. Не менять фундаментальные продуктовые решения молча.

## 20.12.2026 — утверждение 0.2
D17–D28 уточняют исторические D01–D16; при конфликте действует версия 0.2. D09 и D16 подтверждать сборкой/релизом.

| ID | Статус | Решение |
|---|---|---|
| D17 | ACCEPTED | Work in niQzaz/LazyKingdomsJava; Unity repo untouched. |
| D18 | ACCEPTED | First release includes all earlier planned 4 currencies, campaign, Endless, seeded challenges, Legacy, workshop/idle etc. Stage/UX consolidation; do not defer these out of release. |
| D19 | ACCEPTED | Main difference = directed elemental slime+flower synergy; one active effect, six pairs mandatory, progressively teach. Existing GDD compatible. |
| D20 | ACCEPTED | All owned types reusable; mana paid per placement in PREP only; free relocation + full pre-wave / half between-wave sell; no direct battle gold. Guaranteed type unlock, optional purchase/crafting. |
| D21 | ACCEPTED | 4 resources contextual, full sources/sinks in BALANCE; campaign first/repeat/defeat rules, incubator earned gold and explicit odds, no mandatory grinding. |
| D22 | ACCEPTED | 3 main destinations plus continue, progressive release of workshop and modes; no separate menu for each currency. |
| D23 | ACCEPTED | 8×4 first map; 48dp actual touch targets; UI fits landscape. Palette herbarium B. |
| D24 | ACCEPTED | Save activeRun monotonic ID, no unfinished combat resume on cold start; exact Legacy retained artifact unlocks, epoch and reset rules. Third Legacy branch Heart HP (instead of intra-run artifact switching). |
| D25 | ACCEPTED | Existing technical/roadmap IDs retained; current D0–D6 gate then LK-01; no parallel codebase. |
| D26 | ACCEPTED | Владелец разрешил обновить документацию 0.2 в отдельной ветке публичного Java Git. Unity не изменять. |
| D27 | OPEN | Real deadline/velocity and teacher requirements (Box2D?), device access; validate 120h estimate after G1. |
| D28 | ACCEPTED | 20.12.2026 — принят пакет 0.2, разрешён LK-01. Численные tunables уточняются по тестам. |

## LK-03 — ограничение перестройки и проверенные принципы TD (решение владельца 20.12.2026)
Бесплатная пересадка только до первой волны. Далее между волнами продажа за floor(50% фактически уплаченной маны) и новая покупка; во время боя/паузы любые правки заблокированы. Это исключает перенос одного защитника по маршруту ради повторного урона. Проверяемые ориентиры жанра: Kingdom Rush — подготовка и ручной запуск волны, Plants vs. Zombies — видимый прогресс волн и цена ошибок в расстановке, Bloons TD 6 — остановка между раундами и управление темпом. Используем принципы, не копируем карты, изображения, интерфейс или персонажей. Исходные цены, условия волн и 4 валюты сохраняются.

Источники ориентиров: [Plants vs. Zombies — EA manual](https://akamai.cdn.ea.com/eadownloads/u/f/manuals/GAME-PVZ/en_US_readme.html), [Kingdom Rush — Level Winner guide](https://www.levelwinner.com/kingdom-rush-beginners-guide-tips-tricks-strategies-to-vanquish-the-evil-forces/), [Bloons TD 6 — Steam community discussion](https://steamcommunity.com/app/960090/discussions/0/3464983493945419608/). Последние два — руководство и обсуждение игроков, не официальные спецификации. Ограничение пересадки в LazyKingdoms — самостоятельное балансное решение.

## LK-04 — ауры и тестовый сад
Системы поддержки и размещения рядом с башнями проверены как принципы дизайна по [BTD6 Monkey Village range buff](https://teemo.dev/game-design/bloons-td-6/wiki/buffs/monkey-village-range-buff/) (неофициальная справка: один баф не складывается, иконка показывает эффект), [Element TD 2](https://store.steampowered.com/app/1018830/Element_TD_2_Tower_Defense/) (описание разработчика: элементные комбинации, выбор под волну). Сохраняем оригинальный рецепт слизень+цветок и существующие параметры. Одна аура на слизня, цветок может поддержать несколько; линии связи и подписи. Метр исцеления общий для сердца, максимум 1 заряд, не копится при полном HP, сброс в начале волны, интервал 90 ticks между фактическими лечениями, максимум 3 HP/волна. Жила даёт условный бонус только за первичное добивание и при победе, cap50; никакого кошелька или выдачи в dev. Тестовый сад — временный dev fixture, не четвёртый релизный режим, не даёт открытий и не заменяет будущую лабораторию. В UI электрическая стихия сокращена до «Молния» ради читаемости.

- LK-06: contextual currency display; gold at home/collection/map, biomass in workshop, mana in battle, wisdom seeds with explicit Legacy lock in development. Five authored levels to reach Endless unlock at LK-07; final 3 levels + boss LK-10. Approved test-signing continuity: local re-sign of CI APK with private dev-only key backup outside Git; no release signing.

- LK-07: L6 authored as the challenge unlock gate (no additional defender pair); Endless selects previously cleared maps. Seed generator v1 accepts 0..999999999; key v1_seed_N. Challenge record = remaining heart on victory, best per code; cap 256, weakest then lexical record evicted only if new score is at least that score. Gold vein retained as capped victory/voluntary-finish bonus; no bonus on defeat; base Endless payout follows ECO-03. Profile schema stays v1. Difficulty curve provisional.


## 21.12.2026 — LK-07A
Владелец принял интерактивный вариант B. Сохранён корневой пакет LK07A; внедрение по четырём срезам перед LK-08. .1 сохраняет цены и шесть исходных пар; локальные уровни и расширенная матрица не включены. Отдельная ветка feature/lk-07a-combat, без merge.
