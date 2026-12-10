# Game audio

Open [sfx/index.csv](sfx/index.csv) in VS Code to find a cue by name. Each row shows the WAV path relative to `res/audio/sfx/`. For example, `movement/agyu_walk_stone_01.wav` is at `res/audio/sfx/movement/agyu_walk_stone_01.wav`. Open individual WAVs in an audio player to listen.

| What you hear | Example asset or folder | Where the game triggers it |
| --- | --- | --- |
| Agyu logo reveal | [Logo sting](sfx/ambience/startup_logo.wav) | [Main.java](../../src/app/Main.java) queues it. [StartupScreen.java](../../src/rendering/StartupScreen.java) starts the reveal after the mixer writes the sound. |
| Agyu’s steps on paved roads | [Stone footstep](sfx/movement/agyu_walk_stone_01.wav) | [FootstepSound.java](../../src/rendering/FootstepSound.java) chooses the clip by surface. |
| Guards patrolling | [Guard bootfall](sfx/village/guard_step_armor_01.wav) | [VillageGuard.java](../../src/entities/VillageGuard.java) triggers it as the guard walks. |
| Spear attacks and shield blocks | [Combat effects](sfx/combat/) | [SpearAttack.java](../../src/combat/SpearAttack.java), [ShieldGuard.java](../../src/combat/ShieldGuard.java), and [ShieldBash.java](../../src/combat/ShieldBash.java) |
| Potion and coin effects | [Item effects](sfx/items/) | [Player.java](../../src/entities/Player.java) and [CoinDrop.java](../../src/entities/CoinDrop.java) |
| Wildlife reactions and attacks | [Wildlife effects](sfx/wildlife/) and [wildlife attack clips](wildlife/) | [ForestBeast.java](../../src/entities/ForestBeast.java) and [ForestAudio.java](../../src/rendering/ForestAudio.java) |
| Boss entrances, phases, and defeats | [Boss events](sfx/bosses/) | [ArenaBoss.java](../../src/entities/ArenaBoss.java) |
| Bugta, Baylan, and Bagani attack sounds | [Boss attack WAVs](sfx/boss-attacks/) | [BossAudio.java](../../src/rendering/BossAudio.java) sends cues from the individual boss classes. |
| Village doors, gates, and raids | [Village effects](sfx/village/) | [Npc.java](../../src/entities/Npc.java), [World.java](../../src/world/World.java), and [VillageWatch.java](../../src/world/VillageWatch.java) |
| Portals, birds, water, and ambience | [Ambience](sfx/ambience/) | [Soundscape.java](../../src/rendering/Soundscape.java) and [GamePanel.java](../../src/app/GamePanel.java) |
| Menus, trading, inventory, and quests | [Interface effects](sfx/ui/) | [GamePanel.java](../../src/app/GamePanel.java), [SmithShop.java](../../src/rendering/SmithShop.java), and [SideQuests.java](../../src/dsa/SideQuests.java) |
| Title, daytime, and nighttime music | [Music](music/) | [GameMusic.java](../../src/rendering/GameMusic.java) streams the selected track. |

[GameSfx.java](../../src/rendering/GameSfx.java) reads the index and loads the two startup cues before opening playback. The rest of the bank loads in the background. The game uses the cue in the first column when it requests a sound. [AudioSettings.java](../../src/rendering/AudioSettings.java) controls the volume.
