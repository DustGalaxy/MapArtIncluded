package com.midnull.mapartingame.client.ui.panels;

import com.midnull.mapartingame.client.ui.EditorSessionState;
import com.midnull.mapartingame.client.ui.EditorSessionState.EditTool;
import com.midnull.mapartingame.client.ui.EditorSessionState.ProcessTab;
import com.midnull.mapartingame.client.ui.slate.SlateButton;
import com.midnull.mapartingame.client.ui.slate.SlateDropdown;
import com.midnull.mapartingame.client.ui.slate.SlateIcon;
import com.midnull.mapartingame.client.ui.slate.SlateScrollList;
import com.midnull.mapartingame.client.ui.slate.SlateSlider;
import com.midnull.mapartingame.client.ui.slate.SlateTheme;
import com.midnull.mapartingame.convert.ColorMetric;
import com.midnull.mapartingame.convert.DitheringAlgorithm;
import com.midnull.mapartingame.convert.PaletteShade;
import com.midnull.mapartingame.palette.BlockPaletteEntry;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.MapColor;

/**
 * Step 4 panel: image processing controls (dithering/metric/sliders) and pixel editor tools.
 */
public final class ProcessStepPanel implements EditorStepPanel {
	private record BrushPaletteOption(PaletteShade cutoutShade, BlockPaletteEntry entry) {
	}

