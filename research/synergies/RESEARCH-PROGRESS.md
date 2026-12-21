# RESEARCH-PROGRESS — журнал исследования ELEMENTAL EVOLUTION

**Ветка:** `research/elemental-evolution` (от `feature/lk-07a-combat`, `7bfc584`). **Дата:** 21.12.2026.
**Статус:** `RESEARCH_COMPLETE_AWAITING_OWNER_DECISION`. Журнал ведётся по фактам; незавершённое и ограничения указаны явно.

## 1. Рамки

- Ветка локальная; боевой код (`core/`, `assets/`, `android/`, `lwjgl3/`) не изменялся; `BattleSimulation` с новыми правилами не запускался.
- Старая Unity-версия не затрагивалась; push, merge, PR и публикация сборки не выполнялись.
- Модель-исполнитель: одна (DeepSeek V4.1 Flash через opencode); субагенты не использовались. Все выводы — из прочитанных файлов репозитория, загруженных источников и собственных расчётов; внешние эксперты не привлекались.

## 2. Журнал этапов

| # | Этап | Что сделано | Результат / доказательство |
|---:|---|---|---|
| 1 | Вход в репозиторий | Прочитаны `AGENTS.md`, `docs/PROGRESS.md`, `docs/BACKLOG.md`, `docs/ARCHITECTURE.md` (разделы), `LK07A-Combat-Design.md`, `LK07A-Implementation-Plan.md`, `LK07A-Balance.md`; проверены `battle/Synergies.java`, `battle/BattleSimulation.java` (тик, поджог, крит, цепь/взрыв, лечение/жила), `assets/content/synergies.json` | Зафиксирована база: 6 пар, 1 аура на слизня, приоритеты 10, параметры живых правил; ветка создана от `7bfc584` |
| 2 | Источники | Собран манифест `tools/sources_manifest.json`: **113** записей (IDs S001–S062, S101–S151; номера S063–S100 не используются). Загрузка `tools/fetch_sources.py`: 113 запросов, **113 HTTP 200, 0 ошибок** (`sources/fetch-log.json`, время загрузки 20:28–20:30 UTC) | `sources/extracts/S001–S062.txt`, `S101–S151.txt`; `tools/build_sources_csv.py` → `SOURCES.csv` (113 строк) |
| 3 | Каталог игр | Написаны `GAMES.md`: 60 игр (G01–G60) в 7 кластерах + 6 жанровых обзоров (R01–R06), с колонками «что берём / что не берём» и ID источников | Для игр, где выгрузка содержит только общий обзор, стоит пометка «профиль»; рецепты и формулы им не приписаны |
| 4 | Глубокие разборы | Написаны `DEEP-SYSTEMS.md` (24 разбора, DS-01…DS-24) и `MECHANICS-CATALOG.json` (24 записи: `id`, `game`, `evidence`, `lkTake`, `lkReject`, `sources`) | В разбор включены только игры с подтверждёнными деталями механик в выгрузках |
| 5 | Magica.io | Проверка утверждения владельца: Google Play — `Magica.io - Battle Royale` (CASUAL AZUR GAMES, `io.battleroyale.magicka`, S133) и `Magica Clash: IO Survivor RPG` (GREENWORMS, `com.greenwormsentertainment.magicaclash`, S134); написана `games/MAGICA_IO.md` | **Утверждение «дерево стихий в Magica.io» не подтверждено**; в дизайне не используется; вопрос OPEN до первичного источника |
| 6 | Данные матрицы | `data/elements.json`, `data/recipes.json`: 6 стихий, 6 резонансов, 12 форм, 18 прививок (6 legacy + 12 новых), 6 кандидатов ступени 2, 4 кандидата ступени 3 (`EXTENDED_ONLY`) | `data/validate_matrix.py`: 36/36 клеток (`graft: 18, form: 12, affinity: 6`), legacy 6/6 сохранены, параметры в границах; пишет `combinations.csv`, `balance_baseline.json` |
| 7 | Модели смешивания | `MODELS-COMPARISON.md`: 10 моделей (M1–M10), 8 критериев с весами (сумма 1,00), баллы 1–5, итог = Σ вес × балл | M2 = **4,20** (рекомендация + предохранители), M1 = 4,00, M3 = 3,90, M6 = 3,90, M5 = 3,70; M7/M9/M10 отвергнуты (D-экспертные оценки) |
| 8 | Баланс | `balance/balance_model.py`: 18 прививок, 12 форм (36 строк рейтинга с k=2), 60 пар + damped-вариант 70%, масштаб уровня/ранга; `BALANCE.md` | `grafts.csv`, `forms.csv`, `pairs.csv`, `level_scaling.csv`, `results.json`; max пара 48,0 (Огонь: Цепь + Пар), среднее 17,495; 5 прививок, 3 формы и 3 пары с нулевым добавленным DPS — утилиты |
| 9 | Ступень 2 | `balance/tier2_model.py`, `tier2.csv`, `tier2.json`: «замена двух родителей одной формой» | Все боевые кандидаты слабее суммы родителей (0,29–0,76), `mire` = 0; `tree_of_life` — утилита выше родительской. Вывод: в текущих числах ступень 2 **не готова**; варианты A/B/C в `BALANCE.md` §8 |
| 10 | Архитектура и дорожная карта | `ARCHITECTURE.md` (формат v2, псевдокод резолвера, бой, совместимость с v1/сейвами, границы файлов), `ROADMAP.md` (срезы LK-07A.2–A.4; MVP / RECOMMENDED / EXTENDED; 8 вопросов владельцу) | `tools/build_runtime_proposal.py` → `data/synergies-v2.proposal.json`: 36 правил, 19 эффектов, 6 legacy, группы; **игрой не загружается** |
| 11 | Прототип | `prototypes/lab-core.js` (чистый резолвер), `lab-template.html`, `build_lab.py` → `elemental-lab.html` (≈ 99,5 КБ, офлайн, без CDN); 5 вкладок: матрица, сад 8×4 (мана 140, 6 пресетов, клики), баланс, модели, «о стенде» | `node --check` — OK; `test_lab_core.js` — 11/11 PASS; smoke-тест в Node с DOM-заглушкой: все вкладки рендерятся без `undefined`/`NaN`, клики/возврат/нехватка маны/резервный кандидат — OK; headless Chrome: скриншоты 1400×1200 всех 5 вкладок (в «Саде» — пресет и состояние после удаления цветка) и 844×390 верха «Матрицы»/«Сада» — вёрстка без наложений |
| 12 | Документы для владельца | Корневые `ELEMENTAL-CONCEPT.md`, `ELEMENTAL-MATRIX.md`, `ELEMENTAL-RESEARCH.md`, `ELEMENTAL-BALANCE.md`, `ELEMENTAL-ARCHITECTURE.md`, `ELEMENTAL-ROADMAP.md`, `REVIEW-RESULTS.md`; пометки в `docs/PROGRESS.md`, `docs/BACKLOG.md`; локальный коммит ветки | См. `REVIEW-RESULTS.md`; коммит не отправлен в удалённый репозиторий |

