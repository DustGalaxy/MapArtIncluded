package com.midnull.mapartingame.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.midnull.mapartingame.palette.BlockPalette;
import com.midnull.mapartingame.palette.BlockPalettePreset;
import com.midnull.mapartingame.palette.BlockPalettePresets;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.MapColor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class MapArtConverterTest {
	@BeforeAll
	static void bootstrapMinecraft() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void flatModeOnlyEmitsNormalBrightnessAndMatchesSolidColors() {
		BlockPalette concrete = BlockPalettePresets.get(BlockPalettePreset.CONCRETE);
		int whiteNormal = MapColor.SNOW.calculateARGBColor(MapColor.Brightness.NORMAL);
		PixelImage solidWhite = new PixelImage(16, 16, filledArray(16 * 16, whiteNormal));

		MapArtConversionResult result = MapArtConverter.convert(
			solidWhite,
			1,
			1,
			ScaleMode.STRETCH,
			concrete,
			false,
			DitheringAlgorithm.FLOYD_STEINBERG
		);

		assertEquals(128, result.width());
		assertEquals(128, result.height());
		assertEquals(1, result.uniqueBlockCount());
		assertEquals(128 * 128, result.blockCounts().get(Blocks.CONCRETE.white()));
		assertEquals(MapColor.Brightness.NORMAL, result.pixelAt(0, 0).brightness());
		assertEquals(MapColor.Brightness.NORMAL, result.pixelAt(127, 127).brightness());
	}

	@Test
	void staircaseModeAndDitheringProduceMultipleShadesOnGradient() {
		BlockPalette everything = BlockPalettePresets.get(BlockPalettePreset.EVERYTHING);
		PixelImage gradient = PixelImage.createSampleGradient(128, 128);

		MapArtConversionResult floyd = MapArtConverter.convert(
			gradient,
			1,
			1,
			ScaleMode.STRETCH,
			everything,
			true,
			DitheringAlgorithm.FLOYD_STEINBERG
		);
		MapArtConversionResult bayer = MapArtConverter.convert(
			gradient,
			1,
			1,
			ScaleMode.STRETCH,
			everything,
			true,
			DitheringAlgorithm.ORDERED_BAYER_4X4
		);
		MapArtConversionResult none = MapArtConverter.convert(
			gradient,
			1,
			1,
			ScaleMode.STRETCH,
			everything,
			true,
			DitheringAlgorithm.NONE
		);

		assertTrue(floyd.uniqueBlockCount() > 5);
		assertTrue(bayer.uniqueBlockCount() > 5);
		assertTrue(none.uniqueBlockCount() > 5);
		assertEquals(128 * 128, floyd.blockCounts().values().stream().mapToInt(Integer::intValue).sum());
		assertEquals(128 * 128, bayer.blockCounts().values().stream().mapToInt(Integer::intValue).sum());
	}

	@Test
	void multiMapGridProducesExpectedDimensionsAndCounts() {
		BlockPalette wool = BlockPalettePresets.get(BlockPalettePreset.WOOL);
		PixelImage gradient = PixelImage.createSampleGradient(200, 100);

		MapArtConversionResult result = MapArtConverter.convert(
			gradient,
			2,
			1,
			ScaleMode.FILL_CROP,
			wool,
			true,
			DitheringAlgorithm.ORDERED_BAYER_4X4
		);

		assertEquals(256, result.width());
		assertEquals(128, result.height());
		assertEquals(256 * 128, result.blockCounts().values().stream().mapToInt(Integer::intValue).sum());
	}

	private static int[] filledArray(int length, int value) {
		int[] arr = new int[length];
		java.util.Arrays.fill(arr, value);
		return arr;
	}
}
