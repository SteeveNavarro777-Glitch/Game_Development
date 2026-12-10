# Village, forest, and houses

The 192 × 160 overworld surrounds a 64 × 48 village. Four gates connect the settlement with the forest paths. A river runs below the village courts and connects the bridge network with the waterfall at the eastern edge. The River Stone sits on its dry viewing bank.

The map marks the village gates, Agyu’s home, the waterfall, the main quest, and raid alerts. The three boss markers are entrances to separate halls. A solid diamond turns green after its first clear. [Map rendering](../src/rendering/MapScreen.java) · [Portal locations and hall floors](../src/world/TankPortal.java)

## Residents and buildings

Twenty houses use eight style slots. Twelve residents run errands across the village, make short daytime visits to their own homes, and return indoors at dusk. Their walking routes respect the houses, farms, gates, and river. Doors animate as residents cross their threshold. Agyu can enter his own house and sleep by the bed at night. Birds perch on rooftops and fly between forest canopies by day.

[Resident routines](../src/entities/Npc.java) · [Home interior](../src/world/AgyuHome.java) · [Village routes](../src/world/VillageRoute.java) · [Door art](../src/rendering/HouseDoorArt.java)

## Watch and raids

Eight guards cover four gates. During the day they hold their stations. At night, paired patrols exchange north with south and east with west while sentries watch the gates. One raid is scheduled each night at a randomly selected gate. Guards respond while Agyu is away or asleep. Villagers shelter, and the HUD can call out the gate under attack.

[Watch and raid logic](../src/world/VillageWatch.java) · [Guard behavior](../src/entities/VillageGuard.java) · [Day and night](DAY_NIGHT.md)
