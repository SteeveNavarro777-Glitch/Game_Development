# Runtime game images

player/ holds current movement, guard and combat frames. village/ holds houses, NPCs, foliage, props and terrain. bosses/ holds the encounter atlases for Tank, Mage, Fighter, the Spectral Knight and their effects, alongside earlier boss atlas records. wildlife/ holds boar, wolf and Sigbin atlases, a detailed scare portrait and their source manifests. See ../docs/ASSET_GUIDE.md.

items/ contains three 32px potion icons, a 22-frame effect atlas, the source-hash manifest and `agyu-weapons.png`. PotionArt caches the consumables; SmithShopArt isolates the supplied Rare/Legendary spear and shield catalog icons at startup.

player/equipment/ packs 24 authored body poses with wrist anchors. HeldItemArt caches mirrored left poses, selected gear/bottles and walking-drink composites at startup.

waterfall/ holds the detailed mountain, eight-phase cove/cascade atlases, river textures and a matching water surface mask. WaterfallArt caches them once; large source artwork and the GIF remain outside runtime resources.

The river uses eight native pattern tiles per animation phase, sampled from the pond, plus matching bank strips and a precise tapered-connector mask. Character equipment, guard movement, title preview and dash afterimages share the same prepared body proportions.

`dialogue/villagers.png` contains six original village portraits. DialoguePortraits trims and caches the transparent busts at startup. The reference and ImageGen prompt are recorded in [village-dialogue-portraits.txt](../art/prompts/village-dialogue-portraits.txt).
