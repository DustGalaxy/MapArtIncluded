package com.midnull.mapartingame.client;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.midnull.mapartingame.client.ui.PreviewViewportMath;
import com.midnull.mapartingame.client.ui.PreviewViewportMath.PreviewBox;
import org.junit.jupiter.api.Test;

class PreviewViewportMathTest {
	@Test
	void aspectPreservingBoxAndPixelMappingWorkAtOneAndZoomedLevels() {
		PreviewBox box1x = PreviewViewportMath.computePreviewBox(300, 50, 300, 320, 256, 128, true, 1.0, 0.0, 0.0);
		assertEquals(272, box1x.drawW());
		assertEquals(136, box1x.drawH());
		assertEquals(0.0F, box1x.u0(), 1e-6);
		assertEquals(1.0F, box1x.u1(), 1e-6);

		assertNull(PreviewViewportMath.screenToArtPixel(box1x, 256, 128, box1x.drawX() - 1, box1x.drawY()));
		assertArrayEquals(
			new int[] { 0, 0 },
			PreviewViewportMath.screenToArtPixel(box1x, 256, 128, box1x.drawX(), box1x.drawY())
		);
		assertArrayEquals(
			new int[] { 255, 127 },
			PreviewViewportMath.screenToArtPixel(box1x, 256, 128, box1x.drawX() + box1x.drawW() - 0.1, box1x.drawY() + box1x.drawH() - 0.1)
		);

		// At 4x zoom panned to bottom-right (+1, +1), UV window is [0.75..1.0]
		PreviewBox box4x = PreviewViewportMath.computePreviewBox(300, 50, 300, 320, 128, 128, true, 4.0, 1.0, 1.0);
		assertEquals(0.75F, box4x.u0(), 1e-5);
		assertEquals(1.0F, box4x.u1(), 1e-5);
		int[] topLeftZoomed = PreviewViewportMath.screenToArtPixel(box4x, 128, 128, box4x.drawX(), box4x.drawY());
		assertArrayEquals(new int[] { 96, 96 }, topLeftZoomed);
		assertTrue(box4x.containsDraw(box4x.drawX() + 10, box4x.drawY() + 10));
		assertFalse(box4x.containsDraw(box4x.drawX() - 10, box4x.drawY()));
	}

	@Test
	void panZoomAndCompareSplitClampToValidBounds() {
		assertEquals(1.0, PreviewViewportMath.zoomFramingStep(1.0, -5.0));
		assertEquals(8.0, PreviewViewportMath.zoomFramingStep(8.0, 5.0));
		assertEquals(1.0, PreviewViewportMath.zoomPreviewStep(1.0, -3.0));
		assertEquals(16.0, PreviewViewportMath.zoomPreviewStep(16.0, 3.0));

		assertEquals(-1.0, PreviewViewportMath.panFraming(0.0, 5000.0, 200));
		assertEquals(1.0, PreviewViewportMath.panPreview(0.0, -5000.0, 200, 4.0));
		assertEquals(0.3, PreviewViewportMath.panPreview(0.3, 100.0, 200, 1.0));

		PreviewBox box = new PreviewBox(0, 0, 200, 10, 10, 100, 100, 0F, 1F, 0F, 1F);
		assertEquals(0.05, PreviewViewportMath.computeCompareSplit(box, -50.0), 1e-9);
		assertEquals(0.95, PreviewViewportMath.computeCompareSplit(box, 500.0), 1e-9);
		assertEquals(0.5, PreviewViewportMath.computeCompareSplit(box, 60.0), 1e-9);
	}
}
