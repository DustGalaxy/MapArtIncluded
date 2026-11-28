package com.midnull.mapartingame.client.ui.slate;

import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Reusable scissored scrollable list widget with Modern Dark Slate scrollbar and custom item rendering.
 */
public final class SlateScrollList<T> extends AbstractWidget {
	@FunctionalInterface
	public interface ItemRenderer<T> {
		void render(GuiGraphicsExtractor graphics, T item, int index, int x, int y, int width, int height, boolean hovered, boolean selected);
	}

	private final int rowHeight;
	private final ItemRenderer<T> itemRenderer;
	private final BiConsumer<T, Integer> onSelect;
	private List<T> items = List.of();
	private int selectedIndex = -1;
	private double scrollOffset = 0.0;
	private boolean draggingScrollbar = false;

	public SlateScrollList(
		int x,
		int y,
		int width,
		int height,
		int rowHeight,
		Component title,
		ItemRenderer<T> itemRenderer,
		BiConsumer<T, Integer> onSelect
	) {
		super(x, y, width, height, title);
		if (rowHeight <= 0) {
			throw new IllegalArgumentException("rowHeight must be positive");
		}
		this.rowHeight = rowHeight;
		this.itemRenderer = Objects.requireNonNull(itemRenderer, "itemRenderer");
		this.onSelect = Objects.requireNonNull(onSelect, "onSelect");
	}

	public void setItems(List<T> items) {
		this.items = items == null ? List.of() : List.copyOf(items);
		clampScroll();
	}

	public List<T> items() {
		return this.items;
	}

	public void setSelectedIndex(int index) {
		this.selectedIndex = index;
	}

	public int selectedIndex() {
		return this.selectedIndex;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
		if (!this.visible || !isMouseOver(mouseX, mouseY)) {
			return false;
		}
		this.scrollOffset -= scrollY * Math.max(12.0, this.rowHeight * 0.75);
		clampScroll();
		return true;
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		if (!this.active || !this.visible) {
			return;
		}
		int scrollbarX = getX() + getWidth() - 6;
		if (maxScroll() > 0 && event.x() >= scrollbarX) {
			this.draggingScrollbar = true;
			scrollToMouseY(event.y());
			return;
		}

		int relY = (int) (event.y() - (getY() + 2) + this.scrollOffset);
		if (relY < 0) {
			return;
		}
		int index = relY / this.rowHeight;
		if (index >= 0 && index < this.items.size()) {
			this.selectedIndex = index;
			this.onSelect.accept(this.items.get(index), index);
		}
	}

	@Override
	protected void onDrag(MouseButtonEvent event, double dragX, double dragY) {
		if (this.draggingScrollbar && maxScroll() > 0) {
			scrollToMouseY(event.y());
		}
	}

	@Override
	public void onRelease(MouseButtonEvent event) {
		this.draggingScrollbar = false;
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		SlateTheme.drawCard(graphics, getX(), getY(), getWidth(), getHeight(), SlateTheme.INPUT_BG, SlateTheme.BORDER_SUBTLE);

		int innerX = getX() + 2;
		int innerY = getY() + 2;
		int maxScroll = maxScroll();
		int innerW = Math.max(10, getWidth() - (maxScroll > 0 ? 10 : 4));
		int innerH = Math.max(4, getHeight() - 4);

		if (this.items.isEmpty()) {
			String empty = SlateTheme.ellipsize(Minecraft.getInstance().font, Component.translatable("screen.map_art_included.list.empty"), innerW);
			SlateTheme.drawCenteredText(
				graphics,
				Minecraft.getInstance().font,
				empty,
				getX() + getWidth() / 2,
				getY() + (getHeight() - 8) / 2,
				SlateTheme.TEXT_MUTED
			);
			return;
		}

		graphics.enableScissor(innerX, innerY, innerX + innerW, innerY + innerH);
		int scrollInt = (int) Math.round(this.scrollOffset);
		int firstVisible = Math.max(0, scrollInt / this.rowHeight);
		int lastVisible = Math.min(this.items.size() - 1, (scrollInt + innerH) / this.rowHeight + 1);
		boolean mouseInContent = mouseX >= innerX && mouseX < innerX + innerW && mouseY >= innerY && mouseY < innerY + innerH;

		for (int i = firstVisible; i <= lastVisible; i++) {
			int rowY = innerY + i * this.rowHeight - scrollInt;
			boolean hovered = mouseInContent && mouseY >= rowY && mouseY < rowY + this.rowHeight;
			boolean selected = i == this.selectedIndex;
			this.itemRenderer.render(graphics, this.items.get(i), i, innerX, rowY, innerW, this.rowHeight - 2, hovered, selected);
		}
		graphics.disableScissor();

		if (maxScroll > 0) {
			int trackX = getX() + getWidth() - 6;
			int trackY = innerY;
			int trackH = innerH;
			graphics.fill(trackX, trackY, trackX + 4, trackY + trackH, SlateTheme.SURFACE_BG);

			double visibleRatio = Math.min(1.0, (double) innerH / totalContentHeight());
			int thumbH = Math.max(16, (int) Math.round(trackH * visibleRatio));
			int thumbY = trackY + (int) Math.round((this.scrollOffset / maxScroll) * (trackH - thumbH));
			graphics.fill(trackX, thumbY, trackX + 4, thumbY + thumbH, SlateTheme.ACCENT_BLUE);
		}
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, getMessage());
	}

	private int totalContentHeight() {
		return this.items.size() * this.rowHeight;
	}

	private int maxScroll() {
		int innerH = Math.max(4, getHeight() - 4);
		return Math.max(0, totalContentHeight() - innerH);
	}

	private void clampScroll() {
		this.scrollOffset = Math.max(0.0, Math.min(maxScroll(), this.scrollOffset));
	}

	private void scrollToMouseY(double mouseY) {
		int innerY = getY() + 2;
		int innerH = Math.max(1, getHeight() - 4);
		double ratio = Math.max(0.0, Math.min(1.0, (mouseY - innerY) / innerH));
		this.scrollOffset = ratio * maxScroll();
		clampScroll();
	}
}
