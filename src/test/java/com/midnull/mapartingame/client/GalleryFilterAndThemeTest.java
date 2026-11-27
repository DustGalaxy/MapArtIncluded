package com.midnull.mapartingame.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.midnull.mapartingame.client.ui.GalleryFileScanner;
import com.midnull.mapartingame.client.ui.GalleryFileScanner.SchematicFileEntry;
import com.midnull.mapartingame.client.ui.slate.EditorStep;
import com.midnull.mapartingame.client.ui.slate.SlateTheme;
import com.midnull.mapartingame.config.UiTheme;
import com.midnull.mapartingame.convert.DitheringAlgorithm;
import com.midnull.mapartingame.convert.MapArtConversionResult;
import com.midnull.mapartingame.convert.MapArtConverter;
import com.midnull.mapartingame.convert.PixelImage;
import com.midnull.mapartingame.convert.ScaleMode;
import com.midnull.mapartingame.palette.BlockPalettePresets;
import com.midnull.mapartingame.palette.BlockPalettePreset;
import com.midnull.mapartingame.schematic.LitematicExporter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GalleryFilterAndThemeTest {
	@TempDir
	Path tempDir;

	@BeforeAll
	static void bootstrapMinecraft() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void galleryScannerReadsUnicodeLitematicsAndSkipsCorruptFiles() throws IOException {
		MapArtConversionResult result = MapArtConverter.convert(
			PixelImage.createSampleGradient(128, 128),
			1,
			1,
			ScaleMode.STRETCH,
			BlockPalettePresets.get(BlockPalettePreset.CONCRETE),
			false,
			DitheringAlgorithm.NONE
		);
		LitematicExporter.export(result, this.tempDir.resolve("баременныйлеоша.litematic"), "Леоша", "Midnull");
		Files.writeString(this.tempDir.resolve("broken.litematic"), "corrupted", StandardCharsets.UTF_8);
		Files.writeString(this.tempDir.resolve("ignore.txt"), "text", StandardCharsets.UTF_8);

		GalleryFileScanner scanner = new GalleryFileScanner();
		List<SchematicFileEntry> entries = scanner.scanSchematics(this.tempDir);
		assertEquals(1, entries.size());
		assertEquals("баременныйлеоша.litematic", entries.getFirst().fileName());
		assertEquals("Леоша", entries.getFirst().displayName());
		assertEquals(1, entries.getFirst().mapsWide());
		assertEquals(1, entries.getFirst().mapsHigh());

		assertTrue(GalleryFileScanner.isSupportedImageFile(Path.of("ART.PNG")));
		assertTrue(GalleryFileScanner.isSupportedImageFile(Path.of("photo.jpeg")));
		assertFalse(GalleryFileScanner.isSupportedImageFile(Path.of("readme.txt")));
	}

	@Test
	void slateThemeAppliesEveryUiThemeTokenAndEditorStepNavigationIsConsistent() {
		for (UiTheme theme : UiTheme.values()) {
			SlateTheme.apply(theme);
			assertEquals(theme, SlateTheme.currentTheme());
			assertEquals(theme.panelBg(), SlateTheme.PANEL_BG);
			assertEquals(theme.surfaceBg(), SlateTheme.SURFACE_BG);
			assertEquals(theme.inputBg(), SlateTheme.INPUT_BG);
			assertEquals(theme.textPrimary(), SlateTheme.TEXT_PRIMARY);
			assertEquals(theme.textOnAccent(), SlateTheme.TEXT_ON_ACCENT);
			assertEquals(theme.dropdownShadow(), SlateTheme.DROPDOWN_SHADOW);
			assertEquals(!theme.isLight(), SlateTheme.TEXT_SHADOW);
		}
		SlateTheme.apply(UiTheme.DARK_SLATE);

		EditorStep[] steps = EditorStep.values();
		assertFalse(steps[0].hasPrevious());
		assertEquals(steps[0], steps[0].previous());
		assertTrue(steps[0].hasNext());
		assertFalse(steps[steps.length - 1].hasNext());
		assertEquals(steps[steps.length - 1], steps[steps.length - 1].next());
	}
}
