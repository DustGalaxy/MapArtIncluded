package com.midnull.mapartingame.client.ui;

import com.midnull.mapartingame.MapArtInGameMod;
import com.midnull.mapartingame.client.ui.slate.EditorStep;
import com.midnull.mapartingame.client.ui.slate.SlateButton;
import com.midnull.mapartingame.client.ui.slate.SlateSlider;
import com.midnull.mapartingame.client.ui.slate.SlateTheme;
import com.midnull.mapartingame.client.ui.slate.StepBarWidget;
import com.midnull.mapartingame.convert.BackgroundFill;
import com.midnull.mapartingame.convert.ColorMetric;
import com.midnull.mapartingame.convert.ConversionOptions;
import com.midnull.mapartingame.convert.DitheringAlgorithm;
import com.midnull.mapartingame.convert.MapArtConversionResult;
import com.midnull.mapartingame.convert.MapArtConverter;
import com.midnull.mapartingame.convert.PixelEditLayer;
import com.midnull.mapartingame.convert.PixelImage;
import com.midnull.mapartingame.convert.ScaleMode;
import com.midnull.mapartingame.palette.BlockPalette;
import com.midnull.mapartingame.palette.BlockPaletteEntry;
import com.midnull.mapartingame.palette.BlockPalettePreset;
import com.midnull.mapartingame.palette.BlockPalettePresets;
import com.midnull.mapartingame.palette.MapColorPalette;
import com.midnull.mapartingame.schematic.LitematicExporter;
import com.midnull.mapartingame.schematic.LitematicImporter;
import com.midnull.mapartingame.schematic.MapArtVoxelGrid;
import com.midnull.mapartingame.schematic.PngMapExporter;
import com.midnull.mapartingame.schematic.StaircaseHeightLimit;
import com.midnull.mapartingame.schematic.SupportMode;
import com.midnull.mapartingame.schematic.VanillaStructureExporter;
import com.midnull.mapartingame.schematic.VoxelBuildOptions;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.MapColor;

/**
 * Main Modern Dark Slate 5-step editor screen for configuring, editing, and exporting MapArt schematics.
 */
public class MapArtEditorScreen extends Screen {
	private static final int MAX_MAP_GRID = 8;
	private static final int EMPTY_CELL_ARGB = 0xFF10141C;
	private static final Identifier PREVIEW_TEXTURE_ID = MapArtInGameMod.id("textures/gui/editor_preview.png");

	private final Screen parent;
	private final int totalVanillaColors;

	private EditorStep currentStep = EditorStep.GALLERY;
	private boolean showPalettePreview = false;

	// Framing & grid state
	private int mapsWide = 1;
	private int mapsHigh = 1;
	private ScaleMode scaleMode = ScaleMode.FIT_CONTAIN;
	private BackgroundFill backgroundFill = BackgroundFill.WHITE;
	private boolean autoTrim = false;
	private double zoom = 1.0;
	private double panX = 0.0;
	private double panY = 0.0;

	// Palette & support state
	private BlockPalettePreset selectedPreset = BlockPalettePreset.EVERYTHING;
	private BlockPalette activePalette = BlockPalettePresets.get(this.selectedPreset);
	private boolean includeNoobLine = true;
	private Block noobLineBlock = Blocks.COBBLESTONE;
	private Block supportBlock = Blocks.COBBLESTONE;
	private SupportMode supportMode = SupportMode.DEPENDENT_ONLY;
	private StaircaseHeightLimit heightLimit = StaircaseHeightLimit.H_320;

	// Processing & pixel edit state
	private boolean staircaseMode = true;
	private DitheringAlgorithm dithering = DitheringAlgorithm.FLOYD_STEINBERG;
	private double ditheringStrength = 1.0;
	private ColorMetric colorMetric = ColorMetric.CIE76;
	private double brightness = 0.0;
	private double contrast = 0.0;
	private double saturation = 0.0;
	private boolean denoiseJpeg = false;
	private boolean flattenSolidRuns = false;
	private PixelEditLayer editLayer = new PixelEditLayer(128, 128);

	// Data & preview state
	private PixelImage sourceImage = PixelImage.createSampleGradient(128, 128);
	private String sourceName = "sample_gradient";
	private int inputFolderIndex = -1;
	private MapArtConversionResult baseConversion;
	private MapArtConversionResult finalResult;
	private MapArtVoxelGrid voxelGrid;
	private DynamicTexture previewTexture;
	private Component statusMessage = Component.translatable("screen.mapart_in_game.editor.status_drop_hint");

	// Computed adaptive layout metrics
	private int panelLeft;
	private int panelTop;
	private int panelWidth;
	private int panelHeight;
	private int leftColX;
	private int leftColY;
	private int leftColW;
	private int leftColH;
	private int rightColX;
	private int rightColY;
	private int rightColW;
	private int rightColH;

	public MapArtEditorScreen(Screen parent) {
		super(Component.translatable("screen.mapart_in_game.editor.title"));
		this.parent = parent;
		this.totalVanillaColors = MapColorPalette.getAvailableColors().size();
	}

	@Override
	protected void init() {
		computeLayout();
		rebuildWidgetsForStep();
		if (this.finalResult == null || this.previewTexture == null) {
			rebuildConversion();
		}
	}

