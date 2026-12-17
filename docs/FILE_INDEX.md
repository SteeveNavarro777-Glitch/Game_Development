# Java file index

158 current Java files grouped by responsibility.

[Defense walkthrough](README.md) · [Key function locations](FUNCTION_INDEX.md) · [Full method catalog](METHOD_CATALOG.md)

## Application and story

| File | Responsibility |
| --- | --- |
| [`BossDialogue.java`](../src/app/BossDialogue.java) | A journey plays each encounter conversation once, in the order it was triggered |
| [`GamePanel.java`](../src/app/GamePanel.java) | SESSION – Fixed-step loop, session state, event queue, navigation and HUD |
| [`JourneySave.java`](../src/app/JourneySave.java) | The versioned local Continue slot. Transient movement and encounter effects are rebuilt on launch |
| [`KeyHandler.java`](../src/app/KeyHandler.java) | INPUT – Synchronized keyboard/mouse snapshots and deferred hotbar selection |
| [`Main.java`](../src/app/Main.java) | APPLICATION – Launch the fullscreen splash, loading screen and title menu |
| [`MainStory.java`](../src/app/MainStory.java) | The current chapter is derived from saved milestones and first clears |
| [`VillageDialogue.java`](../src/app/VillageDialogue.java) | DIALOGUE STATE – Speaker, typewriter pages and optional quest choices |

## Agyu’s combat and movement

| File | Responsibility |
| --- | --- |
| [`CombatBody.java`](../src/combat/CombatBody.java) | ANIMATION ARRAYS – Cached body poses indexed by direction, stage and phase |
| [`DashMotion.java`](../src/combat/DashMotion.java) | MOVEMENT – Normalized dash burst, duration and cooldown |
| [`DrinkMotion.java`](../src/combat/DrinkMotion.java) | ITEM ACTION – Interruptible raise, sip and lower animation with one committed potion use |
| [`EnergyMeter.java`](../src/combat/EnergyMeter.java) | OOP ENCAPSULATION – Validated energy spending, recovery and exhaustion |
| [`JumpMotion.java`](../src/combat/JumpMotion.java) | MOVEMENT – Jump height, landing and interpolated presentation |
| [`ShieldBash.java`](../src/combat/ShieldBash.java) | SHIELD COMBAT – Two-hit chains using the equipped shield and authored guard pose |
| [`ShieldGuard.java`](../src/combat/ShieldGuard.java) | COMBAT – Directional shield cone and block feedback |
| [`ShieldMeter.java`](../src/combat/ShieldMeter.java) | OOP ENCAPSULATION – Blue potion shield capacity and damage absorption |
| [`SpearAttack.java`](../src/combat/SpearAttack.java) | SPEAR COMBAT – Per-tier combos, authored grip poses, shared weapon paths and swept hits |

## Shared interfaces

| File | Responsibility |
| --- | --- |
| [`Damageable.java`](../src/contracts/Damageable.java) | OOP INTERFACE – Shared health, alive and controlled damage contract |
| [`Drawable.java`](../src/contracts/Drawable.java) | OOP INTERFACE – Shared depth-sort and render contract |

## Data structures and algorithms

| File | Responsibility |
| --- | --- |
| [`CircularList.java`](../src/dsa/CircularList.java) | DSA LINKED LIST – Custom circular singly linked nodes for patrol waypoints |
| [`Hotbar.java`](../src/dsa/Hotbar.java) | DSA ARRAY / OOP ENCAPSULATION – Nine selectable, swappable references to owned equipment and potions |
| [`Inventory.java`](../src/dsa/Inventory.java) | DSA HASH MAP / OOP ENCAPSULATION – Validated equipment and potion quantities |
| [`Pathfinder.java`](../src/dsa/Pathfinder.java) | DSA GRAPH SEARCH – A*, priority queue, predecessor stack and BFS queue |
| [`QuestLog.java`](../src/dsa/QuestLog.java) | DSA GRAPH / MAP / SET – Prerequisites, completion membership and bounded journal deque |
| [`SideQuests.java`](../src/dsa/SideQuests.java) | SIDE QUESTS – Optional objectives, progress and one-time rewards |
| [`Wallet.java`](../src/dsa/Wallet.java) | COIN WALLET – Encapsulated balance and validated smith-shop transactions |

