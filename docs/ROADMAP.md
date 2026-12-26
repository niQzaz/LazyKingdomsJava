# ROADMAP — первая играбельная версия → 1.0 Android

26.12.2026 | **PROPOSED / ожидает согласования**. Единственный порядок разработки после согласования; исторический утверждённый план 0.2 сохранён ниже. PROGRESS и BACKLOG остаются источником доказательств, не обновлены предположениями.

## Базовая линия и ограничения
- GitHub feature/lk-07a-combat: PROGRESS фиксирует LK-01/02/05 ACCEPTED, LK-03/04/06/07/07A.1 VERIFIED, последняя видимая 0.8.1-dev. Main отстаёт. Локальные отчёты владельца сообщают о более позднем LK-07A и ART-01/01.1 (Storybook Fantasy, B «Гуашь и перо», нижние кольца, без верхних дуг). LK-ART-01.2 передан на интеграцию APK, но сборка и ручная приёмка ещё не подтверждены. Не считать удалённую ветку актуальным кодом Windows; сверить реальный SHA, PROGRESS и BACKLOG перед первым изменением.
- Java 17 / libGDX, офлайн Android landscape, desktop для smoke. Сохраняем весь согласованный scope: кампания 8 уровней/2 региона/босс, 6+6 типов, 4 типа врагов по исходному плану; Endless, seeded испытания, Наследие, четыре валюты (мана, золото, биомасса, семена), артефакты, лаборатория, инкубатор и idle. Никаких платных случайных покупок, сети, рекламы или IAP в 1.0. Новые функции только по решению владельца.
- Игровое обещание: TD, где размещение цветов и комбинации стихий меняют тактику, слияния дают локальный рост, а долгосрочное развитие открывает новые эксперименты. Не фабрика ассетов и не гринд ради гринда.
- Сроки ниже — дополнительные человеко-часы после текущей работы (не полный прошлый бюджет и не календарные обязательства). При наличии 16–20 ч/нед. и без крупных дефектов; пересчитать после аудита и APK. Не считать проход машинных тестов визуальной приёмкой.

## M1 — первая стабильная внутренняя Alpha (32–50 ч)
Цель: настоящий Android-билд, который можно дать друзьям без объяснений разработчика. Уже доступные режимы не удалять, но неполные функции честно помечать/ограничивать согласно существующим unlocks; не объявлять Alpha релизом.

| ID | Зависит от | Часы | Результат и гейт |
|---|---|---:|---|
| A0 (LK-ART-01.2) | ART-01.1 approved | 6–10 | Завершение/проверка эталонной APK, состояние normal/active/combined, отсутствие halo, реальная анимация и попадание, отдельный безопасный test build. Если уже завершено — только сверка доказательств. |
| A1 (LK-07A.2–4) | A0, аудит | 8–12 | Закрыть только оставшиеся проблемы боя: выбор/drag, платное перемещение/запрет согласно актуальному решению, отсутствие лишнего подтверждения размещения, merge rank, многосторонние/комбинированные синергии, синхронизация снарядов, deterministic fixed tick; регрессия цены/возврата/наград и всех рецептов. Не повторять уже VERIFIED работу. |
| A2 (LK-09/10 early) | A1 | 10–16 | Первые 3 уровня как законченная последовательность обучения: атака→цветок→сочетания/слияние. Понятный HUD, здоровье/волна/цены, предпросмотр эффекта, справочник без обязательного открытия меню. Сохранить доступные уровни/режимы; первый run и повтор без ручной помощи. |
| A3 (Alpha gate) | A2 | 8–12 | Полный Gradle/JVM/desktop smoke + Android APK; install/update, offline, background/resume, Back, сейвы, награды, несколько разрешений, 20–30 мин стресс на телефоне, 3–5 внешних игроков и обратная связь. Нет P0/P1. Владелец принимает APK. |

Alpha gate: первый полноценный игровой цикл (запуск→выбор→размещение→синергия→волны→результат→награда→следующий уровень/повтор), progression сохраняется после перезапуска. 4/5 новых тестировщиков (при выборке 5) заканчивают первый уровень без объяснений разработчика; если выборка меньше — указать фактическое число, не имитировать метрики. Цель 60 FPS, стабильные 30 FPS на согласованном слабом устройстве; измерять frame time и память в стрессе, не объявлять результат заранее. Версию выбрать на основании реального локального versionCode.

