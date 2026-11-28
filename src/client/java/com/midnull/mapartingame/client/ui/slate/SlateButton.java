package com.midnull.mapartingame.client.ui.slate;

import java.util.Objects;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * Flat Modern Dark Slate button supporting optional ItemStack or color swatch icons and ellipsis truncation.
 */
public final class SlateButton extends AbstractWidget {
	private final Consumer<SlateButton> onPress;
	private ItemStack iconStack = ItemStack.EMPTY;
	private Integer swatchArgb;
	private SlateIcon uiIcon;
	private Integer uiIconTint;
	private boolean checkerboardIcon;
	private boolean accent;
	private boolean selected;
	private boolean centeredText = true;
	private Component customTooltip;

	public SlateButton(int x, int y, int width, int height, Component message, Consumer<SlateButton> onPress) {
		super(x, y, width, height, message);
		this.onPress = Objects.requireNonNull(onPress, "onPress");
	}

	public SlateButton withIcon(ItemStack stack) {
		this.iconStack = stack == null ? ItemStack.EMPTY : stack;
		return this;
	}

	public SlateButton withSwatch(Integer argb) {
		this.swatchArgb = argb;
		return this;
	}

	public SlateButton withUiIcon(SlateIcon uiIcon) {
		this.uiIcon = uiIcon;
		return this;
	}

	public SlateButton withUiIconTint(Integer argb) {
		this.uiIconTint = argb;
		return this;
	}

	public SlateButton withCheckerboardIcon(boolean checkerboardIcon) {
		this.checkerboardIcon = checkerboardIcon;
		return this;
	}

	public SlateButton withAccent(boolean accent) {
		this.accent = accent;
		return this;
	}

	public SlateButton withSelected(boolean selected) {
		this.selected = selected;
		return this;
	}

	public SlateButton withLeftAlignedText() {
		this.centeredText = false;
		return this;
	}

	public SlateButton withTooltip(Component tooltip) {
		this.customTooltip = tooltip;
		setTooltip(tooltip == null ? null : Tooltip.create(tooltip));
		return this;
	}

	public void setSelected(boolean selected) {
		this.selected = selected;
	}

	public void setAccent(boolean accent) {
		this.accent = accent;
	}

	public void setIcon(ItemStack stack) {
		this.iconStack = stack == null ? ItemStack.EMPTY : stack;
	}

	public void setSwatch(Integer argb) {
		this.swatchArgb = argb;
	}

