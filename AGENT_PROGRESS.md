# Agent Progress

- **Updated**: 2026-11-28 14:53
- **Branch / Head**: `26.3` (`fc61d2d` — `fix(meta): lower fabricloader minimum dependency to >=0.18.0`, verified at session start; workspace folder was later moved from `e:\vs-code-projects\mapart_in_game` to `e:\vs-code-projects\mine-mods\mapart_in_game`)
- **Working Tree**: Uncommitted local `AGENT_PROGRESS.md` + `docs/banner.png` (`286,747` B, copied before folder move); `git status` could not be re-run after move because shell CWD remained pointed at the old path
- **Verification**: No Java/build files modified in this cycle; last full build/test pass remains `.\gradlew.bat clean test build --no-daemon` at `fc61d2d` (`BUILD SUCCESSFUL in 32s`)

---

## Current State & Environment

- **MapArtIncluded** (`e:\vs-code-projects\mine-mods\mapart_in_game`): Minecraft `26.3`, Fabric Loader `>=0.18.0`, Fabric API `0.166.2+26.3`, Java `25`, `environment: "client"`, keybind `V` + `/mapart`, GitHub `https://github.com/DustGalaxy/MapArtIncluded`.
- **Blockbench MCP (`http://localhost:3000/bb-mcp`)**: Verified live with Blockbench `5.2.2` (`desktop`, `win32`), MCP plugin `1.10.1`, and `Minecraft Title Generator` `v1.10.5` (EULA accepted).
- **Global `fabric-mod-kit` (`v1.0.1`)**: Added `scripts/blockbench_title_logo.py` under `mod-logo-branding`.
- **Scratch Assets** (`C:\Users\Midnull\.gemini\antigravity\brain\b4e8021f-0932-4413-bbd7-9a28af7173ce\scratch\`): Holds `MapArtIncluded_Title.bbmodel`, `mapart_neon_native.png` (`2006×666`), `icon_ma_clean_stacked.png` (`512×512`), `render_individual_letters.py`, `compose_icon.py`, and extracted vanilla MC `26.3` textures in `mc_textures/`.

---

## Completed in This Cycle

- **Verified Blockbench MCP End-to-End**: Tested `create_project`, `set_mode`, `create_offscreen_view`, `set_camera_angle`, `capture_screenshot`, `risky_eval`, and dynamic tools (`place_cube`, `get_undo_stack`); cataloged all `18` fonts, `60` Minecraft Ten textures, `22` overlays, and `19` tileable groups in `Minecraft Title Generator`.
- **Created `blockbench_title_logo.py` (`C:\Users\Midnull\.gemini\config\plugins\fabric-mod-kit\skills\mod-logo-branding\scripts\blockbench_title_logo.py`)**: Automates two-row `Minecraft Title` logos via Blockbench MCP, supports split-color bottom wordmarks (`--split`), `Minecraft Title` camera preset (`[0, -170, -320]`, `fov: 45`), and native `2K` export from `Minecraft Title Render` (`--render-mode native`, `--render-only`).
- **Created Final `docs/banner.png` (`1600×800`)**: Exported `neon_glow` `MAPART` + cyan/blue `IN` + gold/orange `CLUDED` (`2006×666`) natively from `Minecraft Title Render` and composited it onto the strict `carto_slate` (`32/128px` chunk-grid) background.
- **Prototyped `512×512` Isometric `MA` Staircase Icon & Extracted Vanilla Textures**: Built open-air staircase `MA` prototype + artifact-free individually rendered stacked `I/N/C/L/U/D/E/D` letters (`scratch/icon_ma_clean_stacked.png`), and extracted vanilla `26.3` block & item-frame textures (`birch_planks.png`, `item_frame.png`, `magenta_concrete.png`, `gold_block.png`, `stone.png`, `blue_concrete.png`, `deepslate_tiles.png`, etc.) into `scratch/mc_textures/` for the final full-cube (`1:1:1`) pass.

---

## Key Files to Know

- `docs/banner.png` — final `1600×800` strict `carto_slate` banner with `neon_glow` `MAPART` + `IN|CLUDED`
- `src/main/resources/assets/mapartincluded/icon.png` — still holds the `453` B `"Mod ID"` placeholder pending the final `512×512` icon
- `C:\Users\Midnull\.gemini\config\plugins\fabric-mod-kit\skills\mod-logo-branding\scripts\blockbench_title_logo.py` — reusable Blockbench MCP title generator & native renderer
- `C:\Users\Midnull\.gemini\antigravity\brain\b4e8021f-0932-4413-bbd7-9a28af7173ce\scratch\mc_textures\` — extracted vanilla Minecraft `26.3` block & frame PNGs
- `C:\Users\Midnull\.gemini\antigravity\brain\b4e8021f-0932-4413-bbd7-9a28af7173ce\scratch\render_individual_letters.py` — renders individual stacked `I/N/C/L/U/D/E/D` letters & composites `512×512` icon

---

## Next Cycle Options

1. **(Recommended) Finish `icon.png` with true `1:1:1` vanilla MC blocks & Item Frame** — Open `e:\vs-code-projects\mine-mods\mapart_in_game` as the active workspace, rebuild the isometric `MA` staircase miniature in Blockbench using full `1:1:1` cubic blocks and vanilla textures from `scratch/mc_textures/` (e.g. `birch_planks`/`item_frame` frame + `magenta_concrete`/`gold_block`/`blue_concrete`/`stone`), composite with the clean stacked `I/N/C/L/U/D/E/D` letters, and save to `src/main/resources/assets/mapartincluded/icon.png`.
2. **Add `docs/banner.png` to `README.md` & rebuild/release `v1.0.0`** — Update `README.md`, run `.\gradlew.bat clean test build --no-daemon`, and upload `build/libs/mapartincluded-1.0.0.jar` to GitHub Releases.
3. **Add `.github/workflows/ci.yml` & `release.yml`** — Set up automated JDK 25 `test build` and tagged release publishing using `fabric-publishing`.

---

## Open Questions / Blockers

- **Workspace Path Changed**: Repo was moved to `e:\vs-code-projects\mine-mods\mapart_in_game`; open the new path as the active workspace in the next session so terminal commands target the moved folder.
- **GitHub Release binary upload**: Tag `v1.0.0` (`fc61d2d`) is pushed; `build/libs/mapartincluded-1.0.0.jar` still needs upload after any final `icon.png` / `README.md` update.

---

## Recent History (Last 3–5 Cycles)

### 2026-11-28 — `fabricloader >=0.18.0`, `uv` Rule, `fabric-mod-kit` & Blockbench MCP (`fc61d2d`)
- Lowered `"fabricloader"` to `>=0.18.0` for Modrinth App compatibility, added global `uv` rule to `GEMINI.md`, created `fabric-mod-kit` (`v1.0.1`), and configured `blockbench` MCP (`http://localhost:3000/bb-mcp`).

### 2026-11-27 — GitHub Repo Setup, Rebrand to `MapArtIncluded`, Keybind `V` (`c3952ab`, `f08a222`)
- Switched `origin` to `https://github.com/DustGalaxy/MapArtIncluded.git`, rebranded to `mapartincluded` (`MapArtIncluded`), changed keybind `M` → `V`, verified `clean test build`, and pushed `main`, `26.3`, and tag `v1.0.0`.

### 2026-11-27 — v1.0.0 Release Prep, UI Themes, Refactor, 83 Tests, 1x1 ZIP (`28e5ef3`)
- Added 6 UI themes + persistent config + Light Paper non-shadowed text; decomposed `MapArtEditorScreen`; added strategy/export registries (83/83 tests) and `1x1` ZIP tiling.
