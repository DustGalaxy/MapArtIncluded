package com.midnull.mapartingame.convert;

import java.util.List;

/**
 * Strategy contract for quantizing a prepared RGB/ARGB image into palette shades.
 */
@FunctionalInterface
public interface DitherQuantizer {
	PaletteShade[] quantize(
		PixelImage prepared,
		List<PaletteShade> shades,
		double strength,
		ColorDistanceMetric metric,
		PaletteShade cutoutShade
	);
}
