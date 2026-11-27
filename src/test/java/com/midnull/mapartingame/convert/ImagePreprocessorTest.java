package com.midnull.mapartingame.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class ImagePreprocessorTest {
	@Test
	void zeroAdjustmentsReturnOriginalInstance() {
		PixelImage source = PixelImage.createSampleGradient(16, 16);
		assertSame(source, ImagePreprocessor.adjustColors(source, 0.0, 0.0, 0.0));
	}

	@Test
	void adjustmentsModifyBrightnessContrastAndSaturation() {
		int[] pixels = {
			0xFF406080, 0xFF804020,
			0xFF203040, 0xFFC0D0E0
		};
		PixelImage source = new PixelImage(2, 2, pixels);

		PixelImage brighter = ImagePreprocessor.adjustColors(source, 0.25, 0.0, 0.0);
		assertTrue(((brighter.getPixel(0, 0) >>> 16) & 0xFF) > 0x40);

		PixelImage grayscale = ImagePreprocessor.adjustColors(source, 0.0, 0.0, -1.0);
		int grayPixel = grayscale.getPixel(1, 0);
		int r = (grayPixel >>> 16) & 0xFF;
		int g = (grayPixel >>> 8) & 0xFF;
		int b = grayPixel & 0xFF;
		assertEquals(r, g);
		assertEquals(g, b);

		PixelImage highContrast = ImagePreprocessor.adjustColors(source, 0.0, 0.5, 0.0);
		assertTrue(((highContrast.getPixel(0, 1) >>> 16) & 0xFF) < 0x20);
		assertTrue(((highContrast.getPixel(1, 1) >>> 16) & 0xFF) > 0xC0);
	}

	@Test
	void denoiseRemovesIsolatedDotWhilePreservingSharpEdgesAndLines() {
		int w = 9;
		int h = 9;
		int bg = 0xFF808080;
		int[] pixels = new int[w * h];
		Arrays.fill(pixels, bg);

		// Isolated noise dot at (2, 2)
		pixels[2 * w + 2] = 0xFFFFFFFF;

		// Crisp 1px vertical black line at x = 6, y = 1..7
		for (int y = 1; y <= 7; y++) {
			pixels[y * w + 6] = 0xFF000000;
		}

		PixelImage noisy = new PixelImage(w, h, pixels);
		PixelImage denoised = ImagePreprocessor.denoiseJpegArtifacts(noisy);

		// Isolated noise dot is cleaned back to background gray
		assertEquals(bg, denoised.getPixel(2, 2));

		// Sharp 1px black line remains pure black
		for (int y = 1; y <= 7; y++) {
			assertEquals(0xFF000000, denoised.getPixel(6, y));
		}
	}

	@Test
	void denoiseSmoothsSubtleJpegRippleOnUniformRegion() {
		int w = 5;
		int h = 5;
		int[] pixels = new int[w * h];
		Arrays.fill(pixels, 0xFF646464);
		pixels[2 * w + 2] = 0xFF707070; // mild +12 ripple in center

		PixelImage rippled = new PixelImage(w, h, pixels);
		PixelImage denoised = ImagePreprocessor.denoiseJpegArtifacts(rippled);

		int centerR = (denoised.getPixel(2, 2) >>> 16) & 0xFF;
		assertTrue(centerR >= 0x64 && centerR < 0x69);
	}
}
