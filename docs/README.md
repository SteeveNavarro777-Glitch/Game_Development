# Agyu project defense

Open the root project folder in VS Code. Use **Ctrl+P** for a filename and **Ctrl+F** for a method inside the file. Start the game with `run.bat`. For an explanation, show the behavior first, then open the method that owns the rule.

## Where everything lives

| Folder or file | Role and what to open |
| --- | --- |
| `src/app/` | Starts the window and connects the systems. `Main` starts the splash and game. `GamePanel` runs the session, routes inputs, awards rewards, and draws the HUD. `KeyHandler` records input. `MainStory`, `VillageDialogue`, and `BossDialogue` control story events. `JourneySave` handles Continue. [Application and story](FILE_INDEX.md#application-and-story) |
| `src/combat/` | Holds reusable action and resource rules. `SpearAttack`, `ShieldBash`, and `ShieldGuard` resolve attacks and blocks. `EnergyMeter` and `ShieldMeter` own resource values. `DashMotion`, `JumpMotion`, `DrinkMotion`, and `CombatBody` handle movement, timing, and attack poses. [Combat and movement](FILE_INDEX.md#agyus-combat-and-movement) |
| `src/contracts/` | Contains the interfaces `Drawable` and `Damageable`. They define what the rest of the game can call on objects it draws or damages. [Shared interfaces](FILE_INDEX.md#shared-interfaces) |
| `src/dsa/` | Contains the hotbar array, item map, quest graph, wallet, circular patrol list, BFS, and A*. Start with `Hotbar`, `Inventory`, `CircularList`, `Pathfinder`, and `QuestLog`. [Data structures and algorithms](FILE_INDEX.md#data-structures-and-algorithms) |
| `src/entities/` | Contains Agyu and the actors he meets. `Player` combines the movement and combat components. `Enemy` and `ArenaBoss` define shared behavior. Concrete enemies, villagers, guards, bosses, and minions supply their own behavior. `CoinDrop` and `EquipmentLoadout` manage pickups and gear progression. [Actors, bosses, and population](FILE_INDEX.md#actors-bosses-and-population) |
| `src/world/` | Defines map geometry and collision, roads and routes, gates and raids, the day/night clock, home, forest, and boss portals. `World` is the starting point for tiles, spawn coordinates, and spatial collision. [World, village, and arenas](FILE_INDEX.md#world-village-and-arenas) |
| `src/rendering/` | Loads assets, draws menus and dialogue, controls lighting and visual effects, and plays audio. Look here for the inventory, map, title, splash, smith shop, and sound mixer. The smith's offers are defined in `SmithShop`. [Art, user interface, and audio](FILE_INDEX.md#art-user-interface-and-audio) |
| `res/` | Contains the files the running game reads. `player` holds Agyu and gear poses, `items` holds potion and weapon art, `village` holds houses and tiles, `dialogue` holds portraits, `bosses` and `wildlife` hold opponents and effects, `waterfall` holds river and mountain art, `title` holds startup and menu art, and `audio` holds music and effects. [Runtime asset guide](../res/README.md) |
| `art/` | Stores original artwork, generation prompts, and source records. Importers turn source images into runtime files under `res/`. The optional `art/local-village/` assets are local. [Source artwork guide](../art/README.md) |
| `tools/` | Developer utilities. `importers/` packs art into spritesheets and `previews/` renders screenshot galleries. Use `tools.bat ClassName` to run one. [Developer tools](../tools/README.md) |
| `tests/` | Regression tests for combat, saves, UI, routing, bosses, and assets. `GameTests` runs the main suite. `test.bat` also creates screenshots for the defense. [Test guide](../tests/README.md) |
| `docs/` | Holds the defense walkthrough, story notes, verification report, asset guide, and code indexes. [Java file index](FILE_INDEX.md) · [Method catalog](METHOD_CATALOG.md) |
| `build/` | Holds generated classes, previews, and local build output. Rebuild with `run.bat`, `test.bat`, or `tools.bat` after changing source files. |
| `run.bat`, `test.bat`, `tools.bat`, `build.ps1` | The batch launchers select the gameplay, test, or tool target. `build.ps1` finds the Java files recursively and compiles them into separate output folders. [Build script](../build.ps1) |

Java files share the default package. The `src/` subfolders group their responsibilities. The [file index](FILE_INDEX.md) explains every Java file, the [key function index](FUNCTION_INDEX.md) is the quick demo list, and the [full method catalog](METHOD_CATALOG.md) includes declarations for helpers, overloads, and constructors in `src/`, `tests/`, and `tools/`.

## Follow one input through the game

1. **Input.** Press **E** near the Elder. `KeyHandler.keyPressed` records the key press. `GamePanel` reads the input during the next fixed update. [KeyHandler](../src/app/KeyHandler.java#L41) · [GamePanel update](../src/app/GamePanel.java#L447)
2. **Gameplay.** `GamePanel.interact` picks the nearby interaction. `VillageDialogue` runs the Elder conversation. Confirming it finishes the briefing through `QuestLog.finish`. [Interaction](../src/app/GamePanel.java#L936) · [VillageDialogue](../src/app/VillageDialogue.java) · [QuestLog](../src/dsa/QuestLog.java#L53)
3. **Display.** `MainStory.current` selects the next unfinished chapter. `drawStoryTask` reads that result and displays the task below the minimap. [Story chapter selection](../src/app/MainStory.java#L42) · [Mission text](../src/app/GamePanel.java#L1231)
4. **Persistence.** Save and Quit creates a checkpoint. Continue restores the player resources, equipment, position, and quest progress. [GamePanel checkpoint](../src/app/GamePanel.java#L315) · [JourneySave](../src/app/JourneySave.java)

## Suggested demo order

| Show in the game | Open in the code | Explain |
| --- | --- | --- |
| Start a journey and talk to the Elder | [MainStory](../src/app/MainStory.java), [QuestLog](../src/dsa/QuestLog.java) | The objective is derived from a prerequisite graph and the set of completed quests. |
| Open Map, press N, and approach a gate | [Pathfinder](../src/dsa/Pathfinder.java), [GamePanel](../src/app/GamePanel.java), [World](../src/world/World.java) | BFS creates a distance field. A* uses a priority queue and reconstructs its route with a stack. |
| Show quick slots and use a potion | [Hotbar](../src/dsa/Hotbar.java), [Inventory](../src/dsa/Inventory.java), [Player](../src/entities/Player.java) | A fixed array stores slot references. A private map stores quantities. Validated methods prevent invalid consumption. |
| Follow a villager, then enter a boss portal | [CircularList](../src/dsa/CircularList.java), [Npc](../src/entities/Npc.java), [VillageRoute](../src/world/VillageRoute.java), [ArenaBoss](../src/entities/ArenaBoss.java) | Local patrols repeat a custom linked list. Longer errands use graph routes. Concrete bosses implement different attacks under the same abstract type. |
| Show a boss defeat and the next task | [GamePanel](../src/app/GamePanel.java), [MainStory](../src/app/MainStory.java), [JourneySave](../src/app/JourneySave.java) | A FIFO processes defeats once. The story selects the first unfinished chapter, and the save keeps the checkpoint. |
| Bring up F1 diagnostics | [World](../src/world/World.java), [Drawable](../src/contracts/Drawable.java), [GamePanel](../src/app/GamePanel.java) | A spatial index limits collision candidates. Visible objects sort by their feet before polymorphic drawing. |

For a short presentation, show steps 1–3 live and use a saved journey to demonstrate bosses or the ending. The regression suite can generate screenshots for the remaining scenes.

## Reference

- [Story walkthrough](PROJECT_PLAN.md) and [boss mechanics](BOSSES.md)
- [OOP and DSA concepts](CODE_GUIDE.md), [game tuning locations](GAME_TUNING.md), and [all Java files](FILE_INDEX.md)
- [Key function locations](FUNCTION_INDEX.md) and [full method catalog](METHOD_CATALOG.md)
- [Runtime assets](../res/README.md), [asset preparation](ASSET_GUIDE.md), and [credits](CREDITS.md)
- [Final project audit](FINAL_PROJECT_AUDIT.md), [verification](TEST_REPORT.md), and [retired files](CLEANUP_REPORT.md)
