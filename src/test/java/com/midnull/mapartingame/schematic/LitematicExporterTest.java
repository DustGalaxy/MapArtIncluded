package com.midnull.mapartingame.schematic;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LitematicExporterTest {
	@TempDir
	Path tempDir;

	@BeforeAll
	static void bootstrapMinecraft() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void exportsCompressedLitematicWithValidMetadataPaletteAndBitPackedBlocks() throws IOException {
		BlockPalette palette = BlockPalettePresets.get(BlockPalettePreset.EVERYTHING);
		PixelImage gradient = PixelImage.createSampleGradient(128, 128);
		MapArtConversionResult conversion = MapArtConverter.convert(
			gradient,
			1,
			1,
			ScaleMode.STRETCH,
			palette,
			true,
			DitheringAlgorithm.FLOYD_STEINBERG
		);

		Path outFile = this.tempDir.resolve("nested").resolve("sample_mapart.litematic");
		LitematicExporter.export(conversion, outFile, "Sample MapArt", "Midnull");

		assertTrue(Files.isRegularFile(outFile));

		CompoundTag root = NbtIo.readCompressed(outFile, NbtAccounter.unlimitedHeap());
		assertEquals(SharedConstants.getCurrentVersion().dataVersion().version(), root.getIntOr("MinecraftDataVersion", -1));
		assertEquals(LitematicExporter.LITEMATIC_VERSION, root.getIntOr("Version", -1));
		assertEquals(LitematicExporter.LITEMATIC_SUB_VERSION, root.getIntOr("SubVersion", -1));

		CompoundTag metadata = root.getCompound("Metadata").orElseThrow();
		assertEquals("Sample MapArt", metadata.getStringOr("Name", ""));
		assertEquals("Midnull", metadata.getStringOr("Author", ""));
		assertEquals(1, metadata.getIntOr("RegionCount", -1));

		CompoundTag region = root.getCompound("Regions").orElseThrow()
			.getCompound(LitematicExporter.DEFAULT_REGION_NAME).orElseThrow();
		CompoundTag size = region.getCompound("Size").orElseThrow();
		int sizeX = size.getIntOr("x", 0);
		int sizeY = size.getIntOr("y", 0);
		int sizeZ = size.getIntOr("z", 0);
		assertEquals(128, sizeX);
		assertEquals(129, sizeZ);
		assertTrue(sizeY >= 1);

		ListTag nbtPalette = region.getList("BlockStatePalette").orElseThrow();
		assertEquals("minecraft:air", nbtPalette.getCompoundOrEmpty(0).getStringOr("Name", ""));

		Block[] decodedPalette = new Block[nbtPalette.size()];
		for (int i = 0; i < nbtPalette.size(); i++) {
			CompoundTag entry = nbtPalette.getCompoundOrEmpty(i);
			String blockName = entry.getStringOr("Name", "");
			decodedPalette[i] = BuiltInRegistries.BLOCK.getValue(Identifier.parse(blockName));
		}

		long[] packedStates = region.getLongArray("BlockStates").orElseThrow();
		int volume = sizeX * sizeY * sizeZ;
		int bits = LitematicBitArray.bitsForPaletteSize(decodedPalette.length);
		LitematicBitArray bitArray = new LitematicBitArray(bits, volume, packedStates);

		// Verify every (x, mapZ) pixel's block is present in the column at its expected z = mapZ + 1.
		for (int mapZ = 0; mapZ < 128; mapZ++) {
			for (int x = 0; x < 128; x++) {
				Block expectedBlock = conversion.pixelAt(x, mapZ).block();
				boolean foundInColumn = false;
				for (int y = 0; y < sizeY; y++) {
					int idx = MapArtVoxelGrid.litematicIndex(x, y, mapZ + 1, sizeX, sizeZ);
					Block block = decodedPalette[bitArray.get(idx)];
					if (block == expectedBlock) {
						foundInColumn = true;
						break;
					}
				}
				assertTrue(foundInColumn, "Expected block " + expectedBlock + " missing at x=" + x + ", mapZ=" + mapZ);
			}
		}

		// Also verify block properties are serialized under "Properties" using Litematica's standard keys.
		CompoundTag leavesTag = LitematicExporter.writeLitematicBlockState(
			Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.PERSISTENT, true)
		);
		assertEquals("minecraft:oak_leaves", leavesTag.getStringOr("Name", ""));
		assertEquals("true", leavesTag.getCompoundOrEmpty("Properties").getStringOr("persistent", ""));

		assertEquals("Иллюстрация_1", LitematicExporter.sanitizeFileName("  Иллюстрация:1  "));
		assertEquals("Иллюстрация_1_", LitematicExporter.sanitizeFileName("Иллюстрация:1?"));
		assertEquals("Мой Арт", LitematicExporter.sanitizeFileName("Мой Арт..."));
	}
}
