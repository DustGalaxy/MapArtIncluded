package com.midnull.mapartingame.convert;

import java.util.Arrays;
import java.util.Objects;

/**
 * Pure-Java area-averaging / bilinear resizer targeting Minecraft's 128x128 map grid.
 */
public final class ImageResizer {
	public static final int MAP_SIZE = 128;
	public static final int DEFAULT_BACKGROUND_ARGB = 0xFFFFFFFF;

	private ImageResizer() {
	}

	public static PixelImage resizeToMapGrid(PixelImage source, int mapsWide, int mapsHigh, ScaleMode scaleMode) {
		if (mapsWide <= 0 || mapsHigh <= 0) {
			throw new IllegalArgumentException("Map grid dimensions must be positive: " + mapsWide + "x" + mapsHigh);
		}
		return resize(source, mapsWide * MAP_SIZE, mapsHigh * MAP_SIZE, scaleMode, DEFAULT_BACKGROUND_ARGB);
	}

	public static PixelImage resize(
		PixelImage source,
		int targetWidth,
		int targetHeight,
		ScaleMode scaleMode,
		int backgroundArgb
	) {
		Objects.requireNonNull(source, "source");
		Objects.requireNonNull(scaleMode, "scaleMode");
		if (targetWidth <= 0 || targetHeight <= 0) {
			throw new IllegalArgumentException("Target dimensions must be positive");
		}

		int[] dst = new int[targetWidth * targetHeight];
		Arrays.fill(dst, backgroundArgb);

		int srcW = source.width();
		int srcH = source.height();

		switch (scaleMode) {
			case STRETCH -> resampleRegion(source, 0.0, 0.0, srcW, srcH, dst, targetWidth, targetHeight, 0, 0, targetWidth, targetHeight);
			case FIT_CONTAIN -> {
				double scale = Math.min((double) targetWidth / srcW, (double) targetHeight / srcH);
				int drawW = Math.max(1, (int) Math.round(srcW * scale));
				int drawH = Math.max(1, (int) Math.round(srcH * scale));
				int offsetX = (targetWidth - drawW) / 2;
				int offsetY = (targetHeight - drawH) / 2;
				resampleRegion(source, 0.0, 0.0, srcW, srcH, dst, targetWidth, targetHeight, offsetX, offsetY, drawW, drawH);
			}
			case FILL_CROP -> {
				double targetAspect = (double) targetWidth / targetHeight;
				double srcAspect = (double) srcW / srcH;
				double cropX = 0.0;
				double cropY = 0.0;
				double cropW = srcW;
				double cropH = srcH;
				if (srcAspect > targetAspect) {
					cropW = srcH * targetAspect;
					cropX = (srcW - cropW) / 2.0;
				} else if (srcAspect < targetAspect) {
					cropH = srcW / targetAspect;
					cropY = (srcH - cropH) / 2.0;
				}
				resampleRegion(source, cropX, cropY, cropW, cropH, dst, targetWidth, targetHeight, 0, 0, targetWidth, targetHeight);
			}
		}

		return new PixelImage(targetWidth, targetHeight, dst);
	}

	private static void resampleRegion(
		PixelImage src,
		double srcX0,
		double srcY0,
		double srcRegionW,
		double srcRegionH,
		int[] dst,
		int dstStride,
		int dstTotalH,
		int dstX0,
		int dstY0,
		int dstW,
		int dstH
	) {
		double scaleX = srcRegionW / dstW;
		double scaleY = srcRegionH / dstH;
		boolean downscaleX = scaleX > 1.0;
		boolean downscaleY = scaleY > 1.0;

		for (int dy = 0; dy < dstH; dy++) {
			int outY = dstY0 + dy;
			if (outY < 0 || outY >= dstTotalH) {
				continue;
			}
			double syStart = srcY0 + dy * scaleY;
			double syEnd = srcY0 + (dy + 1) * scaleY;
			double syCenter = srcY0 + (dy + 0.5) * scaleY - 0.5;

			for (int dx = 0; dx < dstW; dx++) {
				int outX = dstX0 + dx;
				if (outX < 0 || outX >= dstStride) {
					continue;
				}
				double sxStart = srcX0 + dx * scaleX;
				double sxEnd = srcX0 + (dx + 1) * scaleX;
				double sxCenter = srcX0 + (dx + 0.5) * scaleX - 0.5;

				int sampled = (downscaleX || downscaleY)
					? sampleBox(src, sxStart, syStart, sxEnd, syEnd)
					: sampleBilinear(src, sxCenter, syCenter);
				dst[outY * dstStride + outX] = sampled;
			}
		}
	}

