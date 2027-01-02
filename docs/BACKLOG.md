# BACKLOG — критерии приёмки
Статусы: PLANNED, IN_PROGRESS, BLOCKED, IMPLEMENTED_UNVERIFIED, VERIFIED, ACCEPTED. VERIFIED требует фактических проверок, ACCEPTED — принятие владельцем. Текущее состояние в PROGRESS; ниже задачи не считаются выполненными автоматически.

| ID | Приоритет | Критерии |
|---|---|---|
| LK-00 | P0 | Репозиторий, аудит с ограничениями, GDD, архитектура, roadmap, правила агентов, подтверждение выбранных инструментов на LK-01 |
| LK-01 | P0 | Официальный wrapper, Java compile/test, desktop запуск, Android debug APK и запуск на устройстве, landscape, кириллица, переходы, resize, offline; сверка с GDX-Liftoff |
| LK-02 | P0 | Grid разных размеров, маршрут смежный и в границах, квадратные клетки, запрет дороги/занятой клетки, корректный touch и перемещение по пути |
| LK-03 | P0 | 3 волны одного уровня, выбор целей, враги, снаряды/HP, 4 роли, мана, pause/×2, victory/defeat, повтор; фиксированный шаг и воспроизводимый тест |
| LK-04 | P0 | 6 пар работают на боевой модели, ауры диагональные, разрешение конфликтов независимо от порядка, secondary effects bounded, понятная индикация, тест каждой пары |
| LK-05 | P0 | Save version, backup, повреждение primary, no negative balance, повтор receipt не выдаёт награду, рестарт посреди боя не фармит, миграция fixtures |
| LK-06 | P0 | Выбор уровня, гарантированное открытие, коллекция, улучшение, упрощённый инкубатор, замкнутый цикл, сохранение прогресса, повтор уровня |
| LK-07 | P0 | Endless масштабирование без overflow, рекорд; генератор с seed, проверка связности и границ, ограничение попыток, fallback, серия seed-тестов |
| LK-07A.1 | P0 | Независимые карточки, адаптивная панель, прогноз без списания, явное подтверждение; неизменные шесть пар. |
| LK-07A.2–4 | P1 | Копии и локальные уровни, расширение матрицы, комбинации, обучение и баланс: см. корневой LK07A-Implementation-Plan.md. |
| LK-08 | P0 | Legacy 3 ветви, подтверждение/прозрачный сброс, офлайн лимит 8ч/откат времени/двойной сбор, 6 артефактов (3 только по отдельно согласованному аварийному минимуму) с тактическими эффектами; простая лаборатория |
| LK-09 | P0/P1 | Русские тексты, safe areas, тач, единая палитра, отображение аур, нет мёртвых кнопок, лицензии, меню/панели всех P0 функций |
| LK-10 | P0/P1 | 8 уровней (6 только по отдельно согласованному аварийному минимуму), 2 региона, финальный босс, 6 слизней/цветов, 4 врага, 6 синергий; обучение, баланс; полное прохождение и реальный Android |
| LK-11 | P0 | Подписанный AAB (ключ вне Git), APK, ABI и 16KB, target API, offline, листинг/декларации, тестирование; публикация отдельно |
| LK-12 | P0 | Доклад, пояснительная записка, UML, схемы, видео, демонстрация, ответы; владелец объясняет ключевые алгоритмы |
| LK-13 | P0 | Исправление критических проблем и повтор релевантной регрессии |

P1: 8–12+ уровней, дополнительные артефакты, анимации/звук, 12–15 синергий. P2: эволюция, многослойные ауры, индивидуальная экипировка, новые регионы. Не расширять P1 до прохождения G3.

## Следующее задание LK-01 (D6 ACCEPTED)
Сверить текущий каркас с GDX-Liftoff, установить/проверить JDK 17 и SDK36, сгенерировать wrapper, добавить кириллический шрифт с лицензией, минимальное меню и возврат, собрать и проверить на устройстве. Не начинать боевой движок. Записать точные версии, команды, exit codes, APK path, device/OS, коммит; если устройство недоступно — BLOCKED для device gate.

### G0 — доказательства (20.12.2026)
LK-01: wrapper, compile/test, desktop GL/touch/resize smoke, debug APK — PASS в CI 50613364456; проверка реального Android, вырезов/системных панелей, offline и lifecycle на устройстве — BLOCKED до ручного теста. Статус IN_PROGRESS; детали PROGRESS.

