package com.midnull.mapartingame.palette;

import com.midnull.mapartingame.convert.ColorMetric;
import com.midnull.mapartingame.convert.LabColor;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.BarrierBlock;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.GameMasterBlock;
import net.minecraft.world.level.block.InfestedBlock;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.MagmaBlock;
import net.minecraft.world.level.block.MossyCarpetBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.material.MapColor;

/**
 * Dynamic catalog of valid map-art building blocks built from BuiltInRegistries.BLOCK,
 * supporting text search and perceptual Delta E similarity ranking.
 */
public final class BlockCatalog {
	public record CatalogEntry(
		Block block,
		Identifier id,
		MapColor mapColor,
		LabColor normalLab,
		boolean falling,
		boolean liquid,
		boolean requiresSupport,
		boolean survivalSafe,
		TargetGameVersion minVersion
	) {
		public String displayName() {
			return this.block.getName().getString();
		}

		public boolean isAvailableIn(TargetGameVersion version) {
			return version == null || version.includes(this.minVersion);
		}
	}

	public record SimilarBlockMatch(CatalogEntry entry, double deltaE, boolean sameMapColor) {
	}

	private static volatile List<CatalogEntry> cachedEntries;
	private static volatile Map<Block, CatalogEntry> cachedByBlock;

	private BlockCatalog() {
	}

	public static List<CatalogEntry> allEntries() {
		return allEntries(TargetGameVersion.MC_26_3);
	}

	public static List<CatalogEntry> allEntries(TargetGameVersion version) {
		ensureInitialized();
		if (version == null || version == TargetGameVersion.MC_26_3) {
			return cachedEntries;
		}
		return cachedEntries.stream().filter(e -> e.isAvailableIn(version)).toList();
	}

	public static Optional<CatalogEntry> byBlock(Block block) {
		if (block == null) {
			return Optional.empty();
		}
		ensureInitialized();
		return Optional.ofNullable(cachedByBlock.get(block));
	}

	public static boolean isAvailableIn(Block block, TargetGameVersion version) {
		if (block == null) {
			return false;
		}
		if (version == null || version == TargetGameVersion.MC_26_3) {
			return true;
		}
		return version.includes(minVersionFor(block));
	}

	public static TargetGameVersion minVersionFor(Block block) {
		if (block == null) {
			return TargetGameVersion.MC_26_3;
		}
		Identifier id = BuiltInRegistries.BLOCK.getKey(block);
		return minVersionForPath(id.getPath());
	}

	public static List<CatalogEntry> blocksForColor(MapColor mapColor, boolean excludeFalling, boolean excludeLiquid) {
		return blocksForColor(mapColor, excludeFalling, excludeLiquid, TargetGameVersion.MC_26_3);
	}

	public static List<CatalogEntry> blocksForColor(
		MapColor mapColor,
		boolean excludeFalling,
		boolean excludeLiquid,
		TargetGameVersion version
	) {
		Objects.requireNonNull(mapColor, "mapColor");
		ensureInitialized();
		return cachedEntries.stream()
			.filter(entry -> entry.mapColor() == mapColor)
			.filter(entry -> entry.isAvailableIn(version))
			.filter(entry -> !excludeFalling || !entry.falling())
			.filter(entry -> !excludeLiquid || !entry.liquid())
			.toList();
	}

	public static List<CatalogEntry> search(String query, boolean excludeFalling, boolean excludeLiquid) {
		return search(query, excludeFalling, excludeLiquid, TargetGameVersion.MC_26_3);
	}

	public static List<CatalogEntry> search(
		String query,
		boolean excludeFalling,
		boolean excludeLiquid,
		TargetGameVersion version
	) {
		ensureInitialized();
		String normalized = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
		return cachedEntries.stream()
			.filter(entry -> entry.isAvailableIn(version))
			.filter(entry -> !excludeFalling || !entry.falling())
			.filter(entry -> !excludeLiquid || !entry.liquid())
			.filter(entry -> matchesQuery(entry, normalized))
			.toList();
	}

