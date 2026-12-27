# ELEMENTAL MATRIX — матрица 6 × 6 (36 клеток)

**Статус:** `RESEARCH_ACCEPTED_WITH_REVISIONS` (D29–D40) и **частично реализовано**: срез LK-07A.3a (`0.10.0-dev`, ветка `feature/lk-07a-elemental-evolution`, 23.12.2026) реализует 24 клетки tier 0 (18 прививок + 6 резонансов), M2-резолвер (2 ауры, приоритеты, группы, причины отказа), реальный полёт снарядов и эффекты в момент попадания. 12 форм ступени 1 и 9 семантических переработок остаются `PROPOSED`; ступень 2 — гипотеза; ступень 3 — `EXTENDED_ONLY`. Исходное исследование — ветка `research/elemental-evolution` (коммит `bcf203e`), машиночитаемые данные: [`research/synergies/data/elements.json`](research/synergies/data/elements.json), [`recipes.json`](research/synergies/data/recipes.json), [`combinations.csv`](research/synergies/data/combinations.csv), черновик [`synergies-v2.proposal.json`](research/synergies/data/synergies-v2.proposal.json). Рантайм-каталог: [`assets/content/synergies-v2.json`](assets/content/synergies-v2.json).

## 1. Идея

- **Строки** — 6 базовых слизней (Огонь, Вода, Природа, Молния, Свет, Тьма), **столбцы** — 6 цветов. Слизень получает эффект от **цветка-соседа** по 8 соседним клеткам (как в LK-07/LK-07A.1).
- Каждая из **36** направленных клеток `(слизень, цветок)` — ровно одно правило.
- **18 прививок** (grafts) — это 18 значимых пар [`LK07A-Combat-Design.md`](LK07A-Combat-Design.md) §2: 6 действующих правил LK-07 (сохранены без изменений: клетка, эффект, приоритет 10, параметры) + 12 новых на тех же 6 примитивах (`ignite`, `chain`, `critical`, `explosion`, `vampirism`, `gold_vein`) с приоритетом 5;
- **12 форм ступени 1** (forms) заполняют 12 пустых клеток «—» дизайна: по две новые формы на каждый вид слизня; качественно новые эффекты (Пар, Пепел, Призма, Омут, Пожар, Роща, Спора, Гроза, Плазма, Солнечный залп, Увядание, Теневые оковы) и приоритет 20 — **предложение** (D-гипотеза) с предложенными параметрами; в бою их нет;
- **6 чистых резонансов** (affinities) занимают оставшиеся 6 пустых клеток — диагональ «слизень + одноимённый цветок»: `pure_resonance` — +25% к базовому урону и +10% к радиусу. Приоритет 0: резонанс занимает слот только после форм и прививок (предложение);
- **6 кандидатов ступени 2** — только гипотеза-подсказка (см. §5); **4 кандидата ступени 3** — `EXTENDED_ONLY`, без параметров.

Обозначения в матрице: **◆** — чистый резонанс (приоритет 0), **◇** — форма ступени 1 (приоритет 20), **★** — действующее правило LK-07 (приоритет 10), без знака — новая прививка (приоритет 5).

## 2. Матрица 6 × 6

| Слизень ↓ / Цветок → | Огонь | Вода | Природа | Молния | Свет | Тьма |
|---|---|---|---|---|---|---|
| **Огонь** | Резонанс ◆ | Пар ◇ | Поджог ★ | Цепь | Крит | Пепел ◇ |
| **Вода** | Поджог | Резонанс ◆ | Крит | Цепь ★ | Призма ◇ | Омут ◇ |
| **Природа** | Пожар ◇ | Исцел. ★ | Резонанс ◆ | Взрыв | Роща ◇ | Крит |
| **Молния** | Взрыв | Гроза ◇ | Спора ◇ | Резонанс ◆ | Крит ★ | Жила |
| **Свет** | Солн. залп ◇ | Крит | Исцел. | Плазма ◇ | Резонанс ◆ | Жила ★ |
| **Тьма** | Взрыв ★ | Исцел. | Увядание ◇ | Оковы ◇ | Поджог | Резонанс ◆ |

Итого: 18 прививок (6 ★ + 12 новых), 12 форм ◇, 6 резонансов ◆. Все 6 действующих клеток LK-07 на месте: Огонь+Природа, Вода+Молния, Природа+Вода, Молния+Свет, Свет+Тьма, Тьма+Огонь.

## 3. Правило разрешения

