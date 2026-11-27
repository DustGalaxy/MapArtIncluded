package com.midnull.mapartingame.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.midnull.mapartingame.client.ui.EditorSessionController;
import com.midnull.mapartingame.client.ui.EditorSessionState;
import com.midnull.mapartingame.client.ui.EditorSessionState.EditTool;
import com.midnull.mapartingame.client.ui.EditorSessionState.PickerTarget;
import com.midnull.mapartingame.client.ui.slate.EditorStep;
import com.midnull.mapartingame.convert.PaletteShade;
import com.midnull.mapartingame.convert.PixelImage;
import com.midnull.mapartingame.palette.BlockCatalog;
import com.midnull.mapartingame.palette.TargetGameVersion;
import com.midnull.mapartingame.schematic.LitematicImporter;
import com.midnull.mapartingame.schematic.TileHeightMode;
import com.midnull.mapartingame.schematic.TiledZipExporter.TiledExportSummary;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.MapColor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class EditorSessionControllerTest {
	@TempDir
	Path tempDir;

	private EditorSessionState session;
	private EditorSessionController controller;

	@BeforeAll
	static void bootstrapMinecraft() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@BeforeEach
	void setUp() {
		this.session = EditorSessionState.getInstance();
		this.session.reset();
		this.controller = new EditorSessionController(this.session);
		this.controller.rebuildConversion();
	}

	@Test
	void stepNavigationMapGridResizeAndPaletteMinimumWorkSafely() {
		this.session.pickerTarget = PickerTarget.SUPPORT_BLOCK;
		assertTrue(this.controller.selectStep(EditorStep.PALETTE));
		assertEquals(PickerTarget.NONE, this.session.pickerTarget);
		assertFalse(this.controller.selectStep(EditorStep.PALETTE));

		this.controller.setMapGrid(10, 0);
		assertEquals(EditorSessionController.MAX_MAP_GRID, this.session.mapsWide);
		assertEquals(1, this.session.mapsHigh);
		assertEquals(8 * 128, this.session.editLayer.width());
		assertEquals(128, this.session.editLayer.height());
		assertEquals("sample_gradient_8x1_3d", this.session.exportFileName);

		this.controller.setMapGrid(1, 1);
		this.controller.toggleAllPaletteColors(List.of(MapColor.SNOW, MapColor.STONE));
		assertEquals(1, this.session.activePalette.size());
		assertFalse(this.controller.togglePaletteColor(MapColor.SNOW));
	}

	@Test
	void brushEyedropperUndoRedoAndTargetVersionMigrationSyncPipeline() {
		this.session.editLayer.beginStroke();
		this.session.editLayer.paintBrush(10, 10, 0, PaletteShade.GLASS);
		this.session.editLayer.endStroke();
		assertNotNull(this.controller.applyEditLayerQuick());
		this.controller.rebuildVoxelGrid();
		assertEquals(Blocks.GLASS, this.session.finalResult.pixelAt(10, 10).block());

		assertTrue(this.controller.pickEyedropperAt(10, 10));
		assertEquals(EditTool.BRUSH, this.session.activeTool);
		assertEquals(Blocks.GLASS, this.session.brushShade.block());

		assertTrue(this.controller.performUndo());
		assertEquals(0, this.session.editLayer.overrideCount());
		assertTrue(this.controller.performRedo());
		assertEquals(1, this.session.editLayer.overrideCount());

		this.session.supportBlock = Blocks.DEEPSLATE;
		this.controller.applyTargetVersion(TargetGameVersion.MC_1_16_5);
		assertEquals(Blocks.COBBLESTONE, this.session.supportBlock);
		assertTrue(this.session.activePalette.size() > 0);
	}

	@Test
	void exportFormatsAndClipboardAndReimportRoundTripThroughController() throws IOException {
		this.controller.loadImage(PixelImage.createSampleGradient(64, 64), "арт_тест.png");
		assertEquals("арт_тест_1x1_3d", this.session.exportFileName);

		String summary = this.controller.formatMaterialClipboardSummary();
		assertTrue(summary.contains("MapArt 1x1"));

		Path litematicOut = this.controller.export("litematic", this.tempDir, "Midnull");
		Path nbtOut = this.controller.export("nbt", this.tempDir, "Midnull");
		Path pngOut = this.controller.export("png", this.tempDir, "Midnull");
		assertTrue(Files.isRegularFile(litematicOut));
		assertTrue(Files.isRegularFile(nbtOut));
		assertTrue(Files.isRegularFile(pngOut));

		this.controller.setMapGrid(2, 1);
		this.session.tileZipFormatId = "litematic";
		this.session.tileHeightMode = TileHeightMode.CONNECTED_HEIGHT;
		TiledExportSummary zipSummary = this.controller.exportTiledZip(this.tempDir, "Midnull");
		assertEquals(2, zipSummary.tileCount());
		assertTrue(Files.isRegularFile(zipSummary.zipFile()));
		this.controller.setMapGrid(1, 1);

		LitematicImporter.ImportedLitematic imported = LitematicImporter.read(litematicOut);
		this.controller.applyImportedSchematic(imported, litematicOut);
		assertTrue(this.session.importedFromLitematic);
		assertEquals(litematicOut, this.session.loadedSchematicPath);
		assertEquals("арт_тест_1x1_3d", this.session.exportFileName);

		this.controller.applyPickedBlock(BlockCatalog.byBlock(Blocks.STONE).orElseThrow());
	}
}
