package com.midnull.mapartingame.schematic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.midnull.mapartingame.convert.DitheringAlgorithm;
import com.midnull.mapartingame.convert.MapArtConversionResult;
import com.midnull.mapartingame.convert.MapArtConverter;
import com.midnull.mapartingame.convert.PaletteShade;
import com.midnull.mapartingame.convert.PixelImage;
import com.midnull.mapartingame.convert.ScaleMode;
import com.midnull.mapartingame.palette.BlockPalette;
import com.midnull.mapartingame.palette.BlockPalettePreset;
import com.midnull.mapartingame.palette.BlockPalettePresets;
import com.midnull.mapartingame.schematic.TiledZipExporter.TileEntryInfo;
import com.midnull.mapartingame.schematic.TiledZipExporter.TiledExportSummary;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.imageio.ImageIO;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.material.MapColor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TiledZipExporterTest {
	@TempDir
	Path tempDir;

	@BeforeAll
	static void bootstrapMinecraft() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void independentModeSplitsTwoByTwoLitematicIntoFourStandaloneTilesAndMaterialsTxt() throws IOException {
		BlockPalette everything = BlockPalettePresets.get(BlockPalettePreset.EVERYTHING);
		PixelImage gradient = PixelImage.createSampleGradient(256, 256);
		MapArtConversionResult conv = MapArtConverter.convert(
			gradient,
			2,
			2,
			ScaleMode.STRETCH,
			everything,
			true,
			DitheringAlgorithm.ORDERED_BAYER_4X4
		);
		VoxelBuildOptions opts = new VoxelBuildOptions(true, Blocks.COBBLESTONE, Blocks.COBBLESTONE, SupportMode.DEPENDENT_ONLY, 320);
		Path zipPath = this.tempDir.resolve("art_1x1_litematic.zip");

		TiledExportSummary summary = TiledZipExporter.export(
			conv,
			null,
			opts,
			"litematic",
			TileHeightMode.INDEPENDENT,
			zipPath,
			"my_art",
			"Midnull",
			"grad.png"
		);

		assertEquals(4, summary.tileCount());
		assertTrue(Files.isRegularFile(zipPath));

		Map<String, byte[]> zipEntries = readZipBytes(zipPath);
		assertEquals(5, zipEntries.size());
		assertTrue(zipEntries.containsKey("materials.txt"));

		TileEntryInfo first = summary.tiles().get(0);
		TileEntryInfo last = summary.tiles().get(3);
		assertEquals("my_art_row1_col1_x0_y0_z0.litematic", first.fileName());
		assertEquals("my_art_row2_col2_x128_y0_z128.litematic", last.fileName());

		for (TileEntryInfo tile : summary.tiles()) {
			byte[] raw = zipEntries.get(tile.fileName());
			assertNotNull(raw, "Missing zip entry: " + tile.fileName());
			CompoundTag nbt = NbtIo.readCompressed(new ByteArrayInputStream(raw), NbtAccounter.unlimitedHeap());
			LitematicImporter.ImportedLitematic imported = LitematicImporter.fromNbt(nbt, tile.fileName());
			assertEquals(1, imported.mapsWide());
			assertEquals(1, imported.mapsHigh());
			assertTrue(imported.hasNoobLine());
			assertEquals(128, imported.previewImage().width());
			assertEquals(128, imported.previewImage().height());
		}

		String materials = new String(zipEntries.get("materials.txt"), StandardCharsets.UTF_8);
		assertTrue(materials.contains("my_art_row1_col1_x0_y0_z0.litematic"));
		assertTrue(materials.contains("my_art_row2_col2_x128_y0_z128.litematic"));
		assertTrue(materials.contains("Total Materials (" + summary.totalBlocks() + " blocks)"));
	}

	@Test
	void connectedHeightModePreservesExactFullGridTotalBlocksAndWorldYOffsets() throws IOException {
		PaletteShade highWhite = PaletteShade.of(MapColor.SNOW, MapColor.Brightness.HIGH, Blocks.CONCRETE.white());
		PaletteShade[] climbing = new PaletteShade[256 * 256];
		java.util.Arrays.fill(climbing, highWhite);
		MapArtConversionResult conv = new MapArtConversionResult(2, 2, true, climbing);

		VoxelBuildOptions opts = new VoxelBuildOptions(true, Blocks.COBBLESTONE, Blocks.COBBLESTONE, SupportMode.DEPENDENT_ONLY, 320);
		MapArtVoxelGrid fullGrid = MapArtVoxelGrid.build(conv, opts);
		Path zipPath = this.tempDir.resolve("connected.zip");

		TiledExportSummary summary = TiledZipExporter.export(
			conv,
			fullGrid,
			opts,
			"litematic",
			TileHeightMode.CONNECTED_HEIGHT,
			zipPath,
			"climb",
			"Midnull",
			"climb.png"
		);

		assertEquals(4, summary.tileCount());
		assertEquals(fullGrid.nonAirCount(), summary.totalBlocks());

		TileEntryInfo r1c1 = summary.tiles().get(0);
		TileEntryInfo r2c1 = summary.tiles().get(2);
		assertEquals(0, r1c1.originY());
		assertEquals(0, r1c1.originZ());
		assertEquals(129, r1c1.sizeZ());

		assertEquals(129, r2c1.originZ());
		assertEquals(128, r2c1.sizeZ());
		assertTrue(r2c1.originY() > 0, "Expected second row to inherit climbed Y offset > 0");
		assertEquals("climb_row2_col1_x0_y" + r2c1.originY() + "_z129.litematic", r2c1.fileName());

		Map<String, byte[]> entries = readZipBytes(zipPath);
		CompoundTag r2c1Nbt = NbtIo.readCompressed(new ByteArrayInputStream(entries.get(r2c1.fileName())), NbtAccounter.unlimitedHeap());
		LitematicImporter.ImportedLitematic r2c1Imported = LitematicImporter.fromNbt(r2c1Nbt, r2c1.fileName());
		assertEquals(1, r2c1Imported.mapsWide());
		assertEquals(1, r2c1Imported.mapsHigh());
		assertEquals(128, r2c1Imported.sizeZ());
	}

	@Test
	void supportsNbtAndPngFormatsWithCyrillicNamesAndOneByOneMaps() throws IOException {
		BlockPalette concrete = BlockPalettePresets.get(BlockPalettePreset.CONCRETE);
		PixelImage gradient = PixelImage.createSampleGradient(256, 128);
		MapArtConversionResult conv2x1 = MapArtConverter.convert(
			gradient,
			2,
			1,
			ScaleMode.STRETCH,
			concrete,
			false,
			DitheringAlgorithm.NONE
		);
		VoxelBuildOptions opts = VoxelBuildOptions.defaults();

		Path nbtZip = this.tempDir.resolve("cyrillic_nbt.zip");
		TiledExportSummary nbtSummary = TiledZipExporter.export(
			conv2x1,
			null,
			opts,
			"nbt",
			TileHeightMode.INDEPENDENT,
			nbtZip,
			"баременныйлеоша",
			"Автор",
			"картинка.png"
		);
		assertEquals(2, nbtSummary.tileCount());
		Map<String, byte[]> nbtEntries = readZipBytes(nbtZip);
		String secondNbtName = "баременныйлеоша_row1_col2_x128_y0_z0.nbt";
		assertTrue(nbtEntries.containsKey(secondNbtName));

		CompoundTag nbtTag = NbtIo.readCompressed(new ByteArrayInputStream(nbtEntries.get(secondNbtName)), NbtAccounter.unlimitedHeap());
		StructureTemplate template = new StructureTemplate();
		template.load(BuiltInRegistries.BLOCK, nbtTag);
		assertEquals(128, template.getSize().getX());
		assertEquals(129, template.getSize().getZ());

		// Also verify 1x1 PNG export inside zip
		MapArtConversionResult conv1x1 = conv2x1.sliceTile(0, 0);
		Path pngZip = this.tempDir.resolve("single_png.zip");
		TiledExportSummary pngSummary = TiledZipExporter.export(
			conv1x1,
			null,
			opts,
			"png",
			TileHeightMode.INDEPENDENT,
			pngZip,
			"tile",
			"Tester",
			"tile.png"
		);
		assertEquals(1, pngSummary.tileCount());
		Map<String, byte[]> pngEntries = readZipBytes(pngZip);
		assertTrue(pngEntries.containsKey("tile_row1_col1_x0_y0_z0.png"));
		BufferedImage decoded = ImageIO.read(new ByteArrayInputStream(pngEntries.get("tile_row1_col1_x0_y0_z0.png")));
		assertEquals(128, decoded.getWidth());
		assertEquals(128, decoded.getHeight());
		assertEquals(conv1x1.previewArgbAt(42, 77), decoded.getRGB(42, 77));
	}

	private static Map<String, byte[]> readZipBytes(Path zipPath) throws IOException {
		Map<String, byte[]> map = new LinkedHashMap<>();
		try (ZipInputStream zis = new ZipInputStream(Files.newInputStream(zipPath), StandardCharsets.UTF_8)) {
			ZipEntry entry;
			while ((entry = zis.getNextEntry()) != null) {
				map.put(entry.getName(), zis.readAllBytes());
				zis.closeEntry();
			}
		}
		return map;
	}
}
