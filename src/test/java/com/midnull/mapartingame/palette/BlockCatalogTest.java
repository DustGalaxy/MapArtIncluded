package com.midnull.mapartingame.palette;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.midnull.mapartingame.convert.ColorMetric;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.MapColor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class BlockCatalogTest {
	@BeforeAll
	static void bootstrapMinecraft() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void catalogFiltersOutNonBuildableAndDangerousBlocks() {
		List<BlockCatalog.CatalogEntry> all = BlockCatalog.allEntries();
		assertFalse(all.isEmpty());

		assertTrue(BlockCatalog.byBlock(Blocks.AIR).isEmpty());
		assertTrue(BlockCatalog.byBlock(Blocks.COMMAND_BLOCK).isEmpty());
		assertTrue(BlockCatalog.byBlock(Blocks.BARRIER).isEmpty());
		assertTrue(BlockCatalog.byBlock(Blocks.CHEST).isEmpty());
		assertTrue(BlockCatalog.byBlock(Blocks.TNT).isEmpty());
		assertTrue(BlockCatalog.byBlock(Blocks.LAVA).isEmpty());
		assertTrue(BlockCatalog.byBlock(Blocks.BEDROCK).isEmpty());

		assertTrue(BlockCatalog.byBlock(Blocks.CONCRETE.white()).isPresent());
		assertTrue(BlockCatalog.byBlock(Blocks.CARPET.red()).orElseThrow().requiresSupport());
		assertTrue(BlockCatalog.byBlock(Blocks.SAND).orElseThrow().falling());
		assertTrue(BlockCatalog.byBlock(Blocks.WATER).orElseThrow().liquid());
	}

	@Test
	void searchAndFiltersMatchExpectedBlocks() {
		List<BlockCatalog.CatalogEntry> oakMatches = BlockCatalog.search("oak_planks", false, false);
		assertTrue(oakMatches.stream().anyMatch(e -> e.block() == Blocks.OAK_PLANKS));

		List<BlockCatalog.CatalogEntry> noFalling = BlockCatalog.search("sand", true, false);
		assertFalse(noFalling.stream().anyMatch(e -> e.block() == Blocks.SAND));
		assertTrue(noFalling.stream().anyMatch(e -> e.block() == Blocks.SANDSTONE));

		List<BlockCatalog.CatalogEntry> noLiquid = BlockCatalog.blocksForColor(MapColor.WATER, false, true);
		assertFalse(noLiquid.stream().anyMatch(e -> e.block() == Blocks.WATER));
	}

	@Test
	void similarBlocksRankExactColorFirstThenAscendingDeltaE() {
		List<BlockCatalog.SimilarBlockMatch> matches = BlockCatalog.findSimilarBlocks(
			MapColor.COLOR_RED,
			ColorMetric.CIEDE2000,
			true,
			true,
			25
		);
		assertFalse(matches.isEmpty());
		assertTrue(matches.getFirst().sameMapColor());
		assertEquals(0.0, matches.getFirst().deltaE(), 1e-9);

		for (int i = 1; i < matches.size(); i++) {
			assertTrue(matches.get(i).deltaE() >= matches.get(i - 1).deltaE());
		}
		assertTrue(matches.stream().anyMatch(m -> !m.sameMapColor()));
	}
}
