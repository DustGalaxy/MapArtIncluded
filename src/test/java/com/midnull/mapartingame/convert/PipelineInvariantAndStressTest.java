package com.midnull.mapartingame.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.midnull.mapartingame.palette.BlockPalette;
import com.midnull.mapartingame.palette.BlockPalettePreset;
import com.midnull.mapartingame.palette.BlockPalettePresets;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PipelineInvariantAndStressTest {
	@BeforeAll
	static void bootstrapMinecraft() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void eightByEightMaxMapGridStressPipelinePreservesAllPixelAndCountInvariants() {
		BlockPalette everything = BlockPalettePresets.get(BlockPalettePreset.EVERYTHING);
		PixelImage source = PixelImage.createSampleGradient(512, 512);

		ConversionOptions options = ConversionOptions.builder(everything)
			.mapGrid(8, 8)
			.scaleMode(ScaleMode.STRETCH)
			.staircaseMode(true)
			.dithering(DitheringAlgorithm.ORDERED_BAYER_8X8)
			.flattenSolidRuns(true)
			.build();

		MapArtConversionResult base = MapArtConverter.convert(source, options);
		assertEquals(1024, base.width());
		assertEquals(1024, base.height());

		long totalBlocks = base.blockCounts().values().stream().mapToLong(Integer::intValue).sum();
		assertEquals(1024L * 1024L, totalBlocks);

		PixelEditLayer layer = new PixelEditLayer(base.width(), base.height());
		layer.beginStroke();
		layer.paintBrush(512, 512, 2, PaletteShade.EMPTY);
		layer.endStroke();
		assertEquals(13, layer.overrideCount());

		MapArtConversionResult edited = layer.applyTo(base);
		long nonAirAfter = edited.blockCounts().values().stream().mapToLong(Integer::intValue).sum();
		assertEquals(1024L * 1024L - 13L, nonAirAfter);
		assertTrue(edited.pixelAt(512, 512).isAir());
	}

	@Test
	void everyDitheringAlgorithmIsDeterministicAcrossRuns() {
		BlockPalette concrete = BlockPalettePresets.get(BlockPalettePreset.CONCRETE);
		PixelImage gradient = PixelImage.createSampleGradient(128, 128);

		for (DitheringAlgorithm algo : DitheringAlgorithm.values()) {
			ConversionOptions opts = ConversionOptions.builder(concrete)
				.dithering(algo)
				.colorMetric(ColorMetric.CIEDE2000)
				.build();
			MapArtConversionResult first = MapArtConverter.convert(gradient, opts);
			MapArtConversionResult second = MapArtConverter.convert(gradient, opts);
			assertEquals(first.blockCounts(), second.blockCounts(), "Non-deterministic counts for " + algo);
			assertEquals(first.previewArgbAt(37, 91), second.previewArgbAt(37, 91));
		}
	}
}
