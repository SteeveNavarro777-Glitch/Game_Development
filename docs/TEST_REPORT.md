# Current verification

10 December 2026, Asia/Manila

The rebuilt Downloads copy passed **613,987 checks**, including a spatial index comparison against a full scan over 20,000 queries. The game and test targets compiled 113 and 148 Java files. All 468 local documentation links resolved.

| Area | What was verified |
| --- | --- |
| Story | Highland Pact briefing and ending, River Stone confirmation and cancel, frozen clocks during reading, normal entry and exit for all three story portals, first-clear rewards, and the Elder’s final report |
| Combat and bosses | All attack states, night bonuses, guard and dash counters, collision-safe chase, difficulty ordering, rematch minion limits, dialogue, and effect cleanup |
| Village | Daytime trips and home visits, dusk shelter, guard patrol swaps, all four raid entry points, and birds over rooftops and forest |
| UI and saves | All nine boss dialogue scenes, portrait framing, bounded text pages, the shared menu palette, map animation and pins, inventory and shop input, pause and defeat, and older journal wording after Continue |
| Fullscreen | Native Windows launch and both F11 transitions, 1920 × 1080 outdoor rendering without side bars, minimap clicks at the right edge, and centered Map controls |
| Startup | The mixer wrote the logo cue before the fullscreen reveal began. Agyu's Windows audio session showed a peak of 0.656 during the splash, before the loading cue. A classes-only IDE launch also found the logo and menu artwork. |
| Audio and timing | All menu, wildlife, music, and combat recordings decode. Ambient loops return to their original waveform, overlapping effects stay below clipping, and a jump pressed just before landing triggers once while guard keeps priority |
| Assets and engine | Startup artwork, audio bank decoding, cached sprite masks, navigation, collision equivalence, and reproducible source/importer checks |

Run `test.bat` to reproduce the checks and generate current images under `build/`. Useful previews include `preview-startup-logo.png`, `preview-fullscreen.png`, `preview-river-stone.png`, `preview-victory.png`, and `preview-boss-encounters.png`.

The story test uses the real interaction and portal handlers. It positions Agyu at key locations and applies test defeat damage to verify the full progression without a manual combat run.