## M2 — feature/content complete / Beta candidate (+64–104 ч)
| ID | Зависит от | Часы | Результат и гейт |
|---|---|---:|---|
| B1 (LK-08) | A1, стабильный профиль | 10–16 | Все 4 валюты, 3 ветки Наследия, offline idle до 8ч, 6 артефактов, лаборатория/эликсир, инкубатор; atomic receipts, clock rollback, миграция/восстановление, reset-confirm и тесты. Существующие функции не делать заново. |
| B2 (LK-ART-02–05, часть 07) | A0 принят | 20–32 | Единый стиль B: 6 защитников × 3 локальных уровня, 6 цветов и состояния, необходимые враги/босс, 2 региона/поле, оставшиеся 5 колец эффектов, читаемые бейджи, базовые анимации/VFX. Партии по 1–2 стихии, реальный рендер и визуальная приёмка; manifest/pivot/alpha/atlas/licensing; без арт-дублирования. |
| B3 (LK-10) | A2, B1, B2 по необходимому контенту | 12–20 | Все 8 карт, финальный босс, unlocks, Endless/испытания/Наследие; настройка баланса (не один Fire решает всю кампанию), несколько проверяемых стратегий, seeded generator/fallback, проходимость и отсутствие обязательного гринда. |
| B4 (LK-09, ART-06/07) | A2, B2 | 12–20 | UI всех экранов (карта, бой, результат, коллекция, мастерская, режимы, настройки) и финальные визуальные/звуковые эффекты; оригинальные/лицензированные SFX/музыка, mute/громкость, читаемость 640×360 и разных safe areas. |
| B5 (LK-ART-08, LK-10 QA) | B1–4 | 10–16 | Feature freeze; device matrix, 16KB native runtime test, cold start, memory, draw calls, atlas batching, lifecycle, save upgrade/corruption, progression/seed regression; не менее одного полного прохождения кампании и всех режимов на физическом Android. |

B1 и B2 можно делать параллельно на независимых ветках после Alpha; B3/B4 согласовывают контракты с ними. Beta gate: все исходные Must доступны, нет P0/P1, нет видимых заглушек, отсутствие блокирующих дефектов сейвов и наград; 8 уровней пройдены, босс и все режимы доказаны, арт и аудио с реестром прав. Проверить 30+ минут плотного боя/Endless, 3 класса устройств по возможности (или указать пробелы); не засчитывать эмулятор как физический тест. Выходной артефакт APK и кандидат AAB.

## M3 — 1.0 Release candidate и выпуск (+14–22 ч; ожидание магазина отдельно)
| ID | Зависит от | Часы | Результат и гейт |
|---|---|---:|---|
| C1 (LK-11) | B5 | 8–12 | Воспроизводимая release сборка, manifest/permissions/SDK/ABI, 16KB ELF/ZIP/runtime, проверка подписи без вывода секретов, AAB + installable test APK, отчёт/хеши. Подготовка иконки, реальных скриншотов, store copy, privacy/Data Safety/content rating и лицензий. |
| C2 (LK-12/13) | C1 | 6–10 | Закрытое тестирование, triage и минимальные фиксы, финальная регрессия, release notes, документация/защита и rollback plan. Публикация только с отдельным разрешением и после проверки аккаунта/магазина. |

Резерв 10–16 ч на дефекты, не новые механики. Итого M1+M2+M3+резерв: **120–192 ч**, при 16–20 ч/нед ориентир 6–12 рабочих недель разработки без гарантии. До Alpha 2–4 недели. Часть оценки может уменьшиться после сверки локальных этапов. Если срок не вмещается, разнести Alpha и Release по датам, не удаляя согласованные Must без решения владельца.

## Google Play — отдельный внешний гейт
Проверено 26.12.2026: [target SDK](https://developer.android.com/google/play/requirements/target-sdk) для обычных новых приложений/обновлений API 36+; [16KB](https://developer.android.com/guide/practices/page-sizes) включая нативные зависимости; [новые личные аккаунты](https://support.google.com/googleplay/android-developer/answer/14151465), созданные после 13.11.2023, требуют минимум 12 тестировщиков непрерывно 14 дней перед заявкой production access; [регистрация Play Console](https://support.google.com/googleplay/android-developer/answer/6112435) с 18 лет. Проверить заново непосредственно перед загрузкой. Статус аккаунта неизвестен, не использовать неверные данные и не обходить верификацию. Подготовка релизного пакета не равно SUBMITTED/PUBLISHED. Не обещать сроки решения Google, не расходовать деньги и не публиковать без разрешения.

## Управление разработкой
- Один вертикальный срез/ветка; исходный локальный арт и текущая интеграция не трогать при переносе этого плана. Сверить план со свежим локальным PROGRESS; сохранить доказательства и approved решения, не переносить старый код из planning branch. После согласования актуализировать существующие BACKLOG/PROGRESS/ART_ROADMAP, не создавать конкурирующих master-roadmap.
- P0: потеря сейва, crash/невозможность запуска или прохождения, поломка релизной сборки; P1: критически сломанный бой, награда/покупка, управление, значимый UI/производительность; P2/P3 некритичные. В каждом срезе real build, targeted tests, evidence и явные NOT_TESTED; VERIFIED не ACCEPTED.
- Первое следующее действие — закончить A0 текущим исполнителем. Параллельно можно подготовить тестовые сценарии/список рисков и проверку прогрессии read-only; код боя/рендера, assets/ и Gradle не менять двумя исполнителями одновременно. Next code slice после сверки APK и принятия результатов.
- После 1.0: дополнительные регионы, более сложные враги, косметика и новые механики; только на основании отзывов. Сеть, реклама, IAP вне текущего scope.
- Выпуск поэтапно: APK владельцу → Alpha друзьям → Beta (внутренняя/закрытая) → RC/AAB → отдельное разрешение на production → фактическая публикация. Подготовить воспроизводимый предыдущий пакет и план hotfix; не обещать откат сейвов.

---

## Исторический план 0.2 (не текущая очередность; сохраняется для трассировки утверждённых требований)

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


