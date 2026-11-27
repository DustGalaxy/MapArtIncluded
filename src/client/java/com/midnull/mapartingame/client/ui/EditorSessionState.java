package com.midnull.mapartingame.client.ui;

import com.midnull.mapartingame.client.ui.slate.EditorStep;
import com.midnull.mapartingame.convert.BackgroundFill;
import com.midnull.mapartingame.convert.ColorMetric;
import com.midnull.mapartingame.convert.DitheringAlgorithm;
import com.midnull.mapartingame.convert.MapArtConversionResult;
import com.midnull.mapartingame.convert.PaletteShade;
import com.midnull.mapartingame.convert.PixelEditLayer;
import com.midnull.mapartingame.convert.PixelImage;
import com.midnull.mapartingame.convert.ScaleMode;
import com.midnull.mapartingame.palette.BlockPalette;
import com.midnull.mapartingame.palette.BlockPalettePreset;
import com.midnull.mapartingame.palette.BlockPalettePresets;
import com.midnull.mapartingame.palette.TargetGameVersion;
import com.midnull.mapartingame.schematic.MapArtVoxelGrid;
import com.midnull.mapartingame.schematic.StaircaseHeightLimit;
import com.midnull.mapartingame.schematic.SupportMode;
import java.nio.file.Path;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.MapColor;

/**
 * Persistent client-side session holding all active MapArt editor work across screen close/reopen,
 * cleared only via explicit Reset.
 */
public final class EditorSessionState {
	public enum GalleryTab {
		IMAGES,
		SCHEMATICS
	}

	public enum PaletteTab {
		COLORS,
		SUPPORTS
	}

	public enum ProcessTab {
		ADJUST,
		PIXELS
	}

	public enum EditTool {
		PAN("pan"),
		BRUSH("brush"),
		EYEDROPPER("eyedropper"),
		ERASER("eraser");

		private final String id;

		EditTool(String id) {
			this.id = id;
		}

		public String translationKey() {
			return "screen.mapart_in_game.editor.tool." + this.id;
		}
	}

	public enum PickerTarget {
		NONE,
		MAP_COLOR,
		SUPPORT_BLOCK,
		NOOB_LINE_BLOCK
	}

	private static final EditorSessionState INSTANCE = new EditorSessionState();

	public EditorStep currentStep;
	public GalleryTab galleryTab;
	public PaletteTab paletteTab;
	public ProcessTab processTab;
	public boolean showPalettePreview;

	// Step 1 & source state
	public PixelImage sourceImage;
	public String sourceName;
	public Path loadedSchematicPath;
	public boolean importedFromLitematic;
	public String gallerySearchQuery;

	// Step 2 framing state
	public int mapsWide;
	public int mapsHigh;
	public ScaleMode scaleMode;
	public BackgroundFill backgroundFill;
	public boolean autoTrim;
	public double zoom;
	public double panX;
	public double panY;

	// Step 3 palette & support state
	public TargetGameVersion targetVersion;
	public BlockPalettePreset selectedPreset;
	public BlockPalette activePalette;
	public boolean excludeFallingInCatalog;
	public boolean excludeLiquidInCatalog;
	public PickerTarget pickerTarget;
	public MapColor editingMapColor;
	public String blockSearchQuery;
	public boolean includeNoobLine;
	public Block noobLineBlock;
	public Block supportBlock;
	public SupportMode supportMode;
	public StaircaseHeightLimit heightLimit;

	// Step 4 processing & pixel edit state
	public boolean staircaseMode;
	public DitheringAlgorithm dithering;
	public double ditheringStrength;
	public ColorMetric colorMetric;
	public double brightness;
	public double contrast;
	public double saturation;
	public boolean denoiseJpeg;
	public boolean flattenSolidRuns;
	public boolean compareBeforeAfter;
	public double compareSplitRatio;
	public PixelEditLayer editLayer;
	public EditTool activeTool;
	public PaletteShade brushShade;
	public int brushRadius;
	public double previewZoom;
	public double previewPanX;
	public double previewPanY;

