package com.midnull.mapartingame.schematic;

import java.util.Objects;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Configuration for building a 3D MapArtVoxelGrid from a MapArtConversionResult.
 */
public record VoxelBuildOptions(
	boolean includeNoobLine,
	Block noobLineBlock,
	Block supportBlock,
	SupportMode supportMode
) {
	public VoxelBuildOptions {
		Objects.requireNonNull(noobLineBlock, "noobLineBlock");
		Objects.requireNonNull(supportBlock, "supportBlock");
		Objects.requireNonNull(supportMode, "supportMode");
	}

	public static VoxelBuildOptions defaults() {
		return new VoxelBuildOptions(true, Blocks.COBBLESTONE, Blocks.COBBLESTONE, SupportMode.DEPENDENT_ONLY);
	}
}
