package com.midnull.mapartingame.convert;

/**
 * Dithering modes supported during image-to-map-art conversion.
 */
public enum DitheringAlgorithm {
	FLOYD_STEINBERG("floyd_steinberg"),
	ATKINSON("atkinson"),
	SIERRA_LITE("sierra_lite"),
	ORDERED_BAYER_4X4("bayer_4x4"),
	ORDERED_BAYER_8X8("bayer_8x8"),
	NONE("none");

	private final String id;

	DitheringAlgorithm(String id) {
		this.id = id;
	}

	public String getId() {
		return this.id;
	}

	public String getTranslationKey() {
		return "screen.map_art_included.editor.dithering." + this.id;
	}

	public DitheringAlgorithm next() {
		DitheringAlgorithm[] values = values();
		return values[(this.ordinal() + 1) % values.length];
	}
}
