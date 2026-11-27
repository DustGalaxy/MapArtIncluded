package com.midnull.mapartingame.palette;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.MapColor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class BlockPaletteTest {
	@BeforeAll
	static void bootstrapMinecraft() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void allPresetsBuildAndMatchExpectedMapColors() {
		for (BlockPalettePreset preset : BlockPalettePreset.values()) {
			BlockPalette palette = BlockPalettePresets.get(preset);
			assertEquals(preset, palette.getPreset());
			assertFalse(palette.getEntries().isEmpty(), "Preset should not be empty: " + preset);
			assertFalse(palette.supportsColor(MapColor.NONE));

			for (BlockPaletteEntry entry : palette.getEntries()) {
				assertNotEquals(MapColor.NONE, entry.mapColor());
				assertEquals(entry.mapColor(), entry.selectedBlock().defaultMapColor());
				assertTrue(entry.availableBlocks().contains(entry.selectedBlock()));
			}
		}
	}

	@Test
	void everythingPresetCoversEveryVanillaMapColor() {
		BlockPalette everything = BlockPalettePresets.get(BlockPalettePreset.EVERYTHING);
		List<MapColor> vanillaColors = MapColorPalette.getAvailableColors();

		for (MapColor color : vanillaColors) {
			assertTrue(
				everything.supportsColor(color),
				"EVERYTHING preset is missing MapColor id=" + color.id
			);
		}
		assertEquals(vanillaColors.size(), everything.size());
	}

	@Test
	void survivalSafePresetExcludesFallingAndLiquidBlocks() {
		BlockPalette safe = BlockPalettePresets.get(BlockPalettePreset.SURVIVAL_SAFE);
		assertFalse(safe.supportsColor(MapColor.WATER));
		assertTrue(safe.size() >= 55);
		for (BlockPaletteEntry entry : safe.getEntries()) {
			assertTrue(BlockCatalog.isSurvivalSafe(entry.selectedBlock()));
		}
	}

	@Test
	void materialPresetsHaveExpectedSizesAndBlocks() {
		BlockPalette concrete = BlockPalettePresets.get(BlockPalettePreset.CONCRETE);
		assertEquals(16, concrete.size());
		assertEquals(Blocks.CONCRETE.white(), concrete.getBlock(MapColor.SNOW).orElseThrow());
		assertEquals(Blocks.CONCRETE.red(), concrete.getBlock(MapColor.COLOR_RED).orElseThrow());

		BlockPalette wool = BlockPalettePresets.get(BlockPalettePreset.WOOL);
		assertEquals(16, wool.size());
		assertEquals(Blocks.WOOL.blue(), wool.getBlock(MapColor.COLOR_BLUE).orElseThrow());

		BlockPalette terracotta = BlockPalettePresets.get(BlockPalettePreset.TERRACOTTA);
		assertEquals(17, terracotta.size());
		assertEquals(Blocks.TERRACOTTA, terracotta.getBlock(MapColor.COLOR_ORANGE).orElseThrow());
		assertEquals(Blocks.DYED_TERRACOTTA.white(), terracotta.getBlock(MapColor.TERRACOTTA_WHITE).orElseThrow());

		BlockPalette carpets = BlockPalettePresets.get(BlockPalettePreset.CARPETS);
		assertEquals(16, carpets.size());
		assertEquals(Blocks.CARPET.yellow(), carpets.getBlock(MapColor.COLOR_YELLOW).orElseThrow());
		assertTrue(carpets.getEntry(MapColor.COLOR_GREEN).orElseThrow().availableBlocks().contains(Blocks.MOSS_CARPET));
	}

	@Test
	void withSelectedBlockReturnsUpdatedCopyAndRejectsMismatchedColor() {
		BlockPalette everything = BlockPalettePresets.get(BlockPalettePreset.EVERYTHING);
		BlockPalette customized = everything.withSelectedBlock(MapColor.SNOW, Blocks.SNOW_BLOCK);

		assertEquals(Blocks.CONCRETE.white(), everything.getBlock(MapColor.SNOW).orElseThrow());
		assertEquals(Blocks.SNOW_BLOCK, customized.getBlock(MapColor.SNOW).orElseThrow());

		// Also accepts blocks from BlockCatalog with the same MapColor even if not in default list.
		BlockPalette withPowderSnow = everything.withSelectedBlock(MapColor.SNOW, Blocks.POWDER_SNOW);
		assertEquals(Blocks.POWDER_SNOW, withPowderSnow.getBlock(MapColor.SNOW).orElseThrow());

		BlockPalette withoutSnow = everything.withoutColor(MapColor.SNOW);
		assertFalse(withoutSnow.supportsColor(MapColor.SNOW));

		assertThrows(
			IllegalArgumentException.class,
			() -> everything.withSelectedBlock(MapColor.SNOW, Blocks.STONE)
		);
	}

	@Test
	void paletteMigratesCleanlyAcrossTargetGameVersions() {
		BlockPalette carpets1201 = BlockPalettePresets.get(BlockPalettePreset.CARPETS, TargetGameVersion.MC_1_20_1);
		assertTrue(carpets1201.getEntry(MapColor.COLOR_GREEN).orElseThrow().availableBlocks().contains(Blocks.MOSS_CARPET));
		assertFalse(carpets1201.getEntry(MapColor.COLOR_LIGHT_GRAY).map(e -> e.availableBlocks().contains(Blocks.PALE_MOSS_CARPET)).orElse(false));

		MapColor poplarColor = Blocks.POPLAR_PLANKS.defaultMapColor();
		BlockPalette custom263 = BlockPalettePresets.get(BlockPalettePreset.EVERYTHING)
			.withSelectedBlock(poplarColor, Blocks.POPLAR_PLANKS);
		BlockPalette migrated1201 = custom263.forVersion(TargetGameVersion.MC_1_20_1);
		Block migratedBlock = migrated1201.getBlock(poplarColor).orElseThrow();
		assertNotEquals(Blocks.POPLAR_PLANKS, migratedBlock);
		assertTrue(BlockCatalog.isAvailableIn(migratedBlock, TargetGameVersion.MC_1_20_1));

		BlockPalette everything1165 = BlockPalettePresets.get(BlockPalettePreset.EVERYTHING, TargetGameVersion.MC_1_16_5);
		assertFalse(everything1165.supportsColor(MapColor.DEEPSLATE));
		assertFalse(everything1165.supportsColor(MapColor.GLOW_LICHEN));
		assertTrue(everything1165.supportsColor(MapColor.NETHER));
	}
}
