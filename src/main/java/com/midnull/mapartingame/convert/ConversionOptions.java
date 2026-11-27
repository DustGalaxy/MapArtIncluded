package com.midnull.mapartingame.convert;

import com.midnull.mapartingame.palette.BlockPalette;
import java.util.Objects;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Full configuration for image preprocessing, framing, color matching, and dithering.
 */
public record ConversionOptions(
	int mapsWide,
	int mapsHigh,
	ScaleMode scaleMode,
	int backgroundArgb,
	Block emptyBlock,
	double zoom,
	double panX,
	double panY,
	boolean autoTrim,
	BlockPalette palette,
	boolean staircaseMode,
	DitheringAlgorithm dithering,
	double ditheringStrength,
	ColorMetric colorMetric,
	double brightness,
	double contrast,
	double saturation,
	boolean denoiseJpeg,
	boolean flattenSolidRuns
) {
	public ConversionOptions {
		if (mapsWide <= 0 || mapsHigh <= 0) {
			throw new IllegalArgumentException("Map grid dimensions must be positive: " + mapsWide + "x" + mapsHigh);
		}
		Objects.requireNonNull(scaleMode, "scaleMode");
		emptyBlock = emptyBlock == null ? Blocks.AIR : emptyBlock;
		Objects.requireNonNull(palette, "palette");
		Objects.requireNonNull(dithering, "dithering");
		Objects.requireNonNull(colorMetric, "colorMetric");
		zoom = clampFinite(zoom, ImageResizer.MIN_ZOOM, ImageResizer.MAX_ZOOM, 1.0);
		panX = clampFinite(panX, -1.0, 1.0, 0.0);
		panY = clampFinite(panY, -1.0, 1.0, 0.0);
		ditheringStrength = clampFinite(ditheringStrength, 0.0, 1.0, 1.0);
		brightness = clampFinite(brightness, -1.0, 1.0, 0.0);
		contrast = clampFinite(contrast, -1.0, 1.0, 0.0);
		saturation = clampFinite(saturation, -1.0, 1.0, 0.0);
	}

	private static double clampFinite(double value, double min, double max, double fallback) {
		if (!Double.isFinite(value)) {
			return fallback;
		}
		return Math.max(min, Math.min(max, value));
	}

	public static Builder builder(BlockPalette palette) {
		return new Builder(palette);
	}

	public static final class Builder {
		private int mapsWide = 1;
		private int mapsHigh = 1;
		private ScaleMode scaleMode = ScaleMode.FIT_CONTAIN;
		private int backgroundArgb = ImageResizer.DEFAULT_BACKGROUND_ARGB;
		private Block emptyBlock = Blocks.AIR;
		private double zoom = 1.0;
		private double panX = 0.0;
		private double panY = 0.0;
		private boolean autoTrim = false;
		private final BlockPalette palette;
		private boolean staircaseMode = true;
		private DitheringAlgorithm dithering = DitheringAlgorithm.FLOYD_STEINBERG;
		private double ditheringStrength = 1.0;
		private ColorMetric colorMetric = ColorMetric.CIE76;
		private double brightness = 0.0;
		private double contrast = 0.0;
		private double saturation = 0.0;
		private boolean denoiseJpeg = false;
		private boolean flattenSolidRuns = false;

		private Builder(BlockPalette palette) {
			this.palette = Objects.requireNonNull(palette, "palette");
		}

		public Builder mapGrid(int mapsWide, int mapsHigh) {
			this.mapsWide = mapsWide;
			this.mapsHigh = mapsHigh;
			return this;
		}

		public Builder scaleMode(ScaleMode scaleMode) {
			this.scaleMode = scaleMode;
			return this;
		}

		public Builder backgroundArgb(int backgroundArgb) {
			this.backgroundArgb = backgroundArgb;
			return this;
		}

		public Builder emptyBlock(Block emptyBlock) {
			this.emptyBlock = emptyBlock == null ? Blocks.AIR : emptyBlock;
			return this;
		}

		public Builder backgroundFill(BackgroundFill fill) {
			Objects.requireNonNull(fill, "fill");
			this.backgroundArgb = fill.argb();
			this.emptyBlock = fill.emptyBlock();
			return this;
		}

		public Builder zoom(double zoom) {
			this.zoom = zoom;
			return this;
		}

		public Builder pan(double panX, double panY) {
			this.panX = panX;
			this.panY = panY;
			return this;
		}

		public Builder autoTrim(boolean autoTrim) {
			this.autoTrim = autoTrim;
			return this;
		}

		public Builder staircaseMode(boolean staircaseMode) {
			this.staircaseMode = staircaseMode;
			return this;
		}

		public Builder dithering(DitheringAlgorithm dithering) {
			this.dithering = dithering;
			return this;
		}

		public Builder ditheringStrength(double ditheringStrength) {
			this.ditheringStrength = ditheringStrength;
			return this;
		}

		public Builder colorMetric(ColorMetric colorMetric) {
			this.colorMetric = colorMetric;
			return this;
		}

		public Builder adjustments(double brightness, double contrast, double saturation) {
			this.brightness = brightness;
			this.contrast = contrast;
			this.saturation = saturation;
			return this;
		}

		public Builder denoiseJpeg(boolean denoiseJpeg) {
			this.denoiseJpeg = denoiseJpeg;
			return this;
		}

		public Builder flattenSolidRuns(boolean flattenSolidRuns) {
			this.flattenSolidRuns = flattenSolidRuns;
			return this;
		}

		public ConversionOptions build() {
			return new ConversionOptions(
				this.mapsWide,
				this.mapsHigh,
				this.scaleMode,
				this.backgroundArgb,
				this.emptyBlock,
				this.zoom,
				this.panX,
				this.panY,
				this.autoTrim,
				this.palette,
				this.staircaseMode,
				this.dithering,
				this.ditheringStrength,
				this.colorMetric,
				this.brightness,
				this.contrast,
				this.saturation,
				this.denoiseJpeg,
				this.flattenSolidRuns
			);
		}
	}
}
