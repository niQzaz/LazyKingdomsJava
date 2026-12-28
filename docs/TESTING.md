# Верификация проектирования / матрица требований
20.12.2026 | ACCEPTED SPECIFICATION 0.2 | Утверждено владельцем. Реализацию и проверку см. PROGRESS; численные значения — гипотезы для playtest.
Требования существующего BACKLOG и T01..T14 не отменять. Ниже дополнительная трассировка; статус SPEC = описано и согласовано между документами, NOT_RUN = необходима проверка реализации. Реальные тесты после Gate и на каждом LK.

| Requirement ID | Документ | Экран/система | UI состояние/правило | Тест (ожидание) | Статус/этап |
|---|---|---|---|---|---|
| GD-01 | GDD | Home/Map/Result | Continue/next | clean start, unlock, возврат | SPEC/NOT_RUN LK-06 |
| GD-02 | GDD | Collection/Battle | unlocked types | стартовые пары, повторный экземпляр не тратит ownership | SPEC/NOT_RUN LK-06 |
| GD-03/06 | GDD | Battle | selected/cancel | select/change/cancel/back money unchanged | CI_JVM_PASS; representative GL smoke; device pending LK-02 |
| GD-04/05 ECO-02 | GDD/BALANCE | Grid/Wallet | valid/invalid/no money/running | occupied/road/outside/39 vs40/duplicate tap, атомарность | CI_JVM_PASS; representative GL smoke; device pending LK-02 |
| GD-07 | GDD | inspect/move/remove | preview/confirm | free relocate only before wave 1; locked after wave 1 even between waves; invalid leaves old cell, 100/50% refund, duplicate remove | CI_JVM_PASS; representative GL smoke; device pending LK-02 |
| GD-08/09 ARCH-03/05 | GDD/ARCH | start/pause/next | PREP/RUNNING/PAUSED | wave exhausted; pause cannot edit; x2 tick parity, Back/resume | CI_JVM_PASS; desktop GL smoke; device pending LK-03 |
| GD-10 ECO-03 | GDD/BALANCE | Result | terminal/win/loss/IO | HP0 priority; award once; zero on abort, retry old run | CI_JVM_PASS battle result/retry; GL victory; persistent settlement CI_JVM_PASS / desktop GL PASS LK-05; device pending |
| GD-11 ARCH-02 | GDD/ARCH | Board | valid/invalid path | route connected/no repeats/endpoints, unproject, resize, blocked disjoint | CI_JVM_PASS; representative GL smoke; device pending LK-02 |
| GD-12 | GDD | Battle | goals/projectiles | tie by ID, target leaves range, no target, hit after death no extra | CI_JVM_PASS; desktop GL smoke; device pending LK-03 |
| GD-13 ARCH-04 | GDD/ARCH | Aura | compatible/incompatible | Chebyshev diagonal, tie priority/row/col/ID, order independent, six effects, no recursion | CI_JVM_PASS (43 total), GL preview and all-six garden battle PASS; device pending LK-04 |
| GD-14 | GDD | Campaign | unlocks/boss | all 8 accessible in order without mandatory grind, test min/max rank, two strategies | OPEN tuning LK-10 |
| GD-15 ECO-01 | GDD/BALANCE | Modes/META | unlock timing | no UI clutter, 4 currencies context; all modes in release | SPEC/NOT_RUN LK-06..08 |
| GD-15 ARCH-07 | GDD/ARCH | Endless/challenges | select/seed/fallback | 1000 seed structurally valid or explicit fallback; cap wave stats; repeat seed stable | 78/78 CI PASS LK-07; desktop PASS; Android device NOT_RUN |
| ECO-01/04 | BALANCE | wallet/workshop | sufficient/insufficient/cap/maxrank | no negative; deterministic odds; duplicate biomass; buy/craft/abort atomic | SPEC/NOT_RUN LK-05/06/08 |
| ECO-03 ARCH-06 | BALANCE/ARCH | persistence/reward | reward/save error | kill IDs once, stale receipt rejected, crash/temp backup, lastSettlement | CI_JVM_PASS LK-05; desktop recovery PASS; Android device pending |
| ECO-04 GD-15 | BALANCE/GDD | legacy/idle | preview/reset/collect | reset only current epoch after final; 0/8/24h rollback, repeated collect/CAS; all retained IDs | SPEC/NOT_RUN LK-08 |
| ECO-05/06 | BALANCE | numbers | model scenarios | arithmetic fixtures, contrasts, real playtest first 3 waves | arithmetic check / gameplay NOT_RUN LK-03/10 |
| UX-01 | DESIGN | boot | loading/corrupt/no content | backup/reset explicit, bytes retained, retry | SPEC/NOT_RUN LK-01/05 |
| UX-02/03/04 | DESIGN | nav/ready | first/return/locked | logical Back, content error, start consumes once, no dead tabs | SPEC/NOT_RUN LK-01/06 |
| UX-05/06/07 | DESIGN | board/pause/settings | select/invalid/confirm | pointer-up, swipe cancel/multitouch, paused settings return, no through-modal taps | SPEC/NOT_RUN LK-02/03 |
| UX-08/09 | DESIGN | result | victory/defeat/IO | safe retry, no next before save, correct origin by mode | SPEC/NOT_RUN LK-05/06 |
| UX-10/11/12 | DESIGN | META/Modes/Legacy | locked/error/confirm | all cards/actions, cancel no debit/reset, show spend and outcomes, save retries | SPEC/NOT_RUN LK-06..08 |
| UX-13 | DESIGN | tutorial | guided/skip/replay | 5 novices, ≥4 execute pair/next without external help | OPEN human LK-10 |
| ARCH-01 | ARCH | launcher/viewports | resize/insets/dispose | real dp touch, frame not clipped, Cyrillic, repeated screen enter/exit | NOT_RUN LK-01/09/12 |
| ARCH-06 | ARCH | saves | unknown schema/corrupt/low disk | crash injection phases, old receipt never awarded after abandoned run, migration fixtures | CI_JVM_PASS LK-05; desktop recovery PASS; Android device pending |
| ARCH-08 | ARCH | perf/art/sound | stress/pause/reduced motion | sustained 15min, p95, allocation/asset leak, music mute, FX count | NOT_RUN LK-09/10 |
| ARCH-09 | ARCH | build/release | desktop/Android offline | Gradle; device install, smoke, package and ABI verify, actual APK; release checklist | BLOCKED local tools LK-01/11 |

