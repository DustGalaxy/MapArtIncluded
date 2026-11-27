package com.midnull.mapartingame.convert;

import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.world.level.block.Block;

/**
 * Output of converting an image to quantized map-art pixels and block assignments.
 */
public final class MapArtConversionResult {
	private final int mapsWide;
	private final int mapsHigh;
	private final int width;
	private final int height;
	private final boolean staircaseMode;
	private final PaletteShade[] pixels;
	private final int[] previewArgb;
	private final Map<Block, Integer> blockCounts;

	public MapArtConversionResult(
		int mapsWide,
		int mapsHigh,
		boolean staircaseMode,
		PaletteShade[] pixels
	) {
		if (mapsWide <= 0 || mapsHigh <= 0) {
			throw new IllegalArgumentException("Map grid dimensions must be positive");
		}
		this.mapsWide = mapsWide;
		this.mapsHigh = mapsHigh;
		this.width = mapsWide * ImageResizer.MAP_SIZE;
		this.height = mapsHigh * ImageResizer.MAP_SIZE;
		this.staircaseMode = staircaseMode;
		Objects.requireNonNull(pixels, "pixels");
		if (pixels.length != this.width * this.height) {
			throw new IllegalArgumentException("Expected " + (this.width * this.height) + " pixels, got " + pixels.length);
		}
		this.pixels = pixels.clone();
		this.previewArgb = new int[pixels.length];

		Map<Block, Integer> counts = new LinkedHashMap<>();
		for (int i = 0; i < this.pixels.length; i++) {
			PaletteShade shade = Objects.requireNonNull(this.pixels[i], "Null shade at index " + i);
			this.previewArgb[i] = shade.isMapTransparent() ? 0x00000000 : shade.argb();
			if (!shade.isAir()) {
				counts.merge(shade.block(), 1, Integer::sum);
			}
		}

		Map<Block, Integer> sortedCounts = new LinkedHashMap<>();
		counts.entrySet().stream()
			.sorted(Map.Entry.<Block, Integer>comparingByValue(Comparator.reverseOrder()))
			.forEach(entry -> sortedCounts.put(entry.getKey(), entry.getValue()));
		this.blockCounts = Collections.unmodifiableMap(sortedCounts);
	}

	public int mapsWide() {
		return this.mapsWide;
	}

	public int mapsHigh() {
		return this.mapsHigh;
	}

	public int width() {
		return this.width;
	}

	public int height() {
		return this.height;
	}

	public boolean staircaseMode() {
		return this.staircaseMode;
	}

	public PaletteShade pixelAt(int x, int y) {
		return this.pixels[y * this.width + x];
	}

	public int previewArgbAt(int x, int y) {
		return this.previewArgb[y * this.width + x];
	}

	public int[] copyPreviewArgb() {
		return Arrays.copyOf(this.previewArgb, this.previewArgb.length);
	}

	public Map<Block, Integer> blockCounts() {
		return this.blockCounts;
	}

	public int uniqueBlockCount() {
		return this.blockCounts.size();
	}

	/**
	 * Extracts a single 1x1 (128x128) map tile from this conversion result.
	 */
	public MapArtConversionResult sliceTile(int tileCol, int tileRow) {
		if (tileCol < 0 || tileCol >= this.mapsWide || tileRow < 0 || tileRow >= this.mapsHigh) {
			throw new IllegalArgumentException(
				"Tile (" + tileCol + ", " + tileRow + ") out of bounds for " + this.mapsWide + "x" + this.mapsHigh
			);
		}
		int tileSize = ImageResizer.MAP_SIZE;
		int startX = tileCol * tileSize;
		int startY = tileRow * tileSize;
		PaletteShade[] tilePixels = new PaletteShade[tileSize * tileSize];
		for (int ly = 0; ly < tileSize; ly++) {
			int srcOffset = (startY + ly) * this.width + startX;
			System.arraycopy(this.pixels, srcOffset, tilePixels, ly * tileSize, tileSize);
		}
		return new MapArtConversionResult(1, 1, this.staircaseMode, tilePixels);
	}
}
