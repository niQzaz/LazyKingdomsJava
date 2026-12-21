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

