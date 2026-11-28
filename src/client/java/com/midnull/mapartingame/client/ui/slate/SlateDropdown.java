package com.midnull.mapartingame.client.ui.slate;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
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

/**
 * Modern Dark Slate dropdown selector with overlay popup rendering, scroll support, and upward flip when near screen bottom.
 */
public final class SlateDropdown<T> extends AbstractWidget {
	private static final int ROW_HEIGHT = 16;
	private static final int MENU_PAD = 2;

	private record MenuBounds(int x, int y, int width, int height, int innerW, int innerH, int maxScroll) {
		boolean contains(double mx, double my) {
			return mx >= this.x && mx < this.x + this.width && my >= this.y && my < this.y + this.height;
		}
	}

	@FunctionalInterface
	public interface OptionLeadingRenderer<T> {
		void render(GuiGraphicsExtractor graphics, T option, int x, int y, int size);
	}

	private final List<T> options;
	private final Function<T, Component> buttonFormatter;
	private final Function<T, Component> optionFormatter;
	private final Consumer<T> onSelect;
	private final Consumer<SlateDropdown<?>> onToggleOpen;

	private T selected;
	private boolean open;
	private double scrollOffset;
	private boolean draggingScrollbar;
	private Component customTooltip;
	private SlateIcon leadingIcon;
	private OptionLeadingRenderer<T> optionLeadingRenderer;

	public SlateDropdown(
		int x,
		int y,
		int width,
		int height,
		List<T> options,
		T initialSelection,
		Function<T, Component> buttonFormatter,
		Function<T, Component> optionFormatter,
		Consumer<T> onSelect,
		Consumer<SlateDropdown<?>> onToggleOpen
	) {
		super(x, y, width, height, Component.empty());
		if (options == null || options.isEmpty()) {
			throw new IllegalArgumentException("Dropdown options must not be empty");
		}
		this.options = List.copyOf(options);
		this.buttonFormatter = Objects.requireNonNull(buttonFormatter, "buttonFormatter");
		this.optionFormatter = Objects.requireNonNull(optionFormatter, "optionFormatter");
		this.onSelect = Objects.requireNonNull(onSelect, "onSelect");
		this.onToggleOpen = Objects.requireNonNull(onToggleOpen, "onToggleOpen");
		this.selected = initialSelection != null ? initialSelection : this.options.getFirst();
		setMessage(this.buttonFormatter.apply(this.selected));
	}

	public SlateDropdown<T> withTooltip(Component tooltip) {
		this.customTooltip = tooltip;
		setTooltip(tooltip == null ? null : Tooltip.create(tooltip));
		return this;
	}

	public SlateDropdown<T> withLeadingIcon(SlateIcon leadingIcon) {
		this.leadingIcon = leadingIcon;
		return this;
	}

	public SlateDropdown<T> withOptionLeadingRenderer(OptionLeadingRenderer<T> optionLeadingRenderer) {
		this.optionLeadingRenderer = optionLeadingRenderer;
		return this;
	}

	public T selected() {
		return this.selected;
	}

	public void setSelected(T value) {
		if (value != null) {
			this.selected = value;
			setMessage(this.buttonFormatter.apply(this.selected));
		}
	}

	public boolean isOpen() {
		return this.open;
	}

	public void setOpen(boolean open) {
		this.open = open;
		this.draggingScrollbar = false;
		if (open) {
			setTooltip(null);
			ensureSelectedVisible(Math.max(100, ROW_HEIGHT * 6));
		}
	}

