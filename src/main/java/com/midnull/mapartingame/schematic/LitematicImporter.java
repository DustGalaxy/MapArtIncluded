package com.midnull.mapartingame.schematic;

import com.midnull.mapartingame.convert.ImageResizer;
import com.midnull.mapartingame.convert.MapArtConversionResult;
import com.midnull.mapartingame.convert.PaletteShade;
import com.midnull.mapartingame.convert.PixelImage;
import com.midnull.mapartingame.palette.BlockPalette;
import com.midnull.mapartingame.palette.BlockPaletteEntry;
import com.midnull.mapartingame.palette.BlockPalettePreset;
import com.midnull.mapartingame.palette.BlockPalettePresets;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.MapColor;

/**
 * Reads any Litematica .litematic schematic (internal or third-party) and reconstructs
 * the 2D map preview, active BlockPalette, staircase/flat mode, and material counts.
 */
public final class LitematicImporter {
	public record ImportedLitematic(
		String schematicName,
		String author,
		String sourceImageName,
		int sizeX,
		int sizeY,
		int sizeZ,
		int mapsWide,
		int mapsHigh,
		boolean hasNoobLine,
		boolean staircaseMode,
		PixelImage previewImage,
		BlockPalette reconstructedPalette,
		MapArtConversionResult conversionResult,
		Map<Block, Integer> schematicMaterialCounts
	) {
	}

	private LitematicImporter() {
	}

	public static ImportedLitematic read(Path litematicFile) throws IOException {
		Objects.requireNonNull(litematicFile, "litematicFile");
		CompoundTag root = NbtIo.readCompressed(litematicFile, NbtAccounter.unlimitedHeap());
		String fallbackName = litematicFile.getFileName() != null ? litematicFile.getFileName().toString() : "MapArt";
		return fromNbt(root, fallbackName);
	}

