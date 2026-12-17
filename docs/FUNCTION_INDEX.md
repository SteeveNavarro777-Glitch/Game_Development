# Key function locations

Open these methods during the defense. Each link points to the implementation in the current source.

[All Java files](FILE_INDEX.md) · [Full method catalog](METHOD_CATALOG.md) · [OOP and DSA guide](CODE_GUIDE.md) · [Game tuning guide](GAME_TUNING.md)

## Application, story, and save

| Method | Show this |
| --- | --- |
| [`Main.main`](../src/app/Main.java#L24) | Launch the Swing window and startup sequence |
| [`GamePanel.run`](../src/app/GamePanel.java#L368) | Fixed-step simulation and repaint loop |
| [`GamePanel.updateWorld`](../src/app/GamePanel.java#L447) | Dispatch input, modals, and active simulation |
| [`GamePanel.interact`](../src/app/GamePanel.java#L936) | Resolve the Elder, the River Stone, doors, and other E interactions |
| [`GamePanel.processEvents`](../src/app/GamePanel.java#L912) | Process enemy defeats and rewards in FIFO order |
| [`GamePanel.drawStoryTask`](../src/app/GamePanel.java#L1231) | Draw the current task under the minimap |
| [`GamePanel.drawJournal`](../src/app/GamePanel.java#L1300) | Show quest completion and recent events |
| [`MainStory.current`](../src/app/MainStory.java#L42) | Choose the first unfinished story chapter |
| [`MainStory.target`](../src/app/MainStory.java#L66) | Find the current objective’s location |
| [`VillageDialogue.showStory`](../src/app/VillageDialogue.java#L123) | Display the current Elder dialogue page |
| [`JourneySave.read`](../src/app/JourneySave.java#L38) | Read the checkpoint and migrate older saves |
| [`JourneySave.write`](../src/app/JourneySave.java#L88) | Stage and replace the checkpoint |
| [`StoryScreen.inscription`](../src/rendering/StoryScreen.java#L19) | Display the River Stone and confirmation control |
| [`StoryScreen.ending`](../src/rendering/StoryScreen.java#L31) | Show the terms of the renewed pact |
| [`BossDialogue.script`](../src/app/BossDialogue.java#L60) | Find each boss’s opening, halfway, and closing exchange |
| [`BossDialogueScreen.draw`](../src/rendering/BossDialogueScreen.java#L31) | Render the centered conversation and cached portraits |
| [`DialogueText.wrap`](../src/rendering/DialogueText.java#L30) | Measure dialogue lines in logical pixels |
| [`UiTheme.frame`](../src/rendering/UiTheme.java#L27) | Draw shared menu frames with the same palette |

## Data structures, collision, and rendering

| Method | Show this |
| --- | --- |
| [`CircularList.add`](../src/dsa/CircularList.java#L21) | Link a waypoint onto the custom circular list |
| [`CircularList.advance`](../src/dsa/CircularList.java#L41) | Move to the next patrol waypoint |
| [`Pathfinder.find`](../src/dsa/Pathfinder.java#L27) | Run A* and reconstruct the route with a stack |
| [`Pathfinder.distances`](../src/dsa/Pathfinder.java#L67) | Build the BFS field using a FIFO |
| [`QuestLog.ready`](../src/dsa/QuestLog.java#L48) | Check incoming prerequisites |
| [`QuestLog.finish`](../src/dsa/QuestLog.java#L53) | Record each completion once |
| [`QuestLog.record`](../src/dsa/QuestLog.java#L68) | Keep a bounded journal deque |
| [`Inventory.consume`](../src/dsa/Inventory.java#L39) | Validate and decrement an item count |
| [`Hotbar.swap`](../src/dsa/Hotbar.java#L29) | Swap quick-slot references |
| [`GamePanel.updateNavigation`](../src/app/GamePanel.java#L869) | Reuse route and flow data between changes |
| [`GamePanel.routeToGate`](../src/app/GamePanel.java#L895) | Choose a reachable gate using BFS distances |
| [`GamePanel.paintComponent`](../src/app/GamePanel.java#L984) | Sort visible actors by depth and draw through Drawable |
| [`World.blocked`](../src/world/World.java#L358) | Query nearby solid obstacles through the spatial index |

## Actors and encounters

| Method | Show this |
| --- | --- |
| [`Player.usePotion`](../src/entities/Player.java#L199) | Validate and start the drinking action |
| [`Player.damage`](../src/entities/Player.java#L543) | Resolve blocking, shields, health, and defeat |
| [`SpearAttack.update`](../src/combat/SpearAttack.java#L297) | Advance a timed combo and resolve hits |
| [`Npc.updateRoutine`](../src/entities/Npc.java#L163) | Choose errands, work, and shelter from the world clock |
| [`Npc.crossDoorway`](../src/entities/Npc.java#L220) | Open, cross, and close the resident’s door |
| [`VillageWatch.schedule`](../src/world/VillageWatch.java#L146) | Schedule one night raid |
| [`AgyuHome.advanceDoor`](../src/world/AgyuHome.java#L56) | Transition between Agyu’s doorstep and interior |
| [`TankPortal.passageAt`](../src/world/TankPortal.java#L64) | Resolve the entrance or return portal |
| [`ArenaBoss.tick`](../src/entities/ArenaBoss.java#L152) | Advance shared encounter states and dispatch attacks |
| [`TankBoss.strike`](../src/entities/TankBoss.java#L63) | Run Bugta’s hammer, earth, and rush patterns |
| [`MageBoss.strike`](../src/entities/MageBoss.java#L81) | Run Baylan’s volleys, ray, and radial patterns |
| [`FighterBoss.strike`](../src/entities/FighterBoss.java#L98) | Run Bagani’s sword, charge, and fire patterns |
| [`TerritoryEncounter.recall`](../src/entities/TerritoryEncounter.java#L37) | Spawn a fresh rematch with rotated minion support |
| [`GameSfx.loadBank`](../src/rendering/GameSfx.java#L199) | Map audio IDs to the individual WAV clips |