## Actors, bosses, and population

| File | Responsibility |
| --- | --- |
| [`ArenaBoss.java`](../src/entities/ArenaBoss.java) | ARENA BOSS ABSTRACTION – Leashed encounters, explicit attack phases, bounded hazards and cached authored animation |
| [`BossIdentity.java`](../src/entities/BossIdentity.java) | Display names in clearing order, paired with their existing quest keys |
| [`BossMinion.java`](../src/entities/BossMinion.java) | A temporary ally that shares the summoner's arena and has its own attack telegraphs |
| [`CoinDrop.java`](../src/entities/CoinDrop.java) | COIN PICKUP – Deterministic enemy loot scatter, magnetic collection and pixel rendering |
| [`Enemy.java`](../src/entities/Enemy.java) | OOP ABSTRACTION – Shared enemy lifecycle, linked-list patrol and damage contract |
| [`EquipmentLoadout.java`](../src/entities/EquipmentLoadout.java) |  |
| [`FighterBoss.java`](../src/entities/FighterBoss.java) | Bagani chains short advances, heavy fire attacks and a two-pass charge |
| [`ForestBeast.java`](../src/entities/ForestBeast.java) | FOREST BEAST ABSTRACTION – Shared wildlife patrol, pursuit, committed attack phases and cached rendering |
| [`ForestEncounters.java`](../src/entities/ForestEncounters.java) | RANDOM FOREST HERDS – Distribute small boar herds across reachable woodland and replenish bounded outdoor slots |
| [`MageBoss.java`](../src/entities/MageBoss.java) | Baylan repositions between lantern volleys and keeps pressure on distant targets |
| [`NightWildlife.java`](../src/entities/NightWildlife.java) | FOREST WILDLIFE DIRECTOR – Enforce nightly wolf quotas and occasional movement-driven Sigbin ambushes |
| [`Npc.java`](../src/entities/Npc.java) | NPC – Friendly worker/patrol state, circular route and conversation |
| [`NpcPopulation.java`](../src/entities/NpcPopulation.java) | NPC PLACEMENT – Authored occupations and reachable patrol stations |
| [`Player.java`](../src/entities/Player.java) | PLAYER – Selected equipment, sip-time resources and composed movement/combat state |
| [`Sigbin.java`](../src/entities/Sigbin.java) | SIGBIN AMBUSH – A night-only forest ambush followed by a persistent, fightable enemy using the supplied creature poses |
| [`TankBoss.java`](../src/entities/TankBoss.java) | Bugta guards the front and controls the floor with staggered earth attacks |
| [`TerritoryEncounter.java`](../src/entities/TerritoryEncounter.java) | One walkable shrine and one boss spawn slot |
| [`VillageGuard.java`](../src/entities/VillageGuard.java) | Spear-and-shield warrior who can walk to an opposite gate assignment |
| [`VillageRaider.java`](../src/entities/VillageRaider.java) | A wolf from the raid wave. Its targets and village access are confined to that encounter |
| [`WildBoar.java`](../src/entities/WildBoar.java) | WILD BOAR – One member of a randomized forest herd using the supplied boar poses |
| [`Wolf.java`](../src/entities/Wolf.java) | RARE NIGHT WOLF – Faster forest pursuit, authored leap attacks and a harmless departure at dawn |

## Art, user interface, and audio

