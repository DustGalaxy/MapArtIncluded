package com.midnull.mapartingame.convert;

/**
 * Perceptual color distance metrics in CIE L*a*b* space.
 */
public enum ColorMetric {
	CIE76("cie76"),
	CIEDE2000("ciede2000");

	private final String id;

	ColorMetric(String id) {
		this.id = id;
	}

	public String getId() {
		return this.id;
	}

	public String getTranslationKey() {
		return "screen.map_art_included.editor.metric." + this.id;
	}

	public ColorMetric next() {
		ColorMetric[] values = values();
		return values[(this.ordinal() + 1) % values.length];
	}
}