	private static int sampleBox(PixelImage src, double x0, double y0, double x1, double y1) {
		int minX = Math.max(0, (int) Math.floor(x0));
		int maxX = Math.min(src.width() - 1, (int) Math.floor(Math.max(x0, x1 - 1e-6)));
		int minY = Math.max(0, (int) Math.floor(y0));
		int maxY = Math.min(src.height() - 1, (int) Math.floor(Math.max(y0, y1 - 1e-6)));

		double sumR = 0.0;
		double sumG = 0.0;
		double sumB = 0.0;
		double totalWeight = 0.0;

		for (int sy = minY; sy <= maxY; sy++) {
			double wy = Math.min(y1, sy + 1.0) - Math.max(y0, sy);
			if (wy <= 0.0) {
				wy = 1.0;
			}
			for (int sx = minX; sx <= maxX; sx++) {
				double wx = Math.min(x1, sx + 1.0) - Math.max(x0, sx);
				if (wx <= 0.0) {
					wx = 1.0;
				}
				double w = wx * wy;
				int argb = src.getPixel(sx, sy);
				sumR += ((argb >>> 16) & 0xFF) * w;
				sumG += ((argb >>> 8) & 0xFF) * w;
				sumB += (argb & 0xFF) * w;
				totalWeight += w;
			}
		}

		if (totalWeight <= 0.0) {
			return src.getPixel(minX, minY);
		}
		int r = clampChannel((int) Math.round(sumR / totalWeight));
		int g = clampChannel((int) Math.round(sumG / totalWeight));
		int b = clampChannel((int) Math.round(sumB / totalWeight));
		return 0xFF000000 | (r << 16) | (g << 8) | b;
	}

	private static int sampleBilinear(PixelImage src, double sx, double sy) {
		double clampedX = Math.max(0.0, Math.min(src.width() - 1.0, sx));
		double clampedY = Math.max(0.0, Math.min(src.height() - 1.0, sy));
		int x0 = (int) Math.floor(clampedX);
		int y0 = (int) Math.floor(clampedY);
		int x1 = Math.min(src.width() - 1, x0 + 1);
		int y1 = Math.min(src.height() - 1, y0 + 1);
		double fx = clampedX - x0;
		double fy = clampedY - y0;

		int c00 = src.getPixel(x0, y0);
		int c10 = src.getPixel(x1, y0);
		int c01 = src.getPixel(x0, y1);
		int c11 = src.getPixel(x1, y1);

		int r = bilerp((c00 >>> 16) & 0xFF, (c10 >>> 16) & 0xFF, (c01 >>> 16) & 0xFF, (c11 >>> 16) & 0xFF, fx, fy);
		int g = bilerp((c00 >>> 8) & 0xFF, (c10 >>> 8) & 0xFF, (c01 >>> 8) & 0xFF, (c11 >>> 8) & 0xFF, fx, fy);
		int b = bilerp(c00 & 0xFF, c10 & 0xFF, c01 & 0xFF, c11 & 0xFF, fx, fy);
		return 0xFF000000 | (r << 16) | (g << 8) | b;
	}

	private static int bilerp(int c00, int c10, int c01, int c11, double fx, double fy) {
		double top = c00 + (c10 - c00) * fx;
		double bottom = c01 + (c11 - c01) * fx;
		return clampChannel((int) Math.round(top + (bottom - top) * fy));
	}

	private static int clampChannel(int value) {
		return Math.max(0, Math.min(255, value));
	}
}
