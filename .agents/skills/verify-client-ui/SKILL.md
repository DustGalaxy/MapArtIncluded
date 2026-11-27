---
name: verify-client-ui
description: >-
  Independent verifier for EditorSessionController, PreviewViewportMath, modular step panels,
  SlateTheme/UiTheme switching, MapArtConfig persistence, and en_us/ru_ru i18n parity.
---

# Verify Client UI & Config

Audit and verify client UI, state controllers, themes, config, and localization in `src/client/java/` and `src/main/`.

## Checklist
1. **Headless Controller & Viewport Math**:
   - Confirm `EditorSessionController` handles step transitions, grid resizing + `PixelEditLayer` resize, undo/redo + `voxelGrid` sync, palette/version changes, and export stem formatting cleanly.
   - Confirm `PreviewViewportMath` maps screen coordinates accurately across `1x..16x` zoom, pan bounds, and compare split clamping.
2. **Modular Step Panels & Screen Shell**:
   - Confirm all 5 `EditorStep` values are wired in `MapArtEditorScreen` without leftover monolith logic or duplicate UI state.
3. **Themes, Config & Localization**:
   - Confirm all `UiTheme` tokens update `SlateTheme` live and `MapArtConfig` round-trips cleanly with safe fallback on corrupt JSON.
   - Confirm `en_us.json` and `ru_ru.json` have identical key sets.
4. **Run Targeted Tests**:
   - Execute `.\gradlew.bat test --tests "com.midnull.mapartingame.client.*" --tests "com.midnull.mapartingame.config.*" --tests "com.midnull.mapartingame.i18n.*" --no-daemon` and verify 0 failures/0 skipped.
