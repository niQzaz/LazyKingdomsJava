# ELEMENTAL ARCHITECTURE — как это встраивается (план, код не изменён)

**Статус:** `PARTIALLY_IMPLEMENTED` — срез LK-07A.3a (`0.10.0-dev`, ветка `feature/lk-07a-elemental-evolution`, 23.12.2026) реализовал 24 клетки tier 0, M2-резолвер и реальные снаряды; 12 форм ступени 1, ступень 2 и Гримуар остаются планом. Исходный план — ветка `research/elemental-evolution`, 21.12.2026; полная версия с таблицами файлов и рисками — [`research/synergies/ARCHITECTURE.md`](research/synergies/ARCHITECTURE.md); черновик каталога v2 — [`data/synergies-v2.proposal.json`](research/synergies/data/synergies-v2.proposal.json) (рантайм использует [`assets/content/synergies-v2.json`](assets/content/synergies-v2.json)).

## 1. Что есть сейчас (проверено по коду)

| Компонент | Роль | Что сохраняем |
|---|---|---|
| `assets/content/synergies.json` (v1) | 6 правил + 6 описаний эффектов | Читается и работает как раньше; 6 правил без изменений (клетка, эффект, приоритет 10, параметры) |
| `content/SynergyCatalog.java` | Загрузка и валидация каталога | Формат v1 остаётся; v2 — отдельная ветка загрузки по `schemaVersion` |
| `battle/Synergies.java` | Чистый резолвер: `resolve(units)` → одна лучшая связь; `hypothetical(...)`, `changes(...)` без мутации и RNG | Тот же компаратор; расширение до `ActiveAuras` (до 2 связей + отклонённые причины) |
| `battle/BattleSimulation.java` | Тик 30 Гц: спавн → движение/утечки → сердце → поджоги → `reap()` → слизни по порядку → лечение/конец волны | Порядок тика, стабильный порядок сущностей, один RNG-поток; связи замораживаются на старте волны |
| `battle/PreparationBoard.java`, `PlacementSelection.java` | Снимок поля, покупка/перемещение/продажа, `paidMana`, прогноз | Прогноз без мутаций; те же фазы |
| `screens/PreparationScreen.java`, `presentation/BoardRenderer.java` | Ввод и отрисовка | Никаких расчётов правил в UI |

## 2. Целевой поток данных

Поток остаётся прежним: **данные → каталог → чистый резолвер → снимок боя → симуляция → рендер**. Новых менеджеров, слоёв и сетевых зависимостей нет.

```mermaid
flowchart LR
  J["assets/content/synergies.json (v1 или v2)"] --> C[SynergyCatalog: загрузка и проверка]
  C --> S["Synergies: resolve / hypothetical / changes"]
  B["PreparationBoard: снимок юнитов"] --> S
  S --> R["ActiveAuras по slimeId: до 2 связей + отклонённые причины"]
  R --> P[PreparationScreen: прогноз и инспекция]
  R --> F["BattleSimulation.start(): замороженный снимок связей"]
  F --> T["Тик 30 Гц: первичное попадание, затем ауры (≤ 2)"]
  T --> V["BattleSnapshot → HUD / BoardRenderer"]
```

## 3. Формат каталога v2 (предложение)

```json
{
  "schemaVersion": 2,
  "ruleSetId": "elemental-evolution-v1",
  "maxActive": 2,
  "groups": {
    "burn": ["ignite"], "secondary": ["chain", "explosion"], "crit": ["critical"],
    "heal": ["vampirism"], "gold": ["gold_vein"], "affinity": ["pure_resonance"],
    "form_steam": ["steam"]
  },
  "effects": [
    {"id": "ignite", "group": "burn", "kind": "primitive",
     "params": {"ratio": 0.35, "tickInterval": 30, "durationTicks": 90}},
    {"id": "steam", "group": "form_steam", "kind": "form", "nameRu": "Пар", "nameEn": "Steam",
     "ingredients": ["fire", "water"], "tags": ["heat", "mist", "area", "slow"]}
  ],
  "rules": [
    {"id": "fire_nature", "slime": "fire_slime", "flower": "nature_flower",
     "effectId": "ignite", "group": "burn", "priority": 10, "kind": "graft", "tier": 0, "legacy": true,
     "params": {"ratio": 0.35, "tickInterval": 30, "durationTicks": 90}},
    {"id": "fire_water_steam", "slime": "fire_slime", "flower": "water_flower",
     "effectId": "steam", "group": "form_steam", "priority": 20, "kind": "form", "tier": 1, "legacy": false,
     "params": {"splashRatio": 0.5, "splashRadius": 0.9, "maxTargets": 2, "slowRatio": 0.2, "slowTicks": 30}}
  ],
  "tier2Proposal": {"status": "HYPOTHESIS_NOT_IMPLEMENTED", "candidates": ["..."]},
  "tier3Proposal": {"status": "EXTENDED_ONLY", "candidates": ["..."]}
}
```

