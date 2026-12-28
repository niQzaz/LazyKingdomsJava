# ROADMAP — единый план LK-00..13
20.12.2026 | ACCEPTED SPECIFICATION 0.2 | Утверждено владельцем. Реализацию и проверку см. PROGRESS; численные значения — гипотезы для playtest.

Time: original 120h / 30 days * 4h (108+12 reserve), estimated not guaranteed; confirm date and available time. Full scope remains Must, no silent removal. Freeze scope, reduce duplicate screens/content/complex implementations; if G1 slips, ask owner for adjustment. Use one runnable vertical slice early. Grade/course requests and device criteria important; release separately from store approval. 
| Existing ID | Time h | Dependencies | Exit criterion / evidence |
|---|---:|---|---|
| LK-00 | 3 | — | Audit/D0..D6 accepted; docs integration in approved separate branch |
| LK-01 | 5 | LK-00 / D6 | official wrapper; version/compile tests; desktop launch and device APK, Russian menu Back/safe areas; explain Game/Screen |
| LK-02 | 6 | 01 | 8×4 grid and route, stable world input; placement/atomic mana/selection; tests GD-03..07 |
| LK-03 | 10 | 02 | 3 waves, 2 basic slimes/flowers, basic enemy roles, pause/×2/results/retry; first complete run + repeat; test fixed tick. G1 |
| LK-04 | 12 | 03 | 6 synergy effects integrated progressively, preview/range; all tests GD-13 |
| LK-05 | 10 | 03 | profile, atomic save/backup, money/reward receipts, migration/corrupt recovery; no farm-abort |
| LK-06 | 12 | 04,05 | campaign map, unlocks, upgrades/collection+incubator purchase transactions; first full persistent flow G2 |
| LK-07 | 8 | 04,06 | Endless + seeded challenges on same model, max caps, seed/fallback smoke; tests 1000 seeds |
| LK-07A.1 | 8–12h | 07 | Independent defender cards, compact tabs, preview and explicit confirm; preserve six recipes |
| LK-07A.2 | 5–8h | 07A.1 + approval | Merge copies, local ranks, refund |
| LK-07A.3 | 8–13h | 07A.2 + matrix approval | Multi-directional synergies and combined effects |
| LK-07A.4 | 6–10h | 07A.3 | Intro, balance and regression |
| LK-08 | 10 | 05,07 | 4 wallets complete, Legacy 3 branches, idle 8h, 6 artifacts + laboratory/1 elixir, reset/receipt integration G3 |
| LK-09 | 10 | 01..08 | consistent UI, all real controls, original art + licenses, mobile legibility, feedback/audio |
| LK-10 | 10 | 09 | 8 levels/2 regions/boss/6+6 types/4 enemies, gradual unlock & full onboarding, playtest, physical device G4 |
| LK-11 | 6 | 10 | actual APK/AAB and device matrix, signed release if authorized, 16KB/ABI/SDK validation; store separate |
| LK-12 | 6 | 10,11 | documentation/defense, actual code UML, slides/video, user explains mechanics and tests |
| LK-13 | 12 | as needed | only critical fixes/regression, no new features |
Total original 120h (sum verify). D0..D6 project review produced specification; actual time of prior initialization unknown. Capacity reassess after LK-01+03. if estimate exceeds availability ask owner, not assume.
 
## Prioritization within full scope
**Must:** all advertised modes and currencies, working campaign with final boss, 6 pairs, clear purchases/placement and all screens, save, offline lifecycle, APK/device acceptance. All old target counts retained. 
**Should:** 60 FPS target, 2D original art polished, tutorial usability, 6 meaningful artifact effects, difficulty tuning; all essential controls still Must. 
**Could/after release:** more regions/12+ levels, new enemy/synergy types, evolution, intricate gear, many laboratory recipes, extra cosmetics and analytics. **Not now:** ads, network, IAP, multiplayer.
 
## Controls
One branch per stage; never force-push/merge without permission. Existing AGENTS instructions and status labels unchanged. D6 design gate accepted; LK-01 authorized. For LK-01 user needs JDK17 SDK36 Gradle8.13 and phone/emulator. First commands as README: official wrapper, ./gradlew :core:compileJava :core:test :lwjgl3:classes :android:assembleDebug, then desktop launch and adb install; do not run unknown scripts blindly. Verify baseline SHA/dirty files first locally. Build evidence in PROGRESS, acceptance in BACKLOG.

