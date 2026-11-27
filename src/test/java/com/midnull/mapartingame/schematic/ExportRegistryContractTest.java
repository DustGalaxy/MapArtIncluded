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
import com.midnull.mapartingame.schematic.MapArtExporter.ExportRequest;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ExportRegistryContractTest {
	@TempDir
	Path tempDir;

	@BeforeAll
	static void bootstrapMinecraft() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void defaultExportFormatsAreRegisteredAndProduceNonEmptyFiles() throws IOException {
		BlockPalette concrete = BlockPalettePresets.get(BlockPalettePreset.CONCRETE);
		PixelImage gradient = PixelImage.createSampleGradient(128, 128);
		MapArtConversionResult result = MapArtConverter.convert(
			gradient,
			1,
			1,
			ScaleMode.STRETCH,
			concrete,
			false,
			DitheringAlgorithm.NONE
		);
		MapArtVoxelGrid grid = MapArtVoxelGrid.build(result);
		ExportRequest request = new ExportRequest(
			result,
			grid,
			VoxelBuildOptions.defaults(),
			"contract_test",
			"Tester",
			"gradient.png"
		);

		for (String id : new String[] { "litematic", "nbt", "png" }) {
			MapArtExporter exporter = MapArtExportRegistry.get(id);
			Path out = this.tempDir.resolve("out_" + id + exporter.extension());
			Path written = exporter.export(request, out);
			assertEquals(out, written);
			assertTrue(Files.isRegularFile(written));
			assertTrue(Files.size(written) > 0);
		}
	}

	@Test
	void unknownOrBlankExporterIdsAreRejected() {
		assertTrue(MapArtExportRegistry.find(null).isEmpty());
		assertTrue(MapArtExportRegistry.find("  ").isEmpty());
		assertThrows(IllegalArgumentException.class, () -> MapArtExportRegistry.get("schem_unknown"));
	}
}