	private void computeLayout() {
		this.panelWidth = Math.max(Math.min(this.width - 12, 460), Math.min(820, (int) Math.round(this.width * 0.90)));
		this.panelHeight = Math.max(Math.min(this.height - 12, 240), Math.min(500, (int) Math.round(this.height * 0.90)));
		this.panelLeft = (this.width - this.panelWidth) / 2;
		this.panelTop = (this.height - this.panelHeight) / 2;

		int pad = 12;
		int bodyTop = this.panelTop + 56;
		int bodyBottom = this.panelTop + this.panelHeight - 36;
		int bodyW = this.panelWidth - pad * 2;
		int bodyH = Math.max(110, bodyBottom - bodyTop);

		this.leftColW = Math.max(185, (int) Math.round(bodyW * 0.47));
		this.leftColX = this.panelLeft + pad;
		this.leftColY = bodyTop;
		this.leftColH = bodyH;

		this.rightColX = this.leftColX + this.leftColW + 10;
		this.rightColY = bodyTop;
		this.rightColW = Math.max(140, bodyW - this.leftColW - 10);
		this.rightColH = bodyH;
	}

	private void rebuildWidgetsForStep() {
		clearWidgets();
		int pad = 12;

		// Top-right close button
		addRenderableWidget(new SlateButton(
			this.panelLeft + this.panelWidth - pad - 20,
			this.panelTop + 6,
			20,
			16,
			Component.literal("x"),
			button -> onClose()
		));

		// 5-step navigation Step-Bar
		addRenderableWidget(new StepBarWidget(
			this.panelLeft + pad,
			this.panelTop + 26,
			this.panelWidth - pad * 2,
			22,
			this.currentStep,
			this::selectStep
		));

		// Step-specific left-column controls
		switch (this.currentStep) {
			case GALLERY -> buildGalleryStepWidgets();
			case FRAMING -> buildFramingStepWidgets();
			case PALETTE -> buildPaletteStepWidgets();
			case PROCESS -> buildProcessStepWidgets();
			case EXPORT -> buildExportStepWidgets();
		}

		// Right preview toggle button
		addRenderableWidget(new SlateButton(
			this.rightColX + this.rightColW - 118,
			this.rightColY + 5,
			112,
			18,
			getViewToggleLabel(),
			button -> {
				this.showPalettePreview = !this.showPalettePreview;
				button.setMessage(getViewToggleLabel());
			}
		).withSelected(this.showPalettePreview));

		// Bottom navigation bar: Back | Status | Next / Export
		int bottomY = this.panelTop + this.panelHeight - 28;
		SlateButton backButton = new SlateButton(
			this.panelLeft + pad,
			bottomY,
			76,
			20,
			Component.translatable("screen.mapart_in_game.nav.back"),
			button -> selectStep(this.currentStep.previous())
		);
		backButton.active = this.currentStep.hasPrevious();
		addRenderableWidget(backButton);

		boolean isFinal = !this.currentStep.hasNext();
		Component nextLabel = isFinal
			? Component.translatable("screen.mapart_in_game.editor.export_litematic")
			: Component.translatable("screen.mapart_in_game.nav.next");
		addRenderableWidget(new SlateButton(
			this.panelLeft + this.panelWidth - pad - 96,
			bottomY,
			96,
			20,
			nextLabel,
			button -> {
				if (isFinal) {
					exportLitematic();
				} else {
					selectStep(this.currentStep.next());
				}
			}
		).withAccent(true));
	}

	private void selectStep(EditorStep step) {
		if (step == null || step == this.currentStep) {
			return;
		}
		this.currentStep = step;
		rebuildWidgetsForStep();
	}

	private void buildGalleryStepWidgets() {
		int x = this.leftColX + 8;
		int y = this.leftColY + 26;
		int w = this.leftColW - 16;
		int halfW = (w - 6) / 2;

		addRenderableWidget(new SlateButton(
			x,
			y,
			halfW,
			20,
			Component.translatable("screen.mapart_in_game.editor.cycle_image"),
			button -> cycleInputFolderImage()
		));
		addRenderableWidget(new SlateButton(
			x + halfW + 6,
			y,
			w - halfW - 6,
			20,
			Component.translatable("screen.mapart_in_game.editor.open_folder"),
			button -> openInputFolder()
		));
	}

	private void buildFramingStepWidgets() {
		int x = this.leftColX + 8;
		int y = this.leftColY + 26;
		int w = this.leftColW - 16;
		int halfW = (w - 6) / 2;

		addRenderableWidget(new SlateButton(
			x,
			y,
			halfW,
			20,
			getWidthLabel(),
			button -> {
				setMapGrid((this.mapsWide % MAX_MAP_GRID) + 1, this.mapsHigh);
				button.setMessage(getWidthLabel());
			}
		));
		addRenderableWidget(new SlateButton(
			x + halfW + 6,
			y,
			w - halfW - 6,
			20,
			getHeightLabel(),
			button -> {
				setMapGrid(this.mapsWide, (this.mapsHigh % MAX_MAP_GRID) + 1);
				button.setMessage(getHeightLabel());
			}
		));

		addRenderableWidget(new SlateButton(
			x,
			y + 24,
			halfW,
			20,
			getScaleLabel(),
			button -> {
				this.scaleMode = this.scaleMode.next();
				button.setMessage(getScaleLabel());
				rebuildConversion();
			}
		));
		addRenderableWidget(new SlateButton(
			x + halfW + 6,
			y + 24,
			w - halfW - 6,
			20,
			getBackgroundLabel(),
			button -> {
				this.backgroundFill = this.backgroundFill.next();
				button.setMessage(getBackgroundLabel());
				rebuildConversion();
			}
		));

		addRenderableWidget(new SlateButton(
			x,
			y + 48,
			halfW,
			20,
			getAutoTrimLabel(),
			button -> {
				this.autoTrim = !this.autoTrim;
				button.setSelected(this.autoTrim);
				button.setMessage(getAutoTrimLabel());
				rebuildConversion();
			}
		).withSelected(this.autoTrim));

		addRenderableWidget(new SlateButton(
			x + halfW + 6,
			y + 48,
			w - halfW - 6,
			20,
			Component.translatable("screen.mapart_in_game.editor.reset_crop"),
			button -> {
				this.zoom = 1.0;
				this.panX = 0.0;
				this.panY = 0.0;
				rebuildWidgetsForStep();
				rebuildConversion();
			}
		));

		addRenderableWidget(new SlateSlider(
			x,
			y + 72,
			w,
			24,
			Component.translatable("screen.mapart_in_game.editor.zoom"),
			1.0,
			8.0,
			0.1,
			this.zoom,
			val -> Component.literal(String.format(Locale.ROOT, "%.1fx", val)),
			val -> {
				this.zoom = val;
				rebuildConversion();
			}
		));
	}

