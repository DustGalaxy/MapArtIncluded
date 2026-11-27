---
name: verify-conversion-pipeline
description: >-
  Independent verifier for MapArt image preprocessing, CIELAB/CIEDE2000 metrics,
  dithering registries, PixelEditLayer, and 8x8 stress conversion invariants.
---

# Verify Conversion Pipeline

Audit and verify the conversion pipeline in `src/main/java/com/midnull/mapartingame/convert/`.

## Checklist
1. **Registries & Extensibility**:
   - Confirm every `DitheringAlgorithm` is registered in `DitherRegistry` and every `ColorMetric` is registered in `ColorMetricRegistry`.
   - Confirm `ditheringStrength == 0.0` falls back deterministically to `NONE` (nearest neighbor).
   - Confirm `ConversionOptions` validates grid bounds (`> 0`) and clamps zoom, pan, strength, and color adjustments.
2. **Alpha & Cutout Handling**:
   - Confirm pixels with alpha `< 128` become `PaletteShade.EMPTY` or `PaletteShade.GLASS` without error-diffusion bleed into opaque neighbors.
   - Confirm `ImageResizer.autoTrim` handles all-transparent images without crashing.
3. **PixelEditLayer & Stress**:
   - Confirm stroke grouping (`beginStroke`/`endStroke`), 128-entry undo cap, resize clipping, and `8x8` (`1024x1024`) pipeline invariants.
4. **Run Targeted Tests**:
   - Execute `.\gradlew.bat test --tests "com.midnull.mapartingame.convert.*" --no-daemon` and verify 0 failures/0 skipped.
