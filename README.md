# Agyu: The Epic Hero of Bukidnon

A single-player Java Swing action adventure for a combined Data Structures and Algorithms / Object Oriented Programming project.

Agyu protects a village by exploring the outer forest and facing Bugta, Baylan, and Bagani in three arenas reached through forest portals. Random boar herds, rare night wolves and hostile night-only Sigbin encounters populate the woodland. This is an original fictional story featuring your character.

## Run

Install a **JDK 17 or newer** and put its bin directory on PATH. Double-click **run.bat**, or run it from a terminal. There are no third-party Java dependencies and no runtime network requirement. Custom artwork is included in res/village, so a fresh clone runs offline. Optional creator house overrides stay local; see docs/CREDITS.md.

From PowerShell in the project folder:

```powershell
.\run.bat                 # Compile gameplay and start the game
.\test.bat                # Compile gameplay + regression tests and run them
.\tools.bat RpgVillagePreviews  # Compile developer tools and export scene previews
```

`build.ps1` gathers Java files recursively. Gameplay, tests and tools compile into separate fresh class folders under `build/`.

Use the mouse or arrow keys and Enter in the title menu. During a run, open Pause with Esc and choose **Save and Quit** to return to the title. **Continue** loads that save, including after relaunch. **Options** has sliders for master and music volume and a toggle for sound effects.

## Forest wildlife

Each new journey places **12 randomized boar herds of 1?4 members** across reachable outer forest areas. Rare white wolves have a total limit of **2?3 spawns per night** and leave at dawn. The **night-only Sigbin** jumpscares Agyu, then hunts and attacks; spear combos can stagger and defeat it. See [the wildlife rules and sprite guide](docs/WILDLIFE.md).

Agyu keeps one body size across equipped items, guarded walking and dash afterimages. The waterfall pond joins a tapered, textured river with matching rock/moss banks; gray edge blocks and detached spill-water puddles are removed.

## Controls

| Key | Action |
| --- | --- |
| Enter | Start; resume when paused |
| I | Open/close inventory; click items, choose slots 1-9, Enter equips, F drinks |
| Esc in inventory | Close inventory and resume |
| WASD / arrows | Move |
| Shift | Sprint while energy lasts |
| Q / Ctrl | Lightning dash (25 energy; movement direction or current facing) |
| Left mouse / J | Use selected item: spear combo, held shield defense or potion |
| 1-9 / mouse wheel / click slot | Select equipment, potion or empty hotbar slot |
| Drag between hotbar slots | Rearrange items without consuming or duplicating stacks |
| F | Drink selected potion or chain shield strikes |
| Space | Jump (one hop per press) |
| Hold right mouse | Raise shield; block frontal hits; move slowly |
| E | Open/close a nearby gate / talk to villagers |
| Arrows, E / Enter, mouse | In a conversation, select a reply with arrows, confirm with E or Enter, or click a reply. Esc leaves. |
| H | Consume a health potion to restore 2 missing health |
| M | Full village and forest map; green arrow marks Agyu; close again to resume |
| Tab | Main and side quest journal. Press again to resume. |
| N | Toggle A* trail to the next objective or closed gate |
| Esc / P | Pause / resume |
| F1 | Show algorithm and timing diagnostics |
| F11 | Toggle fullscreen |
| R | Start a fresh journey after defeat or victory |

Select the spear slot, then tap left mouse or J to chain moves. The Basic spear has six moves, the Rare spear has a fast four-move chain with a double thrust, and the Legendary spear has a heavier four-move chain ending in Solar Break. Select your shield and tap F twice to chain two shield strikes. The next press is buffered; a short pause restarts the chain. See **docs/COMBOS.md** for the moves and previews. Face toward the attacker while holding right mouse. Shielding cancels attacks and prevents running; attacks from the rear still hurt. Keyboard movement determines facing. Space makes a short moving hop. Attacks are ignored in midair; holding right mouse during a jump raises the shield on landing. Jumping preserves terrain collision and does not grant invulnerability. Clicking the game gives it keyboard focus.

Health is green, energy is orange, and blue potion shield appears below energy. All three bars have no numeric text inside. The energy bar holds 100 points: sprinting uses 25 per second, and each lightning dash costs 25. Energy recovers at 22 per second after 0.8 seconds without spending it. Empty energy forces walking until 20 energy returns. Sprinting in place does not spend energy. Dashes travel up to 115 art pixels over 0.16 seconds, have a 0.55-second cooldown, and briefly evade damage during the burst. Terrain stops the dash. Dash cancels a spear combo, cannot begin in midair or while shielding, and takes priority over simultaneous attack/jump inputs. New attacks/jumps during a dash are ignored; held shield raises afterward.