Основа (два слота, разные эффекты, сортировка, группы, приоритеты 10/5, запрет Цепи и Взрыва вместе) уже задана в [`LK07A-Combat-Design.md`](LK07A-Combat-Design.md) §3 («Выбор связей», «Эффекты и порядок расчёта»). Исследование подтверждает её как модель M2 (4,20 из 5). Новые элементы предложения: приоритет форм 20, резонанса 0 и кандидатов ступени 2 — 30 (только подсказка); отдельные группы у форм.

1. Для каждого слизня собрать всех цветов-соседей (8 клеток, расстояние Чебышёва = 1), для которых есть правило матрицы.
2. Отсортировать кандидатов: **приоритет правила DESC → расстояние² ASC → строка цветка ASC → столбец цветка ASC → ID правила ASC**. Порядок постановки объектов на поле не влияет.
3. Идти по списку и брать кандидата, только если: (а) у слизня ещё меньше **2** активных связей; (б) эффект (`effectId`) ещё не выбран; (в) группа эффекта (`group`) ещё не занята. Иначе кандидат попадает в **отклонённые** с причиной `cap` / `duplicate` / `group`.
4. Группы: `burn` (Поджог), `secondary` (**Цепь и Взрыв вместе — взаимоисключающие**), `crit`, `heal`, `gold`, `affinity`; каждая из 12 форм — в собственной группе `form_<id>`, поэтому две разные формы на одном слизне допустимы (это нужно для кандидатов ступени 2 «Сверхновая» = Солнечный залп + Плазма и «Смог» = Пепел + Пар).
5. Приоритеты: формы 20 → legacy LK-07 10 → новые прививки 5 → резонанс 0 → кандидаты ступени 2 — 30 (только подсказка, в бою не исполняется).
6. При удалении цветка освободившийся слот занимает следующий кандидат из отсортированного списка; «доусиления» и скрытых бонусов нет. Одинаковые цветы не складываются (второй источник того же эффекта отклоняется как `duplicate`).
7. Бой замораживает тот же результат разрешения на старте волны; предпросмотр и бой используют один код.

Для сравнения: в живой игре LK-07A.1 `Synergies.resolve` берёт **одну** лучшую связь по тому же порядку сортировки. Расширение v1 → v2 не меняет ни одну из 6 действующих клеток.

## 4. Все 36 клеток с параметрами (гипотеза)

Параметры — предложенные значения для проверки в `BattleSimulation` после одобрения; не являются реализованными или утверждёнными числами. Обоснование и формулы — в [`research/synergies/BALANCE.md`](research/synergies/BALANCE.md).

### Огонь

| Цветок | ID | Тип | Эффект | Приоритет | Группа | Параметры |
|---|---|---|---:|---|---|
| Огонь | `fire_fire_resonance` | резонанс ◆ | «Чистое пламя» Резонанс (`pure_resonance`) | 0 | `affinity` | damageBonus=0.25, radiusBonus=0.1 |
| Вода | `fire_water_steam` | форма ◇ | «Пар» Пар (`steam`) | 20 | `form_steam` | splashRatio=0.5, splashRadius=0.9, maxTargets=2, slowRatio=0.2, slowTicks=30 |
| Природа | `fire_nature` | прививка, legacy LK-07 ★ | Поджог (`ignite`) | 10 | `burn` | ratio=0.35, tickInterval=30, durationTicks=90 |
| Молния | `fire_electric` | прививка, новая | Цепь (`chain`) | 5 | `secondary` | ratio=0.5, radius=2.0, maxTargets=2 |
| Свет | `fire_light` | прививка, новая | Крит (`critical`) | 5 | `crit` | chance=0.3, multiplier=2.0 |
| Тьма | `fire_dark_ash` | форма ◇ | «Пепел» Пепел (`ash`) | 20 | `form_ash` | markBonus=0.12, markTicks=60, spreadRadius=1.2, spreadTargets=1 |

### Вода

| Цветок | ID | Тип | Эффект | Приоритет | Группа | Параметры |
|---|---|---|---:|---|---|
| Огонь | `water_fire` | прививка, новая | Поджог (`ignite`) | 5 | `burn` | ratio=0.35, tickInterval=30, durationTicks=90 |
| Вода | `water_water_resonance` | резонанс ◆ | «Чистый поток» Резонанс (`pure_resonance`) | 0 | `affinity` | damageBonus=0.25, radiusBonus=0.1 |
| Природа | `water_nature` | прививка, новая | Крит (`critical`) | 5 | `crit` | chance=0.3, multiplier=2.0 |
| Молния | `water_electric` | прививка, legacy LK-07 ★ | Цепь (`chain`) | 10 | `secondary` | ratio=0.5, radius=2.0, maxTargets=2 |
| Свет | `water_light_prism` | форма ◇ | «Призма» Призма (`prism`) | 20 | `form_prism` | bounceRatio=0.45, bounceRange=1.8, returnRatio=0.25, maxBounces=2 |
| Тьма | `water_dark_whirlpool` | форма ◇ | «Омут» Омут (`whirlpool`) | 20 | `form_whirlpool` | everyNth=4, pullBack=0.35, radius=1.2, slowRatio=0.25, slowTicks=45, icdTicks=45 |