### LK-02 — подготовка (20.12.2026)
LK-01 accepted by owner after APK. LK-02 model/route/UI coded; 28 local JVM tests PASS; CI and owner device QA pending. No merge; no actual waves until LK-03.

- Final LK-02 code 807f3a2…: CI 50615739501 green; compile/tests 28/28, desktop GL/input/resize, debug APK. Android device and owner acceptance pending; LK-03 not started.

### LK-03 — боевой цикл (20.12.2026)
LK-02 accepted by owner; LK-03 implementation in progress, pending CI and device acceptance. Regression requirement: no free relocation after starting wave 1. Initial two synergy effects wired; remaining four effects belong to LK-04.

- Final LK-03 source be503549… CI 50622923812 green; 34/34 tests, actual desktop 3-wave victory and retry; APK signed debug and verified; owner Android gate pending.

### LK-04 — цветочные синергии
6 эффектов реализованы, 6 пар в JSON; 8-соседняя аура, конфликт priority/distance/row/col/ruleId, preview без мутаций, secondary без рекурсии, heal cap и условный gold cap. Тестовый сад без постоянных наград. Владелец разрешил продолжить LK-03; Android QA LK-04 pending.

- Final LK-04 source 9bae64ff… CI 50645676903 passed, 43/43 JVM, full 3-wave campaign + test garden, all six effects triggered, APK v2/zipalign verified. Device owner gate pending.

### LK-05 — профиль
19 новых JVM тестов PASS локально. Save v1 с checksum, миграция fixture, восстановление, atomic receipt, первый и повторный clear, cold abandon, caps, stale revision, fault injection. Desktop/Android CI pending; owner gate pending. Коллекция/улучшения/уровни/инкубатор остаются LK-06.

- LK-05 tested commit 706bad8… CI 50650708905 SUCCESS, 62/62 tests, desktop full campaign first/repeat and lab, reload, backup recovery and reset, Android APK verified. VERIFIED automated; owner device gate pending.

### LK-06
Карта 5 уровней, гарантированные открытия, коллекция, upgrade/purchase/incubate/craft and consumable command, rank damage, actual 5-level win through pure engine, receipt for every level. 71 local JVM incl 10 new. CI/desktop/device pending. L6–L8/L10 and legacy/idle/artifact/etc remain roadmap.

- LK-06 final source 7c86b3c1… CI 50653163669 SUCCESS, 72/72 JVM, five-level simulated campaign, actual desktop map/collection/upgrade and advanced workshop fixture, APK signed with stable dev key outside Git (verified). VERIFIED automated; Android and owner QA pending.

### LK-07
- Implemented: shared battle model, capped lazy Endless, seeded route/waves and fallback, L6, mode selection/locks, confirmed finish, atomic record and reward, repeat seed. Local 77 JVM PASS; final CI 50678671679 SUCCESS, 78/78 JVM, 51 screenshots, actual Endless and challenge gameplay, stable dev signing verified. Device gate remains, balance provisional.


### LK-07A — ELEMENTAL EVOLUTION (исследование, ветка research/elemental-evolution)
- Подготовлено исследование и дизайн-предложение расширения матрицы стихий: `research/synergies/` + `ELEMENTAL-*.md` + `REVIEW-RESULTS.md`. Код, `assets/` и профиль не менялись; LK-07A.2–.4 не начаты.
- Артефакты: 60 игр, 24 глубоких разбора, 113 источников (A 18 / B 62 / C 33; 10 weak, 1 unusable, S057 вне темы), 10 моделей (рекомендация M2 = 4,20), матрица 36 клеток (18+12+6; 6 legacy без изменений), аналитика D-уровня (валидатор 36/36; max пара 48,0; ступень 2 слабее родителей 0,29–0,76), офлайн-прототип `research/synergies/prototypes/elemental-lab.html` (11/11 Node-тестов; smoke-тест в DOM-заглушке и headless Chrome desktop — OK; на реальном Android/тач-устройстве не проверялся). «Дерево стихий в Magica.io» не подтверждено.
- Ожидает решения владельца по 8 вопросам (`ELEMENTAL-ROADMAP.md` §3): состав матрицы, правило 2 аур, объём MVP (15–24 ч) / RECOMMENDED (21–33 ч) / EXTENDED, числа, ступень 2, ступень 3, рекорды, тестовые группы LK-07A.4. ACCEPTED не выставлен.


