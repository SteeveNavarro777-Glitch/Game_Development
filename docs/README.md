# Agyu project defense

Open the root project folder in VS Code. Use **Ctrl+P** to open a file by name, or follow the method links in the [function index](FUNCTION_INDEX.md). Keep both the game and the code editor available so you can show the behavior before explaining the implementation.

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
- [OOP and DSA concepts](CODE_GUIDE.md), [exact method locations](FUNCTION_INDEX.md), and [all Java files](FILE_INDEX.md)
- [Runtime assets](../res/README.md), [asset preparation](ASSET_GUIDE.md), and [credits](CREDITS.md)
- [Verification](TEST_REPORT.md) and [retired files](CLEANUP_REPORT.md)
