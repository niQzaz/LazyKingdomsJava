# Свидетельства LK-07A.3a (`0.10.0-dev`)

Ветка: `feature/lk-07a-elemental-evolution`. Коммит-база до .3a: `6c4850e` (docs LK-07A.2). Все материалы получены локально 23.12.2026; Android-устройство/эмулятор и CI не запускались.

| Путь | Что это | Статус |
|---|---|---|
| `balance/balance-results.csv`, `balance-results.json`, `summary.md` | Детерминированный прогон `:core:balance` (4 baseline × 28 сценариев = 112 строк); два запуска совпали побайтно | LOCAL_SIMULATION |
| `screenshots/*.png` (99 файлов, 9 084 867 Б) + `screenshots/README.md` | Реальные кадры desktop GL smoke (`FoundationSmoke`): два касания, удержание/отмена, улучшение до ур. 3, макс. уровень, пересадка с потерей связи, две связи, конфликт, резонанс, инспекция, снаряды старт/середина/до попадания/попадание/смерть/цепь/взрыв/HP, широкая и компактная компоновка, регрессия LK-07/LK-06/Endless/challenge | GL_SMOKE_PASS |
| `smoke-desktop.log` | Лог `:lwjgl3:run --args="--smoke"` (`BUILD SUCCESSFUL`, строка `[LK-07] Smoke PASS: …`) | PASS |
| `../docs/COMBAT-BALANCE-REPORT.md` (в QA/Balance zip) | Анализ баланса, хеши, ограничения | LOCAL_SIMULATION |
| `../ELEMENTAL-IMPLEMENTATION-REPORT.md` | Отчёт реализации и происхождение 24 правил | — |

## Воспроизведение

```powershell
$env:JAVA_HOME='<jdk17>'
$env:ANDROID_HOME='<android-sdk>'
./gradlew :core:compileJava :core:test :lwjgl3:classes
./gradlew :lwjgl3:run --args="--smoke"
./gradlew :core:balance
```

Ожидаемые хеши баланса: CSV `9ad1a81b…`, JSON `914d70a9…`, summary `279d9c36…` (полные значения — в `docs/COMBAT-BALANCE-REPORT.md` §2).

## Чего здесь нет

- Записи экрана/видео (`Gameplay.mp4`) — в окружении нет записи; вместо неё воспроизводимая последовательность кадров 30–36.
- Проверки на физическом Android (тач, safe area, FPS, память) и ручной приёмки владельцем.
- CI-прогона и независимого ревью другой моделью.
