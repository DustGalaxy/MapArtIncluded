package com.midnull.mapartingame.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.MapColor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class PixelEditLayerEdgeTest {
	@BeforeAll
	static void bootstrapMinecraft() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void rejectsInvalidDimensionsOutOfBoundsAndMismatchedApply() {
		assertThrows(IllegalArgumentException.class, () -> new PixelEditLayer(0, 10));
		assertThrows(IllegalArgumentException.class, () -> new PixelEditLayer(10, -1));

		PixelEditLayer layer = new PixelEditLayer(128, 128);
		assertThrows(IndexOutOfBoundsException.class, () -> layer.getOverride(-1, 0));
		assertThrows(IndexOutOfBoundsException.class, () -> layer.setPixel(128, 0, PaletteShade.EMPTY));

		PaletteShade[] pixels = new PaletteShade[256 * 128];
		java.util.Arrays.fill(pixels, PaletteShade.EMPTY);
		MapArtConversionResult wrongSize = new MapArtConversionResult(2, 1, false, pixels);
		assertThrows(IllegalArgumentException.class, () -> layer.applyTo(wrongSize));
	}

	@Test
	void historyCapNoOpStrokesAndResizingPreserveInvariants() {
		PixelEditLayer layer = new PixelEditLayer(128, 128);
		PaletteShade red = PaletteShade.of(MapColor.COLOR_RED, MapColor.Brightness.NORMAL, Blocks.CONCRETE.red());
		PaletteShade blue = PaletteShade.of(MapColor.COLOR_BLUE, MapColor.Brightness.NORMAL, Blocks.CONCRETE.blue());

		// No-op stroke (paint then revert within same stroke) should not push undo entry
		layer.beginStroke();
		layer.setPixel(5, 5, red);
		layer.clearPixel(5, 5);
		layer.endStroke();
		assertFalse(layer.canUndo());
		assertEquals(0, layer.overrideCount());

		// Exceed 128 history cap
		for (int i = 0; i < 140; i++) {
			layer.setPixel(i % 128, i / 128, (i & 1) == 0 ? red : blue);
		}
		assertEquals(128, layer.undoDepth());

		// Resize down clips out-of-bounds overrides and clears history cleanly
		layer.clearAll();
		layer.setPixel(10, 10, red);
		layer.setPixel(120, 120, blue);
		PixelEditLayer smaller = layer.resized(64, 64);
		assertEquals(red, smaller.getOverride(10, 10));
		assertEquals(1, smaller.overrideCount());
		assertFalse(smaller.canUndo());

		PixelEditLayer larger = smaller.resized(256, 256);
		assertEquals(red, larger.getOverride(10, 10));
		assertNull(larger.getOverride(200, 200));
	}
}
