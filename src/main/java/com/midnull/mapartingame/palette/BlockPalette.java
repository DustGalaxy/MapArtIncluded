package com.midnull.mapartingame.palette;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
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
	 */
	public BlockPalette withSelectedBlock(MapColor mapColor, Block block) {
		Objects.requireNonNull(mapColor, "mapColor");
		Objects.requireNonNull(block, "block");
		BlockPaletteEntry existing = this.entriesByColorId.get(mapColor.id);
		if (existing == null) {
			throw new IllegalArgumentException("MapColor " + mapColor.id + " is not present in preset " + this.preset);
		}
		Map<Integer, BlockPaletteEntry> updated = new LinkedHashMap<>(this.entriesByColorId);
		updated.put(mapColor.id, existing.withSelectedBlock(block));
		return new BlockPalette(this.preset, updated.values());
	}
}
