package com.midnull.mapartingame.schematic;

import com.midnull.mapartingame.convert.MapArtConversionResult;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Exports a MapArtConversionResult or MapArtVoxelGrid as a vanilla Minecraft Structure Block .nbt file.
 */
public final class VanillaStructureExporter {
	private VanillaStructureExporter() {
	}

	public static Path export(MapArtConversionResult conversion, Path outputFile) throws IOException {
		return export(conversion, VoxelBuildOptions.defaults(), outputFile);
	}

	public static Path export(
		MapArtConversionResult conversion,
		VoxelBuildOptions voxelOptions,
		Path outputFile
	) throws IOException {
		Objects.requireNonNull(conversion, "conversion");
		Objects.requireNonNull(voxelOptions, "voxelOptions");
		Objects.requireNonNull(outputFile, "outputFile");
		return exportGrid(MapArtVoxelGrid.build(conversion, voxelOptions), outputFile);
	}

	public static Path exportGrid(MapArtVoxelGrid grid, Path outputFile) throws IOException {
		Objects.requireNonNull(grid, "grid");
		Objects.requireNonNull(outputFile, "outputFile");
		CompoundTag root = toNbt(grid);
		Path parent = outputFile.getParent();
		if (parent != null) {
			Files.createDirectories(parent);
		}
		NbtIo.writeCompressed(root, outputFile);
		return outputFile;
	}

	public static void exportGridToStream(MapArtVoxelGrid grid, OutputStream output) throws IOException {
		Objects.requireNonNull(grid, "grid");
		Objects.requireNonNull(output, "output");
		NbtIo.writeCompressed(toNbt(grid), output);
	}

	public static CompoundTag toNbt(MapArtVoxelGrid grid) {
		Objects.requireNonNull(grid, "grid");

		List<BlockState> palette = new ArrayList<>();
		Map<BlockState, Integer> paletteIndices = new LinkedHashMap<>();
		ListTag blocksTag = new ListTag();

		for (int y = 0; y < grid.sizeY(); y++) {
			for (int z = 0; z < grid.sizeZ(); z++) {
				for (int x = 0; x < grid.sizeX(); x++) {
					BlockState state = grid.getBlockState(x, y, z);
					if (state.isAir()) {
						continue;
					}
					int stateIdx = paletteIndices.computeIfAbsent(state, key -> {
						int nextId = palette.size();
						palette.add(key);
						return nextId;
					});

					CompoundTag blockTag = new CompoundTag();
					blockTag.put("pos", intList(x, y, z));
					blockTag.putInt("state", stateIdx);
					blocksTag.add(blockTag);
				}
			}
		}

		ListTag paletteTag = new ListTag();
		for (BlockState state : palette) {
			paletteTag.add(NbtUtils.writeBlockState(state));
		}

		CompoundTag root = new CompoundTag();
		root.put("size", intList(grid.sizeX(), grid.sizeY(), grid.sizeZ()));
		root.put("palette", paletteTag);
		root.put("blocks", blocksTag);
		root.put("entities", new ListTag());
		return NbtUtils.addCurrentDataVersion(root);
	}

	private static ListTag intList(int x, int y, int z) {
		ListTag list = new ListTag();
		list.add(IntTag.valueOf(x));
		list.add(IntTag.valueOf(y));
		list.add(IntTag.valueOf(z));
		return list;
	}
}
