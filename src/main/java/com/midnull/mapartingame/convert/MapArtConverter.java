package com.midnull.mapartingame.convert;

import com.midnull.mapartingame.palette.BlockPalette;
import java.util.List;
import java.util.Objects;
import net.minecraft.world.level.block.Blocks;

/**
 * Converts a PixelImage into quantized MapColor/Block pixels using CIELAB matching and dithering.
 */
public final class MapArtConverter {
	private record ErrorTap(int dx, int dy, float weight) {
	}

	private static final int[][] BAYER_4X4 = {
		{ 0,  8,  2, 10},
		{12,  4, 14,  6},
		{ 3, 11,  1,  9},
		{15,  7, 13,  5}
	};

	private static final int[][] BAYER_8X8 = {
		{ 0, 32,  8, 40,  2, 34, 10, 42},
		{48, 16, 56, 24, 50, 18, 58, 26},
		{12, 44,  4, 36, 14, 46,  6, 38},
		{60, 28, 52, 20, 62, 30, 54, 22},
		{ 3, 35, 11, 43,  1, 33,  9, 41},
		{51, 19, 59, 27, 49, 17, 57, 25},
		{15, 47,  7, 39, 13, 45,  5, 37},
		{63, 31, 55, 23, 61, 29, 53, 21}
	};

	private static final ErrorTap[] FLOYD_STEINBERG_KERNEL = {
		new ErrorTap( 1, 0, 7.0f / 16.0f),
		new ErrorTap(-1, 1, 3.0f / 16.0f),
		new ErrorTap( 0, 1, 5.0f / 16.0f),
		new ErrorTap( 1, 1, 1.0f / 16.0f)
	};

	private static final ErrorTap[] ATKINSON_KERNEL = {
		new ErrorTap( 1, 0, 1.0f / 8.0f),
		new ErrorTap( 2, 0, 1.0f / 8.0f),
		new ErrorTap(-1, 1, 1.0f / 8.0f),
		new ErrorTap( 0, 1, 1.0f / 8.0f),
		new ErrorTap( 1, 1, 1.0f / 8.0f),
		new ErrorTap( 0, 2, 1.0f / 8.0f)
	};

	private static final ErrorTap[] SIERRA_LITE_KERNEL = {
		new ErrorTap( 1, 0, 2.0f / 4.0f),
		new ErrorTap(-1, 1, 1.0f / 4.0f),
		new ErrorTap( 0, 1, 1.0f / 4.0f)
	};

	private static final double BAYER_SPREAD = 42.0;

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
		ColorMetric metric = options.colorMetric();
		PaletteShade cutoutShade = options.emptyBlock() == Blocks.GLASS ? PaletteShade.GLASS : PaletteShade.EMPTY;

		PaletteShade[] output;
		if (options.dithering() == DitheringAlgorithm.NONE || strength <= 1e-6) {
			output = convertNearest(prepared, shades, metric, cutoutShade);
		} else {
			output = switch (options.dithering()) {
				case NONE -> convertNearest(prepared, shades, metric, cutoutShade);
				case ORDERED_BAYER_4X4 -> convertBayer(prepared, shades, BAYER_4X4, 4, 16.0, strength, metric, cutoutShade);
				case ORDERED_BAYER_8X8 -> convertBayer(prepared, shades, BAYER_8X8, 8, 64.0, strength, metric, cutoutShade);
				case FLOYD_STEINBERG -> convertErrorDiffusion(prepared, shades, FLOYD_STEINBERG_KERNEL, strength, metric, cutoutShade);
				case ATKINSON -> convertErrorDiffusion(prepared, shades, ATKINSON_KERNEL, strength, metric, cutoutShade);
				case SIERRA_LITE -> convertErrorDiffusion(prepared, shades, SIERRA_LITE_KERNEL, strength, metric, cutoutShade);
			};
		}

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

