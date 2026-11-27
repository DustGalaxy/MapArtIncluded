package com.midnull.mapartingame.palette;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.MapColor;

/**
 * Immutable mapping from Minecraft MapColors to concrete building blocks for a chosen preset.
 */
public final class BlockPalette {
	private final BlockPalettePreset preset;
	private final Map<Integer, BlockPaletteEntry> entriesByColorId;
	private final List<BlockPaletteEntry> orderedEntries;

	public BlockPalette(BlockPalettePreset preset, Collection<BlockPaletteEntry> entries) {
		this.preset = Objects.requireNonNull(preset, "preset");
		Objects.requireNonNull(entries, "entries");

		Map<Integer, BlockPaletteEntry> map = new LinkedHashMap<>();
		entries.stream()
			.sorted((a, b) -> Integer.compare(a.mapColor().id, b.mapColor().id))
			.forEach(entry -> {
				int colorId = entry.mapColor().id;
				if (map.putIfAbsent(colorId, entry) != null) {
					throw new IllegalArgumentException("Duplicate MapColor id in palette: " + colorId);
				}
			});

		this.entriesByColorId = Collections.unmodifiableMap(map);
		this.orderedEntries = List.copyOf(map.values());
	}

	public BlockPalettePreset getPreset() {
		return this.preset;
	}

	public List<BlockPaletteEntry> getEntries() {
		return this.orderedEntries;
	}

	public List<MapColor> getSupportedColors() {
		return this.orderedEntries.stream()
			.map(BlockPaletteEntry::mapColor)
			.toList();
	}

	public int size() {
		return this.orderedEntries.size();
	}

	public boolean supportsColor(int mapColorId) {
		return this.entriesByColorId.containsKey(mapColorId);
	}

	public boolean supportsColor(MapColor mapColor) {
		return mapColor != null && supportsColor(mapColor.id);
	}

	public Optional<BlockPaletteEntry> getEntry(int mapColorId) {
		return Optional.ofNullable(this.entriesByColorId.get(mapColorId));
	}

	public Optional<BlockPaletteEntry> getEntry(MapColor mapColor) {
		return mapColor == null ? Optional.empty() : getEntry(mapColor.id);
	}

	public Optional<Block> getBlock(int mapColorId) {
		return getEntry(mapColorId).map(BlockPaletteEntry::selectedBlock);
	}

	public Optional<Block> getBlock(MapColor mapColor) {
		return getEntry(mapColor).map(BlockPaletteEntry::selectedBlock);
	}

	/**
	 * Returns a new BlockPalette with a different block selected for the given MapColor.
	 * Accepts any block whose defaultMapColor matches, adding it to candidates if needed.
	 */
	public BlockPalette withSelectedBlock(MapColor mapColor, Block block) {
		Objects.requireNonNull(mapColor, "mapColor");
		Objects.requireNonNull(block, "block");
		if (block.defaultMapColor() != mapColor) {
			throw new IllegalArgumentException(
				"Block " + block + " has MapColor " + block.defaultMapColor().id + ", expected " + mapColor.id
			);
		}
		BlockPaletteEntry existing = this.entriesByColorId.get(mapColor.id);
		Map<Integer, BlockPaletteEntry> updated = new LinkedHashMap<>(this.entriesByColorId);
		if (existing == null) {
			updated.put(mapColor.id, new BlockPaletteEntry(mapColor, block, List.of(block)));
		} else if (existing.availableBlocks().contains(block)) {
			updated.put(mapColor.id, existing.withSelectedBlock(block));
		} else {
			List<Block> expanded = new ArrayList<>(existing.availableBlocks().size() + 1);
			expanded.add(block);
			expanded.addAll(existing.availableBlocks());
			updated.put(mapColor.id, new BlockPaletteEntry(mapColor, block, expanded));
		}
		return new BlockPalette(this.preset, updated.values());
	}

	/**
	 * Returns a new BlockPalette without the given MapColor entry.
	 */
	public BlockPalette withoutColor(MapColor mapColor) {
		if (mapColor == null || !this.entriesByColorId.containsKey(mapColor.id)) {
			return this;
		}
		Map<Integer, BlockPaletteEntry> updated = new LinkedHashMap<>(this.entriesByColorId);
		updated.remove(mapColor.id);
		return new BlockPalette(this.preset, updated.values());
	}

	/**
	 * Returns a new BlockPalette keeping only entries matching the predicate.
	 */
	public BlockPalette filtered(Predicate<BlockPaletteEntry> predicate) {
		Objects.requireNonNull(predicate, "predicate");
		List<BlockPaletteEntry> kept = this.orderedEntries.stream().filter(predicate).toList();
		return new BlockPalette(this.preset, kept);
	}

	/**
	 * Returns a new BlockPalette containing only blocks compatible with targetVersion,
	 * substituting compatible candidates in the same MapColor whenever possible.
	 */
	public BlockPalette forVersion(TargetGameVersion targetVersion) {
		Objects.requireNonNull(targetVersion, "targetVersion");
		if (targetVersion == TargetGameVersion.MC_26_3) {
			return this;
		}
		List<BlockPaletteEntry> migrated = new ArrayList<>(this.orderedEntries.size());
		for (BlockPaletteEntry entry : this.orderedEntries) {
			List<Block> compatible = entry.availableBlocks().stream()
				.filter(block -> BlockCatalog.isAvailableIn(block, targetVersion))
				.toList();
			if (compatible.isEmpty()) {
				boolean survivalOnly = this.preset == BlockPalettePreset.SURVIVAL_SAFE;
				compatible = BlockCatalog.blocksForColor(entry.mapColor(), survivalOnly, survivalOnly, targetVersion).stream()
					.map(BlockCatalog.CatalogEntry::block)
					.filter(block -> !survivalOnly || BlockCatalog.isSurvivalSafe(block))
					.toList();
			}
			if (!compatible.isEmpty()) {
				Block selected = BlockCatalog.isAvailableIn(entry.selectedBlock(), targetVersion)
					? entry.selectedBlock()
					: compatible.getFirst();
				migrated.add(new BlockPaletteEntry(entry.mapColor(), selected, compatible));
			}
		}
		return new BlockPalette(this.preset, migrated);
	}
}
