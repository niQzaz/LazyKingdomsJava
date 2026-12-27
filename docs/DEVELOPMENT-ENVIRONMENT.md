# Окружение разработки LazyKingdoms

Документ описывает переносимые требования и отдельно — локальную конфигурацию рабочей машины. Секреты (пароли, содержимое ключей, приватные backup-файлы) в документ и репозиторий не включаются.

## 1. Переносимые требования (для любой машины)

| Компонент | Требование |
|---|---|
| Java | JDK 17 (toolchain `core` требует `languageVersion = 17`; JDK 17+ допускается для запуска Gradle, но toolchain ищет именно 17). |
| Gradle | Официальный wrapper 8.13 из репозитория (`./gradlew`, `gradlew.bat`). Глобальный Gradle не нужен. |
| Android SDK | Platform 36 (`compileSdk 36`, `targetSdk 36`), `minSdk 26`, build-tools с `zipalign`/`apksigner` (например 36.x/37.x), platform-tools (`adb`), опционально cmdline-tools (`apkanalyzer`). |
| Переменные | `JAVA_HOME` — на JDK 17; `ANDROID_HOME` или `ANDROID_SDK_ROOT` — на Android SDK. Допускается локальный `local.properties` с `sdk.dir` (не коммитить). |
| Пакет | `com.niqzaz.lazykingdoms` — не менять. |
| Ключ подписи | Только вне репозитория; каталог задаётся `LK_DEBUG_SIGNING_DIR` или параметром `-KeyDirectory`. В каталоге: `lazykingdoms-debug.p12`, `password.txt`, `README.txt`. |

> Важно для Windows: если в `PATH` первым стоит Java 8, дочерние процессы (PowerShell, `apksigner`, Gradle daemon) могут подхватить её. Перед сборкой и подписью явно задавайте `JAVA_HOME` на JDK 17 и/или используйте `scripts/sign-dev-apk.ps1`, который сам выбирает подходящий JDK.

### 1.1. Сборка и проверки

```powershell
# Из корня репозитория (пример для PowerShell)
$env:JAVA_HOME = '<путь-к-JDK-17>'
$env:ANDROID_HOME = '<путь-к-Android-SDK>'
.\gradlew.bat --version
.\gradlew.bat :core:test
.\gradlew.bat :lwjgl3:classes
.\gradlew.bat :lwjgl3:run --args="--smoke"
.\gradlew.bat :android:assembleDebug
```

APK после сборки: `android/build/outputs/apk/debug/android-debug.apk`. Версия и `versionCode` задаются в `android/build.gradle`.

### 1.2. Подпись dev-APK

```powershell
$env:LK_DEBUG_SIGNING_DIR = '<приватный-каталог-ключа>'
pwsh scripts/sign-dev-apk.ps1 `
  -InputApk android/build/outputs/apk/debug/android-debug.apk `
  -OutputApk artifacts/LazyKingdoms-<версия>-dev.apk
```

Скрипт:
- проверяет наличие JDK 17+ и выбирает его для дочерних процессов (не полагается на Java 8 из `PATH`);
- проверяет `zipalign` (вход и результат), подписывает `apksigner` (v2/v3), сверяет SHA-256 сертификата с ожидаемым;
- отказывается перезаписывать существующий выходной APK;
- печатает метаданные пакета и SHA-256 APK, не печатает пароль.

Ожидаемый SHA-256 сертификата dev-подписи: `4f31560abad81ef35415b9a78ec2ef64d109afdcf4cc0377a220e7b1f1dc1691`.

### 1.3. Артефакты и evidence

Переносимая структура (относительно корня репозитория):
- артефакты релизов/срезов: `artifacts/` (игнорируется Git);
- доказательства: `evidence/<срез>/` (скриншоты, smoke-логи, отчёты; игнорируется Git).

Предыдущие артефакты не перезаписываются: новая версия получает новое имя (`LazyKingdoms-0.11.0-dev.apk`, `LazyKingdoms-0.11.0-dev-QA.zip`).

## 2. Локальная конфигурация рабочей машины (Windows)

Раздел описывает фактическую машину владельца и не является требованием для других машин. Абсолютные пути не должны попадать в исходный код и общие Gradle-конфигурации.

| Что | Фактическое значение |
|---|---|
| Репозиторий | `D:\UserData\Mk-1\Documents\Проект по умолчанию\LazyKingdomsJava` |
| Диск `L:` | `SUBST`-сопоставление на корень репозитория: `L:\` → `D:\UserData\Mk-1\Documents\Проект по умолчанию\LazyKingdomsJava` |
| Артефакты | `L:\artifacts\` (физически `<репозиторий>\artifacts\`) |
| Evidence | `L:\evidence\` (физически `<репозиторий>\evidence\`) |
| JDK 17 | `D:\ProgrammsAmir\Android\jdk-17` (Temurin 17.0.21.1, установлен портативно 23.12.2026) |
| JDK 21 (доп.) | `C:\Program Files\Android\Android Studio\jbr`, `C:\Program Files\Android\openjdk\jdk-21.0.8` |
| Java по умолчанию в PATH | Java 8 (`C:\ProgramData\Oracle\Java\javapath\java.exe`) — не использовать для сборки |
| Android SDK | `C:\Users\Mk-1\AppData\Local\Android\Sdk` (`platforms/android-36`, build-tools 35.0.0/36.0.0/36.1.0/37.0.0) |
| `adb` / `emulator` | `%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe`, `...\emulator\emulator.exe`; AVD не созданы, устройств не подключено |
| Ключ подписи | Вне репозитория, каталог передаётся через `LK_DEBUG_SIGNING_DIR` или `-KeyDirectory`; путь и содержимое в документацию/репозиторий не включаются |

### 2.1. Механизм и восстановление `L:`

`L:` создан командой `subst` и существует только в пределах текущего входа Windows (не переживает перезагрузку/выход из системы). Проверка:

```powershell
subst
Test-Path L:\
Test-Path L:\.git
```

Безопасное восстановление (только если `subst` не показывает `L:`; не создавать поверх существующего):

```powershell
subst L: "D:\UserData\Mk-1\Documents\Проект по умолчанию\LazyKingdomsJava"
```

После этого проверить `L:\artifacts`, `L:\evidence` и `git -C L:\ status`.

### 2.2. Восстановление окружения в новой сессии OpenCode

1. Проверить `Get-Location`, `Test-Path L:\`, `subst`.
2. При отсутствии `L:` восстановить сопоставление командой выше (убедившись, что исходный путь существует и `L:` свободен).
3. Проверить репозиторий: `git -C L:\ status`, `git -C L:\ branch -avv`, `git -C L:\ log -5 --oneline`, `git -C L:\ worktree list`, `git -C L:\ stash list`.
4. Убедиться, что `artifacts/` и `evidence/` предыдущих этапов на месте (сверить SHA-256 известных артефактов, не перезаписывать их).
5. Задать на процесс `JAVA_HOME` на JDK 17 и `ANDROID_HOME` на Android SDK.
6. Проверить `.\gradlew.bat --version` и при необходимости `:core:test`.
7. Для подписи задать `LK_DEBUG_SIGNING_DIR` и использовать `scripts/sign-dev-apk.ps1`.
8. Проверить `adb devices` (реальное устройство/эмулятор), не подменять Android-проверку desktop smoke-тестом.
