# Current project cleanup

10 December 2026, Asia/Manila

- Took superseded boss PNGs, manifests, old effects, and preview/export sheets out of active resources.
- Retired the unused Spectral Knight implementation and its atlas. The shipped boss rematches use the nine current minions.
- Retired the unused profile-walk helper. Agyu’s walking and guard poses use the current held-item and guard caches.
- Removed the old directional-atlas importer from the active tools. The current body, player, village, water, wildlife, and potion importers remain available.
- Retired the old boss sound folder and old menu sound, settings art, and switch images. The audio cue index continues to use the active WAVs.
- Archived older generated classes, experiments, and screenshots before rebuilding.
- Replaced stale course, asset, and verification indexes with links to the current project.

Local recovery copies are in the ignored `build/project-cleanup/` folder. The active runtime stays in `res/`, reproducible source art in `art/`, and the current course reference in `docs/`.
