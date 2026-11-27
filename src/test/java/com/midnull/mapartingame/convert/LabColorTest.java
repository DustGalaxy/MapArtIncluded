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
		assertTrue(brightRed.ciede2000(warmRed) < brightRed.ciede2000(pureBlue));
	}

	@Test
	void ciede2000SatisfiesIdentitySymmetryAndChromaWeighting() {
		LabColor a = LabColor.fromRgb(110, 140, 210);
		LabColor b = LabColor.fromRgb(135, 120, 195);

		assertEquals(0.0, a.ciede2000(a), 1e-12);
		assertEquals(a.ciede2000(b), b.ciede2000(a), 1e-12);
		assertEquals(Math.pow(a.ciede2000(b), 2), a.distanceSquared(b, ColorMetric.CIEDE2000), 1e-10);

		// CIEDE2000 treats equal delta-C near neutral gray as much larger than at high saturation.
		LabColor neutral1 = new LabColor(50.0, 0.0, 0.0);
		LabColor neutral2 = new LabColor(50.0, 5.0, 0.0);
		LabColor vivid1 = new LabColor(50.0, 60.0, 0.0);
		LabColor vivid2 = new LabColor(50.0, 65.0, 0.0);
		assertTrue(neutral1.ciede2000(neutral2) > vivid1.ciede2000(vivid2));
	}
}
