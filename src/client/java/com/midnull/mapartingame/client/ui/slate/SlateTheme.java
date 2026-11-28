package com.midnull.mapartingame.client.ui.slate;

import com.midnull.mapartingame.config.UiTheme;
import java.util.Objects;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.material.MapColor;

/**
 * Active UI theme tokens and drawing utilities for the MapArt Editor.
 */
public final class SlateTheme {
	private static UiTheme currentTheme = UiTheme.DARK_SLATE;

	public static int PANEL_BG = UiTheme.DARK_SLATE.panelBg();
	public static int SURFACE_BG = UiTheme.DARK_SLATE.surfaceBg();
	public static int SURFACE_HOVER = UiTheme.DARK_SLATE.surfaceHover();
	public static int SURFACE_ACTIVE = UiTheme.DARK_SLATE.surfaceActive();
	public static int INPUT_BG = UiTheme.DARK_SLATE.inputBg();
	public static int HEADER_BG = UiTheme.DARK_SLATE.headerBg();

	public static int BORDER_SUBTLE = UiTheme.DARK_SLATE.borderSubtle();
	public static int BORDER_HOVER = UiTheme.DARK_SLATE.borderHover();
	public static int ACCENT_CYAN = UiTheme.DARK_SLATE.accentPrimary();
	public static int ACCENT_BLUE = UiTheme.DARK_SLATE.accentSecondary();
	public static int ACCENT_FILL = UiTheme.DARK_SLATE.accentFill();
	public static int ACCENT_FILL_HOVER = UiTheme.DARK_SLATE.accentFillHover();

	public static int SUCCESS = UiTheme.DARK_SLATE.success();
	public static int WARNING = UiTheme.DARK_SLATE.warning();
	public static int DANGER = UiTheme.DARK_SLATE.danger();

	public static int TEXT_PRIMARY = UiTheme.DARK_SLATE.textPrimary();
	public static int TEXT_SECONDARY = UiTheme.DARK_SLATE.textSecondary();
	public static int TEXT_MUTED = UiTheme.DARK_SLATE.textMuted();
	public static int TEXT_DISABLED = UiTheme.DARK_SLATE.textDisabled();
	public static int TEXT_ON_ACCENT = UiTheme.DARK_SLATE.textOnAccent();
	public static int DROPDOWN_SHADOW = UiTheme.DARK_SLATE.dropdownShadow();
	public static boolean TEXT_SHADOW = !UiTheme.DARK_SLATE.isLight();

	private SlateTheme() {
	}

	public static UiTheme currentTheme() {
		return currentTheme;
	}

	/**
	 * Applies {@code theme} immediately to all live UI color tokens.
	 */
	public static void apply(UiTheme theme) {
		UiTheme next = Objects.requireNonNull(theme, "theme");
		currentTheme = next;
		PANEL_BG = next.panelBg();
		SURFACE_BG = next.surfaceBg();
		SURFACE_HOVER = next.surfaceHover();
		SURFACE_ACTIVE = next.surfaceActive();
		INPUT_BG = next.inputBg();
		HEADER_BG = next.headerBg();
		BORDER_SUBTLE = next.borderSubtle();
		BORDER_HOVER = next.borderHover();
		ACCENT_CYAN = next.accentPrimary();
		ACCENT_BLUE = next.accentSecondary();
		ACCENT_FILL = next.accentFill();
		ACCENT_FILL_HOVER = next.accentFillHover();
		SUCCESS = next.success();
		WARNING = next.warning();
		DANGER = next.danger();
		TEXT_PRIMARY = next.textPrimary();
		TEXT_SECONDARY = next.textSecondary();
		TEXT_MUTED = next.textMuted();
		TEXT_DISABLED = next.textDisabled();
		TEXT_ON_ACCENT = next.textOnAccent();
		DROPDOWN_SHADOW = next.dropdownShadow();
		TEXT_SHADOW = !next.isLight();
	}

	public static void drawText(GuiGraphicsExtractor graphics, Font font, String text, int x, int y, int color) {
		graphics.text(font, text, x, y, color, TEXT_SHADOW);
	}

	public static void drawText(GuiGraphicsExtractor graphics, Font font, Component text, int x, int y, int color) {
		graphics.text(font, text, x, y, color, TEXT_SHADOW);
	}

	public static void drawCenteredText(GuiGraphicsExtractor graphics, Font font, String text, int centerX, int y, int color) {
		graphics.text(font, text, centerX - font.width(text) / 2, y, color, TEXT_SHADOW);
	}

	public static void drawCenteredText(GuiGraphicsExtractor graphics, Font font, Component text, int centerX, int y, int color) {
		graphics.text(font, text, centerX - font.width(text) / 2, y, color, TEXT_SHADOW);
	}

	public static void drawCard(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int bgColor, int borderColor) {
		graphics.fill(x, y, x + width, y + height, bgColor);
		graphics.outline(x, y, width, height, borderColor);
	}

	/**
	 * Draws a primary outer panel with unified INCLUDED top accent hairline.
	 */
	public static void drawPanel(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
		drawCard(graphics, x, y, width, height, PANEL_BG, BORDER_SUBTLE);
		if (width > 4 && height > 4) {
			graphics.fill(x + 1, y + 1, x + width - 1, y + 2, (ACCENT_CYAN & 0x00FFFFFF) | 0x88000000);
		}
	}

	/**
	 * Draws a split color swatch previewing a {@link UiTheme}'s panel background and primary accent.
	 */
	public static void drawThemeSwatch(GuiGraphicsExtractor graphics, int x, int y, int size, UiTheme theme) {
		int half = Math.max(1, size / 2);
		graphics.fill(x, y, x + half, y + size, theme.panelBg() | 0xFF000000);
		graphics.fill(x + half, y, x + size, y + size, theme.accentPrimary() | 0xFF000000);
		graphics.outline(x, y, size, size, BORDER_HOVER);
	}

	/**
	 * Draws a slim 4px themed scrollbar track and thumb.
	 */
	public static void drawScrollbar(
		GuiGraphicsExtractor graphics,
		int trackX,
		int trackY,
		int trackH,
		double scrollOffset,
		double maxScroll,
		double visibleRatio
	) {
		if (trackH <= 0 || maxScroll <= 0.0) {
			return;
		}
		graphics.fill(trackX, trackY, trackX + 4, trackY + trackH, SURFACE_BG);
		int thumbH = Math.min(trackH, Math.max(12, (int) Math.round(trackH * Math.min(1.0, visibleRatio))));
		double clamped = Math.max(0.0, Math.min(1.0, scrollOffset / maxScroll));
		int thumbY = trackY + (int) Math.round(clamped * (trackH - thumbH));
		graphics.fill(trackX, thumbY, trackX + 4, thumbY + thumbH, ACCENT_BLUE);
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
