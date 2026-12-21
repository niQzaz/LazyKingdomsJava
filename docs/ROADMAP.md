# ROADMAP — единый план LK-00..13
20.12.2026 | ACCEPTED SPECIFICATION 0.2 | Утверждено владельцем. Реализацию и проверку см. PROGRESS; численные значения — гипотезы для playtest.

Time: original 120h / 30 days * 4h (108+12 reserve), estimated not guaranteed; confirm date and available time. Full scope remains Must, no silent removal. Freeze scope, reduce duplicate screens/content/complex implementations; if G1 slips, ask owner for adjustment. Use one runnable vertical slice early. Grade/course requests and device criteria important; release separately from store approval. 
| Existing ID | Time h | Dependencies | Exit criterion / evidence |
|---|---:|---|---|
| LK-00 | 3 | — | Audit/D0..D6 accepted; docs integration in approved separate branch |
| LK-01 | 5 | LK-00 / D6 | official wrapper; version/compile tests; desktop launch and device APK, Russian menu Back/safe areas; explain Game/Screen |
| LK-02 | 6 | 01 | 8×4 grid and route, stable world input; placement/atomic mana/selection; tests GD-03..07 |
| LK-03 | 10 | 02 | 3 waves, 2 basic slimes/flowers, basic enemy roles, pause/×2/results/retry; first complete run + repeat; test fixed tick. G1 |
| LK-04 | 12 | 03 | 6 synergy effects integrated progressively, preview/range; all tests GD-13 |
| LK-05 | 10 | 03 | profile, atomic save/backup, money/reward receipts, migration/corrupt recovery; no farm-abort |
| LK-06 | 12 | 04,05 | campaign map, unlocks, upgrades/collection+incubator purchase transactions; first full persistent flow G2 |
| LK-07 | 8 | 04,06 | Endless + seeded challenges on same model, max caps, seed/fallback smoke; tests 1000 seeds |
| LK-07A.1 | 8–12h | 07 | Independent defender cards, compact tabs, preview and explicit confirm; preserve six recipes |
| LK-07A.2 | 5–8h | 07A.1 + approval | Merge copies, local ranks, refund |
| LK-07A.3 | 8–13h | 07A.2 + matrix approval | Multi-directional synergies and combined effects |
| LK-07A.4 | 6–10h | 07A.3 | Intro, balance and regression |
| LK-08 | 10 | 05,07 | 4 wallets complete, Legacy 3 branches, idle 8h, 6 artifacts + laboratory/1 elixir, reset/receipt integration G3 |
| LK-09 | 10 | 01..08 | consistent UI, all real controls, original art + licenses, mobile legibility, feedback/audio |
| LK-10 | 10 | 09 | 8 levels/2 regions/boss/6+6 types/4 enemies, gradual unlock & full onboarding, playtest, physical device G4 |
| LK-11 | 6 | 10 | actual APK/AAB and device matrix, signed release if authorized, 16KB/ABI/SDK validation; store separate |
| LK-12 | 6 | 10,11 | documentation/defense, actual code UML, slides/video, user explains mechanics and tests |
| LK-13 | 12 | as needed | only critical fixes/regression, no new features |
Total original 120h (sum verify). D0..D6 project review produced specification; actual time of prior initialization unknown. Capacity reassess after LK-01+03. if estimate exceeds availability ask owner, not assume.
 
## Prioritization within full scope
**Must:** all advertised modes and currencies, working campaign with final boss, 6 pairs, clear purchases/placement and all screens, save, offline lifecycle, APK/device acceptance. All old target counts retained. 
**Should:** 60 FPS target, 2D original art polished, tutorial usability, 6 meaningful artifact effects, difficulty tuning; all essential controls still Must. 
**Could/after release:** more regions/12+ levels, new enemy/synergy types, evolution, intricate gear, many laboratory recipes, extra cosmetics and analytics. **Not now:** ads, network, IAP, multiplayer.
 
## Controls
One branch per stage; never force-push/merge without permission. Existing AGENTS instructions and status labels unchanged. D6 design gate accepted; LK-01 authorized. For LK-01 user needs JDK17 SDK36 Gradle8.13 and phone/emulator. First commands as README: official wrapper, ./gradlew :core:compileJava :core:test :lwjgl3:classes :android:assembleDebug, then desktop launch and adb install; do not run unknown scripts blindly. Verify baseline SHA/dirty files first locally. Build evidence in PROGRESS, acceptance in BACKLOG.

## Гейты
G0 LK-01: desktop/Android smoke; G1 LK-03: полный бой; G2 LK-06: сохранение и метацикл; G3 LK-08: все режимы; G4 LK-10: контент, баланс, обучение; G5 LK-11–12: сборки и защита. Критерии BACKLOG, факты PROGRESS.

