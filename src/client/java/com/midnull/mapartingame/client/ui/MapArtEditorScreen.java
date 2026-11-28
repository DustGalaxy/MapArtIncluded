package com.midnull.mapartingame.client.ui;

import com.midnull.mapartingame.MapArtInGameMod;
import com.midnull.mapartingame.client.MapArtInGameClient;
import com.midnull.mapartingame.client.ui.EditorSessionState.EditTool;
import com.midnull.mapartingame.client.ui.EditorSessionState.GalleryTab;
import com.midnull.mapartingame.client.ui.EditorSessionState.ProcessTab;
import com.midnull.mapartingame.client.ui.PreviewViewportMath.PreviewBox;
import com.midnull.mapartingame.client.ui.panels.EditorPanelHost;
import com.midnull.mapartingame.client.ui.panels.EditorStepPanel;
import com.midnull.mapartingame.client.ui.panels.ExportStepPanel;
import com.midnull.mapartingame.client.ui.panels.FramingStepPanel;
import com.midnull.mapartingame.client.ui.panels.GalleryStepPanel;
import com.midnull.mapartingame.client.ui.panels.PaletteStepPanel;
import com.midnull.mapartingame.client.ui.panels.ProcessStepPanel;
import com.midnull.mapartingame.client.ui.slate.EditorStep;
import com.midnull.mapartingame.client.ui.slate.SlateButton;
import com.midnull.mapartingame.client.ui.slate.SlateDropdown;
import com.midnull.mapartingame.client.ui.slate.SlateIcon;
import com.midnull.mapartingame.client.ui.slate.SlateTheme;
import com.midnull.mapartingame.client.ui.slate.StepBarWidget;
import com.midnull.mapartingame.config.UiTheme;
import com.midnull.mapartingame.convert.MapArtConversionResult;
import com.midnull.mapartingame.convert.PaletteShade;
import com.midnull.mapartingame.convert.PixelImage;
import com.midnull.mapartingame.palette.BlockPaletteEntry;
import com.midnull.mapartingame.palette.MapColorPalette;
import com.midnull.mapartingame.schematic.LitematicImporter;
import com.midnull.mapartingame.schematic.MapArtVoxelGrid;
import com.midnull.mapartingame.schematic.TiledZipExporter.TiledExportSummary;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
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
import net.minecraft.world.level.material.MapColor;

/**
 * 5-step MapArt editor screen shell coordinating modular step panels, preview rendering,
 * input handling, and {@link EditorSessionController}.
 */
public class MapArtEditorScreen extends Screen implements EditorPanelHost {
	private static final int HEADER_THEME_DROPDOWN_W = 136;
	private static final Identifier PREVIEW_TEXTURE_ID = MapArtInGameMod.id("textures/gui/editor_preview.png");
	private static final Identifier BEFORE_TEXTURE_ID = MapArtInGameMod.id("textures/gui/editor_before.png");

	private final Screen parent;
	private final EditorSessionState session = EditorSessionState.getInstance();
	private final EditorSessionController controller = new EditorSessionController(this.session);
	private final GalleryFileScanner scanner = new GalleryFileScanner();
	private final List<MapColor> allVanillaColors = MapColorPalette.getAvailableColors();
	private final FramingStepPanel framingPanel = new FramingStepPanel();
	private final Map<EditorStep, EditorStepPanel> stepPanels = new EnumMap<>(EditorStep.class);

