package com.midnull.mapartingame.client.ui.panels;

import com.midnull.mapartingame.client.ui.EditorSessionState;
import com.midnull.mapartingame.client.ui.slate.SearchEditBox;
import com.midnull.mapartingame.client.ui.slate.SlateButton;
import com.midnull.mapartingame.client.ui.slate.SlateDropdown;
import com.midnull.mapartingame.client.ui.slate.SlateIcon;
import com.midnull.mapartingame.client.ui.slate.SlateScrollList;
import com.midnull.mapartingame.client.ui.slate.SlateTheme;
import com.midnull.mapartingame.schematic.StaircaseHeightLimit;
import com.midnull.mapartingame.schematic.TileHeightMode;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/**
 * Step 5 panel: export filename, overwrite toggle, format actions, and material requirements list.
 */
public final class ExportStepPanel implements EditorStepPanel {
	private record MaterialRow(Block block, int count) {
	}

	private SlateScrollList<MaterialRow> materialListWidget;

	@Override
	public void buildWidgets(EditorPanelHost host, int leftColX, int leftColY, int leftColW, int leftColH) {
		this.materialListWidget = null;
		EditorSessionState session = host.session();
		int x = leftColX + 8;
		int y = leftColY + 24;
		int w = leftColW - 16;
		int halfW = (w - 4) / 2;

		SearchEditBox nameBox = new SearchEditBox(
			host.font(),
			x,
			y,
			w,
			18,
			Component.translatable("screen.map_art_included.export.filename_hint"),
			false
		);
		nameBox.setValue(session.exportFileName);
		nameBox.setResponder(val -> {
			session.exportFileName = val;
			session.customExportName = true;
		});
		nameBox.setOnSubmit(val -> {
			String cleaned = host.controller().applySubmittedExportName(val);
			if (!cleaned.equals(val)) {
				nameBox.setValue(cleaned);
			}
			host.setFocusedWidget(null);
		});
		host.addWidget(nameBox);

		SlateButton saveModeBtn = new SlateButton(
			x,
			y + 22,
			halfW,
			18,
			Component.translatable(
				session.overwriteExisting && session.loadedSchematicPath != null
					? "screen.map_art_included.export.mode_overwrite"
					: "screen.map_art_included.export.mode_new"
			),
			b -> {
				if (session.loadedSchematicPath != null) {
					session.overwriteExisting = !session.overwriteExisting;
					b.setSelected(session.overwriteExisting);
					b.setMessage(Component.translatable(
						session.overwriteExisting
							? "screen.map_art_included.export.mode_overwrite"
							: "screen.map_art_included.export.mode_new"
					));
				}
			}
		).withSelected(session.overwriteExisting && session.loadedSchematicPath != null);
		saveModeBtn.active = session.loadedSchematicPath != null;
		host.addWidget(saveModeBtn);

		host.addWidget(new SlateButton(
			x + halfW + 4,
			y + 22,
			w - halfW - 4,
			18,
			Component.translatable("screen.map_art_included.export.copy_materials"),
			b -> host.copyMaterialsToClipboard()
		).withUiIcon(SlateIcon.COPY));

		int thirdW = (w - 6) / 3;
		host.addWidget(new SlateButton(
			x,
			y + 44,
			thirdW,
			18,
			Component.literal(".litematic"),
			b -> host.exportFormat("litematic")
		).withAccent(true)
			.withUiIcon(SlateIcon.STEP_EXPORT));

		host.addWidget(new SlateButton(
			x + thirdW + 3,
			y + 44,
			thirdW,
			18,
			Component.literal(".nbt"),
			b -> host.exportFormat("nbt")
		));

		host.addWidget(new SlateButton(
			x + (thirdW + 3) * 2,
			y + 44,
			w - (thirdW + 3) * 2,
			18,
			Component.literal(".png"),
			b -> host.exportFormat("png")
		));

		int zipBtnW = Math.max(70, (int) Math.round(w * 0.42));
		int formatW = Math.max(46, (int) Math.round(w * 0.27));
		int modeW = Math.max(46, w - zipBtnW - formatW - 6);

		host.addWidget(new SlateButton(
			x,
			y + 66,
			zipBtnW,
			18,
			Component.translatable("screen.map_art_included.export.zip_tiles"),
			b -> host.exportTiledZip()
		).withUiIcon(SlateIcon.STEP_EXPORT)
			.withTooltip(Component.translatable("screen.map_art_included.export.zip_tiles.tooltip")));

		SlateButton tileModeBtn = new SlateButton(
			x + zipBtnW + formatW + 6,
			y + 66,
			modeW,
			18,
			Component.translatable(session.tileHeightMode.translationKey()),
			b -> {
				session.tileHeightMode = session.tileHeightMode.next();
				b.setMessage(Component.translatable(session.tileHeightMode.translationKey()));
			}
		).withTooltip(Component.translatable("screen.map_art_included.export.tile_height.tooltip"));
		tileModeBtn.active = !"png".equals(session.tileZipFormatId);

		host.addWidget(new SlateDropdown<>(
			x + zipBtnW + 3,
			y + 66,
			formatW,
			18,
			List.of("litematic", "nbt", "png"),
			session.tileZipFormatId,
			fmt -> Component.literal("." + fmt),
			fmt -> Component.literal("." + fmt),
			fmt -> {
				session.tileZipFormatId = fmt;
				tileModeBtn.active = !"png".equals(fmt);
			},
			host::toggleDropdown
		));
		host.addWidget(tileModeBtn);

		host.addWidget(new SlateDropdown<>(
			x,
			y + 88,
			halfW,
			18,
			Arrays.asList(StaircaseHeightLimit.values()),
			session.heightLimit,
			limit -> Component.translatable("screen.map_art_included.editor.height_limit_button", Component.translatable(limit.getTranslationKey())),
			limit -> Component.translatable(limit.getTranslationKey()),
			limit -> {
				session.heightLimit = limit;
				host.controller().rebuildVoxelGrid();
				host.syncTextures();
				refreshMaterialRows(session);
			},
			host::toggleDropdown
		));

		host.addWidget(new SlateButton(
			x + halfW + 4,
			y + 88,
			w - halfW - 4,
			18,
			host.flattenStripsLabel(),
			b -> {
				session.flattenSolidRuns = !session.flattenSolidRuns;
				b.setSelected(session.flattenSolidRuns);
				b.setMessage(host.flattenStripsLabel());
				host.controller().rebuildConversion();
				host.syncTextures();
				refreshMaterialRows(session);
			}
		).withSelected(session.flattenSolidRuns));

		int listY = y + 126;
		int listH = leftColY + leftColH - 34 - listY;
		if (listH >= 24) {
			this.materialListWidget = new SlateScrollList<>(
				x,
				listY,
				w,
				listH,
				20,
				Component.empty(),
				(g, row, idx, rx, ry, rw, rh, hovered, selected) ->
					renderMaterialRow(host.font(), g, row, rx, ry, rw, rh, hovered),
				(row, idx) -> {}
			);
			host.addWidget(this.materialListWidget);
			refreshMaterialRows(session);
		}
	}

