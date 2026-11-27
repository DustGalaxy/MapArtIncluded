package com.midnull.mapartingame.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ImageResizerEdgeTest {
	@Test
	void extremeAspectRatiosAndAllTransparentImagesNeverCrash() {
		int[] wideStrip = new int[512];
		java.util.Arrays.fill(wideStrip, 0xFF336699);
		PixelImage strip = new PixelImage(512, 1, wideStrip);

		for (ScaleMode mode : ScaleMode.values()) {
			PixelImage out = ImageResizer.resizeToMapGrid(strip, 1, 1, mode, 0x00000000, 4.0, 1.0, -1.0);
			assertEquals(128, out.width());
			assertEquals(128, out.height());
		}

		int[] allTransparent = new int[32 * 32];
		PixelImage blank = new PixelImage(32, 32, allTransparent);
		PixelImage trimmed = ImageResizer.autoTrim(blank);
		assertEquals(32, trimmed.width());
		assertEquals(32, trimmed.height());
	}

	@Test
	void invalidTargetDimensionsThrowIllegalArgument() {
		PixelImage img = PixelImage.createSampleGradient(16, 16);
		assertThrows(IllegalArgumentException.class, () -> ImageResizer.resize(img, 0, 128, ScaleMode.STRETCH, 0xFFFFFFFF));
		assertThrows(IllegalArgumentException.class, () -> ImageResizer.resize(img, 128, -4, ScaleMode.STRETCH, 0xFFFFFFFF));
		assertThrows(IllegalArgumentException.class, () -> ImageResizer.resizeToMapGrid(img, 0, 1, ScaleMode.STRETCH));
	}

	@Test
	void autoTrimPreservesOpaqueCoreInsideUniformBorder() {
		int[] pixels = new int[32 * 32];
		java.util.Arrays.fill(pixels, 0xFFFFFFFF);
		for (int y = 8; y < 24; y++) {
			for (int x = 10; x < 20; x++) {
				pixels[y * 32 + x] = 0xFF112233;
			}
		}
		PixelImage bordered = new PixelImage(32, 32, pixels);
		PixelImage trimmed = ImageResizer.autoTrim(bordered);
		assertTrue(trimmed.width() < 32);
		assertTrue(trimmed.height() < 32);
		assertEquals(10, trimmed.width());
		assertEquals(16, trimmed.height());
	}
}
