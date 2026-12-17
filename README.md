# Agyu: The Epic Hero of Bukidnon

A Java Swing action adventure and an Object-Oriented Programming and Data Structures and Algorithms course project. Agyu investigates why three forest wardens closed the roads and brings their terms back to the village.

## Run

Extract the project folder, install **JDK 17 or newer**, and add its `bin` directory to PATH. On Windows, double-click **run.bat** or run it from a terminal in the project folder. The launcher uses the bundled resources and runs offline. VS Code is optional.

| Command | Purpose |
| --- | --- |
| `run.bat` | Build and launch the game |
| `test.bat` | Build and run the regression suite |
| `tools.bat RpgVillagePreviews` | Build the asset tools and export village previews |

Esc opens the pause menu. **Save and Quit** saves the current journey and returns to the title. **Continue** resumes it. Options controls master volume, music volume, and sound effects. Java classes share the default package and are grouped by responsibility, so use the recursive build scripts.

Agyu starts fullscreen. Press **F11** to switch between fullscreen and a window.

## Agyu’s main story

1. Talk to the Village Elder and choose **Main Story**.
2. Follow the river east to the dry bank below the waterfall. Press **E** to read the River Stone and confirm its inscription.
3. Use the forest portals to face **Bugta**, **Baylan**, and **Bagani**, in increasing difficulty. Each first clear counts toward the story. A cleared hall’s return portal takes Agyu back to the forest.
4. Report the wardens’ terms to the Elder to renew the Highland Pact. Choose **Keep exploring** on the ending screen to resume the journey.

The current task appears under the minimap. **M** opens the Map, **N** toggles the route, and **Tab** opens the journal. Agyu starts with a Basic spear, a wooden shield, and **0 coins**. Pick up coins dropped by defeated enemies and claim optional quest rewards to buy Rare and Legendary gear from the smith. **Continue** restores the saved balance. Agyu can enter his marked house and sleep by the bed at night. Each day and night lasts two active minutes. Guards rotate between opposite gates while responding to one raid per night.

[Story and demo route](docs/PROJECT_PLAN.md) · [Bosses and rematches](docs/BOSSES.md) · [Village and patrols](docs/VILLAGE.md)

## Controls

| Input | Action |
| --- | --- |
| WASD or arrows | Move |
| Shift | Sprint |
| Q or Ctrl | Dash |
| Space | Jump |
| Left mouse or J | Use the selected item or chain spear attacks |
| Right mouse, held | Raise the shield and block from the front |
| F / H | Use the selected potion or shield bash / use a health potion |
| 1–9, mouse wheel, or click | Select a quick slot. Drag between slots to reorder. |
| I | Inventory. Select gear and a slot, then press Enter to equip. |
| E | Talk, interact with doors or gates, or use the bed |
| M or click minimap / N / Tab | Map / route / journal |
| Esc or P / F1 / F11 | Pause / diagnostics / fullscreen |

[Combos and effects](docs/COMBOS.md) · [Potions and slots](docs/POTIONS.md)

## Project defense

Start with the [defense walkthrough](docs/README.md). The [OOP and DSA guide](docs/CODE_GUIDE.md) explains what each concept does in the game. The [function index](docs/FUNCTION_INDEX.md) jumps to the relevant methods and the [file index](docs/FILE_INDEX.md) lists the current Java files by folder.

| Location | What to open |
| --- | --- |
| `src/app/` | Startup, game loop, input, story, dialogue, and save |
| `src/entities/` and `src/combat/` | Agyu, NPCs, bosses, movement, combat, and resources |
| `src/dsa/` and `src/contracts/` | Data structures, pathfinding, quests, and shared interfaces |
| `src/world/` and `src/rendering/` | Terrain, routes, portals, day/night, UI, effects, and audio |
| `res/` and `art/` | Runtime assets and the editable sources used by importers |
| `tests/` and `tools/` | Regression tests, asset importers, and preview tools |
| `build/` | Generated classes, previews, and local verification files |

[Runtime asset index](res/README.md) · [Audio cue index](res/audio/sfx/index.csv) · [Final project audit](docs/FINAL_PROJECT_AUDIT.md) · [Verification](docs/TEST_REPORT.md) · [Cleanup record](docs/CLEANUP_REPORT.md)
