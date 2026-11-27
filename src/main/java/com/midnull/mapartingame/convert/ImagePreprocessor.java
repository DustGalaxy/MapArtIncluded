package com.midnull.mapartingame.convert;

import java.util.Arrays;
import java.util.Objects;

/**
 * Pre-quantization pixel filters: brightness/contrast/saturation adjustment and edge-preserving JPEG denoise.
 */
public final class ImagePreprocessor {
	private static final int DESPECKLE_CLUSTER_TOLERANCE = 22;
	private static final int DESPECKLE_OUTLIER_THRESHOLD = 12;
	private static final int SMOOTH_EDGE_THRESHOLD = 28;

	private ImagePreprocessor() {
	}

	/**
	 * Adjusts brightness (-1..1), contrast (-1..1), and saturation (-1..1) on an image.
	 */
	public static PixelImage adjustColors(PixelImage source, double brightness, double contrast, double saturation) {
		Objects.requireNonNull(source, "source");
		double b = clampSignedUnit(brightness);
		double c = clampSignedUnit(contrast);
		double s = clampSignedUnit(saturation);

		if (Math.abs(b) < 1e-6 && Math.abs(c) < 1e-6 && Math.abs(s) < 1e-6) {
			return source;
		}

		double brightnessOffset = b * 255.0;
		double contrastFactor = c >= 0.0 ? 1.0 + c * 2.5 : 1.0 + c;
		double saturationFactor = 1.0 + s;

		int[] pixels = source.copyPixels();
		for (int i = 0; i < pixels.length; i++) {
			int argb = pixels[i];
			if (((argb >>> 24) & 0xFF) < 128) {
				pixels[i] = 0x00000000;
				continue;
			}
			double r = ((argb >>> 16) & 0xFF);
			double g = ((argb >>> 8) & 0xFF);
			double bl = (argb & 0xFF);

			r = (r - 127.5) * contrastFactor + 127.5 + brightnessOffset;
			g = (g - 127.5) * contrastFactor + 127.5 + brightnessOffset;
			bl = (bl - 127.5) * contrastFactor + 127.5 + brightnessOffset;

			r = clampDoubleChannel(r);
			g = clampDoubleChannel(g);
			bl = clampDoubleChannel(bl);

			if (Math.abs(s) >= 1e-6) {
				double luma = 0.2126 * r + 0.7152 * g + 0.0722 * bl;
				r = luma + (r - luma) * saturationFactor;
				g = luma + (g - luma) * saturationFactor;
				bl = luma + (bl - luma) * saturationFactor;
			}

			int outR = clampIntChannel((int) Math.round(r));
			int outG = clampIntChannel((int) Math.round(g));
			int outB = clampIntChannel((int) Math.round(bl));
			pixels[i] = 0xFF000000 | (outR << 16) | (outG << 8) | outB;
		}

		return new PixelImage(source.width(), source.height(), pixels);
	}

	/**
	 * Removes isolated noise dots and mild JPEG ringing on uniform regions without blurring sharp contours.
	 */
	public static PixelImage denoiseJpegArtifacts(PixelImage source) {
		Objects.requireNonNull(source, "source");
		int width = source.width();
		int height = source.height();
		if (width < 2 || height < 2) {
			return source;
		}

		int[] despeckled = despeckleIsolatedPixels(source.copyPixels(), width, height);
		int[] smoothed = smoothUniformRegions(despeckled, width, height);
		return new PixelImage(width, height, smoothed);
	}