	private void buildPaletteStepWidgets() {
		int x = this.leftColX + 8;
		int y = this.leftColY + 26;
		int w = this.leftColW - 16;
		int halfW = (w - 6) / 2;

		addRenderableWidget(new SlateButton(
			x,
			y,
			w,
			20,
			getPresetLabel(),
			button -> {
				this.selectedPreset = this.selectedPreset.next();
				this.activePalette = BlockPalettePresets.get(this.selectedPreset);
				button.setMessage(getPresetLabel());
				rebuildConversion();
			}
		));

		addRenderableWidget(new SlateButton(
			x,
			y + 24,
			w,
			20,
			getSupportModeLabel(),
			button -> {
				this.supportMode = this.supportMode.next();
				button.setMessage(getSupportModeLabel());
				rebuildVoxelGrid();
			}
		));

		addRenderableWidget(new SlateButton(
			x,
			y + 48,
			halfW,
			20,
			getNoobLineLabel(),
			button -> {
				this.includeNoobLine = !this.includeNoobLine;
				button.setSelected(this.includeNoobLine);
				button.setMessage(getNoobLineLabel());
				rebuildVoxelGrid();
			}
		).withSelected(this.includeNoobLine));

		int rightHalfX = x + halfW + 6;
		addRenderableWidget(new SlateButton(
			rightHalfX,
			y + 48,
			w - halfW - 6,
			20,
			getHeightLimitLabel(),
			button -> {
				this.heightLimit = this.heightLimit.next();
				button.setMessage(getHeightLimitLabel());
				rebuildVoxelGrid();
			}
		));

		addRenderableWidget(new SlateButton(
			x,
			y + 72,
			w,
			20,
			getFlattenStripsLabel(),
			button -> {
				this.flattenSolidRuns = !this.flattenSolidRuns;
				button.setSelected(this.flattenSolidRuns);
				button.setMessage(getFlattenStripsLabel());
				rebuildConversion();
			}
		).withSelected(this.flattenSolidRuns));
	}

	private void buildProcessStepWidgets() {
		int x = this.leftColX + 8;
		int y = this.leftColY + 26;
		int w = this.leftColW - 16;
		int halfW = (w - 6) / 2;

		addRenderableWidget(new SlateButton(
			x,
			y,
			halfW,
			20,
			getModeLabel(),
			button -> {
				this.staircaseMode = !this.staircaseMode;
				button.setMessage(getModeLabel());
				rebuildConversion();
			}
		));
		addRenderableWidget(new SlateButton(
			x + halfW + 6,
			y,
			w - halfW - 6,
			20,
			getDitheringLabel(),
			button -> {
				this.dithering = this.dithering.next();
				button.setMessage(getDitheringLabel());
				rebuildConversion();
			}
		));

		addRenderableWidget(new SlateButton(
			x,
			y + 24,
			halfW,
			20,
			getMetricLabel(),
			button -> {
				this.colorMetric = this.colorMetric.next();
				button.setMessage(getMetricLabel());
				rebuildConversion();
			}
		));
		addRenderableWidget(new SlateButton(
			x + halfW + 6,
			y + 24,
			w - halfW - 6,
			20,
			getDenoiseLabel(),
			button -> {
				this.denoiseJpeg = !this.denoiseJpeg;
				button.setSelected(this.denoiseJpeg);
				button.setMessage(getDenoiseLabel());
				rebuildConversion();
			}
		).withSelected(this.denoiseJpeg));

		int sliderStep = 26;
		addRenderableWidget(new SlateSlider(
			x,
			y + 48,
			w,
			24,
			Component.translatable("screen.mapart_in_game.editor.dither_strength"),
			0.0,
			1.0,
			0.05,
			this.ditheringStrength,
			val -> Component.literal(Math.round(val * 100.0) + "%"),
			val -> {
				this.ditheringStrength = val;
				rebuildConversion();
			}
		));

		if (this.leftColH >= 176) {
			addRenderableWidget(new SlateSlider(
				x,
				y + 48 + sliderStep,
				w,
				24,
				Component.translatable("screen.mapart_in_game.editor.brightness"),
				-1.0,
				1.0,
				0.05,
				this.brightness,
				MapArtEditorScreen::formatSignedPercent,
				val -> {
					this.brightness = val;
					rebuildConversion();
				}
			));
		}

		if (this.leftColH >= 204) {
			addRenderableWidget(new SlateSlider(
				x,
				y + 48 + sliderStep * 2,
				w,
				24,
				Component.translatable("screen.mapart_in_game.editor.contrast"),
				-1.0,
				1.0,
				0.05,
				this.contrast,
				MapArtEditorScreen::formatSignedPercent,
				val -> {
					this.contrast = val;
					rebuildConversion();
				}
			));
		}
	}

