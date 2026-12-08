# Boss encounter sprite sheets

The game loads nine `encounter-*.png` atlases from `res/bosses/` at startup. Each frame uses a 192 × 144 cell with its ground anchor at (96, 132). Java2D mirrors the supplied side-facing movement and attack poses according to the actor's facing. The Mage also floats above her ground anchor.

| Supplied sheet | Runtime use |
| --- | --- |
| `tank (1).png` | Rootbreaker movement, hammer swings, roar, reaction and defeat |
| `mage.jpg` | Duskweaver hover, glide, lantern casting, reaction and dissolve |
| `fighter (1).png` | Ashen Blade movement, sword attacks, reaction and defeat |
| `fighter burning.png` | Half-health movement, sword swings and ember casting |
| `summon.png` | Spectral Knight arrival, pursuit, strikes and dissolve |
| `tank vfx.jpg` | Quake eruption |
| `tank vfx.2jpg.jpg` | Fissure and rock spikes |
| `tank vfx.3.jpg` | Falling boulder, impact and dust |
| `fighter vfx.png` | Sword arcs and flame bursts |

[BossArt.java](../src/rendering/BossArt.java) maps those rows to cached animation sequences. Frames share their atlas pixel storage. The source art's checker backgrounds are keyed out during import, and the game reads the resulting PNGs directly.

To regenerate the atlases, place the nine supplied files in one directory. Run the importer from the project root with JDK 17 or newer.

```powershell
java tools/importers/EncounterArtImporter.java 'C:\Users\User\Downloads' res/bosses
```

The previous directional boss sheets and their manifest are retained in the repository as historical art.