	@Override
	public void buildWidgets(EditorPanelHost host, int leftColX, int leftColY, int leftColW, int leftColH) {
		EditorSessionState session = host.session();
		int x = leftColX + 8;
		int y = leftColY + 24;
		int w = leftColW - 16;
		int tabW = (w - 4) / 2;

		host.addWidget(new SlateButton(
			x,
			y,
			tabW,
			18,
			Component.translatable("screen.map_art_included.process.tab_adjust"),
			button -> {
				session.processTab = ProcessTab.ADJUST;
				host.rebuildWidgets();
			}
		).withSelected(session.processTab == ProcessTab.ADJUST));

		host.addWidget(new SlateButton(
			x + tabW + 4,
			y,
			w - tabW - 4,
			18,
			Component.translatable("screen.map_art_included.process.tab_pixels"),
			button -> {
				session.processTab = ProcessTab.PIXELS;
				session.compareBeforeAfter = false;
				host.rebuildWidgets();
			}
		).withSelected(session.processTab == ProcessTab.PIXELS));

		if (session.processTab == ProcessTab.PIXELS) {
			buildPixelEditorSubpanel(host, leftColY, leftColH, x, y + 22, w);
			return;
		}

		int halfW = (w - 4) / 2;
		int py = y + 22;

		host.addWidget(new SlateDropdown<>(
			x,
			py,
			halfW,
			18,
			List.of(Boolean.TRUE, Boolean.FALSE),
			session.staircaseMode,
			stair -> modeLabel(stair),
			stair -> Component.translatable(stair ? "screen.map_art_included.editor.mode.staircase" : "screen.map_art_included.editor.mode.flat"),
			stair -> {
				session.staircaseMode = stair;
				if (!stair && !session.brushShade.isMapTransparent()) {
					session.brushShade = PaletteShade.of(
						session.brushShade.mapColor(),
						MapColor.Brightness.NORMAL,
						session.brushShade.block()
					);
				}
				host.controller().syncAutoExportFileName();
				host.controller().rebuildConversion();
				host.syncTextures();
			},
			host::toggleDropdown
		));

		host.addWidget(new SlateDropdown<>(
			x + halfW + 4,
			py,
			w - halfW - 4,
			18,
			Arrays.asList(DitheringAlgorithm.values()),
			session.dithering,
			algo -> Component.translatable("screen.map_art_included.editor.dithering_button", Component.translatable(algo.getTranslationKey())),
			algo -> Component.translatable(algo.getTranslationKey()),
			algo -> {
				session.dithering = algo;
				host.controller().rebuildConversion();
				host.syncTextures();
			},
			host::toggleDropdown
		));

		host.addWidget(new SlateDropdown<>(
			x,
			py + 21,
			halfW,
			18,
			Arrays.asList(ColorMetric.values()),
			session.colorMetric,
			metric -> Component.translatable("screen.map_art_included.editor.metric_button", Component.translatable(metric.getTranslationKey())),
			metric -> Component.translatable(metric.getTranslationKey()),
			metric -> {
				session.colorMetric = metric;
				host.controller().rebuildConversion();
				host.syncTextures();
			},
			host::toggleDropdown
		));

		host.addWidget(new SlateButton(
			x + halfW + 4,
			py + 21,
			w - halfW - 4,
			18,
			denoiseLabel(session),
			button -> {
				session.denoiseJpeg = !session.denoiseJpeg;
				button.setSelected(session.denoiseJpeg);
				button.setMessage(denoiseLabel(session));
				host.controller().rebuildConversion();
				host.syncTextures();
			}
		).withSelected(session.denoiseJpeg));

		host.addWidget(new SlateButton(
			x,
			py + 42,
			halfW,
			18,
			host.flattenStripsLabel(),
			button -> {
				session.flattenSolidRuns = !session.flattenSolidRuns;
				button.setSelected(session.flattenSolidRuns);
				button.setMessage(host.flattenStripsLabel());
				host.controller().rebuildConversion();
				host.syncTextures();
			}
		).withSelected(session.flattenSolidRuns));

		host.addWidget(new SlateButton(
			x + halfW + 4,
			py + 42,
			w - halfW - 4,
			18,
			compareLabel(session),
			button -> {
				session.compareBeforeAfter = !session.compareBeforeAfter;
				button.setSelected(session.compareBeforeAfter);
				button.setMessage(compareLabel(session));
			}
		).withSelected(session.compareBeforeAfter)
			.withUiIcon(SlateIcon.COMPARE));

		int sliderY = py + 64;
		int maxSliderBottom = leftColY + leftColH - 34;

		host.addWidget(new SlateSlider(
			x,
			sliderY,
			w,
			22,
			Component.translatable("screen.map_art_included.editor.dither_strength"),
			0.0,
			1.0,
			0.05,
			session.ditheringStrength,
			val -> Component.literal(Math.round(val * 100.0) + "%"),
			val -> {
				session.ditheringStrength = val;
				host.controller().rebuildConversion();
				host.syncTextures();
			}
		));

		if (sliderY + 46 <= maxSliderBottom) {
			host.addWidget(new SlateSlider(
				x,
				sliderY + 24,
				w,
				22,
				Component.translatable("screen.map_art_included.editor.brightness"),
				-1.0,
				1.0,
				0.05,
				session.brightness,
				ProcessStepPanel::formatSignedPercent,
				val -> {
					session.brightness = val;
					host.controller().rebuildConversion();
					host.syncTextures();
				}
			));
		}

		if (sliderY + 70 <= maxSliderBottom) {
			host.addWidget(new SlateSlider(
				x,
				sliderY + 48,
				w,
				22,
				Component.translatable("screen.map_art_included.editor.contrast"),
				-1.0,
				1.0,
				0.05,
				session.contrast,
				ProcessStepPanel::formatSignedPercent,
				val -> {
					session.contrast = val;
					host.controller().rebuildConversion();
					host.syncTextures();
				}
			));
		}

		if (sliderY + 94 <= maxSliderBottom) {
			host.addWidget(new SlateSlider(
				x,
				sliderY + 72,
				w,
				22,
				Component.translatable("screen.map_art_included.editor.saturation"),
				-1.0,
				1.0,
				0.05,
				session.saturation,
				ProcessStepPanel::formatSignedPercent,
				val -> {
					session.saturation = val;
					host.controller().rebuildConversion();
					host.syncTextures();
				}
			));
		}
	}