| File | Responsibility |
| --- | --- |
| [`Assets.java`](../src/rendering/Assets.java) | ASSET ARRAYS – Current Agyu animation arrays and shared character asset startup |
| [`AudioOptions.java`](../src/rendering/AudioOptions.java) | A single settings panel shared by the title and pause menus |
| [`AudioSettings.java`](../src/rendering/AudioSettings.java) | Shared options for the current window, stored separately from the journey |
| [`BirdFlocks.java`](../src/rendering/BirdFlocks.java) | Small daytime birds with cached pixel poses and flights between roof and canopy perches |
| [`BossArt.java`](../src/rendering/BossArt.java) | Cached poses and effects cut from the encounter sprite sheets |
| [`BossAudio.java`](../src/rendering/BossAudio.java) | Keeps existing boss attack cues on the shared mixer |
| [`BossDialogueScreen.java`](../src/rendering/BossDialogueScreen.java) | Centers each conversation page around a framed portrait and a fixed, shared text area |
| [`BossEffectFrames.java`](../src/rendering/BossEffectFrames.java) | Loads compact alpha frames once and culls effect draws against the current buffer |
| [`BossMinionArt.java`](../src/rendering/BossMinionArt.java) | Nine small cached poses from the boss minion atlas |
| [`ComboEffects.java`](../src/rendering/ComboEffects.java) | EFFECTS – Bounded combo ghosts, arcs, impacts and rings |
| [`DashEffects.java`](../src/rendering/DashEffects.java) | EFFECTS – Bounded lightning trails and cached body afterimages |
| [`DefeatScreen.java`](../src/rendering/DefeatScreen.java) | Recovery choices over the scene where Agyu fell |
| [`DialoguePortraits.java`](../src/rendering/DialoguePortraits.java) | PORTRAIT CACHE – Registered cuts from the original village dialogue atlas |
| [`DialogueScreen.java`](../src/rendering/DialogueScreen.java) | DIALOGUE UI – Portraits, typed dialogue, explicit choices and live quest rewards |
| [`DialogueText.java`](../src/rendering/DialogueText.java) | Wraps the dialogue once in logical pixels and paginates before drawing |
| [`EquipmentArt.java`](../src/rendering/EquipmentArt.java) | EQUIPMENT ART – Shop icons, equipped spear models and tier effects |
| [`FighterEffects.java`](../src/rendering/FighterEffects.java) | Fighter Effects |
| [`FootstepSound.java`](../src/rendering/FootstepSound.java) | Emits a footfall after actual ground travel, independent of frame rate or blocked input |
| [`ForestAudio.java`](../src/rendering/ForestAudio.java) | Routes the original wildlife recordings through the world sound mixer |
| [`Fx.java`](../src/rendering/Fx.java) | EFFECTS – Bounded particles, hit-stop and screen shake |
| [`GameMusic.java`](../src/rendering/GameMusic.java) | Streams one looping track at a time on a dedicated audio thread |
| [`GameScale.java`](../src/rendering/GameScale.java) | DISPLAY – Shared character and house scales with anchored drawing transforms |
| [`GameSfx.java`](../src/rendering/GameSfx.java) | Mixes the supplied effects on one audio thread. Only this thread opens or writes to the device |
| [`GearPoseArt.java`](../src/rendering/GearPoseArt.java) | GEAR POSES – Align equipped gear with Agyu's original hands and silhouettes |
| [`HeldItemArt.java`](../src/rendering/HeldItemArt.java) | PLAYER SPRITE CACHE – Whole original Agyu frames plus non-destructive potion overlays |
| [`HotbarHud.java`](../src/rendering/HotbarHud.java) | HOTBAR UI – Centered nine-slot equipment dock, consistent icon bounds, quantity badges and drink progress |
| [`HouseDoorArt.java`](../src/rendering/HouseDoorArt.java) | Door apertures registered to the eight house sprites, with shared opening frames |
| [`InventoryScreen.java`](../src/rendering/InventoryScreen.java) | INVENTORY UI – Paused bag inspection, explicit smith gear ownership and nine-slot assignment |
| [`LogoSplash.java`](../src/rendering/LogoSplash.java) | Animates the supplied Agyu mark once before the loading screen |
| [`MageEffects.java`](../src/rendering/MageEffects.java) | Mage Effects |
| [`MapScreen.java`](../src/rendering/MapScreen.java) | Shared map geometry for hit testing and the minimap-to-atlas transition |
| [`MountainArt.java`](../src/rendering/MountainArt.java) | MOUNTAIN ART – Shared access to the detailed registered mountain and source-fed cascade |
| [`PauseMenu.java`](../src/rendering/PauseMenu.java) | Paused navigation with the lobby's settings and a confirmation for restarting |
| [`PortalTransition.java`](../src/rendering/PortalTransition.java) | The scene changes once, under the fully opaque part of the portal effect |
| [`PotionArt.java`](../src/rendering/PotionArt.java) | CACHED ITEM ART – Supplied potion icons/effect arrays and icons cropped from current Agyu equipment |
| [`PotionEffects.java`](../src/rendering/PotionEffects.java) | PLAYER EFFECTS – Bounded potion animation timers and a blue protection aura |
| [`RpgArt.java`](../src/rendering/RpgArt.java) | ASSET CACHE – Validate and cache the current village and NPC sprites |
| [`RpgTerrain.java`](../src/rendering/RpgTerrain.java) | TERRAIN CACHE – Prebaked path/bank transitions selected by cached edge masks |
| [`SmithShop.java`](../src/rendering/SmithShop.java) | Blacksmith shop overlay and its fixed array of four upgrade offers |
| [`SmithShopArt.java`](../src/rendering/SmithShopArt.java) | Extracts the four supplied Rare/Legendary spear and shield shop icons |
| [`SmithShopView.java`](../src/rendering/SmithShopView.java) | Draws the storefront and keeps the pointer targets aligned with its controls |
| [`Soundscape.java`](../src/rendering/Soundscape.java) | Samples nearby scenery on a low-frequency timer and lets the mixer fade between levels |
| [`StartupScreen.java`](../src/rendering/StartupScreen.java) | Startup Screen |
| [`StoryScreen.java`](../src/rendering/StoryScreen.java) | The River Stone inscription and the ending use the same village UI palette |
| [`TankEffects.java`](../src/rendering/TankEffects.java) | Tank Effects |
| [`TitleAnimation.java`](../src/rendering/TitleAnimation.java) | Title Animation |
| [`TitleMenu.java`](../src/rendering/TitleMenu.java) | TITLE UI – Navigation and presentation for the supplied Agyu menu artwork |
| [`UiTheme.java`](../src/rendering/UiTheme.java) | Shared interface colors for the village, story, and menus |
| [`VillageArt.java`](../src/rendering/VillageArt.java) | VILLAGE ART – Current bridge images and shared house cache slots |
| [`VillageGuardArt.java`](../src/rendering/VillageGuardArt.java) | Foot-registered village guard poses with the shield and carried item drawn into each frame |
| [`WaterfallArt.java`](../src/rendering/WaterfallArt.java) | WATERFALL CACHE – Registered cove, cascade and river animation with a matching physical surface mask |
| [`WeaponEffects.java`](../src/rendering/WeaponEffects.java) | WEAPON EFFECTS – Pixel lightning and fire for the equipped spear and shield tiers |
| [`WildlifeArt.java`](../src/rendering/WildlifeArt.java) | WILDLIFE ANIMATION ARRAYS – Cache supplied boar, wolf and Sigbin poses by species, action, direction and phase |
| [`WoodenShieldArt.java`](../src/rendering/WoodenShieldArt.java) | SHIELD ART – Native-size wooden shield faces shared by Agyu's gear poses and item icon |
| [`WorldLighting.java`](../src/rendering/WorldLighting.java) | WORLD LIGHTING – Reused moonlight mask, soft actor visibility and warm village lights |