## D6 gate checklist
| Item | status | reason |
|---|---|---|
| Working repo/stack / first-release scope | PASS (owner-confirmed) | Java repo; all modes/all 4 currencies retained |
| Goal / unique distinction / core loop | PASS specification only | Combat + adjacent flowers; actual fun OPEN |
| All currency source/sink, purchases and recovery | PASS specification only / OPEN tuning | ECO-01..06, numeric hypothesis/reward policy; verify tuning with playtest |
| Placement, enemy routing, conditions, levels | PASS specification only / OPEN tuning | Grid rule, states, invalid actions, initial level; full maps and waves need content iteration |
| Navigation / loading / back / pause / error / onboarding | PASS specification only | Graph/transition matrix; actual render not run |
| Design/art/audio feedback, budgets | OPEN | selected direction, tokens/manifest; no final assets or screen/device render |
| Data ownership/atomicity/receipts/migration | PASS specification only | Contract and failure cases; implementation not run |
| Requirement/QA bidirectional trace | PASS for listed rules | Testing table, actual unit and device NOT_RUN |
| Deadline/feasibility | OPEN | confirmed full scope, 120h estimate from original roadmap not a measured velocity; risks high |
| Source access | PASS partial | API read Java docs/code; detailed private legacy and current local changes not accessible; no false completeness |
| Gate authorization | PASS (owner-confirmed) | Владелец утвердил документацию 0.2, ветку Java и старт LK-01 |