## 22.12.2026 — ELEMENTAL EVOLUTION: решение владельца принято (`RESEARCH_ACCEPTED_WITH_REVISIONS`)
- Решения D29–D40 (`docs/DECISIONS.md`): матрица 36 клеток (18+12+6), 6 legacy без изменений, 9 новых сочетаний — на семантическую переработку; M2 (2 слота, группы, конфигурируемые приоритеты 20/10/5/0, показ потерь и причин); объём RECOMMENDED; коэффициенты — гипотезы с обязательными реальными симуляциями; ступень 2 — экспериментально по 4 моделям (A/B/C/D, приоритет C); ступень 3 — `EXTENDED_ONLY` после G3; рекорды по `ruleSetId`; волны/тестовые группы по измерениям; Гримуар стихий после прототипа.
- Срезы: LK-07A.2 → LK-07A.3a (24 клетки) → LK-07A.3b (36) → LK-07A.3c (ступень 2) → LK-07A.3d (Гримуар) → LK-07A.4. Пересчитанная оценка: 68–108 ч дополнительно к LK-07A.1 (диапазон, не гарантия). Ветка `feature/lk-07a-elemental-evolution` от `bcf203e`.
- Точечное дополнительное исследование (Magica.io, Magic Survival, Element TD 2, GemCraft, Noita, Magicka, Spell Disk и др.) и независимая критика другими моделями пока не выполнены: доступна только DeepSeek V4.1 Flash через opencode. Запланированы в .3a–.3c. Публикация/merge не выполнялись; проверка загруженных сторонних материалов перед публикацией — отдельный пункт D40.

## 22.12.2026 — LK-07A.2 реализован (0.9.0-dev, ветка `feature/lk-07a-elemental-evolution`)
- Копия того же слизня на занятой клетке улучшает его на месте до локального ур. 3 (множители 1,0 / 1,65 / 2,25) за полную цену копии; один стабильный ID, суммарно оплаченная мана, возврат 100% до первой волны и floor(50%) после; другой тип, цветок, макс. уровень и нехватка маны отклоняются; двойное подтверждение/устаревший прогноз не списывают ману. Ранг профиля и синергии v1 не изменены, профиль/сейвы совместимы.
- Проверки локально: 96/96 JVM (10 suite), desktop GL smoke PASS (58 PNG, включая прогноз/подтверждение/уровни/макс. уровень/инспекцию/суммарную продажу), Android debug APK 0.9.0-dev/code9 собран (v2/zipalign PASS). CI/физический Android не запускались; APK подписан локальным ephemeral debug-ключом, для обновления поверх 0.8.1-dev нужна переподпись stable dev-ключом. ACCEPTED не выставлен до ручной проверки APK владельцем. Подробности — `docs/PROGRESS.md`.

## 23.12.2026 — LK-07A.3a (0.10.0-dev): `ACCEPTED` владельцем (23.12.2026)

Владелец протестировал APK `LazyKingdoms-0.10.0-dev.apk` и подтвердил основные механики; этап переведён в `ACCEPTED`. Матрица устройств, FPS/память и отдельные Android edge cases по-прежнему не заявляются проверенными. Открытые направления перенесены в LK-07A.3a.1 и далее.

