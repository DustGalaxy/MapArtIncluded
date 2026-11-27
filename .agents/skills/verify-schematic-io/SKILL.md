---
name: verify-schematic-io
description: >-
  Independent verifier for MapArtVoxelGrid height/support/noob-line invariants,
  export registries (.litematic/.nbt/.png), corrupt file resilience, and Unicode/Cyrillic paths.
---

# Verify Schematic & I/O

Audit and verify voxel building and file I/O in `src/main/java/com/midnull/mapartingame/schematic/`.

## Checklist
1. **Voxel Grid Invariants**:
   - Confirm `sum(materialCounts.values()) == nonAirCount()` across 2D, 3D staircase, `DEPENDENT_ONLY`, `ALL_PIXELS`, and capped `StaircaseHeightLimit` builds.
   - Confirm `EMPTY` (Air) and `GLASS` cutouts never get support blocks or stray noob-line columns.
2. **Export Registry & Round-Trips**:
   - Confirm `MapArtExportRegistry` registers `litematic`, `nbt`, and `png` formats.
   - Confirm `LitematicExporter` -> `LitematicImporter` round-trips preserve dimensions, palette, mode, noob-line, and pixel ARGBs across `1x1` and multi-map grids.
3. **Corrupt Inputs & Unicode Paths**:
   - Confirm malformed/truncated/missing files throw clean `IOException` without corrupting state.
   - Confirm Cyrillic/Unicode filenames and directories export and re-import cleanly.
4. **Run Targeted Tests**:
   - Execute `.\gradlew.bat test --tests "com.midnull.mapartingame.schematic.*" --no-daemon` and verify 0 failures/0 skipped.
