package com.midnull.mapartingame.schematic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CorruptAndUnicodeIoTest {
	@TempDir
	Path tempDir;

	@BeforeAll
	static void bootstrapMinecraft() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void corruptTruncatedAndMissingFilesThrowCleanIOException() throws IOException {
		Path missing = this.tempDir.resolve("does_not_exist.litematic");
		assertThrows(IOException.class, () -> LitematicImporter.read(missing));

		Path garbage = this.tempDir.resolve("garbage.litematic");
		Files.writeString(garbage, "not-a-gzipped-nbt-file", StandardCharsets.UTF_8);
		assertThrows(IOException.class, () -> LitematicImporter.read(garbage));

		Path emptyRegionNbt = this.tempDir.resolve("empty_regions.litematic");
		CompoundTag root = new CompoundTag();
		root.put("Regions", new CompoundTag());
		NbtIo.writeCompressed(root, emptyRegionNbt);
		assertThrows(IOException.class, () -> LitematicImporter.read(emptyRegionNbt));

		// Malformed BlockStates length inside otherwise valid NBT must throw IOException, not IllegalArgumentException
		CompoundTag badStatesRoot = new CompoundTag();
		CompoundTag badRegions = new CompoundTag();
		CompoundTag badRegion = new CompoundTag();
		CompoundTag sizeTag = new CompoundTag();
		sizeTag.putInt("x", 8);
		sizeTag.putInt("y", 1);
		sizeTag.putInt("z", 8);
		badRegion.put("Size", sizeTag);
		badRegion.put("BlockStatePalette", new ListTag());
		badRegion.putLongArray("BlockStates", new long[] { 0L });
		badRegions.put("Main", badRegion);
		badStatesRoot.put("Regions", badRegions);
		Path badStatesFile = this.tempDir.resolve("bad_states.litematic");
		NbtIo.writeCompressed(badStatesRoot, badStatesFile);
		assertThrows(IOException.class, () -> LitematicImporter.read(badStatesFile));

		Path badPng = this.tempDir.resolve("bad_image.png");
		Files.write(badPng, new byte[] { 1, 2, 3, 4, 5 });
		assertThrows(IOException.class, () -> PixelImage.load(badPng));
		assertThrows(IOException.class, () -> PixelImage.loadPreservingAlpha(badPng));
	}

	@Test
	void cyrillicAndUnicodeFileNamesRoundTripAcrossAllExporters() throws IOException {
		BlockPalette wool = BlockPalettePresets.get(BlockPalettePreset.WOOL);
		PixelImage gradient = PixelImage.createSampleGradient(128, 128);
		MapArtConversionResult result = MapArtConverter.convert(
			gradient,
			1,
			1,
			ScaleMode.STRETCH,
			wool,
			true,
			DitheringAlgorithm.FLOYD_STEINBERG
		);

		Path unicodeDir = this.tempDir.resolve("папка_схем_🎨");
		String safeName = LitematicExporter.sanitizeFileName("баременныйлеоша_тест");
		assertEquals("баременныйлеоша_тест", safeName);

		Path litematicFile = unicodeDir.resolve(safeName + ".litematic");
		LitematicExporter.export(result, VoxelBuildOptions.defaults(), litematicFile, "баременныйлеоша", "Автор", "картинка.png");
		assertTrue(Files.isRegularFile(litematicFile));

		LitematicImporter.ImportedLitematic imported = LitematicImporter.read(litematicFile);
		assertEquals("баременныйлеоша", imported.schematicName());
		assertEquals("Автор", imported.author());
		assertEquals("картинка.png", imported.sourceImageName());

		Path nbtFile = unicodeDir.resolve(safeName + ".nbt");
		VanillaStructureExporter.export(result, nbtFile);
		assertTrue(Files.size(nbtFile) > 0);

		Path pngFile = unicodeDir.resolve(safeName + ".png");
		PngMapExporter.export(result, pngFile);
		PixelImage reloadedPng = PixelImage.loadPreservingAlpha(pngFile);
		assertEquals(128, reloadedPng.width());
		assertEquals(128, reloadedPng.height());
	}
}
