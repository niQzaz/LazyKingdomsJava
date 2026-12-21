# ELEMENTAL EVOLUTION — исследовательский пакет

**Ветка:** `research/elemental-evolution` (от `feature/lk-07a-combat`, `7bfc584`). **Дата:** 21.12.2026.
**Статус:** `RESEARCH_COMPLETE_AWAITING_OWNER_DECISION`. Это исследование, дизайн-предложение и прототип. Боевой код (`core/`, `assets/`, `android/`, `lwjgl3/`) **не изменялся**; ни один пункт не является реализованной механикой LazyKingdoms.

Пакет отвечает на вопрос: можно ли расширить действующую схему «6 слизней × 6 цветов = 6 правил» до полноценной матрицы стихий (36 клеток, две ауры на слизня, формы, резонанс), не ломая баланс, читаемость и уже работающие правила LK-07A.1.

## 1. Быстрый вход

1. Открыть в браузере (офлайн, без сети и CDN): [`prototypes/elemental-lab.html`](prototypes/elemental-lab.html).
   Вкладки: **Матрица 6×6** (все 36 клеток с параметрами), **Сад 8×4** (примерка расстановки, мана 140, живой пересчёт), **Баланс** (таблицы D-оценок), **Модели** (10 моделей), **О стенде**.
2. Краткая суть для владельца — корневые документы репозитория: [`ELEMENTAL-CONCEPT.md`](../../ELEMENTAL-CONCEPT.md), [`ELEMENTAL-MATRIX.md`](../../ELEMENTAL-MATRIX.md), [`REVIEW-RESULTS.md`](../../REVIEW-RESULTS.md).
3. Полное содержание — таблица ниже.

## 2. Состав пакета

| Артефакт | Что внутри | Статус |
|---|---|---|
| [GAMES.md](GAMES.md) | 60 игр (G01–G60) в 7 кластерах + 6 жанровых обзоров (R01–R06): модель смешивания, что берём/не берём, источники | готово |
| [DEEP-SYSTEMS.md](DEEP-SYSTEMS.md) | 24 глубоких разбора (DS-01…DS-24): как устроено, почему работает, риски, вывод для LK, источники | готово |
| [MECHANICS-CATALOG.json](MECHANICS-CATALOG.json) | Машиночитаемая версия 24 разборов: `id`, `game`, `evidence`, `lkTake`, `lkReject`, `sources` | готово |
| [games/MAGICA_IO.md](games/MAGICA_IO.md) | Проверка утверждения «в Magica.io есть дерево стихий»: не подтверждено (S133, S134) | готово, вопрос OPEN |
| [MODELS-COMPARISON.md](MODELS-COMPARISON.md) | 10 моделей смешивания (M1–M10), 8 критериев с весами, итоги, рекомендация M2 + предохранители | готово |
| [data/elements.json](data/elements.json), [data/recipes.json](data/recipes.json) | 6 стихий, 6 резонансов, 12 форм, 18 прививок, 6 кандидатов ступени 2, 4 кандидата ступени 3 | готово |
| [data/validate_matrix.py](data/validate_matrix.py) | Валидатор: 36/36 клеток, 18+12+6, 6/6 legacy без изменений, границы параметров; пишет `combinations.csv`, `balance_baseline.json` | PASS |
| [data/synergies-v2.proposal.json](data/synergies-v2.proposal.json) | Черновик каталога v2 (36 правил, 19 эффектов, группы, `maxActive: 2`); **не загружается игрой** | предложение |
| [BALANCE.md](BALANCE.md) | Формулы, сценарий, базовые DPS, прививки, формы, 60 пар, чувствительность k и уровня, ступень 2 | готово, D-гипотеза |
| [balance/balance_model.py](balance/balance_model.py) → `grafts.csv`, `forms.csv`, `pairs.csv`, `level_scaling.csv`, `results.json` | Аналитическая модель добавленного DPS; воспроизводимые числа | готово |
| [balance/tier2_model.py](balance/tier2_model.py) → `tier2.csv`, `tier2.json` | Проверка «замена двух родителей формой ступени 2»: все кандидаты слабее суммы родителей | готово |
| [ARCHITECTURE.md](ARCHITECTURE.md) | План внедрения: формат v2, резолвер, бой, совместимость, файлы, риски | готово, код не трогался |
| [ROADMAP.md](ROADMAP.md) | Срезы LK-07A.2–A.4, варианты объёма **MVP / RECOMMENDED / EXTENDED**, ворота решения владельца | готово |
| [prototypes/elemental-lab.html](prototypes/elemental-lab.html) | Автономный HTML-стенд (≈ 100 КБ) + [шаблон](prototypes/lab-template.html), [сборщик](prototypes/build_lab.py), [резолвер](prototypes/lab-core.js) | готово |
| [prototypes/test_lab_core.js](prototypes/test_lab_core.js) | 11 Node-тестов резолвера: приоритеты, ничьи, дубли, лимит 2, группа, порядок, подсказки ступени 2 | 11/11 PASS |
| [SOURCES.csv](SOURCES.csv), [sources/](sources/) | 113 загруженных источников (HTTP 200), выгрузки `extracts/S001–S151.txt`, `fetch-log.json`, `fetch-run.log` | готово |
| [tools/build_sources_csv.py](tools/build_sources_csv.py), [tools/fetch_sources.py](tools/fetch_sources.py), [tools/sources_manifest.json](tools/sources_manifest.json) | Манифест и скрипты загрузки/сводки источников | готово |
| [tools/build_runtime_proposal.py](tools/build_runtime_proposal.py) | Сборка `synergies-v2.proposal.json` из данных и сверка с живым `assets/content/synergies.json` | готово |
| [RESEARCH-PROGRESS.md](RESEARCH-PROGRESS.md) | Честный журнал: что сделано, ограничения, ошибки, блокеры | ведётся |