	/**
	 * Ranks candidate building blocks by perceptual Delta E to the target MapColor,
	 * placing blocks with the exact same MapColor first (deltaE = 0), followed by visually closest colors.
	 */
	public static List<SimilarBlockMatch> findSimilarBlocks(
		MapColor targetColor,
		ColorMetric metric,
		boolean excludeFalling,
		boolean excludeLiquid,
		int limit
	) {
		return findSimilarBlocks(targetColor, metric, excludeFalling, excludeLiquid, TargetGameVersion.MC_26_3, limit);
	}

	public static List<SimilarBlockMatch> findSimilarBlocks(
		MapColor targetColor,
		ColorMetric metric,
		boolean excludeFalling,
		boolean excludeLiquid,
		TargetGameVersion version,
		int limit
	) {
		Objects.requireNonNull(targetColor, "targetColor");
		Objects.requireNonNull(metric, "metric");
		int argb = targetColor.calculateARGBColor(MapColor.Brightness.NORMAL);
		LabColor targetLab = LabColor.fromArgb(argb);
		return findSimilarBlocks(targetLab, targetColor, metric, excludeFalling, excludeLiquid, version, limit);
	}

	public static List<SimilarBlockMatch> findSimilarBlocks(
		LabColor targetLab,
		MapColor preferredColor,
		ColorMetric metric,
		boolean excludeFalling,
		boolean excludeLiquid,
		int limit
	) {
		return findSimilarBlocks(targetLab, preferredColor, metric, excludeFalling, excludeLiquid, TargetGameVersion.MC_26_3, limit);
	}

	public static List<SimilarBlockMatch> findSimilarBlocks(
		LabColor targetLab,
		MapColor preferredColor,
		ColorMetric metric,
		boolean excludeFalling,
		boolean excludeLiquid,
		TargetGameVersion version,
		int limit
	) {
		Objects.requireNonNull(targetLab, "targetLab");
		Objects.requireNonNull(metric, "metric");
		if (limit <= 0) {
			return List.of();
		}
		ensureInitialized();

		List<SimilarBlockMatch> matches = new ArrayList<>(cachedEntries.size());
		for (CatalogEntry entry : cachedEntries) {
			if (!entry.isAvailableIn(version)) {
				continue;
			}
			if (excludeFalling && entry.falling()) {
				continue;
			}
			if (excludeLiquid && entry.liquid()) {
				continue;
			}
			boolean sameColor = preferredColor != null && entry.mapColor() == preferredColor;
			double deltaE = sameColor
				? 0.0
				: Math.sqrt(targetLab.distanceSquared(entry.normalLab(), metric));
			matches.add(new SimilarBlockMatch(entry, deltaE, sameColor));
		}

		matches.sort(
			Comparator.comparingDouble(SimilarBlockMatch::deltaE)
				.thenComparing(SimilarBlockMatch::sameMapColor, Comparator.reverseOrder())
				.thenComparing(m -> m.entry().id().toString())
		);
		return matches.size() <= limit ? List.copyOf(matches) : List.copyOf(matches.subList(0, limit));
	}

	public static boolean isSurvivalSafe(Block block) {
		if (block == null) {
			return false;
		}
		return !(block instanceof FallingBlock)
			&& !(block instanceof LiquidBlock)
			&& !(block instanceof TntBlock)
			&& !(block instanceof MagmaBlock)
			&& !(block instanceof InfestedBlock)
			&& block != Blocks.COBWEB
			&& block != Blocks.ICE
			&& block != Blocks.GLOW_LICHEN;
	}

