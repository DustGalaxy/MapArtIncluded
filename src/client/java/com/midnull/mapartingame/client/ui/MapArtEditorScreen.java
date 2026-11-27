package com.midnull.mapartingame.client.ui;

import com.midnull.mapartingame.MapArtInGameMod;
import com.midnull.mapartingame.convert.DitheringAlgorithm;
import com.midnull.mapartingame.convert.MapArtConversionResult;
import com.midnull.mapartingame.convert.MapArtConverter;
import com.midnull.mapartingame.convert.PixelImage;
import com.midnull.mapartingame.convert.ScaleMode;
import com.midnull.mapartingame.palette.BlockPalette;
import com.midnull.mapartingame.palette.BlockPaletteEntry;
import com.midnull.mapartingame.palette.BlockPalettePreset;
import com.midnull.mapartingame.palette.BlockPalettePresets;
import com.midnull.mapartingame.palette.MapColorPalette;
import com.midnull.mapartingame.schematic.LitematicExporter;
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
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.MapColor;

/**
 * Main in-game UI screen for configuring map art settings, previewing conversions, and exporting .litematic files.
 */
public class MapArtEditorScreen extends Screen {
	private static final int PANEL_WIDTH = 420;
	private static final int PANEL_HEIGHT = 276;
	private static final int PREVIEW_SIZE = 160;
	private static final int MAX_MAP_GRID = 4;
	private static final int EMPTY_CELL_ARGB = 0xFF171A22;
	private static final Identifier PREVIEW_TEXTURE_ID = MapArtInGameMod.id("textures/gui/editor_preview.png");

	private final Screen parent;
	private final int totalVanillaColors;

	private boolean staircaseMode = true;
	private BlockPalettePreset selectedPreset = BlockPalettePreset.EVERYTHING;
	private BlockPalette activePalette = BlockPalettePresets.get(this.selectedPreset);
	private DitheringAlgorithm dithering = DitheringAlgorithm.FLOYD_STEINBERG;
	private ScaleMode scaleMode = ScaleMode.FIT_CONTAIN;
	private int mapsWide = 1;
	private int mapsHigh = 1;
	private boolean showArtPreview = true;

	private PixelImage sourceImage = PixelImage.createSampleGradient(128, 128);
	private String sourceName = "sample_gradient";
	private int inputFolderIndex = -1;
	private MapArtConversionResult conversionResult;
	private DynamicTexture previewTexture;
	private Component statusMessage = Component.translatable("screen.mapart_in_game.editor.status_drop_hint");

	public MapArtEditorScreen(Screen parent) {
		super(Component.translatable("screen.mapart_in_game.editor.title"));
		this.parent = parent;
		this.totalVanillaColors = MapColorPalette.getAvailableColors().size();
	}

