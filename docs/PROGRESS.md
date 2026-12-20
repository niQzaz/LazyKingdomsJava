# PROGRESS — фактическое состояние
Дата инициализации: 2026-12-17.

| Этап | Статус | Доказательство / ограничение |
|---|---|---|
| LK-00 | ACCEPTED | 20.12.2026 владелец принял дизайн 0.2 (D17–D28); документация интегрирована в отдельную ветку. Аудит статический. |
| LK-01 | ACCEPTED | CI 50613364456 green; 20.12.2026 владелец проверил APK и подтвердил «Всё работает». Детальная матрица устройств не заявлена. |
| LK-02 | ACCEPTED | Поле, путь, размещение/пересадка/возврат; 28/28 JVM и desktop GL smoke PASS, Android APK собран. QA владельцем подтверждена. |
| LK-03 | VERIFIED | Боевой цикл, новая политика пересадки; 34/34 CI JVM, desktop GL и APK PASS; владелец разрешил перейти дальше; детальная Android QA не заявлена. |
| LK-04 | IN_PROGRESS | Шесть пар, ауры и тестовый сад; 43/43 CI JVM, desktop GL, APK PASS; устройство владельца ожидается. |
| LK-05–LK-13 | PLANNED | Нет подтверждённой реализации |

## Проверки
В этой инициализации не выполнялись Gradle, JUnit, Desktop/Android запуск, APK/AAB, тесты производительности. Наличие исходников не равно успешной сборке. Простейший экран — демонстрация жизненного цикла, не игровая механика.

## Блокеры / следующее
- Завершить LK-02: CI Android APK, desktop GL/input smoke, ручная проверка владельцем.
- Закрыть остаток аудита ассетов и лицензий прежде чем использовать старые материалы; ничего приватного не переносить в публичный Git.
- Подтвердить требования преподавателя и статус Google Play Console, тестировщиков и подпись вне Git.
- После приёмки LK-02 перейти к LK-03, не начинать параллельные движки.

Шаблон записи: дата, ID, branch/SHA, изменения, команды и результат, ручная проверка, ограничения, следующее действие. ACCEPTED только по подтверждению владельца.

## 20.12.2026 — D6
Пакет спецификаций 0.2 согласован. Сохранены все режимы и четыре валюты; обновлены существующие документы. Сборка/тесты игрового кода ещё не подтверждены.

