# CONTENT_SCHEMA — проектные контракты JSON
Стабильные lower_snake_case ID, schemaVersion=1; определения неизменяемы в runtime, состояние игрока отдельно. LK-02: реализован поднабор уровня v1 в assets/levels/quiet_path.json (геометрия, стартовые ресурсы); полные каталоги волн, атак, unlock и экономики ещё не реализованы.
| Catalog | Поля |
|---|---|
| slimes | id, element, role, rarity, damage, attacksPerSecond, range, manaCost, abilityId, nameKey, descriptionKey, spriteId |
| flowers | id, element, auraRadius, manaCost, nameKey, spriteId |
| enemies | id, hp, speed, heartDamage, rewardGold, resistance, abilityId, spriteId |
| synergies | id, slime (defender ID), flower (defender ID), effectId, priority, params |
| waves | id, groups[{enemyId,count,startTick,intervalTicks}], manaReward |
| levels | id, regionId, width,height,route[{col,row}], blocked[{col,row}], waveIds, startingMana, heartHP, unlockIds |
| artifacts | id, effectId, params, unlockCondition, iconId |
| legacy | id, maxRank, costs, effectId, params |
Валидировать schemaVersion, duplicate IDs, enum, ссылки, конечные положительные характеристики, разрешённые нули, границы/смежность маршрута, достаточное число клеток, wave count/interval, overflow limits, registered effect IDs, локализацию, sprite IDs для релиза. При неверных данных — диагностическая ошибка до боя, без скрытого fallback. Unknown version — явный отказ или миграция.

## Save v1 (утверждённая проектная спецификация 0.2; реализация LK-05)
Единственный источник правил сохранения — ARCHITECTURE / ARCH-06. schemaVersion, profileId, revision, epoch, nextRunSeq, activeRun (nullable: runSeq, mode, levelId, seed, epoch, consumableUsed), lastSettledRunSeq, lastSettlement, gold, biomass, wisdomSeeds, unlockedSlimeIds, unlockedFlowerIds, slimeLevels, clearedLevelIds, bestEndless, challengeBest, legacyRanks, artifactUnlocks, elixirCount, tutorial flags, settings, incubatorCounter, lastIdleHighWater, backgroundIntervalStart/rateSnapshot, pendingIdleGold, idleRemainder. Ограниченные записи рекордов; нет неограниченного списка receipts; устаревшие runSeq отклоняются. После холодного старта незавершённый бой закрывается без награды. Не хранить Android paths, UI references, secrets. Числа long где требуется; validate nonnegative/ranges; unknown content IDs обработать миграцией; неизвестная версия — явный отказ или миграция. Политика reset/idle — BALANCE / ECO-04.

LK-04: assets/content/synergies.json — реализованные рецепты, проверяются версия, уникальность ID/пар, направления, enum, конечные границы параметров и лимиты эффектов. Цена/атака/дальность пока в DefenderType, остальные каталоги по roadmap.

### Реализация 0.6.0-dev
ProfileCodec: JSON schemaVersion 1, checksum SHA-256 от канонической записи без checksum, проверка обязательных полей/ranges/duplicate keys/размера, явный fixture v0 migration; прежние пользовательские настройки мигрируют из Preferences. Файлы profile.json, profile.bak, profile.tmp, profile.bak.tmp в приватном каталоге lazykingdoms-profile; повреждённые оригиналы сохраняются в recovery/. lastSettlement содержит полный run token и фактически начисленные/переполненные суммы. Неизвестная версия блокирует игру без reset; temp сам по себе не является завершённой транзакцией. Поля поздних режимов зарезервированы, механики не реализованы.

## V4-03C · схемы маршрутов и волн v2

Версия относится к каждому документу контента независимо от сохранений. v1 уровня с `route` и v1 волн без `routeIndex` читаются как прежде (индекс 0). В v2 уровня вместо `route` обязателен `routes`: массив из 1–3 массивов объектов `{col,row}`. Одновременное задание `route` и `routes` отклоняется. Каждый путь содержит не менее двух клеток, ортогонально смежных, без повторов внутри пути. Начала — разные граничные клетки; конец у всех — одна граничная клетка. Нельзя пройти через чужой вход или разместить препятствие на любой дороге. Пересечения и общие рёбра разрешены. Размер поля 2–128 по каждой оси.

В v2 волн каждая группа `{enemyId,count,startTick,intervalTicks,routeIndex}` обязана указать индекс 0–2 (отсчёт с нуля). Допустимый индекс также проверяется относительно конкретного уровня при создании симуляции. Число врагов в группе 1–80, на волну ≤160, одновременно активных ≤80 независимо от числа входов. `startTick` 0–18000, `intervalTicks` 1–1800. Группы на одном пути упорядочены без пересечения тиков появления; на разных допустим одновременный спавн. Порядок расписания — tick, затем routeIndex. Неявного выбора случайной ветки нет: путь задан группой заранее.

Рабочие примеры: `assets/levels/junction_garden.json` и `assets/levels/junction_waves.json`. Они применяются только в тестовом саду маршрутов. Save v1 и существующие каталоги кампании не меняются.

## V4-03D · босс

В существующих схемах волн v1/v2 распознаётся дополнительный стабильный `enemyId: "boss"` (enum EnemyType.BOSS). Новых полей схемы и миграции нет. Правила щита: 4 секунды (120 тиков) половинного урона, 4 секунды полного, повтор от фактического тика появления. Значения из GD-14/BALANCE. HP 600, скорость 0.55, прорыв 8 HP, базовая стоимость 20 для эффекта золотой жилы. Рабочий пример `assets/levels/boss_garden.json` + `boss_waves.json` (v2, два входа). Другие каталоги волн не включают босса, генераторы не изменены.

### V5 (V4-10B)
Поле `rebirthEarnedAt` обязательно, nullable; непустое значение — стабильный ID пройденного актуального или исторического финала. Включено в канонический SHA-256. V1–V4 мигрируют по факту прохождения `thorn_front` до расширения, без начисления семян. V5+ не следует выводить из числа пройденных карт. См. ARCH-06 и V4_10B_SAVES.md.