### Defects / risk
P0: D23 route size and input plan unverified; LK-01 first build not verified (LK-01). P1: full scope may exceed time; playability not known; asset time; recovery/backup actual filesystem semantics; all effects need integration tests. P2: visual direction and animation timing tune after touch feedback. 
D0..D6 — проектирование; код начинается с LK-01. No test marked PASS merely because a rule is specified; arithmetic fixture output in checks.txt and check script included. 

После проверки python3 design_checks.py: 7 арифметических утверждений PASS, 5 модельных viewport geometry и 4 непрозрачных цветовых пары PASS по выбранному критерию; реальные измерения игровых экранов NOT_RUN. См. design-checks.txt.

## Базовые проверки (T01..T14 и регрессия; сохранены)
## Команды
```sh
./gradlew --version
./gradlew :core:compileJava :core:test
./gradlew :lwjgl3:classes
./gradlew :android:assembleDebug
./gradlew :lwjgl3:run
adb devices
adb install -r android/build/outputs/apk/debug/android-debug.apk
adb logcat
./gradlew :android:bundleRelease
```
На Windows gradlew.bat. Проверить официальный wrapper LK-01. Release AAB без подписи не считается публикационным. Запись: OS/JDK/SDK/device, command, exit code, summary, branch/SHA. Не коммитить длинные логи или личные данные.

## Матрица чистой модели
| ID | Проверка | Ожидание |
|---|---|---|
| T01 | Маршрут вне границ, разрыв, пересечение, пустой | Валидатор отклоняет |
| T02 | Размещение на дороге/занятой/без маны | Отказ без изменения денег |
| T03 | Интерполяция, точка финиша | Корректные позиции, одно событие прорыва |
| T04 | 30/60/120 FPS с одинаковым tick count | Одинаковый итог |
| T05 | Pause, resume, ×2 | Таймеры и скорость по правилам |
| T06 | 6 синергий, диагональ, конфликт, перестановка | Точный эффект, порядок входа не влияет |
| T07 | Цепь/взрыв/смерть одной цели | Не повторять реакцию/награду |
| T08 | Сердце 0 и последняя цель одновременно | Поражение, terminal immutable |
| T09 | Save/load, повреждение, миграция, прерывание | Валидная копия, без потери подтверждённого прогресса сверх гарантии backup |
| T10 | Повтор receipt, нехватка средств | No duplicate, no negative |
| T11 | Offline 0, 1, 8, 24h, отрицательное время, повтор | Лимит и идемпотентность |
| T12 | Seeds 0..999, невозможные ограничения | Валидная карта либо контролируемый отказ/fallback |
| T13 | Endless extreme values | Без overflow/NaN |
| T14 | Legacy cancel/confirm/restart | Сброс только указанного, сохранение бонусов |

## Ручная регрессия
Desktop: startup, resize, переходы, 3 волны, победа/поражение, повтор, меню, отсутствие ошибок. Android: реальный телефон, разные пропорции, вырезы, touch, кириллица, airplane mode, pause/resume, audio toggle, kill/relaunch, сохранение, memory/FPS (цель 60, минимум 30 на целевом устройстве после проверки). Сценарий полной кампании, Endless, испытание seed, Legacy, офлайн-награда. Измерения FPS/памяти записать, не обещать до замеров.
## Exit criteria
Нет критических дефектов/потери данных/крашей, все P0 доступны, прохождение с чистым сейвом. APK/AAB, 16KB и ABI — RELEASE. Независимый ручной контроль владельцем.

### LK-05 local QA
ProfilePersistenceTest: 19 JVM tests PASS; fresh profile, canonical roundtrip including signed long seed, v0 fixture migration, legacy settings, first/repeat/duplicate/stale settlement, loss/abandon/cold start, bounds/overflow, corrupt/missing primary, invalid checksum, unsupported schema, both corrupt/reset, stale temp, revision conflict, injected failures before/after replace. Actual desktop end-to-end and APK pending CI; Android runtime pending owner. Backup may roll back latest transaction; no anti-cheat guarantee.

