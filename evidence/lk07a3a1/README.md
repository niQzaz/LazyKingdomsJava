# Свидетельства LK-07A.3a.1 (`0.11.0-dev`, Interaction & Visual Foundation)

Ветка: `feature/lk-07a-elemental-evolution`. База перед срезом: `9fe0822` (docs: приёмка владельца LK-07A.3a и окружение разработки). Все материалы получены локально 24.12.2026; Android-устройство/эмулятор, CI, независимое ревью и проверка владельцем не выполнялись. Статус среза — **VERIFIED (локально)**, не `ACCEPTED`.

| Путь | Что это | Статус |
|---|---|---|
| `screenshots/*.png` (20 файлов, 1 993 846 Б) + `screenshots/README.md` | Кадры desktop GL smoke (`FoundationSmoke`, случаи 1–234): 17 обязательных состояний среза (главный экран до/после, выбранные слизень и цветок, старт drag, валидная/невалидная клетка, прогноз синергии, успешный перенос, отмена, инспекции слизня и цветка, активная волна, широкая/компактная компоновка, reduced-motion, fallback) | GL_SMOKE_PASS |
| `smoke-desktop.log` | Полный лог `:lwjgl3:run --args="--smoke"` (`BUILD SUCCESSFUL in 2m 18s`, `SMOKE_EXIT=0`, строка `[LK-07] Smoke PASS: …`) | PASS |
| `test-reports/TEST-*.xml` (17 файлов) | JUnit XML `:core:test`: **185 тестов, 0 failures, 0 errors, 0 skipped** (155 прежних + 18 `PlacementDragTest` + 6 `AssetRegistryTest` + 4 `BattleLayoutTest` + 2 новых reduced-motion теста в `ProfilePersistenceTest` = 185; прежние тесты сохранены) | JVM_PASS |
| `apk-verify.txt` | Вывод `apksigner verify --verbose --print-certs`, `zipalign -c -P 16 4`, `apkanalyzer` (package/version/min/target SDK), лог скрипта подписи и SHA-256 для `LazyKingdoms-0.11.0-dev.apk` | PASS |
| APK | `LazyKingdoms-0.11.0-dev.apk` — 4 342 736 Б, SHA-256 `c7eeb5a353ccdc12846a55f00dfd7384e6ecc5f946ef51d92b366d9da8b5e1ce`; package `com.niqzaz.lazykingdoms`, `0.11.0-dev`/`versionCode 11`, minSdk 26, targetSdk 36; v2+v3 `true`, cert SHA-256 `4f31560abad81ef35415b9a78ec2ef64d109afdcf4cc0377a220e7b1f1dc1691`; zipalign PASS | VERIFIED локально |
| QA-архив | `LazyKingdoms-0.11.0-dev-QA.zip` — 70 записей (APK, QA-README, README, docs, evidence, реестр), ключей/паролей нет, `zipfile.testzip()` — OK; SHA-256 и размер зафиксированы в `docs/PROGRESS.md` (хеш самого архива не может быть записан внутрь него) | VERIFIED локально |
| `../docs/` (в QA-архиве) | `DRAG-AND-DROP.md`, `ASSET-PIPELINE.md`, `ASSET-REGISTRY.md`, `FIGMA-IMPORT.md`, `ART-DIRECTION.md`, `UI-UX-AUDIT.md`, обновлённые `DESIGN_SYSTEM.md`, `ARCHITECTURE.md`, `PLACEMENT-INPUT.md`, `PROGRESS.md`, `ROADMAP.md`, `BACKLOG.md`, `DECISIONS.md`, `TESTING.md` | — |
| `../../artifacts/LazyKingdoms-0.11.0-dev.apk`, `LazyKingdoms-0.11.0-dev-QA.zip` | Подписанный stable dev-ключом APK и QA-архив (без ключа/пароля/секретов; старые артефакты `0.10.0-dev` не перезаписаны — SHA-256 совпадают с базовыми) | см. `apk-verify.txt` и QA-README |

## Воспроизведение

```powershell
$env:JAVA_HOME='<jdk17>'
$env:ANDROID_HOME='<android-sdk>'
./gradlew :core:compileJava :core:test :lwjgl3:classes
./gradlew :lwjgl3:run --args="--smoke"
./gradlew :android:assembleDebug
$env:LK_DEBUG_SIGNING_DIR='<private-key-directory>'
./scripts/sign-dev-apk.ps1 -InputApk android/build/outputs/apk/debug/android-debug.apk `
    -OutputApk artifacts/LazyKingdoms-0.11.0-dev.apk `
    -ExpectedVersionName '0.11.0-dev' -ExpectedVersionCode 11
```

Скрипт подписи сам находит JDK ≥ 17 (`-JavaHome`, `LK_JAVA_HOME`, `JAVA_HOME`, `java` в PATH), проверяет версию `apksigner`, схемы v2/v3, SHA-256 сертификата `4f31560abad81ef35415b9a78ec2ef64d109afdcf4cc0377a220e7b1f1dc1691`, `zipalign` и метаданные `apkanalyzer`; при несовпадении версии/сертификата завершается с ошибкой и не создаёт выходной файл.

## Чего здесь нет

- Видео/записи экрана: инструмент записи в окружении отсутствует; вместо него — воспроизводимая последовательность кадров `lk31-drag-*` и повторяемый smoke-сценарий.
- Проверки на физическом Android-устройстве/эмуляторе (тач, safe area, FPS/память, мультитач на устройстве): устройство и AVD не обнаружены. Desktop GL smoke не заменяет эту проверку.
- Реальных PNG/TTF-ассетов из Figma: не получены; реестр и fallback-инфраструктура готовы, статусы записей — `AWAITING_EXPORT`/`PROPOSED`, ни одна запись не `AVAILABLE`/`INTEGRATED`/`VERIFIED`/`ACCEPTED`.
- CI-прогона, независимого ревью другой моделью и ручной приёмки владельцем.
- Документированного исследования референсных игр фазы 1 (PvZ, Kingdom Rush, Bloons TD 6, Rush Royale, Random Dice, Merge Tactics, Arknights, Element TD 2, Backpack Battles): в этой сессии источники не проверялись; ранее в `.3a` внешние источники в основном возвращали 403. Пробел зафиксирован в `docs/UI-UX-AUDIT.md` и `docs/ART-DIRECTION.md`, без выдумывания выводов.
