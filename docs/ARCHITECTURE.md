# Технический дизайн
20.12.2026 | ACCEPTED SPECIFICATION 0.2 | Утверждено владельцем. Реализацию и проверку см. PROGRESS; численные значения — гипотезы для playtest.
Официальные источники (20.12): [Viewports](https://libgdx.com/wiki/graphics/viewports), [Scene2D UI](https://libgdx.com/wiki/graphics/2d/scene2d/scene2d-ui), [AssetManager](https://libgdx.com/wiki/managing-your-assets), [lifecycle](https://libgdx.com/wiki/app/the-life-cycle), [Android insets](https://developer.android.com/develop/ui/views/layout/edge-to-edge). Проверять конкретную версию API при реализации.

```mermaid
flowchart LR
 AndroidLauncher --> Game
 Lwjgl3Launcher --> Game
 Game --> Nav[Screen navigation & assets]
 Nav --> Screen[Stage + renderer + input]
 Screen --> App[Application commands]
 App --> Domain[BattleSimulation / Campaign]
 App --> Economy[Wallet / Progress / reward]
 Domain --> Catalog[ContentCatalog immutable]
 Economy --> Catalog
 App --> Save[SaveRepository]
 Domain --> Snapshot[Read-only BattleSnapshot]
 Snapshot --> Screen
 Domain --> Events[Presentation events]
 Events --> Screen
```
В core/com.niqzaz.lazykingdoms:
application (router and orchestration), screens (Boot/Home/Campaign/Preparation/Battle/Result/Development/Modes/Settings), battle (state, commands, simulation, snapshot), world (Cell/Grid/Route), content (definitions, loader/validator), synergy (Resolver/EffectRegistry), progression/economy (wallet, unlock, rewards, legacy, idle), persistence (repository/mapper/migrations), presentation (renderer/UI/VFX/audio). Добавлять пакеты только по вертикальному срезу. Settings/PAUSE могут быть overlay. AndroidLauncher передаёт insets/lifecycle через небольшой platform adapter, не доменная зависимость. 
ARCH-01: Game единственный владелец AssetManager и общих assets; Screen создан при переходе, dispose/clear input при уходе; pause/resume вперед текущему screen, dispose гарантирован один раз. Не статический AssetManager. Stage с Table и Skin; board viewport and UI viewport separation; InputMultiplexer first modal/Stage then world. Input unproject в координаты grid, y invert только в одном adapter (верхний row=0). Принятие touch commit на pointer up, номер pointer и одно действие/dispatch; немедленная блокировка repeat при save.

## ARCH-02: контракты
```text
Cell(col:int,row:int)
Route(cells: List<Cell>) -> validate / positionAt(distance)
Grid(w,h,path,blocked,occupants) -> validateBuildable(cell)
SlimeDefinition(id, element, damage, attacksPerSecond, range, manaCost, spriteId...)
FlowerDefinition(id, element, radius, manaCost)
EnemyDefinition(id, hp, speed, heartDamage, resistance, ...)
PlacedUnit(instanceId, definitionId, cell, paidMana, effectiveStats, nextAttackTick)
LevelDefinition(id, region, width,height,route,blocked,waves,startingMana,heartHP,unlocks)
WaveDefinition(groups[{enemyId,count,startTick,intervalTicks}], manaReward)
BattleState(runId, mode, epoch, phase, previousPhase, waveIndex, ticks, mana, heartHP,
            units, enemy state, spawn schedule, pendingGoldBonus, seed, equipped)
CommandResult(ok, code, userSafeMessage, snapshot)
BattleSimulation.dispatch(command) -> CommandResult
BattleSimulation.tick() -> immutable snapshot / event list
ProgressionService.commit(command, profileRevision) -> result / IO error
ContentCatalog.load()/validate() -> immutable data or diagnostics
SaveRepository.load()/commit(profile, expectedRevision) -> Success | Conflict | IO | Corrupt
```
Commands select preview = UI-only; domain Place(defId,cell), Move(instanceId,newCell), Remove(instanceId), StartWave, Pause, Resume, Speed(mode), GiveUp, Restart/FinishEndless app-level. Model validates ownership/unlock and phase; no negative balances, occupied cell duplicates, illegal route, duplicate instance IDs. Selection and gestures not authoritative. Record price paid per instance. Invalidate/recompute synergies only on place/remove/move. 
Snapshot lists immutable DTO views, not mutable collections; renderer reads, no domain mutation. VFX event queue with tick/index and id, dedup on UI; no damage from animation.

ARCH-03: fixed tick 1/30 s, integer ticks for spawn/cooldown/status duration, stable sorted instanceId. Attack period = round(30 / attacksPerSecond), min1; initialize cooldown 0, only set when valid attack. Render accumulator with max 0.25s elapsed and max 15 ticks/frame, ×2 multiplies simulated delta; excess backlog discard and log diagnostic (test equivalence only when no cap hit). Pause freezes accumulator and clears pending inputs. Spawn groups scripted; status pulses, move/exit, attack selection, primary hit/secondary/cooldown, kill/reward event, terminal. On death mark enemy dead immediately before processing next hit; on frame terminal after all tick actions, defeat priority. Available enemies stable ordering. 
Authoritative damage in fixed tick with epsilon definition (radius squared <= threshold), double stats finite; no cross-device byte determinism claims. Slow hit visuals interpolation independent of tick. Max active enemies and pending events cap from data, delay spawn rather than silently lose. 
ARCH-04: effect registry effectId -> function with explicit parameters, one active aura, event queue never recurses. RNG per run seeded; combat and incubator separate RNG, persist incubator counter. Auras computed on placement, stable comparator GD-13. Content JSON definitions immutable and validated before game. IDs stable lower_snake_case, catalog schemaVersion1, validate duplicate IDs, bounds, orthogonal route, path uniqueness, endpoint border, blocked disjoint, references, enum, min/max finite, tick timing, nonzero interval/count, registered effects, localization/asset presence before release.

```json
{"schemaVersion":1,"id":"quiet_path","width":8,"height":4,"route":[{"col":0,"row":1},{"col":1,"row":1},{"col":2,"row":1},{"col":3,"row":1},{"col":3,"row":2},{"col":4,"row":2},{"col":5,"row":2},{"col":6,"row":2},{"col":7,"row":2}],"blocked":[],"startingMana":140,"heartHP":20,"waveIds":["quiet_1","quiet_2","quiet_3"],"unlockIds":["water_slime","electric_flower","two_turns"]}
```
Пример сохраняет исходный CONTENT_SCHEMA с объектами {col,row}; добавить blocked на этапе LK-02, без двух форматов. Combat effects params and unlockConditions data, modes use same catalog.
 
## ARCH-05: состояния и навигация
```mermaid
stateDiagram-v2
 [*] --> PREP
 PREP --> RUNNING: start wave
 PREP --> PAUSED: pause remembers PREP
 RUNNING --> PAUSED: pause remembers RUNNING
 PAUSED --> PREP: resume PREP
 PAUSED --> RUNNING: resume RUNNING
 RUNNING --> PREP: cleared nonfinal wave / mana
 RUNNING --> VICTORY: final clear and HP>0
 RUNNING --> DEFEAT: HP<=0
 PREP --> FINISHED: voluntary Endless finish after threshold
 PREP --> ABORTED: confirm exit
 PAUSED --> ABORTED: confirm exit
 VICTORY --> [*]
 DEFEAT --> [*]
 FINISHED --> [*]
 ABORTED --> [*]
```
ABORTED terminal has no reward. Endless defeat eligible award conditional ECO-03. Restart discards run, creates new ID (no award), paid consumable not reused. 
```mermaid
sequenceDiagram
 participant U as Player
 participant S as Screen
 participant A as Application
 participant P as SaveRepository
 participant B as BattleSimulation
 U->>S: launch
 S->>A: bootstrap
 A->>P: load/validate
 P-->>A: profile or recovery
 A-->>S: Home/recovery
 U->>S: start level
 S->>A: StartRun
 A->>P: reserve monotonic runId + consume optional item
 P-->>A: commit OK
 A->>B: new run with frozen definitions
 U->>S: select card and cell
 S->>B: Place
 B->>B: guard + debit + place + recompute
 B-->>S: snapshot or reason
 U->>S: start wave
 S->>B: StartWave/tick
 B-->>A: terminal result
 A->>P: commit reward+receipt+unlocks
 P-->>A: durable result or retry
 A-->>S: result state
```

## ARCH-06: profile and saves
SchemaVersion1, profileId, revision, epoch, nextRunSeq, activeRun (nullable {runSeq,mode,levelId,seed,epoch,consumableUsed}), lastSettledRunSeq + lastSettlement (award amounts/status), permanent wallet gold/biomass/seeds, unlocked IDs and slime ranks, cleared level IDs in epoch, bestEndless per map and challenge best (bounded entries), legacyRanks, artifactUnlocks, elixirCount, tutorial flags, settings, incubatorCounter, lastIdleHighWater, backgroundIntervalStart/rateSnapshot, pendingIdleGold, idleRemainder. No unfinished battle snapshot in v1; on cold start if activeRun not settled, mark abandoned and clear; no retroactive reward. One active run at a time, monotonic runSeq; settlement guard activeRun.seq==result.runSeq and same epoch; same last receipt idempotently returns result; old IDs rejected. No unbounded battleId history. Incubator/purchase/Legacy command revision + transaction writing result token; repeated tap blocked until commit; on ambiguous post-IO retry read profile/revision and match token.
Atomic strategy: same-directory write temp and flush, parse+validate; preserve previous valid primary as backup via atomic replace where supported; move temp over primary with atomic filesystem operation where supported, re-read revision; fallback recoverable two-slot protocol if filesystem cannot guarantee replacement. Backup old committed state explicitly may lose last transaction if primary is corrupted; warn user and require old active-run handling (never pay an abandoned run). Keep corrupt bytes in recovery folder; reset only with explicit confirmation. Migrations: fixture versioned, validation after migration, unknown schema reject; missing profile generated once. Settings write separate commands in same profile revision, no silent data loss. Offline clock injected; on backwards time preserve high-water. Close persisted background interval and accrue pending only once on foreground; claim pending in separate atomic transaction (ECO-04). No anti-cheat claims for local storage, no backend.
 
V4-10B: текущая схема V5; `rebirthEarnedAt` — nullable ID впервые пройденного актуального финала в текущей эпохе (при миграции V1–V4 — фиксированный `thorn_front`). Право не зависит от длины каталога, сбрасывается атомарно с эпохой и начислением семян. Проверить checksum старой схемы до записи новой; миграционная транзакция сохраняет предшествующие байты backup. Исторические финалы сохраняются в CampaignLevel.rebirthMilestone. См. V4_10B_SAVES.md.

## ARCH-07: content and modes
Campaign unlock graph sequential. Endless uses generated wave spec for capped inputs with base template, not separate engine. MapGenerator(seed, constraints) pure Java bounded 100 attempts; dimensions safe e.g. 8×4, path len 8–16, cannot revisit, both endpoints on boundary, ≥8 buildable cells including ≥3 neighbors to route, each enemy group valid. Fallback authored layout with displayed seed and fallback note; deterministic fixed seed within version, version generation algorithm separately. Seed validator checks structure, not guaranteed win. Legacy reset is single profile transformation with epoch++, old rewards rejected; preserve unlocked IDs, historically opened sections, artifact IDs and clear elixirs and pending idle; document before confirm. 
Save/reward/retry command service only, no menus calling wallet setters. No DI/ECS/Box2D/server. 
ARCH-08: performance targets (measurement required): 60 FPS target, min30 on target Redmi Note 12 / lower tier test; p95 frame time≤33ms in representative scene, 15min sustained, memory working target ≤150MiB PSS, cold launch≤5s target, debug APK≤80MiB goal. Maintain atlas/sprite batching, no allocation heavy logging/textures per frame; cap active enemies 80 and particle count 120, animation/memory reuse after profiling. Instrument tick count, render frame histograms, spawned/active, asset load time, GC, no personal data. 
ARCH-09: one regression command core unit/JVM, desktop classes+smoke, Android assemble debug & install and smoke; wrapper generated official Gradle 8.13 (not invented). Needs JDK17, SDK36, build deps; APK only if actual build. Check on real device safe area, offline, pause, process kill, inputs, no duplicate award. CI gradle compile/tests and debug APK after successful local wrapper; manual device gate mandatory. Release instructions already in RELEASE.md; verify current Play policy separately before store preparation; no publishing or keys without authorization.

## ADR
| ID | Решение | Вариант и последствия / пересмотр |
|---|---|---|
| ADR01 | Existing core/android/lwjgl3 | Unity/движок не менять; пересмотр только incompatible build/course requirement |
| ADR02 | Pure Java fixed tick | render-driven logic rejected; stable tests, cap slow frame; пересмотр при profile evidence |
| ADR03 | one effect per slime; registry | stacking combinatorial explosion; revisit после 6 pairs regression |
| ADR04 | profile + monotonic receipts; abort on kill | full battle save сложнее, ясно предупреждать; revisit if user retention evidence |
| ADR05 | shared simulation all modes; bounded generator | отдельные engines rejected; validate content before launch |
| ADR06 | stage UI and viewport adapter | absolute pixels break density/insets; choose final viewport on device test |
| ADR07 | 4 currencies per owner, contextual display | absent currency in unrelated HUD; prevent economic dead ends through guaranteed unlock |

### LK-05 implementation note
ProfileService — single writer, game routes through commands. SaveRepository: same-directory verified temp with FileChannel.force(true), backup of previous validated commit, atomic move when supported, otherwise replace with verified backup; recover last valid backup with visible warning. Ambiguous IO after replace is resolved by reading exact next revision, not crediting again. Local corruption protection, not encryption/anti-cheat or a guarantee against hardware failure. Recovery may lose latest commit; abandoned active token is closed without reward.

### LK-07A.3a architecture note (0.10.0-dev)

- **Боевая модель (`core/.../battle/`)** остаётся чистой Java без `Gdx`/`Actor`/`Stage`/Android:
  - `BattleSimulation` — фиксированный тик 30 Гц; приватный `Projectile` (id, sourceId, type, targetId, baseDamage, rules-снимок, speed, x, y, ticksLeft); `Snapshot.projectiles` (`ProjectileView`) read-only; `impact()` — единственное место урона/смерти/награды/эффектов; `ProjectileCombatTest` (21) и `BattleSimulationTest` (7).
  - `Synergies` — M2-резолвер: вход `units`, выход `ActiveAuras`/`Link` с `rejected` причинами; компаратор priority↓/distance²↑/row/col/rule id; группы и уникальный `effectId`; `hypothetical`/`preview`/`changes` без мутаций; `RevisionCache` по ревизиям доски/раскладки; `SynergiesTest` (10), `SynergyMatrixTest` (7).
  - `PlacementSelection` — UI-состояние выбора/удержания/инспекции/пересадки; `preview(cell)` и `commitPreview()` с проверкой ревизий и `Quote`; `PreparationBoard` остаётся единственным авторитетом поля/маны; `PlacementInputTest` (26), `PreparationBoardTest` (25).
  - `DefenderType.projectileSpeed()` — единственный источник скоростей (9/8/7/15/13/6).
- **Контент:** `assets/content/synergies-v2.json` (schemaVersion 2, `ruleSetId lk07a3a.tier0.v2`) читается `SynergyCatalog.parseV2` (libGDX `JsonReader` только на границе контента). Парсер валидирует 24 правила tier 0, отвергает `tier != 0`, kind `form` и неизвестные kind; `deferredForms` (12 форм, 9 переработок, `PROPOSED`) не активны. v1 читается по-прежнему; `assets/content/synergies.json` не изменялся.
- **UI/рендер:** `PreparationScreen` (ввод, удержание `Motion.holdPreviewMillis()`, feedback `Motion.feedbackMillis()`, отмена по мультикасанию/`touchCancelled`/`pause`/`resize`, инспекция, широкая/компактная компоновка), `BoardRenderer` (призрак, радиус, снаряды, импульсы, точки уровня), `Motion` (reduced-motion, конфигурируемые тайминги), `FoundationScreen` (переключатель «Меньше анимаций»).
- **Баланс:** `balance/BalanceHarness` + задача `:core:balance`; четыре baseline (A — `instantDamage`, B/C/D — реальный полёт) на одной `BattleSimulation`; выход `evidence/lk07a3a/balance/` (CSV/JSON/Markdown).
- **Сборка/подпись:** `scripts/sign-dev-apk.ps1` (и `.sh`) — обёртка над `zipalign`/`apksigner` с проверкой SHA-256 сертификата и запретом перезаписи; каталог ключа только через `LK_DEBUG_SIGNING_DIR`/параметр; секреты в репозиторий не входят. Скрипт `.ps1` требует JDK 17 в окружении (в дочернем PowerShell без явного `JAVA_HOME` возможен захват Java 8 — зафиксировано в `docs/PROGRESS.md`).
- **ADR-обновления:** ADR03 («one effect per slime») заменён для tier 0 решением D31/D46 (M2, до 2 аур, группы, уникальный `effectId`) — см. `docs/DECISIONS.md`; ADR02 подтверждён (фиксированный тик, снаряды — часть симуляции, не рендера); новые решения D41–D49.
- **Не реализовано (следующие срезы):** формы tier 1 (`.3b`) и их статусы/снаряды, ступень 2 (`.3c`), Гримуар (`.3d`), обобщённый hook-API `ON_*`, `ruleSetId`-рекорды, сохранение reduced-motion в профиль, выделенный балансовый тюнинг (`LK-07A.4`).

### LK-07A.3a.1 architecture note (0.11.0-dev)

- **Ввод и перетаскивание:** `battle/PlacementGesture` (чистый Java, без `Gdx`/`Actor`/`Stage`/Android) — автомат `IDLE/PRESSED/HOLD_PREVIEW/DRAGGING_UNIT/CANCELLED`, события `HOLD_PREVIEW`, `DRAG_STARTED`, `DRAG_UPDATED`, `DRAG_CANCELLED`, `SWIPE_CANCELLED`, `TAP`, `HOLD_COMMIT`, `DRAG_COMMIT`, `DRAG_REJECTED`. `PlacementSelection` получил `Mode.DRAGGING`, `movingSelection()`, `beginDrag(unitId, from)`, `cancelDrag()` (восстанавливает прежний `INSPECT`/`IDLE`); `commitPreview()` по-прежнему проверяет снимок поля, `boardRevision`, `layoutRevision` и `Quote`. `PreparationScreen` только транслирует события в UI/сообщения; авторитет — `PreparationBoard` (`canMove`/`move`). `PlacementDragTest` (18), `PlacementInputTest` (26), `PreparationBoardTest` (25).
- **Визуальный слой:** `ui/DesignTokens` (статические токены палитры/состояний/отступов/радиусов/шрифтов/таймингов; read-only по соглашению), `ui/BattleLayout` (чистая модель компоновки: высота 720, ширина 960…1760, широкая при ≥ 1279 и ≥ 640 dp, поля 230/24, пол 164/204, потолок 606; `BattleLayoutTest` 4), `ui/MenuStyle` (панели/кнопки/карточки `primary/selected/disabled`, загрузка реестра с fallback на пустой реестр, `assetStatus()`, `defenderAssetId()`, `defenderIcon()` — PNG при реальном наличии файла, иначе процедурная иконка), `presentation/BoardRenderer` (токены, GL blending, подъём/тень/контур, призрак, подсветка, проекция связей и потерянных связей, метки радиуса).
- **Ассеты:** `assets/content/asset-registry.json` (schemaVersion 1, 83 записи) + `ui/AssetRegistry` (строгий парсер, `Entry.anchorYLibGdx()/originX()/originY()/scaledWidth()/scaledHeight()`, `resolve`/`resolveAll`/`presentCount` по предикату существования файла, `State.PRESENT/FALLBACK`, ошибки парсинга libGDX оборачиваются в `IllegalArgumentException`); `AssetRegistryTest` (6). Статусы записей — `AWAITING_EXPORT`/`PROPOSED`; наличие определяется файлом, а не статусом. Документы: `ASSET-PIPELINE.md`, `ASSET-REGISTRY.md`, `FIGMA-IMPORT.md`. Интеграция реальных PNG/TTF — `.3a.2` (не блокирует механики).
- **Профиль:** `Profile.reducedMotion` (совместимый конструктор; `ProfileCodec` пишет `settings.reducedMotion` только при `true`, читает по умолчанию `false`), `ProfileService.setReducedMotion`; `LazyKingdomsGame` синхронизирует `Motion` при загрузке/создании профиля; `FoundationScreen` показывает ошибку сохранения. `ProfilePersistenceTest` — 21 (включая 2 новых теста сохранения/совместимости reduced-motion).
- **Сборка/подпись:** `scripts/sign-dev-apk.ps1` и `.sh` определяют JDK ≥ 17 (`-JavaHome` → `LK_JAVA_HOME` → `JAVA_HOME` → `java` в PATH, проверка `java -version`), экспортируют `JAVA_HOME`/`PATH` только дочерним процессам, проверяют `apksigner --version`, v2+v3, SHA-256 сертификата, `zipalign -c -P 16 4`, package/version через `apkanalyzer`; отказываются перезаписывать выход и печатать пароль. `android/build.gradle` — `versionCode 11`, `versionName '0.11.0-dev'`.
- **Тесты:** `:core:test` — 185 (14 прежних suite без изменений + `PlacementDragTest` 18, `AssetRegistryTest` 6, `BattleLayoutTest` 4, `ProfilePersistenceTest` 21); `FoundationSmoke` расширен случаями 201–234 (все 199 прежних случаев сохранены).
- **Не реализовано (следующие срезы):** интеграция реальных PNG/TTF и ninepatch/skin (`.3a.2`), формы tier 1 (`.3b`), ступень 2 (`.3c`), Гримуар (`.3d`), обучение drag и финальный баланс (`LK-07A.4`), звук, `ruleSetId`-рекорды; внешнее исследование референсов фазы 1 не документировано.

## V4-05 · Формат профиля 2

ProfileCodec проверяет контрольную сумму v1 в прежнем порядке полей до миграции. SaveRepository записывает v2 с увеличением ревизии и резервной копией v1. Для v0 действует прежний разбор с переходом в текущую версию. В новом поле incubator хранятся остатки по идентификаторам коконов и одна необязательная ячейка с версией рецепта, типом кокона, ID результата и временем окончания в миллисекундах Unix. У старого профиля запас пуст, прежний счётчик сохранён.

ProfileService проверяет ревизию и отсутствие активного боя. Покупка меняет кошелёк и запас одной записью. Старт уменьшает запас, увеличивает счётчик и фиксирует результат в той же записи. Получение сверяет часы и владение, выдаёт вид либо биомассу и освобождает ячейку одним коммитом. Повторный запрос со старой ревизией отклоняется. Смена настроек, бой и перезапуск сохраняют ячейку. Системные часы локальны. Перевод назад не даёт досрочную награду, перевод вперёд может ускорить таймер.

## V4-06 · Профиль v3

Laboratory хранит эссенцию, количества эликсиров и необязательный Job. Рецепт задаёт стоимость и длительность. ID заказа равен ревизии запуска. ProfileService.startRecipe списывает вход и создаёт заказ одной записью. claimRecipe проверяет ревизию, идентификатор и время, добавляет результат и одновременно очищает ячейку. При переводе часов назад досрочной выдачи нет. Доверие к системным часам допускает ускорение переводом вперёд.

Для v1 и v2 ProfileCodec сначала проверяет контрольную сумму по прежней схеме. Старый elixirCount соответствует «Изобилию». Сохраняется совместимость с прежними квитанциями с consumableUsed. В v3 счётчик маны сверяется с инвентарём, прочие эликсиры явно названы в Run. Запуск записывает попытку и один расход вместе. PreparationScreen применяет стартовую ману, BattleSimulation фиксирует здоровье, урон и силу аур. Настройки, инкубатор, бой и получение наград сохраняют активный заказ.

## V4-07 · Кампания и профиль v4

CampaignLevel задаёт порядок миссий, идентификаторы и награды. Существующие шесть ID сохраняют прежние позиции. LevelLayout загружает старые и новые дорожные сетки. Каталог волн кампании переведён на схему 2. Для прежних групп указан нулевой маршрут. На новых картах каждый вход имеет собственное расписание, а пути заканчиваются в общей клетке сердца.

EndlessWaves получает число входов из сетки. Каждая группа делится между дорогами, лишние враги по очереди достаются разным входам. Шаг внутри каждой части увеличивается пропорционально числу входов, что сохраняет длительность группы. В конце каждой десятой волны на картах с несколькими подходами появляется босс. Полное расписание заранее не хранится.

ProfileService.finishCampaign берёт количество прорывов из завершённой симуляции. Лучший результат хранится в Progress.bestStars и меняется в одной записи с наградой. При загрузке старых профилей проверяется исходная контрольная сумма. Ранее пройденные уровни без статистики считаются пройденными на одну звезду. Отдельной выдачи золота за звёзды нет.

## V4-08 · сохранение и эпохи
ProfileService применяет learn и rebirth через development(revision), проверку условий и один commit. Идентификатором одноразового действия служит пара profileId и revision в сравнении ожидаемого профиля. При активном бое изменение запрещено. Последняя квитанция и nextRunSeq сохраняют порядок попыток. Счётчик инкубатора сохраняется, его содержимое очищается. Формат v4 уже хранит epoch, legacyRanks, исторические флаги и рекорды. Увеличена допустимая длина карты узлов с 3 до 32. Миграции v1–v3 остаются прежними. Старые идентификаторы артефактов остаются без конвертации до появления таблицы соответствий.

Era строит дополнительные ветки до существующей дороги и оборачивает WaveSource кампании. Параметры боя вычисляются при создании, привязаны к Run.epoch и не перечитываются из меню во время волны. Повтор использует прежнюю геометрию. Oak объединяет постоянные ключи, зависимости, расчёт наград и цен UI с командами локального профиля.

## V4-09 · Garden и GardenMenu
Garden вычисляет прогресс по карте, коллекции, счётчику инкубатора, рекордам и эпохе. GardenMenu строит карточки из текущего профиля и SynergyCatalog. ProfileService меняет баланс и отметку quest_* одной ревизией, отбрасывает устаревшие команды. Флаги заданий и garden_tips_off записываются в существующее поле tutorialFlags версии 4. Они переживают перерождение.

При pause записывается начало одного интервала. При resume или загрузке после прерывания процесса сервис закрывает его ровно один раз. Верхняя отметка времени не убывает, остаток хранится в единицах золото × мс до деления на 3 600 000. Время в активной игре не учитывается. В рамках активной попытки можно закрыть интервал без изменения run, забрать доход разрешено между боями. Если ОС завершила процесс до сохранения pause, интервал не учитывается. Локальные часы не дают защиты от намеренного перевода вперёд.

## 28.12.2026 · [ALPHA](ALPHA_AUDIT.md)

Постраничный выбор специалистов по шесть, динамический финал и проверка каталогов в ExpansionContractTest. Перед расширением сохранить право на перерождение у старых профилей. Макет дуба пока на 15 узлов.

### V4-11A · расширение
CampaignLevel добавляет шесть ID в конец, номера 1–12/награды неизменны. Era добавляет валидные третьи маршруты, CampaignPacing не меняет суммарную ману. EnemyType.WARDEN переиспользует авторитетный таймер фаз, особая сила щита в BattleSimulation, HUD из snapshot. Схема сохранения v5 не меняется: исторический thorn_front и новый shield_gorge — milestone ID. Challenge/Endless алгоритмы сохранены. См. V4_11A_CAMPAIGN.md.

## V4-12H · границы заказа

- `RoyalOrder` хранит три стабильных ключа и геометрию по семени. Вложенная запись `Mission` отдаёт волны через `WaveSource`, тип защиты, текст разведки и предложенный набор. Совпадение семени с испытанием не меняет его волны или таблицу рекордов.
- `PreparationBoard` получает реальные ранги для форм. У `BattleSimulation` отдельная копия силы атаки с нижней границей 5 только для заказов. В момент каждого попадания учитываются фаза цели и исходный вид источника. Для Хранителя множитель равен отношению базового урона на ранге 3 к урону на текущем ранге силы, если тот выше 3. Обычная защита остаётся значением по умолчанию.
- `ProfileService` проверяет режим ORDER, эпоху, отряд, ID, семя, право на второй бой и запас места под метки. Доход за вторую победу на дороге, квитанция попытки и флаги `royal_v1_<road>_<a|b>` и `_clean` записываются вместе. Флаги хранятся в существующем множестве `Meta.tutorialFlags` профиля v5. Повторная обработка той же попытки возвращает квитанцию. Старым профилям не нужны новые поля. Обратная загрузка новой активной попытки в старом APK не проверялась.
- Для QA `OrderLab` открывает соседний каталог `royal-orders-lab` с собственным профилем. Вход доступен по маркеру в Android debug assets или через тестовый каталог desktop. Рабочий профиль не копируется. [Команды и ограничения](V4_12H_ORDERS.md).
