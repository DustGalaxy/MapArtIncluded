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
	SupportMode supportMode,
	int maxHeight
) {
	public VoxelBuildOptions {
		Objects.requireNonNull(noobLineBlock, "noobLineBlock");
		Objects.requireNonNull(supportBlock, "supportBlock");
		Objects.requireNonNull(supportMode, "supportMode");
		if (maxHeight < 0) {
			throw new IllegalArgumentException("maxHeight must be >= 0, got " + maxHeight);
		}
	}

	public VoxelBuildOptions(
		boolean includeNoobLine,
		Block noobLineBlock,
		Block supportBlock,
		SupportMode supportMode
	) {
		this(includeNoobLine, noobLineBlock, supportBlock, supportMode, 0);
	}

	public static VoxelBuildOptions defaults() {
		return new VoxelBuildOptions(true, Blocks.COBBLESTONE, Blocks.COBBLESTONE, SupportMode.DEPENDENT_ONLY, 0);
	}
}