	private void buildExportStepWidgets() {
		int x = this.leftColX + 8;
		int y = this.leftColY + 26;
		int w = this.leftColW - 16;
		int halfW = (w - 6) / 2;

		addRenderableWidget(new SlateButton(
			x,
			y,
			w,
			20,
			Component.translatable("screen.mapart_in_game.editor.export_litematic"),
			button -> exportLitematic()
		).withAccent(true));

		addRenderableWidget(new SlateButton(
			x,
			y + 24,
			halfW,
			20,
			Component.translatable("screen.mapart_in_game.editor.export_nbt"),
			button -> exportVanillaNbt()
		));

		addRenderableWidget(new SlateButton(
			x + halfW + 6,
			y + 24,
			w - halfW - 6,
			20,
			Component.translatable("screen.mapart_in_game.editor.export_png"),
			button -> exportPng()
		));

		addRenderableWidget(new SlateButton(
			x,
			y + 52,
			halfW,
			20,
			getHeightLimitLabel(),
			button -> {
				this.heightLimit = this.heightLimit.next();
				button.setMessage(getHeightLimitLabel());
				rebuildVoxelGrid();
			}
		));

		addRenderableWidget(new SlateButton(
			x + halfW + 6,
			y + 52,
			w - halfW - 6,
			20,
			getFlattenStripsLabel(),
			button -> {
				this.flattenSolidRuns = !this.flattenSolidRuns;
				button.setSelected(this.flattenSolidRuns);
				button.setMessage(getFlattenStripsLabel());
				rebuildConversion();
			}
		).withSelected(this.flattenSolidRuns));
	}

	@Override
	public void onFilesDrop(List<Path> files) {
		for (Path file : files) {
			if (isSupportedImageFile(file)) {
				loadImageFile(file);
				return;
			}
			if (isLitematicFile(file)) {
				loadLitematicFile(file);
				return;
			}
		}
		this.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_unsupported_file");
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		// Outer Modern Dark Slate frame
		SlateTheme.drawCard(graphics, this.panelLeft, this.panelTop, this.panelWidth, this.panelHeight, SlateTheme.PANEL_BG, SlateTheme.BORDER_SUBTLE);
		graphics.text(this.font, this.title, this.panelLeft + 12, this.panelTop + 9, SlateTheme.TEXT_PRIMARY);

		// Left & Right workspace cards
		SlateTheme.drawCard(graphics, this.leftColX, this.leftColY, this.leftColW, this.leftColH, SlateTheme.SURFACE_BG, SlateTheme.BORDER_SUBTLE);
		SlateTheme.drawCard(graphics, this.rightColX, this.rightColY, this.rightColW, this.rightColH, SlateTheme.SURFACE_BG, SlateTheme.BORDER_SUBTLE);

		Component stepTitle = Component.translatable(this.currentStep.translationKey());
		graphics.text(
			this.font,
			SlateTheme.ellipsize(this.font, stepTitle, this.leftColW - 16),
			this.leftColX + 8,
			this.leftColY + 8,
			SlateTheme.ACCENT_CYAN
		);

		String trimmedSource = SlateTheme.ellipsize(this.font, this.sourceName, Math.max(40, this.rightColW - 134));
		graphics.text(this.font, trimmedSource, this.rightColX + 8, this.rightColY + 9, SlateTheme.TEXT_SECONDARY);

		renderStepInfo(graphics);
		renderRightPreview(graphics, mouseX, mouseY);

		// Bottom status line (safely ellipsized between Back and Next buttons)
		int statusX = this.panelLeft + 96;
		int statusMaxW = Math.max(20, this.panelWidth - 96 - 116);
		String statusLine = SlateTheme.ellipsize(this.font, this.statusMessage, statusMaxW);
		graphics.text(
			this.font,
			statusLine,
			statusX,
			this.panelTop + this.panelHeight - 22,
			SlateTheme.TEXT_MUTED
		);

		super.extractRenderState(graphics, mouseX, mouseY, delta);
	}

	private void renderStepInfo(GuiGraphicsExtractor graphics) {
		int x = this.leftColX + 8;
		int maxW = this.leftColW - 16;
		int bottomInfoY = this.leftColY + this.leftColH - 36;

		Component sourceText = Component.translatable(
			"screen.mapart_in_game.editor.source_info",
			SlateTheme.ellipsize(this.font, this.sourceName, Math.max(30, maxW - 70)),
			this.sourceImage.width(),
			this.sourceImage.height()
		);
		graphics.text(this.font, SlateTheme.ellipsize(this.font, sourceText, maxW), x, bottomInfoY, SlateTheme.TEXT_SECONDARY);

		if (this.finalResult != null) {
			Component resultText = Component.translatable(
				"screen.mapart_in_game.editor.result_info",
				this.finalResult.width(),
				this.finalResult.height(),
				this.finalResult.uniqueBlockCount(),
				this.activePalette.size(),
				this.totalVanillaColors
			);
			graphics.text(this.font, SlateTheme.ellipsize(this.font, resultText, maxW), x, bottomInfoY + 13, SlateTheme.TEXT_MUTED);
		}

		if (this.currentStep == EditorStep.EXPORT && this.voxelGrid != null) {
			Component dims = Component.translatable(
				"screen.mapart_in_game.editor.export_summary",
				this.voxelGrid.sizeX(),
				this.voxelGrid.sizeY(),
				this.voxelGrid.sizeZ(),
				this.voxelGrid.nonAirCount()
			);
			int color = this.voxelGrid.sizeY() > 320
				? SlateTheme.DANGER
				: (this.voxelGrid.sizeY() > 256 ? SlateTheme.WARNING : SlateTheme.SUCCESS);
			graphics.text(this.font, SlateTheme.ellipsize(this.font, dims, maxW), x, this.leftColY + 104, color);
		}
	}

