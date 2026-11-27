package com.midnull.mapartingame.schematic;

/**
 * Packs and unpacks palette indices using Litematica's continuous bit-packed long[] layout.
 */
public final class LitematicBitArray {
	private final int bitsPerEntry;
	private final int size;
	private final long maxEntryValue;
	private final long[] backingArray;

	public LitematicBitArray(int bitsPerEntry, int size) {
		if (bitsPerEntry < 2 || bitsPerEntry > 32) {
			throw new IllegalArgumentException("bitsPerEntry must be between 2 and 32, got " + bitsPerEntry);
		}
		if (size < 0) {
			throw new IllegalArgumentException("size must be non-negative, got " + size);
		}
		this.bitsPerEntry = bitsPerEntry;
		this.size = size;
		this.maxEntryValue = (1L << bitsPerEntry) - 1L;
		int longCount = (int) Math.ceilDiv((long) size * bitsPerEntry, 64L);
		this.backingArray = new long[longCount];
	}

	public LitematicBitArray(int bitsPerEntry, int size, long[] backingArray) {
		this(bitsPerEntry, size);
		if (backingArray.length != this.backingArray.length) {
			throw new IllegalArgumentException(
				"Expected backing array length " + this.backingArray.length + ", got " + backingArray.length
			);
		}
		System.arraycopy(backingArray, 0, this.backingArray, 0, backingArray.length);
	}

	public static int bitsForPaletteSize(int paletteSize) {
		if (paletteSize <= 1) {
			return 2;
		}
		return Math.max(2, 32 - Integer.numberOfLeadingZeros(paletteSize - 1));
	}

	public void set(int index, int value) {
		if (index < 0 || index >= this.size) {
			throw new IndexOutOfBoundsException("Index " + index + " out of bounds for size " + this.size);
		}
		if (value < 0 || (long) value > this.maxEntryValue) {
			throw new IllegalArgumentException("Value " + value + " exceeds max " + this.maxEntryValue);
		}

		long startOffset = (long) index * this.bitsPerEntry;
		int startArrIndex = (int) (startOffset >>> 6);
		int endArrIndex = (int) ((startOffset + this.bitsPerEntry - 1L) >>> 6);
		int startBitOffset = (int) (startOffset & 63L);

		this.backingArray[startArrIndex] =
			(this.backingArray[startArrIndex] & ~(this.maxEntryValue << startBitOffset))
			| ((value & this.maxEntryValue) << startBitOffset);

		if (startArrIndex != endArrIndex) {
			int endOffset = 64 - startBitOffset;
			int remainingBits = this.bitsPerEntry - endOffset;
			this.backingArray[endArrIndex] =
				(this.backingArray[endArrIndex] >>> remainingBits << remainingBits)
				| ((value & this.maxEntryValue) >>> endOffset);
		}
	}

	public int get(int index) {
		if (index < 0 || index >= this.size) {
			throw new IndexOutOfBoundsException("Index " + index + " out of bounds for size " + this.size);
		}

		long startOffset = (long) index * this.bitsPerEntry;
		int startArrIndex = (int) (startOffset >>> 6);
		int endArrIndex = (int) ((startOffset + this.bitsPerEntry - 1L) >>> 6);
		int startBitOffset = (int) (startOffset & 63L);

		if (startArrIndex == endArrIndex) {
			return (int) ((this.backingArray[startArrIndex] >>> startBitOffset) & this.maxEntryValue);
		}

		int endOffset = 64 - startBitOffset;
		long value = (this.backingArray[startArrIndex] >>> startBitOffset)
			| (this.backingArray[endArrIndex] << endOffset);
		return (int) (value & this.maxEntryValue);
	}

	public int bitsPerEntry() {
		return this.bitsPerEntry;
	}

	public int size() {
		return this.size;
	}

	public long[] toLongArray() {
		return this.backingArray.clone();
	}
}