| Направление | Статус | Что сделано / что осталось |
|---|---|---|
| Два касания + удержание (P0, D41–D43) | TESTED (JVM + GL smoke); device/owner pending | Подтверждение удалено; карточка → валидный `touchUp` сразу размещает/сливает; пересадка завершается `touchUp`; удержание 280 мс (120–800) — необязательный прогноз с призраком, радиусом, связями, уровнем, ценой, маной, уроном; drag обновляет; отмена вне поля/свайп/Back/мультикасание/пауза/resize/смена карточки; тап по защитнику — инспекция; массового режима нет. Прогноз = факт; `Quote` пересчитывается перед фиксацией; устаревший/повторный `touchUp` отклоняются. 26 тестов `PlacementInputTest`, обновлённые `PreparationBoardTest` (25), smoke. |
| Реальный полёт снарядов (P0, D44–D45) | TESTED (JVM + GL smoke); device/owner pending | Чистый Java `Projectile`; фиксированный тик; скорости 9/8/7/15/13/6; урон/смерть/награда/эффекты только в `impact()`; потеря цели/lifetime 90 тиков — без перенацеливания; лимиты 240/64; `IGNITE`/`CHAIN`/`CRITICAL`/`EXPLOSION`/`VAMPIRISM`/`GOLD_VEIN` синхронизированы с попаданием/фактическим уроном/добиванием; `ON_*` точки зарезервированы; `instantDamage` только для baseline A. 21 тест `ProjectileCombatTest`, smoke-кадры 30–36. |
| M2-резолвер и 24 клетки (P1, D46) | TESTED (JVM); формы `.3b` — PROPOSED | 2 ауры, 8 соседей, приоритеты 20/10/5/0, уникальный `effectId`, `secondary` исключает chain+explosion, `CAP_REACHED`/`DUPLICATE_EFFECT`/`GROUP_CONFLICT`/`NO_RECIPE`, резервы после удаления, независимость от порядка, кэш ревизий; `synergies-v2.json` — 24 tier-0 правила; 12 форм + 9 переработок — `PROPOSED` в `deferredForms`. 7 тестов `SynergyMatrixTest`, 10 `SynergiesTest`, 5 `ProposalValidationTest`. |
| UI/инспекция/feedback (D47) | TESTED (JVM + GL smoke) | Кнопка подтверждения удалена, освободившееся место — характеристики/цена/урон/уровень/синергии/подсказка; инспекция с фактическим уроном, скоростью, радиусом, связями, возвратом, пересадкой; feedback 220/90 мс без блокировки ввода; «Меньше анимаций» (в сессии); без постоянных линий связей в бою. |
| Стабильная подпись и артефакты (D49) | VERIFIED локально | APK 0.10.0-dev/code10, SHA-256 `04df158b…`, cert `4f31560a…`, apksigner v2/v3, zipalign PASS. QA/Balance zip — в `artifacts/`. Ключи/пароли не в репозитории. |
| Балансовый харнесс A/B/C/D (D48) | LOCAL_SIMULATION | 4 baseline × 28 сценариев, детерминированно (одинаковые SHA-256 двух прогонов), коэффициенты не менялись; отчёт `docs/COMBAT-BALANCE-REPORT.md`. |
| Тесты | PASS локально | 155/155 JVM (14 suite, 0 failures/errors), desktop GL smoke PASS, 99 PNG. CI не запускался. |
| Что осталось | — | Ручная приёмка владельцем на реальном Android-устройстве (тач, safe area, FPS/память), CI/PR/push, `.3b` формы, `.3c` ступень 2, `.3d` Гримуар, `LK-07A.4` плейтест/тюнинг (Тьма, быстрые враги у выхода, overkill залпов, вампиризм/жила у бота), `ruleSetId`-рекорды, сохранение reduced-motion в профиль, обобщённый hook-API. |

## 24.12.2026 — LK-07A.3a.1 (0.11.0-dev): `VERIFIED` локально, ручная приёмка владельцем ожидается

