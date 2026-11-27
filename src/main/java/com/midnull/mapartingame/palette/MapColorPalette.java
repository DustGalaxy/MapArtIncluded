package com.midnull.mapartingame.palette;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.level.material.MapColor;

/**
 * Helper for inspecting Minecraft's MapColor registry and computing shaded ARGB colors.
 */
public final class MapColorPalette {
	public static final int MAX_MAP_COLOR_ID = 64;

	private MapColorPalette() {
	}

	/**
	 * Returns all registered non-empty MapColor entries (excluding MapColor.NONE).
	 */
	public static List<MapColor> getAvailableColors() {
		List<MapColor> colors = new ArrayList<>();
		for (int id = 1; id < MAX_MAP_COLOR_ID; id++) {
			MapColor color = MapColor.byId(id);
			if (color != null && color != MapColor.NONE) {
				colors.add(color);
			}
		}
		return colors;
	}

	/**
	 * Computes the ARGB color for a MapColor ID and height brightness, or fallback if NONE/invalid.
	 */
	public static int getARGB(int mapColorId, MapColor.Brightness brightness, int fallbackArgb) {
		if (mapColorId <= 0 || mapColorId >= MAX_MAP_COLOR_ID) {
			return fallbackArgb;
		}
		MapColor mapColor = MapColor.byId(mapColorId);
		if (mapColor == null || mapColor == MapColor.NONE) {
			return fallbackArgb;
		}
		return mapColor.calculateARGBColor(brightness);
	}
}
