package com.midnull.mapartingame.convert;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Sparse manual pixel override layer with stroke-grouped Undo/Redo history applied atop MapArtConversionResult.
 */
public final class PixelEditLayer {
	private record PixelChange(int index, PaletteShade previous, PaletteShade next) {
	}

	private static final int MAX_HISTORY_ENTRIES = 128;

	private final int width;
	private final int height;
	private final PaletteShade[] overrides;
	private final Deque<List<PixelChange>> undoStack = new ArrayDeque<>();
	private final Deque<List<PixelChange>> redoStack = new ArrayDeque<>();
	private Map<Integer, PixelChange> activeStroke;
	private int overrideCount;

	public PixelEditLayer(int width, int height) {
		if (width <= 0 || height <= 0) {
			throw new IllegalArgumentException("Layer dimensions must be positive: " + width + "x" + height);
		}
		this.width = width;
		this.height = height;
		this.overrides = new PaletteShade[width * height];
	}

	public int width() {
		return this.width;
	}

	public int height() {
		return this.height;
	}

	public int overrideCount() {
		return this.overrideCount;
	}

	public PaletteShade getOverride(int x, int y) {
		checkBounds(x, y);
		return this.overrides[y * this.width + x];
	}

	/**
	 * Starts grouping subsequent paint/erase calls into a single Undo/Redo entry until endStroke() is called.
	 */
	public void beginStroke() {
		if (this.activeStroke == null) {
			this.activeStroke = new LinkedHashMap<>();
		}
	}

	public void endStroke() {
		if (this.activeStroke == null) {
			return;
		}
		Map<Integer, PixelChange> stroke = this.activeStroke;
		this.activeStroke = null;
		commitChanges(stroke);
	}

	public void setPixel(int x, int y, PaletteShade shade) {
		Objects.requireNonNull(shade, "shade");
		applyEdit(x, y, shade);
	}

	public void clearPixel(int x, int y) {
		applyEdit(x, y, null);
	}

	/**
	 * Paints a circular brush (radius 0 = 1x1 pixel, radius 1 = 3x3 cross/disk, etc.) with the given shade.
	 */
	public void paintBrush(int centerX, int centerY, int radius, PaletteShade shade) {
		Objects.requireNonNull(shade, "shade");
		applyBrush(centerX, centerY, radius, shade);
	}

	/**
	 * Erases manual overrides within a circular brush back to auto-conversion.
	 */
	public void eraseBrush(int centerX, int centerY, int radius) {
		applyBrush(centerX, centerY, radius, null);
	}

	/**
	 * Clears all manual overrides as a single undoable operation.
	 */
	public void clearAll() {
		if (this.overrideCount == 0 && this.activeStroke == null) {
			return;
		}
		boolean ownStroke = this.activeStroke == null;
		if (ownStroke) {
			beginStroke();
		}
		for (int i = 0; i < this.overrides.length; i++) {
			if (this.overrides[i] != null) {
				recordPixelChange(i, null);
			}
		}
		if (ownStroke) {
			endStroke();
		}
	}

	public boolean canUndo() {
		return !this.undoStack.isEmpty();
	}

	public boolean canRedo() {
		return !this.redoStack.isEmpty();
	}

	public int undoDepth() {
		return this.undoStack.size();
	}

	public int redoDepth() {
		return this.redoStack.size();
	}

	public boolean undo() {
		if (this.activeStroke != null) {
			endStroke();
		}
		if (this.undoStack.isEmpty()) {
			return false;
		}
		List<PixelChange> action = this.undoStack.pop();
		for (int i = action.size() - 1; i >= 0; i--) {
			PixelChange change = action.get(i);
			writeOverride(change.index(), change.previous());
		}
		this.redoStack.push(action);
		return true;
	}

	public boolean redo() {
		if (this.activeStroke != null) {
			endStroke();
		}
		if (this.redoStack.isEmpty()) {
			return false;
		}
		List<PixelChange> action = this.redoStack.pop();
		for (PixelChange change : action) {
			writeOverride(change.index(), change.next());
		}
		this.undoStack.push(action);
		return true;
	}

