package com.midnull.mapartingame.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.midnull.mapartingame.palette.BlockPalette;
import com.midnull.mapartingame.palette.BlockPalettePreset;
import com.midnull.mapartingame.palette.BlockPalettePresets;
import java.util.Arrays;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.MapColor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PixelEditLayerTest {
	@BeforeAll
	static void bootstrapMinecraft() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void strokeGroupingUndoRedoAndApplyToConversion() {
		BlockPalette concrete = BlockPalettePresets.get(BlockPalettePreset.CONCRETE);
		int whiteNormal = MapColor.SNOW.calculateARGBColor(MapColor.Brightness.NORMAL);
		int[] solidPixels = new int[16 * 16];
		Arrays.fill(solidPixels, whiteNormal);

		MapArtConversionResult base = MapArtConverter.convert(
			new PixelImage(16, 16, solidPixels),
			1,
			1,
			ScaleMode.STRETCH,
			concrete,
			false,
			DitheringAlgorithm.NONE
		);

		PaletteShade redShade = PaletteShade.of(MapColor.COLOR_RED, MapColor.Brightness.NORMAL, Blocks.CONCRETE.red());
		PaletteShade blueShade = PaletteShade.of(MapColor.COLOR_BLUE, MapColor.Brightness.HIGH, Blocks.CONCRETE.blue());

		PixelEditLayer layer = new PixelEditLayer(128, 128);
		assertSame(base, layer.applyTo(base));
		assertFalse(layer.canUndo());

		// Group multiple pixels (and a repeated pixel overwrite) into one stroke
		layer.beginStroke();
		layer.setPixel(10, 10, redShade);
		layer.setPixel(11, 10, redShade);
		layer.setPixel(10, 10, blueShade);
		layer.endStroke();

		assertEquals(1, layer.undoDepth());
		assertEquals(2, layer.overrideCount());
		assertEquals(blueShade, layer.getOverride(10, 10));
		assertEquals(redShade, layer.getOverride(11, 10));

		MapArtConversionResult edited = layer.applyTo(base);
		assertEquals(blueShade, edited.pixelAt(10, 10));
		assertEquals(redShade, edited.pixelAt(11, 10));
		assertEquals(128 * 128 - 2, edited.blockCounts().get(Blocks.CONCRETE.white()));
		assertEquals(1, edited.blockCounts().get(Blocks.CONCRETE.blue()));
		assertEquals(1, edited.blockCounts().get(Blocks.CONCRETE.red()));
		// Base conversion remains immutable
		assertEquals(128 * 128, base.blockCounts().get(Blocks.CONCRETE.white()));

		// Brush + erase + undo/redo
		layer.paintBrush(20, 20, 1, redShade); // 5 pixels in radius-1 disk
		assertEquals(7, layer.overrideCount());
		assertEquals(2, layer.undoDepth());

		assertTrue(layer.undo());
		assertEquals(2, layer.overrideCount());
		assertNull(layer.getOverride(20, 20));
		assertTrue(layer.canRedo());

		assertTrue(layer.redo());
		assertEquals(7, layer.overrideCount());
		assertEquals(redShade, layer.getOverride(20, 20));

		// New edit clears redo history
		layer.clearPixel(11, 10);
		assertFalse(layer.canRedo());
		assertEquals(6, layer.overrideCount());

		layer.clearAll();
		assertEquals(0, layer.overrideCount());
		assertTrue(layer.undo());
		assertEquals(6, layer.overrideCount());
	}

	@Test
	void resizedPreservesOverlappingOverrides() {
		PaletteShade redShade = PaletteShade.of(MapColor.COLOR_RED, MapColor.Brightness.NORMAL, Blocks.CONCRETE.red());
		PixelEditLayer layer = new PixelEditLayer(128, 128);
		layer.setPixel(5, 5, redShade);
		layer.setPixel(120, 120, redShade);

		PixelEditLayer shrunk = layer.resized(64, 64);
		assertEquals(1, shrunk.overrideCount());
		assertEquals(redShade, shrunk.getOverride(5, 5));
	}
}