	private static int[] despeckleIsolatedPixels(int[] input, int width, int height) {
		int[] output = input.clone();
		int[] nR = new int[8];
		int[] nG = new int[8];
		int[] nB = new int[8];
		int[] sortBuf = new int[8];

		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int cArgb = input[y * width + x];
				if (((cArgb >>> 24) & 0xFF) < 128) {
					output[y * width + x] = 0x00000000;
					continue;
				}
				int count = 0;
				for (int dy = -1; dy <= 1; dy++) {
					int ny = y + dy;
					if (ny < 0 || ny >= height) {
						continue;
					}
					for (int dx = -1; dx <= 1; dx++) {
						if (dx == 0 && dy == 0) {
							continue;
						}
						int nx = x + dx;
						if (nx < 0 || nx >= width) {
							continue;
						}
						int nArgb = input[ny * width + nx];
						if (((nArgb >>> 24) & 0xFF) < 128) {
							continue;
						}
						nR[count] = (nArgb >>> 16) & 0xFF;
						nG[count] = (nArgb >>> 8) & 0xFF;
						nB[count] = nArgb & 0xFF;
						count++;
					}
				}
				if (count == 0) {
					continue;
				}

				int medR = medianOfPrefix(nR, count, sortBuf);
				int medG = medianOfPrefix(nG, count, sortBuf);
				int medB = medianOfPrefix(nB, count, sortBuf);

				int cR = (cArgb >>> 16) & 0xFF;
				int cG = (cArgb >>> 8) & 0xFF;
				int cB = cArgb & 0xFF;

				if (maxChannelDiff(cR, cG, cB, medR, medG, medB) <= DESPECKLE_OUTLIER_THRESHOLD) {
					continue;
				}

				int matchingMedian = 0;
				int matchingCenter = 0;
				for (int i = 0; i < count; i++) {
					if (maxChannelDiff(nR[i], nG[i], nB[i], medR, medG, medB) <= DESPECKLE_CLUSTER_TOLERANCE) {
						matchingMedian++;
					}
					if (maxChannelDiff(nR[i], nG[i], nB[i], cR, cG, cB) <= DESPECKLE_CLUSTER_TOLERANCE) {
						matchingCenter++;
					}
				}

				// Replace only truly isolated 1px dots surrounded by a coherent uniform neighborhood (preserves 1px line endpoints).
				if (matchingCenter == 0 && matchingMedian >= count - 1) {
					output[y * width + x] = 0xFF000000 | (medR << 16) | (medG << 8) | medB;
				}
			}
		}
		return output;
	}

	private static int[] smoothUniformRegions(int[] input, int width, int height) {
		int[] output = new int[input.length];
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int cArgb = input[y * width + x];
				if (((cArgb >>> 24) & 0xFF) < 128) {
					output[y * width + x] = 0x00000000;
					continue;
				}
				int cR = (cArgb >>> 16) & 0xFF;
				int cG = (cArgb >>> 8) & 0xFF;
				int cB = cArgb & 0xFF;

				int sumR = cR * 2;
				int sumG = cG * 2;
				int sumB = cB * 2;
				int weight = 2;

				for (int dy = -1; dy <= 1; dy++) {
					int ny = y + dy;
					if (ny < 0 || ny >= height) {
						continue;
					}
					for (int dx = -1; dx <= 1; dx++) {
						if (dx == 0 && dy == 0) {
							continue;
						}
						int nx = x + dx;
						if (nx < 0 || nx >= width) {
							continue;
						}
						int nArgb = input[ny * width + nx];
						if (((nArgb >>> 24) & 0xFF) < 128) {
							continue;
						}
						int nR = (nArgb >>> 16) & 0xFF;
						int nG = (nArgb >>> 8) & 0xFF;
						int nB = nArgb & 0xFF;

						if (maxChannelDiff(cR, cG, cB, nR, nG, nB) <= SMOOTH_EDGE_THRESHOLD) {
							sumR += nR;
							sumG += nG;
							sumB += nB;
							weight++;
						}
					}
				}

				int outR = Math.round((float) sumR / weight);
				int outG = Math.round((float) sumG / weight);
				int outB = Math.round((float) sumB / weight);
				output[y * width + x] = 0xFF000000 | (outR << 16) | (outG << 8) | outB;
			}
		}
		return output;
	}

	private static int medianOfPrefix(int[] values, int count, int[] scratch) {
		System.arraycopy(values, 0, scratch, 0, count);
		Arrays.sort(scratch, 0, count);
		if ((count & 1) == 1) {
			return scratch[count / 2];
		}
		return (scratch[count / 2 - 1] + scratch[count / 2]) / 2;
	}

	private static int maxChannelDiff(int r1, int g1, int b1, int r2, int g2, int b2) {
		int dr = Math.abs(r1 - r2);
		int dg = Math.abs(g1 - g2);
		int db = Math.abs(b1 - b2);
		return Math.max(dr, Math.max(dg, db));
	}

	private static double clampSignedUnit(double value) {
		return Math.max(-1.0, Math.min(1.0, value));
	}

	private static double clampDoubleChannel(double value) {
		return Math.max(0.0, Math.min(255.0, value));
	}

	private static int clampIntChannel(int value) {
		return Math.max(0, Math.min(255, value));
	}
}