	@Override
	protected void init() {
		int panelLeft = (this.width - PANEL_WIDTH) / 2;
		int panelTop = (this.height - PANEL_HEIGHT) / 2;
		int controlsX = panelLeft + 16;
		int buttonWidth = 210;
		int halfWidth = 103;
		int rightHalfX = controlsX + halfWidth + 4;
		int previewX = panelLeft + PANEL_WIDTH - PREVIEW_SIZE - 16;

		this.addRenderableWidget(Button.builder(
				getModeLabel(),
				button -> {
					this.staircaseMode = !this.staircaseMode;
					button.setMessage(getModeLabel());
					rebuildConversion();
				})
			.bounds(controlsX, panelTop + 36, buttonWidth, Button.DEFAULT_HEIGHT)
			.build());

		this.addRenderableWidget(Button.builder(
				getPresetLabel(),
				button -> {
					this.selectedPreset = this.selectedPreset.next();
					this.activePalette = BlockPalettePresets.get(this.selectedPreset);
					button.setMessage(getPresetLabel());
					rebuildConversion();
				})
			.bounds(controlsX, panelTop + 60, buttonWidth, Button.DEFAULT_HEIGHT)
			.build());

		this.addRenderableWidget(Button.builder(
				getDitheringLabel(),
				button -> {
					this.dithering = this.dithering.next();
					button.setMessage(getDitheringLabel());
					rebuildConversion();
				})
			.bounds(controlsX, panelTop + 84, buttonWidth, Button.DEFAULT_HEIGHT)
			.build());

		this.addRenderableWidget(Button.builder(
				getWidthLabel(),
				button -> {
					this.mapsWide = (this.mapsWide % MAX_MAP_GRID) + 1;
					button.setMessage(getWidthLabel());
					rebuildConversion();
				})
			.bounds(controlsX, panelTop + 108, halfWidth, Button.DEFAULT_HEIGHT)
			.build());

		this.addRenderableWidget(Button.builder(
				getHeightLabel(),
				button -> {
					this.mapsHigh = (this.mapsHigh % MAX_MAP_GRID) + 1;
					button.setMessage(getHeightLabel());
					rebuildConversion();
				})
			.bounds(rightHalfX, panelTop + 108, halfWidth, Button.DEFAULT_HEIGHT)
			.build());

		this.addRenderableWidget(Button.builder(
				getScaleLabel(),
				button -> {
					this.scaleMode = this.scaleMode.next();
					button.setMessage(getScaleLabel());
					rebuildConversion();
				})
			.bounds(controlsX, panelTop + 132, halfWidth, Button.DEFAULT_HEIGHT)
			.build());

		this.addRenderableWidget(Button.builder(
				Component.translatable("screen.mapart_in_game.editor.cycle_image"),
				button -> cycleInputFolderImage())
			.bounds(rightHalfX, panelTop + 132, halfWidth, Button.DEFAULT_HEIGHT)
			.build());

		this.addRenderableWidget(Button.builder(
				Component.translatable("screen.mapart_in_game.editor.open_folder"),
				button -> openInputFolder())
			.bounds(controlsX, panelTop + 156, halfWidth, Button.DEFAULT_HEIGHT)
			.build());

		this.addRenderableWidget(Button.builder(
				Component.translatable("screen.mapart_in_game.editor.export_litematic"),
				button -> exportLitematic())
			.bounds(rightHalfX, panelTop + 156, halfWidth, Button.DEFAULT_HEIGHT)
			.build());

		this.addRenderableWidget(Button.builder(
				getViewToggleLabel(),
				button -> {
					this.showArtPreview = !this.showArtPreview;
					button.setMessage(getViewToggleLabel());
				})
			.bounds(previewX, panelTop + 36 + PREVIEW_SIZE + 6, PREVIEW_SIZE, Button.DEFAULT_HEIGHT)
			.build());

		this.addRenderableWidget(Button.builder(
				CommonComponents.GUI_DONE,
				button -> this.onClose())
			.bounds((this.width - Button.DEFAULT_WIDTH) / 2, panelTop + PANEL_HEIGHT - 28, Button.DEFAULT_WIDTH, Button.DEFAULT_HEIGHT)
			.build());

		if (this.conversionResult == null || this.previewTexture == null) {
			rebuildConversion();
		}
	}

