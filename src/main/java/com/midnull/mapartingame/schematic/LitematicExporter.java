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
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * Exports a MapArtConversionResult (or MapArtVoxelGrid) as a Litematica .litematic schematic file.
 */
public final class LitematicExporter {
	public static final int LITEMATIC_VERSION = 6;
	public static final int LITEMATIC_SUB_VERSION = 1;
	public static final String DEFAULT_REGION_NAME = "MapArt";
	public static final String SOURCE_IMAGE_METADATA_KEY = "MapArtSourceImage";

	private LitematicExporter() {
	}

	public static Path export(
		MapArtConversionResult conversion,
		Path outputFile,
		String schematicName,
		String author
	) throws IOException {
		return export(conversion, VoxelBuildOptions.defaults(), outputFile, schematicName, author, null);
	}

	public static Path export(
		MapArtConversionResult conversion,
		VoxelBuildOptions voxelOptions,
		Path outputFile,
		String schematicName,
		String author,
		String sourceImageName
	) throws IOException {
		Objects.requireNonNull(conversion, "conversion");
		Objects.requireNonNull(voxelOptions, "voxelOptions");
		Objects.requireNonNull(outputFile, "outputFile");
		MapArtVoxelGrid grid = MapArtVoxelGrid.build(conversion, voxelOptions);
		String description = String.format(
			"MapArt %dx%d maps (%s)",
			conversion.mapsWide(),
			conversion.mapsHigh(),
			conversion.staircaseMode() ? "Staircase 3D" : "Flat 2D"
		);
		return exportGrid(grid, outputFile, schematicName, author, description, sourceImageName);
	}

	public static Path exportGrid(
		MapArtVoxelGrid grid,
		Path outputFile,
		String schematicName,
		String author,
		String description,
		String sourceImageName
	) throws IOException {
		Objects.requireNonNull(grid, "grid");
		Objects.requireNonNull(outputFile, "outputFile");
		CompoundTag root = toNbt(grid, schematicName, author, description, sourceImageName);
		Path parent = outputFile.getParent();
		if (parent != null) {
			Files.createDirectories(parent);
		}
		NbtIo.writeCompressed(root, outputFile);
		return outputFile;
	}

	public static void exportGridToStream(
		MapArtVoxelGrid grid,
		OutputStream output,
		String schematicName,
		String author,
		String description,
		String sourceImageName
	) throws IOException {
		Objects.requireNonNull(grid, "grid");
		Objects.requireNonNull(output, "output");
		CompoundTag root = toNbt(grid, schematicName, author, description, sourceImageName);
		NbtIo.writeCompressed(root, output);
	}

	public static CompoundTag toNbt(
		MapArtVoxelGrid grid,
		String schematicName,
		String author,
		String description
	) {
		return toNbt(grid, schematicName, author, description, null);
	}