	public static ImportedLitematic fromNbt(CompoundTag root, String fallbackName) throws IOException {
		Objects.requireNonNull(root, "root");
		CompoundTag metadata = root.getCompound("Metadata").orElseGet(CompoundTag::new);
		String schematicName = metadata.getStringOr("Name", fallbackName == null ? "MapArt" : fallbackName);
		String author = metadata.getStringOr("Author", "");
		String sourceImage = metadata.getString(LitematicExporter.SOURCE_IMAGE_METADATA_KEY)
			.filter(s -> !s.isBlank())
			.orElse(null);

		CompoundTag regions = root.getCompound("Regions")
			.orElseThrow(() -> new IOException("Invalid .litematic: missing Regions compound"));
		if (regions.isEmpty()) {
			throw new IOException("Invalid .litematic: Regions compound is empty");
		}

		// Collect bounding box across all regions so multi-region schematics are handled seamlessly.
		int minX = Integer.MAX_VALUE;
		int minY = Integer.MAX_VALUE;
		int minZ = Integer.MAX_VALUE;
		int maxX = Integer.MIN_VALUE;
		int maxY = Integer.MIN_VALUE;
		int maxZ = Integer.MIN_VALUE;

		List<DecodedRegion> decodedRegions = new ArrayList<>();
		for (String regionKey : regions.keySet()) {
			Optional<CompoundTag> maybeRegion = regions.getCompound(regionKey);
			if (maybeRegion.isEmpty()) {
				continue;
			}
			DecodedRegion region = decodeRegion(maybeRegion.get());
			decodedRegions.add(region);
			minX = Math.min(minX, region.originX);
			minY = Math.min(minY, region.originY);
			minZ = Math.min(minZ, region.originZ);
			maxX = Math.max(maxX, region.originX + region.sizeX - 1);
			maxY = Math.max(maxY, region.originY + region.sizeY - 1);
			maxZ = Math.max(maxZ, region.originZ + region.sizeZ - 1);
		}
		if (decodedRegions.isEmpty()) {
			throw new IOException("Invalid .litematic: no valid region compounds found");
		}

		int totalSizeX = maxX - minX + 1;
		int totalSizeY = maxY - minY + 1;
		int totalSizeZ = maxZ - minZ + 1;

		// Track topmost map-colored block in each (x, z) column plus full material counts across the schematic.
		int[] topY = new int[totalSizeX * totalSizeZ];
		Arrays.fill(topY, Integer.MIN_VALUE);
		Block[] topBlock = new Block[totalSizeX * totalSizeZ];
		Map<Block, Integer> rawMaterials = new LinkedHashMap<>();

		for (DecodedRegion region : decodedRegions) {
			int volume = region.sizeX * region.sizeY * region.sizeZ;
			for (int i = 0; i < volume; i++) {
				int paletteIdx = region.bitArray.get(i);
				BlockState state = paletteIdx >= 0 && paletteIdx < region.palette.size()
					? region.palette.get(paletteIdx)
					: Blocks.AIR.defaultBlockState();
				if (state.isAir()) {
					continue;
				}
				Block block = state.getBlock();
				rawMaterials.merge(block, 1, Integer::sum);

				if (block.defaultMapColor() == MapColor.NONE) {
					continue;
				}

				int lx = i % region.sizeX;
				int lz = (i / region.sizeX) % region.sizeZ;
				int ly = i / (region.sizeX * region.sizeZ);

				int gx = region.originX - minX + lx;
				int gy = region.originY - minY + ly;
				int gz = region.originZ - minZ + lz;
				int colIdx = gz * totalSizeX + gx;
				if (gy > topY[colIdx]) {
					topY[colIdx] = gy;
					topBlock[colIdx] = block;
				}
			}
		}

		boolean hasNoobLine = detectNoobLine(totalSizeX, totalSizeZ);
		int zOffset = hasNoobLine ? 1 : 0;
		int effectiveMapZ = Math.max(1, totalSizeZ - zOffset);
		int mapsWide = Math.max(1, Math.ceilDiv(totalSizeX, ImageResizer.MAP_SIZE));
		int mapsHigh = Math.max(1, Math.ceilDiv(effectiveMapZ, ImageResizer.MAP_SIZE));
		int pixelW = mapsWide * ImageResizer.MAP_SIZE;
		int pixelH = mapsHigh * ImageResizer.MAP_SIZE;

		int[] previewArgb = new int[pixelW * pixelH];
		Arrays.fill(previewArgb, 0xFFFFFFFF);
		PaletteShade[] shades = new PaletteShade[pixelW * pixelH];
		PaletteShade airShade = PaletteShade.of(MapColor.NONE, MapColor.Brightness.NORMAL, Blocks.AIR);
		Arrays.fill(shades, airShade);

		Map<Integer, Map<Block, Integer>> colorBlockCounts = new LinkedHashMap<>();
		boolean staircaseDetected = false;

		for (int mapZ = 0; mapZ < pixelH; mapZ++) {
			int gz = mapZ + zOffset;
			for (int gx = 0; gx < pixelW; gx++) {
				int outIdx = mapZ * pixelW + gx;
				if (gx >= totalSizeX || gz >= totalSizeZ) {
					continue;
				}
				int colIdx = gz * totalSizeX + gx;
				Block block = topBlock[colIdx];
				if (block == null) {
					continue;
				}

				MapColor mapColor = block.defaultMapColor();
				int currentY = topY[colIdx];
				MapColor.Brightness brightness = MapColor.Brightness.NORMAL;
				if (gz > 0) {
					int northColIdx = (gz - 1) * totalSizeX + gx;
					if (topBlock[northColIdx] != null) {
						int northY = topY[northColIdx];
						if (currentY > northY) {
							brightness = MapColor.Brightness.HIGH;
							staircaseDetected = true;
						} else if (currentY < northY) {
							brightness = MapColor.Brightness.LOW;
							staircaseDetected = true;
						}
					}
				}

				PaletteShade shade = PaletteShade.of(mapColor, brightness, block);
				shades[outIdx] = shade;
				previewArgb[outIdx] = shade.argb();
				colorBlockCounts
					.computeIfAbsent(mapColor.id, ignored -> new LinkedHashMap<>())
					.merge(block, 1, Integer::sum);
			}
		}

		BlockPalette reconstructedPalette = buildReconstructedPalette(colorBlockCounts);
		PixelImage previewImage = new PixelImage(pixelW, pixelH, previewArgb);
		MapArtConversionResult conversionResult = new MapArtConversionResult(mapsWide, mapsHigh, staircaseDetected, shades);

		Map<Block, Integer> sortedMaterials = new LinkedHashMap<>();
		rawMaterials.entrySet().stream()
			.sorted(
				Map.Entry.<Block, Integer>comparingByValue(Comparator.reverseOrder())
					.thenComparing(e -> BuiltInRegistries.BLOCK.getKey(e.getKey()).toString())
			)
			.forEach(entry -> sortedMaterials.put(entry.getKey(), entry.getValue()));

		return new ImportedLitematic(
			schematicName,
			author,
			sourceImage,
			totalSizeX,
			totalSizeY,
			totalSizeZ,
			mapsWide,
			mapsHigh,
			hasNoobLine,
			staircaseDetected,
			previewImage,
			reconstructedPalette,
			conversionResult,
			Collections.unmodifiableMap(sortedMaterials)
		);
	}

	public static BlockState readLitematicBlockState(CompoundTag stateTag) {
		String name = stateTag.getStringOr("Name", "minecraft:air");
		Identifier id = Identifier.tryParse(name);
		Block block = id != null ? BuiltInRegistries.BLOCK.getValue(id) : Blocks.AIR;
		if (block == null) {
			return Blocks.AIR.defaultBlockState();
		}
		BlockState state = block.defaultBlockState();
		Optional<CompoundTag> propsOpt = stateTag.getCompound("Properties");
		if (propsOpt.isPresent()) {
			CompoundTag props = propsOpt.get();
			for (String propName : props.keySet()) {
				Property<?> prop = block.getStateDefinition().getProperty(propName);
				if (prop != null) {
					state = applyProperty(state, prop, props.getStringOr(propName, ""));
				}
			}
		}
		return state;
	}

