package com.midnull.mapartingame.schematic;

/**
 * Controls how 3D vertical heights are computed when slicing a multi-map artwork into 1x1 tiles.
 */
public enum TileHeightMode {
	INDEPENDENT("independent"),
	CONNECTED_HEIGHT("connected");

	private final String id;

	TileHeightMode(String id) {
		this.id = id;
	}

	public String id() {
		return this.id;
	}

	public String translationKey() {
		return "screen.map_art_included.export.tile_height." + this.id;
	}

	public TileHeightMode next() {
		TileHeightMode[] values = values();
		return values[(this.ordinal() + 1) % values.length];
	}
}