	@Override
	public void onFilesDrop(List<Path> files) {
		for (Path file : files) {
			if (isSupportedImageFile(file)) {
				loadImageFile(file);
				return;
			}
		}
		this.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_unsupported_file");
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		int panelLeft = (this.width - PANEL_WIDTH) / 2;
		int panelTop = (this.height - PANEL_HEIGHT) / 2;
		int controlsX = panelLeft + 16;
		int previewX = panelLeft + PANEL_WIDTH - PREVIEW_SIZE - 16;
		int previewY = panelTop + 36;

		// Semi-transparent dark card background with border
		graphics.fill(panelLeft, panelTop, panelLeft + PANEL_WIDTH, panelTop + PANEL_HEIGHT, 0xCC14161D);
		graphics.outline(panelLeft, panelTop, PANEL_WIDTH, PANEL_HEIGHT, 0xFF4B5568);

		graphics.centeredText(this.font, this.title, this.width / 2, panelTop + 12, 0xFFFFFFFF);

		String trimmedSource = this.font.plainSubstrByWidth(this.sourceName, 145);
		Component sourceText = Component.translatable(
			"screen.mapart_in_game.editor.source_info",
			trimmedSource,
			this.sourceImage.width(),
			this.sourceImage.height()
		);
		graphics.text(this.font, sourceText, controlsX, panelTop + 184, 0xFFD5DCE8);

		if (this.conversionResult != null) {
			Component resultText = Component.translatable(
				"screen.mapart_in_game.editor.result_info",
				this.conversionResult.width(),
				this.conversionResult.height(),
				this.conversionResult.uniqueBlockCount(),
				this.activePalette.size(),
				this.totalVanillaColors
			);
			graphics.text(this.font, resultText, controlsX, panelTop + 198, 0xFFB8C2D1);
		}

		graphics.textWithWordWrap(this.font, this.statusMessage, controlsX, panelTop + 214, 210, 0xFF8C9BB2);

		if (this.showArtPreview) {
			renderArtPreview(graphics, previewX, previewY);
		} else {
			renderPalettePreview(graphics, previewX, previewY, mouseX, mouseY);
		}

		super.extractRenderState(graphics, mouseX, mouseY, delta);
	}

	private void renderArtPreview(GuiGraphicsExtractor graphics, int x, int y) {
		graphics.fill(x, y, x + PREVIEW_SIZE, y + PREVIEW_SIZE, EMPTY_CELL_ARGB);
		graphics.outline(x - 1, y - 1, PREVIEW_SIZE + 2, PREVIEW_SIZE + 2, 0xFF4B5568);

		if (this.conversionResult == null || this.previewTexture == null) {
			return;
		}

		int texW = this.conversionResult.width();
		int texH = this.conversionResult.height();
		double scale = Math.min((double) PREVIEW_SIZE / texW, (double) PREVIEW_SIZE / texH);
		int drawW = Math.max(1, (int) Math.round(texW * scale));
		int drawH = Math.max(1, (int) Math.round(texH * scale));
		int drawX = x + (PREVIEW_SIZE - drawW) / 2;
		int drawY = y + (PREVIEW_SIZE - drawH) / 2;

		graphics.blit(PREVIEW_TEXTURE_ID, drawX, drawY, drawX + drawW, drawY + drawH, 0.0F, 1.0F, 0.0F, 1.0F);
		graphics.outline(drawX, drawY, drawW, drawH, 0x66FFFFFF);
	}

	private void renderPalettePreview(GuiGraphicsExtractor graphics, int x, int y, int mouseX, int mouseY) {
		graphics.outline(x - 1, y - 1, PREVIEW_SIZE + 2, PREVIEW_SIZE + 2, 0xFF4B5568);

		int cols = 8;
		int cellSize = PREVIEW_SIZE / cols;
		MapColor.Brightness brightness = this.staircaseMode
			? MapColor.Brightness.HIGH
			: MapColor.Brightness.NORMAL;

		int hoveredColorId = -1;
		BlockPaletteEntry hoveredEntry = null;

		for (int i = 0; i < MapColorPalette.MAX_MAP_COLOR_ID; i++) {
			int col = i % cols;
			int row = i / cols;
			int cx = x + col * cellSize;
			int cy = y + row * cellSize;

			int baseArgb = MapColorPalette.getARGB(i, brightness, EMPTY_CELL_ARGB);
			Optional<BlockPaletteEntry> entryOpt = this.activePalette.getEntry(i);

			if (baseArgb == EMPTY_CELL_ARGB) {
				graphics.fill(cx, cy, cx + cellSize, cy + cellSize, EMPTY_CELL_ARGB);
			} else if (entryOpt.isPresent()) {
				graphics.fill(cx, cy, cx + cellSize, cy + cellSize, baseArgb);
			} else {
				graphics.fill(cx, cy, cx + cellSize, cy + cellSize, dimArgb(baseArgb));
				graphics.fill(cx + 6, cy + 6, cx + cellSize - 6, cy + cellSize - 6, EMPTY_CELL_ARGB);
			}

			if (mouseX >= cx && mouseX < cx + cellSize && mouseY >= cy && mouseY < cy + cellSize) {
				hoveredColorId = i;
				hoveredEntry = entryOpt.orElse(null);
				graphics.outline(cx, cy, cellSize, cellSize, 0xFFFFFFFF);
			}
		}

		renderHoveredBlockInfo(graphics, x, y + PREVIEW_SIZE + 30, hoveredColorId, hoveredEntry, mouseX, mouseY);
	}

