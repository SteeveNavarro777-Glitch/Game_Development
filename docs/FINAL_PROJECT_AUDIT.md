# AGYU Final Project Audit

17 December 2026, Asia/Manila · Bukidnon State University · OOP and DSA course submission

## Initial condition

The workspace was based on Git commit `3f43b243` and had local defense documentation and editor settings. Its original regression run passed 613,904 checks with the workspace’s local assets. The separate Downloads copy contained the defense change from 1,000 to 200 starting coins plus a startup comment edit. The Java comparison found no other source differences between those copies. All 35 test sources and 1,103 runtime resource files matched between the two copies. The first audit retained the 200-coin demonstration balance. The submission now restores the intended 0-coin start.

## Why the check count changed by five

`GamePanel.reset()` picks a random forest seed for a normal new session. `ForestEncounters` uses randomness to size the boar groups. Its first four herds have sizes 1 through 4. The remaining eight each have 1 through 4 boars. The test defeats Agyu, restarts the journey, and runs one assertion per boar cooldown slot. The number of successful assertions can differ between runs because the fixture picks a different herd size. The starting wallet is independent of that loop. [Session reset](../src/app/GamePanel.java#L288) · [Encounter generation](../src/entities/ForestEncounters.java) · [Per-boar assertion](../tests/ForestTests.java#L112)

The controlled replays used isolated copies of the original sources and identical portable assets. The test instrumentation supplied a chosen seed and printed per-suite counts. It left the original assertions intact.

| Starting coins | Seed | Boar slots in restart test | `ForestTests` checks | All counted checks |
| ---: | ---: | ---: | ---: | ---: |
| 1,000 | 0 | 30 | 28,406 | 613,981 |
| 200 | 0 | 30 | 28,406 | 613,981 |
| 200 | 1 | 25 | 28,401 | 613,976 |
| 1,000 | 44 | 36 | 28,412 | 613,987 |
| 200 | 7 | 31 | 28,407 | 613,982 |

The same-seed test proves the wallet edit leaves this count unchanged. The five fewer slots account for five fewer successful assertions, with the other suite contributions equal. The historical logs retained the aggregate totals and omitted their runtime seeds, so the actual seeds used in those historical runs cannot be recovered. The values 44 and 7 reproduce the reported totals under controlled conditions. The final regression injects a stable seed into this restart fixture. The normal game keeps its random encounter seed, and `ForestRevisionTests` still covers multiple seeds. [Restart test](../tests/ForestTests.java#L95) · [Multi-seed tests](../tests/ForestRevisionTests.java)

## Verified issues and edits

| Finding | Change and evidence | Source |
| --- | --- | --- |
| The temporary defense build initialized the wallet at 200 coins. | New Game uses the empty wallet. Continue restores saved coins, including the prior 200-coin balance. The economy regression earns 38 coins from the three optional quests and 69 from ordinary boar drops, then spends 105 at the smith to buy the four upgrades in order. | [Player constructor](../src/entities/Player.java#L52) · [Wallet](../src/dsa/Wallet.java) · [Economy regression](../tests/NpcTests.java) · [Save regression](../tests/TitleMenuTests.java) |
| A legitimate saved wallet near its maximum could overflow on a pickup. The drop previously set `collected` before attempting the credit. The bundle count calculation could also overflow for an exceptionally large positive reward. | Pickup commits after a successful deposit. A full wallet leaves the bundle recoverable. Reward partitioning uses a wider intermediate and still sums to the exact reward. The capacity test covers a saved wallet at the limit and retry after spending. | [Wallet](../src/dsa/Wallet.java) · [CoinDrop](../src/entities/CoinDrop.java) · [Capacity test](../tests/SmithShopTests.java#L221) |
| The save format accepts potion quantities up to the signed-integer limit. Automatic defeat rewards could throw while processing a boss already marked complete. | Automatic loot fills available inventory capacity, allowing the event to finish. Regular inventory additions and optional quest claims retain their validated behavior. The story regression exercises a real first-clear event at the limit. | [Inventory.addLoot](../src/dsa/Inventory.java#L34) · [Reward event consumer](../src/app/GamePanel.java#L912) · [Quest claims](../src/dsa/SideQuests.java) · [Session regression](../tests/GameTests.java) |
| The story regression reached victory without exercising the Keep Exploring action. | The session test invokes the existing action and checks the same player and storyline state, then retains the separate restart checks. | [Session regression](../tests/GameTests.java) |
| The collision grid created a list for each tile, including empty ones. Bridge drawing also recreated constant colors and evaluated branches for tile types it could never receive. | The index allocates lists on demand, and the query walks populated lists by index. Ground rendering reuses constant colors and draws the same bridge edges. | [World.index](../src/world/World.java#L329) · [World.blocked](../src/world/World.java#L358) · [World.drawGround](../src/world/World.java#L393) |
| A missing startup effect ID could reach the resource loader as a null path. | The decoder reports a missing effect through the existing checked I/O error and startup fallback. The native smoke also verified cue playback starts with the shipped bank. | [GameSfx.readEffect](../src/rendering/GameSfx.java#L219) |
| A launcher could proceed after a failed directory change or hide the build or Java exit code. | All three batch launchers check the working directory. Run preserves the error code. Builds target Java 17 explicitly and compile with all source warnings enabled. Two unused imports were removed. | [Run](../run.bat) · [Test](../test.bat) · [Tools](../tools.bat) · [Build](../build.ps1) · [GamePanel](../src/app/GamePanel.java) · [Boss dialogue screen](../src/rendering/BossDialogueScreen.java) |

The review covered the production Java files for source warnings, state mutations, event ordering, navigation, resource loading and lifecycle, rendering, and save validation. It kept compatibility reads, mirrored art routines, and separate import tools where they still serve a documented caller. `JourneySave` stages and replaces writes, restores existing saves, and retains saved player resources and story milestones. The scenario tests exercise these paths through Pause and Continue. [Save reader and writer](../src/app/JourneySave.java) · [Save regression](../tests/TitleMenuTests.java)

## OOP and DSA in the running game

| OOP principle | Gameplay example and method |
| --- | --- |
| Encapsulation | `Wallet.spend` checks the private balance. `Inventory.consume` checks available stock before modifying private quantities. `Player.damage` resolves defense and health through its own rules. [Wallet](../src/dsa/Wallet.java#L24) · [Inventory](../src/dsa/Inventory.java) · [Player](../src/entities/Player.java) |
| Inheritance | `TankBoss`, `MageBoss`, and `FighterBoss` extend `ArenaBoss`, which inherits health and the enemy lifecycle from `Enemy`. [Boss base class](../src/entities/ArenaBoss.java) · [Enemy](../src/entities/Enemy.java) |
| Polymorphism | `GamePanel.updateWorld` updates different `Enemy` subclasses through one collection. `ArenaBoss.tick` dispatches each boss’s `planAttack` and `strike`. [Update loop](../src/app/GamePanel.java#L447) · [Boss behavior](../src/entities/ArenaBoss.java#L152) |
| Abstraction | `Drawable` exposes depth and drawing. `Damageable` exposes health and damage. Callers work through those contracts. [Drawable](../src/contracts/Drawable.java) · [Damageable](../src/contracts/Damageable.java) |
| Composition | A `Player` owns inventory, wallet, equipment, and separate timing and resource components. The dash coordinates energy, motion, and collision. [Player components and input](../src/entities/Player.java) · [DashMotion](../src/combat/DashMotion.java) |

| Required DSA | Active application and method |
| --- | --- |
| Arrays | `Hotbar.swap` changes two fixed slot positions. The world uses 2D terrain, edge and navigation arrays. [Hotbar.swap](../src/dsa/Hotbar.java#L29) · [World](../src/world/World.java) |
| Circular singly linked list | `CircularList.add` appends through a tail pointer and `advance` follows the repeating ring in constant time. Enemy and villager local patrols advance this cursor. [CircularList](../src/dsa/CircularList.java) · [Villager patrol](../src/entities/Npc.java#L256) · [Enemy patrol](../src/entities/Enemy.java#L120) |
| Queue | `Pathfinder.distances` uses `ArrayDeque.addLast` and `removeFirst` for BFS. `GamePanel.processEvents` consumes queued defeats after actor updates. [BFS](../src/dsa/Pathfinder.java#L67) · [Defeat queue](../src/app/GamePanel.java#L912) |
| Stack | `Pathfinder.find` uses an `ArrayDeque` as a LIFO stack. It pushes nodes while backtracking through parents, then pops them in walking order. [A* and route reconstruction](../src/dsa/Pathfinder.java#L27) |
| Graphs | The navigation grid forms an implicit graph of walkable tiles and cardinal edges. `QuestLog.ready` checks incoming prerequisite IDs before `finish` marks a quest. [Pathfinder](../src/dsa/Pathfinder.java) · [Quest prerequisites](../src/dsa/QuestLog.java#L48) |
| Heap and priority queue | A* uses Java’s `PriorityQueue` ordered by path cost plus Manhattan distance. The shortest-path tests compare it with BFS. [A*](../src/dsa/Pathfinder.java#L27) · [Regression](../tests/GameTests.java) |
| HashMap | `Inventory.count`, `add`, and `consume` use a `HashMap` from item to quantity. `QuestLog` uses a `LinkedHashMap` to keep stable save ordering. [Inventory](../src/dsa/Inventory.java) · [QuestLog](../src/dsa/QuestLog.java) |
| HashSet | `QuestLog.finish` tracks completed IDs in a set. `SpearAttack.update` uses hit-window sets to avoid duplicate hits on the same target. [QuestLog.finish](../src/dsa/QuestLog.java#L53) · [SpearAttack](../src/combat/SpearAttack.java#L297) |

BFS visits vertices and edges in distance order on the unit-cost graph. A* uses its heuristic for a particular destination. `World.blocked` checks nearby candidates and actual footprints, and its test compares it to `blockedBruteForce`. For rendering, `GamePanel` sorts the visible `Drawable` list by ground-depth position so the near sprite draws last. [Collision reference](../src/world/World.java#L375) · [Depth sort](../src/app/GamePanel.java#L1064) · [Defense walkthrough](README.md) · [Exact tuning locations](GAME_TUNING.md)

## Performance observations

The comparison used equal portable assets, seed 7, Temurin 17 on the same Windows machine, four warmups and nine measured repetitions per variant. Allocation comes from the calling thread’s allocated-byte counter. Collision reused 100,000 deterministic query shapes. The timings describe this run and can vary with the JVM and system load.

| Measurement | Original | Audited |
| --- | ---: | ---: |
| Allocated collider bucket lists, out of 30,720 cells | 30,720 | 15,737 |
| Median world construction time | 104.40 ms | 91.39 ms |
| Median total bytes allocated during world construction | 27,916,792 B | 28,734,952 B |
| Median collision time for 100,000 queries | 46.92 ms | 40.86 ms |
| Median measured allocation for 100,000 queries | 0 B | 0 B |
| Blocked queries and solid candidates checked | 35,994 / 102,942 | 35,994 / 102,942 |
| Four ground viewports, pixel CRC32 | `a3f1c940` | `a3f1c940` |

The grid retains 14,983 fewer list objects at this seed. Whole-world allocation was higher in this sample and includes world generation, geometry and navigation work. The audit makes no claim of lower overall allocation, a higher sustained frame rate, or a measured improvement in the audio mixer. The ground comparison included village, bridge, forest, and map-margin views. The full 20,000-query collision regression independently checks equivalence including gates and arena boundaries.

The existing engine already uses fixed-step simulation with interpolated rendering, camera culling, preloaded sprite frames, navigation versioning, cached NPC route steps, bounded boss effect lists, a predecoded SFX bank with a bounded voice mix, and streamed music that closes its input. Gate changes invalidate the route cache. The regression exercises NPC trips and schedules, guard rotation, one raid per night, individual boss phases, and audio mixing. [Game loop](../src/app/GamePanel.java#L368) · [Navigation](../src/app/GamePanel.java#L869) · [VillageRoute](../src/world/VillageRoute.java) · [Asset loading](../src/rendering/Assets.java#L28) · [SFX](../src/rendering/GameSfx.java) · [Music](../src/rendering/GameMusic.java)

## Verification and submission package

| Check | Result |
| --- | --- |
| `run.bat` | Compiled 113 Java files on Temurin OpenJDK 17.0.20.1. The native Windows launch showed the splash and fullscreen title, wrote the logo cue to the mixer, and entered New Game with 0 coins. An audit-only Java probe blocked outbound connections, and the game made zero connection attempts. |
| `test.bat` | Compiled 148 Java files. The clean zero-coin build passed **614,003** counted checks with no failures and 28,496 indexed solid checks over 20,000 collision queries. Portal isolation and the three boss attack and cleanup harnesses also passed and print their own results. The interim 200-coin audit build passed 613,994 checks. |
| `tools.bat RpgVillagePreviews` | Compiled 123 Java files, then exported previews for 12 NPCs, 20 homes, and 15 props. All eight default importers ran in a disposable art and resources copy. The encounter importer also made all four boss atlases in scratch using the supplied external sheets. |
| Asset resolution | A classes-only launch from outside the project resolved the extracted resource root and rendered the title. The package uses project-relative assets and runs without VS Code. |
| Gameplay regression | The main story goes from the Elder to the River Stone, the Bugta, Baylan and Bagani portals, and the Highland Pact ending. Enter on Keep Exploring resumes the same journey. The economy test uses normal quest claims, defeat rewards, coin pickup, and smith inputs. Test setup places Agyu near the encounters and applies controlled damage. |

All three project targets used `--release 17 -encoding UTF-8 -Xlint:all` and compiled without source warnings. The native probe’s JDK deprecation warning concerns the temporary network-denial instrumentation. The game includes no such probe. [Regression details](TEST_REPORT.md) · [Test entry point](../tests/GameTests.java)

`AGYU_Final_Game_Project.zip` contains a single project directory with `src/`, `res/`, `art/`, `docs/`, `tests/`, `tools/`, the root README, `.gitignore`, and the four build or launch scripts. The ZIP uses the working files after the audit. It excludes `.git`, editor settings, generated builds and previews, personal saves, credentials, temporary verification material, and the optional local creator assets. The runtime title frame archives and packed sprite atlases are included because the game reads them directly. The archival art reference names and boss importer example now use portable paths. [Asset and source index](ASSET_GUIDE.md) · [Earlier cleanup](CLEANUP_REPORT.md)

## Credits and verification limits

The credits record itch.io as a visual reference, name Rafael Matos for the optional village house sheet, and identify OpenAI ChatGPT image generation and BandLab Studio as tools used in the project. The compiled game uses the included custom alternatives for optional house styles. The submitted archive excludes Matos’s local source and packed variants. The original composer or license information for some team-supplied audio and the original creators of some incoming artwork were unrecorded. Academic hand-in is technically ready. Wider redistribution should follow confirmation of those individual rights. [Project credits](CREDITS.md) · [Rafael Matos’s license](https://rafaelmatos.itch.io/epic-rpg-world-the-village-asset-pack)

The scenario tests drive the current input and event paths, with controlled movement and damage for coverage. The native smoke covers startup and the first playable scene on one Windows machine. The original external boss sheets are needed only for rebuilding the archived encounter art. Java 17 is the verified runtime and build target. Full performance across slower systems, every audio device, and every route through a manual playthrough remains unmeasured. The archive includes everything needed for its Windows launch, automated grading, and defense walkthrough.
