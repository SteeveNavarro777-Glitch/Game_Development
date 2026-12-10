# OOP and DSA in the running game

Use the examples below with the [exact method index](FUNCTION_INDEX.md) and the [project defense walkthrough](README.md).

## Object-oriented programming

| Concept | What to point out | Source |
| --- | --- | --- |
| Encapsulation | Inventory quantities, health, energy, and quest completions change through operations that check their constraints. | [Inventory](../src/dsa/Inventory.java), [Player](../src/entities/Player.java), [EnergyMeter](../src/combat/EnergyMeter.java), [QuestLog](../src/dsa/QuestLog.java) |
| Abstraction | `Drawable` defines depth and rendering. `Damageable` defines the shared health and damage contract. `ArenaBoss` defines encounter phases and delegates attack choices. | [Drawable](../src/contracts/Drawable.java), [Damageable](../src/contracts/Damageable.java), [ArenaBoss](../src/entities/ArenaBoss.java) |
| Inheritance | WildBoar, Wolf, and Sigbin extend ForestBeast, which extends Enemy. TankBoss, MageBoss, and FighterBoss extend ArenaBoss, another Enemy subclass. | [Enemy](../src/entities/Enemy.java), [ForestBeast](../src/entities/ForestBeast.java), [ArenaBoss](../src/entities/ArenaBoss.java) |
| Polymorphism | GamePanel calls the same `update` through Enemy references. Each boss’s state machine calls its own `planAttack` and `strike`. The draw list calls `draw` through Drawable. | [GamePanel](../src/app/GamePanel.java), [FighterBoss](../src/entities/FighterBoss.java), [Drawable](../src/contracts/Drawable.java) |
| Composition | Agyu owns a hotbar, inventory, spear attack, shield, energy meter, and movement objects. A boss owns its bounded effect lists. | [Player](../src/entities/Player.java), [TankBoss](../src/entities/TankBoss.java) |

## Data structures and algorithms

| Concept | What it does in Agyu | Source |
| --- | --- | --- |
| Arrays and matrices | The hotbar uses nine slots. World terrain and navigation use row-column grids. Sprite caches index directions, actions, and frames. | [Hotbar](../src/dsa/Hotbar.java), [World](../src/world/World.java), [BossArt](../src/rendering/BossArt.java) |
| Circular singly linked list | The custom nodes link the patrol tail back to the head. Adding at the tail and advancing the current waypoint take constant time. NPCs also use graph routes for district errands. | [CircularList](../src/dsa/CircularList.java), [Npc](../src/entities/Npc.java), [VillageRoute](../src/world/VillageRoute.java) |
| FIFO queue | BFS adds new cells at the tail and removes from the head. Defeat events are processed in arrival order after actor updates. | [Pathfinder](../src/dsa/Pathfinder.java), [GamePanel](../src/app/GamePanel.java) |
| LIFO stack | A* follows predecessor links backward, pushes points, and pops them in walking order. | [Pathfinder](../src/dsa/Pathfinder.java) |
| Hash map and sets | Inventory maps items to quantities. Completed quests and targets already hit by a spear move use set membership. Side quests also use enum collections. | [Inventory](../src/dsa/Inventory.java), [QuestLog](../src/dsa/QuestLog.java), [SpearAttack](../src/combat/SpearAttack.java), [SideQuests](../src/dsa/SideQuests.java) |
| Graph and BFS | Four-neighbor walkable tiles form an implicit graph. BFS explores in distance order in O(V + E). The shared distance field helps enemies move and ranks reachable gates for the route hint. | [Pathfinder](../src/dsa/Pathfinder.java), [GamePanel](../src/app/GamePanel.java) |
| Heap and A* | A priority queue explores the lowest known cost plus Manhattan estimate first. A* builds the optional mission path and village routes. | [Pathfinder](../src/dsa/Pathfinder.java), [VillageRoute](../src/world/VillageRoute.java) |
| Prerequisite graph | Quest definitions store predecessor IDs. The ending checks for the briefing, stone, and three boss clears. QuestLog uses a linked hash map for stable save-bit order. | [QuestLog](../src/dsa/QuestLog.java), [MainStory](../src/app/MainStory.java) |
| Spatial buckets and sorting | Collision checks use nearby indexed objects. Visible Drawable objects sort by foot depth so foreground elements paint last. | [World](../src/world/World.java), [GamePanel](../src/app/GamePanel.java) |

CircularList is custom. ArrayDeque, PriorityQueue, the maps, sets, and sorting use Java Collections or standard library methods. The journal uses a bounded deque to retain eight recent messages.

## Performance evidence

F1 shows update and render CPU time, paint frequency, BFS and A* build counts, collision queries, and particles. Gate changes invalidate navigation. A stationary player and stationary mission target reuse the route. House and effect rendering cull off-camera draws. Asset loaders prepare reusable sprite frames before gameplay. The regression suite compares the spatial collision index with a full scan and exercises the live input and rendering entry points. [Verification](TEST_REPORT.md)
