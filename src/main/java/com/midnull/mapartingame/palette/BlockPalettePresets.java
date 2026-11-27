package com.midnull.mapartingame.palette;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.MapColor;

/**
 * Factory and registry of curated vanilla block palettes for each BlockPalettePreset.
 */
public final class BlockPalettePresets {
	private static final Map<BlockPalettePreset, BlockPalette> CACHE = new EnumMap<>(BlockPalettePreset.class);

	private BlockPalettePresets() {
	}

	public static BlockPalette get(BlockPalettePreset preset) {
		return get(preset, TargetGameVersion.MC_26_3);
	}

	public static BlockPalette get(BlockPalettePreset preset, TargetGameVersion version) {
		Objects.requireNonNull(preset, "preset");
		Objects.requireNonNull(version, "version");
		BlockPalette base;
		synchronized (CACHE) {
			base = CACHE.get(preset);
			if (base == null) {
				base = buildPalette(preset);
				CACHE.put(preset, base);
			}
		}
		return base.forVersion(version);
	}

	private static BlockPalette buildPalette(BlockPalettePreset preset) {
		return switch (preset) {
			case EVERYTHING -> buildEverythingPalette();
			case CONCRETE -> buildFromBlocks(preset, Blocks.CONCRETE.asList());
			case WOOL -> buildFromBlocks(preset, Blocks.WOOL.asList());
			case TERRACOTTA -> buildTerracottaPalette();
			case CARPETS -> buildCarpetsPalette();
			case SURVIVAL_SAFE -> buildSurvivalSafePalette();
		};
	}

	private static BlockPalette buildSurvivalSafePalette() {
		BlockPalette everything = get(BlockPalettePreset.EVERYTHING);
		List<BlockPaletteEntry> entries = new ArrayList<>();
		for (BlockPaletteEntry entry : everything.getEntries()) {
			if (entry.mapColor() == MapColor.WATER) {
				continue;
			}
			List<Block> safeCandidates = entry.availableBlocks().stream()
				.filter(BlockCatalog::isSurvivalSafe)
				.toList();
			if (!safeCandidates.isEmpty()) {
				entries.add(new BlockPaletteEntry(entry.mapColor(), safeCandidates.getFirst(), safeCandidates));
			}
		}
		return new BlockPalette(BlockPalettePreset.SURVIVAL_SAFE, entries);
	}

	private static BlockPalette buildTerracottaPalette() {
		List<Block> blocks = new ArrayList<>(Blocks.DYED_TERRACOTTA.asList());
		blocks.add(Blocks.TERRACOTTA);
		return buildFromBlocks(BlockPalettePreset.TERRACOTTA, blocks);
	}

	private static BlockPalette buildCarpetsPalette() {
		List<Block> blocks = new ArrayList<>(Blocks.CARPET.asList());
		blocks.add(Blocks.MOSS_CARPET);
		blocks.add(Blocks.PALE_MOSS_CARPET);
		return buildFromBlocks(BlockPalettePreset.CARPETS, blocks);
	}

	private static BlockPalette buildFromBlocks(BlockPalettePreset preset, List<Block> blocks) {
		Map<Integer, List<Block>> grouped = new LinkedHashMap<>();
		for (Block block : blocks) {
			MapColor color = block.defaultMapColor();
			if (color == MapColor.NONE) {
				continue;
			}
			grouped.computeIfAbsent(color.id, ignored -> new ArrayList<>()).add(block);
		}
		List<BlockPaletteEntry> entries = new ArrayList<>(grouped.size());
		for (Map.Entry<Integer, List<Block>> entry : grouped.entrySet()) {
			MapColor color = MapColor.byId(entry.getKey());
			List<Block> candidates = entry.getValue();
			entries.add(new BlockPaletteEntry(color, candidates.getFirst(), candidates));
		}
		return new BlockPalette(preset, entries);
	}