- Final LK-05 CI 50650708905 SUCCESS: 62/62 tests, 30 actual GL/input screenshots, first/repeat grants and unlocks, lab isolation, abandon after simulated cold restart, backup recovery and both-invalid confirm/reset on isolated temp directory. Gradle Android assembleDebug and apksigner/zipalign PASS. CI does not run Android emulator or physical device. Manual device gate remains.

### LK-06 local QA
DevelopmentTest 10 tests: prerequisites, reward by level/receipt, costs/caps, double/stale command, purchase and guaranteed unlock, pool odds and duplicate, deterministic RNG counter/IO, craft cap, use on run/abandon, actual rank damage/DoT, every authored level won through simulation without upgrades or consumables. 71 total local tests PASS (font coverage CI). Desktop smoke adds real map, rank upgrade, upgraded battle damage, isolated advanced workshop fixture and elixir start/cold abort; pending CI.

- LK-06 final CI 50653163669 SUCCESS; 72/72 tests, 42 actual GL screenshots; rank 1→2 and damage 24→25.92, separate workshop fixture incubate/craft/use/cold-abandon, map, previous settlement/recovery; visual card overlap from first CI fixed. APK payload unchanged after stable development signing, v2/v3 signature and zipalignment pass. No physical Android test.

### LK-07 local QA
ModesTest: 6 new tests covering 1000 deterministic seeds (484 unique paths, 0 natural fallbacks, forced fallback), all 1000 Endless wave caps, gated entry, real 3-wave voluntary finish, defeat counting cleared waves, record retention and cold abandon, real seed 42 victory, replay, max 256 records and atomic settlement retry. DevelopmentTest now simulates all 6 authored levels. 77 local JVM PASS. CI 50678671679 SUCCESS, 78/78 JVM, 51 GL screenshots, real 3-wave Endless voluntary finish +15, generated challenge win +45, same code retry and cold abort. APK v2/v3 stable cert, 102 non-signature entries identical, zipalign PASS. No physical Android test or guarantee that every seed can be won. Local extra probe 300 random-seed fights: all won with 20 HP; difficulty provisional and too easy for this coverage heuristic.

### LK-07A.2 local QA
PreparationBoardTest 25 (14 new): same-type merge in place, stable ID/order, cumulative paidMana, full refund before wave 1 and floor(50%) after (999 cap), different type/flower/max level/insufficient mana rejection, `canMerge`, move preserves level/mana/ID, side-effect-free `Quote`, preview/confirm/cancel, stale board/layout revisions and double confirm rejected, quote immutability, legacy 4-arg unit, synergy merge/move previews. BattleSimulationTest 7 (+1): actual first-hit damage level 1/2/3 × rank 1/2 independent of profile rank. Local JVM: 96/96, 10 suites, 0 failures/errors. Desktop FoundationSmoke PASS, 58 real PNG (1280×720, 1000×650): merge forecast 1→2 and 2→3 with price/mana/damage 39.60→54.00, confirmation, level pips, max-level rejection without confirm, inspect, cumulative sell +120; LK-06/Endless/challenge regression PASS. Android assembleDebug PASS: 0.9.0-dev/code9, APK 4,254,737 bytes, SHA256 b21a1312…, v2 signature and zipalign PASS; signed with local ephemeral debug cert 900a256e… (stable dev cert 4f31560… key not found in this environment), so re-sign before upgrading over 0.8.1-dev; no CI, physical Android or owner acceptance yet.

### LK-07A.3a local QA (0.10.0-dev)