### Природа

| Цветок | ID | Тип | Эффект | Приоритет | Группа | Параметры |
|---|---|---|---:|---|---|
| Огонь | `nature_fire_wildfire` | форма ◇ | «Пожар» Пожар (`wildfire`) | 20 | `form_wildfire` | burnRatio=0.3, burnTicks=60, spreadRatio=0.3, spreadTicks=45, spreadRadius=1.5, spreadTargets=2, maxGeneration=2 |
| Вода | `nature_water` | прививка, legacy LK-07 ★ | Исцел. (`vampirism`) | 10 | `heal` | ratio=0.2, intervalTicks=90, cap=3 |
| Природа | `nature_nature_resonance` | резонанс ◆ | «Чистая природа» Резонанс (`pure_resonance`) | 0 | `affinity` | damageBonus=0.25, radiusBonus=0.1 |
| Молния | `nature_electric` | прививка, новая | Взрыв (`explosion`) | 5 | `secondary` | ratio=0.4, radius=1.5, maxTargets=4 |
| Свет | `nature_light_grove` | форма ◇ | «Роща» Роща (`grove`) | 20 | `form_grove` | shieldEveryTicks=60, maxShield=2, absorbPerShield=1 |
| Тьма | `nature_dark` | прививка, новая | Крит (`critical`) | 5 | `crit` | chance=0.3, multiplier=2.0 |

### Молния

| Цветок | ID | Тип | Эффект | Приоритет | Группа | Параметры |
|---|---|---|---:|---|---|
| Огонь | `electric_fire` | прививка, новая | Взрыв (`explosion`) | 5 | `secondary` | ratio=0.4, radius=1.5, maxTargets=4 |
| Вода | `electric_water_storm` | форма ◇ | «Гроза» Гроза (`storm`) | 20 | `form_storm` | everyNth=3, strikeRadius=1.0, strikeRatio=0.7, maxTargets=4, slowRatio=0.15, slowTicks=30 |
| Природа | `electric_nature_spore` | форма ◇ | «Спора» Спора (`spore`) | 20 | `form_spore` | maxStacks=3, stackTicks=90, burstRatio=0.6, splashRatio=0.3, splashRadius=1.0, maxSplashTargets=2, stunTicks=15 |
| Молния | `electric_electric_resonance` | резонанс ◆ | «Чистая молния» Резонанс (`pure_resonance`) | 0 | `affinity` | damageBonus=0.25, radiusBonus=0.1 |
| Свет | `electric_light` | прививка, legacy LK-07 ★ | Крит (`critical`) | 10 | `crit` | chance=0.3, multiplier=2.0 |
| Тьма | `electric_dark` | прививка, новая | Жила (`gold_vein`) | 5 | `gold` | ratio=0.5, cap=50 |

### Свет

| Цветок | ID | Тип | Эффект | Приоритет | Группа | Параметры |
|---|---|---|---:|---|---|
| Огонь | `light_fire_solar_flare` | форма ◇ | «Солнечный залп» Солн. залп (`solar_flare`) | 20 | `form_solar_flare` | maxCharges=3, burstRadius=1.5, primaryRatio=1.2, splashRatio=0.6, maxSecondary=4 |
| Вода | `light_water` | прививка, новая | Крит (`critical`) | 5 | `crit` | chance=0.3, multiplier=2.0 |
| Природа | `light_nature` | прививка, новая | Исцел. (`vampirism`) | 5 | `heal` | ratio=0.2, intervalTicks=90, cap=3 |
| Молния | `light_electric_plasma` | форма ◇ | «Плазма» Плазма (`plasma`) | 20 | `form_plasma` | lineLength=2.5, lineWidth=0.4, pierceRatio=0.55, maxTargets=3 |
| Свет | `light_light_resonance` | резонанс ◆ | «Чистый свет» Резонанс (`pure_resonance`) | 0 | `affinity` | damageBonus=0.25, radiusBonus=0.1 |
| Тьма | `light_dark` | прививка, legacy LK-07 ★ | Жила (`gold_vein`) | 10 | `gold` | ratio=0.5, cap=50 |