	private static BlockPalette buildEverythingPalette() {
		List<BlockPaletteEntry> entries = List.of(
			entry(MapColor.GRASS, Blocks.GRASS_BLOCK, Blocks.SLIME_BLOCK),
			entry(MapColor.SAND, Blocks.SANDSTONE, Blocks.BIRCH_PLANKS, Blocks.END_STONE, Blocks.BONE_BLOCK, Blocks.SAND),
			entry(MapColor.WOOL, Blocks.COBWEB, Blocks.MUSHROOM_STEM),
			entry(MapColor.FIRE, Blocks.REDSTONE_BLOCK, Blocks.TNT),
			entry(MapColor.ICE, Blocks.PACKED_ICE, Blocks.BLUE_ICE, Blocks.ICE),
			entry(MapColor.METAL, Blocks.IRON_BLOCK),
			entry(MapColor.PLANT, Blocks.OAK_LEAVES, Blocks.AZALEA_LEAVES),
			entry(MapColor.SNOW, Blocks.CONCRETE.white(), Blocks.WOOL.white(), Blocks.SNOW_BLOCK, Blocks.CARPET.white()),
			entry(MapColor.CLAY, Blocks.CLAY),
			entry(MapColor.DIRT, Blocks.DIRT, Blocks.COARSE_DIRT, Blocks.JUNGLE_PLANKS, Blocks.GRANITE),
			entry(MapColor.STONE, Blocks.STONE, Blocks.COBBLESTONE, Blocks.ANDESITE),
			entry(MapColor.WATER, Blocks.WATER),
			entry(MapColor.WOOD, Blocks.OAK_PLANKS, Blocks.OAK_LOG),
			entry(MapColor.QUARTZ, Blocks.QUARTZ_BLOCK, Blocks.DIORITE),
			entry(MapColor.COLOR_ORANGE, Blocks.CONCRETE.orange(), Blocks.WOOL.orange(), Blocks.ACACIA_PLANKS, Blocks.TERRACOTTA, Blocks.COPPER_BLOCK.waxed().unaffected()),
			entry(MapColor.COLOR_MAGENTA, Blocks.CONCRETE.magenta(), Blocks.WOOL.magenta(), Blocks.PURPUR_BLOCK),
			entry(MapColor.COLOR_LIGHT_BLUE, Blocks.CONCRETE.lightBlue(), Blocks.WOOL.lightBlue()),
			entry(MapColor.COLOR_YELLOW, Blocks.CONCRETE.yellow(), Blocks.WOOL.yellow(), Blocks.HAY_BLOCK, Blocks.SPONGE),
			entry(MapColor.COLOR_LIGHT_GREEN, Blocks.CONCRETE.lime(), Blocks.WOOL.lime(), Blocks.MELON),
			entry(MapColor.COLOR_PINK, Blocks.CONCRETE.pink(), Blocks.WOOL.pink()),
			entry(MapColor.COLOR_GRAY, Blocks.CONCRETE.gray(), Blocks.WOOL.gray()),
			entry(MapColor.COLOR_LIGHT_GRAY, Blocks.CONCRETE.lightGray(), Blocks.WOOL.lightGray()),
			entry(MapColor.COLOR_CYAN, Blocks.CONCRETE.cyan(), Blocks.WOOL.cyan(), Blocks.PRISMARINE),
			entry(MapColor.COLOR_PURPLE, Blocks.CONCRETE.purple(), Blocks.WOOL.purple(), Blocks.MYCELIUM, Blocks.AMETHYST_BLOCK),
			entry(MapColor.COLOR_BLUE, Blocks.CONCRETE.blue(), Blocks.WOOL.blue()),
			entry(MapColor.COLOR_BROWN, Blocks.CONCRETE.brown(), Blocks.WOOL.brown(), Blocks.DARK_OAK_PLANKS, Blocks.SOUL_SAND),
			entry(MapColor.COLOR_GREEN, Blocks.CONCRETE.green(), Blocks.WOOL.green(), Blocks.MOSS_BLOCK, Blocks.MOSS_CARPET),
			entry(MapColor.COLOR_RED, Blocks.CONCRETE.red(), Blocks.WOOL.red(), Blocks.BRICKS, Blocks.NETHER_WART_BLOCK),
			entry(MapColor.COLOR_BLACK, Blocks.CONCRETE.black(), Blocks.WOOL.black(), Blocks.OBSIDIAN, Blocks.BLACKSTONE, Blocks.COAL_BLOCK),
			entry(MapColor.GOLD, Blocks.GOLD_BLOCK, Blocks.RAW_GOLD_BLOCK),
			entry(MapColor.DIAMOND, Blocks.DIAMOND_BLOCK, Blocks.PRISMARINE_BRICKS, Blocks.DARK_PRISMARINE),
			entry(MapColor.LAPIS, Blocks.LAPIS_BLOCK),
			entry(MapColor.EMERALD, Blocks.EMERALD_BLOCK),
			entry(MapColor.PODZOL, Blocks.SPRUCE_PLANKS, Blocks.PODZOL),
			entry(MapColor.NETHER, Blocks.NETHERRACK, Blocks.NETHER_BRICKS, Blocks.MAGMA_BLOCK),
			entry(MapColor.TERRACOTTA_WHITE, Blocks.DYED_TERRACOTTA.white(), Blocks.CALCITE, Blocks.CHERRY_PLANKS),
			entry(MapColor.TERRACOTTA_ORANGE, Blocks.DYED_TERRACOTTA.orange()),
			entry(MapColor.TERRACOTTA_MAGENTA, Blocks.DYED_TERRACOTTA.magenta()),
			entry(MapColor.TERRACOTTA_LIGHT_BLUE, Blocks.DYED_TERRACOTTA.lightBlue()),
			entry(MapColor.TERRACOTTA_YELLOW, Blocks.DYED_TERRACOTTA.yellow()),
			entry(MapColor.TERRACOTTA_LIGHT_GREEN, Blocks.DYED_TERRACOTTA.lime()),
			entry(MapColor.TERRACOTTA_PINK, Blocks.DYED_TERRACOTTA.pink()),
			entry(MapColor.TERRACOTTA_GRAY, Blocks.DYED_TERRACOTTA.gray(), Blocks.TUFF),
			entry(MapColor.TERRACOTTA_LIGHT_GRAY, Blocks.DYED_TERRACOTTA.lightGray(), Blocks.COPPER_BLOCK.waxed().exposed()),
			entry(MapColor.TERRACOTTA_CYAN, Blocks.DYED_TERRACOTTA.cyan()),
			entry(MapColor.TERRACOTTA_PURPLE, Blocks.DYED_TERRACOTTA.purple()),
			entry(MapColor.TERRACOTTA_BLUE, Blocks.DYED_TERRACOTTA.blue()),
			entry(MapColor.TERRACOTTA_BROWN, Blocks.DYED_TERRACOTTA.brown()),
			entry(MapColor.TERRACOTTA_GREEN, Blocks.DYED_TERRACOTTA.green()),
			entry(MapColor.TERRACOTTA_RED, Blocks.DYED_TERRACOTTA.red()),
			entry(MapColor.TERRACOTTA_BLACK, Blocks.DYED_TERRACOTTA.black()),
			entry(MapColor.CRIMSON_NYLIUM, Blocks.CRIMSON_NYLIUM),
			entry(MapColor.CRIMSON_STEM, Blocks.CRIMSON_PLANKS, Blocks.CRIMSON_STEM),
			entry(MapColor.CRIMSON_HYPHAE, Blocks.CRIMSON_HYPHAE, Blocks.STRIPPED_CRIMSON_HYPHAE),
			entry(MapColor.WARPED_NYLIUM, Blocks.WARPED_NYLIUM, Blocks.COPPER_BLOCK.waxed().oxidized()),
			entry(MapColor.WARPED_STEM, Blocks.WARPED_PLANKS, Blocks.WARPED_STEM),
			entry(MapColor.WARPED_HYPHAE, Blocks.WARPED_HYPHAE, Blocks.STRIPPED_WARPED_HYPHAE),
			entry(MapColor.WARPED_WART_BLOCK, Blocks.WARPED_WART_BLOCK),
			entry(MapColor.DEEPSLATE, Blocks.COBBLED_DEEPSLATE, Blocks.DEEPSLATE),
			entry(MapColor.RAW_IRON, Blocks.RAW_IRON_BLOCK),
			entry(MapColor.GLOW_LICHEN, Blocks.GLOW_LICHEN, Blocks.VERDANT_FROGLIGHT)
		);
		return new BlockPalette(BlockPalettePreset.EVERYTHING, entries);
	}

	private static BlockPaletteEntry entry(MapColor mapColor, Block... candidates) {
		List<Block> list = List.of(candidates);
		return new BlockPaletteEntry(mapColor, list.getFirst(), list);
	}
}