	private void renderHoveredBlockInfo(
		GuiGraphicsExtractor graphics,
		int x,
		int y,
		int hoveredColorId,
		BlockPaletteEntry hoveredEntry,
		int mouseX,
		int mouseY
	) {
		if (hoveredEntry != null) {
			Block block = hoveredEntry.selectedBlock();
			ItemStack stack = new ItemStack(block);
			if (!stack.isEmpty()) {
				graphics.item(stack, x, y);
			} else {
				int swatch = MapColorPalette.getARGB(hoveredColorId, MapColor.Brightness.NORMAL, EMPTY_CELL_ARGB);
				graphics.fill(x + 2, y + 2, x + 14, y + 14, swatch);
				graphics.outline(x + 2, y + 2, 12, 12, 0xFF4B5568);
			}

			Component blockName = block.getName();
			String trimmedName = this.font.plainSubstrByWidth(blockName.getString(), PREVIEW_SIZE - 22);
			graphics.text(this.font, trimmedName, x + 20, y + 4, 0xFFE5EAF2);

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
				Component.translatable("screen.mapart_in_game.editor.hover_excluded", hoveredColorId),
				x,
				y + 4,
				0xFF7D889B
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
				Component.translatable("screen.mapart_in_game.editor.hover_hint"),
				x,
				y + 4,
				0xFF7D889B
			);
		}
	}

	private void rebuildConversion() {
		this.conversionResult = MapArtConverter.convert(
			this.sourceImage,
			this.mapsWide,
			this.mapsHigh,
			this.scaleMode,
			this.activePalette,
			this.staircaseMode,
			this.dithering
		);
		updatePreviewTexture(this.conversionResult);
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
			this.showArtPreview = true;
			rebuildConversion();
			this.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_loaded", this.sourceName);
		} catch (IOException ex) {
			MapArtInGameMod.LOGGER.warn("Failed to load image {}", file, ex);
			this.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_load_error", ex.getMessage());
		}
	}

	private void exportLitematic() {
		if (this.conversionResult == null || this.minecraft == null) {
			return;
		}
		String baseName = stripExtension(this.sourceName).replaceAll("[^a-zA-Z0-9._-]", "_");
		if (baseName.isEmpty()) {
			baseName = "mapart";
		}
		String modeTag = this.staircaseMode ? "3d" : "2d";
		String timestamp = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss").format(LocalDateTime.now());
		String fileName = String.format(
			"%s_%dx%d_%s_%s.litematic",
			baseName,
			this.mapsWide,
			this.mapsHigh,
			modeTag,
			timestamp
		);
		Path schematicsDir = this.minecraft.gameDirectory.toPath().resolve("schematics");
		Path outputFile = schematicsDir.resolve(fileName);
		String author = this.minecraft.getUser().getName();
		String schematicName = baseName + " (" + this.mapsWide + "x" + this.mapsHigh + ")";

		try {
			LitematicExporter.export(this.conversionResult, outputFile, schematicName, author);
			this.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_exported", fileName);
		} catch (IOException ex) {
			MapArtInGameMod.LOGGER.warn("Failed to export litematic to {}", outputFile, ex);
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

	private static int dimArgb(int argb) {
		int a = (argb >>> 24) & 0xFF;
		int r = ((argb >>> 16) & 0xFF) / 3;
		int g = ((argb >>> 8) & 0xFF) / 3;
		int b = (argb & 0xFF) / 3;
		return (a << 24) | (r << 16) | (g << 8) | b;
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

	private Component getViewToggleLabel() {
		return Component.translatable(
			this.showArtPreview
				? "screen.mapart_in_game.editor.view_art"
				: "screen.mapart_in_game.editor.view_palette"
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
