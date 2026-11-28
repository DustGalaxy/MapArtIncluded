package com.midnull.mapartingame.schematic;

/**
 * Maximum Y-height limit for 3D staircase columns before wrapping/splitting the climb.
 */
public enum StaircaseHeightLimit {
	H_320(320, "320"),
	H_256(256, "256"),
	H_128(128, "128"),
	H_64(64, "64"),
	UNLIMITED(0, "unlimited");

	private final int maxBlocks;
	private final String id;

	StaircaseHeightLimit(int maxBlocks, String id) {
		this.maxBlocks = maxBlocks;
		this.id = id;
	}

	public int maxBlocks() {
		return this.maxBlocks;
	}

	public String getId() {
		return this.id;
	}

	public String getTranslationKey() {
		return "screen.map_art_included.editor.height_limit." + this.id;
	}

	public StaircaseHeightLimit next() {
		StaircaseHeightLimit[] values = values();
		return values[(this.ordinal() + 1) % values.length];
	}
}
