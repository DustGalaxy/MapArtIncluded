package com.midnull.mapartingame.client.ui.panels;

import com.midnull.mapartingame.client.ui.EditorSessionState;
import com.midnull.mapartingame.client.ui.EditorSessionState.PaletteTab;
import com.midnull.mapartingame.client.ui.EditorSessionState.PickerTarget;
import com.midnull.mapartingame.client.ui.slate.SearchEditBox;
import com.midnull.mapartingame.client.ui.slate.SlateButton;
import com.midnull.mapartingame.client.ui.slate.SlateDropdown;
import com.midnull.mapartingame.client.ui.slate.SlateIcon;
import com.midnull.mapartingame.client.ui.slate.SlateScrollList;
import com.midnull.mapartingame.client.ui.slate.SlateTheme;
import com.midnull.mapartingame.convert.LabColor;
import com.midnull.mapartingame.palette.BlockCatalog;
import com.midnull.mapartingame.palette.BlockCatalog.CatalogEntry;
import com.midnull.mapartingame.palette.BlockCatalog.SimilarBlockMatch;
import com.midnull.mapartingame.palette.BlockPaletteEntry;
import com.midnull.mapartingame.palette.BlockPalettePreset;
import com.midnull.mapartingame.palette.BlockPalettePresets;
import com.midnull.mapartingame.palette.TargetGameVersion;
import com.midnull.mapartingame.schematic.StaircaseHeightLimit;
import com.midnull.mapartingame.schematic.SupportMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.MapColor;

/**
 * Step 3 panel: 61-color palette constructor, BlockCatalog search picker, and support/height settings.
 */
public final class PaletteStepPanel implements EditorStepPanel {
	private SlateScrollList<SimilarBlockMatch> blockPickerListWidget;

	@Override
	public void buildWidgets(EditorPanelHost host, int leftColX, int leftColY, int leftColW, int leftColH) {
		this.blockPickerListWidget = null;
		EditorSessionState session = host.session();
		int x = leftColX + 8;
		int y = leftColY + 24;
		int w = leftColW - 16;

		if (session.pickerTarget != PickerTarget.NONE) {
			buildBlockPickerSubpanel(host, leftColY, leftColH, x, y, w);
			return;
		}

		int tabW = (w - 4) / 2;
		host.addWidget(new SlateButton(
			x,
			y,
			tabW,
			18,
			Component.translatable("screen.map_art_included.palette.tab_colors", session.activePalette.size(), host.allVanillaColors().size()),
			button -> {
				session.paletteTab = PaletteTab.COLORS;
				host.rebuildWidgets();
			}
		).withSelected(session.paletteTab == PaletteTab.COLORS));

		host.addWidget(new SlateButton(
			x + tabW + 4,
			y,
			w - tabW - 4,
			18,
			Component.translatable("screen.map_art_included.palette.tab_supports"),
			button -> {
				session.paletteTab = PaletteTab.SUPPORTS;
				host.rebuildWidgets();
			}
		).withSelected(session.paletteTab == PaletteTab.SUPPORTS));

		if (session.paletteTab == PaletteTab.SUPPORTS) {
			buildSupportsSubpanel(host, x, y + 22, w);
			return;
		}

		int versionW = Math.min(86, Math.max(66, w / 3));
		int presetW = w - versionW - 4;
		host.addWidget(new SlateDropdown<>(
			x,
			y + 22,
			presetW,
			18,
			Arrays.asList(BlockPalettePreset.values()),
			session.selectedPreset,
			preset -> Component.translatable(
				"screen.map_art_included.editor.preset_button",
				Component.translatable(preset.getTranslationKey()),
				session.activePalette.size()
			),
			preset -> Component.translatable(preset.getTranslationKey()),
			preset -> {
				session.selectedPreset = preset;
				session.activePalette = BlockPalettePresets.get(preset, session.targetVersion);
				host.controller().rebuildConversion();
				host.syncTextures();
				host.rebuildWidgets();
			},
			host::toggleDropdown
		));

		host.addWidget(new SlateDropdown<>(
			x + presetW + 4,
			y + 22,
			versionW,
			18,
			Arrays.asList(TargetGameVersion.values()),
			session.targetVersion,
			ver -> Component.translatable("screen.map_art_included.palette.version_button", ver.id()),
			ver -> Component.literal(ver.id()),
			ver -> {
				host.controller().applyTargetVersion(ver);
				host.syncTextures();
				host.rebuildWidgets();
			},
			host::toggleDropdown
		).withTooltip(Component.translatable("screen.map_art_included.palette.version.tooltip")));

		int filterW = (w - 6) / 3;
		host.addWidget(new SlateButton(
			x,
			y + 44,
			filterW,
			18,
			Component.translatable("screen.map_art_included.palette.filter_no_falling"),
			button -> {
				host.controller().toggleExcludeFalling();
				host.syncTextures();
				host.rebuildWidgets();
			}
		).withSelected(session.excludeFallingInCatalog));

		host.addWidget(new SlateButton(
			x + filterW + 3,
			y + 44,
			filterW,
			18,
			Component.translatable("screen.map_art_included.palette.filter_no_liquid"),
			button -> {
				host.controller().toggleExcludeLiquid();
				host.syncTextures();
				host.rebuildWidgets();
			}
		).withSelected(session.excludeLiquidInCatalog));

		boolean allEnabled = session.activePalette.size() >= host.allVanillaColors().size();
		host.addWidget(new SlateButton(
			x + (filterW + 3) * 2,
			y + 44,
			w - (filterW + 3) * 2,
			18,
			Component.translatable(allEnabled ? "screen.map_art_included.palette.disable_all" : "screen.map_art_included.palette.enable_all"),
			button -> {
				host.controller().toggleAllPaletteColors(host.allVanillaColors());
				host.syncTextures();
				host.rebuildWidgets();
			}
		));

		int listY = y + 66;
		int listH = Math.max(48, leftColY + leftColH - 34 - listY);
		SlateScrollList<MapColor> colorList = new SlateScrollList<>(
			x,
			listY,
			w,
			listH,
			22,
			Component.empty(),
			(g, color, idx, rx, ry, rw, rh, hovered, selected) ->
				renderPaletteColorRow(host.font(), session, g, color, rx, ry, rw, rh, hovered),
			(color, idx) -> onPaletteColorRowClick(host, leftColX, color)
		);
		colorList.setItems(host.allVanillaColors());
		host.addWidget(colorList);
	}

