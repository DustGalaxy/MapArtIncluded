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
}
