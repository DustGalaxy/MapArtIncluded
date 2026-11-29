# Modrinth Page Data — Map Art Included

## 1. Project Settings & Version Metadata

- **Mod Name**: `Map Art Included`
- **Environments**: Client: `Required` | Server: `Unsupported`
- **Categories**: `Utility`, `Decoration` *(optional: `Management`)*
- **License**: `MIT`
- **External Links**:
  - **Source**: `https://github.com/DustGalaxy/MapArtIncluded`
  - **Issues**: `https://github.com/DustGalaxy/MapArtIncluded/issues`

### Version Upload (`1.0.2`)

- **Primary File**: `build/libs/map_art_included-1.0.2.jar` *(never `-sources.jar`)*
- **Channel**: `Release`
- **Version Number**: `1.0.2`
- **Mod Loaders**: `Fabric`
- **Game Versions**: `26.3`
- **Dependencies**:
  - `Fabric API` -> **Required** *(do NOT add `minecraft`, `fabricloader`, `java`, or `Litematica`)*

---

## 2. Summary (133 chars)

```text
Design, edit, and export map-art schematics (.litematic, .nbt, .png, 1x1 .zip) directly inside Minecraft with a 5-step visual editor.
```

---

## 3. Project Description (Copy-Paste to Modrinth)

````markdown
<p align="center">
  <img src="https://raw.githubusercontent.com/DustGalaxy/MapArtIncluded/26.3/docs/banner.png" alt="Map Art Included" width="760">
</p>

**Map Art Included** is a client-side Fabric mod that lets you design, customize, pixel-edit, and export Minecraft map-art schematics without ever leaving the game.

Press **`V`** (rebindable in Controls) or run **`/mapart`** to open the interactive 5-step editor.

---

## Features

### 5-Step Visual Editor
1. **Gallery** — Browse `PNG`, `JPG`, `BMP`, and `GIF` images with live thumbnails, drag-and-drop files straight onto the Minecraft window, open your input folder in one click, or re-import existing `.litematic` schematics.
2. **Size & Crop** — Build maps from `1×1` up to `8×8` (`1024×1024` px) with **Fit**, **Crop**, or **Stretch** scaling, interactive zoom & pan, **Auto-Trim**, and solid or cutout backgrounds (**White**, **Black**, **Gray**, **Empty (Air)**, **Glass**) with PNG transparency support.
3. **Palette & Supports** — Customize all 61 vanilla map colors using 6 quick presets (**Everything**, **Concrete**, **Wool**, **Terracotta**, **Carpets**, **Survival Safe**), search blocks by name or ID with color-similarity suggestions, filter out falling blocks or liquids, and match older server block lists by targeting any Minecraft version from **`1.16.5` to `26.3`**. Choose **Flat (2D)** or **Staircase (3D)** mode, set custom support and **Noob-Line** blocks, and cap staircase height (`64`–`320` or **No Limit**).
4. **Process & Pixel Edit** — Fine-tune results with perceptual color matching (**CIE76** / **CIEDE2000**), 6 dithering modes (**Floyd-Steinberg**, **Atkinson**, **Sierra Lite**, **Bayer 4×4**, **Bayer 8×8**, **None**), brightness/contrast/saturation sliders, JPEG denoise, and a live **Before/After** split view. Touch up any detail with the built-in pixel editor (**Pan**, **Brush**, **Pick**, **Erase**, `1×1` / `3×3` / `5×5` brush sizes, 3D shade selector, and `Ctrl+Z` / `Ctrl+Y` undo & redo).
5. **Export & 1×1 ZIP Tiling** — Export directly to **`.litematic`** (ready for Litematica), **`.nbt`** (Vanilla Structure), or **`.png`** map preview, copy complete material lists with stack and shulker box counts to your clipboard, or split multi-map art into `1×1` (`128×128`) tiles packed in a **`.zip`** archive with 3D tile coordinates and `materials.txt` (in either independent **Base: y=0** or connected-height **Sync Y** mode).