	private void renderRightPreview(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		int pad = 8;
		int availW = Math.max(64, this.rightColW - pad * 2);
		int availH = Math.max(64, this.rightColH - 48);
		int boxSize = Math.min(availW, availH);
		int boxX = this.rightColX + (this.rightColW - boxSize) / 2;
		int boxY = this.rightColY + 28 + Math.max(0, (availH - boxSize) / 2);

		if (this.showPalettePreview) {
			renderPalettePreview(graphics, boxX, boxY, boxSize, mouseX, mouseY);
		} else {
			renderArtPreview(graphics, boxX, boxY, boxSize);
		}
	}

	private void renderArtPreview(GuiGraphicsExtractor graphics, int x, int y, int boxSize) {
		SlateTheme.drawCard(graphics, x, y, boxSize, boxSize, EMPTY_CELL_ARGB, SlateTheme.BORDER_SUBTLE);
		if (this.finalResult == null || this.previewTexture == null) {
			return;
		}

		int texW = this.finalResult.width();
		int texH = this.finalResult.height();
		double scale = Math.min((double) boxSize / texW, (double) boxSize / texH);
		int drawW = Math.max(1, (int) Math.round(texW * scale));
		int drawH = Math.max(1, (int) Math.round(texH * scale));
		int drawX = x + (boxSize - drawW) / 2;
		int drawY = y + (boxSize - drawH) / 2;

		graphics.blit(PREVIEW_TEXTURE_ID, drawX, drawY, drawX + drawW, drawY + drawH, 0.0F, 1.0F, 0.0F, 1.0F);
		graphics.outline(drawX, drawY, drawW, drawH, SlateTheme.BORDER_HOVER);
	}

	private void renderPalettePreview(GuiGraphicsExtractor graphics, int x, int y, int boxSize, int mouseX, int mouseY) {
		int cols = 8;
		int cellSize = Math.max(6, boxSize / cols);
		int gridSize = cellSize * cols;
		int gridX = x + (boxSize - gridSize) / 2;
		int gridY = y;
		graphics.outline(gridX - 1, gridY - 1, gridSize + 2, gridSize + 2, SlateTheme.BORDER_SUBTLE);

		MapColor.Brightness brightness = this.staircaseMode ? MapColor.Brightness.HIGH : MapColor.Brightness.NORMAL;
		int hoveredColorId = -1;
		BlockPaletteEntry hoveredEntry = null;

		for (int i = 0; i < MapColorPalette.MAX_MAP_COLOR_ID; i++) {
			int col = i % cols;
			int row = i / cols;
			int cx = gridX + col * cellSize;
			int cy = gridY + row * cellSize;

			int baseArgb = MapColorPalette.getARGB(i, brightness, EMPTY_CELL_ARGB);
			Optional<BlockPaletteEntry> entryOpt = this.activePalette.getEntry(i);

			if (baseArgb == EMPTY_CELL_ARGB) {
				graphics.fill(cx, cy, cx + cellSize, cy + cellSize, EMPTY_CELL_ARGB);
			} else if (entryOpt.isPresent()) {
				graphics.fill(cx, cy, cx + cellSize, cy + cellSize, baseArgb);
			} else {
				graphics.fill(cx, cy, cx + cellSize, cy + cellSize, dimArgb(baseArgb));
				if (cellSize >= 10) {
					int inset = Math.max(3, cellSize / 3);
					graphics.fill(cx + inset, cy + inset, cx + cellSize - inset, cy + cellSize - inset, EMPTY_CELL_ARGB);
				}
			}

			if (mouseX >= cx && mouseX < cx + cellSize && mouseY >= cy && mouseY < cy + cellSize) {
				hoveredColorId = i;
				hoveredEntry = entryOpt.orElse(null);
				graphics.outline(cx, cy, cellSize, cellSize, SlateTheme.ACCENT_CYAN);
			}
		}

		renderHoveredBlockInfo(graphics, this.rightColX + 8, this.rightColY + this.rightColH - 20, this.rightColW - 16, hoveredColorId, hoveredEntry, mouseX, mouseY);
	}