## Гейты
G0 LK-01: desktop/Android smoke; G1 LK-03: полный бой; G2 LK-06: сохранение и метацикл; G3 LK-08: все режимы; G4 LK-10: контент, баланс, обучение; G5 LK-11–12: сборки и защита. Критерии BACKLOG, факты PROGRESS.

## 22.12.2026 — ELEMENTAL EVOLUTION (решения владельца, `docs/DECISIONS.md` D29–D40)
Исследование `bcf203e` принято с пересмотрами (`RESEARCH_ACCEPTED_WITH_REVISIONS`). Выбран объём RECOMMENDED (все 36 клеток) с поэтапной разработкой в отдельной ветке `feature/lk-07a-elemental-evolution`; окончательная приёмка механики — после работающего APK. LK-07A.3 разделён на под-срезы; оценки — диапазон объёма, не гарантия.

| ID | Оценка | Зависимости | Содержание и критерий выхода |
|---|---:|---|---|
| LK-07A.2 | 5–8 ч | LK-07A.1 + D29–D40 | Копия на месте: уровни 1–3, стабильный ID, суммарно оплаченная мана, 100% до первой волны / 50% после, максимум уровня, отображение и прогноз, совместимость с рангом и синергиями, защита от двойного списания; JVM, GL smoke, APK |
| LK-07A.3a | 12–18 ч | LK-07A.2 + D30–D31 | **ACCEPTED владельцем 23.12.2026 (0.10.0-dev).** Основа 2 аур (4 конфигурируемых приоритета, группы, причины отказа, активные/потерянные связи, прогноз = факт), 18 прививок (6 legacy без изменений; 9 семантических переработок по D30) + 6 резонансов = 24 клетки; два касания + удержание, реальные снаряды. 155 JVM, 99 GL-кадров, APK stable dev |
| LK-07A.3a.1 | 8–14 ч (оценка среза) | LK-07A.3a + D50–D56 | **Текущий срез, 0.11.0-dev.** Interaction & Visual Foundation: прямое перетаскивание поставленных слизней/цветков с сохранением касаний, Storybook Fantasy токены/панели/карточки/инспекция, реестр ассетов и fallback-конвейер, исправление определения JDK 17 в скрипте подписи, сохранение reduced-motion в профиль, тесты/документация/свидетельства; APK + QA zip; ручная приёмка владельцем |
| LK-07A.3a.2 | 6–12 ч (предварительно) | LK-07A.3a.1 + реальный экспорт PNG/TTF из Figma | **Будущий срез (asset-dependent).** Storybook Fantasy Asset Integration: импорт реальных PNG/TTF, ninepatch/skin, спрайты врагов/снарядов/VFX/тайлов/декора, сверка токенов с Art Bible, проверка на устройстве. Не блокирует механики `.3b`/`.3c`/`.3d`/`LK-07A.4`; без реальных файлов статусы остаются `AWAITING_EXPORT`/`PROPOSED` |
| LK-07A.3b | 15–22 ч | LK-07A.3a (+ `.3a.1`; `.3a.2` не блокирует) | Все 36 клеток: 12 форм ступени 1 (включая переработанные Грозовые корни/Электрическую сеть), новые статусы и геометрия; тесты каждой формы; предпросмотр = бой |
| LK-07A.3c | 14–22 ч | LK-07A.3b | Экспериментальная ступень 2: сравнение моделей A/B/C/D на реальных `BattleSimulation`; закрыты пробелы `thundercloud`/`smog`/`aurora`/`mire`/`tree_of_life`; несбалансированное остаётся в лаборатории со статусом |
| LK-07A.3d | 10–16 ч | LK-07A.3b | «Гримуар стихий»: сначала интерактивный прототип, затем интеграция в развитие/лабораторию; открытия в профиль только после успешного создания; без новой валюты; продажа цветка не стирает рецепт |
| LK-07A.4 | 8–14 ч | LK-07A.3b/c/d | Реальные симуляции (метрики D33), тестовые группы врагов и обоснованные правки волн (D37), обучение (включая drag), регрессия, финальная проверка APK; `ruleSetId`-рекорды |
| Точечное исследование | 4–8 ч | параллельно .3a–.3c | Magica.io, Magic Survival, Element TD 2, GemCraft, Noita, Magicka, Spell Disk; другие модели при наличии (сейчас недоступны); документация происхождения способностей |

