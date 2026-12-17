# Current verification

17 December 2026, Asia/Manila

The clean zero-coin submission build passed **614,003 checks** with Eclipse Temurin OpenJDK **17.0.20.1** on Windows. The game, test, and developer tool targets compiled **113**, **148**, and **123** Java files, respectively, with `--release 17 -Xlint:all` and no source warnings. The indexed collision test used **28,496** solid checks across **20,000** queries and agreed with the full scan throughout. Four standalone harnesses also passed for portal isolation and each boss’s attacks, rendering, and cleanup.

The historical totals of 613,987 and 613,982 came from runs whose test fixtures could vary in size. The isolated replay matches both counts and pins the variable herd size in the restart regression. The interim 200-coin audit build passed 613,994 checks. The final count reflects revised wallet checks and coverage for earning and spending coins in a fresh journey. [Controlled comparison and final audit](FINAL_PROJECT_AUDIT.md)

| Area | What was verified |
| --- | --- |
| Story | Highland Pact briefing and ending, River Stone confirmation and cancel, frozen clocks during reading, normal entry and exit for all three story portals, first-clear rewards, the Elder’s final report, and Keep Exploring with the same character and completed quests |
| Combat and bosses | All attack states, night bonuses, guard and dash counters, collision-safe chase, difficulty ordering, rematch minion limits, dialogue, and effect cleanup |
| Village | Daytime trips and home visits, dusk shelter, guard patrol swaps, all four raid entry points, and birds over rooftops and forest |
| UI and saves | All nine boss dialogue scenes, portrait framing, bounded text pages, the shared menu palette, map animation and pins, inventory and shop input, pause and defeat, and older journal wording after Continue |
| Fullscreen | Native Windows `run.bat` reached the fullscreen title and village through New Game. Automated viewport and click checks cover the right edge and centered map controls. Both native F11 transitions were verified in the 10 December build. |
| Startup | The native archive probe observed the startup logo mixer’s first PCM write. A separate classes-only launch from outside the project found and rendered the title assets. The 10 December verification measured a Windows audio peak of 0.656 during the splash. |
| Economy | New Game starts with 0 coins and three types of starting potions. Three optional quests and 23 ordinary boar drops fund all four smith upgrades for 105 coins. Continue restores a saved 200-coin wallet. Capacity tests cover retrying coin pickup after spending and resolving boss loot near the potion limit. |
| Audio and timing | All menu, wildlife, music, and combat recordings decode. Ambient loops return to their original waveform, overlapping effects stay below clipping, and a jump pressed just before landing triggers once while guard keeps priority |
| Assets and engine | Startup artwork, audio bank decoding, cached sprite masks, navigation, collision equivalence, and reproducible source/importer checks |

Run `test.bat` to reproduce the checks and generate current images under `build/`. Useful previews include `preview-startup-logo.png`, `preview-fullscreen.png`, `preview-river-stone.png`, `preview-victory.png`, and `preview-boss-encounters.png`.

The story test uses the real interaction and portal handlers. It positions Agyu at key locations and applies test defeat damage to verify the full progression without a manual combat run.
