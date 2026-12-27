# Скриншоты LK-07A.3a (`0.10.0-dev`) — индекс свидетельств

Источник: `:lwjgl3:run --args="--smoke"` (FoundationSmoke), реальные кадры libGDX/GL, скопированы из `L:\build\lk07a3a-smoke\screenshots\` после успешного прогона 23.12.2026 (`SMOKE_EXIT=0`, см. `../smoke-desktop.log`). Всего 99 PNG, 9 084 867 байт. Размер кадров: 1280×720 (широкая компоновка) и 1000×650 (компактная). Имена и последовательность кадров воспроизводимы повторным smoke-запуском.

## Обязательные состояния LK-07A.3a

| Требуемое состояние | Файл(ы) | Что подтверждает кадр |
|---|---|---|
| Выбранная карточка | `01-card-selected.png`, `selection.png`, `card-selected.png` | Карточка «Огонь» выделена, кнопки подтверждения нет; подсказка про второе касание/удержание. |
| Удержание / прогноз | `02-hold-preview.png`, `05-first-aura-preview.png`, `18-two-links-preview.png`, `25-resonance-hold-preview.png`, `compact-hold-preview.png` | Призрак защитника/цветка, радиус, цена, остаток маны, урон и изменения связей; мана не списана. |
| Удержание отменено | `03-hold-cancelled.png`, `compact-hold-cancelled.png` | После отмены (свайп/выход за поле) поле и мана как до удержания. |
| Мгновенная посадка (2 касания) | `04-instant-placement.png`, `06-first-aura-placed.png` | Слизень/цветок поставлены сразу по `touchUp`, мана списана, выбор снят. |
| Мгновенное улучшение | `08-upgrade-hold-preview.png` → `09-instant-upgrade-level2.png`, `10-upgrade-to3-hold-preview.png` → `11-level3-placed.png`, `before-upgrade.png` → `after-upgrade.png` | Прогноз «ур. 1 > 2 / 2 > 3», цена, урон до/после; после `touchUp` — уровень 2/3, 2–3 золотые точки, «Ур. N», суммарная оплата. |
| Максимальный уровень | `12-max-level-hold-preview.png`, `13-max-level-rejected.png`, `14-inspect-level3.png` | Отказ на ур. 3 без списания маны, причина в нижней строке, инспекция ур. 3. |
| Пересадка | `15-lost-link-hold-preview.png`, `16-move-drag-forecast.png`, `17-moved.png`, `locked-move.png`, `flower-inspect-compact.png` | Прогноз потери связи при пересадке, drag обновляет прогноз, после `touchUp` перенос завершён; после первой волны пересадка заблокирована. |
| Первый активный эффект | `06-first-aura-placed.png`, `07-first-aura-inspect.png`, `05-first-aura-preview.png` | После посадки цветка у слизня появляется активная связь «Поджог»; инспекция показывает уровень, урон, скорость атаки, радиус, синергию, возврат и доступность пересадки. |
| Две активные связи | `18-two-links-preview.png` → `19-two-links-placed.png`, `20-two-links-inspect.png` | Слизень с двумя активными эффектами (например, Поджог + Цепь), инспекция перечисляет обе связи. |
| Конфликт | `21-conflict-hold-preview.png`, `22-conflict-three-flowers.png`, `23-conflict-inspect.png` | Третий цветок отклонён/не активен: причина `CAP_REACHED`/`GROUP_CONFLICT` видна в прогнозе и инспекции; мана не списана. |
| Потерянная связь | `15-lost-link-hold-preview.png`, `17-moved.png` | В прогнозе связь помечена «потеряно»; после пересадки связь отсутствует, инспекция объясняет причину. |
| Старт снаряда | `30-projectile-start.png` | Снаряд только что создан, HP врага ещё не изменилось (урон не нанесён при выстреле). |
| Середина полёта | `31-projectile-mid.png` | Снаряд в полёте между слизнем и целью, HP цели прежнее. |
| До попадания | `32-projectile-pre-impact.png` | Снаряд рядом с целью, HP ещё прежнее. |
| Попадание | `33-impact.png` | Снаряд исчез, HP цели уменьшилось/цель погибла в этот тик, импульс эффекта. |
| Изменение HP | `36-hp-change.png` | HP врага/Сердца изменилось только после попадания/утечки (ср. `29-wave-cleared-leaked-heart.png`: 17/20 после утечки). |
| Смерть врага | `34-death.png` | Враг исчез после попадания, награда/убийство зафиксированы в тот же тик. |
| Цепь | `35-chain.png`, `42-chain.png` | Вторичные цели получили урон после первичного попадания (Вода + Молния). |
| Взрыв | `43-explosion.png` | Урон по области вокруг фактической точки попадания (Огонь/Природа + Тьма). |
| Активная волна | `28-wave-active.png`, `41-active-wave.png`, `combat.png`, `boosted-damage-in-battle.png`, `pause.png` | RUNNING-состояние: карточки заблокированы «После волны», волна идёт, снаряды в полёте, pause/×2. |
| Широкая компоновка | `board-wide.png`, `inspect-wide.png`, `garden-wide.png`, `27-weak-defense-ready.png`, `40-full-garden-board.png` | Слизни слева, цветы справа, карта по центру, статистика сверху, динамическая информация/подсказка снизу. |
| Компактная компоновка | `compact-empty.png`, `compact-resized.png`, `compact-hold-preview.png`, `compact-hold-cancelled.png`, `compact-garden-board.png`, `garden-compact.png`, `garden-compact-flowers.png`, `flower-inspect-compact.png`, `inspect.png` | Вкладки «Слизни»/«Цветы», тот же состав и цены, инспекция и прогноз без обрезки текста. |
| Резонанс | `24-light-slime.png`, `25-resonance-hold-preview.png`, `26-resonance-inspect-actual-damage.png` | Чистый резонанс: +25% урона и +10% радиуса, инспекция показывает фактический урон (20 → 25). |
| Тестовый сад: сброс и волны | `38-reset.png`, `40-full-garden-board.png`, `41-active-wave.png`, `44-wave1-cleared.png`, `45-wave2-cleared.png`, `46-victory-result.png`, `garden-wide.png`, `garden-compact.png` | Изолированный тестовый сад: сброс, полная доска, волны 1–3, победа; профиль/экономика/рекорды не затронуты. |
| Уменьшенная анимация | `reduced-motion-on.png` | Настройки → «Меньше анимаций: вкл.» (действует в сессии). |
| Регрессия LK-07/LK-06 | `home.png`, `campaign-map.png`, `modes.png`, `modes-record.png`, `endless-*.png`, `challenge-*.png`, `workshop-before.png`, `incubator-*.png`, `elixir-*.png`, `elixir-consumed-after-restart.png`, `cold-restart.png`, `corrupt-blocked.png`, `backup-restored.png`, `reset-confirm.png`, `reset-complete.png`, `result.png`, `retry.png`, `abandoned-restart.png`, `between-waves.png`, `placed.png`, `inspect.png` | Карта кампании, Endless (добровольное завершение/рекорд/поражение), сгенерированное испытание, мастерская/инкубатор/эликсир, холодный рестарт/бэкап/повреждение, сброс. |

## Воспроизводимая последовательность кадров полёта

`30-projectile-start.png` → `31-projectile-mid.png` → `32-projectile-pre-impact.png` → `33-impact.png` → `34-death.png` → `35-chain.png`/`43-explosion.png` → `36-hp-change.png`. Последовательность делает `FoundationSmoke` в детерминированном сценарии (seed 42): на кадрах 30–32 HP цели не уменьшается, на 33 — уменьшается; зависших снарядов после волны нет (smoke проверяет отсутствие снарядов в `PREP`). Видео `LazyKingdoms-0.10.0-dev-Gameplay.mp4` не записывалось (в окружении нет записи экрана); его роль выполняет эта воспроизводимая последовательность.

## Что НЕ копировалось

Старые файлы прошлых срезов (`aura-preview.png`, `lab-*.png`, `merge-*.png`, `six-pairs.png`, `test-garden.png` и т. п.) в `evidence/lk07a3a/` не входят: они относятся к LK-07A.1/A.2 и сохранены в истории/предыдущих свидетельствах. Скриншоты не являются доказательством поведения на физическом Android-устройстве.
