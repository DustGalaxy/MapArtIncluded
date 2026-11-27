package com.midnull.mapartingame.client.ui.slate;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Modern Dark Slate search/text input with 1px focus border and inline clear button.
 */
public final class SearchEditBox extends EditBox {
	private final boolean showClearButton;

	public SearchEditBox(Font font, int x, int y, int width, int height, Component hint, boolean showClearButton) {
		super(font, x + 6, y + Math.max(2, (height - 10) / 2), Math.max(16, width - (showClearButton ? 22 : 12)), Math.max(10, height - 4), hint);
		this.showClearButton = showClearButton;
		setBordered(false);
		setHint(hint);
		setMaxLength(128);
		setTextColor(SlateTheme.TEXT_PRIMARY);
		setTextColorUneditable(SlateTheme.TEXT_DISABLED);
	}

	@Override
	public void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		int boxX = getX() - 6;
		int boxY = getY() - Math.max(2, (getHeight() - 10) / 2);
		int boxW = getWidth() + (this.showClearButton ? 22 : 12);
		int boxH = getHeight() + 4;

		int border = this.isFocused() ? SlateTheme.ACCENT_CYAN : (this.isHovered() ? SlateTheme.BORDER_HOVER : SlateTheme.BORDER_SUBTLE);
		SlateTheme.drawCard(graphics, boxX, boxY, boxW, boxH, SlateTheme.INPUT_BG, border);

		super.extractWidgetRenderState(graphics, mouseX, mouseY, delta);

		if (this.showClearButton && !getValue().isEmpty()) {
			int clearX = boxX + boxW - 14;
			int clearY = boxY + (boxH - 8) / 2;
			boolean hoverClear = mouseX >= clearX - 2 && mouseX <= boxX + boxW && mouseY >= boxY && mouseY <= boxY + boxH;
			graphics.text(
				Minecraft.getInstance().font,
				"x",
				clearX + 2,
				clearY,
				hoverClear ? SlateTheme.ACCENT_CYAN : SlateTheme.TEXT_MUTED
			);
		}
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
		if (this.showClearButton && !getValue().isEmpty()) {
			int boxX = getX() - 6;
			int boxY = getY() - Math.max(2, (getHeight() - 10) / 2);
			int boxW = getWidth() + 22;
			int boxH = getHeight() + 4;
			int clearX = boxX + boxW - 16;
			if (event.x() >= clearX && event.x() <= boxX + boxW && event.y() >= boxY && event.y() <= boxY + boxH) {
				setValue("");
				setFocused(true);
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}
}