	public void close() {
		setOpen(false);
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		if (this.active && this.visible) {
			this.onToggleOpen.accept(this);
		}
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		if (this.active && this.visible && event.isSelection()) {
			playButtonClickSound(Minecraft.getInstance().getSoundManager());
			this.onToggleOpen.accept(this);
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
		} else if (this.open) {
			bg = SlateTheme.SURFACE_ACTIVE;
			border = SlateTheme.ACCENT_CYAN;
			textColor = SlateTheme.TEXT_PRIMARY;
		} else {
			bg = this.isHoveredOrFocused() ? SlateTheme.SURFACE_HOVER : SlateTheme.SURFACE_BG;
			border = this.isHoveredOrFocused() ? SlateTheme.BORDER_HOVER : SlateTheme.BORDER_SUBTLE;
			textColor = SlateTheme.TEXT_PRIMARY;
		}

		SlateTheme.drawCard(graphics, getX(), getY(), getWidth(), getHeight(), bg, border);

		Font font = Minecraft.getInstance().font;
		int pad = 6;
		int leadingW = 0;
		if (this.leadingIcon != null) {
			int iconY = getY() + (getHeight() - SlateIcon.ICON_SIZE) / 2;
			int iconTint = !this.active
				? SlateTheme.TEXT_DISABLED
				: (this.open || this.isHoveredOrFocused() ? SlateTheme.ACCENT_CYAN : SlateTheme.TEXT_SECONDARY);
			this.leadingIcon.draw(graphics, getX() + pad, iconY, iconTint);
			leadingW = SlateIcon.ICON_SIZE + 4;
		}
		int arrowW = SlateIcon.ICON_SIZE;
		int textMaxW = Math.max(8, getWidth() - pad * 2 - leadingW - arrowW - 4);
		Component formatted = this.buttonFormatter.apply(this.selected);
		setMessage(formatted);
		String fullText = formatted.getString();
		String label = SlateTheme.ellipsize(font, fullText, textMaxW);
		int textY = getY() + (getHeight() - font.lineHeight) / 2;

		SlateTheme.drawText(graphics, font, label, getX() + pad + leadingW, textY, textColor);
		SlateIcon chevron = this.open ? SlateIcon.CHEVRON_UP : SlateIcon.CHEVRON_DOWN;
		chevron.draw(
			graphics,
			getX() + getWidth() - pad - arrowW,
			getY() + (getHeight() - SlateIcon.ICON_SIZE) / 2,
			this.active ? SlateTheme.ACCENT_CYAN : SlateTheme.TEXT_DISABLED
		);

		if (this.open) {
			setTooltip(null);
		} else if (this.customTooltip != null) {
			setTooltip(Tooltip.create(this.customTooltip));
		} else {
			setTooltip(!label.equals(fullText) ? Tooltip.create(formatted) : null);
		}
	}

	/**
	 * Draws the expanded option list as an overlay above all underlying widgets.
	 */
	public void renderMenuOverlay(GuiGraphicsExtractor graphics, int mouseX, int mouseY, int screenHeight) {
		if (!this.open || !this.visible) {
			return;
		}
		MenuBounds bounds = computeMenuBounds(screenHeight);
		clampScroll(bounds.maxScroll());

		graphics.fill(bounds.x() + 2, bounds.y() + 2, bounds.x() + bounds.width() + 2, bounds.y() + bounds.height() + 2, SlateTheme.DROPDOWN_SHADOW);
		SlateTheme.drawCard(graphics, bounds.x(), bounds.y(), bounds.width(), bounds.height(), SlateTheme.PANEL_BG, SlateTheme.ACCENT_CYAN);

		int innerX = bounds.x() + MENU_PAD;
		int innerY = bounds.y() + MENU_PAD;
		int innerW = bounds.innerW();
		int innerH = bounds.innerH();

		graphics.enableScissor(innerX, innerY, innerX + innerW, innerY + innerH);
		Font font = Minecraft.getInstance().font;
		int scrollInt = (int) Math.round(this.scrollOffset);
		boolean mouseInList = mouseX >= innerX && mouseX < innerX + innerW && mouseY >= innerY && mouseY < innerY + innerH;

		for (int i = 0; i < this.options.size(); i++) {
			int rowY = innerY + i * ROW_HEIGHT - scrollInt;
			if (rowY + ROW_HEIGHT <= innerY || rowY >= innerY + innerH) {
				continue;
			}
			T option = this.options.get(i);
			boolean isSelected = Objects.equals(option, this.selected);
			boolean hovered = mouseInList && mouseY >= rowY && mouseY < rowY + ROW_HEIGHT;

			int rowBg = isSelected
				? SlateTheme.SURFACE_ACTIVE
				: (hovered ? SlateTheme.SURFACE_HOVER : SlateTheme.SURFACE_BG);
			graphics.fill(innerX, rowY, innerX + innerW, rowY + ROW_HEIGHT - 1, rowBg);
			if (isSelected) {
				graphics.fill(innerX, rowY + 2, innerX + 2, rowY + ROW_HEIGHT - 3, SlateTheme.ACCENT_CYAN);
			} else if (hovered) {
				graphics.outline(innerX, rowY, innerW, ROW_HEIGHT - 1, SlateTheme.BORDER_HOVER);
			}

			int textOffset = 6;
			if (this.optionLeadingRenderer != null) {
				int swatchSize = 10;
				int swatchY = rowY + (ROW_HEIGHT - 1 - swatchSize) / 2;
				this.optionLeadingRenderer.render(graphics, option, innerX + 5, swatchY, swatchSize);
				textOffset = 19;
			}

			String text = SlateTheme.ellipsize(font, this.optionFormatter.apply(option), Math.max(8, innerW - textOffset - 4));
			int textColor = isSelected ? SlateTheme.ACCENT_CYAN : SlateTheme.TEXT_PRIMARY;
			SlateTheme.drawText(graphics, font, text, innerX + textOffset, rowY + (ROW_HEIGHT - 1 - font.lineHeight) / 2, textColor);
		}
		graphics.disableScissor();

		if (bounds.maxScroll() > 0) {
			int trackX = bounds.x() + bounds.width() - 6;
			int totalH = this.options.size() * ROW_HEIGHT;
			SlateTheme.drawScrollbar(graphics, trackX, innerY, innerH, this.scrollOffset, bounds.maxScroll(), (double) innerH / totalH);
		}
	}

