package com.midnull.mapartingame.client.ui;

import com.midnull.mapartingame.MapArtInGameMod;
import com.midnull.mapartingame.client.ui.EditorSessionState.EditTool;
import com.midnull.mapartingame.client.ui.EditorSessionState.GalleryTab;
import com.midnull.mapartingame.client.ui.EditorSessionState.PaletteTab;
import com.midnull.mapartingame.client.ui.EditorSessionState.PickerTarget;
import com.midnull.mapartingame.client.ui.EditorSessionState.ProcessTab;
import com.midnull.mapartingame.client.ui.GalleryFileScanner.InputImageEntry;
import com.midnull.mapartingame.client.ui.GalleryFileScanner.SchematicFileEntry;
import com.midnull.mapartingame.client.ui.slate.EditorStep;
import com.midnull.mapartingame.client.ui.slate.SearchEditBox;
import com.midnull.mapartingame.client.ui.slate.SlateButton;
import com.midnull.mapartingame.client.ui.slate.SlateDropdown;
import com.midnull.mapartingame.client.ui.slate.SlateScrollList;
import com.midnull.mapartingame.client.ui.slate.SlateSlider;
import com.midnull.mapartingame.client.ui.slate.SlateTheme;
import com.midnull.mapartingame.client.ui.slate.StepBarWidget;
import com.midnull.mapartingame.convert.BackgroundFill;
import com.midnull.mapartingame.convert.ColorMetric;
import com.midnull.mapartingame.convert.ConversionOptions;
import com.midnull.mapartingame.convert.DitheringAlgorithm;
import com.midnull.mapartingame.convert.MapArtConversionResult;
import com.midnull.mapartingame.convert.MapArtConverter;
import com.midnull.mapartingame.convert.PaletteShade;
import com.midnull.mapartingame.convert.PixelEditLayer;
import com.midnull.mapartingame.convert.PixelImage;
import com.midnull.mapartingame.convert.ScaleMode;
import com.midnull.mapartingame.palette.BlockCatalog;
import com.midnull.mapartingame.palette.BlockCatalog.CatalogEntry;
import com.midnull.mapartingame.palette.BlockCatalog.SimilarBlockMatch;
import com.midnull.mapartingame.palette.BlockPalette;
import com.midnull.mapartingame.palette.BlockPaletteEntry;
import com.midnull.mapartingame.palette.BlockPalettePreset;
import com.midnull.mapartingame.palette.BlockPalettePresets;
import com.midnull.mapartingame.palette.MapColorPalette;
import com.midnull.mapartingame.palette.TargetGameVersion;
import com.midnull.mapartingame.schematic.LitematicExporter;
import com.midnull.mapartingame.schematic.LitematicImporter;
import com.midnull.mapartingame.schematic.MapArtVoxelGrid;
import com.midnull.mapartingame.schematic.PngMapExporter;
import com.midnull.mapartingame.schematic.StaircaseHeightLimit;
import com.midnull.mapartingame.schematic.SupportMode;
import com.midnull.mapartingame.schematic.VanillaStructureExporter;
import com.midnull.mapartingame.schematic.VoxelBuildOptions;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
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
 * Modern Dark Slate 5-step MapArt editor screen with persistent session state, galleries,
 * interactive crop/pixel editing, dynamic BlockCatalog search, and multi-format export.
 */
public class MapArtEditorScreen extends Screen {
	private static final int MAX_MAP_GRID = 8;
	private static final int EMPTY_CELL_ARGB = 0xFF10141C;
	private static final Identifier PREVIEW_TEXTURE_ID = MapArtInGameMod.id("textures/gui/editor_preview.png");
	private static final Identifier BEFORE_TEXTURE_ID = MapArtInGameMod.id("textures/gui/editor_before.png");

	private record MaterialRow(Block block, int count) {
	}

	private record BrushPaletteOption(PaletteShade cutoutShade, BlockPaletteEntry entry) {
	}

	private record PreviewBox(int boxX, int boxY, int boxSize, int drawX, int drawY, int drawW, int drawH, float u0, float u1, float v0, float v1) {
		boolean containsDraw(double mx, double my) {
			return mx >= this.drawX && mx < this.drawX + this.drawW && my >= this.drawY && my < this.drawY + this.drawH;
		}
	}

	private final Screen parent;
	private final EditorSessionState session = EditorSessionState.getInstance();
	private final GalleryFileScanner scanner = new GalleryFileScanner();
	private final List<MapColor> allVanillaColors = MapColorPalette.getAvailableColors();

	private DynamicTexture previewTexture;
	private DynamicTexture beforeTexture;

	// Dynamic list caches for active step
	private List<InputImageEntry> cachedImages = List.of();
	private List<SchematicFileEntry> cachedSchematics = List.of();
	private SlateScrollList<InputImageEntry> imageListWidget;
	private SlateScrollList<SchematicFileEntry> schematicListWidget;
	private SlateScrollList<MapColor> paletteColorListWidget;
	private SlateScrollList<SimilarBlockMatch> blockPickerListWidget;
	private SlateScrollList<BrushPaletteOption> brushPaletteListWidget;
	private SlateScrollList<MaterialRow> materialListWidget;
	private SlateSlider framingZoomSlider;
	private SlateDropdown<?> activeDropdown;

