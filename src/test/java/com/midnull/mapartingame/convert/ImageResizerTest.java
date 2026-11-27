package com.midnull.mapartingame.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ImageResizerTest {
	@TempDir
	Path tempDir;

	@Test
	void resizeToMapGridProducesExactMapMultipleDimensions() {
		PixelImage source = PixelImage.createSampleGradient(300, 150);

		PixelImage oneByOne = ImageResizer.resizeToMapGrid(source, 1, 1, ScaleMode.STRETCH);
		assertEquals(128, oneByOne.width());
		assertEquals(128, oneByOne.height());

		PixelImage twoByThree = ImageResizer.resizeToMapGrid(source, 2, 3, ScaleMode.FILL_CROP);
		assertEquals(256, twoByThree.width());
		assertEquals(384, twoByThree.height());
	}

	@Test
	void fitContainLetterboxesNonSquareImageWithBackground() {
		int red = 0xFFFF0000;
		PixelImage wide = new PixelImage(4, 2, new int[] {
			red, red, red, red,
			red, red, red, red
		});

		PixelImage fitted = ImageResizer.resize(wide, 128, 128, ScaleMode.FIT_CONTAIN, 0xFF000000);
		assertEquals(0xFF000000, fitted.getPixel(0, 0));
		assertEquals(red, fitted.getPixel(64, 64));
		assertEquals(0xFF000000, fitted.getPixel(0, 127));
	}

	@Test
	void loadPngCompositesTransparentPixelsOverWhite() throws IOException {
		BufferedImage image = new BufferedImage(2, 1, BufferedImage.TYPE_INT_ARGB);
		image.setRGB(0, 0, 0x00FF0000); // fully transparent
		image.setRGB(1, 0, 0xFF123456); // opaque

		Path pngPath = this.tempDir.resolve("test.png");
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		ImageIO.write(image, "png", bytes);
		Files.write(pngPath, bytes.toByteArray());

		PixelImage loaded = PixelImage.load(pngPath);
		assertEquals(2, loaded.width());
		assertEquals(1, loaded.height());
		assertEquals(0xFFFFFFFF, loaded.getPixel(0, 0));
		assertEquals(0xFF123456, loaded.getPixel(1, 0));
	}

	@Test
	void zoomAndPanFocusExpectedQuadrant() {
		int red = 0xFFFF0000;
		int green = 0xFF00FF00;
		int blue = 0xFF0000FF;
		int yellow = 0xFFFFFF00;
		PixelImage quadrants = new PixelImage(4, 4, new int[] {
			red, red, green, green,
			red, red, green, green,
			blue, blue, yellow, yellow,
			blue, blue, yellow, yellow
		});

		PixelImage topLeft = ImageResizer.resize(quadrants, 4, 4, ScaleMode.STRETCH, BackgroundFill.WHITE.argb(), 2.0, -1.0, -1.0);
		PixelImage topRight = ImageResizer.resize(quadrants, 4, 4, ScaleMode.STRETCH, BackgroundFill.WHITE.argb(), 2.0, 1.0, -1.0);
		PixelImage bottomLeft = ImageResizer.resize(quadrants, 4, 4, ScaleMode.STRETCH, BackgroundFill.WHITE.argb(), 2.0, -1.0, 1.0);
		PixelImage bottomRight = ImageResizer.resize(quadrants, 4, 4, ScaleMode.STRETCH, BackgroundFill.WHITE.argb(), 2.0, 1.0, 1.0);

		assertEquals(red, topLeft.getPixel(1, 1));
		assertEquals(green, topRight.getPixel(1, 1));
		assertEquals(blue, bottomLeft.getPixel(1, 1));
		assertEquals(yellow, bottomRight.getPixel(1, 1));
	}

	@Test
	void autoTrimCropsUniformBordersAndPreservesSolidOrGradientImages() {
		int w = 8;
		int h = 6;
		int[] framed = new int[w * h];
		java.util.Arrays.fill(framed, 0xFFFFFFFF);
		// Slight border compression noise within tolerance
		framed[0] = 0xFFFCFCFC;
		// 3x2 red subject at x=2..4, y=2..3
		for (int y = 2; y <= 3; y++) {
			for (int x = 2; x <= 4; x++) {
				framed[y * w + x] = 0xFFE02020;
			}
		}

		PixelImage trimmed = ImageResizer.autoTrim(new PixelImage(w, h, framed));
		assertEquals(3, trimmed.width());
		assertEquals(2, trimmed.height());
		assertEquals(0xFFE02020, trimmed.getPixel(0, 0));
		assertEquals(0xFFE02020, trimmed.getPixel(2, 1));

		// Completely solid image should not collapse to zero
		int[] solidPixels = new int[16];
		java.util.Arrays.fill(solidPixels, 0xFF102030);
		PixelImage solid = new PixelImage(4, 4, solidPixels);
		PixelImage trimmedSolid = ImageResizer.autoTrim(solid);
		assertEquals(4, trimmedSolid.width());
		assertEquals(4, trimmedSolid.height());

		// Gradient should not be trimmed
		PixelImage gradient = PixelImage.createSampleGradient(32, 32);
		PixelImage trimmedGradient = ImageResizer.autoTrim(gradient);
		assertEquals(32, trimmedGradient.width());
		assertEquals(32, trimmedGradient.height());
	}

	@Test
	void loadPngPreservingAlphaKeepsTransparentPixelsAndVoidBackgroundFitsCleanly() throws IOException {
		BufferedImage image = new BufferedImage(4, 2, BufferedImage.TYPE_INT_ARGB);
		for (int x = 0; x < 4; x++) {
			image.setRGB(x, 0, 0x00000000);
			image.setRGB(x, 1, x >= 1 && x <= 2 ? 0xFFFF0000 : 0x00000000);
		}

		Path pngPath = this.tempDir.resolve("alpha.png");
		ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		ImageIO.write(image, "png", bytes);
		Files.write(pngPath, bytes.toByteArray());

		PixelImage loaded = PixelImage.loadPreservingAlpha(pngPath);
		assertEquals(0, (loaded.getPixel(0, 0) >>> 24) & 0xFF);
		assertEquals(0xFFFF0000, loaded.getPixel(1, 1));

		PixelImage fittedVoid = ImageResizer.resize(loaded, 128, 128, ScaleMode.FIT_CONTAIN, BackgroundFill.VOID.argb());
		assertEquals(0x00000000, fittedVoid.getPixel(0, 0));
		assertEquals(0x00000000, fittedVoid.getPixel(10, 64));
		assertEquals(0xFFFF0000, fittedVoid.getPixel(64, 80));
	}
}
