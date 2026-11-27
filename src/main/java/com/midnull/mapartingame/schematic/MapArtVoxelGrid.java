package com.midnull.mapartingame.schematic;

import com.midnull.mapartingame.convert.MapArtConversionResult;
import com.midnull.mapartingame.convert.PaletteShade;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.MossyCarpetBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.MapColor;

/**
 * Builds the 3D block layout (including optional z = 0 noob-line and support blocks) from a MapArtConversionResult.
 */
public final class MapArtVoxelGrid {
	private final int sizeX;
	private final int sizeY;
	private final int sizeZ;
	private final BlockState[] blocks;
	private final int nonAirCount;
	private final Map<Block, Integer> materialCounts;
	private final MapArtConversionResult effectiveConversion;

	private MapArtVoxelGrid(
		int sizeX,
		int sizeY,
		int sizeZ,
		BlockState[] blocks,
		int nonAirCount,
		Map<Block, Integer> materialCounts,
		MapArtConversionResult effectiveConversion
	) {
		this.sizeX = sizeX;
		this.sizeY = sizeY;
		this.sizeZ = sizeZ;
		this.blocks = blocks;
		this.nonAirCount = nonAirCount;
		this.materialCounts = materialCounts;
		this.effectiveConversion = effectiveConversion;
	}

	public static MapArtVoxelGrid build(MapArtConversionResult conversion) {
		return build(conversion, VoxelBuildOptions.defaults());
	}

	public static MapArtVoxelGrid build(MapArtConversionResult conversion, Block noobLineBlock, Block supportBlock) {
		return build(conversion, new VoxelBuildOptions(true, noobLineBlock, supportBlock, SupportMode.DEPENDENT_ONLY));
	}

	public record GridSlice(MapArtVoxelGrid grid, int originY) {
	}

	private record ColumnLayout(
		int sizeX,
		int sizeY,
		int sizeZ,
		int[][] relY,
		boolean[][] needSupport,
		BlockState[][] pixelStates,
		MapArtConversionResult effectiveConversion
	) {
	}

	public static MapArtVoxelGrid build(MapArtConversionResult conversion, VoxelBuildOptions options) {
		Objects.requireNonNull(conversion, "conversion");
		Objects.requireNonNull(options, "options");

		ColumnLayout layout = computeColumnLayout(conversion, options);
		int sizeX = layout.sizeX();
		int sizeY = layout.sizeY();
		int sizeZ = layout.sizeZ();

		BlockState supportState = prepareBlockState(options.supportBlock());
		BlockState air = Blocks.AIR.defaultBlockState();
		BlockState[] grid = new BlockState[sizeX * sizeY * sizeZ];
		java.util.Arrays.fill(grid, air);

		for (int x = 0; x < sizeX; x++) {
			for (int z = 0; z < sizeZ; z++) {
				BlockState state = layout.pixelStates()[x][z];
				if (state.isAir()) {
					continue;
				}
				int y = layout.relY()[x][z];
				int mainIdx = litematicIndex(x, y, z, sizeX, sizeZ);
				grid[mainIdx] = state;

				if (layout.needSupport()[x][z]) {
					int supportIdx = litematicIndex(x, y - 1, z, sizeX, sizeZ);
					grid[supportIdx] = supportState;
				}
			}
		}

		return fromRawVolume(sizeX, sizeY, sizeZ, grid, layout.effectiveConversion());
	}

	/**
	 * Slices an X/Z sub-box from this grid, shifting placed blocks down to a compact local Y=0 base
	 * while returning the original {@code originY} offset for world-aligned placement.
	 */
	public GridSlice sliceRegion(
		int startX,
		int startZ,
		int width,
		int length,
		MapArtConversionResult tileEffectiveConversion
	) {
		Objects.requireNonNull(tileEffectiveConversion, "tileEffectiveConversion");
		if (startX < 0 || startZ < 0 || width <= 0 || length <= 0
			|| startX + width > this.sizeX || startZ + length > this.sizeZ) {
			throw new IllegalArgumentException(
				"Slice (" + startX + ", " + startZ + ", " + width + "x" + length
					+ ") out of bounds for " + this.sizeX + "x" + this.sizeZ
			);
		}

		int minY = Integer.MAX_VALUE;
		int maxY = Integer.MIN_VALUE;
		for (int y = 0; y < this.sizeY; y++) {
			for (int lz = 0; lz < length; lz++) {
				for (int lx = 0; lx < width; lx++) {
					if (!getBlockState(startX + lx, y, startZ + lz).isAir()) {
						if (y < minY) {
							minY = y;
						}
						if (y > maxY) {
							maxY = y;
						}
					}
				}
			}
		}

		if (minY == Integer.MAX_VALUE) {
			minY = 0;
			maxY = 0;
		}
		int sliceY = maxY - minY + 1;
		BlockState air = Blocks.AIR.defaultBlockState();
		BlockState[] sliced = new BlockState[width * sliceY * length];
		java.util.Arrays.fill(sliced, air);

		for (int ly = 0; ly < sliceY; ly++) {
			int srcY = minY + ly;
			for (int lz = 0; lz < length; lz++) {
				for (int lx = 0; lx < width; lx++) {
					BlockState state = getBlockState(startX + lx, srcY, startZ + lz);
					if (!state.isAir()) {
						sliced[litematicIndex(lx, ly, lz, width, length)] = state;
					}
				}
			}
		}

		return new GridSlice(fromRawVolume(width, sliceY, length, sliced, tileEffectiveConversion), minY);
	}

