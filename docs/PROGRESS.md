# PROGRESS — фактическое состояние
Дата инициализации: 2026-12-17.

| Этап | Статус | Доказательство / ограничение |
|---|---|---|
| LK-00 | ACCEPTED | 20.12.2026 владелец принял дизайн 0.2 (D17–D28); документация интегрирована в отдельную ветку. Аудит статический. |
| LK-01 | IN_PROGRESS | Владелец разрешил LK-01. Каркас ещё не прошёл G0. |
| LK-02–LK-13 | PLANNED | Нет подтверждённой реализации |

## Проверки
В этой инициализации не выполнялись Gradle, JUnit, Desktop/Android запуск, APK/AAB, тесты производительности. Наличие исходников не равно успешной сборке. Простейший экран — демонстрация жизненного цикла, не игровая механика.

## Блокеры / следующее
- Завершить LK-01 локально: JDK/SDK, официальная генерация wrapper, сборки, кириллица, safe areas, устройство.
- Закрыть остаток аудита ассетов и лицензий прежде чем использовать старые материалы; ничего приватного не переносить в публичный Git.
- Подтвердить требования преподавателя и статус Google Play Console, тестировщиков и подпись вне Git.
- После LK-01 перейти к LK-02, не начинать параллельные движки.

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
