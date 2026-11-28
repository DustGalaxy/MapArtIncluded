package com.midnull.mapartingame.convert;

/**
 * How an input image is fitted into the target N x M map pixel grid.
 */
public enum ScaleMode {
	FIT_CONTAIN("fit"),
	FILL_CROP("crop"),
	STRETCH("stretch");

	private final String id;

	ScaleMode(String id) {
		this.id = id;
	}

	public String getId() {
		return this.id;
	}

	public String getTranslationKey() {
		return "screen.map_art_included.editor.scale." + this.id;
	}

	public ScaleMode next() {
		ScaleMode[] values = values();
		return values[(this.ordinal() + 1) % values.length];
	}
}