	private static MapArtVoxelGrid fromRawVolume(
		int sizeX,
		int sizeY,
		int sizeZ,
		BlockState[] grid,
		MapArtConversionResult effectiveConversion
	) {
		Map<Block, Integer> counts = new LinkedHashMap<>();
		int placed = 0;
		for (BlockState state : grid) {
			if (!state.isAir()) {
				placed++;
				counts.merge(state.getBlock(), 1, Integer::sum);
			}
		}

		Map<Block, Integer> sortedCounts = new LinkedHashMap<>();
		counts.entrySet().stream()
			.sorted(
				Map.Entry.<Block, Integer>comparingByValue(Comparator.reverseOrder())
					.thenComparing(e -> BuiltInRegistries.BLOCK.getKey(e.getKey()).toString())
			)
			.forEach(entry -> sortedCounts.put(entry.getKey(), entry.getValue()));

		return new MapArtVoxelGrid(
			sizeX,
			sizeY,
			sizeZ,
			grid,
			placed,
			Collections.unmodifiableMap(sortedCounts),
			effectiveConversion
		);
	}

	/**
	 * Fast lightweight preview calculation of actual map brightness after height clamping,
	 * without allocating the full 3D BlockState[] volume.
	 */
	public static MapArtConversionResult computeEffectiveConversion(MapArtConversionResult conversion, VoxelBuildOptions options) {
		Objects.requireNonNull(conversion, "conversion");
		Objects.requireNonNull(options, "options");
		return computeColumnLayout(conversion, options).effectiveConversion();
	}

