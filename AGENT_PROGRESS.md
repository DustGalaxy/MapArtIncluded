# Agent Progress

- **Updated**: 2026-11-27 13:45
- **Branch / Head**: `26.3` (`5c84259` — `feat(ui,schematic): implement Phase C Dark Slate Step-Bar and height controls`)
- **Working Tree**: 26 modified, 6 untracked (`SlateDropdown.java`, `TargetGameVersion.java`, `EditorSessionState.java`, `GalleryFileScanner.java`, `docs/Issues.md`, `AGENT_PROGRESS.md`) — all verified, **NOT yet committed**
- **Verification**: `.\gradlew.bat test build --no-daemon` — BUILD SUCCESSFUL in 17s, 50/50 JUnit 5 tests passed (0 failures, 0 skipped). Run 2026-11-27 ~13:27 after all edits.

---

## Current State & Environment

- Minecraft `26.3`, Fabric Loader `0.20.1`, Fabric API `0.166.2+26.3`, Fabric Loom `1.19.4`, Gradle `9.8.2`, JDK 25
- v0.2 UI redesign largely implemented: 5-step StepBar, Modern Dark Slate theme
- Phases A, B, C all committed (`5c84259`)
- **This uncommitted cycle** added on top of Phase C: `SlateDropdown` widget, unified 3-tone/2D MapColor swatches, Void/Glass cutout support

---

## Completed in This Cycle (Uncommitted)

| File | Change |
|------|--------|
| `BackgroundFill.java` | Added `VOID` + `GLASS` entries with `emptyBlock()`, `isTransparent()` |
| `ConversionOptions.java` | Added `emptyBlock` field, `Builder.emptyBlock()`, updated `backgroundFill()` |
| `PixelImage.java` | Added `loadPreservingAlpha()` / `fromBufferedImage(img, preserveAlpha)` |
| `ImageResizer.java` | Premultiplied-alpha resampling, transparent bg support, alpha-aware `colorsClose` |
| `ImagePreprocessor.java` | Skip transparent pixels in adjust/despeckle/smooth |
| `PaletteShade.java` | `EMPTY`/`GLASS` constants, `isAir()`, `isMapTransparent()` |
| `MapArtConverter.java` | `cutoutShade` routing, transparent pixel bypass in all quantizers |
| `MapArtConversionResult.java` | `0x00000000` preview for transparent, AIR excluded from `blockCounts` |
| `MapArtVoxelGrid.java` | Air skip, glass flat+no-support, noob-line skip for empty columns |
| `SlateTheme.java` | `drawMapColorSwatch()`, `drawCheckerboard()`, `applyDim()` |
| `SlateDropdown.java` *(new)* | Full overlay dropdown widget with scroll, flip, keyboard navigation |
| `SlateButton.java` | `checkerboardIcon` support |
| `MapArtEditorScreen.java` | All cycle/next buttons on Steps 2–5 converted to `SlateDropdown`; `BrushPaletteOption` with Air/Glass pins; unified swatches; checkerboard preview; transparent pixel footer; `loadPreservingAlpha`; dropdown overlay/intercept |
| `en_us.json` + `ru_ru.json` | New keys for void/glass/mode/brush/empty/transparent |
| 3 new tests | `ImageResizerTest`, `MapArtConverterTest`, `MapArtVoxelGridTest` — all green |

---

## Key Files to Know

| File | Purpose |
|------|---------|
| `src/client/java/.../slate/SlateDropdown.java` | New overlay dropdown widget |
| `src/client/java/.../ui/MapArtEditorScreen.java` | Main 5-step editor (heavily modified this cycle) |
| `src/client/java/.../slate/SlateTheme.java` | Shared theme + `drawMapColorSwatch` + `drawCheckerboard` |
| `src/main/java/.../convert/BackgroundFill.java` | Bg options incl. `VOID`/`GLASS` |
| `src/main/java/.../convert/PaletteShade.java` | `EMPTY`/`GLASS` constants, `isAir()`, `isMapTransparent()` |
| `src/main/java/.../schematic/MapArtVoxelGrid.java` | Glass-no-support, skip-air logic |
| `docs/ROADMAP.md` | Full v0.2 architecture spec (phases A–E) |

---

## Next Cycle Options

1. **(Recommended) Commit this cycle** — `git add -A && git commit -m "feat: add SlateDropdown, unified swatches, and Void/Glass cutout support"` then verify in-game
2. **Phase D — Interactive editing UX polish** — Before/After compare mode, Tone dropdown disabled when `brushShade.isMapTransparent()`, Pick-to-cutout behavior
3. **Phase E — Gallery importer UX + export polish** — LitematicImporter UI on Step 1, export filename auto-suggest, `.nbt`/`.png` export buttons on Step 5
4. **Swatch icon fix** — In 3D mode, Palette and Brush list should show 3-tone stripe (LOW|NORMAL|HIGH); currently may show solid single color in some contexts

---

## Open Questions / Blockers

- **Tone dropdown**: Should be disabled (`active = false`) when `brushShade.isMapTransparent()` — verify this is wired in Pixel Edit sub-panel
- **3-tone swatch**: Palette list (Step 3) swatches appear as single-color squares in-game screenshot (3rd attached screenshot). Expected: 3-stripe in staircase/3D mode. Needs in-game verification or code check.
- **In-game test**: Void/Glass cutout not yet confirmed working in-game by user
- **git remote origin**: Still points to FabricMC template — needs change before publishing

---

## Recent History (Last 3–5 Cycles)

### 2026-11-27 — Uncommitted: SlateDropdown + Swatches + Void/Glass
- SlateDropdown widget; unified 3-tone/2D swatches; Void/Glass cutout support (BackgroundFill, PNG alpha pipeline, MapArtVoxelGrid glass-no-support logic, brush list pins); 3 new tests → 50/50 green; BUILD SUCCESSFUL

### 2026-11-27 — Phase C: Dark Slate UI Framework + Step-Bar (`5c84259`)
- 5-step StepBar, Dark Slate theme, SlateButton/SlateSlider/SlateScrollList/SearchEditBox/StepBarWidget; wired Phase A/B into UI; added EditorSessionState, GalleryFileScanner; 23→50 tests

### 2026-11-27 — Phase B: BlockCatalog, Supports, Importer, Exporters (`b1ae441`)
- BlockCatalog (search, similar-block Delta E ranking), configurable support+noob-line in MapArtVoxelGrid, LitematicImporter, VanillaStructureExporter, PngMapExporter; 7 new tests

### 2026-11-27 — Phase A: Image Processing & PixelEditLayer (`3a245f2`)
- CIEDE2000, brightness/contrast/saturation sliders, Atkinson/SierraLite/Bayer8x8, AutoTrim+Zoom/Pan in ImageResizer, JPEG denoise, PixelEditLayer with Undo/Redo; 8 new tests

### 2026-11-27 — Initial Setup, v0.1 MVP, v0.2 Design (commits up to `b9f7749`)
- v0.1: editor screen, keybind M, /mapart cmd, palette presets, CIELAB conversion, dithering, MapArtVoxelGrid, .litematic export; in-game tested; v0.2 design docs written