	private void renderHoveredBlockInfo(
		GuiGraphicsExtractor graphics,
		int x,
		int y,
		int maxW,
		int hoveredColorId,
		BlockPaletteEntry hoveredEntry,
		int mouseX,
		int mouseY
	) {
		if (hoveredEntry != null) {
			Block block = hoveredEntry.selectedBlock();
			ItemStack stack = new ItemStack(block);
			if (!stack.isEmpty()) {
				graphics.item(stack, x, y - 2);
			} else {
				int swatch = MapColorPalette.getARGB(hoveredColorId, MapColor.Brightness.NORMAL, EMPTY_CELL_ARGB);
				graphics.fill(x + 2, y + 2, x + 14, y + 14, swatch);
				graphics.outline(x + 2, y + 2, 12, 12, SlateTheme.BORDER_HOVER);
			}

			Component blockName = block.getName();
			String trimmedName = SlateTheme.ellipsize(this.font, blockName, Math.max(20, maxW - 22));
			graphics.text(this.font, trimmedName, x + 20, y + 2, SlateTheme.TEXT_PRIMARY);

			Identifier blockId = BuiltInRegistries.BLOCK.getKey(block);
			List<Component> tooltip = new ArrayList<>();
			tooltip.add(blockName.copy().withStyle(ChatFormatting.WHITE));
			tooltip.add(Component.literal(blockId + " • MapColor #" + hoveredColorId).withStyle(ChatFormatting.GRAY));
			int extraCount = hoveredEntry.availableBlocks().size() - 1;
			if (extraCount > 0) {
				tooltip.add(Component.translatable("screen.mapart_in_game.editor.tooltip_alternatives", extraCount)
					.withStyle(ChatFormatting.DARK_GRAY));
			}
			graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
			return;
		}

		if (hoveredColorId > 0 && MapColorPalette.getARGB(hoveredColorId, MapColor.Brightness.NORMAL, EMPTY_CELL_ARGB) != EMPTY_CELL_ARGB) {
			graphics.text(
				this.font,
				SlateTheme.ellipsize(this.font, Component.translatable("screen.mapart_in_game.editor.hover_excluded", hoveredColorId), maxW),
				x,
				y + 2,
				SlateTheme.TEXT_MUTED
			);
			graphics.setComponentTooltipForNextFrame(
				this.font,
				List.of(Component.translatable("screen.mapart_in_game.editor.tooltip_excluded", hoveredColorId).withStyle(ChatFormatting.GRAY)),
				mouseX,
				mouseY
			);
		} else {
			graphics.text(
				this.font,
				SlateTheme.ellipsize(this.font, Component.translatable("screen.mapart_in_game.editor.hover_hint"), maxW),
				x,
				y + 2,
				SlateTheme.TEXT_MUTED
			);
		}
	}

	private void setMapGrid(int newWide, int newHigh) {
		this.mapsWide = Math.max(1, Math.min(MAX_MAP_GRID, newWide));
		this.mapsHigh = Math.max(1, Math.min(MAX_MAP_GRID, newHigh));
		this.editLayer = this.editLayer.resized(this.mapsWide * 128, this.mapsHigh * 128);
		rebuildConversion();
	}

	private void rebuildConversion() {
		ConversionOptions options = ConversionOptions.builder(this.activePalette)
			.mapGrid(this.mapsWide, this.mapsHigh)
			.scaleMode(this.scaleMode)
			.backgroundFill(this.backgroundFill)
			.zoom(this.zoom)
			.pan(this.panX, this.panY)
			.autoTrim(this.autoTrim)
			.staircaseMode(this.staircaseMode)
			.dithering(this.dithering)
			.ditheringStrength(this.ditheringStrength)
			.colorMetric(this.colorMetric)
			.adjustments(this.brightness, this.contrast, this.saturation)
			.denoiseJpeg(this.denoiseJpeg)
			.flattenSolidRuns(this.flattenSolidRuns)
			.build();

		this.baseConversion = MapArtConverter.convert(this.sourceImage, options);
		if (this.editLayer.width() != this.baseConversion.width() || this.editLayer.height() != this.baseConversion.height()) {
			this.editLayer = this.editLayer.resized(this.baseConversion.width(), this.baseConversion.height());
		}
		this.finalResult = this.editLayer.applyTo(this.baseConversion);
		rebuildVoxelGrid();
	}

	private void rebuildVoxelGrid() {
		if (this.finalResult == null) {
			return;
		}
		VoxelBuildOptions voxelOptions = new VoxelBuildOptions(
			this.includeNoobLine,
			this.noobLineBlock,
			this.supportBlock,
			this.supportMode,
			this.heightLimit.maxBlocks()
		);
		this.voxelGrid = MapArtVoxelGrid.build(this.finalResult, voxelOptions);
		updatePreviewTexture(this.voxelGrid.effectiveConversion());
	}

	private void updatePreviewTexture(MapArtConversionResult result) {
		if (this.minecraft == null) {
			return;
		}

		int w = result.width();
		int h = result.height();
		boolean recreate = this.previewTexture == null
			|| this.previewTexture.getPixels() == null
			|| this.previewTexture.getPixels().getWidth() != w
			|| this.previewTexture.getPixels().getHeight() != h;

		if (recreate) {
			releasePreviewTexture();
			this.previewTexture = new DynamicTexture(() -> "mapart_in_game_preview", w, h, false);
			this.minecraft.getTextureManager().register(PREVIEW_TEXTURE_ID, this.previewTexture);
		}

		NativeImage pixels = this.previewTexture.getPixels();
		if (pixels != null) {
			for (int y = 0; y < h; y++) {
				for (int x = 0; x < w; x++) {
					pixels.setPixel(x, y, result.previewArgbAt(x, y));
				}
			}
			this.previewTexture.upload();
		}
	}

	private void releasePreviewTexture() {
		if (this.previewTexture != null) {
			if (this.minecraft != null) {
				this.minecraft.getTextureManager().release(PREVIEW_TEXTURE_ID);
			}
			this.previewTexture.close();
			this.previewTexture = null;
		}
	}