	private static void renderPaletteColorRow(
		Font font,
		EditorSessionState session,
		GuiGraphicsExtractor graphics,
		MapColor color,
		int x,
		int y,
		int w,
		int h,
		boolean hovered
	) {
		Optional<BlockPaletteEntry> entryOpt = session.activePalette.getEntry(color);
		boolean enabled = entryOpt.isPresent();
		int bg = hovered ? SlateTheme.SURFACE_HOVER : (enabled ? SlateTheme.SURFACE_BG : SlateTheme.INPUT_BG);
		int border = hovered ? SlateTheme.BORDER_HOVER : SlateTheme.BORDER_SUBTLE;
		SlateTheme.drawCard(graphics, x, y, w, h, bg, border);

		int cbX = x + 4;
		int cbY = y + (h - 12) / 2;
		SlateTheme.drawCard(
			graphics,
			cbX,
			cbY,
			12,
			12,
			enabled ? SlateTheme.ACCENT_CYAN : SlateTheme.INPUT_BG,
			enabled ? SlateTheme.ACCENT_CYAN : SlateTheme.BORDER_SUBTLE
		);
		if (enabled) {
			SlateIcon.CHECK.drawCentered(graphics, cbX, cbY, 12, 12, SlateTheme.TEXT_ON_ACCENT);
		}

		int swatchX = cbX + 16;
		SlateTheme.drawMapColorSwatch(graphics, swatchX, y + 4, 15, h - 8, color, session.staircaseMode, !enabled);

		int labelX = swatchX + 19;
		if (enabled) {
			Block block = entryOpt.get().selectedBlock();
			ItemStack stack = new ItemStack(block);
			if (!stack.isEmpty()) {
				graphics.item(stack, labelX, y + (h - 16) / 2);
				labelX += 18;
			}
			int maxW = Math.max(12, x + w - labelX - 18);
			SlateTheme.drawText(graphics, font, SlateTheme.ellipsize(font, block.getName(), maxW), labelX, y + (h - 8) / 2, SlateTheme.TEXT_PRIMARY);
			SlateIcon.CHEVRON_RIGHT.draw(
				graphics,
				x + w - 13,
				y + (h - SlateIcon.ICON_SIZE) / 2,
				hovered ? SlateTheme.ACCENT_CYAN : SlateTheme.TEXT_MUTED
			);
		} else {
			int maxW = Math.max(12, x + w - labelX - 6);
			SlateTheme.drawText(
				graphics,
				font,
				SlateTheme.ellipsize(font, Component.translatable("screen.map_art_included.palette.color_off", color.id), maxW),
				labelX,
				y + (h - 8) / 2,
				SlateTheme.TEXT_DISABLED
			);
		}
	}

	private static void onPaletteColorRowClick(EditorPanelHost host, int leftColX, MapColor color) {
		int checkboxLimit = leftColX + 8 + 24;
		if (host.scaledMouseX() <= checkboxLimit) {
			if (host.controller().togglePaletteColor(color)) {
				host.syncTextures();
				host.rebuildWidgets();
			}
		} else {
			EditorSessionState session = host.session();
			session.editingMapColor = color;
			session.pickerTarget = PickerTarget.MAP_COLOR;
			session.blockSearchQuery = "";
			host.rebuildWidgets();
		}
	}