### Тьма

| Цветок | ID | Тип | Эффект | Приоритет | Группа | Параметры |
|---|---|---|---:|---|---|
| Огонь | `dark_fire` | прививка, legacy LK-07 ★ | Взрыв (`explosion`) | 10 | `secondary` | ratio=0.4, radius=1.5, maxTargets=4 |
| Вода | `dark_water` | прививка, новая | Исцел. (`vampirism`) | 5 | `heal` | ratio=0.2, intervalTicks=90, cap=3 |
| Природа | `dark_nature_wither` | форма ◇ | «Увядание» Увядание (`wither`) | 20 | `form_wither` | maxStacks=5, perStackBonus=0.08, stackTicks=90 |
| Молния | `dark_electric_shadow_bind` | форма ◇ | «Теневые оковы» Оковы (`shadow_bind`) | 20 | `form_shadow_bind` | everyNth=4, rootTicks=21, icdTicks=60 |
| Свет | `dark_light` | прививка, новая | Поджог (`ignite`) | 5 | `burn` | ratio=0.35, tickInterval=30, durationTicks=90 |
| Тьма | `dark_dark_resonance` | резонанс ◆ | «Чистая тьма» Резонанс (`pure_resonance`) | 0 | `affinity` | damageBonus=0.25, radiusBonus=0.1 |

## 5. Ступень 2 — кандидаты-гипотезы (в бою не действуют)

Кандидат «активируется», если у слизня одновременно активны **оба** родительских правила ступени 1 (значит, рядом два разных цветка). В прототипе это показывается только как подсказка. **В текущих числах заменять родителей формой ступени 2 нельзя:** аналитическая проверка показала, что все боевые кандидаты слабее суммы родителей (`BALANCE.md` §8; `balance/tier2.json`).

| Кандидат | Слизень | Цветы | Родители (оба активны) | Приоритет | Параметры |
|---|---|---|---|---:|---|
| **Грозовая туча** (`thundercloud`) | Огонь | Вода, Молния | `fire_water_steam` (Пар) + `fire_electric` (Цепь) | 30 | splashRatio=0.45, splashRadius=1.1, slowRatio=0.2, slowTicks=30, everyNth=3, chainRatio=0.45, chainRadius=2.5, chainTargets=3 |
| **Древо жизни** (`tree_of_life`) | Природа | Свет, Вода | `nature_light_grove` (Роща) + `nature_water` (Исцеление) | 30 | healRatio=0.25, healCap=4, shieldEveryTicks=45, maxShield=3 |
| **Аврора** (`aurora`) | Вода | Свет, Молния | `water_light_prism` (Призма) + `water_electric` (Цепь) | 30 | bounceRatios=[0.4, 0.55, 0.7], bounceRange=2.0, maxBounces=3 |
| **Сверхновая** (`supernova`) | Свет | Огонь, Молния | `light_fire_solar_flare` (Солнечный залп) + `light_electric_plasma` (Плазма) | 30 | maxCharges=4, burstRadius=1.8, primaryRatio=1.5, splashRatio=0.8, maxSecondary=5 |
| **Смог** (`smog`) | Огонь | Тьма, Вода | `fire_dark_ash` (Пепел) + `fire_water_steam` (Пар) | 30 | splashRatio=0.35, splashRadius=1.2, markBonus=0.15, markTicks=60, slowRatio=0.2, slowTicks=30 |
| **Трясина** (`mire`) | Вода | Тьма, Природа | `water_dark_whirlpool` (Омут) + `water_nature` (Крит) | 30 | everyNth=3, radius=1.4, pullBack=0.3, rootTicks=15, slowRatio=0.25, slowTicks=45 |

Известные пробелы параметров (должны быть заданы до любой реализации): у `thundercloud` и `smog` нет предела числа целей для splash (`splashTargets`; в расчёте принято 2); для `aurora` не формализована семантика отскоков (принято: i-й отскок получает `bounceRatios[i]`, возвратного удара нет).

### Ступень 3 — только `EXTENDED_ONLY` (без механик)

| Кандидат | Родитель | Статус |
|---|---|---|
| Гнев небес (`wrath_of_heaven`) | `thundercloud` (Грозовая туча) | EXTENDED_ONLY |
| Мировое древо (`world_tree`) | `tree_of_life` (Древо жизни) | EXTENDED_ONLY |
| Гиперновая (`hypernova`) | `supernova` (Сверхновая) | EXTENDED_ONLY |
| Топь без дна (`bottomless_mire`) | `mire` (Трясина) | EXTENDED_ONLY |

