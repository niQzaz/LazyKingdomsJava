# LazyKingdoms: Java Edition

Русскоязычная офлайн-игра Tactical Idle Tower Defense: расставляйте магических слизней и цветы, открывайте стихийные синергии, защищайте Сердце сада и развивайте королевство. Самостоятельная реализация на Java/libGDX для Android, также настольный запуск для разработки.

**Статус:** LK-00 — дизайн 0.2 принят; LK-01 — в работе, сборки и запуск ещё не подтверждены. Это не релиз и не готовый игровой прототип.

## Быстрый старт

JDK 17, Android SDK Platform 36, Gradle 8.13. Проверьте JAVA_HOME и ANDROID_HOME; при необходимости создайте локальный local.properties с sdk.dir (не коммитить). Каркас создан вручную по структуре libGDX; официальный генератор GDX-Liftoff — эталон для сверки на LK-01.

```sh
git clone https://github.com/niQzaz/LazyKingdomsJava.git
cd LazyKingdomsJava
gradle --version
gradle wrapper --gradle-version 8.13 --distribution-type bin
./gradlew :core:test :lwjgl3:classes :android:assembleDebug
./gradlew :lwjgl3:run
adb devices
adb install -r android/build/outputs/apk/debug/android-debug.apk
```

На Windows: gradlew.bat. Первый вызов требует сети для зависимостей; сама игра не должна требовать сети. Wrapper JAR и скрипты необходимо сгенерировать официальной командой и закоммитить на LK-01. Путь APK уточнить по фактическому результату сборки. Не публиковать ключи подписи.

## Документация

| Документ | Назначение |
|---|---|
| [AGENTS.md](AGENTS.md) | Правила работы исполнителей |
| [AUDIT_RESEARCH](docs/AUDIT_RESEARCH.md) | Аудит и референсы 0.2 |
| [GDD](docs/GDD.md) | Концепция и игровые правила |
| [ARCHITECTURE](docs/ARCHITECTURE.md) | Модель, API, модули |
| [ROADMAP](docs/ROADMAP.md) | Единственный план и бюджет |
| [BACKLOG](docs/BACKLOG.md) | Критерии приёмки |
| [PROGRESS](docs/PROGRESS.md) | Только фактическое состояние |
| [DECISIONS](docs/DECISIONS.md) | Принятые и открытые решения |
| [BALANCE](docs/BALANCE.md) | Стартовые гипотезы баланса |
| [DESIGN_SYSTEM](docs/DESIGN_SYSTEM.md) | UI и арт |
| [TESTING](docs/TESTING.md) | Проверки |
| [RELEASE](docs/RELEASE.md) | Android и Google Play |
| [DEFENSE](docs/DEFENSE.md) | Подготовка к защите |
| [ASSETS](docs/ASSETS.md) | Перечень и производство ресурсов |
| [CONTENT_SCHEMA](docs/CONTENT_SCHEMA.md) | Контракты данных |
| [LEGACY_AUDIT](docs/LEGACY_AUDIT.md) | Итоги статического аудита без публикации приватных исходников |
| [THIRD_PARTY_NOTICES](THIRD_PARTY_NOTICES.md) | Происхождение ресурсов |

Не считать запланированные функции реализованными. Следующая задача: LK-01, завершить проверку каркаса, затем LK-02.