	private void buildPixelEditorSubpanel(EditorPanelHost host, int leftColY, int leftColH, int x, int y, int w) {
		EditorSessionState session = host.session();
		EditTool[] tools = EditTool.values();
		int toolW = (w - 9) / 4;
		for (int i = 0; i < tools.length; i++) {
			EditTool tool = tools[i];
			host.addWidget(new SlateButton(
				x + i * (toolW + 3),
				y,
				i == tools.length - 1 ? (w - i * (toolW + 3)) : toolW,
				18,
				Component.translatable(tool.translationKey()),
				b -> {
					session.activeTool = tool;
					host.rebuildWidgets();
				}
			).withSelected(session.activeTool == tool)
				.withUiIcon(iconForTool(tool))
				.withTooltip(Component.translatable(tool.translationKey() + ".tooltip")));
		}

		int thirdW = (w - 6) / 3;
		host.addWidget(new SlateDropdown<>(
			x,
			y + 21,
			thirdW,
			18,
			List.of(0, 1, 2),
			session.brushRadius,
			radius -> Component.translatable("screen.map_art_included.editor.brush_size", radius * 2 + 1),
			radius -> Component.translatable("screen.map_art_included.editor.brush_size.option", radius * 2 + 1, radius * 2 + 1),
			radius -> session.brushRadius = radius,
			host::toggleDropdown
		).withTooltip(Component.translatable("screen.map_art_included.editor.brush_size.tooltip")));

		SlateDropdown<MapColor.Brightness> shadeDropdown = new SlateDropdown<>(
			x + thirdW + 3,
			y + 21,
			thirdW,
			18,
			List.of(MapColor.Brightness.LOW, MapColor.Brightness.NORMAL, MapColor.Brightness.HIGH),
			session.brushShade.brightness(),
			brightness -> Component.translatable("screen.map_art_included.editor.brush_shade", shadeShortLabel(brightness)),
			ProcessStepPanel::shadeShortLabel,
			nextB -> {
				if (session.staircaseMode && !session.brushShade.isMapTransparent()) {
					session.brushShade = PaletteShade.of(
						session.brushShade.mapColor(),
						nextB,
						session.brushShade.block()
					);
					host.rebuildWidgets();
				}
			},
			host::toggleDropdown
		).withTooltip(Component.translatable("screen.map_art_included.editor.brush_shade.tooltip"));
		shadeDropdown.active = session.staircaseMode && !session.brushShade.isMapTransparent();
		host.addWidget(shadeDropdown);

		host.addWidget(new SlateButton(
			x + (thirdW + 3) * 2,
			y + 21,
			w - (thirdW + 3) * 2,
			18,
			Component.translatable("screen.map_art_included.editor.preview_zoom_btn", String.format(Locale.ROOT, "%.1fx", session.previewZoom)),
			b -> {
				session.previewZoom = 1.0;
				session.previewPanX = 0.0;
				session.previewPanY = 0.0;
				b.setMessage(Component.translatable("screen.map_art_included.editor.preview_zoom_btn", "1.0x"));
			}
		).withTooltip(Component.translatable("screen.map_art_included.editor.preview_zoom_btn.tooltip")));

		SlateButton undoBtn = new SlateButton(
			x,
			y + 42,
			thirdW,
			18,
			Component.translatable("screen.map_art_included.editor.undo", session.editLayer.undoDepth()),
			b -> {
				if (host.controller().performUndo()) {
					host.syncTextures();
					host.rebuildWidgets();
				}
			}
		).withUiIcon(SlateIcon.UNDO)
			.withTooltip(Component.translatable("screen.map_art_included.editor.undo.tooltip"));
		undoBtn.active = session.editLayer.canUndo();
		host.addWidget(undoBtn);

		SlateButton redoBtn = new SlateButton(
			x + thirdW + 3,
			y + 42,
			thirdW,
			18,
			Component.translatable("screen.map_art_included.editor.redo", session.editLayer.redoDepth()),
			b -> {
				if (host.controller().performRedo()) {
					host.syncTextures();
					host.rebuildWidgets();
				}
			}
		).withUiIcon(SlateIcon.REDO)
			.withTooltip(Component.translatable("screen.map_art_included.editor.redo.tooltip"));
		redoBtn.active = session.editLayer.canRedo();
		host.addWidget(redoBtn);

		SlateButton clearBtn = new SlateButton(
			x + (thirdW + 3) * 2,
			y + 42,
			w - (thirdW + 3) * 2,
			18,
			Component.translatable("screen.map_art_included.editor.clear_edits", session.editLayer.overrideCount()),
			b -> {
				host.controller().clearAllEdits();
				host.syncTextures();
				host.rebuildWidgets();
			}
		).withUiIcon(SlateIcon.TRASH)
			.withTooltip(Component.translatable("screen.map_art_included.editor.clear_edits.tooltip"));
		clearBtn.active = session.editLayer.overrideCount() > 0;
		host.addWidget(clearBtn);

		Component activeBrushLabel;
		SlateButton activeBrushBtn;
		if (session.brushShade.isAir()) {
			activeBrushLabel = Component.translatable(
				"screen.map_art_included.editor.active_brush_simple",
				Component.translatable("screen.map_art_included.editor.empty_block")
			);
			activeBrushBtn = new SlateButton(x, y + 64, w, 20, activeBrushLabel, b -> {})
				.withCheckerboardIcon(true)
				.withLeftAlignedText();
		} else if (session.brushShade.isMapTransparent()) {
			activeBrushLabel = Component.translatable(
				"screen.map_art_included.editor.active_brush_simple",
				Component.translatable("screen.map_art_included.editor.glass_block")
			);
			activeBrushBtn = new SlateButton(x, y + 64, w, 20, activeBrushLabel, b -> {})
				.withIcon(new ItemStack(session.brushShade.block()))
				.withLeftAlignedText();
		} else {
			activeBrushLabel = Component.translatable(
				"screen.map_art_included.editor.active_brush",
				session.brushShade.block().getName(),
				shadeShortLabel(session.brushShade.brightness())
			);
			activeBrushBtn = new SlateButton(x, y + 64, w, 20, activeBrushLabel, b -> {})
				.withIcon(new ItemStack(session.brushShade.block()))
				.withSwatch(session.brushShade.argb())
				.withLeftAlignedText();
		}
		host.addWidget(activeBrushBtn);

		int listY = y + 88;
		int bottomReserve = leftColH >= 172 ? 34 : 6;
		int listH = leftColY + leftColH - bottomReserve - listY;
		if (listH >= 24) {
			SlateScrollList<BrushPaletteOption> brushPaletteListWidget = new SlateScrollList<>(
				x,
				listY,
				w,
				listH,
				22,
				Component.empty(),
				(g, option, idx, rx, ry, rw, rh, hovered, selected) ->
					renderBrushPaletteRow(host.font(), session, g, option, rx, ry, rw, rh, hovered),
				(option, idx) -> {
					if (option.cutoutShade() != null) {
						session.brushShade = option.cutoutShade();
					} else {
						BlockPaletteEntry entry = option.entry();
						MapColor.Brightness shadeB = session.staircaseMode
							? session.brushShade.brightness()
							: MapColor.Brightness.NORMAL;
						session.brushShade = PaletteShade.of(entry.mapColor(), shadeB, entry.selectedBlock());
					}
					if (session.activeTool == EditTool.PAN || session.activeTool == EditTool.ERASER) {
						session.activeTool = EditTool.BRUSH;
					}
					host.rebuildWidgets();
				}
			);
			List<BrushPaletteOption> brushOptions = new ArrayList<>();
			brushOptions.add(new BrushPaletteOption(PaletteShade.EMPTY, null));
			brushOptions.add(new BrushPaletteOption(PaletteShade.GLASS, null));
			for (BlockPaletteEntry entry : session.activePalette.getEntries()) {
				brushOptions.add(new BrushPaletteOption(null, entry));
			}
			brushPaletteListWidget.setItems(brushOptions);
			host.addWidget(brushPaletteListWidget);
		}
	}