## 3. Ошибки и переделки (честно)

1. **Проверка источников.** Часть сайтов недоступна/блокирует загрузку (403/429/SSL); помогал `requests` + `certifi`. Итоговые выгрузки: 62 — только вводный абзац Wikipedia (уровень B, качество `summary`), 40 — пригодные извлечения, **10 — слабые** (S111, S122, S125, S128, S129, S135, S136, S137, S139, S143), **1 — непригодная заглушка** (S140, Divinity fandom: «Wiki Index / Fandom»). S057 — про ремесло без игры. Эти источники не использованы как доказательство деталей механик; S140 упомянута в `GAMES.md`/`DEEP-SYSTEMS.md` как причина пометки «профиль» у Divinity.
2. **`tools/build_runtime_proposal.py`.** Первый запуск: неверный путь к `assets/content/synergies.json` (лишний уровень `parents[2]`) — исправлено на `parents[1]`. Затем в правилах не было поля `group`; тест пресета №1 показал, что вторая связь отклоняется как «группа занята», потому что у всех правил была `undefined`-группа. Поле `group` добавлено в каждое правило из `groups` эффектов; тест прошёл.
3. **`balance/tier2_model.py`.** Функция суммы родителей переписана на собственные формулы (без импорта `balance_model`), чтобы не зависеть от сигнатур модуля; значения сверены с колонками `grafts.csv`/`forms.csv` (например, `steam 24 + chain 24 = 48,0`).
4. **Шаблон прототипа.** `node --check` поймал несовпадающую кавычку в строке сборки HTML сада (открыта `'`, закрыта `"`) — исправлено. Smoke-тест также выявил ошибки в самом тестовом скрипте (не в прототипе): неверные ожидания по мане после третьего «Тёмного» слизня (55 маны: в 140 помещаются только два) и по тексту сообщения при снятии выбора в палитре. Тест исправлен, прототип — нет (поведение было корректным).
5. **Не проверено**: реальное Android/тач-устройство (в т. ч. нижняя часть длинных вкладок на узком экране), клики мышью в настоящем браузере (в headless Chrome вызывались те же функции через патч сценария), производительность, работа с сейвами и `BattleSimulation` для v2 — это ручные/сборочные проверки следующих срезов после одобрения. Патч-скрипты и скриншоты headless Chrome лежат во временной папке и в репозиторий не входят.

