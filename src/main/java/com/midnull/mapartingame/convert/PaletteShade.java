package com.midnull.mapartingame.convert;

import com.midnull.mapartingame.palette.BlockPalette;
import com.midnull.mapartingame.palette.BlockPaletteEntry;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.MapColor;

/**
 * A single selectable color shade (MapColor + Brightness) backed by a concrete Block.
 */
public record PaletteShade(
	MapColor mapColor,
	MapColor.Brightness brightness,
	Block block,
	int argb,
	int r,
	int g,
	int b,
	LabColor lab
) {
	public static final PaletteShade EMPTY = of(MapColor.NONE, MapColor.Brightness.NORMAL, Blocks.AIR);
	public static final PaletteShade GLASS = of(MapColor.NONE, MapColor.Brightness.NORMAL, Blocks.GLASS);

	private static final MapColor.Brightness[] STAIRCASE_SHADES = {
		MapColor.Brightness.LOW,
		MapColor.Brightness.NORMAL,
		MapColor.Brightness.HIGH
	};

	public boolean isAir() {
		return this.block == Blocks.AIR;
	}

	public boolean isMapTransparent() {
		return this.mapColor == MapColor.NONE || isAir();
	}

	public static PaletteShade of(MapColor mapColor, MapColor.Brightness brightness, Block block) {
		Objects.requireNonNull(mapColor, "mapColor");
		Objects.requireNonNull(brightness, "brightness");
		Objects.requireNonNull(block, "block");
		int argb = mapColor.calculateARGBColor(brightness);
		int r = (argb >>> 16) & 0xFF;
		int g = (argb >>> 8) & 0xFF;
		int b = argb & 0xFF;
		return new PaletteShade(mapColor, brightness, block, argb, r, g, b, LabColor.fromRgb(r, g, b));
	}

	/**
	 * Builds all available PaletteShades for a BlockPalette in either Staircase (3 shades) or Flat (1 shade) mode.
	 */
	public static List<PaletteShade> fromPalette(BlockPalette palette, boolean staircaseMode) {
		Objects.requireNonNull(palette, "palette");
		List<PaletteShade> shades = new ArrayList<>();
		for (BlockPaletteEntry entry : palette.getEntries()) {
			if (staircaseMode) {
				for (MapColor.Brightness brightness : STAIRCASE_SHADES) {
					shades.add(of(entry.mapColor(), brightness, entry.selectedBlock()));
				}
			} else {
				shades.add(of(entry.mapColor(), MapColor.Brightness.NORMAL, entry.selectedBlock()));
			}
		}
		return List.copyOf(shades);
	}
}
