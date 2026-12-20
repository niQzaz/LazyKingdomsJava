# Third-party notices
Реестр зависимостей и ресурсов; не является завершённым юридическим комплектом релиза.
| Компонент | Происхождение | Лицензия / действие |
|---|---|---|
| libGDX 1.14.2 | https://github.com/libgdx/libgdx | Apache-2.0; проверить LICENSE/NOTICE и транзитивные зависимости перед релизом |
| LWJGL3 | https://www.lwjgl.org/ | BSD-3-Clause; проверить точные артефакты и нативные лицензии |
| JUnit 4.13.2 | https://junit.org/junit4/ | EPL-1.0; test-only |
| Gradle / AGP | https://gradle.org/ ; https://developer.android.com/build | инструменты сборки, проверить применимые условия |
| Графика/аудио/шрифты | пока отсутствуют | добавлять записи до коммита ресурса |

Не включены приватные Unity-исходники и чужие игровые ассеты. Полный список зависимостей, лицензий и NOTICE проверить по реально разрешённым артефактам, включая native libraries, до релиза. Для каждого добавленного ресурса: путь, автор, источник, лицензия, дата, изменения. Публичность репозитория сама по себе не является лицензией на исходный код; выбор лицензии проекта остаётся за владельцем.

## LK-01 — шрифт
- `assets/ui/nunito.fnt`, `assets/ui/nunito.png`: Nunito Bold, The Nunito Project Authors (2014), https://github.com/googlefonts/nunito; SIL OFL 1.1, полный текст в `assets/licenses/Nunito-OFL.txt`. Растеризованы локально 20.12.2026 из Nunito_700Bold.ttf скриптом `scripts/generate_font.py` (латиница, русская кириллица, цифры, пунктуация). Рантайм полностью офлайн.
- `gradlew`, `gradlew.bat`, `gradle/wrapper/gradle-wrapper.jar`: официальные Gradle 8.13 wrapper, Apache-2.0; SHA-256 wrapper JAR: `81a82aaea5abcc8ff68b3dfcb58b3c3c429378efd98e7433460610fecd7ae45f`.
