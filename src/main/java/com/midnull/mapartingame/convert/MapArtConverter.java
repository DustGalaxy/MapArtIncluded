package com.midnull.mapartingame.convert;

import com.midnull.mapartingame.palette.BlockPalette;
import java.util.List;
import java.util.Objects;

/**
 * Converts a PixelImage into quantized MapColor/Block pixels using CIELAB matching and dithering.
 */
public final class MapArtConverter {
	private static final int[][] BAYER_4X4 = {
		{ 0,  8,  2, 10},
		{12,  4, 14,  6},
		{ 3, 11,  1,  9},
		{15,  7, 13,  5}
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
		Objects.requireNonNull(source, "source");
		Objects.requireNonNull(scaleMode, "scaleMode");
		Objects.requireNonNull(palette, "palette");
		Objects.requireNonNull(dithering, "dithering");

		List<PaletteShade> shades = PaletteShade.fromPalette(palette, staircaseMode);
		if (shades.isEmpty()) {
			throw new IllegalArgumentException("BlockPalette has no available shades");
		}

		PixelImage resized = ImageResizer.resizeToMapGrid(source, mapsWide, mapsHigh, scaleMode);
		PaletteShade[] output = switch (dithering) {
			case NONE -> convertNearest(resized, shades);
			case ORDERED_BAYER_4X4 -> convertBayer4x4(resized, shades);
			case FLOYD_STEINBERG -> convertFloydSteinberg(resized, shades);
		};
		return new MapArtConversionResult(mapsWide, mapsHigh, staircaseMode, output);
	}

	private static PaletteShade[] convertNearest(PixelImage image, List<PaletteShade> shades) {
		int width = image.width();
		int height = image.height();
		PaletteShade[] result = new PaletteShade[width * height];

		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int argb = image.getPixel(x, y);
				result[y * width + x] = findNearestLab(
					(argb >>> 16) & 0xFF,
					(argb >>> 8) & 0xFF,
					argb & 0xFF,
					shades
				);
			}
		}
		return result;
	}

	private static PaletteShade[] convertBayer4x4(PixelImage image, List<PaletteShade> shades) {
		int width = image.width();
		int height = image.height();
		PaletteShade[] result = new PaletteShade[width * height];

		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int argb = image.getPixel(x, y);
				double threshold = (BAYER_4X4[y & 3][x & 3] + 0.5) / 16.0 - 0.5;
				int delta = (int) Math.round(threshold * BAYER_SPREAD);

				int r = clampChannel(((argb >>> 16) & 0xFF) + delta);
				int g = clampChannel(((argb >>> 8) & 0xFF) + delta);
				int b = clampChannel((argb & 0xFF) + delta);
				result[y * width + x] = findNearestLab(r, g, b, shades);
			}
		}
		return result;
	}

	private static PaletteShade[] convertFloydSteinberg(PixelImage image, List<PaletteShade> shades) {
		int width = image.width();
		int height = image.height();
		float[] bufR = new float[width * height];
		float[] bufG = new float[width * height];
		float[] bufB = new float[width * height];

		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int idx = y * width + x;
				int argb = image.getPixel(x, y);
				bufR[idx] = (argb >>> 16) & 0xFF;
				bufG[idx] = (argb >>> 8) & 0xFF;
				bufB[idx] = argb & 0xFF;
			}
		}

		PaletteShade[] result = new PaletteShade[width * height];
		for (int y = 0; y < height; y++) {
			boolean leftToRight = (y & 1) == 0;
			int xStart = leftToRight ? 0 : width - 1;
			int xEnd = leftToRight ? width : -1;
			int xStep = leftToRight ? 1 : -1;

			for (int x = xStart; x != xEnd; x += xStep) {
				int idx = y * width + x;
				int r = clampChannel(Math.round(bufR[idx]));
				int g = clampChannel(Math.round(bufG[idx]));
				int b = clampChannel(Math.round(bufB[idx]));

				PaletteShade chosen = findNearestLab(r, g, b, shades);
				result[idx] = chosen;

				float errR = r - chosen.r();
				float errG = g - chosen.g();
				float errB = b - chosen.b();

				distributeError(bufR, bufG, bufB, width, height, x + xStep, y, errR, errG, errB, 7.0f / 16.0f);
				distributeError(bufR, bufG, bufB, width, height, x - xStep, y + 1, errR, errG, errB, 3.0f / 16.0f);
				distributeError(bufR, bufG, bufB, width, height, x, y + 1, errR, errG, errB, 5.0f / 16.0f);
				distributeError(bufR, bufG, bufB, width, height, x + xStep, y + 1, errR, errG, errB, 1.0f / 16.0f);
			}
		}
		return result;
	}

	private static void distributeError(
		float[] bufR,
		float[] bufG,
		float[] bufB,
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
		bufR[idx] = clampFloat(bufR[idx] + errR * weight);
		bufG[idx] = clampFloat(bufG[idx] + errG * weight);
		bufB[idx] = clampFloat(bufB[idx] + errB * weight);
	}

	static PaletteShade findNearestLab(int r, int g, int b, List<PaletteShade> shades) {
		LabColor target = LabColor.fromRgb(r, g, b);
		PaletteShade best = shades.getFirst();
		double bestDistance = Double.POSITIVE_INFINITY;

		for (PaletteShade shade : shades) {
			double distance = target.distanceSquared(shade.lab());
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