	private static void renderBrushPaletteRow(
		Font font,
		EditorSessionState session,
		GuiGraphicsExtractor graphics,
		BrushPaletteOption option,
		int x,
		int y,
		int w,
		int h,
		boolean hovered
	) {
		if (option.cutoutShade() != null) {
			PaletteShade cutout = option.cutoutShade();
			boolean active = cutout.isAir()
				? session.brushShade.isAir()
				: (session.brushShade.isMapTransparent() && session.brushShade.block() == cutout.block());
			int bg = active ? SlateTheme.SURFACE_ACTIVE : (hovered ? SlateTheme.SURFACE_HOVER : SlateTheme.SURFACE_BG);
			int border = active ? SlateTheme.ACCENT_CYAN : (hovered ? SlateTheme.BORDER_HOVER : SlateTheme.BORDER_SUBTLE);
			SlateTheme.drawCard(graphics, x, y, w, h, bg, border);

			SlateTheme.drawCheckerboard(graphics, x + 4, y + 4, 15, h - 8, 3);
			graphics.outline(x + 4, y + 4, 15, h - 8, SlateTheme.BORDER_HOVER);

			int textX = x + 23;
			if (!cutout.isAir()) {
				ItemStack stack = new ItemStack(cutout.block());
				if (!stack.isEmpty()) {
					graphics.item(stack, textX, y + (h - 16) / 2);
					textX += 18;
				}
			}
			Component label = Component.translatable(
				cutout.isAir() ? "screen.map_art_included.editor.empty_block" : "screen.map_art_included.editor.glass_block"
			);
			int maxW = Math.max(12, w - (textX - x) - 8);
			SlateTheme.drawText(graphics, font, SlateTheme.ellipsize(font, label, maxW), textX, y + (h - 8) / 2, SlateTheme.TEXT_PRIMARY);
			return;
		}

		BlockPaletteEntry entry = option.entry();
		boolean active = !session.brushShade.isMapTransparent()
			&& entry.selectedBlock() == session.brushShade.block()
			&& entry.mapColor() == session.brushShade.mapColor();
		int bg = active ? SlateTheme.SURFACE_ACTIVE : (hovered ? SlateTheme.SURFACE_HOVER : SlateTheme.SURFACE_BG);
		int border = active ? SlateTheme.ACCENT_CYAN : (hovered ? SlateTheme.BORDER_HOVER : SlateTheme.BORDER_SUBTLE);
		SlateTheme.drawCard(graphics, x, y, w, h, bg, border);

		SlateTheme.drawMapColorSwatch(graphics, x + 4, y + 4, 15, h - 8, entry.mapColor(), session.staircaseMode, false);

		int textX = x + 23;
		ItemStack stack = new ItemStack(entry.selectedBlock());
		if (!stack.isEmpty()) {
			graphics.item(stack, textX, y + (h - 16) / 2);
			textX += 18;
		}
		int maxW = Math.max(12, w - (textX - x) - 8);
		SlateTheme.drawText(graphics, font, SlateTheme.ellipsize(font, entry.selectedBlock().getName(), maxW), textX, y + (h - 8) / 2, SlateTheme.TEXT_PRIMARY);
	}

