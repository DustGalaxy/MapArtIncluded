package com.midnull.mapartingame.convert;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Background fill options used for letterboxed areas and transparent PNG regions.
 */
public enum BackgroundFill {
	WHITE("white", 0xFFFFFFFF, Blocks.AIR),
	BLACK("black", 0xFF000000, Blocks.AIR),
	GRAY("gray", 0xFF808080, Blocks.AIR),
	VOID("void", 0x00000000, Blocks.AIR),
	GLASS("glass", 0x00000000, Blocks.GLASS);

	private final String id;
	private final int argb;
	private final Block emptyBlock;

	BackgroundFill(String id, int argb, Block emptyBlock) {
		this.id = id;
		this.argb = argb;
		this.emptyBlock = emptyBlock;
	}

	public String getId() {
		return this.id;
	}

	public int argb() {
		return this.argb;
	}

	public Block emptyBlock() {
		return this.emptyBlock;
	}

	public boolean isTransparent() {
		return (this.argb >>> 24) == 0;
	}

	public String getTranslationKey() {
		return "screen.map_art_included.editor.background." + this.id;
	}

	public BackgroundFill next() {
		BackgroundFill[] values = values();
		return values[(this.ordinal() + 1) % values.length];
	}
}
