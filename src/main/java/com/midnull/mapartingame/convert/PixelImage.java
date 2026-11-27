package com.midnull.mapartingame.convert;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Objects;
import javax.imageio.ImageIO;

/**
 * Immutable opaque ARGB raster image decoupled from AWT/OpenGL contexts.
 */
public final class PixelImage {
	private final int width;
	private final int height;
	private final int[] argb;

	public PixelImage(int width, int height, int[] argb) {
		if (width <= 0 || height <= 0) {
			throw new IllegalArgumentException("Image dimensions must be positive: " + width + "x" + height);
		}
		Objects.requireNonNull(argb, "argb");
		if (argb.length != width * height) {
			throw new IllegalArgumentException("Expected " + (width * height) + " pixels, got " + argb.length);
		}
		this.width = width;
		this.height = height;
		this.argb = argb.clone();
	}

	public static PixelImage load(Path path) throws IOException {
		return load(path, false);
	}

	public static PixelImage loadPreservingAlpha(Path path) throws IOException {
		return load(path, true);
	}

	private static PixelImage load(Path path, boolean preserveAlpha) throws IOException {
		Objects.requireNonNull(path, "path");
		try (InputStream stream = Files.newInputStream(path)) {
			return fromBufferedImage(ImageIO.read(stream), preserveAlpha);
		}
	}

	public static PixelImage fromBufferedImage(BufferedImage image) throws IOException {
		return fromBufferedImage(image, false);
	}

	public static PixelImage fromBufferedImage(BufferedImage image, boolean preserveAlpha) throws IOException {
		if (image == null) {
			throw new IOException("Unsupported or unreadable image format");
		}
		int w = image.getWidth();
		int h = image.getHeight();
		int[] raw = image.getRGB(0, 0, w, h, null, 0, w);
		if (!preserveAlpha) {
			// Composite transparent pixels over white for opaque callers/thumbnails.
			for (int i = 0; i < raw.length; i++) {
				raw[i] = compositeOverWhite(raw[i]);
			}
		}
		return new PixelImage(w, h, raw);
	}

	/**
	 * Generates a deterministic colorful test pattern when no user image is loaded yet.
	 */
	public static PixelImage createSampleGradient(int width, int height) {
		int[] pixels = new int[width * height];
		for (int y = 0; y < height; y++) {
			float ny = height <= 1 ? 0.0f : (float) y / (height - 1);
			for (int x = 0; x < width; x++) {
				float nx = width <= 1 ? 0.0f : (float) x / (width - 1);
				int r = Math.round(nx * 255.0f);
				int g = Math.round(ny * 255.0f);
				int b = Math.round((1.0f - nx * 0.65f) * 230.0f);
				pixels[y * width + x] = 0xFF000000 | (r << 16) | (g << 8) | b;
			}
		}
		return new PixelImage(width, height, pixels);
	}

	public int width() {
		return this.width;
	}

	public int height() {
		return this.height;
	}

	public int getPixel(int x, int y) {
		return this.argb[y * this.width + x];
	}

	public int[] copyPixels() {
		return Arrays.copyOf(this.argb, this.argb.length);
	}

	/**
	 * Returns a cropped sub-image covering [x, x + cropWidth) x [y, y + cropHeight).
	 */
	public PixelImage crop(int x, int y, int cropWidth, int cropHeight) {
		if (cropWidth <= 0 || cropHeight <= 0) {
			throw new IllegalArgumentException("Crop dimensions must be positive: " + cropWidth + "x" + cropHeight);
		}
		if (x < 0 || y < 0 || x + cropWidth > this.width || y + cropHeight > this.height) {
			throw new IllegalArgumentException(
				"Crop bounds out of range: (" + x + ", " + y + ", " + cropWidth + "x" + cropHeight
					+ ") for " + this.width + "x" + this.height
			);
		}
		if (x == 0 && y == 0 && cropWidth == this.width && cropHeight == this.height) {
			return this;
		}
		int[] cropped = new int[cropWidth * cropHeight];
		for (int row = 0; row < cropHeight; row++) {
			System.arraycopy(this.argb, (y + row) * this.width + x, cropped, row * cropWidth, cropWidth);
		}
		return new PixelImage(cropWidth, cropHeight, cropped);
	}

	private static int compositeOverWhite(int argb) {
		int a = (argb >>> 24) & 0xFF;
		if (a == 255) {
			return argb;
		}
		if (a == 0) {
			return 0xFFFFFFFF;
		}
		int r = (argb >>> 16) & 0xFF;
		int g = (argb >>> 8) & 0xFF;
		int b = argb & 0xFF;
		int invA = 255 - a;
		int outR = (r * a + 255 * invA) / 255;
		int outG = (g * a + 255 * invA) / 255;
		int outB = (b * a + 255 * invA) / 255;
		return 0xFF000000 | (outR << 16) | (outG << 8) | outB;
	}
}
