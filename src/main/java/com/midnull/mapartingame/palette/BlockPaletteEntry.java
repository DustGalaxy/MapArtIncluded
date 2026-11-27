package com.midnull.mapartingame.palette;

import java.util.List;
import java.util.Objects;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.MapColor;

/**
 * Maps a single MapColor to its selected building block and valid candidate blocks in a palette.
 */
public record BlockPaletteEntry(MapColor mapColor, Block selectedBlock, List<Block> availableBlocks) {
	public BlockPaletteEntry {
		Objects.requireNonNull(mapColor, "mapColor");
		Objects.requireNonNull(selectedBlock, "selectedBlock");
		Objects.requireNonNull(availableBlocks, "availableBlocks");
		if (mapColor == MapColor.NONE) {
			throw new IllegalArgumentException("MapColor.NONE cannot be used in a block palette");
		}
		availableBlocks = List.copyOf(availableBlocks);
		if (availableBlocks.isEmpty()) {
			throw new IllegalArgumentException("availableBlocks must not be empty");
		}
		if (selectedBlock.defaultMapColor() != mapColor) {
			throw new IllegalArgumentException(
				"Block " + selectedBlock + " has MapColor " + selectedBlock.defaultMapColor().id + ", expected " + mapColor.id
			);
		}
		for (Block block : availableBlocks) {
			if (block.defaultMapColor() != mapColor) {
				throw new IllegalArgumentException(
					"Candidate block " + block + " has MapColor " + block.defaultMapColor().id + ", expected " + mapColor.id
				);
			}
		}
		if (!availableBlocks.contains(selectedBlock)) {
			throw new IllegalArgumentException("selectedBlock must be present in availableBlocks");
		}
	}

	public BlockPaletteEntry withSelectedBlock(Block block) {
		return new BlockPaletteEntry(this.mapColor, block, this.availableBlocks);
	}
}