Состав предложения (сгенерирован и проверен скриптом `tools/build_runtime_proposal.py`): **36 правил**, **19 эффектов** (6 примитивов + `pure_resonance` + 12 форм), **6 legacy**, `maxActive: 2`. `tier2Proposal`/`tier3Proposal` — только декларация, движок её не исполняет.

**Типы в Java (предложение).** `Synergies.Effect` (enum из 6 примитивов) не раздувать до 19 значений; параметры — типизированные записи (`IgniteParams`, `ChainParams`, `CritParams`, `ExplosionParams`, `VampirismParams`, `GoldVeinParams`, `AffinityParams`, `FormParams(formId, values)`); для каждой формы — своя небольшая функция расчёта (`FormRules.steam(...)` и т. п.) с одним `switch` по `formId`. Так начинающему разработчику проще: примитивы живут как раньше, формы — отдельные маленькие правила.

## 4. Резолвер: псевдокод v2

```text
resolve(units):
    для каждого слизня s (стабильный порядок units):
        candidates = []
        для каждого цветка f в 8 соседях s:
            rule = rules[s.type, f.type]                    // таблица 36 клеток
            если rule != null: candidates += Link(s, f, rule)
        sort candidates by rule.priority DESC, dist²(s,f) ASC,
                           f.row ASC, f.col ASC, rule.id ASC
        chosen = []
        для link в candidates:
            если chosen.size == 2: отклонить(link, "cap"); continue
            если effectId(link) уже в chosen: отклонить(link, "duplicate"); continue
            если group(link) уже занята в chosen: отклонить(link, "group"); continue
            chosen += link
        result[s.id] = ActiveAuras(chosen, rejected=candidates − chosen)
```

Инварианты: порядок постановки не влияет (компаратор не использует ID экземпляра); ≤ 2 связей; одинаковые эффекты и общая группа `secondary` отбрасываются; при удалении цветка активируется резервный кандидат; прогноз и бой используют один `resolve`; в бою — только чтение замороженного результата. Сложность O(U × 8) на пересчёт (U — десятки юнитов).

## 5. Бой

Порядок тика LK-07A сохраняется. На выстрел:

1. `D = baseDamage × (1 + 0,08·(R−1)) × M[L]`.
2. Найти цель в радиусе; нет цели — не тратить cooldown и броски.
3. Для каждой активной связи (≤ 2) применить её эффект к **первичному** попаданию. Крит — один бросок на выстрел, только при активной критической связи и живой цели; вторичные попадания не критуют.
4. Вторичные эффекты **не вызывают** других эффектов (никакой рекурсии: «поджог от взрыва», «взрыв от цепи» запрещены). Цепь и взрыв не могут быть активны одновременно (общая группа).
5. Лечение и золотая жила — только от первичного фактического урона/добивания; общие лимиты `cap` (3 HP на волну; 50 золота за забег).
6. Новые состояния врага (slow/root/stun/mark) и щиты/заряды — в существующих `Enemy`/`BattleSimulation`, без отдельного «менеджера статусов».
7. `plasma` (линия) — чистая геометрическая функция от точек маршрута и клетки слизня; точное правило (длина 2,5, ширина 0,4, допуск) **должно быть утверждено до реализации**; поэтому в MVP `plasma` отсутствует.

Для `steam`/`storm`/`whirlpool`/`spore` замедление/корень/оглушение требуют полей у врага; на это есть отдельные тесты после одобрения.

## 6. Совместимость и откат

| Вопрос | Решение (предложение) |
|---|---|
| Старые сохранения | Формат профиля не меняется; `battleLevel` экземпляра — как в плане LK-07A.2; для v1-забегов уровень 1 |
| Старые рекорды | Хранить с `ruleSetId` (`v1` / `elemental-evolution-v1`); не сравнивать напрямую; в UI подпись версии правил (если владелец согласится разделять таблицы) |
| Каталог v1 | Читается и исполняется по-старому: одна связь, без форм/резонансов |
| Каталог v2 | Включается только после одобрения; загрузчик проверяет 36 клеток, 6/12/6, уникальные пары, границы параметров, совпадение 6 legacy с v1 |
| Миграция данных | `assets/content/synergies.json` не меняется до отдельного коммита после одобрения; исследовательские JSON остаются в `research/` |
| Откат | Вернуть v1-каталог; новый код обязан читать его без миграции |

## 7. Границы изменений (когда будет одобрение)

| Файл (от `core/src/main/java/com/niqzaz/lazykingdoms`) | Что меняется | Чего там быть не должно |
|---|---|---|
| `battle/Synergies.java` | `ActiveAuras`, типизированные параметры, причины отказа | RNG, зависимость от порядка `HashMap` |
| `content/SynergyCatalog.java` | Загрузка v2, группы, проверка 36 клеток | Связь с UI/экранами |
| `battle/BattleSimulation.java` | Применение ≤ 2 связей, формы, резонанс, статусы | Пересчёт `resolve` в тике |
| `battle/PreparationBoard.java`, `PlacementSelection.java` | Снимок со связями, прогноз без мутаций | Расход RNG при примерке |
| `screens/PreparationScreen.java`, `presentation/BoardRenderer.java` | Две метки эффектов, причины отказа, «Кодекс стихий» | Вычисление правил |
| `profile/`, `lwjgl3/` | `ruleSetId` у рекорда (если решено), smoke-скриншоты | Изменение версии сейва без нужды |

