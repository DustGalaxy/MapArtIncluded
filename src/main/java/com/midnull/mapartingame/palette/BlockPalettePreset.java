package com.midnull.mapartingame.palette;

/**
 * Built-in block palette presets for map art generation.
 */
public enum BlockPalettePreset {
	EVERYTHING("everything"),
	CONCRETE("concrete"),
	WOOL("wool"),
	TERRACOTTA("terracotta"),
	CARPETS("carpets"),
	SURVIVAL_SAFE("survival_safe");

	private final String id;

	BlockPalettePreset(String id) {
		this.id = id;
	}

	public String getId() {
		return this.id;
	}

	public String getTranslationKey() {
		return "palette.map_art_included.preset." + this.id;
	}

	public BlockPalettePreset next() {
		BlockPalettePreset[] values = values();
		return values[(this.ordinal() + 1) % values.length];
	}
}
