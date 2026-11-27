package com.midnull.mapartingame.schematic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.midnull.mapartingame.convert.DitheringAlgorithm;
import com.midnull.mapartingame.convert.MapArtConversionResult;
import com.midnull.mapartingame.convert.MapArtConverter;
import com.midnull.mapartingame.convert.PixelImage;
import com.midnull.mapartingame.convert.ScaleMode;
import com.midnull.mapartingame.palette.BlockPalette;
import com.midnull.mapartingame.palette.BlockPalettePreset;
import com.midnull.mapartingame.palette.BlockPalettePresets;
import java.io.IOException;
import java.nio.file.Path;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LitematicImporterTest {
	@TempDir
	Path tempDir;

	@BeforeAll
	static void bootstrapMinecraft() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void roundTripExportAndImportReconstructsPixelsPaletteModeAndMetadata() throws IOException {
		BlockPalette palette = BlockPalettePresets.get(BlockPalettePreset.EVERYTHING)
			.withSelectedBlock(MapColor.TERRACOTTA_WHITE, Blocks.CHERRY_PLANKS);
		PixelImage gradient = PixelImage.createSampleGradient(128, 128);
		MapArtConversionResult conversion = MapArtConverter.convert(
			gradient,
			1,
			1,
			ScaleMode.STRETCH,
			palette,
			true,
			DitheringAlgorithm.FLOYD_STEINBERG
		);

		VoxelBuildOptions voxelOptions = new VoxelBuildOptions(true, Blocks.STONE, Blocks.COBBLESTONE, SupportMode.DEPENDENT_ONLY);
		MapArtVoxelGrid expectedGrid = MapArtVoxelGrid.build(conversion, voxelOptions);
		Path outFile = this.tempDir.resolve("roundtrip.litematic");
		LitematicExporter.export(conversion, voxelOptions, outFile, "RoundTrip", "Midnull", "gradient_input.png");

		LitematicImporter.ImportedLitematic imported = LitematicImporter.read(outFile);
		assertEquals("RoundTrip", imported.schematicName());
		assertEquals("Midnull", imported.author());
		assertEquals("gradient_input.png", imported.sourceImageName());
		assertEquals(1, imported.mapsWide());
		assertEquals(1, imported.mapsHigh());
		assertTrue(imported.hasNoobLine());
		assertTrue(imported.staircaseMode());
		assertEquals(expectedGrid.materialCounts(), imported.schematicMaterialCounts());

		// Pixel-for-pixel match between exported MapArtConversionResult and reconstructed PixelImage/result
		for (int y = 0; y < 128; y++) {
			for (int x = 0; x < 128; x++) {
				assertEquals(conversion.previewArgbAt(x, y), imported.previewImage().getPixel(x, y));
				assertEquals(conversion.pixelAt(x, y).block(), imported.conversionResult().pixelAt(x, y).block());
			}
		}

		if (conversion.blockCounts().containsKey(Blocks.CHERRY_PLANKS)) {
			assertEquals(
				Blocks.CHERRY_PLANKS,
				imported.reconstructedPalette().getBlock(MapColor.TERRACOTTA_WHITE).orElseThrow()
			);
		}
	}

	@Test
	void importsFlatSchematicWithoutNoobLineAndNegativeRegionSizes() throws IOException {
		BlockPalette concrete = BlockPalettePresets.get(BlockPalettePreset.CONCRETE);
		PixelImage gradient = PixelImage.createSampleGradient(128, 128);
		MapArtConversionResult flat = MapArtConverter.convert(
			gradient,
			1,
			1,
			ScaleMode.STRETCH,
			concrete,
			false,
			DitheringAlgorithm.NONE
		);

		VoxelBuildOptions noNoob = new VoxelBuildOptions(false, Blocks.STONE, Blocks.STONE, SupportMode.DEPENDENT_ONLY);
		Path flatFile = this.tempDir.resolve("flat_no_noob.litematic");
		LitematicExporter.export(flat, noNoob, flatFile, "FlatNoNoob", "Midnull", null);

		LitematicImporter.ImportedLitematic imported = LitematicImporter.read(flatFile);
		assertFalse(imported.hasNoobLine());
		assertFalse(imported.staircaseMode());
		assertEquals(128, imported.sizeX());
		assertEquals(128, imported.sizeZ());
		assertEquals(flat.previewArgbAt(64, 64), imported.previewImage().getPixel(64, 64));

		// Also verify negative-Size Litematica region decoding on a synthetic 2x2x3 region.
		CompoundTag root = new CompoundTag();
		CompoundTag regions = new CompoundTag();
		CompoundTag region = new CompoundTag();
		region.put("Position", vec3i(1, 0, 2));
		region.put("Size", vec3i(-2, 1, -3));

		ListTag palTag = new ListTag();
		palTag.add(LitematicExporter.writeLitematicBlockState(Blocks.AIR.defaultBlockState()));
		palTag.add(LitematicExporter.writeLitematicBlockState(Blocks.WOOL.red().defaultBlockState()));
		region.put("BlockStatePalette", palTag);

		LitematicBitArray bits = new LitematicBitArray(2, 2 * 1 * 3);
		for (int i = 0; i < 6; i++) {
			bits.set(i, 1);
		}
		region.putLongArray("BlockStates", bits.toLongArray());
		regions.put("Main", region);
		root.put("Regions", regions);

		LitematicImporter.ImportedLitematic negativeImported = LitematicImporter.fromNbt(root, "neg");
		assertEquals(2, negativeImported.sizeX());
		assertEquals(3, negativeImported.sizeZ());
		assertTrue(negativeImported.hasNoobLine());
		BlockState redWool = LitematicImporter.readLitematicBlockState(
			LitematicExporter.writeLitematicBlockState(Blocks.WOOL.red().defaultBlockState())
		);
		assertEquals(Blocks.WOOL.red(), redWool.getBlock());
		assertEquals(
			MapColor.COLOR_RED.calculateARGBColor(MapColor.Brightness.NORMAL),
			negativeImported.previewImage().getPixel(0, 0)
		);
	}

	private static CompoundTag vec3i(int x, int y, int z) {
		CompoundTag tag = new CompoundTag();
		tag.putInt("x", x);
		tag.putInt("y", y);
		tag.putInt("z", z);
		return tag;
	}
}
