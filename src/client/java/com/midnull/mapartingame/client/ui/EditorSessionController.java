package com.midnull.mapartingame.client.ui;

import com.midnull.mapartingame.client.ui.EditorSessionState.EditTool;
import com.midnull.mapartingame.client.ui.EditorSessionState.PickerTarget;
import com.midnull.mapartingame.client.ui.slate.EditorStep;
import com.midnull.mapartingame.convert.ConversionOptions;
import com.midnull.mapartingame.convert.MapArtConversionResult;
import com.midnull.mapartingame.convert.MapArtConverter;
import com.midnull.mapartingame.convert.PaletteShade;
import com.midnull.mapartingame.convert.PixelEditLayer;
import com.midnull.mapartingame.convert.PixelImage;
import com.midnull.mapartingame.convert.ScaleMode;
import com.midnull.mapartingame.palette.BlockCatalog;
import com.midnull.mapartingame.palette.BlockCatalog.CatalogEntry;
import com.midnull.mapartingame.palette.BlockPalette;
import com.midnull.mapartingame.palette.BlockPaletteEntry;
import com.midnull.mapartingame.palette.BlockPalettePreset;
import com.midnull.mapartingame.palette.BlockPalettePresets;
import com.midnull.mapartingame.palette.TargetGameVersion;
import com.midnull.mapartingame.schematic.LitematicExporter;
import com.midnull.mapartingame.schematic.LitematicImporter;
import com.midnull.mapartingame.schematic.MapArtExportRegistry;
import com.midnull.mapartingame.schematic.MapArtExporter.ExportRequest;
import com.midnull.mapartingame.schematic.MapArtVoxelGrid;
import com.midnull.mapartingame.schematic.TiledZipExporter;
import com.midnull.mapartingame.schematic.TiledZipExporter.TiledExportSummary;
import com.midnull.mapartingame.schematic.VoxelBuildOptions;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.MapColor;

/**
 * Headless state controller for the MapArt Editor, encapsulating pipeline rebuilds,
 * palette/version management, pixel editing, and export formatting.
 */
public final class EditorSessionController {
	public static final int MAX_MAP_GRID = 8;

	private final EditorSessionState session;

	public EditorSessionController(EditorSessionState session) {
		this.session = Objects.requireNonNull(session, "session");
	}

	public EditorSessionState session() {
		return this.session;
	}

	public boolean selectStep(EditorStep step) {
		if (step == null || step == this.session.currentStep) {
			return false;
		}
		this.session.currentStep = step;
		this.session.pickerTarget = PickerTarget.NONE;
		return true;
	}

	public void resetSession() {
		this.session.reset();
		rebuildConversion();
	}

	public void setMapGrid(int newWide, int newHigh) {
		this.session.mapsWide = Math.max(1, Math.min(MAX_MAP_GRID, newWide));
		this.session.mapsHigh = Math.max(1, Math.min(MAX_MAP_GRID, newHigh));
		this.session.editLayer = this.session.editLayer.resized(this.session.mapsWide * 128, this.session.mapsHigh * 128);
		syncAutoExportFileName();
		rebuildConversion();
	}

	public void rebuildConversion() {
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
	}

	public VoxelBuildOptions currentVoxelOptions() {
		return new VoxelBuildOptions(
			this.session.includeNoobLine,
			this.session.noobLineBlock,
			this.session.supportBlock,
			this.session.supportMode,
			this.session.heightLimit.maxBlocks()
		);
	}

	public MapArtConversionResult applyEditLayerQuick() {
		if (this.session.baseConversion == null) {
			return null;
		}
		this.session.finalResult = this.session.editLayer.applyTo(this.session.baseConversion);
		return MapArtVoxelGrid.computeEffectiveConversion(
			this.session.finalResult,
			currentVoxelOptions()
		);
	}

	public void rebuildVoxelGrid() {
		if (this.session.finalResult == null) {
			return;
		}
		this.session.voxelGrid = MapArtVoxelGrid.build(this.session.finalResult, currentVoxelOptions());
	}