	public void setUiIcon(SlateIcon uiIcon) {
		this.uiIcon = uiIcon;
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		if (this.active && this.visible) {
			this.onPress.accept(this);
		}
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (this.active && this.visible && event.isSelection()) {
			playButtonClickSound(Minecraft.getInstance().getSoundManager());
			this.onPress.accept(this);
			return true;
		}
		return false;
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		int bg;
		int border;
		int textColor;

		if (!this.active) {
			bg = SlateTheme.INPUT_BG;
			border = SlateTheme.BORDER_SUBTLE;
			textColor = SlateTheme.TEXT_DISABLED;
		} else if (this.accent) {
			bg = this.isHoveredOrFocused() ? SlateTheme.ACCENT_FILL_HOVER : SlateTheme.ACCENT_FILL;
			border = this.isHoveredOrFocused() ? SlateTheme.ACCENT_CYAN : SlateTheme.ACCENT_BLUE;
			textColor = SlateTheme.TEXT_PRIMARY;
		} else if (this.selected) {
			bg = this.isHoveredOrFocused() ? SlateTheme.SURFACE_HOVER : SlateTheme.SURFACE_ACTIVE;
			border = SlateTheme.ACCENT_CYAN;
			textColor = SlateTheme.TEXT_PRIMARY;
		} else {
			bg = this.isHoveredOrFocused() ? SlateTheme.SURFACE_HOVER : SlateTheme.SURFACE_BG;
			border = this.isHoveredOrFocused() ? SlateTheme.BORDER_HOVER : SlateTheme.BORDER_SUBTLE;
			textColor = SlateTheme.TEXT_PRIMARY;
		}

		SlateTheme.drawCard(graphics, getX(), getY(), getWidth(), getHeight(), bg, border);
		if (this.selected && !this.accent) {
			graphics.fill(getX() + 1, getY() + 3, getX() + 3, getY() + getHeight() - 3, SlateTheme.ACCENT_CYAN);
		}

		Font font = Minecraft.getInstance().font;
		String fullText = getMessage().getString();
		if (fullText.isEmpty() && this.uiIcon != null && this.iconStack.isEmpty() && !this.checkerboardIcon && this.swatchArgb == null) {
			int tint = resolveUiIconTint();
			this.uiIcon.drawCentered(graphics, getX(), getY(), getWidth(), getHeight(), tint);
			if (this.customTooltip == null) {
				setTooltip(null);
			}
			return;
		}

		int leftPad = 4;
		int iconSize = 0;

		if (!this.iconStack.isEmpty()) {
			int iconY = getY() + (getHeight() - 16) / 2;
			graphics.item(this.iconStack, getX() + 6, iconY);
			leftPad = 6;
			iconSize = 20;
		} else if (this.checkerboardIcon) {
			int boxSize = Math.min(12, getHeight() - 6);
			int boxY = getY() + (getHeight() - boxSize) / 2;
			SlateTheme.drawCheckerboard(graphics, getX() + 6, boxY, boxSize, boxSize, 3);
			graphics.outline(getX() + 6, boxY, boxSize, boxSize, SlateTheme.BORDER_HOVER);
			leftPad = 6;
			iconSize = boxSize + 5;
		} else if (this.swatchArgb != null) {
			int boxSize = Math.min(10, getHeight() - 8);
			int boxY = getY() + (getHeight() - boxSize) / 2;
			graphics.fill(getX() + 6, boxY, getX() + 6 + boxSize, boxY + boxSize, this.swatchArgb);
			graphics.outline(getX() + 6, boxY, boxSize, boxSize, SlateTheme.BORDER_HOVER);
			leftPad = 6;
			iconSize = boxSize + 5;
		} else if (this.uiIcon != null) {
			int availWithLabel = getWidth() - leftPad * 2 - (SlateIcon.ICON_SIZE + 3);
			if (availWithLabel < 26 && this.customTooltip != null) {
				this.uiIcon.drawCentered(graphics, getX(), getY(), getWidth(), getHeight(), resolveUiIconTint());
				return;
			}
			int iconY = getY() + (getHeight() - SlateIcon.ICON_SIZE) / 2;
			this.uiIcon.draw(graphics, getX() + leftPad, iconY, resolveUiIconTint());
			iconSize = SlateIcon.ICON_SIZE + 3;
		}

		int textAreaX = getX() + leftPad + iconSize;
		int textAreaW = Math.max(8, getWidth() - leftPad * 2 - iconSize);
		String label = SlateTheme.ellipsize(font, fullText, textAreaW);
		int textY = getY() + (getHeight() - font.lineHeight) / 2;

		if (this.centeredText && iconSize == 0) {
			SlateTheme.drawCenteredText(graphics, font, label, getX() + getWidth() / 2, textY, textColor);
		} else {
			SlateTheme.drawText(graphics, font, label, textAreaX, textY, textColor);
		}

		if (this.customTooltip == null) {
			boolean truncated = !label.equals(fullText);
			setTooltip(truncated ? Tooltip.create(getMessage()) : null);
		}
	}

	private int resolveUiIconTint() {
		if (!this.active) {
			return SlateTheme.TEXT_DISABLED;
		}
		if (this.uiIconTint != null) {
			return this.uiIconTint;
		}
		if (this.selected || this.isHoveredOrFocused()) {
			return SlateTheme.ACCENT_CYAN;
		}
		return SlateTheme.TEXT_PRIMARY;
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, getMessage());
	}
}
