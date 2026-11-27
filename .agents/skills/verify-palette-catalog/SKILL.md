---
name: verify-palette-catalog
description: >-
  Independent verifier for BlockCatalog safety filters, MapColorPalette,
  BlockPalette presets, and TargetGameVersion backward-compatibility migrations.
---

# Verify Palette & Catalog

Audit and verify palette and block catalog logic in `src/main/java/com/midnull/mapartingame/palette/`.

## Checklist
1. **BlockCatalog Safety**:
   - Confirm dangerous/non-buildable blocks (`AIR`, `COMMAND_BLOCK`, `BARRIER`, `CHEST`, `TNT`, `LAVA`, `BEDROCK`) stay excluded.
   - Confirm `excludeFalling` and `excludeLiquid` filters work consistently across `search`, `blocksForColor`, and `findSimilarBlocks`.
2. **Presets & MapColor Integrity**:
   - Confirm every `BlockPalettePreset` builds non-empty palettes where each selected block matches its entry's `MapColor`.
   - Confirm `EVERYTHING` covers every color in `MapColorPalette.getAvailableColors()`.
3. **TargetGameVersion Migrations**:
   - Confirm `TargetGameVersion` ordering and `isAtLeast()` semantics.
   - Confirm `forVersion(...)` replaces newer blocks cleanly with valid blocks available in the target version.
4. **Run Targeted Tests**:
   - Execute `.\gradlew.bat test --tests "com.midnull.mapartingame.palette.*" --no-daemon` and verify 0 failures/0 skipped.