	public static boolean isSuitableBuildingBlock(Block block) {
		if (block == null || block == Blocks.AIR) {
			return false;
		}
		MapColor mapColor = block.defaultMapColor();
		if (mapColor == null || mapColor == MapColor.NONE) {
			return false;
		}
		if (block instanceof EntityBlock
			|| block instanceof GameMasterBlock
			|| block instanceof BarrierBlock
			|| block instanceof LightBlock
			|| block instanceof BaseFireBlock
			|| block instanceof TntBlock
			|| block instanceof InfestedBlock) {
			return false;
		}
		if (block == Blocks.BEDROCK
			|| block == Blocks.END_PORTAL_FRAME
			|| block == Blocks.REINFORCED_DEEPSLATE
			|| block == Blocks.BUDDING_AMETHYST
			|| block == Blocks.FROSTED_ICE
			|| block == Blocks.FARMLAND
			|| block == Blocks.DIRT_PATH
			|| block == Blocks.DRAGON_EGG) {
			return false;
		}
		if (block instanceof LiquidBlock) {
			return block == Blocks.WATER;
		}
		if (block.asItem() == Items.AIR) {
			return false;
		}
		if (block instanceof CarpetBlock
			|| block instanceof MossyCarpetBlock
			|| block == Blocks.GLOW_LICHEN
			|| block == Blocks.COBWEB) {
			return true;
		}
		return Block.isShapeFullBlock(block.defaultBlockState().getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO));
	}

	private static boolean matchesQuery(CatalogEntry entry, String normalizedQuery) {
		if (normalizedQuery.isEmpty()) {
			return true;
		}
		String fullId = entry.id().toString().toLowerCase(Locale.ROOT);
		if (fullId.contains(normalizedQuery)) {
			return true;
		}
		return entry.displayName().toLowerCase(Locale.ROOT).contains(normalizedQuery);
	}

	private static void ensureInitialized() {
		if (cachedEntries != null) {
			return;
		}
		synchronized (BlockCatalog.class) {
			if (cachedEntries != null) {
				return;
			}
			List<CatalogEntry> entries = new ArrayList<>();
			Map<Block, CatalogEntry> byBlock = new LinkedHashMap<>();
			for (Block block : BuiltInRegistries.BLOCK) {
				if (!isSuitableBuildingBlock(block)) {
					continue;
				}
				Identifier id = BuiltInRegistries.BLOCK.getKey(block);
				MapColor mapColor = block.defaultMapColor();
				LabColor lab = LabColor.fromArgb(mapColor.calculateARGBColor(MapColor.Brightness.NORMAL));
				boolean falling = block instanceof FallingBlock;
				boolean liquid = block instanceof LiquidBlock;
				boolean requiresSupport = falling
					|| liquid
					|| block instanceof CarpetBlock
					|| block instanceof MossyCarpetBlock
					|| block instanceof MultifaceBlock;
				CatalogEntry entry = new CatalogEntry(
					block,
					id,
					mapColor,
					lab,
					falling,
					liquid,
					requiresSupport,
					isSurvivalSafe(block),
					minVersionForPath(id.getPath())
				);
				entries.add(entry);
				byBlock.put(block, entry);
			}
			entries.sort(
				Comparator.comparingInt((CatalogEntry e) -> e.mapColor().id)
					.thenComparing(e -> e.id().toString())
			);
			cachedEntries = List.copyOf(entries);
			cachedByBlock = Map.copyOf(byBlock);
		}
	}

	private static TargetGameVersion minVersionForPath(String path) {
		// 26.x & 1.21.5+ additions
		if (path.contains("poplar")
			|| path.contains("sulfur")
			|| path.contains("cinnabar")
			|| path.equals("golden_dandelion")
			|| path.equals("straw_bed")
			|| path.equals("shelf_mushroom")
			|| path.equals("red_shrub")
			|| path.equals("dried_ghast")
			|| path.equals("wildflowers")
			|| path.equals("leaf_litter")
			|| path.equals("cactus_flower")
			|| path.equals("firefly_bush")
			|| path.equals("short_dry_grass")
			|| path.equals("tall_dry_grass")
			|| path.equals("bush")
			|| path.endsWith("_shelf")
			|| path.contains("copper_torch")
			|| path.contains("copper_lantern")
			|| path.contains("copper_bars")
			|| path.contains("copper_chain")
			|| path.contains("copper_chest")
			|| path.contains("copper_golem_statue")
			|| path.endsWith("lightning_rod") && !path.equals("lightning_rod")) {
			return TargetGameVersion.MC_26_3;
		}
		// 1.21.4 (The Garden Awakens)
		if (path.contains("pale_oak")
			|| path.contains("pale_moss")
			|| path.equals("pale_hanging_moss")
			|| path.contains("resin")
			|| path.equals("creaking_heart")
			|| path.contains("eyeblossom")) {
			return TargetGameVersion.MC_1_21_4;
		}
		// 1.21.1 (Tricky Trials)
		if (path.equals("polished_tuff")
			|| path.startsWith("polished_tuff_")
			|| path.startsWith("chiseled_tuff")
			|| path.startsWith("tuff_brick")
			|| path.equals("tuff_slab")
			|| path.equals("tuff_stairs")
			|| path.equals("tuff_wall")
			|| path.contains("chiseled_copper")
			|| path.contains("copper_grate")
			|| path.contains("copper_bulb")
			|| path.contains("copper_door")
			|| path.contains("copper_trapdoor")
			|| path.equals("crafter")
			|| path.equals("trial_spawner")
			|| path.equals("vault")
			|| path.equals("heavy_core")) {
			return TargetGameVersion.MC_1_21_1;
		}
		// 1.20.1 (Trails & Tales)
		if (path.contains("cherry")
			|| path.startsWith("bamboo_planks")
			|| path.startsWith("bamboo_mosaic")
			|| path.equals("bamboo_block")
			|| path.equals("stripped_bamboo_block")
			|| path.startsWith("bamboo_door")
			|| path.startsWith("bamboo_trapdoor")
			|| path.startsWith("bamboo_fence")
			|| path.startsWith("bamboo_slab")
			|| path.startsWith("bamboo_stairs")
			|| path.startsWith("bamboo_button")
			|| path.startsWith("bamboo_pressure_plate")
			|| path.startsWith("bamboo_sign")
			|| path.startsWith("bamboo_wall_sign")
			|| path.contains("hanging_sign")
			|| path.equals("chiseled_bookshelf")
			|| path.equals("decorated_pot")
			|| path.equals("suspicious_sand")
			|| path.equals("suspicious_gravel")
			|| path.equals("sniffer_egg")
			|| path.equals("calibrated_sculk_sensor")
			|| path.equals("pink_petals")
			|| path.startsWith("pitcher_")
			|| path.startsWith("torchflower")
			|| path.contains("piglin_head")) {
			return TargetGameVersion.MC_1_20_1;
		}
		// 1.19.4 (The Wild Update)
		if (path.contains("mangrove")
			|| path.equals("mud")
			|| path.equals("packed_mud")
			|| path.startsWith("mud_brick")
			|| path.endsWith("_froglight")
			|| path.equals("frogspawn")
			|| path.equals("sculk")
			|| path.equals("sculk_catalyst")
			|| path.equals("sculk_shrieker")
			|| path.equals("sculk_vein")
			|| path.equals("reinforced_deepslate")) {
			return TargetGameVersion.MC_1_19_4;
		}
		// 1.17 / 1.18 (Caves & Cliffs)
		if (path.contains("deepslate")
			|| path.contains("copper")
			|| path.equals("raw_iron_block")
			|| path.equals("raw_gold_block")
			|| path.contains("amethyst")
			|| path.equals("calcite")
			|| path.equals("tuff")
			|| path.equals("smooth_basalt")
			|| path.contains("dripstone")
			|| path.equals("moss_block")
			|| path.equals("moss_carpet")
			|| path.contains("azalea")
			|| path.equals("glow_lichen")
			|| path.equals("tinted_glass")
			|| path.equals("powder_snow")
			|| path.equals("rooted_dirt")
			|| path.equals("hanging_roots")
			|| path.contains("dripleaf")
			|| path.equals("spore_blossom")
			|| path.contains("cave_vines")
			|| path.contains("candle")
			|| path.equals("lightning_rod")
			|| path.equals("sculk_sensor")) {
			return TargetGameVersion.MC_1_18_2;
		}
		return TargetGameVersion.MC_1_16_5;
	}
}