## World, village, and arenas

| File | Responsibility |
| --- | --- |
| [`AgyuHome.java`](../src/world/AgyuHome.java) | Agyu's doorstep and the walkable room reached through it |
| [`ArenaBiome.java`](../src/world/ArenaBiome.java) | The territory palette, cached terrain variations and four-pillar shrine masonry |
| [`DayNightCycle.java`](../src/world/DayNightCycle.java) | WORLD CLOCK – Two-minute day/night phases, numbered cycles and continuous dusk/dawn lighting |
| [`FarmPlot.java`](../src/world/FarmPlot.java) | FARM ART – Deterministic crop beds and an image cached per plot |
| [`ForestRegion.java`](../src/world/ForestRegion.java) | FOREST WORLD – Seeded dense woodland, clear gate trails and combat clearings outside the village |
| [`MountainRiver.java`](../src/world/MountainRiver.java) | MOUNTAIN RIVER – Solid eastern highlands, animated waterfall and a continuous river through protected village culverts |
| [`Palisade.java`](../src/world/Palisade.java) | VILLAGE DEFENSE – Cached wooden palisade pieces and four safe, operable gateways |
| [`TankPortal.java`](../src/world/TankPortal.java) | Connects forest entrances to isolated halls outside the overworld grid |
| [`VillageMap.java`](../src/world/VillageMap.java) | MAP UI – Cached terrain map and current player/quest markers |
| [`VillageRoute.java`](../src/world/VillageRoute.java) | A cached route between precise positions and the village's navigation grid |
| [`VillageWatch.java`](../src/world/VillageWatch.java) | Coordinates opposite-gate rotations and one village raid each night |
| [`World.java`](../src/world/World.java) | WORLD / DSA ARRAYS – Terrain grids, BFS roads, crop lots and spatial collision index |