| Направление | Статус | Что сделано / что осталось |
|---|---|---|
| Прямое перетаскивание (D50–D51) | VERIFIED (JVM + GL smoke); device/owner pending | Drag поставленных слизней/цветков в `PREP` до первой волны; поднятый спрайт/тень/контур, призрак, валидная/невалидная подсветка, проекция связей и потерянных связей, прогноз = факт; отпускание на origin/вне поля/невалидной клетке/Back/второй pointer/`touchCancelled`/pause/resize — атомарная отмена без списания, потери, дублирования, смены уровня/порядка; drag-to-merge/swap запрещены; после первой волны drag, как и «Пересадить», недоступен; все касательные сценарии `.3a` сохранены. `PlacementDragTest` 18, smoke 209–233, `docs/DRAG-AND-DROP.md`. |
| Storybook Fantasy: визуальный фундамент (D52) | VERIFIED (JVM + GL smoke) | `DesignTokens`, `MenuStyle` (панели/CTA/вторичные, карточки primary/selected/disabled с подписями «Выбрано · N», «Закрыт», «- N», «После волны», альфа иконки), `BoardRenderer` (тени/контур/подсветка/призрак/проекция), `BattleLayout` (`BattleLayoutTest` 4), инспекция/перенос строк, `docs/ART-DIRECTION.md`, `docs/UI-UX-AUDIT.md`, `docs/DESIGN_SYSTEM.md`. |
| Реестр ассетов и fallback (D53) | VERIFIED (JVM + GL smoke); реальные PNG/TTF не получены | `assets/content/asset-registry.json` (83 записи, schemaVersion 1), `AssetRegistry` (`AssetRegistryTest` 6), `MenuStyle.assetStatus()` («PNG: 0 / 83 (реестр v1)»), `docs/ASSET-PIPELINE.md`, `docs/ASSET-REGISTRY.md`, отдельная инструкция `docs/FIGMA-IMPORT.md`. Статусы: 81 `AWAITING_EXPORT`, 2 `PROPOSED`; ни одной `AVAILABLE`/`INTEGRATED`/`VERIFIED`/`ACCEPTED`. |
| Reduced-motion в профиль (D54) | VERIFIED (JVM + GL smoke) | `Profile.reducedMotion`, `settings.reducedMotion` только при `true`, совместимость старых профилей, `ProfileService.setReducedMotion`, синхронизация `Motion` в `LazyKingdomsGame`, ошибка сохранения в `FoundationScreen`; `ProfilePersistenceTest` 21 (+2). |
| Скрипт подписи (D55) | VERIFIED (probe, neg/pos); `.sh` не запускался | `sign-dev-apk.ps1`/`.sh`: поиск JDK ≥ 17, probe `apksigner --version`, v2/v3, SHA-256 сертификата, zipalign, `apkanalyzer` package/version, запрет перезаписи, пароль не печатается; отрицательный тест с Java 8 — понятная ошибка и exit 1; положительный probe с JDK 17 — exit 0. |
| Сборка и свидетельства (D56) | VERIFIED локально; owner pending | `0.11.0-dev`/`versionCode 11`; `LazyKingdoms-0.11.0-dev.apk` (stable dev cert `4f31560a…`, v2/v3, zipalign) + `LazyKingdoms-0.11.0-dev-QA.zip`; `evidence/lk07a3a1/` (20 PNG, smoke-лог, 17 XML, `apk-verify.txt`, README). Старые артефакты не перезаписаны. |
| Тесты | PASS локально | 185/185 JVM (17 suite, 0 failures/errors), desktop GL smoke PASS (2m 18s, `SMOKE_EXIT=0`), Android `assembleDebug` PASS. CI не запускался. |
| Следующее (не сделано) | — | Ручная приёмка владельцем на Android (тач, safe area, FPS/память); `.3a.2` Storybook Fantasy Asset Integration после реального экспорта PNG/TTF из Figma (не блокирует механики); `.3b` 12 форм ступени 1 и все 36 клеток; `.3c` ступень 2; `.3d` Гримуар; `LK-07A.4` плейтест/тюнинг/обучение/`ruleSetId`-рекорды; CI/PR/push; исследование референсов фазы 1 (источники недоступны/не проверялись). |

## V4-03B · 27.12.2026

| Задача | Критерий завершения |
|---|---|
| A05, A06 | Покупка касанием или переносом с панели ровно один раз. Ни установленный слайм, ни цветок не перемещаются на пустое место. Продажа не возвращает полную цену. |
| A07, A31 | Два равных экземпляра сливаются в клетке назначения, сохраняя её ID. Ранг и PREP проверяются перед расходом. Проверить двойное касание, устаревший прогноз, возврат, дорогу и паузу. |
| A09, A10, A30 | Видеопроверка на Android при ×1 и ×2. Сравнить отрисовку выстрела и попадания, одно и два кольца, отсутствие дуги и колец у цветов. |
| A03 · частично | Неизменяемый отряд 6+3, лимит цветов, закрытые виды, выбор в трёх режимах, отмена без расхода эликсира и сохранение состава при повторе реализованы. Постоянные пресеты и ручная приёмка Android остаются открытыми. |

## V4-03C · 27.12.2026