- `:core:test` — **155/155**, 0 failures, 0 errors, 0 skipped (14 suite): `BattleSimulationTest` 7, `PlacementInputTest` 26 (new), `PreparationBoardTest` 25, `ProjectileCombatTest` 21 (new), `SynergiesTest` 10, `SynergyMatrixTest` 7 (new), `LevelLayoutTest` 2, `ProposalValidationTest` 5 (new), `DevelopmentTest` 10, `ModesTest` 6, `ProfilePersistenceTest` 19, `FontCoverageTest` 1, `FoundationTest` 7, `GridTest` 9. Все 96 тестов LK-07A.2 сохранены; устаревшие тесты обязательного `confirm` заменены тестами немедленного `touchUp`/удержания/отмены (решение D41), регрессии шести legacy-эффектов и v1-каталога сохранены.
- `PlacementInputTest` (26): `case01_twoTapsPlaceImmediatelyAndClearSelection`, `case02_holdPreviewNeverChargesOrConsumesId`, `case03_forecastShowsGhostLevelPriceManaAndMerge`, `case04_validReleaseCommitsPreparedPreviewExactlyOnce`, `case05_releaseOutsideBoardDoesNotCharge`, `case06_significantSwipeAwayCancelsPreparedPreview`, `case07_cancelCardSelectionNeverCharges`, `case08_androidBackEquivalentCancelClearsSelectionAndPreview`, `case09_noSelectionTapDefenderOpensInspectionWithoutPurchase`, `case10_tapUpgradeMergesImmediatelyAtListedPrice`, `case11_maxLevelRejectsWithoutDebitAndKeepsSelection`, `case12_insufficientManaRejectsWithoutDebit`, `case13_wrongTypeOnOccupiedCellRejected`, `case14_roadBlockedLockedAndOutsideRejectedWithoutDebit`, `case15_moveCompletesImmediatelyAndKeepsLevelAndInvestment`, `case16_movePreviewShowsTargetAndIsSideEffectFree`, `case17_moveRejectsOccupiedRoadOrOutsideAndStaysMoving`, `case18_moveLockedAfterFirstWave`, `case19_sellFromInspectionRefundsAndClearsSelection`, `case20_sellBetweenWavesUsesHalfRefundAndKeepsIdUnique`, `case21_previewAndCancelDoNotMutateOnPhaseChange`, `case22_forecastEqualsActualAurasForPlacementMergeAndMove`, `case23_placementOrderDoesNotChangeSelectionOrOutcome`, `case24_revisionCacheReusesAndInvalidatesOnLayoutAndPhase`, `case25_motionTimingsAreConfigurableAndReducedAnimationIsShorter`, `case26_twoAuraHoldForecastShowsCapAndDuplicateRejections`. Отмена по мультикасанию (второй pointer), `touchCancelled`, `pause()` и `resize()`/смене safe bounds реализована в `PreparationScreen` (`cancelGesture()` + `selection.cancel()` + `clearFlash()`), а не в чистом `PlacementSelection`; desktop GL smoke покрывает resize/compact-переход и отмену удержания, физический Android — нет.
- `ProjectileCombatTest` (21): near/mid/max range and six speeds; damage/death/reward only at impact; pause/×2 tick parity; low/high FPS equivalence; target death in flight → lost, no retarget; same-tick heart arrival vs impact; defeat clears projectiles; crit rolled at impact and no RNG on lost projectile; ignite on hit; chain after primary hit at impact point; explosion from impact point and primary damage; vampirism from actual damage; gold vein only on actual kill and cap; multiple projectiles into one target without double damage/reward; caps; read-only snapshots; homing/impact position; deterministic replay; lifetime/ticksLeft; deterministic fire position/targeting.
- `SynergyMatrixTest` (7): `allTwentyFourCellsResolveIndividuallyOnARealBoard`; `legacySixAndResonancePrioritiesAreCataloguedCorrectly`; `twoAuraCapDuplicateEffectGroupConflictAndNoRecipe`; `eightNeighboursTieBreakAndPlacementOrderIndependence`; `resonanceAddsTwentyFivePercentDamageAndTenPercentRadiusInRealCombat`; `forecastMatchesActualAcrossReserveRemovalMoveSellUpgradeAndCancel`; `forecastMatchesActualForTwoAuraTieAndRejectionsOnCommit`. `ProposalValidationTest` (5): `proposalHasAll36CellsNineteenEffectsAndNineReworks`; `nineOwnerDirectedSemanticReworksAreDocumentedAsProposedOnly`; `runtimeCatalogIsExactlyThe24TierZeroProposalCells`; `deferredFormsMetadataMatchesAllTwelveProposalForms`; `runtimeParserRejectsFormRuleFormEffectAndWrongTier`.
- `FoundationSmoke`: PASS (`evidence/lk07a3a/smoke-desktop.log`), 99 real PNG (`evidence/lk07a3a/screenshots/`, index in `screenshots/README.md`): card selected; hold preview; hold cancelled; instant placement; first aura preview/placed/inspect; upgrade previews and instant level 2/3; max level rejected; lost-link hold preview; move drag forecast and moved; two links preview/placed/inspect; conflict preview/3 flowers/inspect; resonance preview/inspect actual damage; wave active; wave cleared with leak 17/20; projectile start/mid/pre-impact/impact/death/chain/HP change; reset; full garden; active wave; chain; explosion; waves 1–2 cleared; victory; wide and compact layouts; reduced-motion toggle; regression home/campaign/modes/Endless/challenge/workshop/incubator/elixir/cold-restart/corrupt/backup/reset/retry/abandon. Assertions: no premature HP drop, no hung projectiles after wave, forecast == fact, no random purchases.
- `:core:balance` twice: identical SHA-256 (`balance-results.csv` `9ad1a81b…`, JSON `914d70a9…`, `summary.md` `279d9c36…`); 112 rows; see `docs/COMBAT-BALANCE-REPORT.md`.
- Android: `:android:assembleDebug` PASS; APK 0.10.0-dev/code10 4 322 176 B SHA-256 `04df158b…`, stable dev cert `4f31560a…`, `apksigner` v2/v3 true, `zipalign -c -P 16 4` PASS. Signing script caveat and direct verification described in `docs/PROGRESS.md`.
- Not run: Android device/emulator, CI, PR/push, second-model review, full D39 supplement, screen recording, owner manual acceptance.