## Regression tests

| File | Responsibility |
| --- | --- |
| [`ArenaBossTests.java`](../tests/ArenaBossTests.java) | REGRESSION TEST – Authored boss sprites, three assigned encounters, telegraphed combat, defenses and one-time progression |
| [`BoarTests.java`](../tests/BoarTests.java) | BOAR REGRESSION – Authored frames, forest habitat, telegraphed charges, shield/collision and complete death lifecycle |
| [`CombatBodyTests.java`](../tests/CombatBodyTests.java) | REGRESSION TEST – Authored body pixels, grip anchors, phases, mirroring, trajectories and afterimages |
| [`CombatTests.java`](../tests/CombatTests.java) | REGRESSION TEST – Four-direction input, spear damage, current combat bodies and rendered weapon motion |
| [`ComboTests.java`](../tests/ComboTests.java) | REGRESSION TEST – Six-stage input chaining, hit windows, move trajectories and bounded effects |
| [`DayNightTests.java`](../tests/DayNightTests.java) | REGRESSION TEST – Three-minute timing, reversible outdoor night strength, paused clocks and readable cached lighting |
| [`EnergyDashTests.java`](../tests/EnergyDashTests.java) | REGRESSION TEST – Energy recovery/exhaustion, actual dash inputs, collision, priority and HUD fills |
| [`EquipmentTests.java`](../tests/EquipmentTests.java) | REGRESSION TEST – Visible selected items, forward guard spear, drink timing/interruption, cached walking and actual-game previews |
| [`ExpansionTests.java`](../tests/ExpansionTests.java) | REGRESSION TEST – Remote boss arenas, a continuous mountain river, solid culverts and animated waterfall scenery |
| [`FighterSmoothTests.java`](../tests/FighterSmoothTests.java) | Regression coverage for Fighter Smooth |
| [`ForestRevisionTests.java`](../tests/ForestRevisionTests.java) | FOREST REVISION REGRESSION – Seeded herd distribution, removed map markers and night-only hostile Sigbin behavior |
| [`ForestTests.java`](../tests/ForestTests.java) | REGRESSION TEST – Dense exterior forest, safe outdoor spawn slots, route access and hidden combo HUD |
| [`GameAudioTests.java`](../tests/GameAudioTests.java) | Regression coverage for Game Audio |
| [`GameSfxTests.java`](../tests/GameSfxTests.java) | Regression coverage for Game Sfx |
| [`GameTests.java`](../tests/GameTests.java) | REGRESSION TEST – Full suite entry point; collision equivalence, routing, resources and complete journey transitions |
| [`GuardVisualTests.java`](../tests/GuardVisualTests.java) | REGRESSION TEST – Complete guard sprites, source pixels, connected body silhouettes and drawing |
| [`InventoryGuardTests.java`](../tests/InventoryGuardTests.java) | REGRESSION TEST – Whole shield poses and real paused inventory input, equipment assignment and animated drinking |
| [`JumpTests.java`](../tests/JumpTests.java) | REGRESSION TEST – Space input, jump interpolation, landing, collision and action priority |
| [`MageArcaneTests.java`](../tests/MageArcaneTests.java) | Regression coverage for Mage Arcane |
| [`MouseGuardTests.java`](../tests/MouseGuardTests.java) | REGRESSION TEST – Mouse press edges, frontal shield cones, cancellation, contact repulsion and focus |
| [`NpcTests.java`](../tests/NpcTests.java) | REGRESSION TEST – NPC sprite caches, occupations, patrols, conversations, pause/focus and restart |
| [`PortalIsolationTests.java`](../tests/PortalIsolationTests.java) | Exercises each portal through the game loop and checks that its room is off the forest map |
| [`PotionHotbarTests.java`](../tests/PotionHotbarTests.java) | REGRESSION TEST – Potion resource rules, shield absorption, real hotbar pointer/keyboard input and three-bar rendering |
| [`PresentationTests.java`](../tests/PresentationTests.java) | REGRESSION TEST – Identical equipped body proportions, forward grips and continuous river/pond presentation |
| [`SmithShopTests.java`](../tests/SmithShopTests.java) | REGRESSION TEST – Blacksmith progression, coin pickups and supplied shop artwork |
| [`SpearCarryTests.java`](../tests/SpearCarryTests.java) | REGRESSION TEST – Whole original idle, walk, run, reaction and guard sprites |
| [`StartupAssetTests.java`](../tests/StartupAssetTests.java) | Smoke check for IDE launches that put only compiled classes on the classpath |
| [`TankSmoothTests.java`](../tests/TankSmoothTests.java) | Regression coverage for Tank Smooth |
| [`TitleMenuTests.java`](../tests/TitleMenuTests.java) | REGRESSION TEST – Gold title pages, navigation, settings and loading presentation |
| [`TreeBoundaryTests.java`](../tests/TreeBoundaryTests.java) | REGRESSION TEST – Bark-aligned tree collision, swept movement, four safe gates and live rendering/navigation |
| [`VillageLayoutTests.java`](../tests/VillageLayoutTests.java) | REGRESSION TEST – Connected road surfaces, protected farm plots, open gates and deterministic scenery |
| [`VillageNightTests.java`](../tests/VillageNightTests.java) | Regression coverage for residence access, rotating watches and autonomous defense |
| [`VillageTests.java`](../tests/VillageTests.java) | REGRESSION TEST – House walls/approaches, dash collision, map arrows and compact HUD placement |
| [`WaterfallTests.java`](../tests/WaterfallTests.java) | REGRESSION TEST – Registered waterfall art, receiving pond, hydraulic continuity, shore collision and source provenance |
| [`WildlifeTests.java`](../tests/WildlifeTests.java) | WILDLIFE REGRESSION – Verify rare night wolf budgets, dawn departure and bounded harmless Sigbin scares |