The bottom hotbar has nine slots. Spear, shield, green health potion, orange energy potion and blue shield potion start in slots 1-5; slots 6-9 are empty. Right-click guards with the currently equipped shield regardless of selection. Slot clicks select; world clicks use the selected item. Agyu visibly holds the selected spear or shield tier and raises, tilts and lowers potions when drinking. He can walk slowly during the action. Guarding, damage, another selection, jumping or dashing can interrupt it. H selects the green potion in its current slot. Side guards point the equipped spear toward the enemy. See [potions and hotbar](docs/POTIONS.md) for resource and inventory rules.

Focus loss pauses the game and clears held keys and mouse buttons. The map and journal also pause combat.

## Village conversations and side quests

Press **E** near a villager to open a portrait conversation. Use **Side Quest** to see the task and its coin and potion reward. Choose **Accept Quest** to track it or **Maybe Later** to leave the offer open. Return to the giver and choose **Claim Reward** once the task is ready. **Trade** in the smith's conversation opens the upgrade shop.

The elder offers **Safe Roads**, the smith offers **Cord for the Forge**, and the fisher offers **Along the River**. Check **Tab** for progress and **M** for marked destinations. The main quest can be completed independently.

## Village map

The world has 20 homes across eight style slots, using custom Bukidnon-inspired raised homes and optional creator house overrides. This local project includes four free premade house exteriors; fresh clones use full-size custom alternatives in those slots. Twelve friendly villagers work and patrol near the market, loom, forge and river. Detailed foliage, irregular paths and animated water bring the setting to life. The top-right minimap uses a green arrow for Agyu and rotates it with his facing. M opens the labelled full map. Three continuous avenues and connected district streets link every house entrance and village court. Short dirt approaches preserve the paved junctions, and the three planned avenues carry the village river crossings. Eight grouped farms have raised planting beds, three crop styles, a walking aisle and open bamboo gates; crops no longer cover streets. A wooden palisade protects the village, with north, south, west and east gates linked to the roads. Press E nearby to open or close one; a gate stays open while an actor occupies its threshold. Tree roots now use solid bark-aligned footprints, and leaves fade when they cover Agyu. Houses have solid exteriors; they cannot be entered. Press E near an NPC for a conversation. See **docs/RPG_ART.md** for current artwork, source credits, saved prompts and previews; **docs/VILLAGE.md** retains the architectural references.


The overworld is 192 x 160 tiles, with dense woodland around the 64 x 48 village. Trails and river crossings connect the four village gates to the three forest portals and the eastern waterfall. Each portal leads to its own arena. Randomized boar herds use BFS-validated reachable positions and replenish after 25 active seconds outside Agyu's view. Herd members stay outside the village even through open gates. M shows the portal entrances. N routes to the portal for the nearest undefeated boss.

A detailed forested mountain rises on the far-right edge. Its source-fed waterfall drops into an open jade pond with lily pads, rocky banks and a dry viewing shore. The southwest outlet joins the river through the village and the western outflow; solid culverts preserve the palisade. Prepared animation atlases, the native water mask and mountain silhouette keep art, collision and maps aligned. The nearby camera lift keeps Agyu above the hotbar. See [waterfall artwork and regeneration](docs/WATERFALL_ART.md).

## Day and night

Each phase lasts three minutes of active gameplay: Day 1, Night 1, Day 2, Night 2, and so on. The numbered phase and countdown appear below the three resource bars. Dusk and dawn fade over the final twelve seconds of each phase; moonlight, village lamps and the waterfall keep the scene readable.

During every night, enemies outside the village gain **25% faster pursuit and +1 damage per hit**, including boars, wolves, Sigbin and the three villains. The bonus ends at dawn and does not stack across nights. Health, maximum health, attack warnings, projectile/charge speeds, defeat rewards and boss progress keep their normal values. Enemies inside the village do not receive the outdoor bonus. New outdoor spawns inherit the current phase immediately.

The clock pauses on the title, map, journal, pause, focus loss, hit-stop and ending screens. A new journey starts at Day 1. See [DAY_NIGHT.md](docs/DAY_NIGHT.md) for the timing and code guide.

Villagers return home at dusk. Sentries stay at all four village gates while patrol guards swap north with south and east with west. One raid begins each night at a randomly chosen gate, even if Agyu is away.

## How to finish

1. Press E at a village gate to enter the forest. Use M to find the portals to Bugta, Baylan, and Bagani, or N to route to the nearest objective. Walk into a portal to enter its arena.
2. Defeat the three bosses in any order. Their first clears each award two health potions, one energy potion, and one shield potion. After a fight, step into the return portal to leave or press E at the center to recall the boss. Each boss can summon a minion at half health in a rematch.
3. Finish or skip the last conversation after the final fight. The journey completes once Agyu is grounded and has finished any dash. Press Enter on the victory screen to continue exploring.