	/**
	 * Returns a new MapArtConversionResult with all manual overrides overlaid onto the base conversion.
	 */
	public MapArtConversionResult applyTo(MapArtConversionResult base) {
		Objects.requireNonNull(base, "base");
		if (base.width() != this.width || base.height() != this.height) {
			throw new IllegalArgumentException(
				"Layer dimensions " + this.width + "x" + this.height
					+ " do not match conversion " + base.width() + "x" + base.height()
			);
		}
		if (this.overrideCount == 0) {
			return base;
		}

		PaletteShade[] merged = new PaletteShade[this.overrides.length];
		for (int y = 0; y < this.height; y++) {
			for (int x = 0; x < this.width; x++) {
				int idx = y * this.width + x;
				PaletteShade override = this.overrides[idx];
				merged[idx] = override != null ? override : base.pixelAt(x, y);
			}
		}
		return new MapArtConversionResult(base.mapsWide(), base.mapsHigh(), base.staircaseMode(), merged);
	}

	/**
	 * Creates a new layer with updated dimensions, preserving overlapping overrides without history.
	 */
	public PixelEditLayer resized(int newWidth, int newHeight) {
		PixelEditLayer next = new PixelEditLayer(newWidth, newHeight);
		int copyW = Math.min(this.width, newWidth);
		int copyH = Math.min(this.height, newHeight);
		for (int y = 0; y < copyH; y++) {
			for (int x = 0; x < copyW; x++) {
				PaletteShade shade = this.overrides[y * this.width + x];
				if (shade != null) {
					next.overrides[y * newWidth + x] = shade;
					next.overrideCount++;
				}
			}
		}
		return next;
	}

	private void applyBrush(int centerX, int centerY, int radius, PaletteShade shade) {
		int clampedRadius = Math.max(0, radius);
		boolean ownStroke = this.activeStroke == null;
		if (ownStroke) {
			beginStroke();
		}
		int rSq = clampedRadius * clampedRadius;
		for (int dy = -clampedRadius; dy <= clampedRadius; dy++) {
			int py = centerY + dy;
			if (py < 0 || py >= this.height) {
				continue;
			}
			for (int dx = -clampedRadius; dx <= clampedRadius; dx++) {
				if (dx * dx + dy * dy > rSq) {
					continue;
				}
				int px = centerX + dx;
				if (px < 0 || px >= this.width) {
					continue;
				}
				recordPixelChange(py * this.width + px, shade);
			}
		}
		if (ownStroke) {
			endStroke();
		}
	}

	private void applyEdit(int x, int y, PaletteShade shade) {
		checkBounds(x, y);
		boolean ownStroke = this.activeStroke == null;
		if (ownStroke) {
			beginStroke();
		}
		recordPixelChange(y * this.width + x, shade);
		if (ownStroke) {
			endStroke();
		}
	}

	private void recordPixelChange(int index, PaletteShade nextShade) {
		PaletteShade current = this.overrides[index];
		if (Objects.equals(current, nextShade)) {
			return;
		}
		writeOverride(index, nextShade);

		PixelChange existing = this.activeStroke.get(index);
		PaletteShade originalPrevious = existing != null ? existing.previous() : current;
		this.activeStroke.put(index, new PixelChange(index, originalPrevious, nextShade));
	}

	private void writeOverride(int index, PaletteShade shade) {
		PaletteShade prev = this.overrides[index];
		if (prev == null && shade != null) {
			this.overrideCount++;
		} else if (prev != null && shade == null) {
			this.overrideCount--;
		}
		this.overrides[index] = shade;
	}

	private void commitChanges(Map<Integer, PixelChange> stroke) {
		if (stroke.isEmpty()) {
			return;
		}
		List<PixelChange> effective = new ArrayList<>(stroke.size());
		for (PixelChange change : stroke.values()) {
			if (!Objects.equals(change.previous(), change.next())) {
				effective.add(change);
			}
		}
		if (effective.isEmpty()) {
			return;
		}
		if (this.undoStack.size() >= MAX_HISTORY_ENTRIES) {
			this.undoStack.removeLast();
		}
		this.undoStack.push(List.copyOf(effective));
		this.redoStack.clear();
	}

	private void checkBounds(int x, int y) {
		if (x < 0 || x >= this.width || y < 0 || y >= this.height) {
			throw new IndexOutOfBoundsException(
				"Pixel (" + x + ", " + y + ") out of bounds for " + this.width + "x" + this.height
			);
		}
	}
}