	// Step 5 export state
	public String exportFileName;
	public boolean customExportName;
	public boolean overwriteExisting;

	// Cached computed artifacts
	public PixelImage preparedBeforeImage;
	public MapArtConversionResult baseConversion;
	public MapArtConversionResult finalResult;
	public MapArtVoxelGrid voxelGrid;
	public Component statusMessage;

	private EditorSessionState() {
		reset();
	}

	public static EditorSessionState getInstance() {
		return INSTANCE;
	}

	public void reset() {
		this.currentStep = EditorStep.GALLERY;
		this.galleryTab = GalleryTab.IMAGES;
		this.paletteTab = PaletteTab.COLORS;
		this.processTab = ProcessTab.ADJUST;
		this.showPalettePreview = false;

		this.sourceImage = PixelImage.createSampleGradient(128, 128);
		this.sourceName = "sample_gradient";
		this.loadedSchematicPath = null;
		this.importedFromLitematic = false;
		this.gallerySearchQuery = "";

		this.mapsWide = 1;
		this.mapsHigh = 1;
		this.scaleMode = ScaleMode.FIT_CONTAIN;
		this.backgroundFill = BackgroundFill.WHITE;
		this.autoTrim = false;
		this.zoom = 1.0;
		this.panX = 0.0;
		this.panY = 0.0;

		this.targetVersion = TargetGameVersion.MC_26_3;
		this.selectedPreset = BlockPalettePreset.EVERYTHING;
		this.activePalette = BlockPalettePresets.get(this.selectedPreset, this.targetVersion);
		this.excludeFallingInCatalog = false;
		this.excludeLiquidInCatalog = false;
		this.pickerTarget = PickerTarget.NONE;
		this.editingMapColor = null;
		this.blockSearchQuery = "";
		this.includeNoobLine = true;
		this.noobLineBlock = Blocks.COBBLESTONE;
		this.supportBlock = Blocks.COBBLESTONE;
		this.supportMode = SupportMode.DEPENDENT_ONLY;
		this.heightLimit = StaircaseHeightLimit.H_320;

		this.staircaseMode = true;
		this.dithering = DitheringAlgorithm.FLOYD_STEINBERG;
		this.ditheringStrength = 1.0;
		this.colorMetric = ColorMetric.CIE76;
		this.brightness = 0.0;
		this.contrast = 0.0;
		this.saturation = 0.0;
		this.denoiseJpeg = false;
		this.flattenSolidRuns = false;
		this.compareBeforeAfter = false;
		this.compareSplitRatio = 0.5;
		this.editLayer = new PixelEditLayer(128, 128);
		this.activeTool = EditTool.PAN;
		this.brushShade = PaletteShade.of(MapColor.SNOW, MapColor.Brightness.NORMAL, Blocks.CONCRETE.white());
		this.brushRadius = 0;
		this.previewZoom = 1.0;
		this.previewPanX = 0.0;
		this.previewPanY = 0.0;

		this.exportFileName = "sample_gradient_1x1_3d";
		this.customExportName = false;
		this.overwriteExisting = false;

		this.preparedBeforeImage = null;
		this.baseConversion = null;
		this.finalResult = null;
		this.voxelGrid = null;
		this.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_drop_hint");
	}

	public static String formatStackSummary(int count) {
		if (count <= 0) {
			return "0";
		}
		int shulkers = count / (27 * 64);
		int remAfterSb = count % (27 * 64);
		int stacks = remAfterSb / 64;
		int items = remAfterSb % 64;
		if (shulkers > 0) {
			return shulkers + "sb " + stacks + "st " + items;
		}
		if (stacks > 0) {
			return stacks + "st+" + items;
		}
		return Integer.toString(items);
	}
}