	public boolean handleMenuMouseClicked(MouseButtonEvent event, int screenHeight) {
		if (!this.open) {
			return false;
		}
		if (isMouseOver(event.x(), event.y())) {
			playButtonClickSound(Minecraft.getInstance().getSoundManager());
			close();
			return true;
		}
		MenuBounds bounds = computeMenuBounds(screenHeight);
		if (!bounds.contains(event.x(), event.y())) {
			close();
			return true;
		}
		if (bounds.maxScroll() > 0 && event.x() >= bounds.x() + bounds.width() - 8) {
			this.draggingScrollbar = true;
			scrollToMouseY(event.y(), bounds);
			return true;
		}
		int relY = (int) (event.y() - (bounds.y() + MENU_PAD) + this.scrollOffset);
		int index = relY / ROW_HEIGHT;
		if (relY >= 0 && index >= 0 && index < this.options.size()) {
			T chosen = this.options.get(index);
			setSelected(chosen);
			close();
			playButtonClickSound(Minecraft.getInstance().getSoundManager());
			this.onSelect.accept(chosen);
		} else {
			close();
		}
		return true;
	}

	public boolean handleMenuMouseDragged(MouseButtonEvent event, int screenHeight) {
		if (!this.open) {
			return false;
		}
		if (this.draggingScrollbar) {
			MenuBounds bounds = computeMenuBounds(screenHeight);
			scrollToMouseY(event.y(), bounds);
		}
		return true;
	}

	public boolean handleMenuMouseReleased() {
		if (!this.open) {
			return false;
		}
		this.draggingScrollbar = false;
		return true;
	}

	public boolean handleMenuMouseScrolled(double mouseX, double mouseY, double scrollY, int screenHeight) {
		if (!this.open) {
			return false;
		}
		MenuBounds bounds = computeMenuBounds(screenHeight);
		if (bounds.contains(mouseX, mouseY) && bounds.maxScroll() > 0) {
			this.scrollOffset -= scrollY * ROW_HEIGHT * 1.5;
			clampScroll(bounds.maxScroll());
		}
		return true;
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, getMessage());
	}

	private MenuBounds computeMenuBounds(int screenHeight) {
		int totalContentH = this.options.size() * ROW_HEIGHT;
		int desiredH = totalContentH + MENU_PAD * 2;
		int availBelow = Math.max(0, screenHeight - (getY() + getHeight()) - 6);
		int availAbove = Math.max(0, getY() - 6);
		int minComfortH = Math.min(desiredH, ROW_HEIGHT * 4 + MENU_PAD * 2);

		int menuH;
		int menuY;
		if (availBelow >= minComfortH || availBelow >= availAbove) {
			menuH = Math.min(desiredH, Math.max(ROW_HEIGHT + MENU_PAD * 2, availBelow));
			menuY = getY() + getHeight() + 2;
		} else {
			menuH = Math.min(desiredH, Math.max(ROW_HEIGHT + MENU_PAD * 2, availAbove));
			menuY = Math.max(4, getY() - menuH - 2);
		}

		int innerH = Math.max(ROW_HEIGHT, menuH - MENU_PAD * 2);
		int maxScroll = Math.max(0, totalContentH - innerH);
		int innerW = Math.max(12, getWidth() - (maxScroll > 0 ? 10 : MENU_PAD * 2));
		return new MenuBounds(getX(), menuY, getWidth(), menuH, innerW, innerH, maxScroll);
	}

	private void ensureSelectedVisible(int approxMenuInnerH) {
		int idx = this.options.indexOf(this.selected);
		if (idx < 0) {
			this.scrollOffset = 0.0;
			return;
		}
		int itemTop = idx * ROW_HEIGHT;
		if (itemTop < this.scrollOffset) {
			this.scrollOffset = itemTop;
		} else if (itemTop + ROW_HEIGHT > this.scrollOffset + approxMenuInnerH) {
			this.scrollOffset = Math.max(0, itemTop + ROW_HEIGHT - approxMenuInnerH);
		}
	}

	private void clampScroll(int maxScroll) {
		this.scrollOffset = Math.max(0.0, Math.min(maxScroll, this.scrollOffset));
	}

	private void scrollToMouseY(double mouseY, MenuBounds bounds) {
		double ratio = Math.max(0.0, Math.min(1.0, (mouseY - (bounds.y() + MENU_PAD)) / Math.max(1, bounds.innerH())));
		this.scrollOffset = ratio * bounds.maxScroll();
		clampScroll(bounds.maxScroll());
	}
}