	private static void buildSupportsSubpanel(EditorPanelHost host, int x, int y, int w) {
		EditorSessionState session = host.session();
		int halfW = (w - 4) / 2;

		host.addWidget(new SlateButton(
			x,
			y,
			w,
			22,
			Component.translatable("screen.map_art_included.palette.support_block", session.supportBlock.getName()),
			b -> {
				session.pickerTarget = PickerTarget.SUPPORT_BLOCK;
				session.blockSearchQuery = "";
				host.rebuildWidgets();
			}
		).withIcon(new ItemStack(session.supportBlock)).withLeftAlignedText());

		host.addWidget(new SlateButton(
			x,
			y + 26,
			w,
			22,
			Component.translatable("screen.map_art_included.palette.noob_block", session.noobLineBlock.getName()),
			b -> {
				session.pickerTarget = PickerTarget.NOOB_LINE_BLOCK;
				session.blockSearchQuery = "";
				host.rebuildWidgets();
			}
		).withIcon(new ItemStack(session.noobLineBlock)).withLeftAlignedText());

		host.addWidget(new SlateDropdown<>(
			x,
			y + 52,
			halfW,
			20,
			Arrays.asList(SupportMode.values()),
			session.supportMode,
			mode -> Component.translatable("screen.map_art_included.editor.support_mode_button", Component.translatable(mode.getTranslationKey())),
			mode -> Component.translatable(mode.getTranslationKey()),
			mode -> {
				session.supportMode = mode;
				host.controller().rebuildVoxelGrid();
				host.syncTextures();
			},
			host::toggleDropdown
		));

		host.addWidget(new SlateButton(
			x + halfW + 4,
			y + 52,
			w - halfW - 4,
			20,
			noobLineLabel(session),
			button -> {
				session.includeNoobLine = !session.includeNoobLine;
				button.setSelected(session.includeNoobLine);
				button.setMessage(noobLineLabel(session));
				host.controller().rebuildVoxelGrid();
				host.syncTextures();
			}
		).withSelected(session.includeNoobLine));

		host.addWidget(new SlateDropdown<>(
			x,
			y + 76,
			halfW,
			20,
			Arrays.asList(StaircaseHeightLimit.values()),
			session.heightLimit,
			limit -> Component.translatable("screen.map_art_included.editor.height_limit_button", Component.translatable(limit.getTranslationKey())),
			limit -> Component.translatable(limit.getTranslationKey()),
			limit -> {
				session.heightLimit = limit;
				host.controller().rebuildVoxelGrid();
				host.syncTextures();
			},
			host::toggleDropdown
		));

		host.addWidget(new SlateButton(
			x + halfW + 4,
			y + 76,
			w - halfW - 4,
			20,
			host.flattenStripsLabel(),
			button -> {
				session.flattenSolidRuns = !session.flattenSolidRuns;
				button.setSelected(session.flattenSolidRuns);
				button.setMessage(host.flattenStripsLabel());
				host.controller().rebuildConversion();
				host.syncTextures();
			}
		).withSelected(session.flattenSolidRuns));
	}

	private void buildBlockPickerSubpanel(EditorPanelHost host, int leftColY, int leftColH, int x, int y, int w) {
		EditorSessionState session = host.session();
		Component title = switch (session.pickerTarget) {
			case MAP_COLOR -> Component.translatable(
				"screen.map_art_included.picker.color_title",
				session.editingMapColor != null ? session.editingMapColor.id : 0
			);
			case SUPPORT_BLOCK -> Component.translatable("screen.map_art_included.picker.support_title");
			case NOOB_LINE_BLOCK -> Component.translatable("screen.map_art_included.picker.noob_title");
			case NONE -> Component.empty();
		};

		host.addWidget(new SlateButton(
			x,
			y,
			64,
			18,
			Component.translatable("screen.map_art_included.nav.back"),
			b -> {
				session.pickerTarget = PickerTarget.NONE;
				host.rebuildWidgets();
			}
		).withUiIcon(SlateIcon.CHEVRON_LEFT));

		host.addWidget(new SlateButton(
			x + 68,
			y,
			w - 68,
			18,
			title,
			b -> {}
		).withSwatch(session.pickerTarget == PickerTarget.MAP_COLOR && session.editingMapColor != null
			? session.editingMapColor.calculateARGBColor(MapColor.Brightness.NORMAL)
			: null));

		SearchEditBox searchBox = new SearchEditBox(
			host.font(),
			x,
			y + 22,
			w,
			18,
			Component.translatable("screen.map_art_included.search_blocks_hint"),
			true
		);
		searchBox.setValue(session.blockSearchQuery);
		searchBox.setResponder(q -> {
			session.blockSearchQuery = q;
			refreshBlockPickerItems(session);
		});
		host.addWidget(searchBox);

		int listY = y + 44;
		int listH = Math.max(48, leftColY + leftColH - 34 - listY);
		this.blockPickerListWidget = new SlateScrollList<>(
			x,
			listY,
			w,
			listH,
			22,
			Component.empty(),
			(g, match, idx, rx, ry, rw, rh, hovered, selected) ->
				renderBlockPickerRow(host.font(), session, g, match, rx, ry, rw, rh, hovered),
			(match, idx) -> {
				host.controller().applyPickedBlock(match.entry());
				host.syncTextures();
				host.rebuildWidgets();
			}
		);
		host.addWidget(this.blockPickerListWidget);
		refreshBlockPickerItems(session);
	}

