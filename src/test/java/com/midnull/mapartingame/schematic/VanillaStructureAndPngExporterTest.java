package com.midnull.mapartingame.schematic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.midnull.mapartingame.convert.DitheringAlgorithm;
import com.midnull.mapartingame.convert.MapArtConversionResult;
import com.midnull.mapartingame.convert.MapArtConverter;
import com.midnull.mapartingame.convert.PixelImage;
import com.midnull.mapartingame.convert.ScaleMode;
import com.midnull.mapartingame.palette.BlockPalette;
import com.midnull.mapartingame.palette.BlockPalettePreset;
import com.midnull.mapartingame.palette.BlockPalettePresets;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class VanillaStructureAndPngExporterTest {
	@TempDir
	Path tempDir;

	@BeforeAll
	static void bootstrapMinecraft() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void vanillaStructureExporterProducesLoadableStructureTemplateNbt() throws IOException {
		BlockPalette concrete = BlockPalettePresets.get(BlockPalettePreset.CONCRETE);
		PixelImage gradient = PixelImage.createSampleGradient(128, 128);
		MapArtConversionResult conversion = MapArtConverter.convert(
			gradient,
			1,
			1,
			ScaleMode.STRETCH,
			concrete,
			true,
			DitheringAlgorithm.FLOYD_STEINBERG
		);

		Path nbtPath = this.tempDir.resolve("mapart.nbt");
		VanillaStructureExporter.export(conversion, nbtPath);
		assertTrue(Files.isRegularFile(nbtPath));

		CompoundTag root = NbtIo.readCompressed(nbtPath, NbtAccounter.unlimitedHeap());
		StructureTemplate template = new StructureTemplate();
		template.load(BuiltInRegistries.BLOCK, root);

		Vec3i size = template.getSize();
		assertEquals(128, size.getX());
		assertEquals(129, size.getZ());
		assertTrue(size.getY() >= 1);

		var noobBlocks = template.filterBlocks(BlockPos.ZERO, new StructurePlaceSettings(), Blocks.COBBLESTONE);
		assertFalse(noobBlocks.isEmpty());
	}

	@Test
	void pngMapExporterWritesExactPixelColors() throws IOException {
		BlockPalette concrete = BlockPalettePresets.get(BlockPalettePreset.CONCRETE);
		PixelImage gradient = PixelImage.createSampleGradient(128, 128);
		MapArtConversionResult conversion = MapArtConverter.convert(
			gradient,
			1,
			1,
			ScaleMode.STRETCH,
			concrete,
			false,
			DitheringAlgorithm.ORDERED_BAYER_4X4
		);

		Path pngPath = this.tempDir.resolve("exports").resolve("mapart.png");
		PngMapExporter.export(conversion, pngPath);
		assertTrue(Files.isRegularFile(pngPath));

		PixelImage loaded = PixelImage.load(pngPath);
		assertEquals(128, loaded.width());
		assertEquals(128, loaded.height());
		for (int y = 0; y < 128; y += 7) {
			for (int x = 0; x < 128; x += 7) {
				assertEquals(conversion.previewArgbAt(x, y), loaded.getPixel(x, y));
			}
		}
	}
}
