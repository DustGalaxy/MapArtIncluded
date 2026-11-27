package com.midnull.mapartingame.schematic;

import com.midnull.mapartingame.convert.MapArtConversionResult;
import com.midnull.mapartingame.convert.PaletteShade;
import java.util.Objects;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.MossyCarpetBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Builds the 3D block layout (including z = 0 noob-line and support blocks) from a MapArtConversionResult.
 */
public final class MapArtVoxelGrid {
	private final int sizeX;
	private final int sizeY;
	private final int sizeZ;
	private final BlockState[] blocks;
	private final int nonAirCount;

	private MapArtVoxelGrid(int sizeX, int sizeY, int sizeZ, BlockState[] blocks, int nonAirCount) {
		this.sizeX = sizeX;
		this.sizeY = sizeY;
		this.sizeZ = sizeZ;
		this.blocks = blocks;
		this.nonAirCount = nonAirCount;
	}

	public static MapArtVoxelGrid build(MapArtConversionResult conversion) {
		return build(conversion, Blocks.COBBLESTONE, Blocks.COBBLESTONE);
	}

	public static MapArtVoxelGrid build(MapArtConversionResult conversion, Block noobLineBlock, Block supportBlock) {
		Objects.requireNonNull(conversion, "conversion");
		Objects.requireNonNull(noobLineBlock, "noobLineBlock");
		Objects.requireNonNull(supportBlock, "supportBlock");

		int width = conversion.width();
		int mapHeight = conversion.height();
		int sizeX = width;
		int sizeZ = mapHeight + 1; // z = 0 is the northern noob-line, z = 1..mapHeight are map pixels

		int[][] relY = new int[sizeX][sizeZ];
		boolean[][] needSupport = new boolean[sizeX][sizeZ];
		BlockState[][] pixelStates = new BlockState[sizeX][sizeZ];
		int maxNormalizedY = 0;

		BlockState noobState = prepareBlockState(noobLineBlock);
		BlockState supportState = prepareBlockState(supportBlock);

		for (int x = 0; x < sizeX; x++) {
			relY[x][0] = 0;
			pixelStates[x][0] = noobState;
			needSupport[x][0] = needsSupport(noobLineBlock);

			int colMinY = needSupport[x][0] ? -1 : 0;
			int colMaxY = 0;

			for (int mapZ = 0; mapZ < mapHeight; mapZ++) {
				int z = mapZ + 1;
				PaletteShade shade = conversion.pixelAt(x, mapZ);
				int delta = switch (shade.brightness()) {
					case LOW -> -1;
					case NORMAL -> 0;
					case HIGH -> 1;
					case LOWEST -> -2;
				};
				int y = relY[x][z - 1] + delta;
				relY[x][z] = y;
				pixelStates[x][z] = prepareBlockState(shade.block());
				needSupport[x][z] = needsSupport(shade.block());

				int lowestRequired = needSupport[x][z] ? y - 1 : y;
				colMinY = Math.min(colMinY, lowestRequired);
				colMaxY = Math.max(colMaxY, y);
			}

			// Normalize column so lowest placed block (or support) sits at y = 0.
			for (int z = 0; z < sizeZ; z++) {
				relY[x][z] -= colMinY;
			}
			maxNormalizedY = Math.max(maxNormalizedY, colMaxY - colMinY);
		}

		int sizeY = maxNormalizedY + 1;
		BlockState air = Blocks.AIR.defaultBlockState();
		BlockState[] grid = new BlockState[sizeX * sizeY * sizeZ];
		java.util.Arrays.fill(grid, air);

		int placed = 0;
		for (int x = 0; x < sizeX; x++) {
			for (int z = 0; z < sizeZ; z++) {
				int y = relY[x][z];
				int mainIdx = litematicIndex(x, y, z, sizeX, sizeZ);
				if (grid[mainIdx] == air && pixelStates[x][z] != air) {
					placed++;
				}
				grid[mainIdx] = pixelStates[x][z];

				if (needSupport[x][z]) {
					int supportIdx = litematicIndex(x, y - 1, z, sizeX, sizeZ);
					if (grid[supportIdx] == air && supportState != air) {
						placed++;
					}
					grid[supportIdx] = supportState;
				}
			}
		}

		return new MapArtVoxelGrid(sizeX, sizeY, sizeZ, grid, placed);
	}

	public static int litematicIndex(int x, int y, int z, int sizeX, int sizeZ) {
		return (y * sizeZ + z) * sizeX + x;
	}

	public int sizeX() {
		return this.sizeX;
	}

	public int sizeY() {
		return this.sizeY;
	}

	public int sizeZ() {
		return this.sizeZ;
	}

	public int volume() {
		return this.blocks.length;
	}

	public int nonAirCount() {
		return this.nonAirCount;
	}

	public BlockState getBlockState(int x, int y, int z) {
		return this.blocks[litematicIndex(x, y, z, this.sizeX, this.sizeZ)];
	}

	private static BlockState prepareBlockState(Block block) {
		BlockState state = block.defaultBlockState();
		if (state.hasProperty(BlockStateProperties.PERSISTENT)) {
			state = state.setValue(BlockStateProperties.PERSISTENT, true);
		}
		if (block instanceof MultifaceBlock && state.hasProperty(BlockStateProperties.DOWN)) {
			state = state.setValue(BlockStateProperties.DOWN, true);
		}
		return state;
	}

	private static boolean needsSupport(Block block) {
		return block instanceof CarpetBlock
			|| block instanceof MossyCarpetBlock
			|| block instanceof FallingBlock
			|| block instanceof MultifaceBlock
			|| block instanceof LiquidBlock;
	}
}
