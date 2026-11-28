package com.midnull.mapartingame.schematic;

/**
 * Controls where support blocks are placed beneath map-art blocks.
 */
public enum SupportMode {
	DEPENDENT_ONLY("dependent_only"),
	ALL_PIXELS("all_pixels");

	private final String id;

	SupportMode(String id) {
		this.id = id;
	}

	public String getId() {
		return this.id;
	}

	public String getTranslationKey() {
		return "screen.map_art_included.editor.support_mode." + this.id;
	}

	public SupportMode next() {
		SupportMode[] values = values();
		return values[(this.ordinal() + 1) % values.length];
	}
}