## 3. Ключевые числа

| Показатель | Значение |
|---|---|
| Матрица | 6×6 = **36** направленных клеток: **18** прививок (6 legacy LK-07 + 12 новых), **12** форм ступени 1, **6** чистых резонансов (диагональ) |
| Объём MVP / RECOMMENDED | MVP = 18 прививок + 6 резонансов = **24** клетки без новых боевых механик; RECOMMENDED = все **36** |
| Слоты на слизня | до **2** связей; приоритеты: формы 20 → старые правила 10 → новые прививки 5 → резонанс 0; группа `secondary`: цепь **или** взрыв |
| Пары эффектов | 6 слизней × C(5,2) = **60** двоек |
| Ступень 2 | **6** кандидатов-гипотез (в бою не действуют); ступень 3 — **4** кандидата `EXTENDED_ONLY` без параметров |
| Модели | **10** моделей, 8 критериев; лидер **M2 = 4,20**, далее M1 = 4,00, M3 = 3,90, M6 = 3,90 |
| Игры / разборы | **60** игр, **24** глубоких разбора |
| Источники | **113** файлов HTTP 200: 62 Wikipedia (уровень B, только вводный абзац), 51 веб-страница; по уровням A = 18, B = 62, C = 33; по качеству: 62 summary, 40 extract ok, 10 weak, 1 unusable (S140) |
| Баланс (D) | прививки: max 24,0 / среднее 8,009 / 5 нулей по DPS; формы: max 24,0 / среднее 9,855 / 3 нуля; пары: max 48,0 (Огонь: Цепь + Пар) / среднее 17,495 |
| Ступень 2 (D) | замена родителей формой слабее суммы: отношения 0,29–0,76, `mire` = 0; `tree_of_life` — только утилита |

## 4. Как перепроверить

PowerShell, из корня `LazyKingdomsJava` (Python 3.11, Node 26):

```powershell
python research/synergies/data/validate_matrix.py
python research/synergies/balance/balance_model.py
python research/synergies/balance/tier2_model.py
python research/synergies/tools/build_runtime_proposal.py
python research/synergies/prototypes/build_lab.py
node research/synergies/prototypes/test_lab_core.js
```

Ожидаемо: `OK: 36/36 cells ... legacy preserved: 6 / 6`; `wrote synergies-v2.proposal.json rules 36 effects 19 legacy 6`; `wrote elemental-lab.html ... rules 36 addedDps entries 30`; `lab-core tests: 11 passed`.

`build_sources_csv.py` и `fetch_sources.py` воспроизводят `SOURCES.csv`/выгрузки, но требуют сети и `requests`+`certifi`; при повторном запуске возможны 429/403 от сайтов — это не ошибка данных, а ограничение загрузки. Для прототипа сеть не нужна.

## 5. Честные ограничения (кратко)

- **Баланс — аналитика уровня D, не бой.** Сценарий: ранг 1, уровень 1, цель всегда в радиусе, `k = 2` вторичные цели, устойчивое состояние. Контроль, щиты, лечение, золото, урон союзников, геометрия, разгон стаков, потеря цели не оценены; нули по DPS у утилит — не «бесполезно». `BattleSimulation` с новыми правилами не запускался.
- **Ступень 2 не готова к реализации**: при буквальной замене двух родителей одной формой проигрывает их сумме; у `thundercloud` и `smog` нет параметра предела целей splash, семантика отскоков `aurora` и линия `plasma` не формализованы до конца.
- **Прототип** проверен `node --check`, smoke-тестом в Node с DOM-заглушкой (рендер всех 5 вкладок, клики, пресеты, пути ошибок; `test_lab_core.js` — 11/11) и рендером в headless Chrome: сняты скриншоты 1400×1200 для вкладок «Матрица», «Сад 8×4» (пресет «Цепь + Пар» и состояние после удаления цветка с активацией резервного Крита), «Баланс», «Модели», «О стенде», а также 844×390 (верхняя часть «Матрицы» и «Сада»). **Не проверялся на реальном Android/тач-устройстве**; клики в настоящем браузере мышью не выполнялись (вызывались те же функции в Chrome через патч сценария), нижняя часть длинных вкладок на узком экране — ручная проверка владельцем.
- **Источники**: 62 из 113 — только вводные абзацы Wikipedia (B), 10 — слабые выгрузки, 1 — непригодная заглушка (S140, Divinity fandom), S057 не по теме (ремесло без игры). Детали механик взяты из C-источников и могут зависеть от патча. Формулы не приписываются играм, где выгрузка их не содержит.
- **Magica.io**: утверждение о «дереве стихий» не подтверждено (см. `games/MAGICA_IO.md`); в дизайне не используется.
- **Ветка локальная**: push/merge/PR не выполнялись. Коммит — только `research/` и согласованные пометки в `docs/PROGRESS.md`, `docs/BACKLOG.md`.

## 6. Что дальше

Решение владельца по 8 вопросам из [`ROADMAP.md`](ROADMAP.md) §3 (состав матрицы, правило 2 аур, объём MVP/RECOMMENDED, числа, судьба ступени 2, ступень 3, рекорды, тестовые группы LK-07A.4). До ответа боевой код не меняется; после одобрения — вертикальные срезы LK-07A.2 → .3a (MVP) → .3b (RECOMMENDED) → .4.