	private Path getInputFolderPath() {
		return this.minecraft.gameDirectory.toPath()
			.resolve(MapArtInGameMod.MOD_ID)
			.resolve("input");
	}

	private void openInputFolder() {
		Path dir = getInputFolderPath();
		try {
			Files.createDirectories(dir);
			String target = dir.toAbsolutePath().toString();
			switch (Util.getPlatform()) {
				case WINDOWS -> new ProcessBuilder("explorer.exe", target).start();
				case OSX -> new ProcessBuilder("open", target).start();
				default -> new ProcessBuilder("xdg-open", target).start();
			}
			this.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_folder_opened");
		} catch (IOException ex) {
			MapArtInGameMod.LOGGER.warn("Failed to open input folder {}", dir, ex);
			this.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_load_error", ex.getMessage());
		}
	}

	private void cycleInputFolderImage() {
		Path dir = getInputFolderPath();
		try {
			Files.createDirectories(dir);
			List<Path> images;
			try (Stream<Path> stream = Files.list(dir)) {
				images = stream
					.filter(Files::isRegularFile)
					.filter(MapArtEditorScreen::isSupportedImageFile)
					.sorted(Comparator.comparing(path -> path.getFileName().toString().toLowerCase(Locale.ROOT)))
					.toList();
			}
			if (images.isEmpty()) {
				this.inputFolderIndex = -1;
				this.sourceImage = PixelImage.createSampleGradient(128, 128);
				this.sourceName = "sample_gradient";
				rebuildConversion();
				this.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_no_images_in_folder");
				return;
			}
			this.inputFolderIndex = (this.inputFolderIndex + 1) % images.size();
			loadImageFile(images.get(this.inputFolderIndex));
		} catch (IOException ex) {
			MapArtInGameMod.LOGGER.warn("Failed to scan input folder {}", dir, ex);
			this.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_load_error", ex.getMessage());
		}
	}

	private void loadImageFile(Path file) {
		try {
			this.sourceImage = PixelImage.load(file);
			this.sourceName = file.getFileName().toString();
			this.editLayer.clearAll();
			this.showPalettePreview = false;
			rebuildConversion();
			this.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_loaded", this.sourceName);
		} catch (IOException ex) {
			MapArtInGameMod.LOGGER.warn("Failed to load image {}", file, ex);
			this.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_load_error", ex.getMessage());
		}
	}

	private void loadLitematicFile(Path file) {
		try {
			LitematicImporter.ImportedLitematic imported = LitematicImporter.read(file);
			this.sourceImage = imported.previewImage();
			this.sourceName = file.getFileName().toString();
			this.mapsWide = Math.max(1, Math.min(MAX_MAP_GRID, imported.mapsWide()));
			this.mapsHigh = Math.max(1, Math.min(MAX_MAP_GRID, imported.mapsHigh()));
			this.activePalette = imported.reconstructedPalette();
			this.staircaseMode = imported.staircaseMode();
			this.includeNoobLine = imported.hasNoobLine();
			this.scaleMode = ScaleMode.STRETCH;
			this.zoom = 1.0;
			this.panX = 0.0;
			this.panY = 0.0;
			this.editLayer = new PixelEditLayer(imported.conversionResult().width(), imported.conversionResult().height());
			this.baseConversion = imported.conversionResult();
			this.finalResult = imported.conversionResult();
			this.showPalettePreview = false;
			rebuildVoxelGrid();
			rebuildWidgetsForStep();
			this.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_loaded", this.sourceName);
		} catch (IOException ex) {
			MapArtInGameMod.LOGGER.warn("Failed to import litematic {}", file, ex);
			this.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_load_error", ex.getMessage());
		}
	}

	private String buildBaseExportName() {
		String baseName = stripExtension(this.sourceName).replaceAll("[^a-zA-Z0-9._-]", "_");
		if (baseName.isEmpty()) {
			baseName = "mapart";
		}
		String modeTag = this.staircaseMode ? "3d" : "2d";
		String timestamp = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss").format(LocalDateTime.now());
		return String.format("%s_%dx%d_%s_%s", baseName, this.mapsWide, this.mapsHigh, modeTag, timestamp);
	}

	private void exportLitematic() {
		if (this.finalResult == null || this.minecraft == null) {
			return;
		}
		String fileName = buildBaseExportName() + ".litematic";
		Path outputFile = this.minecraft.gameDirectory.toPath().resolve("schematics").resolve(fileName);
		String author = this.minecraft.getUser().getName();
		String schematicName = stripExtension(this.sourceName) + " (" + this.mapsWide + "x" + this.mapsHigh + ")";
		VoxelBuildOptions voxelOptions = new VoxelBuildOptions(
			this.includeNoobLine,
			this.noobLineBlock,
			this.supportBlock,
			this.supportMode,
			this.heightLimit.maxBlocks()
		);

		try {
			LitematicExporter.export(this.finalResult, voxelOptions, outputFile, schematicName, author, this.sourceName);
			this.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_exported", fileName);
		} catch (IOException ex) {
			MapArtInGameMod.LOGGER.warn("Failed to export litematic to {}", outputFile, ex);
			this.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_export_error", ex.getMessage());
		}
	}

