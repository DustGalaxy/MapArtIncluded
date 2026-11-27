package com.midnull.mapartingame.client.ui.slate;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.material.MapColor;

/**
 * Design tokens and drawing utilities for the Modern Dark Slate UI theme.
 */
public final class SlateTheme {
	public static final int PANEL_BG = 0xF0141821;
	public static final int SURFACE_BG = 0xFF1C2230;
	public static final int SURFACE_HOVER = 0xFF252D3F;
	public static final int SURFACE_ACTIVE = 0xFF28344B;
	public static final int INPUT_BG = 0xFF10141C;
	public static final int HEADER_BG = 0xFF171C28;

	public static final int BORDER_SUBTLE = 0xFF2E374D;
	public static final int BORDER_HOVER = 0xFF475573;
	public static final int ACCENT_CYAN = 0xFF38BDF8;
	public static final int ACCENT_BLUE = 0xFF4F8EF7;
	public static final int ACCENT_FILL = 0xFF223C63;
	public static final int ACCENT_FILL_HOVER = 0xFF2B4D7E;

	public static final int SUCCESS = 0xFF34D399;
	public static final int WARNING = 0xFFFBBF24;
	public static final int DANGER = 0xFFF87171;

	public static final int TEXT_PRIMARY = 0xFFE8EEF7;
	public static final int TEXT_SECONDARY = 0xFFB8C4D8;
	public static final int TEXT_MUTED = 0xFF8A97AD;
	public static final int TEXT_DISABLED = 0xFF566277;

	private SlateTheme() {
	}

	public static void drawCard(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int bgColor, int borderColor) {
		graphics.fill(x, y, x + width, y + height, bgColor);
		graphics.outline(x, y, width, height, borderColor);
	}

	/**
	 * Draws a standardized MapColor swatch (3 staircase tone stripes in 3D mode, single NORMAL tone in 2D mode).
	 */
	public static void drawMapColorSwatch(
		GuiGraphicsExtractor graphics,
		int x,
		int y,
		int width,
		int height,
		MapColor color,
		boolean staircaseMode,
		boolean dimmed
	) {
		if (staircaseMode) {
			int w1 = width / 3;
			int w2 = (width - w1) / 2;
			int cLow = applyDim(color.calculateARGBColor(MapColor.Brightness.LOW), dimmed);
			int cMid = applyDim(color.calculateARGBColor(MapColor.Brightness.NORMAL), dimmed);
			int cHigh = applyDim(color.calculateARGBColor(MapColor.Brightness.HIGH), dimmed);
			graphics.fill(x, y, x + w1, y + height, cLow);
			graphics.fill(x + w1, y, x + w1 + w2, y + height, cMid);
			graphics.fill(x + w1 + w2, y, x + width, y + height, cHigh);
		} else {
			int cMid = applyDim(color.calculateARGBColor(MapColor.Brightness.NORMAL), dimmed);
			graphics.fill(x, y, x + width, y + height, cMid);
		}
		graphics.outline(x, y, width, height, dimmed ? BORDER_SUBTLE : BORDER_HOVER);
	}

	/**
	 * Draws a dark subtle checkerboard pattern for transparent/cutout regions and swatches.
	 */
	public static void drawCheckerboard(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int cellSize) {
		int step = Math.max(2, cellSize);
		graphics.fill(x, y, x + width, y + height, INPUT_BG);
		for (int py = 0; py < height; py += step) {
			int h = Math.min(step, height - py);
			int rowParity = (py / step) & 1;
			for (int px = 0; px < width; px += step) {
				if (((px / step) & 1) == rowParity) {
					continue;
				}
				int w = Math.min(step, width - px);
				graphics.fill(x + px, y + py, x + px + w, y + py + h, SURFACE_BG);
			}
		}
	}

	private static int applyDim(int argb, boolean dimmed) {
		if (!dimmed) {
			return argb;
		}
		int a = (argb >>> 24) & 0xFF;
		int r = ((argb >>> 16) & 0xFF) / 3;
		int g = ((argb >>> 8) & 0xFF) / 3;
		int b = (argb & 0xFF) / 3;
		return (a << 24) | (r << 16) | (g << 8) | b;
	}

	/**
	 * Truncates text with "..." when it exceeds maxWidth pixels.
	 */
	public static String ellipsize(Font font, String text, int maxWidth) {
		if (text == null || text.isEmpty() || maxWidth <= 0) {
			return "";
		}
		if (font.width(text) <= maxWidth) {
			return text;
		}
		String ellipsis = "...";
		int ellipsisWidth = font.width(ellipsis);
		if (maxWidth <= ellipsisWidth) {
			return font.plainSubstrByWidth(ellipsis, maxWidth);
		}
		String trimmed = font.plainSubstrByWidth(text, maxWidth - ellipsisWidth);
		return trimmed + ellipsis;
	}

	public static String ellipsize(Font font, Component text, int maxWidth) {
		return text == null ? "" : ellipsize(font, text.getString(), maxWidth);
	}
}