	private void refreshMaterialRows(EditorSessionState session) {
		if (this.materialListWidget == null || session.voxelGrid == null) {
			return;
		}
		List<MaterialRow> rows = new ArrayList<>();
		for (Map.Entry<Block, Integer> entry : session.voxelGrid.materialCounts().entrySet()) {
			rows.add(new MaterialRow(entry.getKey(), entry.getValue()));
		}
		this.materialListWidget.setItems(rows);
	}

	private static void renderMaterialRow(
		Font font,
		GuiGraphicsExtractor graphics,
		MaterialRow row,
		int x,
		int y,
		int w,
		int h,
		boolean hovered
	) {
		SlateTheme.drawCard(graphics, x, y, w, h, hovered ? SlateTheme.SURFACE_HOVER : SlateTheme.SURFACE_BG, SlateTheme.BORDER_SUBTLE);

		int textX = x + 4;
		ItemStack stack = new ItemStack(row.block());
		if (!stack.isEmpty()) {
			graphics.item(stack, textX, y + (h - 16) / 2);
			textX += 18;
		}

		String countText = row.count() + " (" + EditorSessionState.formatStackSummary(row.count()) + ")";
		int countW = font.width(countText);
		SlateTheme.drawText(graphics, font, countText, x + w - countW - 6, y + (h - 8) / 2, SlateTheme.ACCENT_CYAN);

		int maxNameW = Math.max(12, w - (textX - x) - countW - 12);
		SlateTheme.drawText(graphics, font, SlateTheme.ellipsize(font, row.block().getName(), maxNameW), textX, y + (h - 8) / 2, SlateTheme.TEXT_PRIMARY);
	}
}
