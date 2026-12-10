# Runtime game assets

## Find an asset during the defense

| Feature | Where to look |
| --- | --- |
| Music, footsteps, weapons, enemies, village, and interface sounds | [Audio guide](audio/README.md) and [sound cue index](audio/sfx/index.csv) |
| Agyu’s movement, gear, and potion art | [Player sprites](player/), [equipment poses](player/equipment/), and [item art](items/) |
| Village buildings, characters, and guards | [Village sprites](village/), [guard poses](village/guard-poses.png), and [dialogue portraits](dialogue/) |
| Bosses and forest enemies | [Boss assets](bosses/) and [wildlife sprites](wildlife/) |
| Waterfall, river, and mountain | [Waterfall assets](waterfall/) |
| Startup, title, and menu artwork | [Title assets](title/) and [title animation loader](../src/rendering/TitleAnimation.java). Intro and menu frames are in `title/intro_frames.zip` and `title/menu_frames.zip`. |
| Java code for gameplay and rendering | [Java file index](../docs/FILE_INDEX.md) |

player/ holds current movement, guard and combat frames. village/ holds houses, NPCs, foliage, props and terrain. bosses/ holds the encounter atlases for Tank, Mage, Fighter, the Spectral Knight and their effects, alongside earlier boss atlas records. wildlife/ holds boar, wolf and Sigbin atlases, a detailed scare portrait and their source manifests. See ../docs/ASSET_GUIDE.md.

items/ contains three 32px potion icons, a 22-frame effect atlas, the source-hash manifest and `agyu-weapons.png`. PotionArt caches the consumables; SmithShopArt isolates the supplied Rare/Legendary spear and shield catalog icons at startup.

player/equipment/ packs 24 authored body poses with wrist anchors. HeldItemArt caches mirrored left poses, selected gear/bottles and walking-drink composites at startup.

waterfall/ holds the detailed mountain, eight-phase cove/cascade atlases, river textures and a matching water surface mask. WaterfallArt caches them once; large source artwork and the GIF remain outside runtime resources.

The river uses eight native pattern tiles per animation phase, sampled from the pond, plus matching bank strips and a precise tapered-connector mask. Character equipment, guard movement, title preview and dash afterimages share the same prepared body proportions.

`dialogue/villagers.png` contains six original village portraits. DialoguePortraits trims and caches the transparent busts at startup. The reference and ImageGen prompt are recorded in [village-dialogue-portraits.txt](../art/prompts/village-dialogue-portraits.txt).
