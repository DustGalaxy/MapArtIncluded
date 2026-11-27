package com.midnull.mapartingame.convert;

/**
 * Background fill colors used for letterboxed areas when fitting non-square images.
 */
public enum BackgroundFill {
	WHITE("white", 0xFFFFFFFF),
	BLACK("black", 0xFF000000),
	GRAY("gray", 0xFF808080);

	private final String id;
	private final int argb;

	BackgroundFill(String id, int argb) {
		this.id = id;
		this.argb = argb;
	}

	public String getId() {
		return this.id;
	}

	public int argb() {
		return this.argb;
	}

	public String getTranslationKey() {
		return "screen.mapart_in_game.editor.background." + this.id;
	}

	public BackgroundFill next() {
		BackgroundFill[] values = values();
		return values[(this.ordinal() + 1) % values.length];
	}
}
