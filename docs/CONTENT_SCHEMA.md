# CONTENT_SCHEMA — проектные контракты JSON
Стабильные lower_snake_case ID, schemaVersion=1; определения неизменяемы в runtime, состояние игрока отдельно. Пока файлов игровых каталогов нет, не выдавать примеры за реализованный контент.
| Catalog | Поля |
|---|---|
| slimes | id, element, role, rarity, damage, attacksPerSecond, range, manaCost, abilityId, nameKey, descriptionKey, spriteId |
| flowers | id, element, auraRadius, manaCost, nameKey, spriteId |
| enemies | id, hp, speed, heartDamage, rewardGold, resistance, abilityId, spriteId |
| synergies | id, slimeElement, flowerElement, effectId, priority, params |
| waves | id, groups[{enemyId,count,startTick,intervalTicks}], reward |
| levels | id, regionId, width,height,route[{col,row}], waveIds, startingMana, heartHP, unlockIds |
| artifacts | id, effectId, params, unlockCondition, iconId |
| legacy | id, maxRank, costs, effectId, params |
Валидировать schemaVersion, duplicate IDs, enum, ссылки, конечные положительные характеристики, разрешённые нули, границы/смежность маршрута, достаточное число клеток, wave count/interval, overflow limits, registered effect IDs, локализацию, sprite IDs для релиза. При неверных данных — диагностическая ошибка до боя, без скрытого fallback. Unknown version — явный отказ или миграция.

## Save v1 (предварительно)
schemaVersion, profileId, gold, biomass, wisdomSeeds, unlockedSlimeIds, unlockedFlowerIds, slimeLevels, clearedLevelIds, bestEndless, legacyRanks, equippedArtifactIds, settledBattleIds, lastIncomeEpochMillis, settings. Не хранить Android paths, UI references, secrets. Числа long где нужна ёмкость; validate nonnegative; неизвестные content IDs обработать миграцией. Обновление версии — отдельные migration tests.
