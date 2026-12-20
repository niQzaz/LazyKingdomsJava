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
