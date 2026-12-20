# LazyKingdoms: Java Edition

Русскоязычная офлайн-игра Tactical Idle Tower Defense: расставляйте магических слизней и цветы, открывайте стихийные синергии, защищайте Сердце сада и развивайте королевство. Самостоятельная реализация на Java/libGDX для Android, также настольный запуск для разработки.

**Статус:** LK-00 — дизайн 0.2 принят; LK-01 — принят владельцем; LK-02 — поле и подготовка реализованы, автоматические проверки и APK готовы; ожидается приёмка на Android. Это не релиз и не готовый игровой прототип.

## Быстрый старт

JDK 17, Android SDK Platform 36, Gradle 8.13. Проверьте JAVA_HOME и ANDROID_HOME; при необходимости создайте локальный local.properties с sdk.dir (не коммитить). Каркас создан вручную по структуре libGDX; структура сверена с публичным шаблоном GDX-Liftoff на LK-01. Официальный wrapper 8.13 включён.

```sh
git clone --branch feature/lk-02-grid https://github.com/niQzaz/LazyKingdomsJava.git
cd LazyKingdomsJava
./gradlew --version
./gradlew :core:test :lwjgl3:classes :android:assembleDebug
./gradlew :lwjgl3:run
adb devices
adb install -r android/build/outputs/apk/debug/android-debug.apk
```

На Windows: gradlew.bat. Первый вызов требует сети для зависимостей; сама игра не должна требовать сети. Wrapper JAR и скрипты официального Gradle 8.13 уже закоммичены; глобальный Gradle не требуется. Путь APK уточнить по фактическому результату сборки. Не публиковать ключи подписи.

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

Не считать запланированные функции реализованными. Следующая задача: подтвердить LK-02 на Android, затем LK-03.

### LK-01
Версия 0.2.0-dev: стартовое меню, экран подготовки (без боя), настройка крупных пояснений, подтверждение выхода. `./gradlew :lwjgl3:run --args="--smoke"` — ограниченный desktop GL smoke с реальными Scene2D-событиями; нужен графический дисплей (Linux CI: xvfb-run). Доказательства и блокеры — docs/PROGRESS.md.

### LK-02
0.3.0-dev: Начать → Тихая тропа. Огонь 40, Цветок природы 25, мана 140. Выбрать карточку и тапнуть свободную клетку; тап по своему защитнику без выбранной карточки — пересадить/убрать. Проверить путь — только демонстрация перемещения по дороге; волны и бой на LK-03.

Debug APK из разных CI запусков может иметь разные временные подписи; при отказе установки сначала удалить предыдущую debug-версию (сброс локальных настроек).
