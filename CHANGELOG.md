# Changelog

## 1.0.2 — 2026-11-28

- **Unified 7-Theme UI (`Classic MC` Added)**: Added the `Classic MC` light vanilla-grey theme alongside `Dark Slate`, `Obsidian`, `Light Paper`, `Vanilla MC`, `Forest Emerald`, and `Amethyst Dusk`, with live color swatches in the theme dropdown and `TEXT_SHADOW` polarity handling.
- **Custom `10×10` Pixel-Art Icon Atlas (`ui_icons.png`)**: Replaced ASCII glyphs (`x`, `v`, `^`, `>`, `+`, `-`) with crisp 1:1 tinted pixel-art icons across step tabs, Pixel Edit tools (`Pan`, `Brush`, `Pick`, `Erase`), `Undo`/`Redo`/`Clear`, search/clear inputs, checkboxes, and navigation/export buttons.
- **Compact Layout & Client GameTest**: Added responsive compact-height guards (`427×240`) so panels never overflow, and wired `MapArtClientGameTest` (`runClientGameTest`) with automated theme/step verification.

## 1.0.1 — 2026-11-28

- **3D Branding & Transparent Banner**: Replaced placeholder icon with a custom Blockbench 3D `Map Art Included` icon (`512×512`) and added a transparent 3D title banner (`docs/banner.png`) in `README.md`.
- **Unified Mod ID & Title**: Standardized mod ID to `map_art_included` and display name to `Map Art Included` (`config/map_art_included.json`, `map_art_included/input/`, `map_art_included/exports/`).
- **Compatibility & Credits**: Lowered minimum Fabric Loader requirement to `>=0.18.0` for Modrinth App compatibility and added *Trailers Vision* (`CC-BY-4.0`) attribution.

## 1.0.0 — 2026-11-27

Initial public release of **Map Art Included** for Minecraft `26.3` (Fabric).

### Highlights
- **5-Step MapArt Editor** (`V` keybind & `/mapart` client command) with persistent session state.
- **Image & Schematic Gallery**: thumbnail scanner for `map_art_included/input/`, drag-and-drop support, and `.litematic` re-import from `schematics/`.
- **Framing & Cutouts**: `1x1` to `8x8` map grids, interactive crop/zoom/pan, Auto-Trim, and `Void (Air)` / `Glass` cutout backgrounds with PNG alpha preservation.
- **Palette & Version Compatibility**: 6 presets, `BlockCatalog` search with Delta E similarity ranking, `No Falling` / `No Liquid` filters, `TargetGameVersion` migration (`1.16.5`–`26.3`), configurable support & noob-line blocks, and staircase height capping.
- **Conversion & Pixel Editing**: `CIE76` / `CIEDE2000`, 6 dithering modes (`Floyd-Steinberg`, `Atkinson`, `Sierra Lite`, `Bayer 4x4`, `Bayer 8x8`, `None`), color adjustments, JPEG denoise, Before/After comparison, and brush/eyedropper/eraser with `Ctrl+Z` / `Ctrl+Y` undo/redo.
- **Multi-Format & Tiled ZIP Export**: `.litematic`, `.nbt`, `.png`, clipboard material list, and `1x1` tiled `.zip` packaging (`Independent y=0` and `Connected Height Sync Y`) with 3-coordinate filenames and `materials.txt`.
- **6 UI Themes & i18n**: `Dark Slate`, `Obsidian`, `Light Paper`, `Vanilla MC`, `Forest Emerald`, `Amethyst Dusk` persisted in `config/map_art_included.json`; full `en_us` and `ru_ru` translations.