## 8. Производительность и проверки (план)

- Резолвер: таблица `rules[slime][flower]` вместо перебора; ≤ 8 кандидатов на слизня; сортировка только при изменении раскладки/старте волны. Не узкое место по сравнению с 30 Гц симуляцией.
- Бой: на выстрел ≤ 2 эффекта, каждый ограничен `maxTargets`/`cap`; проектный предел взрыва 4 цели снижает нагрузку относительно текущего `MAX_ACTIVE`.
- Память: +2 ссылки на слизня, несколько полей статусов у врага; без новых списков в горячем цикле.
- **Тесты после одобрения:** Java-тест каталога (эквивалент `validate_matrix.py`); по тесту на каждую из 36 клеток; 60 пар; конфликт групп, дубль, три цветка, порядок постановки, резервный кандидат, `preview == resolve`; регрессия 6 примитивов; формулы 12 форм; отсутствие рекурсии; `k=0`; caps; v1-совместимость; детерминизм по seed; desktop GL smoke + Android QA владельцем.
- **Уже сделано для прототипа:** Node-тесты `lab-core.js` (11/11) и smoke-тест рендера в DOM-заглушке. Это проверка исследовательского прототипа, а не игры.

## 9. Что фактически реализовано в LK-07A.3a (0.10.0-dev)

| Компонент | Факт .3a | Файлы |
|---|---|---|
| Каталог v2 | 24 правила tier 0 (6 legacy prio 10 + 12 прививок prio 5 + 6 резонансов prio 0); `deferredForms` (12 форм, 9 переработок) — `PROPOSED`; парсер отвергает `tier!=0`, `kind=form`, неизвестные kind; v1 читается | `assets/content/synergies-v2.json`, `content/SynergyCatalog.java`, `ProposalValidationTest` (5) |
| M2-резолвер | ≤2 аур, 8 соседей, сортировка priority↓/distance²↑/row/col/rule id, уникальный `effectId`, группа `secondary` (chain/explosion), причины `CAP_REACHED`/`DUPLICATE_EFFECT`/`GROUP_CONFLICT`/`NO_RECIPE`, резервы, независимость от порядка, `RevisionCache` по ревизиям, `hypothetical`/`preview`/`changes` без мутаций и RNG | `battle/Synergies.java`, `SynergiesTest` (10), `SynergyMatrixTest` (7) |
| Бой | `Projectile` (чистая Java), фиксированный тик 30 Гц, скорости 9/8/7/15/13/6, урон/смерть/награда/эффекты только в `impact()`, потеря/истечение без перенацеливания, лимиты 80/240/64/90 тиков, `instantDamage` только для baseline A, точки `ON_*` зарезервированы | `battle/BattleSimulation.java`, `DefenderType.projectileSpeed()`, `ProjectileCombatTest` (21), `BattleSimulationTest` (7) |
| Ввод/UI | `PlacementSelection` (два касания, удержание, инспекция, пересадка, `commitPreview` с ревизиями и `Quote`), `Motion` (reduced, 280/220/90 мс), отмена по мультикасанию/`touchCancelled`/`pause`/`resize` в `PreparationScreen`; широкая/компактная компоновка; инспекция и причины отказа | `battle/PlacementSelection.java`, `ui/Motion.java`, `screens/PreparationScreen.java`, `presentation/BoardRenderer.java`, `screens/FoundationScreen.java`, `PlacementInputTest` (26), `PreparationBoardTest` (25) |
| Баланс | `BalanceHarness` + задача `:core:balance`; A/B/C/D × 28 сценариев; детерминированно | `balance/BalanceHarness.java`, `core/build.gradle`, `evidence/lk07a3a/balance/`, `docs/COMBAT-BALANCE-REPORT.md` |
| GL smoke | Сценарии .3a + регрессия; 99 PNG | `lwjgl3/.../FoundationSmoke.java`, `evidence/lk07a3a/` |

**Ещё не реализовано (план сохраняется):** 12 форм ступени 1 (`.3b`, включая переработанные Грозовые корни/Электрическую сеть), статусы/геометрия новых форм, ступень 2 (`.3c`), Гримуар (`.3d`), обобщённый hook-API `ON_*` (сейчас только зафиксированные точки), `ruleSetId`-рекорды, сохранение reduced-motion в профиль. Ограничения производительности: на устройстве не измерялись; в коде `MAX_PROJECTILES 240`, `MAX_PULSES 64`, `MAX_ACTIVE 80`, кэш резолвера по ревизиям; декоративные эффекты не являются авторитетными снарядами.