	public boolean togglePaletteColor(MapColor color) {
		if (this.session.activePalette.supportsColor(color)) {
			if (this.session.activePalette.size() <= 1) {
				return false;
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
			if (chosen == null) {
				return false;
			}
			this.session.activePalette = this.session.activePalette.withSelectedBlock(color, chosen);
		}
		rebuildConversion();
		return true;
	}

	public void applyTargetVersion(TargetGameVersion nextVersion) {
		this.session.targetVersion = Objects.requireNonNull(nextVersion, "nextVersion");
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
		this.session.statusMessage = Component.translatable("screen.map_art_included.palette.status_version", this.session.targetVersion.id());
		rebuildConversion();
	}

	public void toggleExcludeFalling() {
		this.session.excludeFallingInCatalog = !this.session.excludeFallingInCatalog;
		if (this.session.excludeFallingInCatalog) {
			BlockPalette filtered = this.session.activePalette.filtered(
				entry -> BlockCatalog.byBlock(entry.selectedBlock()).map(c -> !c.falling()).orElse(true)
			);
			if (filtered.size() > 0) {
				this.session.activePalette = filtered;
			}
		}
		rebuildConversion();
	}

	public void toggleExcludeLiquid() {
		this.session.excludeLiquidInCatalog = !this.session.excludeLiquidInCatalog;
		if (this.session.excludeLiquidInCatalog) {
			BlockPalette filtered = this.session.activePalette.filtered(
				entry -> BlockCatalog.byBlock(entry.selectedBlock()).map(c -> !c.liquid()).orElse(true)
			);
			if (filtered.size() > 0) {
				this.session.activePalette = filtered;
			}
		}
		rebuildConversion();
	}

	public void toggleAllPaletteColors(List<MapColor> allVanillaColors) {
		boolean allEnabled = this.session.activePalette.size() >= allVanillaColors.size();
		if (allEnabled) {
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
	}

	public void applyPickedBlock(CatalogEntry entry) {
		Objects.requireNonNull(entry, "entry");
		switch (this.session.pickerTarget) {
			case MAP_COLOR -> {
				if (this.session.editingMapColor != null && entry.mapColor() != this.session.editingMapColor) {
					this.session.activePalette = this.session.activePalette
						.withoutColor(this.session.editingMapColor)
						.withSelectedBlock(entry.mapColor(), entry.block());
				} else {
					this.session.activePalette = this.session.activePalette.withSelectedBlock(entry.mapColor(), entry.block());
				}
				this.session.pickerTarget = PickerTarget.NONE;
				rebuildConversion();
			}
			case SUPPORT_BLOCK -> {
				this.session.supportBlock = entry.block();
				this.session.pickerTarget = PickerTarget.NONE;
				rebuildVoxelGrid();
			}
			case NOOB_LINE_BLOCK -> {
				this.session.noobLineBlock = entry.block();
				this.session.pickerTarget = PickerTarget.NONE;
				rebuildVoxelGrid();
			}
			case NONE -> {
			}
		}
	}

	public boolean pickEyedropperAt(int px, int py) {
		if (this.session.finalResult == null || px < 0 || py < 0
			|| px >= this.session.finalResult.width() || py >= this.session.finalResult.height()) {
			return false;
		}
		this.session.brushShade = this.session.finalResult.pixelAt(px, py);
		this.session.activeTool = EditTool.BRUSH;
		return true;
	}

	public boolean performUndo() {
		if (!this.session.editLayer.undo()) {
			return false;
		}
		applyEditLayerQuick();
		rebuildVoxelGrid();
		return true;
	}

	public boolean performRedo() {
		if (!this.session.editLayer.redo()) {
			return false;
		}
		applyEditLayerQuick();
		rebuildVoxelGrid();
		return true;
	}

	public void clearAllEdits() {
		this.session.editLayer.clearAll();
		applyEditLayerQuick();
		rebuildVoxelGrid();
	}

	public void loadImage(PixelImage image, String fileName) {
		this.session.sourceImage = Objects.requireNonNull(image, "image");
		this.session.sourceName = Objects.requireNonNull(fileName, "fileName");
		this.session.loadedSchematicPath = null;
		this.session.importedFromLitematic = false;
		this.session.overwriteExisting = false;
		this.session.customExportName = false;
		syncAutoExportFileName();
		this.session.editLayer.clearAll();
		this.session.showPalettePreview = false;
		rebuildConversion();
		this.session.statusMessage = Component.translatable("screen.map_art_included.editor.status_loaded", this.session.sourceName);
	}

	public void applyImportedSchematic(LitematicImporter.ImportedLitematic imported, Path file) {
		Objects.requireNonNull(imported, "imported");
		Objects.requireNonNull(file, "file");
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
		this.session.statusMessage = Component.translatable("screen.map_art_included.editor.status_loaded", this.session.sourceName);
	}

	public String defaultAutoExportStem() {
		String stem = sanitizeFileStem(stripExtension(this.session.sourceName));
		if (stem.isEmpty()) {
			stem = "mapart";
		}
		String modeTag = this.session.staircaseMode ? "3d" : "2d";
		return stem + "_" + this.session.mapsWide + "x" + this.session.mapsHigh + "_" + modeTag;
	}

	public void syncAutoExportFileName() {
		if (!this.session.customExportName) {
			this.session.exportFileName = defaultAutoExportStem();
		}
	}

	public String applySubmittedExportName(String rawValue) {
		String cleaned = LitematicExporter.sanitizeFileName(rawValue);
		boolean isCustom = !cleaned.isEmpty();
		if (!isCustom) {
			cleaned = defaultAutoExportStem();
		}
		this.session.exportFileName = cleaned;
		this.session.customExportName = isCustom;
		this.session.statusMessage = Component.translatable("screen.map_art_included.editor.status_filename_applied", cleaned);
		return cleaned;
	}

	public String resolveExportStem() {
		String raw = sanitizeFileStem(this.session.exportFileName);
		return raw.isEmpty() ? defaultAutoExportStem() : raw;
	}

	public String buildOutputFileName(String ext) {
		return resolveExportStem() + ext;
	}

	public String formatMaterialClipboardSummary() {
		if (this.session.voxelGrid == null) {
			return "";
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
		return sb.toString();
	}

	/**
	 * Exports the active conversion/grid using {@link MapArtExportRegistry}.
	 */
	public Path export(String formatId, Path targetDir, String author) throws IOException {
		if (this.session.finalResult == null) {
			throw new IllegalStateException("No conversion result ready for export");
		}
		var exporter = MapArtExportRegistry.get(formatId);
		Path outputFile;
		if ("litematic".equals(exporter.id()) && this.session.overwriteExisting && this.session.loadedSchematicPath != null) {
			outputFile = this.session.loadedSchematicPath;
		} else {
			outputFile = targetDir.resolve(buildOutputFileName(exporter.extension()));
		}
		ExportRequest request = new ExportRequest(
			this.session.finalResult,
			this.session.voxelGrid,
			currentVoxelOptions(),
			resolveExportStem(),
			author,
			this.session.sourceName
		);
		return exporter.export(request, outputFile);
	}

	/**
	 * Splits the active artwork into 1x1 tiles and exports them with {@code materials.txt} into a {@code .zip} file.
	 */
	public TiledExportSummary exportTiledZip(Path targetDir, String author) throws IOException {
		if (this.session.finalResult == null) {
			throw new IllegalStateException("No conversion result ready for export");
		}
		var exporter = MapArtExportRegistry.get(this.session.tileZipFormatId);
		String stem = resolveExportStem();
		Path outputZip = targetDir.resolve(stem + "_1x1_" + exporter.id() + ".zip");
		return TiledZipExporter.export(
			this.session.finalResult,
			this.session.voxelGrid,
			currentVoxelOptions(),
			exporter.id(),
			this.session.tileHeightMode,
			outputZip,
			stem,
			author,
			this.session.sourceName
		);
	}

	public static String sanitizeFileStem(String raw) {
		return LitematicExporter.sanitizeFileName(raw);
	}

	public static String stripExtension(String name) {
		if (name == null) {
			return "";
		}
		int dot = name.lastIndexOf('.');
		return dot > 0 ? name.substring(0, dot) : name;
	}
}