	private void refreshBlockPickerItems(EditorSessionState session) {
		if (this.blockPickerListWidget == null) {
			return;
		}
		String query = session.blockSearchQuery == null ? "" : session.blockSearchQuery.trim();
		if (query.isEmpty() && session.pickerTarget == PickerTarget.MAP_COLOR && session.editingMapColor != null) {
			List<SimilarBlockMatch> similar = BlockCatalog.findSimilarBlocks(
				session.editingMapColor,
				session.colorMetric,
				session.excludeFallingInCatalog,
				session.excludeLiquidInCatalog,
				session.targetVersion,
				80
			);
			this.blockPickerListWidget.setItems(similar);
		} else {
			boolean filterSupportSafe = session.pickerTarget != PickerTarget.MAP_COLOR;
			List<CatalogEntry> searched = BlockCatalog.search(
				query,
				filterSupportSafe || session.excludeFallingInCatalog,
				filterSupportSafe || session.excludeLiquidInCatalog,
				session.targetVersion
			);
			List<SimilarBlockMatch> wrapped = new ArrayList<>(Math.min(120, searched.size()));
			for (CatalogEntry entry : searched) {
				if (filterSupportSafe && entry.requiresSupport()) {
					continue;
				}
				boolean same = session.editingMapColor != null && entry.mapColor() == session.editingMapColor;
				double dE = (session.editingMapColor == null || same)
					? 0.0
					: Math.sqrt(
						LabColor.fromArgb(
							session.editingMapColor.calculateARGBColor(MapColor.Brightness.NORMAL)
						).distanceSquared(entry.normalLab(), session.colorMetric)
					);
				wrapped.add(new SimilarBlockMatch(entry, dE, same));
				if (wrapped.size() >= 120) {
					break;
				}
			}
			this.blockPickerListWidget.setItems(wrapped);
		}
	}

	private static void renderBlockPickerRow(
		Font font,
		EditorSessionState session,
		GuiGraphicsExtractor graphics,
		SimilarBlockMatch match,
		int x,
		int y,
		int w,
		int h,
		boolean hovered
	) {
		CatalogEntry entry = match.entry();
		int bg = hovered ? SlateTheme.SURFACE_HOVER : SlateTheme.SURFACE_BG;
		int border = hovered ? SlateTheme.ACCENT_CYAN : SlateTheme.BORDER_SUBTLE;
		SlateTheme.drawCard(graphics, x, y, w, h, bg, border);

		SlateTheme.drawMapColorSwatch(graphics, x + 4, y + 4, 15, h - 8, entry.mapColor(), session.staircaseMode, false);

		int textX = x + 23;
		ItemStack stack = new ItemStack(entry.block());
		if (!stack.isEmpty()) {
			graphics.item(stack, textX, y + (h - 16) / 2);
			textX += 18;
		}

		String badge = session.pickerTarget == PickerTarget.MAP_COLOR
			? (match.sameMapColor() ? "Exact" : String.format(Locale.ROOT, "dE %.1f", match.deltaE()))
			: "#" + entry.mapColor().id;
		int badgeW = font.width(badge);
		int badgeColor = match.sameMapColor() ? SlateTheme.ACCENT_CYAN : SlateTheme.TEXT_MUTED;
		SlateTheme.drawText(graphics, font, badge, x + w - badgeW - 6, y + (h - 8) / 2, badgeColor);

		int maxNameW = Math.max(12, w - (textX - x) - badgeW - 12);
		SlateTheme.drawText(graphics, font, SlateTheme.ellipsize(font, entry.block().getName(), maxNameW), textX, y + (h - 8) / 2, SlateTheme.TEXT_PRIMARY);
	}

	private static Component noobLineLabel(EditorSessionState session) {
		return Component.translatable(
			session.includeNoobLine
				? "screen.map_art_included.editor.noob_line_on"
				: "screen.map_art_included.editor.noob_line_off"
		);
	}
}