	private static Component modeLabel(boolean staircase) {
		return Component.translatable(
			staircase
				? "screen.map_art_included.editor.mode_staircase"
				: "screen.map_art_included.editor.mode_flat"
		);
	}

	private static Component denoiseLabel(EditorSessionState session) {
		return Component.translatable(
			session.denoiseJpeg
				? "screen.map_art_included.editor.denoise_on"
				: "screen.map_art_included.editor.denoise_off"
		);
	}

	private static Component compareLabel(EditorSessionState session) {
		return Component.translatable(
			session.compareBeforeAfter
				? "screen.map_art_included.editor.compare_on"
				: "screen.map_art_included.editor.compare_off"
		);
	}

	private static Component shadeShortLabel(MapColor.Brightness brightness) {
		return Component.translatable("screen.map_art_included.editor.shade." + brightness.name().toLowerCase(Locale.ROOT));
	}

	private static Component formatSignedPercent(double val) {
		int pct = (int) Math.round(val * 100.0);
		return Component.literal((pct > 0 ? "+" : "") + pct + "%");
	}

	private static SlateIcon iconForTool(EditTool tool) {
		return switch (tool) {
			case PAN -> SlateIcon.TOOL_PAN;
			case BRUSH -> SlateIcon.TOOL_BRUSH;
			case EYEDROPPER -> SlateIcon.TOOL_EYEDROPPER;
			case ERASER -> SlateIcon.TOOL_ERASER;
		};
	}
}
