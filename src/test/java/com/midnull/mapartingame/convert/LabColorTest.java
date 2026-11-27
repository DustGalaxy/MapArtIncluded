package com.midnull.mapartingame.convert;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class LabColorTest {
	@Test
	void blackAndWhiteProduceExpectedLightnessBounds() {
		LabColor black = LabColor.fromRgb(0, 0, 0);
		LabColor white = LabColor.fromRgb(255, 255, 255);

		assertEquals(0.0, black.l(), 0.01);
		assertEquals(100.0, white.l(), 0.01);
		assertEquals(0.0, white.a(), 0.05);
		assertEquals(0.0, white.b(), 0.05);
	}

	@Test
	void perceptualDistanceIsCloserForSimilarColorsThanOppositeColors() {
		LabColor brightRed = LabColor.fromRgb(220, 30, 30);
		LabColor warmRed = LabColor.fromRgb(200, 45, 40);
		LabColor pureBlue = LabColor.fromRgb(30, 60, 220);

		assertTrue(brightRed.distanceSquared(warmRed) < brightRed.distanceSquared(pureBlue));
	}
}
