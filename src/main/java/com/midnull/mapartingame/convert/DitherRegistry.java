package com.midnull.mapartingame.convert;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Registry of quantization and dithering strategies keyed by {@link DitheringAlgorithm} and string ID.
 */
public final class DitherRegistry {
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
	private static final Map<String, DitherQuantizer> BY_ID = new LinkedHashMap<>();

	static {
		register(DitheringAlgorithm.NONE.getId(), (img, shades, strength, metric, cutout) ->
			quantizeNearest(img, shades, metric, cutout)
		);
		register(DitheringAlgorithm.ORDERED_BAYER_4X4.getId(), (img, shades, strength, metric, cutout) ->
			quantizeBayer(img, shades, BAYER_4X4, 4, 16.0, strength, metric, cutout)
		);
		register(DitheringAlgorithm.ORDERED_BAYER_8X8.getId(), (img, shades, strength, metric, cutout) ->
			quantizeBayer(img, shades, BAYER_8X8, 8, 64.0, strength, metric, cutout)
		);
		register(DitheringAlgorithm.FLOYD_STEINBERG.getId(), (img, shades, strength, metric, cutout) ->
			quantizeErrorDiffusion(img, shades, FLOYD_STEINBERG_KERNEL, strength, metric, cutout)
		);
		register(DitheringAlgorithm.ATKINSON.getId(), (img, shades, strength, metric, cutout) ->
			quantizeErrorDiffusion(img, shades, ATKINSON_KERNEL, strength, metric, cutout)
		);
		register(DitheringAlgorithm.SIERRA_LITE.getId(), (img, shades, strength, metric, cutout) ->
			quantizeErrorDiffusion(img, shades, SIERRA_LITE_KERNEL, strength, metric, cutout)
		);
	}

	private DitherRegistry() {
	}

	public static synchronized void register(String id, DitherQuantizer quantizer) {
		String normalized = normalizeId(id);
		Objects.requireNonNull(quantizer, "quantizer");
		BY_ID.put(normalized, quantizer);
	}

	public static synchronized DitherQuantizer get(DitheringAlgorithm algorithm) {
		Objects.requireNonNull(algorithm, "algorithm");
		DitherQuantizer resolved = BY_ID.get(algorithm.getId());
		if (resolved == null) {
			throw new IllegalStateException("Unregistered dithering quantizer: " + algorithm.getId());
		}
		return resolved;
	}

	public static synchronized Optional<DitherQuantizer> find(String id) {
		if (id == null || id.isBlank()) {
			return Optional.empty();
		}
		return Optional.ofNullable(BY_ID.get(normalizeId(id)));
	}

	public static synchronized Map<String, DitherQuantizer> registeredQuantizers() {
		return Collections.unmodifiableMap(new LinkedHashMap<>(BY_ID));
	}

	public static PaletteShade[] quantizeNearest(
		PixelImage image,
		List<PaletteShade> shades,
		ColorDistanceMetric metric,
		PaletteShade cutoutShade
	) {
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

	private static PaletteShade[] quantizeBayer(
		PixelImage image,
		List<PaletteShade> shades,
		int[][] matrix,
		int matrixSize,
		double divisor,
		double strength,
		ColorDistanceMetric metric,
		PaletteShade cutoutShade
	) {
		int width = image.width();
		int height = image.height();
		PaletteShade[] result = new PaletteShade[width * height];
		double spread = BAYER_SPREAD * strength;

		for (int y = 0; y < height; y++) {
			int my = y % matrixSize;
			for (int x = 0; x < width; x++) {
				int argb = image.getPixel(x, y);
				if (((argb >>> 24) & 0xFF) < 128) {
					result[y * width + x] = cutoutShade;
					continue;
				}
				double threshold = (matrix[my][x % matrixSize] + 0.5) / divisor - 0.5;
				int delta = (int) Math.round(threshold * spread);

				int r = clampChannel(((argb >>> 16) & 0xFF) + delta);
				int g = clampChannel(((argb >>> 8) & 0xFF) + delta);
				int b = clampChannel((argb & 0xFF) + delta);
				result[y * width + x] = findNearestLab(r, g, b, shades, metric);
			}
		}
		return result;
	}

	private static PaletteShade[] quantizeErrorDiffusion(
		PixelImage image,
		List<PaletteShade> shades,
		ErrorTap[] kernel,
		double strength,
		ColorDistanceMetric metric,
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

	static PaletteShade findNearestLab(int r, int g, int b, List<PaletteShade> shades, ColorDistanceMetric metric) {
		LabColor target = LabColor.fromRgb(r, g, b);
		PaletteShade best = shades.getFirst();
		double bestDistance = Double.POSITIVE_INFINITY;

		for (PaletteShade shade : shades) {
			double distance = metric.distanceSquared(target, shade.lab());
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

	private static String normalizeId(String id) {
		if (id == null || id.isBlank()) {
			throw new IllegalArgumentException("Quantizer id must not be blank");
		}
		return id.trim().toLowerCase(Locale.ROOT);
	}
}
