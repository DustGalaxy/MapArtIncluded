package com.midnull.mapartingame.palette;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.material.MapColor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class MapColorPaletteTest {
	private static final int FALLBACK_ARGB = 0xFF1F232E;

	@BeforeAll
	static void bootstrapMinecraft() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void availableColorsExcludeNoneAndContainExpectedVanillaColors() {
		List<MapColor> colors = MapColorPalette.getAvailableColors();

		assertFalse(colors.isEmpty());
		assertFalse(colors.contains(MapColor.NONE));
		assertTrue(colors.contains(MapColor.GRASS));
		assertTrue(colors.contains(MapColor.WOOL));
		assertTrue(colors.contains(MapColor.GLOW_LICHEN));
	}

	@Test
	void invalidOrZeroColorIdReturnsFallback() {
		assertEquals(FALLBACK_ARGB, MapColorPalette.getARGB(0, MapColor.Brightness.NORMAL, FALLBACK_ARGB));
		assertEquals(FALLBACK_ARGB, MapColorPalette.getARGB(-1, MapColor.Brightness.NORMAL, FALLBACK_ARGB));
		assertEquals(FALLBACK_ARGB, MapColorPalette.getARGB(999, MapColor.Brightness.HIGH, FALLBACK_ARGB));
	}

	@Test
	void highBrightnessProducesBrighterShadeThanNormalForOpaqueColor() {
		int normal = MapColorPalette.getARGB(MapColor.WOOL.id, MapColor.Brightness.NORMAL, FALLBACK_ARGB);
		int high = MapColorPalette.getARGB(MapColor.WOOL.id, MapColor.Brightness.HIGH, FALLBACK_ARGB);
		int low = MapColorPalette.getARGB(MapColor.WOOL.id, MapColor.Brightness.LOW, FALLBACK_ARGB);

		assertNotEquals(FALLBACK_ARGB, normal);
		assertTrue(luminance(high) > luminance(normal));
		assertTrue(luminance(normal) > luminance(low));
	}

	private static int luminance(int argb) {
		int r = (argb >> 16) & 0xFF;
		int g = (argb >> 8) & 0xFF;
		int b = argb & 0xFF;
		return r + g + b;
	}
}
