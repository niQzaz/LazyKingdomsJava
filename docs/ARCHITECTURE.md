# Архитектура
Статус: проектная спецификация. Реальные классы — PROGRESS.

## Модули и зависимости
android → core ← lwjgl3. core содержит приложение, UI и модель, модель не импортирует libGDX. Gradle Java 17; libGDX 1.14.2; AGP 8.11.0 / Gradle 8.13; API 36, minSdk 26 предварительно. Подтвердить в LK-01. Источники: https://libgdx.com/dev/versions/ ; https://libgdx.com/dev/project-generation/ ; https://developer.android.com/build/releases/agp-8-11-0-release-notes .
Пакет com.niqzaz.lazykingdoms — предварительный applicationId, окончательно подтвердить до публикации. Папки добавляются по необходимости: application, screens, battle, entities, combat, synergy, world, generation, content, progression, economy, persistence, rendering, assets, ui, audio.

## Слои
Platform launcher → LazyKingdomsGame → Screen (Scene2D, Input) → команды приложения → домен (battle/meta) → интерфейсы репозиториев. Отрисовка получает read-only BattleSnapshot. Домен не читает глобальный Gdx и не вызывает UI; persistence/JSON — адаптер. Game владеет общим AssetManager/SpriteBatch; Screen освобождает только свои ресурсы. Не использовать Box2D без требования, DI/ECS — не нужны на старте.
```mermaid
flowchart TD
 A[AndroidLauncher] --> G[LazyKingdomsGame]
 L[Lwjgl3Launcher] --> G
 G --> UI[Screen / Input / Renderer]
 UI --> AP[Application services]
 AP --> B[BattleSimulation]
 AP --> M[Economy / Campaign / Legacy]
 B --> C[ContentCatalog]
 M --> C
 AP --> S[SaveRepository]
```

## Доменные контракты
- Cell(col,row), Grid(width,height,blocked,occupants), Route(cells), Position(distance): маршрут и интерполяция, без графики.
- Slime/Flower/Enemy: instanceId, definitionId, position, mutable runtime state; определения immutable.
- BattleState: phase, waveIndex, heartHP, mana, active entities, elapsedTicks, battleId. Команды place/remove/start/pause/resume/nextWave возвращают результат с причиной отказа.
- BattleSimulation.tick(): fixed 1/30 sec (проектно); accumulator в адаптере, ограничение delta и числа шагов, ×2 увеличивает симуляцию не FPS. Стабильная сортировка ID, RNG передаётся явно; одинаковый seed/команды/тики → одинаковый результат в рамках проверенной среды. Не обещать побитовую детерминированность всех устройств без тестов.
- Порядок тика: spawn → статусы → движение/прорыв → цели/атаки → снаряды/эффекты → удаление и награды → завершение. Точный порядок закрепить тестами LK-03. Не изменять коллекцию при итерации; очередь событий/удалений.
- PREPARATION → RUNNING ↔ PAUSED; RUNNING → WAVE_COMPLETE → PREPARATION либо VICTORY/DEFEAT. Terminal state immutable. Пауза сохраняет таймеры; RUNNING нельзя редактировать даже через PAUSED.
- SynergyResolver.resolve(slime,flowers,rules) → optional match. EffectRegistry связывает effectId и реализацию CombatEffect; отдельные эффекты и ограничения вторичных атак.
- ContentCatalog загружает и валидирует ссылки/диапазоны/уникальность. JSON DTO не равны runtime state.
- CampaignService, EconomyService, RewardService, OfflineIncomeService, LegacyService: команды возвращают изменённый PlayerProgress; баланс/прогресс не изменяется UI.
- MapGenerator(seed, constraints) → validated map or explicit failure; ограничение попыток и авторский fallback.
- SaveRepository.load/save: primary/temp/backup, validate before replace; версия schemaVersion, миграции, read-back тест. Награда + receipt + timestamp в одной транзакции сохранения. Не выдавать награду UI, пока запись не подтверждена. При повреждении primary попробовать backup; сообщить о восстановлении, не стирать повреждённые данные молча.
- PlayerProgress: permanent currency, collection, levels, unlocks, campaign, best scores, legacy, settings, settledBattleIds, lastIncomeTimestamp. Незавершённая битва может сбрасываться. Для повторных уровней новый уникальный battleId, повтор старого receipt идемпотентен; продумать ограничение истории без повторной выдачи.
- Offline clock инъецируется; max(0,min(now-last,8h)), сохранение награды и времени вместе; при откате часов не уменьшать high-water timestamp. Полная защита от изменения системного времени невозможна офлайн.

## UI
FitViewport или ExtendViewport после device-тестов; поле квадратные клетки, ориентация landscape, safe area Android, масштаб HUD. Scene2D Stage/skin, SpriteBatch/TextureAtlas; FreeType или заранее сгенерированный кириллический BitmapFont с лицензией. Не создавать текстуры в render. Pause/resume/dispose; графические ресурсы восстанавливать корректно, не дублировать AssetManager.

## Тестирование
Чистая модель JUnit, seeded fixtures, headless только при необходимости. Разделять build, desktop smoke, device smoke, release verification. См. TESTING.
