# Current game assets

The game loads resources from `res/`. The editable files in `art/source/` support the current importers. Use the table to find an asset and its loader during the defense.

| Feature | Asset location | Loader or renderer |
| --- | --- | --- |
| Startup and title | [Agyu logo](../res/title/logo.png), [reveal sound](../res/audio/sfx/ambience/startup_logo.wav), and [loading and title assets](../res/title/) | [LogoSplash](../src/rendering/LogoSplash.java), [StartupScreen](../src/rendering/StartupScreen.java), [TitleAnimation](../src/rendering/TitleAnimation.java), [TitleMenu](../src/rendering/TitleMenu.java) |
| Player and held gear | [res/player](../res/player/) holds movement, guard, combat, and equipment poses. [res/items](../res/items/) holds gear and potions. | [Assets](../src/rendering/Assets.java), [CombatBody](../src/combat/CombatBody.java), [HeldItemArt](../src/rendering/HeldItemArt.java), [PotionArt](../src/rendering/PotionArt.java) |
| Village and houses | [res/village](../res/village/) holds houses, guards, terrain, props, and NPC poses. [res/dialogue](../res/dialogue/) holds the villagers’ portraits. | [RpgArt](../src/rendering/RpgArt.java), [VillageGuardArt](../src/rendering/VillageGuardArt.java), [DialoguePortraits](../src/rendering/DialoguePortraits.java) |
| Birds | The pixel poses and routes are defined in Java. | [BirdFlocks](../src/rendering/BirdFlocks.java) |
| Bosses, effects, and portals | [res/bosses](../res/bosses/) contains current body atlases, the three effect sets, portal and hall art, and boss music. | [BossArt](../src/rendering/BossArt.java), [BossEffectFrames](../src/rendering/BossEffectFrames.java), [TankPortal](../src/world/TankPortal.java) |
| Boars, wolves, Sigbin | [res/wildlife](../res/wildlife/) contains wildlife pose atlases and the Sigbin portrait. | [WildlifeArt](../src/rendering/WildlifeArt.java) |
| Waterfall and river | [res/waterfall](../res/waterfall/) contains water, mountain, and basin art. | [WaterfallArt](../src/rendering/WaterfallArt.java), [MountainRiver](../src/world/MountainRiver.java) |
| Music and sound | [Audio cue index](../res/audio/sfx/index.csv) maps cue IDs to individual WAVs. Dedicated [music](../res/audio/music/) and [wildlife cues](../res/audio/wildlife/) have their own folders. | [GameSfx](../src/rendering/GameSfx.java), [GameMusic](../src/rendering/GameMusic.java), [ForestAudio](../src/rendering/ForestAudio.java), [FootstepSound](../src/rendering/FootstepSound.java) |

## Regenerating art

Run `tools.bat ClassName` from the project root to use the active tools. Open [tools/README.md](../tools/README.md) for the importer names. The [boss artwork guide](BOSS_SPRITES.md) describes the separate importer that takes the supplied images and a destination as arguments. Optional creator houses stay in the ignored `art/local-village/` folder. The shipped artwork includes a fallback for every optional house.

[Asset sources and prompts](../art/README.md) · [Credits](CREDITS.md)