	private DynamicTexture previewTexture;
	private DynamicTexture beforeTexture;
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
		super(Component.translatable("screen.map_art_included.editor.title"));
		this.parent = parent;
		this.stepPanels.put(EditorStep.GALLERY, new GalleryStepPanel());
		this.stepPanels.put(EditorStep.FRAMING, this.framingPanel);
		this.stepPanels.put(EditorStep.PALETTE, new PaletteStepPanel());
		this.stepPanels.put(EditorStep.PROCESS, new ProcessStepPanel());
		this.stepPanels.put(EditorStep.EXPORT, new ExportStepPanel());
	}

	@Override
	protected void init() {
		computeLayout();
		if (this.session.finalResult == null) {
			this.controller.rebuildConversion();
		}
		syncTextures();
		rebuildWidgets();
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

	@Override
	public void rebuildWidgets() {
		clearWidgets();
		closeActiveDropdown();

		int pad = 12;
		int closeX = this.panelLeft + this.panelWidth - pad - 20;
		int themeX = closeX - 4 - HEADER_THEME_DROPDOWN_W;

		addRenderableWidget(new SlateDropdown<>(
			themeX,
			this.panelTop + 6,
			HEADER_THEME_DROPDOWN_W,
			16,
			Arrays.asList(UiTheme.values()),
			SlateTheme.currentTheme(),
			theme -> Component.translatable("screen.map_art_included.theme.button", Component.translatable(theme.translationKey())),
			theme -> Component.translatable(theme.translationKey()),
			theme -> {
				MapArtInGameClient.applyAndSaveTheme(theme);
				this.session.statusMessage = Component.translatable(
					"screen.map_art_included.editor.status_theme",
					Component.translatable(theme.translationKey())
				);
			},
			this::toggleDropdown
		).withLeadingIcon(SlateIcon.PALETTE_THEME)
			.withOptionLeadingRenderer((graphics, theme, sx, sy, size) -> SlateTheme.drawThemeSwatch(graphics, sx, sy, size, theme))
			.withTooltip(Component.translatable("screen.map_art_included.theme.tooltip")));

		addRenderableWidget(new SlateButton(
			closeX,
			this.panelTop + 6,
			20,
			16,
			Component.empty(),
			button -> onClose()
		).withUiIcon(SlateIcon.CLOSE)
			.withTooltip(Component.translatable("screen.map_art_included.nav.close")));

		addRenderableWidget(new StepBarWidget(
			this.panelLeft + pad,
			this.panelTop + 26,
			this.panelWidth - pad * 2,
			22,
			this.session.currentStep,
			this::selectStep
		));

		EditorStepPanel activePanel = this.stepPanels.get(this.session.currentStep);
		if (activePanel != null) {
			activePanel.buildWidgets(this, this.leftColX, this.leftColY, this.leftColW, this.leftColH);
		}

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

		int bottomY = this.panelTop + this.panelHeight - 26;
		SlateButton backButton = new SlateButton(
			this.panelLeft + pad,
			bottomY,
			66,
			20,
			Component.translatable("screen.map_art_included.nav.back"),
			button -> selectStep(this.session.currentStep.previous())
		).withUiIcon(SlateIcon.CHEVRON_LEFT);
		backButton.active = this.session.currentStep.hasPrevious();
		addRenderableWidget(backButton);

		addRenderableWidget(new SlateButton(
			this.panelLeft + pad + 70,
			bottomY,
			70,
			20,
			Component.translatable("screen.map_art_included.nav.reset"),
			button -> {
				this.controller.resetSession();
				syncTextures();
				rebuildWidgets();
			}
		).withUiIcon(SlateIcon.RESET));

		boolean isFinal = !this.session.currentStep.hasNext();
		Component nextLabel = isFinal
			? Component.translatable("screen.map_art_included.editor.export_litematic")
			: Component.translatable("screen.map_art_included.nav.next");
		addRenderableWidget(new SlateButton(
			this.panelLeft + this.panelWidth - pad - 114,
			bottomY,
			114,
			20,
			nextLabel,
			button -> {
				if (isFinal) {
					exportFormat("litematic");
				} else {
					selectStep(this.session.currentStep.next());
				}
			}
		).withAccent(true)
			.withUiIcon(isFinal ? SlateIcon.STEP_EXPORT : SlateIcon.CHEVRON_RIGHT));
	}

	private void selectStep(EditorStep step) {
		if (this.controller.selectStep(step)) {
			rebuildWidgets();
		}
	}

	@Override
	public void toggleDropdown(SlateDropdown<?> dropdown) {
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
	// EditorPanelHost implementation
	// =========================================================================

	@Override
	public <T extends AbstractWidget> T addWidget(T widget) {
		return addRenderableWidget(widget);
	}

	@Override
	public Font font() {
		return this.font;
	}

	@Override
	public Minecraft minecraft() {
		return this.minecraft;
	}

	@Override
	public EditorSessionController controller() {
		return this.controller;
	}

	@Override
	public EditorSessionState session() {
		return this.session;
	}

	@Override
	public GalleryFileScanner scanner() {
		return this.scanner;
	}

	@Override
	public List<MapColor> allVanillaColors() {
		return this.allVanillaColors;
	}

	@Override
	public Path inputFolder() {
		return this.minecraft.gameDirectory.toPath().resolve(MapArtInGameMod.MOD_ID).resolve("input");
	}

	@Override
	public Path schematicsFolder() {
		return this.minecraft.gameDirectory.toPath().resolve("schematics");
	}

	@Override
	public void setFocusedWidget(GuiEventListener listener) {
		setFocused(listener);
	}

	@Override
	public double scaledMouseX() {
		return this.minecraft.mouseHandler.xpos() * (double) this.width / Math.max(1, this.minecraft.getWindow().getScreenWidth());
	}

	@Override
	public void openActiveGalleryFolder() {
		Path dir = this.session.galleryTab == GalleryTab.SCHEMATICS ? schematicsFolder() : inputFolder();
		try {
			Files.createDirectories(dir);
			String target = dir.toAbsolutePath().toString();
			switch (Util.getPlatform()) {
				case WINDOWS -> new ProcessBuilder("explorer.exe", target).start();
				case OSX -> new ProcessBuilder("open", target).start();
				default -> new ProcessBuilder("xdg-open", target).start();
			}
			this.session.statusMessage = Component.translatable("screen.map_art_included.editor.status_folder_opened");
		} catch (IOException ex) {
			MapArtInGameMod.LOGGER.warn("Failed to open folder {}", dir, ex);
			this.session.statusMessage = Component.translatable("screen.map_art_included.editor.status_load_error", ex.getMessage());
		}
	}

	@Override
	public void loadImageFile(Path file) {
		try {
			PixelImage image = PixelImage.loadPreservingAlpha(file);
			this.controller.loadImage(image, file.getFileName().toString());
			syncTextures();
			rebuildWidgets();
		} catch (IOException ex) {
			MapArtInGameMod.LOGGER.warn("Failed to load image {}", file, ex);
			this.session.statusMessage = Component.translatable("screen.map_art_included.editor.status_load_error", ex.getMessage());
		}
	}

	@Override
	public void loadLitematicFile(Path file) {
		try {
			LitematicImporter.ImportedLitematic imported = LitematicImporter.read(file);
			this.controller.applyImportedSchematic(imported, file);
			syncTextures();
			rebuildWidgets();
		} catch (IOException ex) {
			MapArtInGameMod.LOGGER.warn("Failed to import litematic {}", file, ex);
			this.session.statusMessage = Component.translatable("screen.map_art_included.editor.status_load_error", ex.getMessage());
		}
	}

	@Override
	public void exportFormat(String formatId) {
		if (this.session.finalResult == null || this.minecraft == null) {
			return;
		}
		Path targetDir = "png".equals(formatId)
			? this.minecraft.gameDirectory.toPath().resolve(MapArtInGameMod.MOD_ID).resolve("exports")
			: schematicsFolder();
		try {
			Path exported = this.controller.export(formatId, targetDir, this.minecraft.getUser().getName());
			String fileName = exported.getFileName().toString();
			String msgKey = "png".equals(formatId)
				? "screen.map_art_included.editor.status_exported_png"
				: "screen.map_art_included.editor.status_exported";
			this.session.statusMessage = Component.translatable(msgKey, fileName);
		} catch (IOException ex) {
			MapArtInGameMod.LOGGER.warn("Failed to export format {}", formatId, ex);
			String err = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
			this.session.statusMessage = Component.translatable("screen.map_art_included.editor.status_export_error", err);
		}
	}

	@Override
	public void exportTiledZip() {
		if (this.session.finalResult == null || this.minecraft == null) {
			return;
		}
		Path targetDir = "png".equals(this.session.tileZipFormatId)
			? this.minecraft.gameDirectory.toPath().resolve(MapArtInGameMod.MOD_ID).resolve("exports")
			: schematicsFolder();
		try {
			TiledExportSummary summary = this.controller.exportTiledZip(targetDir, this.minecraft.getUser().getName());
			String zipName = summary.zipFile().getFileName().toString();
			this.session.statusMessage = Component.translatable(
				"screen.map_art_included.editor.status_exported_zip",
				summary.tileCount(),
				zipName
			);
		} catch (IOException ex) {
			MapArtInGameMod.LOGGER.warn("Failed to export 1x1 zip", ex);
			String err = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
			this.session.statusMessage = Component.translatable("screen.map_art_included.editor.status_export_error", err);
		}
	}

	@Override
	public void copyMaterialsToClipboard() {
		if (this.minecraft == null || this.session.voxelGrid == null) {
			return;
		}
		this.minecraft.keyboardHandler.setClipboard(this.controller.formatMaterialClipboardSummary());
		this.session.statusMessage = Component.translatable("screen.map_art_included.editor.status_copied");
	}

	// =========================================================================
	// Rendering & Interactive Right Preview
	// =========================================================================

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		SlateTheme.drawPanel(graphics, this.panelLeft, this.panelTop, this.panelWidth, this.panelHeight);
		int titleMaxW = Math.max(40, this.panelWidth - 24 - 20 - 4 - HEADER_THEME_DROPDOWN_W - 8);
		SlateTheme.drawText(
			graphics,
			this.font,
			SlateTheme.ellipsize(this.font, this.title, titleMaxW),
			this.panelLeft + 12,
			this.panelTop + 9,
			SlateTheme.TEXT_PRIMARY
		);

		SlateTheme.drawCard(graphics, this.leftColX, this.leftColY, this.leftColW, this.leftColH, SlateTheme.SURFACE_BG, SlateTheme.BORDER_SUBTLE);
		SlateTheme.drawCard(graphics, this.rightColX, this.rightColY, this.rightColW, this.rightColH, SlateTheme.SURFACE_BG, SlateTheme.BORDER_SUBTLE);

		Component stepTitle = Component.translatable(this.session.currentStep.translationKey());
		SlateTheme.drawText(
			graphics,
			this.font,
			SlateTheme.ellipsize(this.font, stepTitle, this.leftColW - 16),
			this.leftColX + 8,
			this.leftColY + 8,
			SlateTheme.ACCENT_CYAN
		);

		String trimmedSource = SlateTheme.ellipsize(this.font, this.session.sourceName, Math.max(40, this.rightColW - 130));
		SlateTheme.drawText(graphics, this.font, trimmedSource, this.rightColX + 8, this.rightColY + 9, SlateTheme.TEXT_SECONDARY);

		boolean dropdownOpen = this.activeDropdown != null && this.activeDropdown.isOpen();
		int bgMouseX = dropdownOpen ? -1 : mouseX;
		int bgMouseY = dropdownOpen ? -1 : mouseY;

		renderStepInfo(graphics);
		renderRightPreview(graphics, bgMouseX, bgMouseY);

		int statusX = this.panelLeft + 162;
		int statusMaxW = Math.max(20, this.panelWidth - 162 - 130);
		SlateTheme.drawText(
			graphics,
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
		if (this.leftColH < 172 && (this.session.currentStep == EditorStep.PROCESS || this.session.currentStep == EditorStep.EXPORT)) {
			return;
		}
		int x = this.leftColX + 8;
		int maxW = this.leftColW - 16;
		int bottomInfoY = this.leftColY + this.leftColH - 30;

		Component sourceText = Component.translatable(
			"screen.map_art_included.editor.source_info",
			SlateTheme.ellipsize(this.font, this.session.sourceName, Math.max(30, maxW - 70)),
			this.session.sourceImage.width(),
			this.session.sourceImage.height()
		);
		SlateTheme.drawText(graphics, this.font, SlateTheme.ellipsize(this.font, sourceText, maxW), x, bottomInfoY, SlateTheme.TEXT_SECONDARY);

		if (this.session.finalResult != null) {
			Component resultText = Component.translatable(
				"screen.map_art_included.editor.result_info",
				this.session.finalResult.width(),
				this.session.finalResult.height(),
				this.session.finalResult.uniqueBlockCount(),
				this.session.activePalette.size(),
				this.allVanillaColors.size()
			);
			SlateTheme.drawText(graphics, this.font, SlateTheme.ellipsize(this.font, resultText, maxW), x, bottomInfoY + 12, SlateTheme.TEXT_MUTED);
		}

		if (this.session.currentStep == EditorStep.EXPORT && this.session.voxelGrid != null && this.leftColH >= 186) {
			Component dims = Component.translatable(
				"screen.map_art_included.editor.export_summary",
				this.session.voxelGrid.sizeX(),
				this.session.voxelGrid.sizeY(),
				this.session.voxelGrid.sizeZ(),
				this.session.voxelGrid.nonAirCount()
			);
			int color = this.session.voxelGrid.sizeY() > 320
				? SlateTheme.DANGER
				: (this.session.voxelGrid.sizeY() > 256 ? SlateTheme.WARNING : SlateTheme.SUCCESS);
			SlateTheme.drawText(graphics, this.font, SlateTheme.ellipsize(this.font, dims, maxW), x, this.leftColY + 134, color);
		}
	}

	private PreviewBox computePreviewBox() {
		int artW = this.session.finalResult != null ? this.session.finalResult.width() : 0;
		int artH = this.session.finalResult != null ? this.session.finalResult.height() : 0;
		return PreviewViewportMath.computePreviewBox(
			this.rightColX,
			this.rightColY,
			this.rightColW,
			this.rightColH,
			artW,
			artH,
			this.session.currentStep == EditorStep.PROCESS,
			this.session.previewZoom,
			this.session.previewPanX,
			this.session.previewPanY
		);
	}

	private void renderRightPreview(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		PreviewBox box = computePreviewBox();
		if (this.session.showPalettePreview) {
			renderPalettePreview(graphics, box.boxX(), box.boxY(), box.boxSize(), mouseX, mouseY);
			return;
		}

		SlateTheme.drawCard(graphics, box.boxX(), box.boxY(), box.boxSize(), box.boxSize(), SlateTheme.INPUT_BG, SlateTheme.BORDER_SUBTLE);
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
		int x0 = Math.max(box.drawX(), box.drawX() + (int) Math.floor(((minPx / (double) artW) - box.u0()) / uSpan * box.drawW()));
		int x1 = Math.min(box.drawX() + box.drawW(), Math.max(x0 + 2, box.drawX() + (int) Math.ceil((((maxPx + 1) / (double) artW) - box.u0()) / uSpan * box.drawW())));
		int y0 = Math.max(box.drawY(), box.drawY() + (int) Math.floor(((minPy / (double) artH) - box.v0()) / vSpan * box.drawH()));
		int y1 = Math.min(box.drawY() + box.drawH(), Math.max(y0 + 2, box.drawY() + (int) Math.ceil((((maxPy + 1) / (double) artH) - box.v0()) / vSpan * box.drawH())));
		graphics.outline(x0, y0, x1 - x0, y1 - y0, SlateTheme.ACCENT_CYAN);
	}

	private void updateHoveredArtPixel(PreviewBox box, int mouseX, int mouseY) {
		int artW = this.session.finalResult != null ? this.session.finalResult.width() : 0;
		int artH = this.session.finalResult != null ? this.session.finalResult.height() : 0;
		int[] coords = PreviewViewportMath.screenToArtPixel(box, artW, artH, mouseX, mouseY);
		if (coords == null) {
			this.hoveredArtPixelX = -1;
			this.hoveredArtPixelY = -1;
		} else {
			this.hoveredArtPixelX = coords[0];
			this.hoveredArtPixelY = coords[1];
		}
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
					+ Component.translatable("screen.map_art_included.editor.empty_pixel").getString();
			} else if (shade.isMapTransparent()) {
				info = "(" + this.hoveredArtPixelX + ", " + this.hoveredArtPixelY + ") "
					+ shade.block().getName().getString() + " [" + Component.translatable("screen.map_art_included.editor.transparent_tag").getString() + "]";
			} else {
				info = "(" + this.hoveredArtPixelX + ", " + this.hoveredArtPixelY + ") " + shade.block().getName().getString() + " [" + shade.brightness().name() + "]";
			}
			SlateTheme.drawText(graphics, this.font, SlateTheme.ellipsize(this.font, info, maxW), fx, fy, SlateTheme.TEXT_SECONDARY);
		} else if (this.session.currentStep == EditorStep.FRAMING) {
			SlateTheme.drawText(
				graphics,
				this.font,
				SlateTheme.ellipsize(this.font, Component.translatable("screen.map_art_included.editor.framing_hint"), maxW),
				fx,
				fy,
				SlateTheme.TEXT_MUTED
			);
		} else if (this.session.currentStep == EditorStep.PROCESS) {
			String hintKey = this.session.processTab == ProcessTab.PIXELS
				? "screen.map_art_included.editor.pixel_hint." + this.session.activeTool.name().toLowerCase(Locale.ROOT)
				: "screen.map_art_included.editor.pixel_hint";
			SlateTheme.drawText(
				graphics,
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
		int emptyCellArgb = SlateTheme.INPUT_BG;

		for (int i = 0; i < MapColorPalette.MAX_MAP_COLOR_ID; i++) {
			int col = i % cols;
			int row = i / cols;
			int cx = gridX + col * cellSize;
			int cy = gridY + row * cellSize;

			int baseArgb = MapColorPalette.getARGB(i, brightness, 0);
			Optional<BlockPaletteEntry> entryOpt = this.session.activePalette.getEntry(i);

			if (baseArgb == 0) {
				graphics.fill(cx, cy, cx + cellSize, cy + cellSize, emptyCellArgb);
			} else if (entryOpt.isPresent()) {
				graphics.fill(cx, cy, cx + cellSize, cy + cellSize, baseArgb);
			} else {
				graphics.fill(cx, cy, cx + cellSize, cy + cellSize, dimArgb(baseArgb));
				if (cellSize >= 10) {
					int inset = Math.max(3, cellSize / 3);
					graphics.fill(cx + inset, cy + inset, cx + cellSize - inset, cy + cellSize - inset, emptyCellArgb);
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
				int swatch = MapColorPalette.getARGB(hoveredColorId, MapColor.Brightness.NORMAL, SlateTheme.INPUT_BG);
				graphics.fill(x + 2, y + 2, x + 14, y + 14, swatch);
				graphics.outline(x + 2, y + 2, 12, 12, SlateTheme.BORDER_HOVER);
			}

			Component blockName = block.getName();
			SlateTheme.drawText(graphics, this.font, SlateTheme.ellipsize(this.font, blockName, Math.max(20, maxW - 22)), x + 20, y + 2, SlateTheme.TEXT_PRIMARY);

			Identifier blockId = BuiltInRegistries.BLOCK.getKey(block);
			List<Component> tooltip = new ArrayList<>();
			tooltip.add(blockName.copy().withStyle(ChatFormatting.WHITE));
			tooltip.add(Component.literal(blockId + " • MapColor #" + hoveredColorId).withStyle(ChatFormatting.GRAY));
			int extraCount = hoveredEntry.availableBlocks().size() - 1;
			if (extraCount > 0) {
				tooltip.add(Component.translatable("screen.map_art_included.editor.tooltip_alternatives", extraCount).withStyle(ChatFormatting.DARK_GRAY));
			}
			graphics.setComponentTooltipForNextFrame(this.font, tooltip, mouseX, mouseY);
			return;
		}

		if (hoveredColorId > 0 && MapColorPalette.getARGB(hoveredColorId, MapColor.Brightness.NORMAL, 0) != 0) {
			SlateTheme.drawText(graphics, this.font, SlateTheme.ellipsize(this.font, Component.translatable("screen.map_art_included.editor.hover_excluded", hoveredColorId), maxW), x, y + 2, SlateTheme.TEXT_MUTED);
			graphics.setComponentTooltipForNextFrame(this.font, List.of(Component.translatable("screen.map_art_included.editor.tooltip_excluded", hoveredColorId).withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
		} else {
			SlateTheme.drawText(graphics, this.font, SlateTheme.ellipsize(this.font, Component.translatable("screen.map_art_included.editor.hover_hint"), maxW), x, y + 2, SlateTheme.TEXT_MUTED);
		}
	}

	// =========================================================================
	// Mouse & Keyboard Interaction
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
				this.session.compareSplitRatio = PreviewViewportMath.computeCompareSplit(box, event.x());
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
						if (this.controller.pickEyedropperAt(this.hoveredArtPixelX, this.hoveredArtPixelY)) {
							rebuildWidgets();
						}
						return true;
					}
					case BRUSH -> {
						this.paintingStroke = true;
						this.session.editLayer.beginStroke();
						this.session.editLayer.paintBrush(this.hoveredArtPixelX, this.hoveredArtPixelY, this.session.brushRadius, this.session.brushShade);
						updateQuickPreviewTexture();
						return true;
					}
					case ERASER -> {
						this.paintingStroke = true;
						this.session.editLayer.beginStroke();
						this.session.editLayer.eraseBrush(this.hoveredArtPixelX, this.hoveredArtPixelY, this.session.brushRadius);
						updateQuickPreviewTexture();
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
					updateQuickPreviewTexture();
				} else if (this.session.activeTool == EditTool.ERASER) {
					this.session.editLayer.eraseBrush(this.hoveredArtPixelX, this.hoveredArtPixelY, this.session.brushRadius);
					updateQuickPreviewTexture();
				}
			}
			return true;
		}
		if (this.draggingPreview) {
			if (this.session.currentStep == EditorStep.PROCESS && this.session.compareBeforeAfter) {
				this.session.compareSplitRatio = PreviewViewportMath.computeCompareSplit(box, event.x());
				return true;
			}
			return panPreviewByDrag(box, dragX, dragY);
		}
		return false;
	}

	private boolean panPreviewByDrag(PreviewBox box, double dragX, double dragY) {
		if (this.session.currentStep == EditorStep.FRAMING) {
			this.session.panX = PreviewViewportMath.panFraming(this.session.panX, dragX, box.drawW());
			this.session.panY = PreviewViewportMath.panFraming(this.session.panY, dragY, box.drawH());
			this.controller.rebuildConversion();
			syncTextures();
			return true;
		}
		if (this.session.currentStep == EditorStep.PROCESS && this.session.previewZoom > 1.0) {
			this.session.previewPanX = PreviewViewportMath.panPreview(this.session.previewPanX, dragX, box.drawW(), this.session.previewZoom);
			this.session.previewPanY = PreviewViewportMath.panPreview(this.session.previewPanY, dragY, box.drawH(), this.session.previewZoom);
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
			this.controller.rebuildVoxelGrid();
			syncTextures();
			if (this.session.currentStep == EditorStep.PROCESS && this.session.processTab == ProcessTab.PIXELS) {
				rebuildWidgets();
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
			this.session.zoom = PreviewViewportMath.zoomFramingStep(this.session.zoom, scrollY);
			this.framingPanel.syncZoomSlider(this.session.zoom);
			this.controller.rebuildConversion();
			syncTextures();
			return true;
		}
		if (this.session.currentStep == EditorStep.PROCESS) {
			this.session.previewZoom = PreviewViewportMath.zoomPreviewStep(this.session.previewZoom, scrollY);
			if (this.session.processTab == ProcessTab.PIXELS) {
				rebuildWidgets();
			}
			return true;
		}
		return false;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (this.activeDropdown != null && this.activeDropdown.isOpen() && event.key() == InputConstants.KEY_ESCAPE) {
			closeActiveDropdown();
			return true;
		}
		if (super.keyPressed(event)) {
			return true;
		}
		if (event.hasControlDown()) {
			if (event.key() == InputConstants.KEY_Z && this.controller.performUndo()) {
				syncTextures();
				if ((this.session.currentStep == EditorStep.PROCESS && this.session.processTab == ProcessTab.PIXELS)
					|| this.session.currentStep == EditorStep.EXPORT) {
					rebuildWidgets();
				}
				return true;
			}
			if (event.key() == InputConstants.KEY_Y && this.controller.performRedo()) {
				syncTextures();
				if ((this.session.currentStep == EditorStep.PROCESS && this.session.processTab == ProcessTab.PIXELS)
					|| this.session.currentStep == EditorStep.EXPORT) {
					rebuildWidgets();
				}
				return true;
			}
		}
		return false;
	}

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
		this.session.statusMessage = Component.translatable("screen.map_art_included.editor.status_unsupported_file");
	}

	// =========================================================================
	// Texture Upload & Lifecycle
	// =========================================================================

	private void updateQuickPreviewTexture() {
		MapArtConversionResult effective = this.controller.applyEditLayerQuick();
		if (effective != null) {
			updatePreviewTexture(effective);
		}
	}

	@Override
	public void syncTextures() {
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
		this.previewTexture = uploadTexture(this.previewTexture, PREVIEW_TEXTURE_ID, "map_art_included_preview", result.width(), result.height(), result.copyPreviewArgb());
	}

	private void updateBeforeTexture(PixelImage image) {
		if (image == null) {
			return;
		}
		this.beforeTexture = uploadTexture(this.beforeTexture, BEFORE_TEXTURE_ID, "map_art_included_before", image.width(), image.height(), image.copyPixels());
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

	private static int dimArgb(int argb) {
		int a = (argb >>> 24) & 0xFF;
		int r = ((argb >>> 16) & 0xFF) / 3;
		int g = ((argb >>> 8) & 0xFF) / 3;
		int b = (argb & 0xFF) / 3;
		return (a << 24) | (r << 16) | (g << 8) | b;
	}

	private Component getViewToggleLabel() {
		return Component.translatable(
			this.session.showPalettePreview
				? "screen.map_art_included.editor.view_palette"
				: "screen.map_art_included.editor.view_art"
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