	public static CompoundTag toNbt(
		MapArtVoxelGrid grid,
		String schematicName,
		String author,
		String description,
		String sourceImageName
	) {
		Objects.requireNonNull(grid, "grid");
		String safeName = (schematicName == null || schematicName.isBlank()) ? "MapArt" : schematicName;
		String safeAuthor = (author == null || author.isBlank()) ? "Map Art Included" : author;
		String safeDescription = description == null ? "" : description;

		List<BlockState> palette = new ArrayList<>();
		Map<BlockState, Integer> paletteIndices = new LinkedHashMap<>();
		BlockState air = Blocks.AIR.defaultBlockState();
		palette.add(air);
		paletteIndices.put(air, 0);

		int volume = grid.volume();
		for (int y = 0; y < grid.sizeY(); y++) {
			for (int z = 0; z < grid.sizeZ(); z++) {
				for (int x = 0; x < grid.sizeX(); x++) {
					BlockState state = grid.getBlockState(x, y, z);
					paletteIndices.computeIfAbsent(state, key -> {
						int nextId = palette.size();
						palette.add(key);
						return nextId;
					});
				}
			}
		}

		int bitsPerEntry = LitematicBitArray.bitsForPaletteSize(palette.size());
		LitematicBitArray bitArray = new LitematicBitArray(bitsPerEntry, volume);
		for (int y = 0; y < grid.sizeY(); y++) {
			for (int z = 0; z < grid.sizeZ(); z++) {
				for (int x = 0; x < grid.sizeX(); x++) {
					int paletteIndex = paletteIndices.get(grid.getBlockState(x, y, z));
					int idx = MapArtVoxelGrid.litematicIndex(x, y, z, grid.sizeX(), grid.sizeZ());
					bitArray.set(idx, paletteIndex);
				}
			}
		}

		ListTag paletteTag = new ListTag();
		for (BlockState state : palette) {
			paletteTag.add(writeLitematicBlockState(state));
		}

		CompoundTag regionTag = new CompoundTag();
		regionTag.put("Position", vec3i(0, 0, 0));
		regionTag.put("Size", vec3i(grid.sizeX(), grid.sizeY(), grid.sizeZ()));
		regionTag.put("BlockStatePalette", paletteTag);
		regionTag.putLongArray("BlockStates", bitArray.toLongArray());
		regionTag.put("Entities", new ListTag());
		regionTag.put("TileEntities", new ListTag());
		regionTag.put("PendingBlockTicks", new ListTag());
		regionTag.put("PendingFluidTicks", new ListTag());

		CompoundTag regionsTag = new CompoundTag();
		regionsTag.put(DEFAULT_REGION_NAME, regionTag);

		long now = System.currentTimeMillis();
		CompoundTag metadataTag = new CompoundTag();
		metadataTag.putString("Name", safeName);
		metadataTag.putString("Author", safeAuthor);
		metadataTag.putString("Description", safeDescription);
		metadataTag.putLong("TimeCreated", now);
		metadataTag.putLong("TimeModified", now);
		metadataTag.putInt("RegionCount", 1);
		metadataTag.putInt("TotalBlocks", grid.nonAirCount());
		metadataTag.putInt("TotalVolume", volume);
		metadataTag.put("EnclosingSize", vec3i(grid.sizeX(), grid.sizeY(), grid.sizeZ()));
		if (sourceImageName != null && !sourceImageName.isBlank()) {
			metadataTag.putString(SOURCE_IMAGE_METADATA_KEY, sourceImageName);
		}

		CompoundTag root = new CompoundTag();
		root.putInt("MinecraftDataVersion", SharedConstants.getCurrentVersion().dataVersion().version());
		root.putInt("Version", LITEMATIC_VERSION);
		root.putInt("SubVersion", LITEMATIC_SUB_VERSION);
		root.put("Metadata", metadataTag);
		root.put("Regions", regionsTag);
		return root;
	}

	public static CompoundTag writeLitematicBlockState(BlockState state) {
		CompoundTag tag = new CompoundTag();
		tag.putString("Name", BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
		CompoundTag props = new CompoundTag();
		state.getValues().forEach(value -> {
			Property<?> prop = value.property();
			props.putString(prop.getName(), formatPropertyValue(prop, value.value()));
		});
		if (!props.isEmpty()) {
			tag.put("Properties", props);
		}
		return tag;
	}

	@SuppressWarnings("unchecked")
	private static <T extends Comparable<T>> String formatPropertyValue(Property<T> property, Comparable<?> value) {
		return property.getName((T) value);
	}

	private static CompoundTag vec3i(int x, int y, int z) {
		CompoundTag tag = new CompoundTag();
		tag.putInt("x", x);
		tag.putInt("y", y);
		tag.putInt("z", z);
		return tag;
	}

	/**
	 * Sanitizes a schematic/export file stem while preserving Unicode letters (such as Cyrillic) and spaces.
	 */
	public static String sanitizeFileName(String raw) {
		if (raw == null) {
			return "";
		}
		String cleaned = raw.trim().replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]+", "_");
		// Windows forbids trailing dots or spaces in filenames.
		cleaned = cleaned.replaceAll("[. ]+$", "");
		if (cleaned.isEmpty()) {
			return "";
		}
		String upper = cleaned.toUpperCase(java.util.Locale.ROOT);
		if (upper.equals("CON") || upper.equals("PRN") || upper.equals("AUX") || upper.equals("NUL")
			|| upper.matches("COM[1-9]|LPT[1-9]")) {
			return "_" + cleaned;
		}
		return cleaned;
	}
}