	// Interactive preview drag state
	private boolean draggingPreview;
	private boolean middlePanningPreview;
	private boolean paintingStroke;
	private int hoveredArtPixelX = -1;
	private int hoveredArtPixelY = -1;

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
	}

	@Override
	protected void init() {
		computeLayout();
		if (this.session.finalResult == null) {
			rebuildConversion();
		} else {
			syncPreviewTextures();
		}
		rebuildWidgetsForStep();
	}

	private void computeLayout() {
		this.panelWidth = Math.max(Math.min(this.width - 12, 460), Math.min(820, (int) Math.round(this.width * 0.90)));
		this.panelHeight = Math.max(Math.min(this.height - 12, 240), Math.min(500, (int) Math.round(this.height * 0.90)));
		this.panelLeft = (this.width - this.panelWidth) / 2;
		this.panelTop = (this.height - this.panelHeight) / 2;

		int pad = 12;
		int bodyTop = this.panelTop + 54;
		int bodyBottom = this.panelTop + this.panelHeight - 34;
		int bodyW = this.panelWidth - pad * 2;
		int bodyH = Math.max(110, bodyBottom - bodyTop);

		this.leftColW = Math.max(195, (int) Math.round(bodyW * 0.48));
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
		closeActiveDropdown();
		this.imageListWidget = null;
		this.schematicListWidget = null;
		this.paletteColorListWidget = null;
		this.blockPickerListWidget = null;
		this.brushPaletteListWidget = null;
		this.materialListWidget = null;
		this.framingZoomSlider = null;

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
			this.session.currentStep,
			this::selectStep
		));

		switch (this.session.currentStep) {
			case GALLERY -> buildGalleryStepWidgets();
			case FRAMING -> buildFramingStepWidgets();
			case PALETTE -> buildPaletteStepWidgets();
			case PROCESS -> buildProcessStepWidgets();
			case EXPORT -> buildExportStepWidgets();
		}

		// Right preview toggle button
		addRenderableWidget(new SlateButton(
			this.rightColX + this.rightColW - 114,
			this.rightColY + 5,
			108,
			18,
			getViewToggleLabel(),
			button -> {
				this.session.showPalettePreview = !this.session.showPalettePreview;
				button.setSelected(this.session.showPalettePreview);
				button.setMessage(getViewToggleLabel());
			}
		).withSelected(this.session.showPalettePreview));

		// Bottom navigation bar: Back | Reset | Status | Next / Export
		int bottomY = this.panelTop + this.panelHeight - 26;
		SlateButton backButton = new SlateButton(
			this.panelLeft + pad,
			bottomY,
			64,
			20,
			Component.translatable("screen.mapart_in_game.nav.back"),
			button -> selectStep(this.session.currentStep.previous())
		);
		backButton.active = this.session.currentStep.hasPrevious();
		addRenderableWidget(backButton);

		addRenderableWidget(new SlateButton(
			this.panelLeft + pad + 68,
			bottomY,
			68,
			20,
			Component.translatable("screen.mapart_in_game.nav.reset"),
			button -> resetSession()
		));

		boolean isFinal = !this.session.currentStep.hasNext();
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
					selectStep(this.session.currentStep.next());
				}
			}
		).withAccent(true));
	}

	private void selectStep(EditorStep step) {
		if (step == null || step == this.session.currentStep) {
			return;
		}
		this.session.currentStep = step;
		this.session.pickerTarget = PickerTarget.NONE;
		rebuildWidgetsForStep();
	}

	private void resetSession() {
		this.session.reset();
		rebuildConversion();
		rebuildWidgetsForStep();
	}

	private void toggleDropdown(SlateDropdown<?> dropdown) {
		if (this.activeDropdown == dropdown && dropdown.isOpen()) {
			dropdown.close();
			this.activeDropdown = null;
			return;
		}
		closeActiveDropdown();
		dropdown.setOpen(true);
		this.activeDropdown = dropdown;
	}

	private void closeActiveDropdown() {
		if (this.activeDropdown != null) {
			this.activeDropdown.close();
			this.activeDropdown = null;
		}
	}

	// =========================================================================
	// STEP 1: Gallery (input/ thumbnails + schematics/ .litematic browser)
	// =========================================================================

	private void buildGalleryStepWidgets() {
		int x = this.leftColX + 8;
		int y = this.leftColY + 24;
		int w = this.leftColW - 16;
		int tabW = (w - 64) / 2;

		addRenderableWidget(new SlateButton(
			x,
			y,
			tabW,
			18,
			Component.translatable("screen.mapart_in_game.gallery.tab_images"),
			button -> {
				this.session.galleryTab = GalleryTab.IMAGES;
				rebuildWidgetsForStep();
			}
		).withSelected(this.session.galleryTab == GalleryTab.IMAGES));

		addRenderableWidget(new SlateButton(
			x + tabW + 4,
			y,
			tabW,
			18,
			Component.translatable("screen.mapart_in_game.gallery.tab_schematics"),
			button -> {
				this.session.galleryTab = GalleryTab.SCHEMATICS;
				rebuildWidgetsForStep();
			}
		).withSelected(this.session.galleryTab == GalleryTab.SCHEMATICS));

		addRenderableWidget(new SlateButton(
			x + w - 56,
			y,
			56,
			18,
			Component.translatable("screen.mapart_in_game.editor.open_folder"),
			button -> openActiveGalleryFolder()
		));

		SearchEditBox searchBox = new SearchEditBox(
			this.font,
			x,
			y + 22,
			w,
			18,
			Component.translatable("screen.mapart_in_game.search_hint"),
			true
		);
		searchBox.setValue(this.session.gallerySearchQuery);
		searchBox.setResponder(query -> {
			this.session.gallerySearchQuery = query;
			refreshGalleryListItems();
		});
		addRenderableWidget(searchBox);

		int listY = y + 44;
		int listH = Math.max(48, this.leftColY + this.leftColH - 34 - listY);

		if (this.session.galleryTab == GalleryTab.IMAGES) {
			this.cachedImages = this.scanner.scanImages(this.minecraft, getInputFolderPath());
			this.imageListWidget = new SlateScrollList<>(
				x,
				listY,
				w,
				listH,
				44,
				Component.empty(),
				this::renderImageEntry,
				(entry, idx) -> loadImageFile(entry.path())
			);
			addRenderableWidget(this.imageListWidget);
		} else {
			this.cachedSchematics = this.scanner.scanSchematics(getSchematicsFolderPath());
			this.schematicListWidget = new SlateScrollList<>(
				x,
				listY,
				w,
				listH,
				36,
				Component.empty(),
				this::renderSchematicEntry,
				(entry, idx) -> loadLitematicFile(entry.path())
			);
			addRenderableWidget(this.schematicListWidget);
		}
		refreshGalleryListItems();
	}

	private void refreshGalleryListItems() {
		String q = this.session.gallerySearchQuery == null
			? ""
			: this.session.gallerySearchQuery.trim().toLowerCase(Locale.ROOT);

		if (this.imageListWidget != null) {
			List<InputImageEntry> filtered = this.cachedImages.stream()
				.filter(e -> q.isEmpty() || e.fileName().toLowerCase(Locale.ROOT).contains(q))
				.toList();
			this.imageListWidget.setItems(filtered);
		}
		if (this.schematicListWidget != null) {
			List<SchematicFileEntry> filtered = this.cachedSchematics.stream()
				.filter(e -> q.isEmpty()
					|| e.fileName().toLowerCase(Locale.ROOT).contains(q)
					|| e.displayName().toLowerCase(Locale.ROOT).contains(q))
				.toList();
			this.schematicListWidget.setItems(filtered);
		}
	}

	private void renderImageEntry(
		GuiGraphicsExtractor graphics,
		InputImageEntry entry,
		int index,
		int x,
		int y,
		int w,
		int h,
		boolean hovered,
		boolean selected
	) {
		int bg = selected ? SlateTheme.SURFACE_ACTIVE : (hovered ? SlateTheme.SURFACE_HOVER : SlateTheme.SURFACE_BG);
		int border = selected ? SlateTheme.ACCENT_CYAN : (hovered ? SlateTheme.BORDER_HOVER : SlateTheme.BORDER_SUBTLE);
		SlateTheme.drawCard(graphics, x, y, w, h, bg, border);

		int thumbSize = Math.min(36, h - 6);
		int thumbX = x + 4;
		int thumbY = y + (h - thumbSize) / 2;
		graphics.blit(entry.thumbnailId(), thumbX, thumbY, thumbX + thumbSize, thumbY + thumbSize, 0.0F, 1.0F, 0.0F, 1.0F);
		graphics.outline(thumbX, thumbY, thumbSize, thumbSize, SlateTheme.BORDER_SUBTLE);

		int textX = thumbX + thumbSize + 6;
		int textW = Math.max(16, w - (textX - x) - 6);
		graphics.text(this.font, SlateTheme.ellipsize(this.font, entry.fileName(), textW), textX, y + 6, SlateTheme.TEXT_PRIMARY);
		graphics.text(this.font, entry.sourceWidth() + "x" + entry.sourceHeight() + " px", textX, y + 20, SlateTheme.TEXT_MUTED);
	}

	private void renderSchematicEntry(
		GuiGraphicsExtractor graphics,
		SchematicFileEntry entry,
		int index,
		int x,
		int y,
		int w,
		int h,
		boolean hovered,
		boolean selected
	) {
		int bg = selected ? SlateTheme.SURFACE_ACTIVE : (hovered ? SlateTheme.SURFACE_HOVER : SlateTheme.SURFACE_BG);
		int border = selected ? SlateTheme.ACCENT_CYAN : (hovered ? SlateTheme.BORDER_HOVER : SlateTheme.BORDER_SUBTLE);
		SlateTheme.drawCard(graphics, x, y, w, h, bg, border);

		int textX = x + 6;
		int textW = Math.max(16, w - 12);
		graphics.text(this.font, SlateTheme.ellipsize(this.font, entry.fileName(), textW), textX, y + 5, SlateTheme.TEXT_PRIMARY);
		String meta = entry.mapsWide() + "x" + entry.mapsHigh() + " maps (" + entry.sizeX() + "x" + entry.sizeY() + "x" + entry.sizeZ() + ") • " + entry.modifiedText();
		graphics.text(this.font, SlateTheme.ellipsize(this.font, meta, textW), textX, y + 18, SlateTheme.TEXT_MUTED);
	}

	// =========================================================================
	// STEP 2: Map Grid Size & Interactive Crop / Auto-Trim
	// =========================================================================

	private void buildFramingStepWidgets() {
		int x = this.leftColX + 8;
		int y = this.leftColY + 24;
		int w = this.leftColW - 16;
		int halfW = (w - 4) / 2;

		// W -/+ and H -/+
		int pairBtnW = 20;
		int labelW = halfW - pairBtnW * 2 - 4;
		addRenderableWidget(new SlateButton(x, y, pairBtnW, 18, Component.literal("-"), b -> {
			setMapGrid(this.session.mapsWide - 1, this.session.mapsHigh);
			rebuildWidgetsForStep();
		}));
		addRenderableWidget(new SlateButton(x + pairBtnW + 2, y, labelW, 18, Component.translatable("screen.mapart_in_game.editor.maps_wide", this.session.mapsWide), b -> {}));
		addRenderableWidget(new SlateButton(x + pairBtnW + labelW + 4, y, pairBtnW, 18, Component.literal("+"), b -> {
			setMapGrid(this.session.mapsWide + 1, this.session.mapsHigh);
			rebuildWidgetsForStep();
		}));

		int hx = x + halfW + 4;
		int hLabelW = (w - halfW - 4) - pairBtnW * 2 - 4;
		addRenderableWidget(new SlateButton(hx, y, pairBtnW, 18, Component.literal("-"), b -> {
			setMapGrid(this.session.mapsWide, this.session.mapsHigh - 1);
			rebuildWidgetsForStep();
		}));
		addRenderableWidget(new SlateButton(hx + pairBtnW + 2, y, hLabelW, 18, Component.translatable("screen.mapart_in_game.editor.maps_high", this.session.mapsHigh), b -> {}));
		addRenderableWidget(new SlateButton(hx + pairBtnW + hLabelW + 4, y, pairBtnW, 18, Component.literal("+"), b -> {
			setMapGrid(this.session.mapsWide, this.session.mapsHigh + 1);
			rebuildWidgetsForStep();
		}));

		// Quick grid presets: 1x1, 2x2, 3x2, 4x4
		int presetW = (w - 12) / 4;
		int[][] presets = { {1, 1}, {2, 2}, {3, 2}, {4, 4} };
		for (int i = 0; i < presets.length; i++) {
			int pw = presets[i][0];
			int ph = presets[i][1];
			boolean active = this.session.mapsWide == pw && this.session.mapsHigh == ph;
			addRenderableWidget(new SlateButton(
				x + i * (presetW + 4),
				y + 22,
				presetW,
				18,
				Component.literal(pw + "x" + ph),
				b -> {
					setMapGrid(pw, ph);
					rebuildWidgetsForStep();
				}
			).withSelected(active));
		}

		addRenderableWidget(new SlateDropdown<>(
			x,
			y + 44,
			halfW,
			18,
			Arrays.asList(ScaleMode.values()),
			this.session.scaleMode,
			mode -> Component.translatable("screen.mapart_in_game.editor.scale_button", Component.translatable(mode.getTranslationKey())),
			mode -> Component.translatable(mode.getTranslationKey()),
			mode -> {
				this.session.scaleMode = mode;
				rebuildConversion();
			},
			this::toggleDropdown
		));
		addRenderableWidget(new SlateDropdown<>(
			x + halfW + 4,
			y + 44,
			w - halfW - 4,
			18,
			Arrays.asList(BackgroundFill.values()),
			this.session.backgroundFill,
			bg -> Component.translatable("screen.mapart_in_game.editor.background_button", Component.translatable(bg.getTranslationKey())),
			bg -> Component.translatable(bg.getTranslationKey()),
			bg -> {
				this.session.backgroundFill = bg;
				rebuildConversion();
			},
			this::toggleDropdown
		));

		addRenderableWidget(new SlateButton(
			x,
			y + 66,
			halfW,
			18,
			getAutoTrimLabel(),
			button -> {
				this.session.autoTrim = !this.session.autoTrim;
				button.setSelected(this.session.autoTrim);
				button.setMessage(getAutoTrimLabel());
				rebuildConversion();
			}
		).withSelected(this.session.autoTrim));

		addRenderableWidget(new SlateButton(
			x + halfW + 4,
			y + 66,
			w - halfW - 4,
			18,
			Component.translatable("screen.mapart_in_game.editor.reset_crop"),
			button -> {
				this.session.zoom = 1.0;
				this.session.panX = 0.0;
				this.session.panY = 0.0;
				if (this.framingZoomSlider != null) {
					this.framingZoomSlider.setValue(1.0, false);
				}
				rebuildConversion();
			}
		));

		this.framingZoomSlider = new SlateSlider(
			x,
			y + 88,
			w,
			24,
			Component.translatable("screen.mapart_in_game.editor.zoom"),
			1.0,
			8.0,
			0.1,
			this.session.zoom,
			val -> Component.literal(String.format(Locale.ROOT, "%.1fx", val)),
			val -> {
				this.session.zoom = val;
				rebuildConversion();
			}
		);
		addRenderableWidget(this.framingZoomSlider);
	}

	// =========================================================================
	// STEP 3: 61-Color Palette Constructor, BlockCatalog Search & Supports
	// =========================================================================

	private void buildPaletteStepWidgets() {
		int x = this.leftColX + 8;
		int y = this.leftColY + 24;
		int w = this.leftColW - 16;

		if (this.session.pickerTarget != PickerTarget.NONE) {
			buildBlockPickerSubpanel(x, y, w);
			return;
		}

		int tabW = (w - 4) / 2;
		addRenderableWidget(new SlateButton(
			x,
			y,
			tabW,
			18,
			Component.translatable("screen.mapart_in_game.palette.tab_colors", this.session.activePalette.size(), this.allVanillaColors.size()),
			button -> {
				this.session.paletteTab = PaletteTab.COLORS;
				rebuildWidgetsForStep();
			}
		).withSelected(this.session.paletteTab == PaletteTab.COLORS));

		addRenderableWidget(new SlateButton(
			x + tabW + 4,
			y,
			w - tabW - 4,
			18,
			Component.translatable("screen.mapart_in_game.palette.tab_supports"),
			button -> {
				this.session.paletteTab = PaletteTab.SUPPORTS;
				rebuildWidgetsForStep();
			}
		).withSelected(this.session.paletteTab == PaletteTab.SUPPORTS));

		if (this.session.paletteTab == PaletteTab.SUPPORTS) {
			buildPaletteSupportsSubpanel(x, y + 22, w);
			return;
		}

		int versionW = Math.min(86, Math.max(66, w / 3));
		int presetW = w - versionW - 4;
		addRenderableWidget(new SlateDropdown<>(
			x,
			y + 22,
			presetW,
			18,
			Arrays.asList(BlockPalettePreset.values()),
			this.session.selectedPreset,
			preset -> Component.translatable(
				"screen.mapart_in_game.editor.preset_button",
				Component.translatable(preset.getTranslationKey()),
				this.session.activePalette.size()
			),
			preset -> Component.translatable(preset.getTranslationKey()),
			preset -> {
				this.session.selectedPreset = preset;
				this.session.activePalette = BlockPalettePresets.get(preset, this.session.targetVersion);
				rebuildConversion();
				rebuildWidgetsForStep();
			},
			this::toggleDropdown
		));

		addRenderableWidget(new SlateDropdown<>(
			x + presetW + 4,
			y + 22,
			versionW,
			18,
			Arrays.asList(TargetGameVersion.values()),
			this.session.targetVersion,
			ver -> Component.translatable("screen.mapart_in_game.palette.version_button", ver.id()),
			ver -> Component.literal(ver.id()),
			this::applyTargetVersion,
			this::toggleDropdown
		).withTooltip(Component.translatable("screen.mapart_in_game.palette.version.tooltip")));

		int filterW = (w - 6) / 3;
		addRenderableWidget(new SlateButton(
			x,
			y + 44,
			filterW,
			18,
			Component.translatable("screen.mapart_in_game.palette.filter_no_falling"),
			button -> {
				this.session.excludeFallingInCatalog = !this.session.excludeFallingInCatalog;
				if (this.session.excludeFallingInCatalog) {
					this.session.activePalette = this.session.activePalette.filtered(
						entry -> BlockCatalog.byBlock(entry.selectedBlock()).map(c -> !c.falling()).orElse(true)
					);
				}
				rebuildConversion();
				rebuildWidgetsForStep();
			}
		).withSelected(this.session.excludeFallingInCatalog));

		addRenderableWidget(new SlateButton(
			x + filterW + 3,
			y + 44,
			filterW,
			18,
			Component.translatable("screen.mapart_in_game.palette.filter_no_liquid"),
			button -> {
				this.session.excludeLiquidInCatalog = !this.session.excludeLiquidInCatalog;
				if (this.session.excludeLiquidInCatalog) {
					this.session.activePalette = this.session.activePalette.filtered(
						entry -> BlockCatalog.byBlock(entry.selectedBlock()).map(c -> !c.liquid()).orElse(true)
					);
				}
				rebuildConversion();
				rebuildWidgetsForStep();
			}
		).withSelected(this.session.excludeLiquidInCatalog));

		boolean allEnabled = this.session.activePalette.size() >= this.allVanillaColors.size();
		addRenderableWidget(new SlateButton(
			x + (filterW + 3) * 2,
			y + 44,
			w - (filterW + 3) * 2,
			18,
			Component.translatable(allEnabled ? "screen.mapart_in_game.palette.disable_all" : "screen.mapart_in_game.palette.enable_all"),
			button -> {
				if (allEnabled) {
					// Keep SNOW as safety minimum so conversion always has at least 1 valid shade
					Block snowBlock = this.session.activePalette.getBlock(MapColor.SNOW)
						.orElse(BlockPalettePresets.get(BlockPalettePreset.EVERYTHING, this.session.targetVersion).getBlock(MapColor.SNOW).orElseThrow());
					this.session.activePalette = new BlockPalette(
						this.session.selectedPreset,
						List.of(new BlockPaletteEntry(MapColor.SNOW, snowBlock, List.of(snowBlock)))
					);
				} else {
					this.session.activePalette = BlockPalettePresets.get(BlockPalettePreset.EVERYTHING, this.session.targetVersion);
				}
				rebuildConversion();
				rebuildWidgetsForStep();
			}
		));

		int listY = y + 66;
		int listH = Math.max(48, this.leftColY + this.leftColH - 34 - listY);
		this.paletteColorListWidget = new SlateScrollList<>(
			x,
			listY,
			w,
			listH,
			22,
			Component.empty(),
			this::renderPaletteColorRow,
			this::onPaletteColorRowClick
		);
		this.paletteColorListWidget.setItems(this.allVanillaColors);
		addRenderableWidget(this.paletteColorListWidget);
	}

	private void renderPaletteColorRow(
		GuiGraphicsExtractor graphics,
		MapColor color,
		int index,
		int x,
		int y,
		int w,
		int h,
		boolean hovered,
		boolean selected
	) {
		Optional<BlockPaletteEntry> entryOpt = this.session.activePalette.getEntry(color);
		boolean enabled = entryOpt.isPresent();
		int bg = hovered ? SlateTheme.SURFACE_HOVER : (enabled ? SlateTheme.SURFACE_BG : SlateTheme.INPUT_BG);
		int border = hovered ? SlateTheme.BORDER_HOVER : SlateTheme.BORDER_SUBTLE;
		SlateTheme.drawCard(graphics, x, y, w, h, bg, border);

		// Checkbox [x] / [ ]
		int cbX = x + 4;
		int cbY = y + (h - 12) / 2;
		SlateTheme.drawCard(graphics, cbX, cbY, 12, 12, SlateTheme.INPUT_BG, enabled ? SlateTheme.ACCENT_CYAN : SlateTheme.BORDER_SUBTLE);
		if (enabled) {
			graphics.fill(cbX + 3, cbY + 3, cbX + 9, cbY + 9, SlateTheme.ACCENT_CYAN);
		}

		// Unified MapColor swatch (3 tone stripes in 3D, single NORMAL tone in 2D)
		int swatchX = cbX + 16;
		SlateTheme.drawMapColorSwatch(graphics, swatchX, y + 4, 15, h - 8, color, this.session.staircaseMode, !enabled);

		int labelX = swatchX + 19;
		if (enabled) {
			Block block = entryOpt.get().selectedBlock();
			ItemStack stack = new ItemStack(block);
			if (!stack.isEmpty()) {
				graphics.item(stack, labelX, y + (h - 16) / 2);
				labelX += 18;
			}
			int maxW = Math.max(12, x + w - labelX - 14);
			graphics.text(this.font, SlateTheme.ellipsize(this.font, block.getName(), maxW), labelX, y + (h - 8) / 2, SlateTheme.TEXT_PRIMARY);
			graphics.text(this.font, ">", x + w - 10, y + (h - 8) / 2, SlateTheme.TEXT_MUTED);
		} else {
			int maxW = Math.max(12, x + w - labelX - 6);
			graphics.text(
				this.font,
				SlateTheme.ellipsize(this.font, Component.translatable("screen.mapart_in_game.palette.color_off", color.id), maxW),
				labelX,
				y + (h - 8) / 2,
				SlateTheme.TEXT_DISABLED
			);
		}
	}

	private void onPaletteColorRowClick(MapColor color, int index) {
		// Left edge toggle vs block picker: check cursor position? Better: if disabled, enable it; if enabled, open picker unless Shift or clicking checkbox!
		// Wait: we can check last mouse X via Minecraft's MouseHandler, OR even simpler:
		// If color is disabled -> enable it from EVERYTHING/BlockCatalog; if enabled -> check mouseX relative to checkbox [leftColX+8..leftColX+30]!
		double mouseX = this.minecraft.mouseHandler.xpos() * (double) this.width / Math.max(1, this.minecraft.getWindow().getScreenWidth());
		int checkboxLimit = this.leftColX + 8 + 24;
		if (mouseX <= checkboxLimit) {
			togglePaletteColor(color);
		} else {
			this.session.editingMapColor = color;
			this.session.pickerTarget = PickerTarget.MAP_COLOR;
			this.session.blockSearchQuery = "";
			rebuildWidgetsForStep();
		}
	}

	private void togglePaletteColor(MapColor color) {
		if (this.session.activePalette.supportsColor(color)) {
			if (this.session.activePalette.size() <= 1) {
				return; // Keep at least 1 active color
			}
			this.session.activePalette = this.session.activePalette.withoutColor(color);
		} else {
			Optional<Block> defaultBlock = BlockPalettePresets.get(BlockPalettePreset.EVERYTHING, this.session.targetVersion).getBlock(color);
			Block chosen = defaultBlock.orElseGet(() ->
				BlockCatalog.blocksForColor(color, false, false, this.session.targetVersion).stream()
					.findFirst()
					.map(CatalogEntry::block)
					.orElse(null)
			);
			if (chosen != null) {
				this.session.activePalette = this.session.activePalette.withSelectedBlock(color, chosen);
			}
		}
		rebuildConversion();
		rebuildWidgetsForStep();
	}

	private void applyTargetVersion(TargetGameVersion nextVersion) {
		this.session.targetVersion = nextVersion;
		this.session.activePalette = this.session.activePalette.forVersion(this.session.targetVersion);
		if (this.session.activePalette.size() == 0) {
			this.session.activePalette = BlockPalettePresets.get(this.session.selectedPreset, this.session.targetVersion);
		}
		if (!BlockCatalog.isAvailableIn(this.session.supportBlock, this.session.targetVersion)) {
			this.session.supportBlock = Blocks.COBBLESTONE;
		}
		if (!BlockCatalog.isAvailableIn(this.session.noobLineBlock, this.session.targetVersion)) {
			this.session.noobLineBlock = Blocks.COBBLESTONE;
		}
		if (!this.session.brushShade.isMapTransparent() && !BlockCatalog.isAvailableIn(this.session.brushShade.block(), this.session.targetVersion)) {
			BlockPaletteEntry first = this.session.activePalette.getEntries().getFirst();
			this.session.brushShade = PaletteShade.of(first.mapColor(), MapColor.Brightness.NORMAL, first.selectedBlock());
		}
		this.session.statusMessage = Component.translatable("screen.mapart_in_game.palette.status_version", this.session.targetVersion.id());
		rebuildConversion();
		rebuildWidgetsForStep();
	}

	private void buildPaletteSupportsSubpanel(int x, int y, int w) {
		int halfW = (w - 4) / 2;

		addRenderableWidget(new SlateButton(
			x,
			y,
			w,
			22,
			Component.translatable("screen.mapart_in_game.palette.support_block", this.session.supportBlock.getName()),
			b -> {
				this.session.pickerTarget = PickerTarget.SUPPORT_BLOCK;
				this.session.blockSearchQuery = "";
				rebuildWidgetsForStep();
			}
		).withIcon(new ItemStack(this.session.supportBlock)).withLeftAlignedText());

		addRenderableWidget(new SlateButton(
			x,
			y + 26,
			w,
			22,
			Component.translatable("screen.mapart_in_game.palette.noob_block", this.session.noobLineBlock.getName()),
			b -> {
				this.session.pickerTarget = PickerTarget.NOOB_LINE_BLOCK;
				this.session.blockSearchQuery = "";
				rebuildWidgetsForStep();
			}
		).withIcon(new ItemStack(this.session.noobLineBlock)).withLeftAlignedText());

		addRenderableWidget(new SlateDropdown<>(
			x,
			y + 52,
			halfW,
			20,
			Arrays.asList(SupportMode.values()),
			this.session.supportMode,
			mode -> Component.translatable("screen.mapart_in_game.editor.support_mode_button", Component.translatable(mode.getTranslationKey())),
			mode -> Component.translatable(mode.getTranslationKey()),
			mode -> {
				this.session.supportMode = mode;
				rebuildVoxelGrid();
			},
			this::toggleDropdown
		));

		addRenderableWidget(new SlateButton(
			x + halfW + 4,
			y + 52,
			w - halfW - 4,
			20,
			getNoobLineLabel(),
			button -> {
				this.session.includeNoobLine = !this.session.includeNoobLine;
				button.setSelected(this.session.includeNoobLine);
				button.setMessage(getNoobLineLabel());
				rebuildVoxelGrid();
			}
		).withSelected(this.session.includeNoobLine));

		addRenderableWidget(new SlateDropdown<>(
			x,
			y + 76,
			halfW,
			20,
			Arrays.asList(StaircaseHeightLimit.values()),
			this.session.heightLimit,
			limit -> Component.translatable("screen.mapart_in_game.editor.height_limit_button", Component.translatable(limit.getTranslationKey())),
			limit -> Component.translatable(limit.getTranslationKey()),
			limit -> {
				this.session.heightLimit = limit;
				rebuildVoxelGrid();
			},
			this::toggleDropdown
		));

		addRenderableWidget(new SlateButton(
			x + halfW + 4,
			y + 76,
			w - halfW - 4,
			20,
			getFlattenStripsLabel(),
			button -> {
				this.session.flattenSolidRuns = !this.session.flattenSolidRuns;
				button.setSelected(this.session.flattenSolidRuns);
				button.setMessage(getFlattenStripsLabel());
				rebuildConversion();
			}
		).withSelected(this.session.flattenSolidRuns));
	}

	private void buildBlockPickerSubpanel(int x, int y, int w) {
		Component title = switch (this.session.pickerTarget) {
			case MAP_COLOR -> Component.translatable(
				"screen.mapart_in_game.picker.color_title",
				this.session.editingMapColor != null ? this.session.editingMapColor.id : 0
			);
			case SUPPORT_BLOCK -> Component.translatable("screen.mapart_in_game.picker.support_title");
			case NOOB_LINE_BLOCK -> Component.translatable("screen.mapart_in_game.picker.noob_title");
			case NONE -> Component.empty();
		};

		addRenderableWidget(new SlateButton(
			x,
			y,
			58,
			18,
			Component.translatable("screen.mapart_in_game.nav.back"),
			b -> {
				this.session.pickerTarget = PickerTarget.NONE;
				rebuildWidgetsForStep();
			}
		));

		addRenderableWidget(new SlateButton(
			x + 62,
			y,
			w - 62,
			18,
			title,
			b -> {}
		).withSwatch(this.session.pickerTarget == PickerTarget.MAP_COLOR && this.session.editingMapColor != null
			? this.session.editingMapColor.calculateARGBColor(MapColor.Brightness.NORMAL)
			: null));

		SearchEditBox searchBox = new SearchEditBox(
			this.font,
			x,
			y + 22,
			w,
			18,
			Component.translatable("screen.mapart_in_game.search_blocks_hint"),
			true
		);
		searchBox.setValue(this.session.blockSearchQuery);
		searchBox.setResponder(q -> {
			this.session.blockSearchQuery = q;
			refreshBlockPickerItems();
		});
		addRenderableWidget(searchBox);

		int listY = y + 44;
		int listH = Math.max(48, this.leftColY + this.leftColH - 34 - listY);
		this.blockPickerListWidget = new SlateScrollList<>(
			x,
			listY,
			w,
			listH,
			22,
			Component.empty(),
			this::renderBlockPickerRow,
			(match, idx) -> applyPickedBlock(match.entry())
		);
		addRenderableWidget(this.blockPickerListWidget);
		refreshBlockPickerItems();
	}

	private void refreshBlockPickerItems() {
		if (this.blockPickerListWidget == null) {
			return;
		}
		String query = this.session.blockSearchQuery == null ? "" : this.session.blockSearchQuery.trim();
		if (query.isEmpty() && this.session.pickerTarget == PickerTarget.MAP_COLOR && this.session.editingMapColor != null) {
			List<SimilarBlockMatch> similar = BlockCatalog.findSimilarBlocks(
				this.session.editingMapColor,
				this.session.colorMetric,
				this.session.excludeFallingInCatalog,
				this.session.excludeLiquidInCatalog,
				this.session.targetVersion,
				80
			);
			this.blockPickerListWidget.setItems(similar);
		} else {
			boolean filterSupportSafe = this.session.pickerTarget != PickerTarget.MAP_COLOR;
			List<CatalogEntry> searched = BlockCatalog.search(
				query,
				filterSupportSafe || this.session.excludeFallingInCatalog,
				filterSupportSafe || this.session.excludeLiquidInCatalog,
				this.session.targetVersion
			);
			List<SimilarBlockMatch> wrapped = new ArrayList<>(Math.min(120, searched.size()));
			for (CatalogEntry entry : searched) {
				if (filterSupportSafe && entry.requiresSupport()) {
					continue;
				}
				boolean same = this.session.editingMapColor != null && entry.mapColor() == this.session.editingMapColor;
				double dE = (this.session.editingMapColor == null || same)
					? 0.0
					: Math.sqrt(
						com.midnull.mapartingame.convert.LabColor.fromArgb(
							this.session.editingMapColor.calculateARGBColor(MapColor.Brightness.NORMAL)
						).distanceSquared(entry.normalLab(), this.session.colorMetric)
					);
				wrapped.add(new SimilarBlockMatch(entry, dE, same));
				if (wrapped.size() >= 120) {
					break;
				}
			}
			this.blockPickerListWidget.setItems(wrapped);
		}
	}

	private void renderBlockPickerRow(
		GuiGraphicsExtractor graphics,
		SimilarBlockMatch match,
		int index,
		int x,
		int y,
		int w,
		int h,
		boolean hovered,
		boolean selected
	) {
		CatalogEntry entry = match.entry();
		int bg = hovered ? SlateTheme.SURFACE_HOVER : SlateTheme.SURFACE_BG;
		int border = hovered ? SlateTheme.ACCENT_CYAN : SlateTheme.BORDER_SUBTLE;
		SlateTheme.drawCard(graphics, x, y, w, h, bg, border);

		SlateTheme.drawMapColorSwatch(graphics, x + 4, y + 4, 15, h - 8, entry.mapColor(), this.session.staircaseMode, false);

		int textX = x + 23;
		ItemStack stack = new ItemStack(entry.block());
		if (!stack.isEmpty()) {
			graphics.item(stack, textX, y + (h - 16) / 2);
			textX += 18;
		}

		String badge = this.session.pickerTarget == PickerTarget.MAP_COLOR
			? (match.sameMapColor() ? "Exact" : String.format(Locale.ROOT, "dE %.1f", match.deltaE()))
			: "#" + entry.mapColor().id;
		int badgeW = this.font.width(badge);
		int badgeColor = match.sameMapColor() ? SlateTheme.ACCENT_CYAN : SlateTheme.TEXT_MUTED;
		graphics.text(this.font, badge, x + w - badgeW - 6, y + (h - 8) / 2, badgeColor);

		int maxNameW = Math.max(12, w - (textX - x) - badgeW - 12);
		graphics.text(this.font, SlateTheme.ellipsize(this.font, entry.block().getName(), maxNameW), textX, y + (h - 8) / 2, SlateTheme.TEXT_PRIMARY);
	}

	private void applyPickedBlock(CatalogEntry entry) {
		switch (this.session.pickerTarget) {
			case MAP_COLOR -> {
				if (this.session.editingMapColor != null && entry.mapColor() != this.session.editingMapColor) {
					// Replacing an awkward MapColor with a visually close alternative MapColor
					this.session.activePalette = this.session.activePalette
						.withoutColor(this.session.editingMapColor)
						.withSelectedBlock(entry.mapColor(), entry.block());
				} else {
					this.session.activePalette = this.session.activePalette.withSelectedBlock(entry.mapColor(), entry.block());
				}
				this.session.pickerTarget = PickerTarget.NONE;
				rebuildConversion();
				rebuildWidgetsForStep();
			}
			case SUPPORT_BLOCK -> {
				this.session.supportBlock = entry.block();
				this.session.pickerTarget = PickerTarget.NONE;
				rebuildVoxelGrid();
				rebuildWidgetsForStep();
			}
			case NOOB_LINE_BLOCK -> {
				this.session.noobLineBlock = entry.block();
				this.session.pickerTarget = PickerTarget.NONE;
				rebuildVoxelGrid();
				rebuildWidgetsForStep();
			}
			case NONE -> {}
		}
	}

	// =========================================================================
	// STEP 4: Processing Controls, Before/After & Pixel Brush/Eyedropper/Undo
	// =========================================================================

	private void buildProcessStepWidgets() {
		int x = this.leftColX + 8;
		int y = this.leftColY + 24;
		int w = this.leftColW - 16;
		int tabW = (w - 4) / 2;

		addRenderableWidget(new SlateButton(
			x,
			y,
			tabW,
			18,
			Component.translatable("screen.mapart_in_game.process.tab_adjust"),
			button -> {
				this.session.processTab = ProcessTab.ADJUST;
				rebuildWidgetsForStep();
			}
		).withSelected(this.session.processTab == ProcessTab.ADJUST));

		addRenderableWidget(new SlateButton(
			x + tabW + 4,
			y,
			w - tabW - 4,
			18,
			Component.translatable("screen.mapart_in_game.process.tab_pixels"),
			button -> {
				this.session.processTab = ProcessTab.PIXELS;
				this.session.compareBeforeAfter = false;
				rebuildWidgetsForStep();
			}
		).withSelected(this.session.processTab == ProcessTab.PIXELS));

		if (this.session.processTab == ProcessTab.PIXELS) {
			buildPixelEditorSubpanel(x, y + 22, w);
			return;
		}

		int halfW = (w - 4) / 2;
		int py = y + 22;

		addRenderableWidget(new SlateDropdown<>(
			x,
			py,
			halfW,
			18,
			List.of(Boolean.TRUE, Boolean.FALSE),
			this.session.staircaseMode,
			is3d -> Component.translatable(
				is3d ? "screen.mapart_in_game.editor.mode_staircase" : "screen.mapart_in_game.editor.mode_flat"
			),
			is3d -> Component.translatable(
				is3d ? "screen.mapart_in_game.editor.mode.staircase" : "screen.mapart_in_game.editor.mode.flat"
			),
			is3d -> {
				this.session.staircaseMode = is3d;
				syncAutoExportFileName();
				rebuildConversion();
			},
			this::toggleDropdown
		));
		addRenderableWidget(new SlateDropdown<>(
			x + halfW + 4,
			py,
			w - halfW - 4,
			18,
			Arrays.asList(DitheringAlgorithm.values()),
			this.session.dithering,
			algo -> Component.translatable("screen.mapart_in_game.editor.dithering_button", Component.translatable(algo.getTranslationKey())),
			algo -> Component.translatable(algo.getTranslationKey()),
			algo -> {
				this.session.dithering = algo;
				rebuildConversion();
			},
			this::toggleDropdown
		));

		addRenderableWidget(new SlateDropdown<>(
			x,
			py + 21,
			halfW,
			18,
			Arrays.asList(ColorMetric.values()),
			this.session.colorMetric,
			metric -> Component.translatable("screen.mapart_in_game.editor.metric_button", Component.translatable(metric.getTranslationKey())),
			metric -> Component.translatable(metric.getTranslationKey()),
			metric -> {
				this.session.colorMetric = metric;
				rebuildConversion();
			},
			this::toggleDropdown
		));
		addRenderableWidget(new SlateButton(
			x + halfW + 4,
			py + 21,
			w - halfW - 4,
			18,
			getDenoiseLabel(),
			button -> {
				this.session.denoiseJpeg = !this.session.denoiseJpeg;
				button.setSelected(this.session.denoiseJpeg);
				button.setMessage(getDenoiseLabel());
				rebuildConversion();
			}
		).withSelected(this.session.denoiseJpeg));

		addRenderableWidget(new SlateButton(
			x,
			py + 42,
			halfW,
			18,
			getFlattenStripsLabel(),
			button -> {
				this.session.flattenSolidRuns = !this.session.flattenSolidRuns;
				button.setSelected(this.session.flattenSolidRuns);
				button.setMessage(getFlattenStripsLabel());
				rebuildConversion();
			}
		).withSelected(this.session.flattenSolidRuns));

		addRenderableWidget(new SlateButton(
			x + halfW + 4,
			py + 42,
			w - halfW - 4,
			18,
			Component.translatable(
				this.session.compareBeforeAfter
					? "screen.mapart_in_game.editor.compare_on"
					: "screen.mapart_in_game.editor.compare_off"
			),
			button -> {
				this.session.compareBeforeAfter = !this.session.compareBeforeAfter;
				button.setSelected(this.session.compareBeforeAfter);
				button.setMessage(Component.translatable(
					this.session.compareBeforeAfter
						? "screen.mapart_in_game.editor.compare_on"
						: "screen.mapart_in_game.editor.compare_off"
				));
			}
		).withSelected(this.session.compareBeforeAfter));

		int sliderY = py + 64;
		int maxSliderBottom = this.leftColY + this.leftColH - 34;

		addRenderableWidget(new SlateSlider(
			x,
			sliderY,
			w,
			22,
			Component.translatable("screen.mapart_in_game.editor.dither_strength"),
			0.0,
			1.0,
			0.05,
			this.session.ditheringStrength,
			val -> Component.literal(Math.round(val * 100.0) + "%"),
			val -> {
				this.session.ditheringStrength = val;
				rebuildConversion();
			}
		));

		if (sliderY + 46 <= maxSliderBottom) {
			addRenderableWidget(new SlateSlider(
				x,
				sliderY + 24,
				w,
				22,
				Component.translatable("screen.mapart_in_game.editor.brightness"),
				-1.0,
				1.0,
				0.05,
				this.session.brightness,
				MapArtEditorScreen::formatSignedPercent,
				val -> {
					this.session.brightness = val;
					rebuildConversion();
				}
			));
		}

		if (sliderY + 70 <= maxSliderBottom) {
			addRenderableWidget(new SlateSlider(
				x,
				sliderY + 48,
				w,
				22,
				Component.translatable("screen.mapart_in_game.editor.contrast"),
				-1.0,
				1.0,
				0.05,
				this.session.contrast,
				MapArtEditorScreen::formatSignedPercent,
				val -> {
					this.session.contrast = val;
					rebuildConversion();
				}
			));
		}

		if (sliderY + 94 <= maxSliderBottom) {
			addRenderableWidget(new SlateSlider(
				x,
				sliderY + 72,
				w,
				22,
				Component.translatable("screen.mapart_in_game.editor.saturation"),
				-1.0,
				1.0,
				0.05,
				this.session.saturation,
				MapArtEditorScreen::formatSignedPercent,
				val -> {
					this.session.saturation = val;
					rebuildConversion();
				}
			));
		}
	}

	private void buildPixelEditorSubpanel(int x, int y, int w) {
		// Tool buttons: Pan, Brush, Eyedropper, Eraser
		EditTool[] tools = EditTool.values();
		int toolW = (w - 9) / 4;
		for (int i = 0; i < tools.length; i++) {
			EditTool tool = tools[i];
			addRenderableWidget(new SlateButton(
				x + i * (toolW + 3),
				y,
				i == tools.length - 1 ? (w - i * (toolW + 3)) : toolW,
				18,
				Component.translatable(tool.translationKey()),
				b -> {
					this.session.activeTool = tool;
					rebuildWidgetsForStep();
				}
			).withSelected(this.session.activeTool == tool)
				.withTooltip(Component.translatable(tool.translationKey() + ".tooltip")));
		}

		// Brush size, Shade brightness, Preview Zoom reset
		int thirdW = (w - 6) / 3;
		addRenderableWidget(new SlateDropdown<>(
			x,
			y + 21,
			thirdW,
			18,
			List.of(0, 1, 2),
			this.session.brushRadius,
			radius -> Component.translatable("screen.mapart_in_game.editor.brush_size", radius * 2 + 1),
			radius -> Component.translatable("screen.mapart_in_game.editor.brush_size.option", radius * 2 + 1, radius * 2 + 1),
			radius -> this.session.brushRadius = radius,
			this::toggleDropdown
		).withTooltip(Component.translatable("screen.mapart_in_game.editor.brush_size.tooltip")));

		SlateDropdown<MapColor.Brightness> shadeDropdown = new SlateDropdown<>(
			x + thirdW + 3,
			y + 21,
			thirdW,
			18,
			List.of(MapColor.Brightness.LOW, MapColor.Brightness.NORMAL, MapColor.Brightness.HIGH),
			this.session.brushShade.brightness(),
			brightness -> Component.translatable("screen.mapart_in_game.editor.brush_shade", getShadeShortLabel(brightness)),
			this::getShadeShortLabel,
			nextB -> {
				if (this.session.staircaseMode && !this.session.brushShade.isMapTransparent()) {
					this.session.brushShade = PaletteShade.of(
						this.session.brushShade.mapColor(),
						nextB,
						this.session.brushShade.block()
					);
					rebuildWidgetsForStep();
				}
			},
			this::toggleDropdown
		).withTooltip(Component.translatable("screen.mapart_in_game.editor.brush_shade.tooltip"));
		shadeDropdown.active = this.session.staircaseMode && !this.session.brushShade.isMapTransparent();
		addRenderableWidget(shadeDropdown);

		addRenderableWidget(new SlateButton(
			x + (thirdW + 3) * 2,
			y + 21,
			w - (thirdW + 3) * 2,
			18,
			Component.translatable("screen.mapart_in_game.editor.preview_zoom_btn", String.format(Locale.ROOT, "%.1fx", this.session.previewZoom)),
			b -> {
				this.session.previewZoom = 1.0;
				this.session.previewPanX = 0.0;
				this.session.previewPanY = 0.0;
				b.setMessage(Component.translatable("screen.mapart_in_game.editor.preview_zoom_btn", "1.0x"));
			}
		).withTooltip(Component.translatable("screen.mapart_in_game.editor.preview_zoom_btn.tooltip")));

		// Undo, Redo, Clear Overrides
		SlateButton undoBtn = new SlateButton(
			x,
			y + 42,
			thirdW,
			18,
			Component.translatable("screen.mapart_in_game.editor.undo", this.session.editLayer.undoDepth()),
			b -> performUndo()
		).withTooltip(Component.translatable("screen.mapart_in_game.editor.undo.tooltip"));
		undoBtn.active = this.session.editLayer.canUndo();
		addRenderableWidget(undoBtn);

		SlateButton redoBtn = new SlateButton(
			x + thirdW + 3,
			y + 42,
			thirdW,
			18,
			Component.translatable("screen.mapart_in_game.editor.redo", this.session.editLayer.redoDepth()),
			b -> performRedo()
		).withTooltip(Component.translatable("screen.mapart_in_game.editor.redo.tooltip"));
		redoBtn.active = this.session.editLayer.canRedo();
		addRenderableWidget(redoBtn);

		SlateButton clearBtn = new SlateButton(
			x + (thirdW + 3) * 2,
			y + 42,
			w - (thirdW + 3) * 2,
			18,
			Component.translatable("screen.mapart_in_game.editor.clear_edits", this.session.editLayer.overrideCount()),
			b -> {
				this.session.editLayer.clearAll();
				applyEditLayerQuick();
				rebuildVoxelGrid();
				rebuildWidgetsForStep();
			}
		).withTooltip(Component.translatable("screen.mapart_in_game.editor.clear_edits.tooltip"));
		clearBtn.active = this.session.editLayer.overrideCount() > 0;
		addRenderableWidget(clearBtn);

		// Active brush indicator + cutouts (Air / Glass) + unified palette rows
		Component activeBrushLabel;
		SlateButton activeBrushBtn;
		if (this.session.brushShade.isAir()) {
			activeBrushLabel = Component.translatable(
				"screen.mapart_in_game.editor.active_brush_simple",
				Component.translatable("screen.mapart_in_game.editor.empty_block")
			);
			activeBrushBtn = new SlateButton(x, y + 64, w, 20, activeBrushLabel, b -> {})
				.withCheckerboardIcon(true)
				.withLeftAlignedText();
		} else if (this.session.brushShade.isMapTransparent()) {
			activeBrushLabel = Component.translatable(
				"screen.mapart_in_game.editor.active_brush_simple",
				Component.translatable("screen.mapart_in_game.editor.glass_block")
			);
			activeBrushBtn = new SlateButton(x, y + 64, w, 20, activeBrushLabel, b -> {})
				.withIcon(new ItemStack(this.session.brushShade.block()))
				.withLeftAlignedText();
		} else {
			activeBrushLabel = Component.translatable(
				"screen.mapart_in_game.editor.active_brush",
				this.session.brushShade.block().getName(),
				getShadeShortLabel(this.session.brushShade.brightness())
			);
			activeBrushBtn = new SlateButton(x, y + 64, w, 20, activeBrushLabel, b -> {})
				.withIcon(new ItemStack(this.session.brushShade.block()))
				.withSwatch(this.session.brushShade.argb())
				.withLeftAlignedText();
		}
		addRenderableWidget(activeBrushBtn);

		int listY = y + 88;
		int listH = Math.max(40, this.leftColY + this.leftColH - 34 - listY);
		this.brushPaletteListWidget = new SlateScrollList<>(
			x,
			listY,
			w,
			listH,
			22,
			Component.empty(),
			this::renderBrushPaletteRow,
			(option, idx) -> {
				if (option.cutoutShade() != null) {
					this.session.brushShade = option.cutoutShade();
				} else {
					BlockPaletteEntry entry = option.entry();
					MapColor.Brightness shadeB = this.session.staircaseMode
						? this.session.brushShade.brightness()
						: MapColor.Brightness.NORMAL;
					this.session.brushShade = PaletteShade.of(entry.mapColor(), shadeB, entry.selectedBlock());
				}
				if (this.session.activeTool == EditTool.PAN || this.session.activeTool == EditTool.ERASER) {
					this.session.activeTool = EditTool.BRUSH;
				}
				rebuildWidgetsForStep();
			}
		);
		List<BrushPaletteOption> brushOptions = new ArrayList<>();
		brushOptions.add(new BrushPaletteOption(PaletteShade.EMPTY, null));
		brushOptions.add(new BrushPaletteOption(PaletteShade.GLASS, null));
		for (BlockPaletteEntry entry : this.session.activePalette.getEntries()) {
			brushOptions.add(new BrushPaletteOption(null, entry));
		}
		this.brushPaletteListWidget.setItems(brushOptions);
		addRenderableWidget(this.brushPaletteListWidget);
	}

	private void renderBrushPaletteRow(
		GuiGraphicsExtractor graphics,
		BrushPaletteOption option,
		int index,
		int x,
		int y,
		int w,
		int h,
		boolean hovered,
		boolean selected
	) {
		if (option.cutoutShade() != null) {
			PaletteShade cutout = option.cutoutShade();
			boolean active = cutout.isAir()
				? this.session.brushShade.isAir()
				: (this.session.brushShade.isMapTransparent() && this.session.brushShade.block() == cutout.block());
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
				cutout.isAir() ? "screen.mapart_in_game.editor.empty_block" : "screen.mapart_in_game.editor.glass_block"
			);
			int maxW = Math.max(12, w - (textX - x) - 8);
			graphics.text(this.font, SlateTheme.ellipsize(this.font, label, maxW), textX, y + (h - 8) / 2, SlateTheme.TEXT_PRIMARY);
			return;
		}

		BlockPaletteEntry entry = option.entry();
		boolean active = !this.session.brushShade.isMapTransparent()
			&& entry.selectedBlock() == this.session.brushShade.block()
			&& entry.mapColor() == this.session.brushShade.mapColor();
		int bg = active ? SlateTheme.SURFACE_ACTIVE : (hovered ? SlateTheme.SURFACE_HOVER : SlateTheme.SURFACE_BG);
		int border = active ? SlateTheme.ACCENT_CYAN : (hovered ? SlateTheme.BORDER_HOVER : SlateTheme.BORDER_SUBTLE);
		SlateTheme.drawCard(graphics, x, y, w, h, bg, border);

		SlateTheme.drawMapColorSwatch(graphics, x + 4, y + 4, 15, h - 8, entry.mapColor(), this.session.staircaseMode, false);

		int textX = x + 23;
		ItemStack stack = new ItemStack(entry.selectedBlock());
		if (!stack.isEmpty()) {
			graphics.item(stack, textX, y + (h - 16) / 2);
			textX += 18;
		}
		int maxW = Math.max(12, w - (textX - x) - 8);
		graphics.text(this.font, SlateTheme.ellipsize(this.font, entry.selectedBlock().getName(), maxW), textX, y + (h - 8) / 2, SlateTheme.TEXT_PRIMARY);
	}

	// =========================================================================
	// STEP 5: Material Table, Clipboard Copy, File Name, New/Overwrite, Export
	// =========================================================================

	private void buildExportStepWidgets() {
		int x = this.leftColX + 8;
		int y = this.leftColY + 24;
		int w = this.leftColW - 16;
		int halfW = (w - 4) / 2;

		// Editable export filename (supports Unicode/Cyrillic; Enter applies and unfocuses)
		SearchEditBox nameBox = new SearchEditBox(
			this.font,
			x,
			y,
			w,
			18,
			Component.translatable("screen.mapart_in_game.export.filename_hint"),
			false
		);
		nameBox.setValue(this.session.exportFileName);
		nameBox.setResponder(val -> {
			this.session.exportFileName = val;
			this.session.customExportName = true;
		});
		nameBox.setOnSubmit(val -> {
			String cleaned = LitematicExporter.sanitizeFileName(val);
			boolean isCustom = !cleaned.isEmpty();
			if (!isCustom) {
				cleaned = defaultAutoExportStem();
			}
			this.session.exportFileName = cleaned;
			if (!cleaned.equals(val)) {
				nameBox.setValue(cleaned);
			}
			this.session.customExportName = isCustom;
			setFocused(null);
			this.session.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_filename_applied", cleaned);
		});
		addRenderableWidget(nameBox);

		// Save mode (Save as New / Overwrite Original) & Copy Materials
		SlateButton saveModeBtn = new SlateButton(
			x,
			y + 22,
			halfW,
			18,
			Component.translatable(
				this.session.overwriteExisting && this.session.loadedSchematicPath != null
					? "screen.mapart_in_game.export.mode_overwrite"
					: "screen.mapart_in_game.export.mode_new"
			),
			b -> {
				if (this.session.loadedSchematicPath != null) {
					this.session.overwriteExisting = !this.session.overwriteExisting;
					b.setSelected(this.session.overwriteExisting);
					b.setMessage(Component.translatable(
						this.session.overwriteExisting
							? "screen.mapart_in_game.export.mode_overwrite"
							: "screen.mapart_in_game.export.mode_new"
					));
				}
			}
		).withSelected(this.session.overwriteExisting && this.session.loadedSchematicPath != null);
		saveModeBtn.active = this.session.loadedSchematicPath != null;
		addRenderableWidget(saveModeBtn);

		addRenderableWidget(new SlateButton(
			x + halfW + 4,
			y + 22,
			w - halfW - 4,
			18,
			Component.translatable("screen.mapart_in_game.export.copy_materials"),
			b -> copyMaterialsToClipboard()
		));

		// Export format buttons: .litematic | .nbt | .png
		int thirdW = (w - 6) / 3;
		addRenderableWidget(new SlateButton(
			x,
			y + 44,
			thirdW,
			18,
			Component.literal(".litematic"),
			b -> exportLitematic()
		).withAccent(true));

		addRenderableWidget(new SlateButton(
			x + thirdW + 3,
			y + 44,
			thirdW,
			18,
			Component.literal(".nbt"),
			b -> exportVanillaNbt()
		));

		addRenderableWidget(new SlateButton(
			x + (thirdW + 3) * 2,
			y + 44,
			w - (thirdW + 3) * 2,
			18,
			Component.literal(".png"),
			b -> exportPng()
		));

		// Quick Max Y / Flat Strips controls
		addRenderableWidget(new SlateDropdown<>(
			x,
			y + 66,
			halfW,
			18,
			Arrays.asList(StaircaseHeightLimit.values()),
			this.session.heightLimit,
			limit -> Component.translatable("screen.mapart_in_game.editor.height_limit_button", Component.translatable(limit.getTranslationKey())),
			limit -> Component.translatable(limit.getTranslationKey()),
			limit -> {
				this.session.heightLimit = limit;
				rebuildVoxelGrid();
				refreshMaterialRows();
			},
			this::toggleDropdown
		));

		addRenderableWidget(new SlateButton(
			x + halfW + 4,
			y + 66,
			w - halfW - 4,
			18,
			getFlattenStripsLabel(),
			b -> {
				this.session.flattenSolidRuns = !this.session.flattenSolidRuns;
				b.setSelected(this.session.flattenSolidRuns);
				b.setMessage(getFlattenStripsLabel());
				rebuildConversion();
				refreshMaterialRows();
			}
		).withSelected(this.session.flattenSolidRuns));

		// Scrollable materials list
		int listY = y + 104;
		int listH = Math.max(36, this.leftColY + this.leftColH - 34 - listY);
		this.materialListWidget = new SlateScrollList<>(
			x,
			listY,
			w,
			listH,
			20,
			Component.empty(),
			this::renderMaterialRow,
			(row, idx) -> {}
		);
		addRenderableWidget(this.materialListWidget);
		refreshMaterialRows();
	}

	private void refreshMaterialRows() {
		if (this.materialListWidget == null || this.session.voxelGrid == null) {
			return;
		}
		List<MaterialRow> rows = new ArrayList<>();
		for (Map.Entry<Block, Integer> entry : this.session.voxelGrid.materialCounts().entrySet()) {
			rows.add(new MaterialRow(entry.getKey(), entry.getValue()));
		}
		this.materialListWidget.setItems(rows);
	}

	private void renderMaterialRow(
		GuiGraphicsExtractor graphics,
		MaterialRow row,
		int index,
		int x,
		int y,
		int w,
		int h,
		boolean hovered,
		boolean selected
	) {
		SlateTheme.drawCard(graphics, x, y, w, h, hovered ? SlateTheme.SURFACE_HOVER : SlateTheme.SURFACE_BG, SlateTheme.BORDER_SUBTLE);

		int textX = x + 4;
		ItemStack stack = new ItemStack(row.block());
		if (!stack.isEmpty()) {
			graphics.item(stack, textX, y + (h - 16) / 2);
			textX += 18;
		}

		String countText = row.count() + " (" + EditorSessionState.formatStackSummary(row.count()) + ")";
		int countW = this.font.width(countText);
		graphics.text(this.font, countText, x + w - countW - 6, y + (h - 8) / 2, SlateTheme.ACCENT_CYAN);

		int maxNameW = Math.max(12, w - (textX - x) - countW - 12);
		graphics.text(this.font, SlateTheme.ellipsize(this.font, row.block().getName(), maxNameW), textX, y + (h - 8) / 2, SlateTheme.TEXT_PRIMARY);
	}

	// =========================================================================
	// Rendering & Interactive Right Preview
	// =========================================================================

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		SlateTheme.drawCard(graphics, this.panelLeft, this.panelTop, this.panelWidth, this.panelHeight, SlateTheme.PANEL_BG, SlateTheme.BORDER_SUBTLE);
		graphics.text(this.font, this.title, this.panelLeft + 12, this.panelTop + 9, SlateTheme.TEXT_PRIMARY);

		SlateTheme.drawCard(graphics, this.leftColX, this.leftColY, this.leftColW, this.leftColH, SlateTheme.SURFACE_BG, SlateTheme.BORDER_SUBTLE);
		SlateTheme.drawCard(graphics, this.rightColX, this.rightColY, this.rightColW, this.rightColH, SlateTheme.SURFACE_BG, SlateTheme.BORDER_SUBTLE);

		Component stepTitle = Component.translatable(this.session.currentStep.translationKey());
		graphics.text(
			this.font,
			SlateTheme.ellipsize(this.font, stepTitle, this.leftColW - 16),
			this.leftColX + 8,
			this.leftColY + 8,
			SlateTheme.ACCENT_CYAN
		);

		String trimmedSource = SlateTheme.ellipsize(this.font, this.session.sourceName, Math.max(40, this.rightColW - 130));
		graphics.text(this.font, trimmedSource, this.rightColX + 8, this.rightColY + 9, SlateTheme.TEXT_SECONDARY);

		boolean dropdownOpen = this.activeDropdown != null && this.activeDropdown.isOpen();
		int bgMouseX = dropdownOpen ? -1 : mouseX;
		int bgMouseY = dropdownOpen ? -1 : mouseY;

		renderStepInfo(graphics);
		renderRightPreview(graphics, bgMouseX, bgMouseY);

		int statusX = this.panelLeft + 156;
		int statusMaxW = Math.max(20, this.panelWidth - 156 - 114);
		graphics.text(
			this.font,
			SlateTheme.ellipsize(this.font, this.session.statusMessage, statusMaxW),
			statusX,
			this.panelTop + this.panelHeight - 20,
			SlateTheme.TEXT_MUTED
		);

		super.extractRenderState(graphics, bgMouseX, bgMouseY, delta);
		if (dropdownOpen) {
			this.activeDropdown.renderMenuOverlay(graphics, mouseX, mouseY, this.height);
		}
	}

	private void renderStepInfo(GuiGraphicsExtractor graphics) {
		int x = this.leftColX + 8;
		int maxW = this.leftColW - 16;
		int bottomInfoY = this.leftColY + this.leftColH - 30;

		Component sourceText = Component.translatable(
			"screen.mapart_in_game.editor.source_info",
			SlateTheme.ellipsize(this.font, this.session.sourceName, Math.max(30, maxW - 70)),
			this.session.sourceImage.width(),
			this.session.sourceImage.height()
		);
		graphics.text(this.font, SlateTheme.ellipsize(this.font, sourceText, maxW), x, bottomInfoY, SlateTheme.TEXT_SECONDARY);

		if (this.session.finalResult != null) {
			Component resultText = Component.translatable(
				"screen.mapart_in_game.editor.result_info",
				this.session.finalResult.width(),
				this.session.finalResult.height(),
				this.session.finalResult.uniqueBlockCount(),
				this.session.activePalette.size(),
				this.allVanillaColors.size()
			);
			graphics.text(this.font, SlateTheme.ellipsize(this.font, resultText, maxW), x, bottomInfoY + 12, SlateTheme.TEXT_MUTED);
		}

		if (this.session.currentStep == EditorStep.EXPORT && this.session.voxelGrid != null) {
			Component dims = Component.translatable(
				"screen.mapart_in_game.editor.export_summary",
				this.session.voxelGrid.sizeX(),
				this.session.voxelGrid.sizeY(),
				this.session.voxelGrid.sizeZ(),
				this.session.voxelGrid.nonAirCount()
			);
			int color = this.session.voxelGrid.sizeY() > 320
				? SlateTheme.DANGER
				: (this.session.voxelGrid.sizeY() > 256 ? SlateTheme.WARNING : SlateTheme.SUCCESS);
			graphics.text(this.font, SlateTheme.ellipsize(this.font, dims, maxW), x, this.leftColY + 112, color);
		}
	}

	private PreviewBox computePreviewBox() {
		int pad = 8;
		int availW = Math.max(64, this.rightColW - pad * 2);
		int availH = Math.max(64, this.rightColH - 48);
		int boxSize = Math.min(availW, availH);
		int boxX = this.rightColX + (this.rightColW - boxSize) / 2;
		int boxY = this.rightColY + 26 + Math.max(0, (availH - boxSize) / 2);

		if (this.session.finalResult == null) {
			return new PreviewBox(boxX, boxY, boxSize, boxX, boxY, boxSize, boxSize, 0.0F, 1.0F, 0.0F, 1.0F);
		}

		int texW = this.session.finalResult.width();
		int texH = this.session.finalResult.height();
		double scale = Math.min((double) boxSize / texW, (double) boxSize / texH);
		int drawW = Math.max(1, (int) Math.round(texW * scale));
		int drawH = Math.max(1, (int) Math.round(texH * scale));
		int drawX = boxX + (boxSize - drawW) / 2;
		int drawY = boxY + (boxSize - drawH) / 2;

		double z = this.session.currentStep == EditorStep.PROCESS ? Math.max(1.0, Math.min(16.0, this.session.previewZoom)) : 1.0;
		double uvSize = 1.0 / z;
		double slack = 1.0 - uvSize;
		double u0 = slack * 0.5 * (1.0 + this.session.previewPanX);
		double v0 = slack * 0.5 * (1.0 + this.session.previewPanY);
		return new PreviewBox(
			boxX,
			boxY,
			boxSize,
			drawX,
			drawY,
			drawW,
			drawH,
			(float) u0,
			(float) (u0 + uvSize),
			(float) v0,
			(float) (v0 + uvSize)
		);
	}

	private void renderRightPreview(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		PreviewBox box = computePreviewBox();
		if (this.session.showPalettePreview) {
			renderPalettePreview(graphics, box.boxX(), box.boxY(), box.boxSize(), mouseX, mouseY);
			return;
		}

		SlateTheme.drawCard(graphics, box.boxX(), box.boxY(), box.boxSize(), box.boxSize(), EMPTY_CELL_ARGB, SlateTheme.BORDER_SUBTLE);
		if (this.session.finalResult == null || this.previewTexture == null) {
			return;
		}
		SlateTheme.drawCheckerboard(graphics, box.drawX(), box.drawY(), box.drawW(), box.drawH(), 6);

		boolean showCompare = this.session.currentStep == EditorStep.PROCESS
			&& this.session.compareBeforeAfter
			&& this.beforeTexture != null;

		if (showCompare) {
			int splitX = box.drawX() + (int) Math.round(box.drawW() * this.session.compareSplitRatio);
			graphics.enableScissor(box.drawX(), box.drawY(), splitX, box.drawY() + box.drawH());
			graphics.blit(BEFORE_TEXTURE_ID, box.drawX(), box.drawY(), box.drawX() + box.drawW(), box.drawY() + box.drawH(), box.u0(), box.u1(), box.v0(), box.v1());
			graphics.disableScissor();

			graphics.enableScissor(splitX, box.drawY(), box.drawX() + box.drawW(), box.drawY() + box.drawH());
			graphics.blit(PREVIEW_TEXTURE_ID, box.drawX(), box.drawY(), box.drawX() + box.drawW(), box.drawY() + box.drawH(), box.u0(), box.u1(), box.v0(), box.v1());
			graphics.disableScissor();

			graphics.fill(splitX, box.drawY(), splitX + 1, box.drawY() + box.drawH(), SlateTheme.ACCENT_CYAN);
		} else {
			graphics.blit(PREVIEW_TEXTURE_ID, box.drawX(), box.drawY(), box.drawX() + box.drawW(), box.drawY() + box.drawH(), box.u0(), box.u1(), box.v0(), box.v1());
		}

		graphics.outline(box.drawX(), box.drawY(), box.drawW(), box.drawH(), SlateTheme.BORDER_HOVER);

		updateHoveredArtPixel(box, mouseX, mouseY);
		if (this.session.currentStep == EditorStep.PROCESS
			&& this.session.processTab == ProcessTab.PIXELS
			&& this.hoveredArtPixelX >= 0
			&& this.session.activeTool != EditTool.PAN) {
			renderBrushCursorOverlay(graphics, box);
		}
		renderPreviewFooter(graphics);
	}

	private void renderBrushCursorOverlay(GuiGraphicsExtractor graphics, PreviewBox box) {
		if (this.session.finalResult == null) {
			return;
		}
		int artW = this.session.finalResult.width();
		int artH = this.session.finalResult.height();
		int r = (this.session.activeTool == EditTool.EYEDROPPER) ? 0 : this.session.brushRadius;
		int minPx = Math.max(0, this.hoveredArtPixelX - r);
		int maxPx = Math.min(artW - 1, this.hoveredArtPixelX + r);
		int minPy = Math.max(0, this.hoveredArtPixelY - r);
		int maxPy = Math.min(artH - 1, this.hoveredArtPixelY + r);

		double uSpan = Math.max(1e-6, box.u1() - box.u0());
		double vSpan = Math.max(1e-6, box.v1() - box.v0());
		int x0 = box.drawX() + (int) Math.floor(((minPx / (double) artW) - box.u0()) / uSpan * box.drawW());
		int x1 = box.drawX() + (int) Math.ceil((((maxPx + 1) / (double) artW) - box.u0()) / uSpan * box.drawW());
		int y0 = box.drawY() + (int) Math.floor(((minPy / (double) artH) - box.v0()) / vSpan * box.drawH());
		int y1 = box.drawY() + (int) Math.ceil((((maxPy + 1) / (double) artH) - box.v0()) / vSpan * box.drawH());

		x0 = Math.max(box.drawX(), x0);
		y0 = Math.max(box.drawY(), y0);
		x1 = Math.min(box.drawX() + box.drawW(), Math.max(x0 + 2, x1));
		y1 = Math.min(box.drawY() + box.drawH(), Math.max(y0 + 2, y1));
		graphics.outline(x0, y0, x1 - x0, y1 - y0, SlateTheme.ACCENT_CYAN);
	}

	private void updateHoveredArtPixel(PreviewBox box, int mouseX, int mouseY) {
		this.hoveredArtPixelX = -1;
		this.hoveredArtPixelY = -1;
		if (this.session.finalResult == null || !box.containsDraw(mouseX, mouseY)) {
			return;
		}
		double nx = (mouseX - box.drawX()) / (double) box.drawW();
		double ny = (mouseY - box.drawY()) / (double) box.drawH();
		double u = box.u0() + nx * (box.u1() - box.u0());
		double v = box.v0() + ny * (box.v1() - box.v0());
		this.hoveredArtPixelX = Math.max(0, Math.min(this.session.finalResult.width() - 1, (int) Math.floor(u * this.session.finalResult.width())));
		this.hoveredArtPixelY = Math.max(0, Math.min(this.session.finalResult.height() - 1, (int) Math.floor(v * this.session.finalResult.height())));
	}

	private void renderPreviewFooter(GuiGraphicsExtractor graphics) {
		int fx = this.rightColX + 8;
		int fy = this.rightColY + this.rightColH - 16;
		int maxW = this.rightColW - 16;

		if (this.hoveredArtPixelX >= 0 && this.session.finalResult != null) {
			PaletteShade shade = this.session.finalResult.pixelAt(this.hoveredArtPixelX, this.hoveredArtPixelY);
			String info;
			if (shade.isAir()) {
				info = "(" + this.hoveredArtPixelX + ", " + this.hoveredArtPixelY + ") "
					+ Component.translatable("screen.mapart_in_game.editor.empty_pixel").getString();
			} else if (shade.isMapTransparent()) {
				info = "(" + this.hoveredArtPixelX + ", " + this.hoveredArtPixelY + ") "
					+ shade.block().getName().getString() + " [" + Component.translatable("screen.mapart_in_game.editor.transparent_tag").getString() + "]";
			} else {
				info = "(" + this.hoveredArtPixelX + ", " + this.hoveredArtPixelY + ") " + shade.block().getName().getString() + " [" + shade.brightness().name() + "]";
			}
			graphics.text(this.font, SlateTheme.ellipsize(this.font, info, maxW), fx, fy, SlateTheme.TEXT_SECONDARY);
		} else if (this.session.currentStep == EditorStep.FRAMING) {
			graphics.text(
				this.font,
				SlateTheme.ellipsize(this.font, Component.translatable("screen.mapart_in_game.editor.framing_hint"), maxW),
				fx,
				fy,
				SlateTheme.TEXT_MUTED
			);
		} else if (this.session.currentStep == EditorStep.PROCESS) {
			String hintKey = this.session.processTab == ProcessTab.PIXELS
				? "screen.mapart_in_game.editor.pixel_hint." + this.session.activeTool.name().toLowerCase(Locale.ROOT)
				: "screen.mapart_in_game.editor.pixel_hint";
			graphics.text(
				this.font,
				SlateTheme.ellipsize(this.font, Component.translatable(hintKey), maxW),
				fx,
				fy,
				SlateTheme.TEXT_MUTED
			);
		}
	}

	private void renderPalettePreview(GuiGraphicsExtractor graphics, int x, int y, int boxSize, int mouseX, int mouseY) {
		int cols = 8;
		int cellSize = Math.max(6, boxSize / cols);
		int gridSize = cellSize * cols;
		int gridX = x + (boxSize - gridSize) / 2;
		int gridY = y;
		graphics.outline(gridX - 1, gridY - 1, gridSize + 2, gridSize + 2, SlateTheme.BORDER_SUBTLE);

		MapColor.Brightness brightness = this.session.staircaseMode ? MapColor.Brightness.HIGH : MapColor.Brightness.NORMAL;
		int hoveredColorId = -1;
		BlockPaletteEntry hoveredEntry = null;

		for (int i = 0; i < MapColorPalette.MAX_MAP_COLOR_ID; i++) {
			int col = i % cols;
			int row = i / cols;
			int cx = gridX + col * cellSize;
			int cy = gridY + row * cellSize;

			int baseArgb = MapColorPalette.getARGB(i, brightness, EMPTY_CELL_ARGB);
			Optional<BlockPaletteEntry> entryOpt = this.session.activePalette.getEntry(i);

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
			graphics.text(this.font, SlateTheme.ellipsize(this.font, blockName, Math.max(20, maxW - 22)), x + 20, y + 2, SlateTheme.TEXT_PRIMARY);

			Identifier blockId = BuiltInRegistries.BLOCK.getKey(block);
			List<Component> tooltip = new ArrayList<>();
			tooltip.add(blockName.copy().withStyle(ChatFormatting.WHITE));
			tooltip.add(Component.literal(blockId + " • MapColor #" + hoveredColorId).withStyle(ChatFormatting.GRAY));
			int extraCount = hoveredEntry.availableBlocks().size() - 1;
			if (extraCount > 0) {
				tooltip.add(Component.translatable("screen.mapart_in_game.editor.tooltip_alternatives", extraCount).withStyle(ChatFormatting.DARK_GRAY));
			}
			graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
			return;
		}

		if (hoveredColorId > 0 && MapColorPalette.getARGB(hoveredColorId, MapColor.Brightness.NORMAL, EMPTY_CELL_ARGB) != EMPTY_CELL_ARGB) {
			graphics.text(this.font, SlateTheme.ellipsize(this.font, Component.translatable("screen.mapart_in_game.editor.hover_excluded", hoveredColorId), maxW), x, y + 2, SlateTheme.TEXT_MUTED);
			graphics.setComponentTooltipForNextFrame(this.font, List.of(Component.translatable("screen.mapart_in_game.editor.tooltip_excluded", hoveredColorId).withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
		} else {
			graphics.text(this.font, SlateTheme.ellipsize(this.font, Component.translatable("screen.mapart_in_game.editor.hover_hint"), maxW), x, y + 2, SlateTheme.TEXT_MUTED);
		}
	}

	// =========================================================================
	// Mouse & Keyboard Interaction (Crop Pan/Zoom, Pixel Paint, Undo/Redo)
	// =========================================================================

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (this.activeDropdown != null && this.activeDropdown.isOpen()) {
			boolean handled = this.activeDropdown.handleMenuMouseClicked(event, this.height);
			if (!this.activeDropdown.isOpen()) {
				this.activeDropdown = null;
			}
			return handled;
		}
		if (super.mouseClicked(event, doubleClick)) {
			return true;
		}
		if (this.session.showPalettePreview) {
			return false;
		}
		PreviewBox box = computePreviewBox();
		if (!box.containsDraw(event.x(), event.y())) {
			return false;
		}

		int button = event.button();
		if (button == InputConstants.MOUSE_BUTTON_MIDDLE) {
			if (this.session.currentStep == EditorStep.FRAMING || this.session.currentStep == EditorStep.PROCESS) {
				this.middlePanningPreview = true;
				return true;
			}
			return false;
		}

		if (button != InputConstants.MOUSE_BUTTON_LEFT) {
			return false;
		}

		if (this.session.currentStep == EditorStep.FRAMING) {
			this.draggingPreview = true;
			return true;
		}

		if (this.session.currentStep == EditorStep.PROCESS) {
			if (this.session.compareBeforeAfter) {
				this.draggingPreview = true;
				updateCompareSplit(box, event.x());
				return true;
			}
			updateHoveredArtPixel(box, (int) event.x(), (int) event.y());
			if (this.session.processTab == ProcessTab.PIXELS && this.hoveredArtPixelX >= 0) {
				switch (this.session.activeTool) {
					case PAN -> {
						this.draggingPreview = true;
						return true;
					}
					case EYEDROPPER -> {
						if (this.session.finalResult != null) {
							this.session.brushShade = this.session.finalResult.pixelAt(this.hoveredArtPixelX, this.hoveredArtPixelY);
							this.session.activeTool = EditTool.BRUSH;
							rebuildWidgetsForStep();
						}
						return true;
					}
					case BRUSH -> {
						this.paintingStroke = true;
						this.session.editLayer.beginStroke();
						this.session.editLayer.paintBrush(this.hoveredArtPixelX, this.hoveredArtPixelY, this.session.brushRadius, this.session.brushShade);
						applyEditLayerQuick();
						return true;
					}
					case ERASER -> {
						this.paintingStroke = true;
						this.session.editLayer.beginStroke();
						this.session.editLayer.eraseBrush(this.hoveredArtPixelX, this.hoveredArtPixelY, this.session.brushRadius);
						applyEditLayerQuick();
						return true;
					}
				}
			}
			this.draggingPreview = true;
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
		if (this.activeDropdown != null && this.activeDropdown.isOpen()) {
			return this.activeDropdown.handleMenuMouseDragged(event, this.height);
		}
		if (super.mouseDragged(event, dragX, dragY)) {
			return true;
		}
		PreviewBox box = computePreviewBox();
		if (this.middlePanningPreview) {
			return panPreviewByDrag(box, dragX, dragY);
		}
		if (this.paintingStroke && this.session.currentStep == EditorStep.PROCESS) {
			updateHoveredArtPixel(box, (int) event.x(), (int) event.y());
			if (this.hoveredArtPixelX >= 0) {
				if (this.session.activeTool == EditTool.BRUSH) {
					this.session.editLayer.paintBrush(this.hoveredArtPixelX, this.hoveredArtPixelY, this.session.brushRadius, this.session.brushShade);
					applyEditLayerQuick();
				} else if (this.session.activeTool == EditTool.ERASER) {
					this.session.editLayer.eraseBrush(this.hoveredArtPixelX, this.hoveredArtPixelY, this.session.brushRadius);
					applyEditLayerQuick();
				}
			}
			return true;
		}
		if (this.draggingPreview) {
			if (this.session.currentStep == EditorStep.PROCESS && this.session.compareBeforeAfter) {
				updateCompareSplit(box, event.x());
				return true;
			}
			return panPreviewByDrag(box, dragX, dragY);
		}
		return false;
	}

	private boolean panPreviewByDrag(PreviewBox box, double dragX, double dragY) {
		if (this.session.currentStep == EditorStep.FRAMING) {
			double factor = 2.0 / Math.max(32.0, box.drawW());
			this.session.panX = Math.max(-1.0, Math.min(1.0, this.session.panX - dragX * factor));
			this.session.panY = Math.max(-1.0, Math.min(1.0, this.session.panY - dragY * factor));
			rebuildConversion();
			return true;
		}
		if (this.session.currentStep == EditorStep.PROCESS && this.session.previewZoom > 1.0) {
			double denomX = Math.max(8.0, box.drawW() * (this.session.previewZoom - 1.0));
			double denomY = Math.max(8.0, box.drawH() * (this.session.previewZoom - 1.0));
			this.session.previewPanX = Math.max(-1.0, Math.min(1.0, this.session.previewPanX - dragX * (2.0 / denomX)));
			this.session.previewPanY = Math.max(-1.0, Math.min(1.0, this.session.previewPanY - dragY * (2.0 / denomY)));
			return true;
		}
		return false;
	}

	@Override
	public boolean mouseReleased(MouseButtonEvent event) {
		if (this.activeDropdown != null && this.activeDropdown.isOpen()) {
			return this.activeDropdown.handleMenuMouseReleased();
		}
		boolean handled = false;
		if (this.paintingStroke) {
			this.paintingStroke = false;
			this.session.editLayer.endStroke();
			rebuildVoxelGrid();
			if (this.session.currentStep == EditorStep.PROCESS && this.session.processTab == ProcessTab.PIXELS) {
				rebuildWidgetsForStep();
			}
			handled = true;
		}
		if (this.draggingPreview || this.middlePanningPreview) {
			this.draggingPreview = false;
			this.middlePanningPreview = false;
			handled = true;
		}
		return super.mouseReleased(event) || handled;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (this.activeDropdown != null && this.activeDropdown.isOpen()) {
			return this.activeDropdown.handleMenuMouseScrolled(mouseX, mouseY, scrollY, this.height);
		}
		if (super.mouseScrolled(mouseX, mouseY, scrollX, scrollY)) {
			return true;
		}
		if (this.session.showPalettePreview) {
			return false;
		}
		PreviewBox box = computePreviewBox();
		if (!box.containsDraw(mouseX, mouseY)) {
			return false;
		}
		if (this.session.currentStep == EditorStep.FRAMING) {
			double nextZoom = Math.max(1.0, Math.min(8.0, this.session.zoom + scrollY * 0.25));
			this.session.zoom = Math.round(nextZoom * 10.0) / 10.0;
			if (this.framingZoomSlider != null) {
				this.framingZoomSlider.setValue(this.session.zoom, false);
			}
			rebuildConversion();
			return true;
		}
		if (this.session.currentStep == EditorStep.PROCESS) {
			double factor = scrollY > 0 ? 1.25 : 0.8;
			this.session.previewZoom = Math.max(1.0, Math.min(16.0, Math.round(this.session.previewZoom * factor * 10.0) / 10.0));
			if (this.session.processTab == ProcessTab.PIXELS) {
				rebuildWidgetsForStep();
			}
			return true;
		}
		return false;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (this.activeDropdown != null && this.activeDropdown.isOpen()) {
			if (event.key() == InputConstants.KEY_ESCAPE) {
				closeActiveDropdown();
				return true;
			}
		}
		if (super.keyPressed(event)) {
			return true;
		}
		if (event.hasControlDown()) {
			if (event.key() == InputConstants.KEY_Z) {
				if (performUndo()) {
					return true;
				}
			} else if (event.key() == InputConstants.KEY_Y) {
				if (performRedo()) {
					return true;
				}
			}
		}
		return false;
	}

	private void updateCompareSplit(PreviewBox box, double mouseX) {
		double ratio = (mouseX - box.drawX()) / Math.max(1.0, box.drawW());
		this.session.compareSplitRatio = Math.max(0.05, Math.min(0.95, ratio));
	}

	private boolean performUndo() {
		if (!this.session.editLayer.undo()) {
			return false;
		}
		applyEditLayerQuick();
		rebuildVoxelGrid();
		if (this.session.currentStep == EditorStep.PROCESS && this.session.processTab == ProcessTab.PIXELS) {
			rebuildWidgetsForStep();
		}
		return true;
	}

	private boolean performRedo() {
		if (!this.session.editLayer.redo()) {
			return false;
		}
		applyEditLayerQuick();
		rebuildVoxelGrid();
		if (this.session.currentStep == EditorStep.PROCESS && this.session.processTab == ProcessTab.PIXELS) {
			rebuildWidgetsForStep();
		}
		return true;
	}

	// =========================================================================
	// Conversion, File I/O, and Texture Sync
	// =========================================================================

	@Override
	public void onFilesDrop(List<Path> files) {
		for (Path file : files) {
			if (GalleryFileScanner.isSupportedImageFile(file)) {
				loadImageFile(file);
				return;
			}
			if (GalleryFileScanner.isLitematicFile(file)) {
				loadLitematicFile(file);
				return;
			}
		}
		this.session.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_unsupported_file");
	}

	private void setMapGrid(int newWide, int newHigh) {
		this.session.mapsWide = Math.max(1, Math.min(MAX_MAP_GRID, newWide));
		this.session.mapsHigh = Math.max(1, Math.min(MAX_MAP_GRID, newHigh));
		this.session.editLayer = this.session.editLayer.resized(this.session.mapsWide * 128, this.session.mapsHigh * 128);
		syncAutoExportFileName();
		rebuildConversion();
	}

	private void rebuildConversion() {
		ConversionOptions options = ConversionOptions.builder(this.session.activePalette)
			.mapGrid(this.session.mapsWide, this.session.mapsHigh)
			.scaleMode(this.session.scaleMode)
			.backgroundFill(this.session.backgroundFill)
			.zoom(this.session.zoom)
			.pan(this.session.panX, this.session.panY)
			.autoTrim(this.session.autoTrim)
			.staircaseMode(this.session.staircaseMode)
			.dithering(this.session.dithering)
			.ditheringStrength(this.session.ditheringStrength)
			.colorMetric(this.session.colorMetric)
			.adjustments(this.session.brightness, this.session.contrast, this.session.saturation)
			.denoiseJpeg(this.session.denoiseJpeg)
			.flattenSolidRuns(this.session.flattenSolidRuns)
			.build();

		this.session.preparedBeforeImage = MapArtConverter.prepareInputImage(this.session.sourceImage, options);
		this.session.baseConversion = MapArtConverter.convert(this.session.sourceImage, options);
		if (this.session.editLayer.width() != this.session.baseConversion.width()
			|| this.session.editLayer.height() != this.session.baseConversion.height()) {
			this.session.editLayer = this.session.editLayer.resized(this.session.baseConversion.width(), this.session.baseConversion.height());
		}
		this.session.finalResult = this.session.editLayer.applyTo(this.session.baseConversion);
		rebuildVoxelGrid();
		updateBeforeTexture(this.session.preparedBeforeImage);
	}

	private VoxelBuildOptions currentVoxelOptions() {
		return new VoxelBuildOptions(
			this.session.includeNoobLine,
			this.session.noobLineBlock,
			this.session.supportBlock,
			this.session.supportMode,
			this.session.heightLimit.maxBlocks()
		);
	}

	private void applyEditLayerQuick() {
		if (this.session.baseConversion == null) {
			return;
		}
		this.session.finalResult = this.session.editLayer.applyTo(this.session.baseConversion);
		MapArtConversionResult effective = MapArtVoxelGrid.computeEffectiveConversion(
			this.session.finalResult,
			currentVoxelOptions()
		);
		updatePreviewTexture(effective);
	}

	private void rebuildVoxelGrid() {
		if (this.session.finalResult == null) {
			return;
		}
		this.session.voxelGrid = MapArtVoxelGrid.build(this.session.finalResult, currentVoxelOptions());
		updatePreviewTexture(this.session.voxelGrid.effectiveConversion());
	}

	private void syncPreviewTextures() {
		if (this.session.voxelGrid != null) {
			updatePreviewTexture(this.session.voxelGrid.effectiveConversion());
		} else if (this.session.finalResult != null) {
			updatePreviewTexture(this.session.finalResult);
		}
		if (this.session.preparedBeforeImage != null) {
			updateBeforeTexture(this.session.preparedBeforeImage);
		}
	}

	private void updatePreviewTexture(MapArtConversionResult result) {
		this.previewTexture = uploadTexture(this.previewTexture, PREVIEW_TEXTURE_ID, "mapart_in_game_preview", result.width(), result.height(), result.copyPreviewArgb());
	}

	private void updateBeforeTexture(PixelImage image) {
		if (image == null) {
			return;
		}
		this.beforeTexture = uploadTexture(this.beforeTexture, BEFORE_TEXTURE_ID, "mapart_in_game_before", image.width(), image.height(), image.copyPixels());
	}

	private DynamicTexture uploadTexture(DynamicTexture existing, Identifier texId, String debugName, int w, int h, int[] argb) {
		if (this.minecraft == null) {
			return existing;
		}
		boolean recreate = existing == null
			|| existing.getPixels() == null
			|| existing.getPixels().getWidth() != w
			|| existing.getPixels().getHeight() != h;
		DynamicTexture target = existing;
		if (recreate) {
			releaseTexture(existing, texId);
			target = new DynamicTexture(() -> debugName, w, h, false);
			this.minecraft.getTextureManager().register(texId, target);
		}
		NativeImage pixels = target.getPixels();
		if (pixels != null) {
			for (int y = 0; y < h; y++) {
				for (int x = 0; x < w; x++) {
					pixels.setPixel(x, y, argb[y * w + x]);
				}
			}
			target.upload();
		}
		return target;
	}

	private void releaseTexture(DynamicTexture tex, Identifier texId) {
		if (tex != null) {
			if (this.minecraft != null) {
				this.minecraft.getTextureManager().release(texId);
			}
			tex.close();
		}
	}

	private Path getInputFolderPath() {
		return this.minecraft.gameDirectory.toPath().resolve(MapArtInGameMod.MOD_ID).resolve("input");
	}

	private Path getSchematicsFolderPath() {
		return this.minecraft.gameDirectory.toPath().resolve("schematics");
	}

	private void openActiveGalleryFolder() {
		Path dir = this.session.galleryTab == GalleryTab.SCHEMATICS ? getSchematicsFolderPath() : getInputFolderPath();
		try {
			Files.createDirectories(dir);
			String target = dir.toAbsolutePath().toString();
			switch (Util.getPlatform()) {
				case WINDOWS -> new ProcessBuilder("explorer.exe", target).start();
				case OSX -> new ProcessBuilder("open", target).start();
				default -> new ProcessBuilder("xdg-open", target).start();
			}
			this.session.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_folder_opened");
		} catch (IOException ex) {
			MapArtInGameMod.LOGGER.warn("Failed to open folder {}", dir, ex);
			this.session.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_load_error", ex.getMessage());
		}
	}

	private void loadImageFile(Path file) {
		try {
			this.session.sourceImage = PixelImage.loadPreservingAlpha(file);
			this.session.sourceName = file.getFileName().toString();
			this.session.loadedSchematicPath = null;
			this.session.importedFromLitematic = false;
			this.session.overwriteExisting = false;
			this.session.customExportName = false;
			syncAutoExportFileName();
			this.session.editLayer.clearAll();
			this.session.showPalettePreview = false;
			rebuildConversion();
			rebuildWidgetsForStep();
			this.session.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_loaded", this.session.sourceName);
		} catch (IOException ex) {
			MapArtInGameMod.LOGGER.warn("Failed to load image {}", file, ex);
			this.session.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_load_error", ex.getMessage());
		}
	}

	private void loadLitematicFile(Path file) {
		try {
			LitematicImporter.ImportedLitematic imported = LitematicImporter.read(file);
			this.session.sourceImage = imported.previewImage();
			this.session.sourceName = file.getFileName().toString();
			this.session.loadedSchematicPath = file;
			this.session.importedFromLitematic = true;
			this.session.overwriteExisting = false;
			this.session.mapsWide = Math.max(1, Math.min(MAX_MAP_GRID, imported.mapsWide()));
			this.session.mapsHigh = Math.max(1, Math.min(MAX_MAP_GRID, imported.mapsHigh()));
			this.session.activePalette = imported.reconstructedPalette();
			this.session.staircaseMode = imported.staircaseMode();
			this.session.includeNoobLine = imported.hasNoobLine();
			this.session.customExportName = true;
			this.session.exportFileName = sanitizeFileStem(stripExtension(this.session.sourceName));
			this.session.scaleMode = ScaleMode.STRETCH;
			this.session.zoom = 1.0;
			this.session.panX = 0.0;
			this.session.panY = 0.0;
			this.session.editLayer = new PixelEditLayer(imported.conversionResult().width(), imported.conversionResult().height());
			this.session.preparedBeforeImage = imported.previewImage();
			this.session.baseConversion = imported.conversionResult();
			this.session.finalResult = imported.conversionResult();
			this.session.showPalettePreview = false;
			rebuildVoxelGrid();
			updateBeforeTexture(this.session.preparedBeforeImage);
			rebuildWidgetsForStep();
			this.session.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_loaded", this.session.sourceName);
		} catch (IOException ex) {
			MapArtInGameMod.LOGGER.warn("Failed to import litematic {}", file, ex);
			this.session.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_load_error", ex.getMessage());
		}
	}

	private void copyMaterialsToClipboard() {
		if (this.minecraft == null || this.session.voxelGrid == null) {
			return;
		}
		StringBuilder sb = new StringBuilder();
		sb.append("MapArt ").append(this.session.mapsWide).append('x').append(this.session.mapsHigh)
			.append(" (").append(this.session.voxelGrid.sizeX()).append('x')
			.append(this.session.voxelGrid.sizeY()).append('x')
			.append(this.session.voxelGrid.sizeZ()).append(")\n");
		for (Map.Entry<Block, Integer> entry : this.session.voxelGrid.materialCounts().entrySet()) {
			sb.append("- ").append(entry.getKey().getName().getString())
				.append(": ").append(entry.getValue())
				.append(" (").append(EditorSessionState.formatStackSummary(entry.getValue())).append(")\n");
		}
		this.minecraft.keyboardHandler.setClipboard(sb.toString());
		this.session.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_copied");
	}

	private String defaultAutoExportStem() {
		String stem = sanitizeFileStem(stripExtension(this.session.sourceName));
		if (stem.isEmpty()) {
			stem = "mapart";
		}
		String modeTag = this.session.staircaseMode ? "3d" : "2d";
		return stem + "_" + this.session.mapsWide + "x" + this.session.mapsHigh + "_" + modeTag;
	}

	private void syncAutoExportFileName() {
		if (!this.session.customExportName) {
			this.session.exportFileName = defaultAutoExportStem();
		}
	}

	private String resolveExportStem() {
		String raw = sanitizeFileStem(this.session.exportFileName);
		return raw.isEmpty() ? defaultAutoExportStem() : raw;
	}

	private String buildOutputFileName(String ext) {
		return resolveExportStem() + ext;
	}

	private void exportLitematic() {
		if (this.session.finalResult == null || this.minecraft == null) {
			return;
		}
		Path outputFile;
		String displayFileName;
		if (this.session.overwriteExisting && this.session.loadedSchematicPath != null) {
			outputFile = this.session.loadedSchematicPath;
			displayFileName = outputFile.getFileName().toString();
		} else {
			displayFileName = buildOutputFileName(".litematic");
			outputFile = getSchematicsFolderPath().resolve(displayFileName);
		}
		String author = this.minecraft.getUser().getName();
		String schematicName = resolveExportStem();
		VoxelBuildOptions voxelOptions = new VoxelBuildOptions(
			this.session.includeNoobLine,
			this.session.noobLineBlock,
			this.session.supportBlock,
			this.session.supportMode,
			this.session.heightLimit.maxBlocks()
		);

		try {
			LitematicExporter.export(this.session.finalResult, voxelOptions, outputFile, schematicName, author, this.session.sourceName);
			this.session.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_exported", displayFileName);
		} catch (IOException ex) {
			MapArtInGameMod.LOGGER.warn("Failed to export litematic to {}", outputFile, ex);
			this.session.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_export_error", ex.getMessage());
		}
	}

	private void exportVanillaNbt() {
		if (this.session.voxelGrid == null || this.minecraft == null) {
			return;
		}
		String fileName = buildOutputFileName(".nbt");
		Path outputFile = getSchematicsFolderPath().resolve(fileName);
		try {
			VanillaStructureExporter.exportGrid(this.session.voxelGrid, outputFile);
			this.session.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_exported", fileName);
		} catch (IOException ex) {
			MapArtInGameMod.LOGGER.warn("Failed to export structure nbt to {}", outputFile, ex);
			this.session.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_export_error", ex.getMessage());
		}
	}

	private void exportPng() {
		if (this.session.finalResult == null || this.minecraft == null) {
			return;
		}
		MapArtConversionResult toExport = this.session.voxelGrid != null
			? this.session.voxelGrid.effectiveConversion()
			: this.session.finalResult;
		String fileName = buildOutputFileName(".png");
		Path outputFile = this.minecraft.gameDirectory.toPath()
			.resolve(MapArtInGameMod.MOD_ID)
			.resolve("exports")
			.resolve(fileName);
		try {
			PngMapExporter.export(toExport, outputFile);
			this.session.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_exported_png", fileName);
		} catch (IOException ex) {
			MapArtInGameMod.LOGGER.warn("Failed to export png to {}", outputFile, ex);
			this.session.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_export_error", ex.getMessage());
		}
	}

	private static String sanitizeFileStem(String raw) {
		return LitematicExporter.sanitizeFileName(raw);
	}

	private static String stripExtension(String name) {
		int dot = name.lastIndexOf('.');
		return dot > 0 ? name.substring(0, dot) : name;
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
		return Component.translatable(
			this.session.staircaseMode
				? "screen.mapart_in_game.editor.mode_staircase"
				: "screen.mapart_in_game.editor.mode_flat"
		);
	}

	private Component getPresetLabel() {
		return Component.translatable(
			"screen.mapart_in_game.editor.preset_button",
			Component.translatable(this.session.selectedPreset.getTranslationKey()),
			this.session.activePalette.size()
		);
	}

	private Component getTargetVersionLabel() {
		return Component.translatable("screen.mapart_in_game.palette.version_button", this.session.targetVersion.id());
	}

	private Component getDitheringLabel() {
		return Component.translatable(
			"screen.mapart_in_game.editor.dithering_button",
			Component.translatable(this.session.dithering.getTranslationKey())
		);
	}

	private Component getMetricLabel() {
		return Component.translatable(
			"screen.mapart_in_game.editor.metric_button",
			Component.translatable(this.session.colorMetric.getTranslationKey())
		);
	}

	private Component getDenoiseLabel() {
		return Component.translatable(
			this.session.denoiseJpeg
				? "screen.mapart_in_game.editor.denoise_on"
				: "screen.mapart_in_game.editor.denoise_off"
		);
	}

	private Component getScaleLabel() {
		return Component.translatable(
			"screen.mapart_in_game.editor.scale_button",
			Component.translatable(this.session.scaleMode.getTranslationKey())
		);
	}

	private Component getBackgroundLabel() {
		return Component.translatable(
			"screen.mapart_in_game.editor.background_button",
			Component.translatable(this.session.backgroundFill.getTranslationKey())
		);
	}

	private Component getAutoTrimLabel() {
		return Component.translatable(
			this.session.autoTrim
				? "screen.mapart_in_game.editor.autotrim_on"
				: "screen.mapart_in_game.editor.autotrim_off"
		);
	}

	private Component getSupportModeLabel() {
		return Component.translatable(
			"screen.mapart_in_game.editor.support_mode_button",
			Component.translatable(this.session.supportMode.getTranslationKey())
		);
	}

	private Component getNoobLineLabel() {
		return Component.translatable(
			this.session.includeNoobLine
				? "screen.mapart_in_game.editor.noob_line_on"
				: "screen.mapart_in_game.editor.noob_line_off"
		);
	}

	private Component getHeightLimitLabel() {
		return Component.translatable(
			"screen.mapart_in_game.editor.height_limit_button",
			Component.translatable(this.session.heightLimit.getTranslationKey())
		);
	}

	private Component getFlattenStripsLabel() {
		return Component.translatable(
			this.session.flattenSolidRuns
				? "screen.mapart_in_game.editor.flatten_strips_on"
				: "screen.mapart_in_game.editor.flatten_strips_off"
		);
	}

	private Component getShadeShortLabel(MapColor.Brightness brightness) {
		return Component.translatable("screen.mapart_in_game.editor.shade." + brightness.name().toLowerCase(Locale.ROOT));
	}

	private Component getViewToggleLabel() {
		return Component.translatable(
			this.session.showPalettePreview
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
		releaseTexture(this.previewTexture, PREVIEW_TEXTURE_ID);
		this.previewTexture = null;
		releaseTexture(this.beforeTexture, BEFORE_TEXTURE_ID);
		this.beforeTexture = null;
		this.scanner.releaseAll(this.minecraft);
		super.removed();
	}

	@Override
	public void onClose() {
		closeActiveDropdown();
		this.minecraft.setScreenAndShow(this.parent);
	}
}
