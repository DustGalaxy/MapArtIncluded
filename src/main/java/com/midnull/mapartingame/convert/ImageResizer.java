package com.midnull.mapartingame.convert;

import java.util.Arrays;
import java.util.Objects;

/**
 * Pure-Java area-averaging / bilinear resizer targeting Minecraft's 128x128 map grid.
 */
public final class ImageResizer {
	public static final int MAP_SIZE = 128;
	public static final int DEFAULT_BACKGROUND_ARGB = BackgroundFill.WHITE.argb();
	public static final double MIN_ZOOM = 1.0;
	public static final double MAX_ZOOM = 8.0;
	public static final int DEFAULT_AUTO_TRIM_TOLERANCE = 12;

	private ImageResizer() {
	}

	public static PixelImage resizeToMapGrid(PixelImage source, int mapsWide, int mapsHigh, ScaleMode scaleMode) {
		return resizeToMapGrid(source, mapsWide, mapsHigh, scaleMode, DEFAULT_BACKGROUND_ARGB, 1.0, 0.0, 0.0);
	}

	public static PixelImage resizeToMapGrid(
		PixelImage source,
		int mapsWide,
		int mapsHigh,
		ScaleMode scaleMode,
		int backgroundArgb,
		double zoom,
		double panX,
		double panY
	) {
		if (mapsWide <= 0 || mapsHigh <= 0) {
			throw new IllegalArgumentException("Map grid dimensions must be positive: " + mapsWide + "x" + mapsHigh);
		}
		return resize(source, mapsWide * MAP_SIZE, mapsHigh * MAP_SIZE, scaleMode, backgroundArgb, zoom, panX, panY);
	}

	public static PixelImage resize(
		PixelImage source,
		int targetWidth,
		int targetHeight,
		ScaleMode scaleMode,
		int backgroundArgb
	) {
		return resize(source, targetWidth, targetHeight, scaleMode, backgroundArgb, 1.0, 0.0, 0.0);
	}