## 20.12.2026 — LK-01, 0.2.0-dev (feature/lk-01-foundation)
- Official Gradle 8.13 wrapper added; wrapper JAR/distribution SHA-256 verified; `./gradlew --version` exit 0 after seeding cache with verified official distribution. Launcher JVM Temurin 17.0.21.1+2.
- Home / explicit level preview / interface settings / exit confirmation implemented in Scene2D, Russian offline Nunito bitmap font, Back/Escape and edge insets. No battle, currency or profile logic added. Large text setting uses only UI Preferences.
- Java 17 `javac --release 17` core, Android and desktop launchers: exit 0 against official libGDX 1.14.2 artifacts; JUnit 4.13.2: 8/8 passed (routes, safe bounds, Cyrillic descriptor). Design checks: 7 arithmetic assertions pass; modelled geometry/contrast only.
- SDK packages platform 36/build-tools 35.0.0 downloaded and archive checksums verified. Wrapper network download via JVM failed (Network is unreachable); verified local ZIP works. `./gradlew --offline --no-daemon :core:compileJava :core:test :lwjgl3:classes :android:assembleDebug` exit 1: AGP 8.11.0 not cached. No local APK or real GL launch yet. GitHub Actions workflow is configured for builds, tests and graphics smoke. CI status is evidence only when run actually completes.
- GDX-Liftoff comparison: core / android / lwjgl3 / shared assets / Gradle wrapper consistent with generated Android + LWJGL3 template (https://github.com/libgdx/gdx-liftoff and https://github.com/tommyettinger/libgdx-lwjgl3-android-template). Structural comparison, not regeneration; retained pinned versions and existing namespace.
- G0 remains **IN_PROGRESS** (device gate BLOCKED until phone/emulator available). Manual: install debug APK, landscape, all Russian glyphs, start/back/settings, Android Back, large text persists after restart, safe insets with system bars, resize/return from background, offline. No owner acceptance or merge.
- CI run 50613036000: checkout/JDK/wrapper-validation PASS; SDK setup failed (sdkmanager absent, exit 127), build/smoke skipped. Fixed workflow to provision command-line SDK with setup-android before build and Xvfb if required. No APK from first run.
- CI run 50613127064: SDK/wrapper validation and all Gradle compile/test/assembleDebug tasks PASS; found 8 JUnit passes; APK built. Desktop GL opened and rendered HOME; screenshot and smoke exposed a collapsed wrapping label in preview causing Back outside screen. Fixed width for the wrapping cell and increased controls to 132 virtual units (49.5 dp at modelled 480×360 dp safe landscape); adjusted home alignment. Retesting; previous artifact not accepted as foundation release.

### G0 — успешный CI, ожидается устройство
- Tested source commit `fecac89ce8178bb6a6bd0b9f25078b975f70b5be`, [CI run 50613364456](https://github.com/niQzaz/LazyKingdomsJava/actions/runs/50613364456): SUCCESS. Official wrapper validation PASS; SDK 36 PASS; `./gradlew --no-daemon :core:compileJava :core:test :lwjgl3:classes :android:assembleDebug` BUILD SUCCESSFUL (55s), 8/8 JUnit tests, 0 failures/errors. `xvfb-run -a ./gradlew --no-daemon :lwjgl3:run --args="--smoke"` BUILD SUCCESSFUL (12s); actual GL render, Scene2D touch, Back, preview/settings, resize to 1000×650, exit cancellation. Three screenshots visually checked; no clipped text in those frames.
- Debug APK `android/build/outputs/apk/debug/android-debug.apk` (4,119,215 bytes), artifact [lazykingdoms-lk01-debug](https://github.com/niQzaz/LazyKingdomsJava/actions/runs/50613364456/artifacts/17361131036). SHA256 `2fe0bbdf7bb415b92b7f6f76a8d4c9c2b7d0ac0f02673093019709bd84a4a112`. aapt: package com.niqzaz.lazykingdoms version 0.2.0-dev code 1, minSdk26/target36, arm64-v8a/armeabi-v7a/x86_64; no INTERNET permission. apksigner verify v2 PASS; ZIP alignment `zipalign -c -P 16 -v 4` PASS (not proof of full native 16KB runtime compatibility). Debug-only CI signing, not release key.
- LK-01 implementation and automated CI checks ready for owner device QA. Status remains IN_PROGRESS, manual device gate BLOCKED here; no Android runtime/emulator/physical device tested. Install on real landscape device, test Start → Preview → Back, Settings → toggle → restart, Back confirmation, suspend/resume, airplane mode, touch/cutout/navigation bars. Owner acceptance outstanding; LK-02 not started.


## 20.12.2026 — LK-01 acceptance / LK-02 implementation
- Owner reported «Всё работает, переходи к следующему этапу» after LK-01 APK delivery. Accept LK-01/G0 for this project stage; automated CI evidence already recorded. No claim of individual device matrix tests.
- Branch feature/lk-02-grid based on LK-01 head 2a6a0c24a7d4fea9ccc9171fbe6c64a6184719dc; main and Unity untouched. Debug version 0.3.0-dev code 2.
- `world/Grid, Cell, BoardCoordinates`: immutable rectangular map, route/obstacles validation, clamped cell-centre interpolation, top-down coordinates. `assets/levels/quiet_path.json` uses approved v1 geometry and starting mana/heart. Full wave and unlock catalogs deferred as specified.
- `battle/PreparationBoard, PlacementSelection`: immutable unit snapshots, validate-before-mutate, 140 mana; fire 40/nature flower 25, locked water/electricity, selection and cancel, free relocate, actual paid-price refund (100% before wave 1, floor 50% later; 999 cap), phase guards. Minimal wave transition API is tested but no combat UI/engine yet. `PreparationScreen/BoardRenderer`: independent aspect-fit world viewport, adaptive UI, Stage-first pointer-up input, drag/multitouch cancellation, preview of route travel (not real combat), selected/range indication, inspect/move/remove and leave confirmation. Original generated geometry only.
- Local Java 17 compile of core, desktop and Android launcher against libGDX 1.14.2 artifacts PASS. JUnitCore: 28/28 tests PASS (8 existing + 20 grid/route/layout/atomic placement/selection/phase tests); first test run had 3 fixture symbol-shadow errors, corrected expected values, not implementation. CI full build/smoke pending. Device test pending. No LK-03 combat started.
- First CI 50615382522 at 9d13183f1745a77dbcea280715c7948f05eaa632 green: full Gradle build (66s), 28 tests, actual route/placement/move/refund/drag/resize/menu smoke (10s); inspected selection, placed and resized screenshots. Follow-up hardening: single gesture across Stage/world with second pointer cancelling both, wrap long inspector/feedback, slightly smaller route-button text, additional real multitouch smoke. Rebuild before delivery.

### LK-02 — финальные доказательства
- Tested code `807f3a2d487214fb252c5a13496d73da886fdca9`, [CI run 50615739501](https://github.com/niQzaz/LazyKingdomsJava/actions/runs/50615739501): SUCCESS. `./gradlew --no-daemon :core:compileJava :core:test :lwjgl3:classes :android:assembleDebug` BUILD SUCCESSFUL 71s; 28 tests / 0 failures / 0 errors. `xvfb-run -a ./gradlew --no-daemon :lwjgl3:run --args="--smoke"` BUILD SUCCESSFUL 12s; actual desktop GL and touch route, road and occupied rejection, mana charge/free move/refund, drag and both Stage-first/world-first multi-touch cancellation, resize/menu regression; nine screenshots including long flower name verified in selected representative images.
- [APK + QA artifact 17362151482](https://github.com/niQzaz/LazyKingdomsJava/actions/runs/50615739501/artifacts/17362151482): debug APK 4,152,420 bytes SHA256 `8ca3051cb9ba7c1f06e96d0df0ba326cd99e12153342b3f8831706cc963d95ed`. Package com.niqzaz.lazykingdoms, 0.3.0-dev / code 2, min SDK26, target36, arm64-v8a/armeabi-v7a/x86_64. No INTERNET permission; apksigner v2 PASS; 16KiB zipalign PASS (not proof of runtime native 16KB compatibility). CI debug cert 4edd4525… differs from LK-01 cert 1f92a155…; uninstall previous debug APK if Android refuses update, clears only old local settings (no game-profile system yet). No release signing.
- LK-02 IN_PROGRESS only manual Android/owner acceptance pending; not tested on a physical device in this turn. Test valid/invalid cell, switch/cancel, insufficient mana, move/refund, two fingers/drag, path marker, Back, resize/rotate safe landscape, background. LK-03 remains next: actual deterministic waves, enemy damage/attacks/results. No merge or store publication.

## 20.12.2026 — LK-03, 0.4.0-dev
Владелец подтвердил LK-02. Запрет пересадки после первого старта волны применяется в доменной модели и интерфейсе. Боевой цикл 30 Гц, 3 волны, пауза, x2, результат и повтор. Профиль и постоянные награды не реализованы. CI/устройство пока NOT_RUN.

### G1 — успешно в CI, ожидается устройство
- Tested source: `be503549e81a65a83781344fc3b303ae3520d8d1`, [CI 50622923812](https://github.com/niQzaz/LazyKingdomsJava/actions/runs/50622923812) SUCCESS; Gradle :core:test (34/34, 0 skips/errors/failures), :core:compileJava, :lwjgl3:classes, :android:assembleDebug. Desktop GL smoke: actual three-wave victory, 26/26 enemies, heart 20/20, pause/x2, locked move after first wave, retry, resize and menu regression. 14 captured frames, corrected locked label clipping in first run.
- APK [artifact 17364103783](https://github.com/niQzaz/LazyKingdomsJava/actions/runs/50622923812/artifacts/17364103783), 4,169,174 bytes, SHA256 `4cb02d8e008f775ea4deef58aa5474b31309d90fdb1a420d834c18f46ce8158f`. Package com.niqzaz.lazykingdoms, 0.4.0-dev (3), minSdk26/target36; v2 signature and ZIP alignment PASS. Debug sign only, no release signing or physical Android run.
- Gameplay: actual first level ordinary/fast; heavy/specialist plus water/electric in technical fixtures; full six effects and detailed aura selection UX remain LK-04. No persistent rewards or unlocks until LK-05/06. First level balance provisional (winning arrangement kept all HP); additional playtests LK-10.
- Manual gate: install APK, check pre-wave 100% refund and move, no edits while running/paused, 50% refund between waves, victory/loss/retry, Back and background pause. No merge; LK-03 IN_PROGRESS until owner acceptance.

## LK-04 — 0.5.0-dev
Владелец разрешил продолжить после LK-03. LK-04: 6 слизней/6 цветов, JSON рецепты с валидацией, единая детерминированная модель аур; preview не меняет поле. Эффекты по утверждённым BALANCE/GDD, gold_vein только считает бонус результата, без профиля/постоянного кошелька до LK-05. Изолированный тестовый сад доступен только в dev-цикле; кампания по-прежнему начинает с Огня/Природы, открытия LK-06. Фиксированный seed 42 для воспроизводимого теста; seed режима/профиля позднее. Локально 41 JVM тест (без бинарного шрифта, который проверяет CI). CI и Android ожидаются.

### LK-04 — проверенная сборка, устройство ожидается
- Tested source commit `9bae64ffa1252f0e91f0e65355aa80c728dfab3d`, [CI 50645676903](https://github.com/niQzaz/LazyKingdomsJava/actions/runs/50645676903) success; Gradle compile/core:test/lwjgl3:classes/android:assembleDebug 43/43 tests, zero fails/errors/skips. GL smoke PASS: first campaign victory 26/26, retry, pre-wave moves, locked move after wave1, manual touch/resize/back; isolated test garden 6 pairs + pre-placement hover preview, 3 waves won, 42 kills, HP 13/20, 6 effect counters (29/42/4/15/1/9), provisional bonus 23. 22 actual screenshots. Visually checked representative states incl. result and links; no unintended overlaps found at tested desktop sizes.
- APK [artifact 17373863078](https://github.com/niQzaz/LazyKingdomsJava/actions/runs/50645676903/artifacts/17373863078), 4,186,544 bytes, SHA256 `7cc66eea8063075254642c8b9bd44f08bd6a32c1a05658475c4b38ca681bf775`. Package com.niqzaz.lazykingdoms, 0.5.0-dev/code4, minSDK26/target36, v2 signature/zipalign PASS; ephemeral debug key, no release signing.
- Fixture pairs tested: (slime coordinates, flower coordinates; zero-based col,row) fire (0,0)/(1,0); water (4,1)/(5,1); electric (5,3)/(6,3); dark (0,3)/(1,3); nature (6,0)/(5,0); light (3,0)/(2,0). Authored lab 500 mana, spent415, seed42, no permanent grant. This is a temporary visible diagnostic menu in dev, not a shipping mode; remove/gate in final release.
- Manual device QA pending: inspect preview while holding cell, incompatibility message, diagonals, all pairs, pause/background, exit and retry, safe landscape. No production balance, save or reward persistence yet. LK-04 IN_PROGRESS until owner acceptance. Next LK-05 profile/storage, wallet, receipts and gold-vein bonus settlement. No merge.