	private void exportVanillaNbt() {
		if (this.voxelGrid == null || this.minecraft == null) {
			return;
		}
		String fileName = buildBaseExportName() + ".nbt";
		Path outputFile = this.minecraft.gameDirectory.toPath().resolve("schematics").resolve(fileName);
		try {
			VanillaStructureExporter.exportGrid(this.voxelGrid, outputFile);
			this.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_exported", fileName);
		} catch (IOException ex) {
			MapArtInGameMod.LOGGER.warn("Failed to export structure nbt to {}", outputFile, ex);
			this.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_export_error", ex.getMessage());
		}
	}

	private void exportPng() {
		if (this.finalResult == null || this.minecraft == null) {
			return;
		}
		MapArtConversionResult toExport = this.voxelGrid != null ? this.voxelGrid.effectiveConversion() : this.finalResult;
		String fileName = buildBaseExportName() + ".png";
		Path outputFile = this.minecraft.gameDirectory.toPath()
			.resolve(MapArtInGameMod.MOD_ID)
			.resolve("exports")
			.resolve(fileName);
		try {
			PngMapExporter.export(toExport, outputFile);
			this.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_exported_png", fileName);
		} catch (IOException ex) {
			MapArtInGameMod.LOGGER.warn("Failed to export png to {}", outputFile, ex);
			this.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_export_error", ex.getMessage());
		}
	}

	private static String stripExtension(String name) {
		int dot = name.lastIndexOf('.');
		return dot > 0 ? name.substring(0, dot) : name;
	}

	private static boolean isSupportedImageFile(Path path) {
		String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
		return name.endsWith(".png")
			|| name.endsWith(".jpg")
			|| name.endsWith(".jpeg")
			|| name.endsWith(".bmp")
			|| name.endsWith(".gif");
	}

	private static boolean isLitematicFile(Path path) {
		return path.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".litematic");
	}

	private static int dimArgb(int argb) {
		int a = (argb >>> 24) & 0xFF;
		int r = ((argb >>> 16) & 0xFF) / 3;
		int g = ((argb >>> 8) & 0xFF) / 3;
		int b = (argb & 0xFF) / 3;
		return (a << 24) | (r << 16) | (g << 8) | b;
	}

	private static Component formatSignedPercent(double val) {
		int pct = (int) Math.round(val * 100.0);
		return Component.literal((pct > 0 ? "+" : "") + pct + "%");
	}

	private Component getModeLabel() {
		String key = this.staircaseMode
			? "screen.mapart_in_game.editor.mode_staircase"
			: "screen.mapart_in_game.editor.mode_flat";
		return Component.translatable(key);
	}

	private Component getPresetLabel() {
		return Component.translatable(
			"screen.mapart_in_game.editor.preset_button",
			Component.translatable(this.selectedPreset.getTranslationKey()),
			this.activePalette.size()
		);
	}

	private Component getDitheringLabel() {
		return Component.translatable(
			"screen.mapart_in_game.editor.dithering_button",
			Component.translatable(this.dithering.getTranslationKey())
		);
	}

	private Component getMetricLabel() {
		return Component.translatable(
			"screen.mapart_in_game.editor.metric_button",
			Component.translatable(this.colorMetric.getTranslationKey())
		);
	}

	private Component getDenoiseLabel() {
		return Component.translatable(
			this.denoiseJpeg
				? "screen.mapart_in_game.editor.denoise_on"
				: "screen.mapart_in_game.editor.denoise_off"
		);
	}

	private Component getWidthLabel() {
		return Component.translatable("screen.mapart_in_game.editor.maps_wide", this.mapsWide);
	}

	private Component getHeightLabel() {
		return Component.translatable("screen.mapart_in_game.editor.maps_high", this.mapsHigh);
	}

	private Component getScaleLabel() {
		return Component.translatable(
			"screen.mapart_in_game.editor.scale_button",
			Component.translatable(this.scaleMode.getTranslationKey())
		);
	}

	private Component getBackgroundLabel() {
		return Component.translatable(
			"screen.mapart_in_game.editor.background_button",
			Component.translatable(this.backgroundFill.getTranslationKey())
		);
	}

	private Component getAutoTrimLabel() {
		return Component.translatable(
			this.autoTrim
				? "screen.mapart_in_game.editor.autotrim_on"
				: "screen.mapart_in_game.editor.autotrim_off"
		);
	}

	private Component getSupportModeLabel() {
		return Component.translatable(
			"screen.mapart_in_game.editor.support_mode_button",
			Component.translatable(this.supportMode.getTranslationKey())
		);
	}

	private Component getNoobLineLabel() {
		return Component.translatable(
			this.includeNoobLine
				? "screen.mapart_in_game.editor.noob_line_on"
				: "screen.mapart_in_game.editor.noob_line_off"
		);
	}

	private Component getHeightLimitLabel() {
		return Component.translatable(
			"screen.mapart_in_game.editor.height_limit_button",
			Component.translatable(this.heightLimit.getTranslationKey())
		);
	}

	private Component getFlattenStripsLabel() {
		return Component.translatable(
			this.flattenSolidRuns
				? "screen.mapart_in_game.editor.flatten_strips_on"
				: "screen.mapart_in_game.editor.flatten_strips_off"
		);
	}

	private Component getViewToggleLabel() {
		return Component.translatable(
			this.showPalettePreview
				? "screen.mapart_in_game.editor.view_palette"
				: "screen.mapart_in_game.editor.view_art"
		);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void removed() {
		releasePreviewTexture();
		super.removed();
	}

	@Override
	public void onClose() {
		this.minecraft.setScreenAndShow(this.parent);
	}
}
