# RELEASE — Android / Google Play
Состояние: PLANNED. Публикация отдельно от защиты и готовности сборки.

## Актуальные требования (проверено 2026-12-17)
- Новые обычные приложения и обновления: target API 36 или выше. https://developer.android.com/google/play/requirements/target-sdk
- Нативные библиотеки, включая libGDX: проверить 16 KB memory pages для 64-bit. https://developer.android.com/guide/practices/page-sizes
- Новые личные аккаунты, созданные после 13.11.2023: минимум 12 участников закрытого теста непрерывно 14 дней до заявки на production. https://support.google.com/googleplay/android-developer/answer/14151465
- Повторно проверить правила перед отправкой; статус аккаунта, право регистрации/верификация и тестировщики неизвестны. Не обходить требования.
## Чек-лист
- [ ] Подтвердить applicationId, minSdk, targetSdk, versionCode/name, ABI arm64-v8a (и другие по необходимости).
- [ ] Проверить все .so и APK/AAB packaging; APK Analyzer, zipalign -c -P 16 -v 4 path.apk, ELF alignment по официальной инструкции; 16KB emulator/device (adb shell getconf PAGE_SIZE).
- [ ] Debug APK и release APK/AAB; подпись через локальный keystore/секреты, резерв ключа вне Git, не коммитить пароли.
- [ ] Реальный Android, offline, landscape, safe areas, lifecycle, отсутствие лишних permissions; тесты с новой и существующей версией сейва.
- [ ] Иконка, feature graphic, screenshots реального продукта, краткое/полное описание, категория, контентный рейтинг.
- [ ] Data Safety и Privacy Policy по фактическому поведению приложения и SDK, контакт владельца, декларации, лицензии. Не утверждать «нет данных» без проверки зависимостей и manifest.
- [ ] Play Console: verify account, app setup, internal/closed testing при применимости, production application, review.
- [ ] Tag v1.0.0 после проверок, release notes, хэши сборок; факт публикации только после появления в Play.
## Раздельные статусы
DEFENSE_READY / RELEASE_PACKAGE_READY / CLOSED_TESTING / SUBMITTED / PUBLISHED. Пока ни один не подтверждён. Не загружать неподписанный bundle как готовый.