Итого дополнительно к LK-07A.1: **68–108 ч** (сумма диапазонов; включает LK-07A.2). Точная оценка уточняется по факту каждого среза; старые оценки LK-07A.3/A.4 были для MVP/аналитики и заменены этой таблицей для выбранного RECOMMENDED. Ступень 3 — `EXTENDED_ONLY` после G3. Ветка `research/elemental-evolution` и коммит `bcf203e` сохраняются.

## 23.12.2026 — LK-07A.3a выполнен, принят владельцем (`ACCEPTED`)

Владелец проверил APK 0.10.0-dev и подтвердил основные механики (23.12.2026). Статус этапа — `ACCEPTED`; полная матрица устройств, FPS/память и все Android edge cases не заявляются проверенными. Следующий срез — `LK-07A.3a.1` (Interaction & Visual Foundation, 0.11.0-dev).

Срез `.3a` (оценка 12–18 ч) реализован в ветке `feature/lk-07a-elemental-evolution` поверх `6c4850e`; решения D41–D49 (`docs/DECISIONS.md`):

- размещение в два касания без обязательного подтверждения + необязательный прогноз по удержанию 280 мс (D41–D43);
- реальный полёт снарядов и эффекты в момент попадания (D44–D45);
- M2-резолвер (2 ауры, приоритеты 20/10/5/0, группы, причины отказа) и каталог v2 из 24 клеток tier 0; 12 форм и 9 переработок — `PROPOSED` (D46);
- инспекция/feedback/«Меньше анимаций» (D47);
- детерминированный балансовый харнесс A/B/C/D, без правки коэффициентов (D48);
- stable dev-подпись 0.10.0-dev / `versionCode 10`, `apksigner`/`zipalign` PASS (D49).

Следующие срезы без изменений: `.3b` — 12 форм ступени 1 (включая переработанные Грозовые корни/Электрическую сеть) и все 36 клеток; `.3c` — экспериментальная ступень 2 (минимум 4 модели, приоритет C); `.3d` — Гримуар стихий; `LK-07A.4` — плейтест, тестовые группы врагов, тюнинг по замерам (кандидаты: скорость/цена Тьмы, оборона у выхода без второго слота, overkill залпов, востребованность вампиризма/золотой жилы), `ruleSetId`-рекорды, сохранение reduced-motion. До ручной приёмки `.3a` статус `VERIFIED`, не `ACCEPTED`.

## 24.12.2026 — LK-07A.3a.1 «Interaction & Visual Foundation» (0.11.0-dev): VERIFIED локально, ожидает ручной приёмки

Порядок срезов после приёмки `.3a`: `.3a` — `ACCEPTED` (0.10.0-dev, 23.12.2026, 24 tier-0 правила, две ауры, касательное управление, реальные снаряды) → **`.3a.1` — текущий срез** (0.11.0-dev, `VERIFIED` локально, не `ACCEPTED`) → **`.3a.2` — будущий Storybook Fantasy Asset Integration** (зависит от реального экспорта PNG/TTF из Figma; не блокирует механики) → `.3b` (12 форм ступени 1 и все 36 клеток) → `.3c` (экспериментальная ступень 2, минимум 4 модели, приоритет C) → `.3d` (Гримуар стихий) → `LK-07A.4` (плейтест, тюнинг, `ruleSetId`-рекорды, финальная проверка APK). Остальные глобальные этапы `LK-08…LK-13` остаются в силе без изменений.

Содержание `.3a.1` (решения D50–D56, `docs/DECISIONS.md`):