## 6. Что проверено машинно

```powershell
python research/synergies/data/validate_matrix.py
```

Ожидаемый вывод (фактический на 21.12.2026): `OK: 36/36 cells declared {'graft': 18, 'form': 12, 'affinity': 6}` и `legacy preserved: 6 / 6`. Валидатор сверяет: 36 уникальных клеток, по 6 на строку и столбец, 18+12+6, 6 legacy-правил совпадают с `assets/content/synergies.json` по эффекту, приоритету и параметрам, параметры в заданных границах, ссылки ступеней 2–3 корректны, диагональ = чистый резонанс.

## 7. Что из этого — факт, а что — гипотеза

| Часть | Уровень | Комментарий |
|---|---|---|
| 6 старых правил и их параметры | факт (код + `assets/content/synergies.json`) | сохраняются 1-в-1 |
| 12 новых прививок на 6 примитивах | гипотеза (D) | механика примитивов уже есть; новые только клетки и приоритеты 5 |
| 6 резонансов (+25% урона, +10% радиуса) | гипотеза (D) | требует модификатора урона/радиуса в бою |
| 12 форм и их параметры | гипотеза (D) | 9 форм требуют новых состояний/статусов врага или геометрии; формулы — в `BALANCE.md` |
| Кандидаты ступени 2 | гипотеза, **не готова к бою** | слабее суммы родителей; нужна переработка (надстройка с лимитом / перебалансировка / только утилита) |
| Ступень 3 | заглушка-пометка | `EXTENDED_ONLY`, вне MVP и RECOMMENDED |

## 8. Статус реализации (LK-07A.3a, 0.10.0-dev, 23.12.2026)

| Часть матрицы | Клеток | Статус | Где |
|---|---:|---|---|
| Legacy 6 (приоритет 10) | 6 | `IMPLEMENTED`, `TESTED` (JVM + GL smoke) | `assets/content/synergies-v2.json`, `SynergyCatalog.parseV2`, `Synergies`, `BattleSimulation`; `SynergyMatrixTest`, `SynergiesTest`, `ProjectileCombatTest` |
| 12 прививок (приоритет 5) | 12 | `IMPLEMENTED`, `TESTED` | те же файлы; 9 из 12 клеток имеют `PROPOSED`-альтернативу в `deferredForms.semanticReworks` (Кипение, Цветение, Грозовые корни, Ядовитые тернии, Электрическая сеть, Теневая молния, Преломление, Поглощение, Затмение), в игре пока действует примитив |
| 6 чистых резонансов (приоритет 0) | 6 | `IMPLEMENTED`, `TESTED`; числа `+25%`/`+10%` — гипотеза, не плейтест | `Synergies` (`pure_resonance`), `BattleSimulation` (множитель при выстреле), `SynergyMatrixTest` (реальный бой: 20 → 25 урона, радиус ×1.1) |
| 12 форм ступени 1 (приоритет 20) | 12 | `PROPOSED` (только метаданные `deferredForms.forms`); рантайм отвергает `kind=form`, `tier!=0` | `ProposalValidationTest.runtimeParserRejectsFormRuleFormEffectAndWrongTier`; реализация — LK-07A.3b |
| 9 семантических переработок (D30) | — | `PROPOSED` (метаданные и тесты наличия) | `ProposalValidationTest.nineOwnerDirectedSemanticReworksAreDocumentedAsProposedOnly` |
| Ступень 2 (6 кандидатов) | 6 | гипотеза, не готова к бою | `tier2Proposal` в proposal JSON; LK-07A.3c |
| Ступень 3 (4 кандидата) | 4 | `EXTENDED_ONLY`, без параметров | не реализуется |

Итог: **24 из 36 клеток активны** (18 прививок + 6 резонансов), M2-резолвер работает (до 2 аур, группы, приоритеты 20/10/5/0, причины отказа), 12 клеток форм — следующий срез. Статусы: `IMPLEMENTED`/`TESTED` локально; `VERIFIED` (локальная сборка/тесты/APK) — для среза .3a; `ACCEPTED` не выставлен до ручной проверки владельцем. Детали реализации и происхождение — [`ELEMENTAL-IMPLEMENTATION-REPORT.md`](ELEMENTAL-IMPLEMENTATION-REPORT.md).