## Asset importers

| File | Responsibility |
| --- | --- |
| [`CombatBodyImporter.java`](../tools/importers/CombatBodyImporter.java) | IMPORT TOOL – Pack the 72 current body poses and record their spear-grip anchors |
| [`EncounterArtImporter.java`](../tools/importers/EncounterArtImporter.java) | Packs the supplied boss sheets into aligned, transparent runtime frames |
| [`EquipmentSpriteImporter.java`](../tools/importers/EquipmentSpriteImporter.java) | IMPORT TOOL – Pack authored empty-handed locomotion/drinking bodies with boot and wrist anchors |
| [`GuardSpriteImporter.java`](../tools/importers/GuardSpriteImporter.java) | IMPORT TOOL – Pack four complete shield-holding character poses with a shared foot anchor |
| [`PotionSpriteImporter.java`](../tools/importers/PotionSpriteImporter.java) | IMPORT TOOL – Preserve supplied potion RGBA art in small icons and an indexed effect atlas with hashes |
| [`RpgAssetImporter.java`](../tools/importers/RpgAssetImporter.java) | IMPORT TOOL – Pack current village atlases and keep optional creator house outputs local |
| [`SpriteImporter.java`](../tools/importers/SpriteImporter.java) | IMPORT TOOL – Pack the active movement, hurt and death frames from the supplied Agyu atlas |
| [`WaterfallSpriteImporter.java`](../tools/importers/WaterfallSpriteImporter.java) | WATERFALL IMPORTER – Composite GIF delta frames and pack registered cove, water masks and animation atlases |
| [`WildlifeSpriteImporter.java`](../tools/importers/WildlifeSpriteImporter.java) | WILDLIFE IMPORT TOOL – Pack all supplied boar, wolf and Sigbin frames into three reproducible transparent atlases |

## Preview tools

| File | Responsibility |
| --- | --- |
| [`RpgVillagePreviews.java`](../tools/previews/RpgVillagePreviews.java) | PREVIEW TOOL – Export actual-camera work sites, NPC conversations, river animation and village overview |
