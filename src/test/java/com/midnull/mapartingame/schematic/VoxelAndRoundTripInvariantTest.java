package com.midnull.mapartingame.schematic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.midnull.mapartingame.convert.BackgroundFill;
import com.midnull.mapartingame.convert.ConversionOptions;
import com.midnull.mapartingame.convert.DitheringAlgorithm;
import com.midnull.mapartingame.convert.MapArtConversionResult;
import com.midnull.mapartingame.convert.MapArtConverter;
import com.midnull.mapartingame.convert.PixelImage;
import com.midnull.mapartingame.convert.ScaleMode;
import com.midnull.mapartingame.palette.BlockPalette;
import com.midnull.mapartingame.palette.BlockPalettePreset;
import com.midnull.mapartingame.palette.BlockPalettePresets;
import java.io.IOException;
import java.nio.file.Path;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VoxelAndRoundTripInvariantTest {
	@TempDir
	Path tempDir;

	@BeforeAll
	static void bootstrapMinecraft() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void materialCountsAlwaysEqualNonAirBlocksInVoxelGridAcrossModesAndLimits() {
		BlockPalette palette = BlockPalettePresets.get(BlockPalettePreset.CARPETS);
		PixelImage gradient = PixelImage.createSampleGradient(128, 128);

		for (boolean staircase : new boolean[] { false, true }) {
			MapArtConversionResult conv = MapArtConverter.convert(
				gradient,
				ConversionOptions.builder(palette)
					.scaleMode(ScaleMode.FIT_CONTAIN)
					.backgroundFill(BackgroundFill.VOID)
					.staircaseMode(staircase)
					.dithering(DitheringAlgorithm.FLOYD_STEINBERG)
					.build()
			);
			for (SupportMode supportMode : SupportMode.values()) {
				for (StaircaseHeightLimit limit : new StaircaseHeightLimit[] {
					StaircaseHeightLimit.H_64,
					StaircaseHeightLimit.H_320
				}) {
					VoxelBuildOptions opts = new VoxelBuildOptions(true, Blocks.COBBLESTONE, Blocks.STONE, supportMode, limit.maxBlocks());
					MapArtVoxelGrid grid = MapArtVoxelGrid.build(conv, opts);

					int countFromMap = grid.materialCounts().values().stream().mapToInt(Integer::intValue).sum();
					assertEquals(grid.nonAirCount(), countFromMap);
					assertTrue(grid.sizeY() <= limit.maxBlocks());

					int actualNonAir = 0;
					for (int y = 0; y < grid.sizeY(); y++) {
						for (int z = 0; z < grid.sizeZ(); z++) {
							for (int x = 0; x < grid.sizeX(); x++) {
								if (!grid.getBlockState(x, y, z).isAir()) {
									actualNonAir++;
								}
							}
						}
					}
					assertEquals(actualNonAir, grid.nonAirCount());
				}
			}
		}
	}

	@Test
	void largeFourByFourGridLitematicRoundTripPreservesEveryPixel() throws IOException {
		BlockPalette concrete = BlockPalettePresets.get(BlockPalettePreset.CONCRETE);
		PixelImage pattern = PixelImage.createSampleGradient(256, 256);
		MapArtConversionResult conversion = MapArtConverter.convert(
			pattern,
			4,
			4,
			ScaleMode.STRETCH,
			concrete,
			true,
			DitheringAlgorithm.ORDERED_BAYER_4X4
		);
		VoxelBuildOptions opts = new VoxelBuildOptions(true, Blocks.COBBLESTONE, Blocks.COBBLESTONE, SupportMode.DEPENDENT_ONLY, 320);
		MapArtVoxelGrid expectedGrid = MapArtVoxelGrid.build(conversion, opts);
		Path file = this.tempDir.resolve("large_4x4.litematic");
		LitematicExporter.exportGrid(expectedGrid, file, "Large4x4", "Midnull", "MapArt 4x4", "grad.png");

		LitematicImporter.ImportedLitematic imported = LitematicImporter.read(file);
		assertEquals(4, imported.mapsWide());
		assertEquals(4, imported.mapsHigh());
		assertEquals(512, imported.previewImage().width());
		assertEquals(512, imported.previewImage().height());
		MapArtConversionResult effective = expectedGrid.effectiveConversion();
		for (int y = 0; y < 512; y++) {
			for (int x = 0; x < 512; x++) {
				assertEquals(effective.previewArgbAt(x, y), imported.previewImage().getPixel(x, y));
			}
		}
	}
}