	private static boolean detectNoobLine(int sizeX, int sizeZ) {
		if (sizeZ <= 1) {
			return false;
		}
		if (sizeZ % ImageResizer.MAP_SIZE == 1) {
			return true;
		}
		// Standard non-128-multiple test/custom schematics with a single extra north row:
		return (sizeZ - 1) == sizeX && sizeX > 1;
	}

	private static BlockPalette buildReconstructedPalette(Map<Integer, Map<Block, Integer>> colorBlockCounts) {
		if (colorBlockCounts.isEmpty()) {
			return BlockPalettePresets.get(BlockPalettePreset.EVERYTHING);
		}
		List<BlockPaletteEntry> entries = new ArrayList<>(colorBlockCounts.size());
		for (Map.Entry<Integer, Map<Block, Integer>> colorEntry : colorBlockCounts.entrySet()) {
			MapColor color = MapColor.byId(colorEntry.getKey());
			if (color == null || color == MapColor.NONE) {
				continue;
			}
			List<Block> candidates = colorEntry.getValue().entrySet().stream()
				.sorted(Map.Entry.<Block, Integer>comparingByValue(Comparator.reverseOrder())
					.thenComparing(e -> BuiltInRegistries.BLOCK.getKey(e.getKey()).toString()))
				.map(Map.Entry::getKey)
				.toList();
			if (!candidates.isEmpty()) {
				entries.add(new BlockPaletteEntry(color, candidates.getFirst(), candidates));
			}
		}
		return entries.isEmpty()
			? BlockPalettePresets.get(BlockPalettePreset.EVERYTHING)
			: new BlockPalette(BlockPalettePreset.EVERYTHING, entries);
	}

	@SuppressWarnings("unchecked")
	private static <T extends Comparable<T>> BlockState applyProperty(BlockState state, Property<T> prop, String valueName) {
		return prop.getValue(valueName)
			.map(val -> state.setValue(prop, val))
			.orElse(state);
	}

	private static DecodedRegion decodeRegion(CompoundTag regionTag) throws IOException {
		CompoundTag posTag = regionTag.getCompound("Position").orElseGet(CompoundTag::new);
		CompoundTag sizeTag = regionTag.getCompound("Size").orElseThrow(
			() -> new IOException("Invalid .litematic region: missing Size compound")
		);

		int posX = posTag.getIntOr("x", 0);
		int posY = posTag.getIntOr("y", 0);
		int posZ = posTag.getIntOr("z", 0);

		int rawSizeX = sizeTag.getIntOr("x", 0);
		int rawSizeY = sizeTag.getIntOr("y", 0);
		int rawSizeZ = sizeTag.getIntOr("z", 0);
		int sizeX = Math.abs(rawSizeX);
		int sizeY = Math.abs(rawSizeY);
		int sizeZ = Math.abs(rawSizeZ);
		if (sizeX <= 0 || sizeY <= 0 || sizeZ <= 0) {
			throw new IOException("Invalid .litematic region size: " + rawSizeX + "x" + rawSizeY + "x" + rawSizeZ);
		}

		// Negative region sizes in Litematica extend backwards from Position.
		int originX = rawSizeX >= 0 ? posX : posX + rawSizeX + 1;
		int originY = rawSizeY >= 0 ? posY : posY + rawSizeY + 1;
		int originZ = rawSizeZ >= 0 ? posZ : posZ + rawSizeZ + 1;

		ListTag paletteTag = regionTag.getList("BlockStatePalette")
			.orElseThrow(() -> new IOException("Invalid .litematic region: missing BlockStatePalette"));
		List<BlockState> palette = new ArrayList<>(paletteTag.size());
		for (int i = 0; i < paletteTag.size(); i++) {
			palette.add(readLitematicBlockState(paletteTag.getCompoundOrEmpty(i)));
		}

		long[] packed = regionTag.getLongArray("BlockStates")
			.orElseThrow(() -> new IOException("Invalid .litematic region: missing BlockStates"));
		int volume;
		try {
			volume = Math.multiplyExact(Math.multiplyExact(sizeX, sizeY), sizeZ);
		} catch (ArithmeticException ex) {
			throw new IOException("Invalid .litematic region volume overflow", ex);
		}
		int bitsPerEntry = LitematicBitArray.bitsForPaletteSize(palette.size());
		LitematicBitArray bitArray;
		try {
			bitArray = new LitematicBitArray(bitsPerEntry, volume, packed);
		} catch (IllegalArgumentException ex) {
			throw new IOException("Invalid .litematic region BlockStates: " + ex.getMessage(), ex);
		}
		return new DecodedRegion(originX, originY, originZ, sizeX, sizeY, sizeZ, palette, bitArray);
	}

	private record DecodedRegion(
		int originX,
		int originY,
		int originZ,
		int sizeX,
		int sizeY,
		int sizeZ,
		List<BlockState> palette,
		LitematicBitArray bitArray
	) {
	}
}
