package com.midnull.mapartingame.client.ui;

/**
 * Pure geometry and coordinate mapping helpers for the editor preview viewport.
 */
public final class PreviewViewportMath {
	public static final double MIN_FRAMING_ZOOM = 1.0;
	public static final double MAX_FRAMING_ZOOM = 8.0;
	public static final double MIN_PREVIEW_ZOOM = 1.0;
	public static final double MAX_PREVIEW_ZOOM = 16.0;

	public record PreviewBox(
		int boxX,
		int boxY,
		int boxSize,
		int drawX,
		int drawY,
		int drawW,
		int drawH,
		float u0,
		float u1,
		float v0,
		float v1
	) {
		public boolean containsDraw(double mx, double my) {
			return mx >= this.drawX && mx < this.drawX + this.drawW && my >= this.drawY && my < this.drawY + this.drawH;
		}
	}

	private PreviewViewportMath() {
	}

	public static PreviewBox computePreviewBox(
		int rightColX,
		int rightColY,
		int rightColW,
		int rightColH,
		int artW,
		int artH,
		boolean zoomEnabled,
		double previewZoom,
		double previewPanX,
		double previewPanY
	) {
		int pad = 8;
		int availW = Math.max(64, rightColW - pad * 2);
		int availH = Math.max(64, rightColH - 48);
		int boxSize = Math.min(availW, availH);
		int boxX = rightColX + (rightColW - boxSize) / 2;
		int boxY = rightColY + 26 + Math.max(0, (availH - boxSize) / 2);

		if (artW <= 0 || artH <= 0) {
			return new PreviewBox(boxX, boxY, boxSize, boxX, boxY, boxSize, boxSize, 0.0F, 1.0F, 0.0F, 1.0F);
		}

		double scale = Math.min((double) boxSize / artW, (double) boxSize / artH);
		int drawW = Math.max(1, (int) Math.round(artW * scale));
		int drawH = Math.max(1, (int) Math.round(artH * scale));
		int drawX = boxX + (boxSize - drawW) / 2;
		int drawY = boxY + (boxSize - drawH) / 2;

		double z = zoomEnabled ? clamp(previewZoom, MIN_PREVIEW_ZOOM, MAX_PREVIEW_ZOOM) : 1.0;
		double uvSize = 1.0 / z;
		double slack = 1.0 - uvSize;
		double u0 = slack * 0.5 * (1.0 + clamp(previewPanX, -1.0, 1.0));
		double v0 = slack * 0.5 * (1.0 + clamp(previewPanY, -1.0, 1.0));
		return new PreviewBox(
			boxX,
			boxY,
			boxSize,
			drawX,
			drawY,
			drawW,
			drawH,
			(float) u0,
			(float) (u0 + uvSize),
			(float) v0,
			(float) (v0 + uvSize)
		);
	}

	/**
	 * Maps screen mouse coordinates onto clamped art pixel coordinates {@code [x, y]}, or {@code null} if outside.
	 */
	public static int[] screenToArtPixel(PreviewBox box, int artW, int artH, double mouseX, double mouseY) {
		if (box == null || artW <= 0 || artH <= 0 || !box.containsDraw(mouseX, mouseY)) {
			return null;
		}
		double nx = (mouseX - box.drawX()) / Math.max(1.0, box.drawW());
		double ny = (mouseY - box.drawY()) / Math.max(1.0, box.drawH());
		double u = box.u0() + nx * (box.u1() - box.u0());
		double v = box.v0() + ny * (box.v1() - box.v0());
		int px = Math.max(0, Math.min(artW - 1, (int) Math.floor(u * artW)));
		int py = Math.max(0, Math.min(artH - 1, (int) Math.floor(v * artH)));
		return new int[] { px, py };
	}

	public static double panFraming(double currentPan, double dragDelta, int drawSize) {
		double factor = 2.0 / Math.max(32.0, drawSize);
		return clamp(currentPan - dragDelta * factor, -1.0, 1.0);
	}

	public static double panPreview(double currentPan, double dragDelta, int drawSize, double previewZoom) {
		if (previewZoom <= 1.0) {
			return currentPan;
		}
		double denom = Math.max(8.0, drawSize * (previewZoom - 1.0));
		return clamp(currentPan - dragDelta * (2.0 / denom), -1.0, 1.0);
	}

	public static double zoomFramingStep(double currentZoom, double scrollY) {
		double next = clamp(currentZoom + scrollY * 0.25, MIN_FRAMING_ZOOM, MAX_FRAMING_ZOOM);
		return Math.round(next * 10.0) / 10.0;
	}

	public static double zoomPreviewStep(double currentZoom, double scrollY) {
		double factor = scrollY > 0 ? 1.25 : 0.8;
		double next = clamp(currentZoom * factor, MIN_PREVIEW_ZOOM, MAX_PREVIEW_ZOOM);
		return Math.round(next * 10.0) / 10.0;
	}

	public static double computeCompareSplit(PreviewBox box, double mouseX) {
		double ratio = (mouseX - box.drawX()) / Math.max(1.0, box.drawW());
		return clamp(ratio, 0.05, 0.95);
	}

	private static double clamp(double value, double min, double max) {
		return Math.max(min, Math.min(max, value));
	}
}
