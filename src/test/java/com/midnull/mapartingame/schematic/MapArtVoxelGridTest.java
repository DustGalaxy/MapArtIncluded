package com.midnull.mapartingame.schematic;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.MapColor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class MapArtVoxelGridTest {
	@BeforeAll
	static void bootstrapMinecraft() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void flatPaletteProducesSingleLayerWithNorthernNoobLine() {
		PaletteShade[] pixels = new PaletteShade[128 * 128];
		PaletteShade white = PaletteShade.of(MapColor.SNOW, MapColor.Brightness.NORMAL, Blocks.CONCRETE.white());
		java.util.Arrays.fill(pixels, white);

		MapArtConversionResult conversion = new MapArtConversionResult(1, 1, false, pixels);
		MapArtVoxelGrid grid = MapArtVoxelGrid.build(conversion);

		assertEquals(128, grid.sizeX());
		assertEquals(1, grid.sizeY());
		assertEquals(129, grid.sizeZ());
		assertEquals(128 * 129, grid.nonAirCount());
		assertEquals(Blocks.COBBLESTONE.defaultBlockState(), grid.getBlockState(0, 0, 0));
		assertEquals(Blocks.CONCRETE.white().defaultBlockState(), grid.getBlockState(0, 0, 1));
	}

	@Test
	void carpetPresetPlacesCobblestoneSupportUnderEveryCarpet() {
		BlockPalette carpets = BlockPalettePresets.get(BlockPalettePreset.CARPETS);
		PixelImage gradient = PixelImage.createSampleGradient(128, 128);
		MapArtConversionResult conversion = MapArtConverter.convert(
			gradient,
			1,
			1,
			ScaleMode.STRETCH,
			carpets,
			false,
			DitheringAlgorithm.NONE
		);

		MapArtVoxelGrid grid = MapArtVoxelGrid.build(conversion);
		assertEquals(2, grid.sizeY());
		assertEquals(Blocks.COBBLESTONE.defaultBlockState(), grid.getBlockState(0, 0, 1));
		assertEquals(conversion.pixelAt(0, 0).block(), grid.getBlockState(0, 1, 1).getBlock());
	}

	@Test
	void staircaseHeightsPreserveRelativeStepDirectionBetweenAdjacentRows() {
		PaletteShade[] pixels = new PaletteShade[128 * 128];
		PaletteShade normal = PaletteShade.of(MapColor.SNOW, MapColor.Brightness.NORMAL, Blocks.CONCRETE.white());
		PaletteShade high = PaletteShade.of(MapColor.SNOW, MapColor.Brightness.HIGH, Blocks.CONCRETE.white());
		PaletteShade low = PaletteShade.of(MapColor.SNOW, MapColor.Brightness.LOW, Blocks.CONCRETE.white());
		java.util.Arrays.fill(pixels, normal);
		pixels[0] = high; // (x=0, mapZ=0) -> +1 relative to noob-line
		pixels[128] = low; // (x=0, mapZ=1) -> -1 relative to mapZ=0

		MapArtConversionResult conversion = new MapArtConversionResult(1, 1, true, pixels);
		MapArtVoxelGrid grid = MapArtVoxelGrid.build(conversion);

		assertEquals(2, grid.sizeY());
		assertEquals(Blocks.COBBLESTONE.defaultBlockState(), grid.getBlockState(0, 0, 0));
		assertEquals(Blocks.CONCRETE.white().defaultBlockState(), grid.getBlockState(0, 1, 1));
		assertEquals(Blocks.CONCRETE.white().defaultBlockState(), grid.getBlockState(0, 0, 2));
	}

	@Test
	void leavesBlockGetsPersistentPropertySetTrue() {
		PaletteShade[] pixels = new PaletteShade[128 * 128];
		PaletteShade leaves = PaletteShade.of(MapColor.PLANT, MapColor.Brightness.NORMAL, Blocks.OAK_LEAVES);
		java.util.Arrays.fill(pixels, leaves);

		MapArtConversionResult conversion = new MapArtConversionResult(1, 1, false, pixels);
		MapArtVoxelGrid grid = MapArtVoxelGrid.build(conversion);

		assertTrue(grid.getBlockState(0, 0, 1).getValue(BlockStateProperties.PERSISTENT));
	}

	@Test
	void supportAllPixelsAndOptionalNoobLineUpdateDimensionsAndMaterials() {
		PaletteShade[] pixels = new PaletteShade[128 * 128];
		PaletteShade white = PaletteShade.of(MapColor.SNOW, MapColor.Brightness.NORMAL, Blocks.CONCRETE.white());
		java.util.Arrays.fill(pixels, white);

		MapArtConversionResult conversion = new MapArtConversionResult(1, 1, false, pixels);
		VoxelBuildOptions options = new VoxelBuildOptions(false, Blocks.STONE, Blocks.NETHERRACK, SupportMode.ALL_PIXELS);
		MapArtVoxelGrid grid = MapArtVoxelGrid.build(conversion, options);

		assertEquals(128, grid.sizeX());
		assertEquals(2, grid.sizeY());
		assertEquals(128, grid.sizeZ());
		assertEquals(Blocks.NETHERRACK.defaultBlockState(), grid.getBlockState(0, 0, 0));
		assertEquals(Blocks.CONCRETE.white().defaultBlockState(), grid.getBlockState(0, 1, 0));
		assertEquals(128 * 128, grid.materialCounts().get(Blocks.CONCRETE.white()));
		assertEquals(128 * 128, grid.materialCounts().get(Blocks.NETHERRACK));
		assertEquals(2 * 128 * 128, grid.nonAirCount());
	}

	@Test
	void maxHeightWrapsLongMonotonicClimbsWithAndWithoutSupports() {
		PaletteShade[] pixels = new PaletteShade[128 * 256];
		PaletteShade highWhite = PaletteShade.of(MapColor.SNOW, MapColor.Brightness.HIGH, Blocks.CONCRETE.white());
		java.util.Arrays.fill(pixels, highWhite);

		MapArtConversionResult tall = new MapArtConversionResult(1, 2, true, pixels);

		MapArtVoxelGrid capped64 = MapArtVoxelGrid.build(
			tall,
			new VoxelBuildOptions(true, Blocks.COBBLESTONE, Blocks.COBBLESTONE, SupportMode.DEPENDENT_ONLY, 64)
		);
		assertEquals(64, capped64.sizeY());
		assertEquals(MapColor.Brightness.LOW, capped64.effectiveConversion().pixelAt(0, 63).brightness());
		assertEquals(MapColor.Brightness.HIGH, capped64.effectiveConversion().pixelAt(0, 62).brightness());

		MapArtVoxelGrid cappedAllSupports = MapArtVoxelGrid.build(
			tall,
			new VoxelBuildOptions(true, Blocks.COBBLESTONE, Blocks.COBBLESTONE, SupportMode.ALL_PIXELS, 64)
		);
		assertEquals(64, cappedAllSupports.sizeY());
	}
}