Every defeated enemy drops collectible coins. Press E beside the Village Smith and choose Trade. The spear and shield each progress **Basic → Rare → Legendary**, and Legendary is locked until its Rare version is forged. Rare and Legendary spears add +1 and +2 damage to every hit. Shield upgrades widen the guarded arc and increase braced walking speed. Use 1-4 or the mouse to select an offer, Enter/click to buy, and E/Esc to close the shop. Buying unlocks the item in Agyu's inventory; press I, select the spear or shield, choose its Basic/Rare/Legendary tier, then equip it to a hotbar slot. The held model changes immediately. Each tier has its own combat timings and effects. Rare gear uses blue-white lightning. Legendary gear uses red-orange flames and embers.

Use shield, jump, dash and spear combos during encounters. Potions are consumed only when their resource is missing. Green restores 2 health, orange restores up to 60 energy, and blue provides 3 damage-absorption points. Drinking takes 0.84 active seconds, with recovery and consumption at the 0.44-second sip. Interrupting before the sip spends nothing. The map and journal pause simulation. R starts a fresh journey after defeat or victory, including a new boar distribution.

See [the boss guide](docs/BOSSES.md) and [sprite import notes](docs/BOSS_SPRITES.md).

## Course evidence

Start with [the code and course guide](docs/CODE_GUIDE.md) to find the labeled arrays, linked list, queue, stack and OOP sections. [The project plan](docs/PROJECT_PLAN.md) maps the course topics to actual game behavior.

The code includes an actual custom circular singly linked list, arrays, FIFO queues, LIFO stack operations, graph traversal, heap-based A*, sorting, hash maps, and hash sets. Four OOP pillars are demonstrated through the Enemy hierarchy, Damageable/Drawable contracts, controlled inventory/health mutation, and composed gameplay objects.

## Verify

See **docs/TEST_REPORT.md** for the latest verification results. Run **test.bat**. It compiles with warnings enabled and runs deterministic logic, route, input, progression, and off-screen rendering checks. PNG previews are written under build/.

The progression check drives real game update and interaction methods while programmatically positioning Agyu and defeating enemies. It verifies state transitions; it is not a substitute for a human combat/balance playtest.

F1 reports rolling update/render CPU time, paint frequency, BFS/A* builds, tree/house collision checks, and particle count. Paint frequency is not a guarantee of monitor presentation rate.

## Artwork

Agyu's idle, movement, hurt and death art comes from your supplied **art/source/player/agyu-sheet.png**. The active movement/hurt/death set contains 47 PNGs in **res/player/**, alongside four complete guard PNGs. Dedicated combat bodies are in **res/player/combat/**. Unused old frames and duplicate artwork have been removed.

Idle, side walk/run, slash attack, hurt, and death now use the replacement art. Side animations use all eight frames, and left-facing sprites mirror the supplied right-facing frames. Front/back movement uses the new facing poses with bobbing. Attacks now animate a separate spear in all four directions, with matching swept damage, a visible trail and a short recovery input buffer.

Combat now has dedicated whole-body poses for all six moves: crouched loads, planted steps, hip twists, deep lunges, rising knee lifts, spinning pivots and braced finishes. Each move has four body phases, with the spear and afterimages aligned to the actual fist. See **docs/COMBAT_ART.md** for artwork and body-motion previews.

See **docs/SPRITES.md** for the exact row mapping and reproducible Java importer. All sprite preparation uses JDK APIs, so no Python imaging packages are required. Ordinary slimes have been replaced with the supplied wild boars. Rare wolves and the hostile night Sigbin use their own supplied sprites.

The shield-holding artwork and repair notes are in **docs/GUARD_ART.md**. Blocking uses whole character poses with connected arms, rather than removing body pixels and placing a shield overlay.

## Project structure

| Folder | Function |
| --- | --- |
| `src/app/` | Window startup, game loop, session state and input |
| `src/entities/` | Agyu, enemies, friendly NPCs and their placement |
| `src/combat/` | Spear combos, shield, jump, dash, combat poses and energy |
| `src/dsa/` | Custom linked list, pathfinding, inventory and quests |
| `src/world/` | Village/forest layout, day/night clock, arenas, river, collision, gates and map |
| `src/rendering/` | Sprite caches, terrain, day/night lighting, particles and effects |
| `src/contracts/` | Drawable and Damageable interfaces |
| `tests/` | Regression checks and their rendering evidence |
| `tools/importers/`, `tools/previews/` | Current asset regeneration and preview tools |
| `res/player/`, `res/village/` | Current images and manifests loaded by the game |
| `art/source/`, `art/prompts/`, `art/provenance/` | Current source atlases and artwork records |
| `docs/` | Course guide, code index, credits and verification |
| `build/` | Generated classes, logs and previews; ignored by Git |

Java files share the default package; folders group them by responsibility. Use the supplied recursive build scripts when compiling.

- [Code guide and DSA/OOP examples](docs/CODE_GUIDE.md)
- [Every Java file and its purpose](docs/FILE_INDEX.md)
- [Labeled method/block index](docs/FUNCTION_INDEX.md)
- [Current assets and regeneration](docs/ASSET_GUIDE.md)
- [Cleanup record](docs/CLEANUP_REPORT.md)
- [Verification report](docs/TEST_REPORT.md)
