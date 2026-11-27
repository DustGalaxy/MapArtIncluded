package com.midnull.mapartingame.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.midnull.mapartingame.palette.BlockPalette;
import com.midnull.mapartingame.palette.BlockPalettePreset;
import com.midnull.mapartingame.palette.BlockPalettePresets;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class StrategyRegistryContractTest {
	@BeforeAll
	static void bootstrapMinecraft() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void everyDitheringAlgorithmAndColorMetricIsRegistered() {
		for (DitheringAlgorithm algo : DitheringAlgorithm.values()) {
			assertNotNull(DitherRegistry.get(algo), "Missing quantizer for " + algo);
			assertTrue(DitherRegistry.find(algo.getId()).isPresent());
			assertTrue(DitherRegistry.find(" " + algo.getId().toUpperCase() + " ").isPresent());
		}
		for (ColorMetric metric : ColorMetric.values()) {
			assertNotNull(ColorMetricRegistry.get(metric), "Missing metric for " + metric);
			assertTrue(ColorMetricRegistry.find(metric.getId()).isPresent());
		}
		assertTrue(DitherRegistry.find("missing_algo").isEmpty());
		assertTrue(ColorMetricRegistry.find("").isEmpty());
	}

	@Test
	void customMetricAndQuantizerCanBeRegisteredAndQueried() {
		ColorMetricRegistry.register("test_l1_lab", (a, b) ->
			Math.abs(a.l() - b.l()) + Math.abs(a.a() - b.a()) + Math.abs(a.b() - b.b())
		);
		ColorDistanceMetric customMetric = ColorMetricRegistry.find("test_l1_lab").orElseThrow();
		double dist = customMetric.distanceSquared(new LabColor(50, 10, -5), new LabColor(40, 10, 5));
		assertEquals(20.0, dist, 1e-9);

		DitherRegistry.register("test_constant_cutout", (img, shades, strength, metric, cutout) -> {
			PaletteShade[] arr = new PaletteShade[img.width() * img.height()];
			java.util.Arrays.fill(arr, cutout);
			return arr;
		});
		DitherQuantizer customQuant = DitherRegistry.find("test_constant_cutout").orElseThrow();
		PixelImage img = PixelImage.createSampleGradient(4, 4);
		PaletteShade[] out = customQuant.quantize(img, List.of(), 1.0, customMetric, PaletteShade.GLASS);
		assertEquals(16, out.length);
		assertEquals(Blocks.GLASS, out[0].block());
	}

	@Test
	void conversionOptionsValidatesBoundsAndClampsRanges() {
		BlockPalette concrete = BlockPalettePresets.get(BlockPalettePreset.CONCRETE);
		assertThrows(IllegalArgumentException.class, () -> ConversionOptions.builder(concrete).mapGrid(0, 1).build());
		assertThrows(IllegalArgumentException.class, () -> ConversionOptions.builder(concrete).mapGrid(1, -2).build());

		ConversionOptions clamped = ConversionOptions.builder(concrete)
			.zoom(99.0)
			.pan(-5.0, 5.0)
			.ditheringStrength(2.5)
			.adjustments(-9.0, 9.0, -3.0)
			.build();
		assertEquals(ImageResizer.MAX_ZOOM, clamped.zoom());
		assertEquals(-1.0, clamped.panX());
		assertEquals(1.0, clamped.panY());
		assertEquals(1.0, clamped.ditheringStrength());
		assertEquals(-1.0, clamped.brightness());
		assertEquals(1.0, clamped.contrast());
		assertEquals(-1.0, clamped.saturation());

		ConversionOptions nanSafe = ConversionOptions.builder(concrete)
			.zoom(Double.NaN)
			.pan(Double.NaN, Double.POSITIVE_INFINITY)
			.ditheringStrength(Double.NaN)
			.adjustments(Double.NaN, Double.NEGATIVE_INFINITY, Double.NaN)
			.build();
		assertEquals(1.0, nanSafe.zoom());
		assertEquals(0.0, nanSafe.panX());
		assertEquals(0.0, nanSafe.panY());
		assertEquals(1.0, nanSafe.ditheringStrength());
		assertEquals(0.0, nanSafe.brightness());
		assertEquals(0.0, nanSafe.contrast());
		assertEquals(0.0, nanSafe.saturation());
	}
}