| Задача | Состояние / остаток |
|---|---|
| A08 · несколько входов | VERIFIED (236 JVM, desktop/Art smoke, APK). Реализованы 1–3 заданных маршрута, общая цель, одновременные группы, выбор цели по оставшемуся расстоянию, общий лимит врагов, отображение входов и тестовая карта. Проверка баланса, включение в кампанию и ручной Android остаются открытыми. |
| V4-03D · боссы | VERIFIED (246 JVM, desktop/Art smoke, APK). Первый босс GD-14: защитная и открытая фазы, урон по текущей фазе, щит/ядро и таймер, отдельный тестовый уровень. Баланс, ручной Android, региональные боссы и включение в кампанию остаются открытыми. |
| V4-04 · виды и развитие | VERIFIED (254 JVM, FoundationSmoke, ArtSmoke, APK). 12 слаймов, 5 редкостей, получение за победы, отдельное развитие, выбор 6+3. Открыты проверка на Android, баланс и финальные облики. |
| V4-05 · магазин коконов | VERIFIED. 3 кокона, шансы видов и редкостей, запас, слот, таймер, биомасса, проверка миграции и повторных команд. Остались устройство и баланс. |
| V4-06 · лаборатория | VERIFIED. Компост, эссенция, 3 эликсира и рецепт Наследия, офлайн и однократная выдача. 265 JVM, desktop smoke и APK. Открыты устройство, баланс и разблокировка через дерево V4-08. |
| V4-07 · кампания | VERIFIED. 12 уровней, два региона и два босса, звёзды и Бесконечный сад. Открыты устройство и баланс. |
| V4-08 · Наследие | VERIFIED. 15 узлов, Резонанс, перерождение, четыре эпохи. Проверить баланс, устройство и необходимость дополнительных ячеек. |
| V4-09 · хаб | VERIFIED. Хаб, урок, 6 заданий, справочник, доход в фоне и восстановление. 282 JVM, desktop smoke, APK. |
| ALPHA · проверка | 288 JVM и desktop до осени пройдены. Проверить v18 на Android. |
| V4-10 · темп | 0.19.0-dev: ACCEPTED владельцем; 293 JVM, desktop/Art smoke, APK; PR #10 merged. [Отчёт](V4_10_BALANCE.md) |
| V4-10A · пилот | 0.20.0-dev: ACCEPTED владельцем, три пилота, 295 JVM, desktop/Art smoke, APK, критерий 3/3; PR #11 merged. [Отчёт](V4_10A_PILOT.md) |
| V4-10B · сохранения | 0.21.0-dev: ACCEPTED владельцем, 302/302 JVM в CI, 7/7 с условным уровнем 13, FoundationSmoke, ArtSmoke, APK. [Отчёт](V4_10B_SAVES.md); PR #12 merged. |

| V4-11A · кампания | 0.22.0-dev: VERIFIED. 18 карт, 3 региона, 3 босса; 307/307 JVM локально, 72/72 сквозные победы, 25 волн Endless. [Отчёт](V4_11A_CAMPAIGN.md); hosted CI PASS, физическая приёмка открыта. |
| V4-11B · оформление | 0.23.0-dev, [Storybook](V4_11B_STORYBOOK.md). CI PASS. Проверить на устройстве звук, фон, плавность и читаемость. |
| V4-12A · тактика | 0.24.0-dev VERIFIED в CI. [Проверки](V4_12A_TACTICS.md). Открыта приёмка на Android. |
| V4-12B · формы и разгон | 0.24.1-dev. [Локальная проверка](V4_12B_FORMS.md), CI и приёмка Android открыты. |
| V4-12C · экономика | 0.24.2-dev VERIFIED в CI. [Проверки](V4_12C_ECONOMY.md). Открыта проверка на Android. |
| V4-12C-Art · стартовая пара | 0.24.3-dev ACCEPTED владельцем по графике и роадмапу. Огневик и цветок природы в Story. На Android проверить касание, перенос, две связи, формы I–III, атаку и уменьшение движения. |
| V4-12D · первый бой | 0.24.4-dev. Подсказки по доступной расстановке, награда за первое задание, враг и вход последнего прорыва. Проверить пропуск, возврат и повтор на Android. |
| V4-12E · управление боем | 0.24.5-dev VERIFIED в CI. На Android проверить точность выбора, стоимость, отмену, угрозы, задержку звука. В компактном Lab сократить диагностическую строку эффектов на боссе. |
| V4-12F · художественная доводка | 0.24.6-dev VERIFIED в CI. Проверить на Android нижнюю панель при семи кнопках, шансы в магазине, отряд, плотные волны, эффекты слияния и смены эпохи, звук после сворачивания. Убрать Lab в релизном варианте. |
| V4-12G · сквозная проверка | [Модель проверена](V4_12G_REPLAY.md). Шесть кругов на каждом из пяти профилей. Полевой тест возвращаемости открыт. |
| V4-12H · парные заказы | [Реализовано, нужна ручная проверка](V4_12H_ORDERS.md). Проверить понимание щита без подсказки, смену состава и самостоятельный переход к новой дороге. Риски — узкий выбор на Хранителе, 126/1 296 универсальных пар с потерями на X, исчерпание трёх наград. |
| V4-12I · благословения | Сравнить покупки, экономику круга, альтернативные старты и IV-13. |
| V4-12J · Бесконечный сад | Выбор угрозы и добровольное продолжение после 20-й волны. |
| V4-12K · книга мастерства | Рекорды и развитие рощи после полного Дуба. Проверить возврат без награды за вход. |
