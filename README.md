# MapArtIncluded

Client-side Minecraft Fabric mod (`26.3`) for designing, editing, and exporting map-art schematics directly inside the game without leaving Minecraft.

## Features

- **5-Step Visual Editor** (open with **`V`** key or `/mapart` command):
  1. **Gallery** — Browse images (`PNG`, `JPG`, `BMP`, `GIF`) from `mapartincluded/input/` with live thumbnails, drag-and-drop import, or re-import existing `.litematic` schematics from `schematics/`.
  2. **Size & Crop** — Grid presets up to `8x8` maps (`1024x1024` px), Fit / Crop / Stretch scaling, interactive zoom & pan, Auto-Trim, and solid or cutout backgrounds (`White`, `Black`, `Gray`, `Empty (Air)`, `Glass`).
  3. **Palette & Supports** — 61-color vanilla `MapColor` constructor with presets (`Everything`, `Concrete`, `Wool`, `Terracotta`, `Carpets`, `Survival Safe`), target Minecraft version filtering (`1.16.5`–`26.3`), dynamic `BlockCatalog` search with Delta E matching, configurable support blocks, `Noob-Line`, and staircase height limits (`64`–`320` / `No Limit`).
  4. **Process & Pixel Edit** — `CIE76` / `CIEDE2000` perceptual matching, 6 dithering modes (`Floyd-Steinberg`, `Atkinson`, `Sierra Lite`, `Bayer 4x4`, `Bayer 8x8`, `None`), brightness/contrast/saturation/JPEG denoise, Before/After split view, and a pixel editor (`Pan`, `Brush`, `Eyedropper`, `Eraser`, `1x1`/`3x3`/`5x5`, `Ctrl+Z` / `Ctrl+Y`).
  5. **Export & 1x1 ZIP Tiling** — Export `.litematic` (Litematica), `.nbt` (Vanilla Structure), or `.png` (Map preview), copy material lists with stack/shulker counts, or split multi-map art into `1x1` (`128x128`) tiles packed into a `.zip` with 3D coordinates (`<name>_row<R>_col<C>_x<X>_y<Y>_z<Z>.<ext>`) and `materials.txt` (in either independent `y=0` or connected-height `Sync Y` mode).
- **6 Live UI Themes** — `Dark Slate`, `Obsidian`, `Light Paper`, `Vanilla MC`, `Forest Emerald`, and `Amethyst Dusk`, saved automatically to `config/mapartincluded.json`.
- **Localization** — Full English (`en_us`) and Russian (`ru_ru`) translations, plus full Unicode/Cyrillic filename support.

## Requirements

- Minecraft `26.3`
- Fabric Loader `>= 0.20.1`
- Fabric API
- Java `>= 25`

## Build & Test

```powershell
.\gradlew.bat test build
```

Built JARs are written to `build/libs/mapartincluded-1.0.0.jar`.

## License

[MIT](LICENSE)