### Customization & Localization
- **7 Built-In UI Themes** — Switch anytime between **Dark Slate**, **Obsidian**, **Light Paper**, **Vanilla MC**, **Classic MC**, **Forest Emerald**, and **Amethyst Dusk** (saved automatically).
- **Languages & Unicode** — Full **English** and **Russian** translations included, with full Unicode/Cyrillic filename support.

---

## Compatibility & Requirements
- **100% Client-Side** — Works in Singleplayer and on Vanilla / Multiplayer servers without installing anything on the server.
- **Minecraft `26.3`** • **Fabric Loader `0.18.0+`** • **Fabric API** (required).

---

## Credits
- Promotional icon and 3D render textures use the **[Trailers Vision](https://modrinth.com/resourcepack/trailers-vision)** resource pack by **DiamondIsntHere** & **Roxtro**, licensed under **[CC-BY-4.0](https://creativecommons.org/licenses/by/4.0/)**.
````

---

## 4. Latest Release Changelog (`1.0.2`)

```markdown
### What's New
- Added the **Classic MC** light vanilla-grey UI theme, joining **Dark Slate**, **Obsidian**, **Light Paper**, **Vanilla MC**, **Forest Emerald**, and **Amethyst Dusk**.
- Added live color preview swatches directly inside the theme dropdown so you can preview each theme at a glance.

### Improvements & Fixes
- Replaced ASCII button symbols with crisp custom pixel-art icons across editor step tabs, Pixel Edit tools (**Pan**, **Brush**, **Pick**, **Erase**), **Undo**/**Redo**/**Clear**, search boxes, checkboxes, and export controls.
- Improved compact-window layout scaling so editor panels stay clean and never overflow on smaller Minecraft window sizes or higher GUI scales.

### Compatibility
- Built for **Fabric** on **Minecraft 26.3** (requires **Fabric API**).
- Full **English** and **Russian** translations included.
```

---

## 5. Gallery Screenshots & Captions (`docs/screenshots/`)

1. **`docs/screenshots/01-gallery-dark-slate.png`** *(Featured)*
   - **Title**: `In-Game Image & Schematic Gallery`
   - **Caption**: `Browse images with live thumbnails or import existing .litematic files directly inside Minecraft (Dark Slate theme).`

2. **`docs/screenshots/02-size-and-crop.png`**
   - **Title**: `Size, Crop & Map Grid Presets`
   - **Caption**: `Configure multi-map grids up to 8×8, choose Fit/Crop/Stretch scaling, Auto-Trim borders, and pick solid or Air/Glass cutout backgrounds.`

3. **`docs/screenshots/03-palette-light-paper.png`**
   - **Title**: `61-Color Palette & Version Filter`
   - **Caption**: `Customize every vanilla map color, filter out falling or liquid blocks, and target older Minecraft versions from 1.16.5 to 26.3 (Light Paper theme).`

4. **`docs/screenshots/04-process-before-after.png`**
   - **Title**: `Live Before/After Split & Dithering`
   - **Caption**: `Compare your source image side-by-side against the converted block preview while tuning dithering, color metric, brightness, and contrast.`

5. **`docs/screenshots/05-pixel-edit-classic-mc.png`**
   - **Title**: `Built-In Pixel Editor & Classic MC Theme`
   - **Caption**: `Zoom up to 16× and touch up individual blocks or 3D stair shades with Brush, Pick, Erase, and Ctrl+Z/Ctrl+Y undo (Classic MC theme).`

6. **`docs/screenshots/06-export-materials-zip.png`**
   - **Title**: `Export Schematics, 1×1 ZIP Tiles & Materials`
   - **Caption**: `Export to .litematic, .nbt, .png, or 1×1 tiled .zip archives and check exact block counts with stacks and shulker boxes.`

7. **`docs/screenshots/07-ui-themes-dropdown.png`**
   - **Title**: `7 Built-In UI Themes`
   - **Caption**: `Switch anytime between Dark Slate, Obsidian, Light Paper, Vanilla MC, Classic MC, Forest Emerald, and Amethyst Dusk with live color swatches.`