## 4. Блокеры и ограничения среды

- `gh` CLI отсутствует; `websearch` возвращает 403 — поиск вёлся через доступные каналы; push-учётные данные не проверялись (ветка только локальная).
- Глобальный `gradle` не установлен, `java` по умолчанию 1.8 — не использовались, так как в этой ветке Java-код и сборки не менялись. JDK для будущих срезов: Android Studio JBR.
- Вывод в консоли Windows искажает кириллицу; все документы записаны в UTF-8 инструментами записи, проверяются чтением файлов.
- Аналитическая модель — D-уровень; единственный способ подтвердить числа — `BattleSimulation` после одобрения.

## 5. Что не делалось

- Не изменялись `core/`, `assets/`, `android/`, `lwjgl3/`, `assets/content/synergies.json`, `docs/ARCHITECTURE.md`, `LK07A-*.md`.
- Не выполнялись merge, push, PR, сборка APK, публикация.
- Не реализовывались ступени 2–3, тройки, катализаторы.
- Не делалось заявлений о готовности механики к релизу; `REVIEW-RESULTS.md` и `ROADMAP.md` требуют решения владельца до кода.

## 6. Проверки на момент завершения этапа

| Команда (из корня `LazyKingdomsJava`) | Результат |
|---|---|
| `python research/synergies/data/validate_matrix.py` | `OK: 36/36 cells declared {'graft': 18, 'form': 12, 'affinity': 6}`; `legacy preserved: 6 / 6` |
| `python research/synergies/balance/balance_model.py` | записаны `grafts.csv`, `forms.csv`, `pairs.csv`, `level_scaling.csv`, `results.json` |
| `python research/synergies/balance/tier2_model.py` | записаны `tier2.csv`, `tier2.json`; отношения 0,60 / — / 0,44 / 0,29 / 0,76 / 0,00 |
| `python research/synergies/tools/build_runtime_proposal.py` | `wrote synergies-v2.proposal.json rules 36 effects 19 legacy 6` |
| `python research/synergies/prototypes/build_lab.py` | `wrote elemental-lab.html ...; rules 36 addedDps entries 30` |
| `node --check` (извлечённый `<script>` прототипа) | `JS syntax OK` |
| `node research/synergies/prototypes/test_lab_core.js` | `lab-core tests: 11 passed` |
| Headless Chrome (`--headless=new --screenshot`, временный скрипт с патчем начального состояния, вне репозитория) | 1400×1200: «Матрица» (выбрана клетка «Поджог»), «Сад 8×4» (пресет «Цепь + Пар»: мана 50/140, +48,0 DPS, подсказка «Грозовая туча»; после удаления Природы: активны Цепь + Крит, +31,2 DPS, мана 50/140), «Баланс», «Модели», «О стенде»; 844×390: верх «Матрицы» и «Сада» — без наложений; `rc 0` |
| Node smoke-тест с DOM-заглушкой (вне репозитория, temp) | все 5 вкладок, 6 пресетов, клики, возврат, нехватка маны, резервный кандидат — OK; `M2 = 4.2` |