	private static ColumnLayout computeColumnLayout(MapArtConversionResult conversion, VoxelBuildOptions options) {
		int width = conversion.width();
		int mapHeight = conversion.height();
		boolean includeNoob = options.includeNoobLine();
		int zOffset = includeNoob ? 1 : 0;
		int sizeX = width;
		int sizeZ = mapHeight + zOffset;

		int[][] relY = new int[sizeX][sizeZ];
		boolean[][] needSupport = new boolean[sizeX][sizeZ];
		BlockState[][] pixelStates = new BlockState[sizeX][sizeZ];
		int maxNormalizedY = 0;

		BlockState air = Blocks.AIR.defaultBlockState();
		BlockState noobState = prepareBlockState(options.noobLineBlock());
		boolean supportAll = options.supportMode() == SupportMode.ALL_PIXELS;
		int maxHeight = options.maxHeight() > 0 ? Math.max(2, options.maxHeight()) : 0;

		for (int x = 0; x < sizeX; x++) {
			int colMinY = Integer.MAX_VALUE;
			int colMaxY = Integer.MIN_VALUE;

			if (includeNoob) {
				boolean needNoobHere = !conversion.pixelAt(x, 0).isMapTransparent() && !noobState.isAir();
				if (needNoobHere) {
					relY[x][0] = 0;
					pixelStates[x][0] = noobState;
					needSupport[x][0] = supportAll || needsSupport(options.noobLineBlock());
					colMinY = needSupport[x][0] ? -1 : 0;
					colMaxY = 0;
				} else {
					relY[x][0] = 0;
					pixelStates[x][0] = air;
					needSupport[x][0] = false;
				}
			}

			for (int mapZ = 0; mapZ < mapHeight; mapZ++) {
				int z = mapZ + zOffset;
				PaletteShade shade = conversion.pixelAt(x, mapZ);
				if (shade.isAir()) {
					pixelStates[x][z] = air;
					needSupport[x][z] = false;
					relY[x][z] = 0;
					continue;
				}

				boolean northHasBlock = z > 0 && !pixelStates[x][z - 1].isAir();
				int prevY = northHasBlock ? relY[x][z - 1] : 0;
				if (shade.isMapTransparent()) {
					// Transparent non-air blocks (e.g. glass) stay flat and never get support blocks beneath them.
					BlockState glassState = prepareBlockState(shade.block());
					pixelStates[x][z] = glassState;
					needSupport[x][z] = false;
					int y = (colMinY == Integer.MAX_VALUE) ? 0 : Math.max(colMinY, Math.min(colMaxY, prevY));
					relY[x][z] = y;
					if (colMinY == Integer.MAX_VALUE) {
						colMinY = y;
						colMaxY = y;
					} else {
						colMinY = Math.min(colMinY, y);
						colMaxY = Math.max(colMaxY, y);
					}
					continue;
				}

				int delta = switch (shade.brightness()) {
					case LOW -> -1;
					case NORMAL -> 0;
					case HIGH -> 1;
					case LOWEST -> -2;
				};
				int y = prevY + delta;

				Block pixelBlock = shade.block();
				BlockState pixelState = prepareBlockState(pixelBlock);
				pixelStates[x][z] = pixelState;
				boolean requiresSupport = !pixelState.isAir() && (supportAll || needsSupport(pixelBlock));
				needSupport[x][z] = requiresSupport;

				int lowestRequired = requiresSupport ? y - 1 : y;
				if (colMinY == Integer.MAX_VALUE) {
					colMinY = lowestRequired;
					colMaxY = y;
				} else {
					int nextMin = Math.min(colMinY, lowestRequired);
					int nextMax = Math.max(colMaxY, y);
					if (maxHeight > 0 && (nextMax - nextMin + 1) > maxHeight) {
						// Flatten to previous Y (NORMAL, delta = 0) at the height boundary instead of spiking to opposite tone.
						int minAllowedY = colMinY + (requiresSupport ? 1 : 0);
						int baseY = northHasBlock ? prevY : 0;
						y = Math.max(minAllowedY, Math.min(colMaxY, baseY));
						lowestRequired = requiresSupport ? y - 1 : y;
						colMinY = Math.min(colMinY, lowestRequired);
						colMaxY = Math.max(colMaxY, y);
					} else {
						colMinY = nextMin;
						colMaxY = nextMax;
					}
				}
				relY[x][z] = y;
			}

			if (colMinY == Integer.MAX_VALUE) {
				colMinY = 0;
				colMaxY = 0;
			}

			// Normalize column so lowest placed block (or support) sits at y = 0.
			for (int z = 0; z < sizeZ; z++) {
				if (!pixelStates[x][z].isAir()) {
					relY[x][z] -= colMinY;
				}
			}
			maxNormalizedY = Math.max(maxNormalizedY, colMaxY - colMinY);
		}

		int sizeY = maxNormalizedY + 1;

		// Recompute actual map brightness from placed relY steps so height clamping is shown honestly in preview.
		PaletteShade[] effectiveShades = new PaletteShade[width * mapHeight];
		boolean anyShadeChanged = false;
		for (int x = 0; x < width; x++) {
			for (int mapZ = 0; mapZ < mapHeight; mapZ++) {
				int z = mapZ + zOffset;
				PaletteShade original = conversion.pixelAt(x, mapZ);
				if (original.isMapTransparent()) {
					effectiveShades[mapZ * width + x] = original;
					continue;
				}
				MapColor.Brightness actualBrightness;
				if (z == 0 || pixelStates[x][z - 1].isAir()) {
					actualBrightness = original.brightness();
				} else {
					int actualDelta = relY[x][z] - relY[x][z - 1];
					if (actualDelta > 0) {
						actualBrightness = MapColor.Brightness.HIGH;
					} else if (actualDelta < 0) {
						actualBrightness = MapColor.Brightness.LOW;
					} else {
						actualBrightness = MapColor.Brightness.NORMAL;
					}
				}
				if (actualBrightness == original.brightness()) {
					effectiveShades[mapZ * width + x] = original;
				} else {
					anyShadeChanged = true;
					effectiveShades[mapZ * width + x] = PaletteShade.of(original.mapColor(), actualBrightness, original.block());
				}
			}
		}
		MapArtConversionResult effective = anyShadeChanged
			? new MapArtConversionResult(conversion.mapsWide(), conversion.mapsHigh(), conversion.staircaseMode(), effectiveShades)
			: conversion;

		return new ColumnLayout(sizeX, sizeY, sizeZ, relY, needSupport, pixelStates, effective);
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

	/**
	 * Total counts for every non-air block in the 3D grid (including map pixels, supports, and noob-line),
	 * sorted descending by count.
	 */
	public Map<Block, Integer> materialCounts() {
		return this.materialCounts;
	}

	/**
	 * Conversion result reflecting the actual vertical height deltas placed in this grid (including wrap seams).
	 */
	public MapArtConversionResult effectiveConversion() {
		return this.effectiveConversion;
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
