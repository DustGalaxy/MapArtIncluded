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
		boolean survivalSafe
	) {
		public String displayName() {
			return this.block.getName().getString();
		}
	}

	public record SimilarBlockMatch(CatalogEntry entry, double deltaE, boolean sameMapColor) {
	}

	private static volatile List<CatalogEntry> cachedEntries;
	private static volatile Map<Block, CatalogEntry> cachedByBlock;

	private BlockCatalog() {
	}

	public static List<CatalogEntry> allEntries() {
		ensureInitialized();
		return cachedEntries;
	}

	public static Optional<CatalogEntry> byBlock(Block block) {
		if (block == null) {
			return Optional.empty();
		}
		ensureInitialized();
		return Optional.ofNullable(cachedByBlock.get(block));
	}

	public static List<CatalogEntry> blocksForColor(MapColor mapColor, boolean excludeFalling, boolean excludeLiquid) {
		Objects.requireNonNull(mapColor, "mapColor");
		ensureInitialized();
		return cachedEntries.stream()
			.filter(entry -> entry.mapColor() == mapColor)
			.filter(entry -> !excludeFalling || !entry.falling())
			.filter(entry -> !excludeLiquid || !entry.liquid())
			.toList();
	}

	public static List<CatalogEntry> search(String query, boolean excludeFalling, boolean excludeLiquid) {
		ensureInitialized();
		String normalized = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
		return cachedEntries.stream()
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
		Objects.requireNonNull(targetColor, "targetColor");
		Objects.requireNonNull(metric, "metric");
		int argb = targetColor.calculateARGBColor(MapColor.Brightness.NORMAL);
		LabColor targetLab = LabColor.fromArgb(argb);
		return findSimilarBlocks(targetLab, targetColor, metric, excludeFalling, excludeLiquid, limit);
	}

	public static List<SimilarBlockMatch> findSimilarBlocks(
		LabColor targetLab,
		MapColor preferredColor,
		ColorMetric metric,
		boolean excludeFalling,
		boolean excludeLiquid,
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
					isSurvivalSafe(block)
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
}