- прямое перетаскивание поставленных слизней/цветков до первой волны (drag & drop) с сохранением всех касательных сценариев, атомарной отменой и прогнозом «прогноз = факт» (`docs/DRAG-AND-DROP.md`);
- Storybook Fantasy: токены `DesignTokens`, панели/карточки/состояния `MenuStyle`, подъём/призрак/подсветка/проекция связей в `BoardRenderer`, раскладка `BattleLayout`, инспекция и fallback-подпись (`docs/ART-DIRECTION.md`, `docs/DESIGN_SYSTEM.md`, `docs/UI-UX-AUDIT.md`);
- реестр ассетов `assets/content/asset-registry.json` (83 записи, schemaVersion 1) и конвейер fallback (`docs/ASSET-PIPELINE.md`, `docs/ASSET-REGISTRY.md`, `docs/FIGMA-IMPORT.md`); PNG/TTF из Figma не получены;
- сохранение «Меньше анимаций» в профиль (`Profile.reducedMotion`);
- исправление `scripts/sign-dev-apk.ps1`/`.sh`: поиск JDK ≥ 17 и проверка `apksigner`, внятная ошибка вместо падения на Java 8;
- 185 JVM-тестов (0 failures), desktop GL smoke PASS (20 PNG в `evidence/lk07a3a1/screenshots/`), APK `LazyKingdoms-0.11.0-dev.apk` (`versionCode 11`, stable dev cert) и `LazyKingdoms-0.11.0-dev-QA.zip`.

Ограничения: физическое Android-устройство/AVD отсутствуют — реальный тач, safe area, FPS/память не проверены; Figma-ассеты не получены; исследование референсных игр фазы 1 не документировано (источники недоступны/не проверялись); CI/PR/push и независимое ревью не выполнялись. До ручной приёмки владельцем статус — `VERIFIED`, не `ACCEPTED`.

## V4.1 · 27.12.2026

Ветка feature/v4-03b-field-merge продолжает de12ef5. Исторические этапы выше сохраняют контекст своих сборок. Порядок дальнейшей работы для V4.1 задаёт этот раздел.

1. V4-02 / 03A. Базовая сборка, регрессия попаданий, интеграция LK-ART-01.2. Ручная приёмка тача, читаемости и эффектов на Android остаётся отдельной.
2. V4-03B. Установка из панели, слияние равных форм и выбор отряда 6+3 реализованы в прототипе. Ручная приёмка Android, проверка лимитов балансом и постоянные пресеты (после решения о совместимости сохранений) остаются открытыми.
3. V4-03C. Несколько одновременных входов и общая цель реализованы в libGDX на отдельной карте «Развилка»; VERIFIED (236 тестов, desktop smoke, APK), однопутевой контент и сохранения не изменены. Баланс и включение в кампанию — после ручного плейтеста.
   - V4-03D: первый босс «Корень-исполин» с 4с щита/4с открытого ядра, поддержкой старых эффектов и отдельным тестом; VERIFIED (246 JVM, desktop smoke, APK). Ручная проверка на телефоне и баланс не приняты. Региональные боссы и узлы кампании — V4-07.
4. V4-04–06. V4-04 — 12 видов и пять редкостей, VERIFIED (254 JVM, desktop smoke, APK). V4-05 — магазин трёх коконов и инкубатор, профиль v2, VERIFIED (258 JVM, desktop smoke, APK). V4-06 — лаборатория с компостом и эссенцией, профиль v3, VERIFIED (265 JVM, desktop smoke, APK). V4-07 — 12 уровней, два региона и два босса, профиль v4, VERIFIED (271 JVM, desktop smoke, APK). V4-08 — Древний дуб и четыре эпохи, VERIFIED (276 JVM, desktop smoke, APK). V4-09 — хаб, обучение, задания, справочник, доход в фоне и настройки. VERIFIED (282 JVM, desktop smoke, APK). V4-09 принят на телефоне и влит в main.
5. V4-07–09. Кампания, Бесконечный сад, Наследие и смена эпох без раскрытия будущих правил, хаб и обучение. [ALPHA](ALPHA_AUDIT.md) прошла путь до осени на ПК. Открыта проверка v18 на Android.
6. V4-10–11. Пилот трёх карт и двух ролей, проверка старого профиля, затем расширение контента, баланс, производительность, кандидат 1.0. Релиз и публикация по решению владельца.
