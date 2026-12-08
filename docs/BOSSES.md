# The three main villains

| Arena | Boss | Location | Fighting style |
| --- | --- | --- | --- |
| 1 | Tank | Western clearing | Frontal armor, hammer cleaves, volcanic quakes, spike fissures and falling boulders |
| 2 | Mage | Eastern clearing | Hovering lantern caster with projectile fans, delayed runes and one temporary Spectral Knight |
| 3 | Fighter | Southern clearing | Two-cut sword combos, flame charges and a burning form with ember volleys |

All three appear in a new journey, alongside the randomized forest boar herds. They stay inside their own clearings and stop attacking when Agyu leaves. Use M to find their numbered markers and Tab to track defeats. Boss health is shown as a continuous bar during a nearby encounter.

Watch the ground warnings and attack windups. Face incoming strikes or projectiles while holding the shield; use dash to evade and jump over ground attacks. Attack during recovery. Damage and animation advance through the simulation rather than rendering, and the map, pause and focus loss freeze encounters.

Circle behind the Tank or wait for a hammer windup to get around its guard. The Mage layers staggered bolts into her volleys at half health. Her summon can be defeated with normal attacks and vanishes when the encounter ends. The Fighter ignites at half health, pursues faster and leaves delayed flame bursts along its charges.

Bosses do not respawn after defeat. Each defeat awards two health potions once and updates its map marker and journal objective. The three boss objectives are independent; they may be fought in any order. Their three defeats unlock the final forest objective. Victory follows automatically after the final defeat once Agyu is grounded and has finished any dash. Restarting rebuilds the entire encounter population.

The supplied sprites animate movement, spellcasting, hammer swings, sword combos and defeats. Attack effects share the same simulation timers as their impacts. See [BOSS_SPRITES.md](BOSS_SPRITES.md) for the atlas mapping and regeneration command.

## Fighting at night

The main villains gain 25% faster pursuit and one extra damage per hit at night. Their health, warning times, projectile speeds and flame-charge travel remain unchanged. The bonus ends at dawn and does not restore health or repeat defeat rewards. Nearby boss lighting and the original ground warnings remain visible. See [DAY_NIGHT.md](DAY_NIGHT.md).
