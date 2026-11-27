package com.midnull.mapartingame.schematic;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.Random;
import org.junit.jupiter.api.Test;

class LitematicBitArrayTest {
	@Test
	void roundTripsValuesAcrossWordBoundariesForAllCommonBitWidths() {
		Random random = new Random(42L);
		int size = 1000;

		for (int bits = 2; bits <= 12; bits++) {
			int maxVal = (1 << bits) - 1;
			LitematicBitArray array = new LitematicBitArray(bits, size);
			int[] expected = new int[size];
			for (int i = 0; i < size; i++) {
				expected[i] = random.nextInt(maxVal + 1);
				array.set(i, expected[i]);
			}

			LitematicBitArray reloaded = new LitematicBitArray(bits, size, array.toLongArray());
			for (int i = 0; i < size; i++) {
				assertEquals(expected[i], reloaded.get(i), "Mismatch at index=" + i + ", bits=" + bits);
			}
		}
	}

	@Test
	void bitsForPaletteSizeEnforcesMinimumOfTwoBits() {
		assertEquals(2, LitematicBitArray.bitsForPaletteSize(1));
		assertEquals(2, LitematicBitArray.bitsForPaletteSize(2));
		assertEquals(2, LitematicBitArray.bitsForPaletteSize(4));
		assertEquals(3, LitematicBitArray.bitsForPaletteSize(5));
		assertEquals(6, LitematicBitArray.bitsForPaletteSize(64));
		assertEquals(7, LitematicBitArray.bitsForPaletteSize(65));
	}
}
