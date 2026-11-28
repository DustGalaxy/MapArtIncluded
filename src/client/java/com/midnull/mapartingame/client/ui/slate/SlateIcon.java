package com.midnull.mapartingame.client.ui.slate;

import com.midnull.mapartingame.MapArtInGameMod;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

/**
 * Crisp 10x10 pixel-art UI icons packed in {@code textures/gui/ui_icons.png} (128x128 atlas, 16x16 cells).
 */
public enum SlateIcon {
	CLOSE(0, 0),
	CHEVRON_DOWN(1, 0),
	CHEVRON_UP(2, 0),
	CHEVRON_LEFT(3, 0),
	CHEVRON_RIGHT(4, 0),
	PLUS(5, 0),
	MINUS(6, 0),
	CHECK(7, 0),

	STAR_OUTLINE(0, 1),
	STAR_FILLED(1, 1),
	RESET(2, 1),
	SEARCH(3, 1),
	PALETTE_THEME(4, 1),
	TRASH(5, 1),
	COPY(6, 1),
	FOLDER(7, 1),

	STEP_GALLERY(0, 2),
	STEP_FRAMING(1, 2),
	STEP_PALETTE(2, 2),
	STEP_PROCESS(3, 2),
	STEP_EXPORT(4, 2),
	TOOL_PAN(5, 2),
	TOOL_BRUSH(6, 2),
	TOOL_EYEDROPPER(7, 2),

	TOOL_ERASER(0, 3),
	UNDO(1, 3),
	REDO(2, 3),
	COMPARE(3, 3),
	ARMOR_STAND(4, 3),
	FULL_SET(5, 3),
	SINGLE_SLOT(6, 3),
	PUT_IN_SLOTS(7, 3);

	public static final int ATLAS_SIZE = 128;
	public static final int CELL_SIZE = 16;
	public static final int ICON_SIZE = 10;
	public static final Identifier ATLAS = MapArtInGameMod.id("textures/gui/ui_icons.png");

	private final int col;
	private final int row;

	SlateIcon(int col, int row) {
		this.col = col;
		this.row = row;
	}

	public int col() {
		return this.col;
	}

	public int row() {
		return this.row;
	}

	public void draw(GuiGraphicsExtractor graphics, int x, int y, int argbColor) {
		graphics.blit(
			RenderPipelines.GUI_TEXTURED,
			ATLAS,
			x,
			y,
			this.col * (float) CELL_SIZE,
			this.row * (float) CELL_SIZE,
			ICON_SIZE,
			ICON_SIZE,
			ICON_SIZE,
			ICON_SIZE,
			ATLAS_SIZE,
			ATLAS_SIZE,
			argbColor
		);
	}

	public void drawCentered(GuiGraphicsExtractor graphics, int boxX, int boxY, int boxW, int boxH, int argbColor) {
		int ix = boxX + (boxW - ICON_SIZE) / 2;
		int iy = boxY + (boxH - ICON_SIZE) / 2;
		draw(graphics, ix, iy, argbColor);
	}
}
