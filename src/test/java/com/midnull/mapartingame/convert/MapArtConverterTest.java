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

	@Test
	void newDitheringAlgorithmsProduceValidVariedOutputOnGradient() {
		BlockPalette everything = BlockPalettePresets.get(BlockPalettePreset.EVERYTHING);
		PixelImage gradient = PixelImage.createSampleGradient(128, 128);

		for (DitheringAlgorithm algorithm : new DitheringAlgorithm[] {
			DitheringAlgorithm.ATKINSON,
			DitheringAlgorithm.SIERRA_LITE,
			DitheringAlgorithm.ORDERED_BAYER_8X8
		}) {
			MapArtConversionResult result = MapArtConverter.convert(
				gradient,
				1,
				1,
				ScaleMode.STRETCH,
				everything,
				true,
				algorithm
			);
			assertTrue(result.uniqueBlockCount() > 5, "Expected varied blocks for " + algorithm);
			assertEquals(128 * 128, result.blockCounts().values().stream().mapToInt(Integer::intValue).sum());
		}
	}

	@Test
	void zeroDitheringStrengthMatchesNoneAndCiede2000PipelineRuns() {
		BlockPalette everything = BlockPalettePresets.get(BlockPalettePreset.EVERYTHING);
		PixelImage gradient = PixelImage.createSampleGradient(64, 64);

		MapArtConversionResult noneResult = MapArtConverter.convert(
			gradient,
			ConversionOptions.builder(everything)
				.scaleMode(ScaleMode.STRETCH)
				.dithering(DitheringAlgorithm.NONE)
				.colorMetric(ColorMetric.CIEDE2000)
				.adjustments(0.05, 0.1, 0.1)
				.denoiseJpeg(true)
				.build()
		);

		for (DitheringAlgorithm algorithm : DitheringAlgorithm.values()) {
			MapArtConversionResult zeroStrength = MapArtConverter.convert(
				gradient,
				ConversionOptions.builder(everything)
					.scaleMode(ScaleMode.STRETCH)
					.dithering(algorithm)
					.ditheringStrength(0.0)
					.colorMetric(ColorMetric.CIEDE2000)
					.adjustments(0.05, 0.1, 0.1)
					.denoiseJpeg(true)
					.build()
			);
			assertEquals(noneResult.blockCounts(), zeroStrength.blockCounts());
			assertEquals(noneResult.previewArgbAt(40, 40), zeroStrength.previewArgbAt(40, 40));
		}
	}

	@Test
	void flattenSolidRunsFlattensLongPureWhiteColumnsToNormalBrightness() {
		BlockPalette everything = BlockPalettePresets.get(BlockPalettePreset.EVERYTHING);
		int[] pureWhite = filledArray(64 * 128, 0xFFFFFFFF);
		PixelImage whiteImg = new PixelImage(64, 128, pureWhite);

		MapArtConversionResult flattened = MapArtConverter.convert(
			whiteImg,
			ConversionOptions.builder(everything)
				.scaleMode(ScaleMode.STRETCH)
				.staircaseMode(true)
				.dithering(DitheringAlgorithm.NONE)
				.flattenSolidRuns(true)
				.build()
		);

		assertEquals(MapColor.Brightness.NORMAL, flattened.pixelAt(0, 0).brightness());
		assertEquals(MapColor.Brightness.NORMAL, flattened.pixelAt(63, 127).brightness());
	}

	@Test
	void voidAndGlassBackgroundFillsEmitTransparentShadesWithoutDarkBleed() {
		BlockPalette concrete = BlockPalettePresets.get(BlockPalettePreset.CONCRETE);
		int redNormal = MapColor.COLOR_RED.calculateARGBColor(MapColor.Brightness.NORMAL);
		PixelImage wideRed = new PixelImage(128, 64, filledArray(128 * 64, redNormal));

		MapArtConversionResult voidResult = MapArtConverter.convert(
			wideRed,
			ConversionOptions.builder(concrete)
				.scaleMode(ScaleMode.FIT_CONTAIN)
				.backgroundFill(BackgroundFill.VOID)
				.dithering(DitheringAlgorithm.FLOYD_STEINBERG)
				.build()
		);
		assertTrue(voidResult.pixelAt(0, 0).isAir());
		assertTrue(voidResult.pixelAt(0, 127).isAir());
		assertEquals(0x00000000, voidResult.previewArgbAt(0, 0));
		assertTrue(!voidResult.blockCounts().containsKey(Blocks.AIR));
		assertEquals(Blocks.CONCRETE.red(), voidResult.pixelAt(64, 32).block());
		assertEquals(Blocks.CONCRETE.red(), voidResult.pixelAt(64, 64).block());

		MapArtConversionResult glassResult = MapArtConverter.convert(
			wideRed,
			ConversionOptions.builder(concrete)
				.scaleMode(ScaleMode.FIT_CONTAIN)
				.backgroundFill(BackgroundFill.GLASS)
				.dithering(DitheringAlgorithm.FLOYD_STEINBERG)
				.build()
		);
		assertEquals(Blocks.GLASS, glassResult.pixelAt(0, 0).block());
		assertTrue(glassResult.pixelAt(0, 0).isMapTransparent());
		assertEquals(0x00000000, glassResult.previewArgbAt(0, 0));
		assertEquals(Blocks.CONCRETE.red(), glassResult.pixelAt(64, 64).block());
		assertTrue(glassResult.blockCounts().getOrDefault(Blocks.GLASS, 0) > 0);
	}

	private static int[] filledArray(int length, int value) {
		int[] arr = new int[length];
		java.util.Arrays.fill(arr, value);
		return arr;
	}
}