### LK-07A.3a.1 local QA (0.11.0-dev)

- `:core:test` — **185 тестов, 0 failures, 0 errors, 0 skipped** (17 XML-файлов): `BattleSimulationTest` 7, `PlacementDragTest` 18 (новый), `PlacementInputTest` 26, `PreparationBoardTest` 25, `ProjectileCombatTest` 21, `SynergiesTest` 10, `SynergyMatrixTest` 7, `LevelLayoutTest` 2, `ProposalValidationTest` 5, `DevelopmentTest` 10, `ModesTest` 6, `ProfilePersistenceTest` 21 (+2 новых: сохранение reduced-motion и совместимость старых профилей), `AssetRegistryTest` 6 (новый), `BattleLayoutTest` 4 (новый), `FontCoverageTest` 1, `FoundationTest` 7, `GridTest` 9. Все 155 тестов LK-07A.3a сохранены; прежние проверки не удалялись и не заменялись.
- `PlacementDragTest` (18): `case01_slimeDragToFreeCellMovesAtomicallyWithoutManaChange`, `case02_flowerDragToFreeCellMovesKeepsIdAndCostsNothing`, `case03_invalidTargetsRejectDropWithoutDebtLossOrDuplication`, `case04_leavingBoardMidDragCancelsImmediatelyAndAtomically`, `case05_releaseAtOriginCancelsDrag`, `case06_touchCancelledAndExplicitCancelAbortAtomically`, `case07_cancelDragRestoresPriorInspectAndInvalidDropKeepsInspect`, `case08_repeatedTouchUpSecondPointerAndForeignPointersAreIgnored`, `case09_stalePreviewRevisionIsRejectedByCommitPreview`, `case10_waveStartDuringGestureRejectsDrop`, `case11_removedOrReplacedUnitDuringGestureRejectsDrop`, `case12_moveIsLockedAfterFirstWaveAndTapStillInspects`, `case13_dragNeverStartsWhileCardSelectedOrExplicitMoveMode`, `case14_tapHoldAndTwoTapPlacementStillWorkThroughTheSharedGesture`, `case15_pressWithSmallJitterWithinSlopRemainsTap`, `case16_directFlowerDragForecastEqualsCommitAcrossLostAndGainedLink`, `case17_dragForecastCoversResonanceTwoAurasAndConflictRejection`, `case18_pricesQuotesAndOrderStayStableAcrossCancelledAndCommittedDrags`.
- `AssetRegistryTest` (6): реальный `assets/content/asset-registry.json` парсится (83 записи, уникальные id, статусы только `AWAITING_EXPORT`/`PROPOSED`, нет `AVAILABLE`/`INTEGRATED`/`VERIFIED`/`ACCEPTED`), резолв `PRESENT`/`FALLBACK` по предикату и `presentCount`, якорь/pivot (`anchorYLibGdx`, `originX/Y`, масштаб), отказ небезопасных путей (`..`, `//`, ведущий `/`, `\`, чужое расширение), отказ дубликатов/неизвестных категорий/статусов/размеров/якорей и ошибка на повреждённом JSON, неизвестный id → `Optional.empty()`.
- `BattleLayoutTest` (4): широкая компоновка 1280×720, компактная 1000×650, порог 640 dp (16:9 телефон остаётся компактным), границы ширины 960…1760 и метрики поля (поля 230/24, пол 164/204, потолок 606).
- `:lwjgl3:run --args="--smoke"` — **PASS**, `BUILD SUCCESSFUL in 2m 18s`, `SMOKE_EXIT=0`, строка `[LK-07] Smoke PASS: LK-07A.3a.1 …` в `evidence/lk07a3a1/smoke-desktop.log`. Все 199 прежних случаев сохранены; новые случаи 201–234: `asset-status` (PNG 0/83, fallback, скрыт в компактной), выбор слизня/цветка («Выбрано», снятие выделения), посадка за 25/40 маны, инспекция слизня/цветка, drag start/valid/synergy-forecast/invalid, отказ drop без мутаций, отмена отпусканием на origin, отмена Back во время drag, успешный перенос (id/уровень/цена/мана/связь), компактная компоновка и перенос в ней, reduced-motion кадр drag, финальный сброс сада.
- Свежие скриншоты: **20 PNG** (1 993 846 Б) в `evidence/lk07a3a1/screenshots/`; индекс 17 обязательных состояний — `screenshots/README.md`. Видео не записывалось (нет инструмента записи); последовательность кадров drag воспроизводима.
- Подпись: положительный прогон `scripts/sign-dev-apk.ps1` с JDK 17 (probe на debug APK) — `POS_EXIT=0`, `apksigner 0.9`, v2/v3 true, cert `4f3156…`, package/version проверены; отрицательный прогон с `-JavaHome` JRE 8 и пустыми `LK_JAVA_HOME`/`JAVA_HOME` — `NEG_EXIT=1`, сообщение `apksigner requires JDK 17+. Tried: … (Java 8); java on PATH: … (Java 8)…`, выходной APK не создан. `.sh`-версия не запускалась (bash в окружении не проверялся).
- Android: см. `docs/PROGRESS.md` (раздел `.3a.1`) и `evidence/lk07a3a1/apk-verify.txt`.
- Not run: Android device/emulator, CI, PR/push, second-model review, screen recording, Figma asset import, Phase 1 reference-game research, owner manual acceptance.

### V4-10B
`RebirthMigrationTest`: фиксированные v4 fixtures, миграция v5, сохранение backup, восстановление, fault injection на всех checkpoint, запрет досрочного и двойного сброса, 48 путей эпох, стабильные ID/открытия. Для проверки расширения использован изолированный временный enum с картой 13 без включения содержимого. Сценарий настоящего обновления пакета Android отдельно от Lab.

### V4-11A
Расширить матрицу до 72 вариантов маршрутов/расписаний и пройти все четырьмя эпохами с настоящим профилем. AlphaJourneyTest, RebirthMigrationTest, ExpansionBalanceTest, ModesTest, BossBattleTest, MultiRouteContentTest. FoundationSmoke: 5 страниц карты, запертые карты 13/18, справочник WARDEN, реальный путь до новой осени, снимки 6 новых полей/побед и фаз Стража. Физическое устройство и реальная миграция отдельно.