	private static PaletteShade[] convertNearest(PixelImage image, List<PaletteShade> shades, ColorMetric metric, PaletteShade cutoutShade) {
		int width = image.width();
		int height = image.height();
		PaletteShade[] result = new PaletteShade[width * height];

		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int argb = image.getPixel(x, y);
				if (((argb >>> 24) & 0xFF) < 128) {
					result[y * width + x] = cutoutShade;
					continue;
				}
				result[y * width + x] = findNearestLab(
					(argb >>> 16) & 0xFF,
					(argb >>> 8) & 0xFF,
					argb & 0xFF,
					shades,
					metric
				);
			}
		}
		return result;
	}

	private static PaletteShade[] convertBayer(
		PixelImage image,
		List<PaletteShade> shades,
		int[][] matrix,
		int matrixSize,
		double divisor,
		double strength,
		ColorMetric metric,
		PaletteShade cutoutShade
	) {
		int width = image.width();
		int height = image.height();
		PaletteShade[] result = new PaletteShade[width * height];
		int mask = matrixSize - 1;
		double spread = BAYER_SPREAD * strength;

		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int argb = image.getPixel(x, y);
				if (((argb >>> 24) & 0xFF) < 128) {
					result[y * width + x] = cutoutShade;
					continue;
				}
				double threshold = (matrix[y & mask][x & mask] + 0.5) / divisor - 0.5;
				int delta = (int) Math.round(threshold * spread);

				int r = clampChannel(((argb >>> 16) & 0xFF) + delta);
				int g = clampChannel(((argb >>> 8) & 0xFF) + delta);
				int b = clampChannel((argb & 0xFF) + delta);
				result[y * width + x] = findNearestLab(r, g, b, shades, metric);
			}
		}
		return result;
	}

	private static PaletteShade[] convertErrorDiffusion(
		PixelImage image,
		List<PaletteShade> shades,
		ErrorTap[] kernel,
		double strength,
		ColorMetric metric,
		PaletteShade cutoutShade
	) {
		int width = image.width();
		int height = image.height();
		float[] bufR = new float[width * height];
		float[] bufG = new float[width * height];
		float[] bufB = new float[width * height];
		boolean[] opaque = new boolean[width * height];

		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int idx = y * width + x;
				int argb = image.getPixel(x, y);
				opaque[idx] = ((argb >>> 24) & 0xFF) >= 128;
				bufR[idx] = (argb >>> 16) & 0xFF;
				bufG[idx] = (argb >>> 8) & 0xFF;
				bufB[idx] = argb & 0xFF;
			}
		}

		float strengthFactor = (float) strength;
		PaletteShade[] result = new PaletteShade[width * height];
		for (int y = 0; y < height; y++) {
			boolean leftToRight = (y & 1) == 0;
			int xStart = leftToRight ? 0 : width - 1;
			int xEnd = leftToRight ? width : -1;
			int xStep = leftToRight ? 1 : -1;

			for (int x = xStart; x != xEnd; x += xStep) {
				int idx = y * width + x;
				if (!opaque[idx]) {
					result[idx] = cutoutShade;
					continue;
				}
				int r = clampChannel(Math.round(bufR[idx]));
				int g = clampChannel(Math.round(bufG[idx]));
				int b = clampChannel(Math.round(bufB[idx]));

				PaletteShade chosen = findNearestLab(r, g, b, shades, metric);
				result[idx] = chosen;

				float errR = (r - chosen.r()) * strengthFactor;
				float errG = (g - chosen.g()) * strengthFactor;
				float errB = (b - chosen.b()) * strengthFactor;

				for (ErrorTap tap : kernel) {
					distributeError(
						bufR,
						bufG,
						bufB,
						opaque,
						width,
						height,
						x + tap.dx() * xStep,
						y + tap.dy(),
						errR,
						errG,
						errB,
						tap.weight()
					);
				}
			}
		}
		return result;
	}

	private static void distributeError(
		float[] bufR,
		float[] bufG,
		float[] bufB,
		boolean[] opaque,
		int width,
		int height,
		int x,
		int y,
		float errR,
		float errG,
		float errB,
		float weight
	) {
		if (x < 0 || x >= width || y < 0 || y >= height) {
			return;
		}
		int idx = y * width + x;
		if (!opaque[idx]) {
			return;
		}
		bufR[idx] = clampFloat(bufR[idx] + errR * weight);
		bufG[idx] = clampFloat(bufG[idx] + errG * weight);
		bufB[idx] = clampFloat(bufB[idx] + errB * weight);
	}

	static PaletteShade findNearestLab(int r, int g, int b, List<PaletteShade> shades) {
		return findNearestLab(r, g, b, shades, ColorMetric.CIE76);
	}

	static PaletteShade findNearestLab(int r, int g, int b, List<PaletteShade> shades, ColorMetric metric) {
		LabColor target = LabColor.fromRgb(r, g, b);
		PaletteShade best = shades.getFirst();
		double bestDistance = Double.POSITIVE_INFINITY;

		for (PaletteShade shade : shades) {
			double distance = target.distanceSquared(shade.lab(), metric);
			if (distance < bestDistance) {
				bestDistance = distance;
				best = shade;
			}
		}
		return best;
	}

	private static int clampChannel(int value) {
		return Math.max(0, Math.min(255, value));
	}

	private static float clampFloat(float value) {
		return Math.max(0.0f, Math.min(255.0f, value));
	}
}