	public static PixelImage resize(
		PixelImage source,
		int targetWidth,
		int targetHeight,
		ScaleMode scaleMode,
		int backgroundArgb,
		double zoom,
		double panX,
		double panY
	) {
		Objects.requireNonNull(source, "source");
		Objects.requireNonNull(scaleMode, "scaleMode");
		if (targetWidth <= 0 || targetHeight <= 0) {
			throw new IllegalArgumentException("Target dimensions must be positive");
		}

		double clampedZoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, zoom));
		double clampedPanX = Math.max(-1.0, Math.min(1.0, panX));
		double clampedPanY = Math.max(-1.0, Math.min(1.0, panY));

		int[] dst = new int[targetWidth * targetHeight];
		int bgAlpha = (backgroundArgb >>> 24) & 0xFF;
		Arrays.fill(dst, bgAlpha < 128 ? 0x00000000 : backgroundArgb);

		int srcW = source.width();
		int srcH = source.height();

		switch (scaleMode) {
			case STRETCH -> {
				double regionW = srcW / clampedZoom;
				double regionH = srcH / clampedZoom;
				double regionX = panOffset(srcW, regionW, clampedPanX);
				double regionY = panOffset(srcH, regionH, clampedPanY);
				resampleRegion(source, regionX, regionY, regionW, regionH, dst, targetWidth, targetHeight, 0, 0, targetWidth, targetHeight, backgroundArgb);
			}
			case FIT_CONTAIN -> {
				double baseScale = Math.min((double) targetWidth / srcW, (double) targetHeight / srcH);
				double zoomedScale = baseScale * clampedZoom;
				double scaledW = srcW * zoomedScale;
				double scaledH = srcH * zoomedScale;
				int drawW = Math.min(targetWidth, Math.max(1, (int) Math.round(scaledW)));
				int drawH = Math.min(targetHeight, Math.max(1, (int) Math.round(scaledH)));
				int offsetX = (targetWidth - drawW) / 2;
				int offsetY = (targetHeight - drawH) / 2;
				double regionW = Math.min(srcW, srcW * (drawW / scaledW));
				double regionH = Math.min(srcH, srcH * (drawH / scaledH));
				double regionX = panOffset(srcW, regionW, clampedPanX);
				double regionY = panOffset(srcH, regionH, clampedPanY);
				resampleRegion(source, regionX, regionY, regionW, regionH, dst, targetWidth, targetHeight, offsetX, offsetY, drawW, drawH, backgroundArgb);
			}
			case FILL_CROP -> {
				double targetAspect = (double) targetWidth / targetHeight;
				double srcAspect = (double) srcW / srcH;
				double baseW = srcAspect > targetAspect ? srcH * targetAspect : srcW;
				double baseH = srcAspect < targetAspect ? srcW / targetAspect : srcH;
				double regionW = baseW / clampedZoom;
				double regionH = baseH / clampedZoom;
				double regionX = panOffset(srcW, regionW, clampedPanX);
				double regionY = panOffset(srcH, regionH, clampedPanY);
				resampleRegion(source, regionX, regionY, regionW, regionH, dst, targetWidth, targetHeight, 0, 0, targetWidth, targetHeight, backgroundArgb);
			}
		}

		return new PixelImage(targetWidth, targetHeight, dst);
	}

	/**
	 * Automatically trims uniform outer margins (e.g. white/black/solid letterbox borders) around the subject.
	 */
	public static PixelImage autoTrim(PixelImage source) {
		return autoTrim(source, DEFAULT_AUTO_TRIM_TOLERANCE);
	}

	public static PixelImage autoTrim(PixelImage source, int tolerance) {
		Objects.requireNonNull(source, "source");
		int tol = Math.max(0, tolerance);
		int w = source.width();
		int h = source.height();
		if (w <= 1 || h <= 1) {
			return source;
		}

		int topAnchor = source.getPixel(0, 0);
		int bottomAnchor = source.getPixel(0, h - 1);
		int minY = 0;
		int maxY = h - 1;
		while (minY <= maxY && isRowMatching(source, minY, 0, w - 1, topAnchor, tol)) {
			minY++;
		}
		if (minY > maxY) {
			return source;
		}
		while (maxY >= minY && isRowMatching(source, maxY, 0, w - 1, bottomAnchor, tol)) {
			maxY--;
		}

		int leftAnchor = source.getPixel(0, minY);
		int rightAnchor = source.getPixel(w - 1, minY);
		int minX = 0;
		int maxX = w - 1;
		while (minX <= maxX && isColumnMatching(source, minX, minY, maxY, leftAnchor, tol)) {
			minX++;
		}
		if (minX > maxX) {
			return source;
		}
		while (maxX >= minX && isColumnMatching(source, maxX, minY, maxY, rightAnchor, tol)) {
			maxX--;
		}

		return source.crop(minX, minY, maxX - minX + 1, maxY - minY + 1);
	}

	private static boolean isRowMatching(PixelImage image, int y, int minX, int maxX, int anchor, int tolerance) {
		for (int x = minX; x <= maxX; x++) {
			if (!colorsClose(anchor, image.getPixel(x, y), tolerance)) {
				return false;
			}
		}
		return true;
	}

	private static boolean isColumnMatching(PixelImage image, int x, int minY, int maxY, int anchor, int tolerance) {
		for (int y = minY; y <= maxY; y++) {
			if (!colorsClose(anchor, image.getPixel(x, y), tolerance)) {
				return false;
			}
		}
		return true;
	}

	private static boolean colorsClose(int argbA, int argbB, int tolerance) {
		int aA = (argbA >>> 24) & 0xFF;
		int aB = (argbB >>> 24) & 0xFF;
		if (aA < 128 && aB < 128) {
			return true;
		}
		if (Math.abs(aA - aB) > tolerance) {
			return false;
		}
		int dr = Math.abs(((argbA >>> 16) & 0xFF) - ((argbB >>> 16) & 0xFF));
		int dg = Math.abs(((argbA >>> 8) & 0xFF) - ((argbB >>> 8) & 0xFF));
		int db = Math.abs((argbA & 0xFF) - (argbB & 0xFF));
		return dr <= tolerance && dg <= tolerance && db <= tolerance;
	}

	private static double panOffset(double totalSize, double regionSize, double pan) {
		double slack = Math.max(0.0, totalSize - regionSize);
		return slack * 0.5 * (1.0 + pan);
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
		int dstH,
		int backgroundArgb
	) {
		double scaleX = srcRegionW / dstW;
		double scaleY = srcRegionH / dstH;
		boolean downscaleX = scaleX > 1.0;
		boolean downscaleY = scaleY > 1.0;
		boolean transparentBg = ((backgroundArgb >>> 24) & 0xFF) < 128;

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
				dst[outY * dstStride + outX] = applyBackgroundAlpha(sampled, backgroundArgb, transparentBg);
			}
		}
	}

	private static int applyBackgroundAlpha(int sampledArgb, int backgroundArgb, boolean transparentBg) {
		int a = (sampledArgb >>> 24) & 0xFF;
		if (transparentBg) {
			return a < 128 ? 0x00000000 : (0xFF000000 | (sampledArgb & 0x00FFFFFF));
		}
		if (a == 255) {
			return sampledArgb;
		}
		if (a == 0) {
			return backgroundArgb;
		}
		int invA = 255 - a;
		int r = (((sampledArgb >>> 16) & 0xFF) * a + ((backgroundArgb >>> 16) & 0xFF) * invA) / 255;
		int g = (((sampledArgb >>> 8) & 0xFF) * a + ((backgroundArgb >>> 8) & 0xFF) * invA) / 255;
		int b = ((sampledArgb & 0xFF) * a + (backgroundArgb & 0xFF) * invA) / 255;
		return 0xFF000000 | (r << 16) | (g << 8) | b;
	}

	private static int sampleBox(PixelImage src, double x0, double y0, double x1, double y1) {
		int minX = Math.max(0, (int) Math.floor(x0));
		int maxX = Math.min(src.width() - 1, (int) Math.floor(Math.max(x0, x1 - 1e-6)));
		int minY = Math.max(0, (int) Math.floor(y0));
		int maxY = Math.min(src.height() - 1, (int) Math.floor(Math.max(y0, y1 - 1e-6)));

		double sumR = 0.0;
		double sumG = 0.0;
		double sumB = 0.0;
		double sumA = 0.0;
		double sumAlphaWeight = 0.0;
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
				int a = (argb >>> 24) & 0xFF;
				if (a > 0) {
					double wa = w * a;
					sumR += ((argb >>> 16) & 0xFF) * wa;
					sumG += ((argb >>> 8) & 0xFF) * wa;
					sumB += (argb & 0xFF) * wa;
					sumAlphaWeight += wa;
				}
				sumA += a * w;
				totalWeight += w;
			}
		}

		if (totalWeight <= 0.0) {
			return src.getPixel(minX, minY);
		}
		int outA = clampChannel((int) Math.round(sumA / totalWeight));
		if (sumAlphaWeight <= 1e-6 || outA == 0) {
			return 0x00000000;
		}
		int r = clampChannel((int) Math.round(sumR / sumAlphaWeight));
		int g = clampChannel((int) Math.round(sumG / sumAlphaWeight));
		int b = clampChannel((int) Math.round(sumB / sumAlphaWeight));
		return (outA << 24) | (r << 16) | (g << 8) | b;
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

		double w00 = (1.0 - fx) * (1.0 - fy);
		double w10 = fx * (1.0 - fy);
		double w01 = (1.0 - fx) * fy;
		double w11 = fx * fy;

		int a00 = (c00 >>> 24) & 0xFF;
		int a10 = (c10 >>> 24) & 0xFF;
		int a01 = (c01 >>> 24) & 0xFF;
		int a11 = (c11 >>> 24) & 0xFF;

		int outA = clampChannel((int) Math.round(a00 * w00 + a10 * w10 + a01 * w01 + a11 * w11));
		double aw00 = w00 * a00;
		double aw10 = w10 * a10;
		double aw01 = w01 * a01;
		double aw11 = w11 * a11;
		double sumAW = aw00 + aw10 + aw01 + aw11;
		if (sumAW <= 1e-6 || outA == 0) {
			return 0x00000000;
		}

		int r = clampChannel((int) Math.round(
			(((c00 >>> 16) & 0xFF) * aw00 + ((c10 >>> 16) & 0xFF) * aw10
				+ ((c01 >>> 16) & 0xFF) * aw01 + ((c11 >>> 16) & 0xFF) * aw11) / sumAW
		));
		int g = clampChannel((int) Math.round(
			(((c00 >>> 8) & 0xFF) * aw00 + ((c10 >>> 8) & 0xFF) * aw10
				+ ((c01 >>> 8) & 0xFF) * aw01 + ((c11 >>> 8) & 0xFF) * aw11) / sumAW
		));
		int b = clampChannel((int) Math.round(
			((c00 & 0xFF) * aw00 + (c10 & 0xFF) * aw10
				+ (c01 & 0xFF) * aw01 + (c11 & 0xFF) * aw11) / sumAW
		));
		return (outA << 24) | (r << 16) | (g << 8) | b;
	}

	private static int clampChannel(int value) {
		return Math.max(0, Math.min(255, value));
	}
}
