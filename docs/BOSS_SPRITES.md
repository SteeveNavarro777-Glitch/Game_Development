# Boss artwork and effects

The game loads the current assets from [res/bosses](../res/bosses/). Body frames use 192 × 144 cells with a ground anchor at (96, 132).

| Asset | Purpose |
| --- | --- |
| `encounter-tank.png`, `encounter-mage.png`, `encounter-fighter.png` | Cached body fallbacks and encounter dialogue portraits for Bugta, Baylan, and Bagani |
| `encounter-burning.png` | Bagani’s burning body, movement, and attack frames |
| `directional-*.png` and `skills-*.png` | Directional bodies and attack frames selected by the boss simulation |
| `tank-smooth/`, `mage-arcane/`, `fighter-smooth/` | The per-frame earth, lantern, and flame effects used in battle |
| `arena-minions.png` | Nine temporary minions used in shrine rematches |
| `*-arena.png`, `*-portal.png`, and `*-music.wav` | Halls, entrances, and battle themes |

[BossArt](../src/rendering/BossArt.java) caches frame views. [BossEffectFrames](../src/rendering/BossEffectFrames.java) prepares transparent frames and culls off-screen draws. [BossDialogueScreen](../src/rendering/BossDialogueScreen.java) caches head-and-shoulder crops from the idle frames, and [DialogueText](../src/rendering/DialogueText.java) makes pages that fit the shared interface. The [boss guide](BOSSES.md) explains the mechanics.

The body importer accepts the four supplied character sheets, `tank (1).png`, `mage.jpg`, `fighter (1).png`, and `fighter burning.png`. It produces the four corresponding encounter atlases. Point it at a scratch directory to review its output before replacing gameplay art.

```powershell
java tools/importers/EncounterArtImporter.java '<folder containing the supplied sheets>' build/boss-body-preview
```
