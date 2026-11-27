package com.midnull.mapartingame.convert;

import com.midnull.mapartingame.palette.BlockPalette;
import java.util.List;
import java.util.Objects;
import net.minecraft.world.level.block.Blocks;

/**
 * Converts a PixelImage into quantized MapColor/Block pixels using CIELAB matching and dithering.
 */
public final class MapArtConverter {
	private MapArtConverter() {
	}

	public static MapArtConversionResult convert(
		PixelImage source,
		int mapsWide,
		int mapsHigh,
		ScaleMode scaleMode,
		BlockPalette palette,
		boolean staircaseMode,
		DitheringAlgorithm dithering
	) {
		ConversionOptions options = ConversionOptions.builder(palette)
			.mapGrid(mapsWide, mapsHigh)
			.scaleMode(scaleMode)
			.staircaseMode(staircaseMode)
			.dithering(dithering)
			.build();
		return convert(source, options);
	}

	/**
	 * Runs framing (Auto-Trim, resize/zoom/pan), color adjustments, and optional JPEG denoise before quantization.
	 */
	public static PixelImage prepareInputImage(PixelImage source, ConversionOptions options) {
		Objects.requireNonNull(source, "source");
		Objects.requireNonNull(options, "options");

		PixelImage working = options.autoTrim() ? ImageResizer.autoTrim(source) : source;
		PixelImage resized = ImageResizer.resizeToMapGrid(
			working,
			options.mapsWide(),
			options.mapsHigh(),
			options.scaleMode(),
			options.backgroundArgb(),
			options.zoom(),
			options.panX(),
			options.panY()
		);
		PixelImage adjusted = ImagePreprocessor.adjustColors(
			resized,
			options.brightness(),
			options.contrast(),
			options.saturation()
		);
		return options.denoiseJpeg() ? ImagePreprocessor.denoiseJpegArtifacts(adjusted) : adjusted;
	}

	public static MapArtConversionResult convert(PixelImage source, ConversionOptions options) {
		Objects.requireNonNull(source, "source");
		Objects.requireNonNull(options, "options");

		List<PaletteShade> shades = PaletteShade.fromPalette(options.palette(), options.staircaseMode());
		if (shades.isEmpty()) {
			throw new IllegalArgumentException("BlockPalette has no available shades");
		}

		PixelImage prepared = prepareInputImage(source, options);
		double strength = options.ditheringStrength();
		ColorDistanceMetric metric = ColorMetricRegistry.get(options.colorMetric());
		PaletteShade cutoutShade = options.emptyBlock() == Blocks.GLASS ? PaletteShade.GLASS : PaletteShade.EMPTY;

		DitherQuantizer quantizer = (strength <= 1e-6)
			? DitherRegistry.get(DitheringAlgorithm.NONE)
			: DitherRegistry.get(options.dithering());
		PaletteShade[] output = quantizer.quantize(prepared, shades, strength, metric, cutoutShade);

		if (options.staircaseMode() && options.flattenSolidRuns()) {
			flattenLongMonotonicRuns(output, prepared.width(), prepared.height(), 16);
		}

		return new MapArtConversionResult(options.mapsWide(), options.mapsHigh(), options.staircaseMode(), output);
	}

	/**
	 * Converts long contiguous vertical runs (>= minRunLength) of the same non-normal shade
	 * into NORMAL brightness so solid margins/backgrounds stay flat instead of climbing to world height limits.
	 */
	static void flattenLongMonotonicRuns(PaletteShade[] pixels, int width, int height, int minRunLength) {
		for (int x = 0; x < width; x++) {
			int runStart = 0;
			while (runStart < height) {
				PaletteShade first = pixels[runStart * width + x];
				if (first.isMapTransparent() || first.brightness() == net.minecraft.world.level.material.MapColor.Brightness.NORMAL) {
					runStart++;
					continue;
				}
				int runEnd = runStart + 1;
				while (runEnd < height) {
					PaletteShade next = pixels[runEnd * width + x];
					if (next.isMapTransparent()
						|| next.mapColor() != first.mapColor()
						|| next.brightness() != first.brightness()
						|| next.block() != first.block()) {
						break;
					}
					runEnd++;
				}
				if (runEnd - runStart >= minRunLength) {
					PaletteShade flat = PaletteShade.of(
						first.mapColor(),
						net.minecraft.world.level.material.MapColor.Brightness.NORMAL,
						first.block()
					);
					for (int z = runStart; z < runEnd; z++) {
						pixels[z * width + x] = flat;
					}
				}
				runStart = runEnd;
			}
		}
	}

	static PaletteShade findNearestLab(int r, int g, int b, List<PaletteShade> shades) {
		return findNearestLab(r, g, b, shades, ColorMetric.CIE76);
	}

	static PaletteShade findNearestLab(int r, int g, int b, List<PaletteShade> shades, ColorMetric metric) {
		return DitherRegistry.findNearestLab(r, g, b, shades, ColorMetricRegistry.get(metric));
	}
}
