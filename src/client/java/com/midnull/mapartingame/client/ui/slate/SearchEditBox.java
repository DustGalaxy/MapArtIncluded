package com.midnull.mapartingame.client.ui.slate;

import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Modern Dark Slate search/text input with 1px focus border, inline clear button, and Enter submit hook.
 */
public final class SearchEditBox extends EditBox {
	private final int outerX;
	private final int outerY;
	private final int outerWidth;
	private final int outerHeight;
	private final boolean showClearButton;
	private Consumer<String> onSubmit;

	public SearchEditBox(Font font, int x, int y, int width, int height, Component hint, boolean showClearButton) {
		super(font, x + 6, y + Math.max(2, (height - 8) / 2), Math.max(16, width - (showClearButton ? 22 : 12)), Math.max(10, height - 4), hint);
		this.outerX = x;
		this.outerY = y;
		this.outerWidth = width;
		this.outerHeight = height;
		this.showClearButton = showClearButton;
		setBordered(false);
		setHint(hint);
		setMaxLength(128);
		setTextColor(SlateTheme.TEXT_PRIMARY);
		setTextColorUneditable(SlateTheme.TEXT_DISABLED);
	}

	public void setOnSubmit(Consumer<String> onSubmit) {
		this.onSubmit = onSubmit;
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (this.isFocused() && event.isConfirmation()) {
			if (this.onSubmit != null) {
				this.onSubmit.accept(getValue());
			}
			setFocused(false);
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		setTextColor(SlateTheme.TEXT_PRIMARY);
		setTextColorUneditable(SlateTheme.TEXT_DISABLED);
		setTextShadow(SlateTheme.TEXT_SHADOW);
		int border = this.isFocused() ? SlateTheme.ACCENT_CYAN : (this.isHovered() ? SlateTheme.BORDER_HOVER : SlateTheme.BORDER_SUBTLE);
		SlateTheme.drawCard(graphics, this.outerX, this.outerY, this.outerWidth, this.outerHeight, SlateTheme.INPUT_BG, border);

		super.extractWidgetRenderState(graphics, mouseX, mouseY, delta);

		if (this.showClearButton && !getValue().isEmpty()) {
			int clearX = this.outerX + this.outerWidth - 14;
			int clearY = this.outerY + (this.outerHeight - 8) / 2;
			boolean hoverClear = mouseX >= clearX - 2 && mouseX <= this.outerX + this.outerWidth
				&& mouseY >= this.outerY && mouseY <= this.outerY + this.outerHeight;
			SlateTheme.drawText(
				graphics,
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
			int clearX = this.outerX + this.outerWidth - 16;
			if (event.x() >= clearX && event.x() <= this.outerX + this.outerWidth
				&& event.y() >= this.outerY && event.y() <= this.outerY + this.outerHeight) {
				setValue("");
				setFocused(true);
				return true;
			}
		}
		return super.mouseClicked(event, doubleClick);
	}
}
