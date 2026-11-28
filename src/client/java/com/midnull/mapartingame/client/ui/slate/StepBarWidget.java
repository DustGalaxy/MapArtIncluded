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
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Clickable 5-step navigation header for the Modern Dark Slate MapArt Editor.
 */
public final class StepBarWidget extends AbstractWidget {
	private final Consumer<EditorStep> onSelectStep;
	private EditorStep currentStep;

	public StepBarWidget(int x, int y, int width, int height, EditorStep initialStep, Consumer<EditorStep> onSelectStep) {
		super(x, y, width, height, Component.empty());
		this.currentStep = Objects.requireNonNull(initialStep, "initialStep");
		this.onSelectStep = Objects.requireNonNull(onSelectStep, "onSelectStep");
	}

	public void setCurrentStep(EditorStep step) {
		this.currentStep = Objects.requireNonNull(step, "step");
	}

	@Override
	public void onClick(MouseButtonEvent event, boolean doubleClick) {
		if (!this.active || !this.visible) {
			return;
		}
		EditorStep clicked = stepAt(event.x(), event.y());
		if (clicked != null && clicked != this.currentStep) {
			this.currentStep = clicked;
			this.onSelectStep.accept(clicked);
		}
	}

	@Override
	protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		EditorStep[] steps = EditorStep.values();
		int gap = 4;
		int tabW = Math.max(24, (getWidth() - gap * (steps.length - 1)) / steps.length);
		Font font = Minecraft.getInstance().font;
		EditorStep hoveredStep = stepAt(mouseX, mouseY);

		for (int i = 0; i < steps.length; i++) {
			EditorStep step = steps[i];
			int tabX = getX() + i * (tabW + gap);
			int w = (i == steps.length - 1) ? (getX() + getWidth() - tabX) : tabW;
			boolean activeTab = step == this.currentStep;
			boolean completed = step.index() < this.currentStep.index();
			boolean hovered = step == hoveredStep;

			int bg = activeTab
				? SlateTheme.SURFACE_ACTIVE
				: (hovered ? SlateTheme.SURFACE_HOVER : SlateTheme.SURFACE_BG);
			int border = activeTab
				? SlateTheme.ACCENT_CYAN
				: (hovered ? SlateTheme.BORDER_HOVER : SlateTheme.BORDER_SUBTLE);
			SlateTheme.drawCard(graphics, tabX, getY(), w, getHeight(), bg, border);

			if (activeTab) {
				graphics.fill(tabX + 1, getY() + getHeight() - 2, tabX + w - 1, getY() + getHeight(), SlateTheme.ACCENT_CYAN);
			}

			int badgeSize = Math.min(14, getHeight() - 6);
			int badgeX = tabX + 5;
			int badgeY = getY() + (getHeight() - badgeSize) / 2;
			int badgeBg = activeTab
				? SlateTheme.ACCENT_BLUE
				: (completed ? SlateTheme.SUCCESS : SlateTheme.INPUT_BG);
			graphics.fill(badgeX, badgeY, badgeX + badgeSize, badgeY + badgeSize, badgeBg);
			int iconColor = (activeTab || completed) ? SlateTheme.TEXT_ON_ACCENT : SlateTheme.TEXT_MUTED;
			iconForStep(step).drawCentered(graphics, badgeX, badgeY, badgeSize, badgeSize, iconColor);

			int titleX = badgeX + badgeSize + 4;
			int titleMaxW = Math.max(4, tabX + w - 4 - titleX);
			String title = SlateTheme.ellipsize(font, Component.translatable(step.translationKey()), titleMaxW);
			int textColor = activeTab ? SlateTheme.TEXT_PRIMARY : (hovered ? SlateTheme.TEXT_SECONDARY : SlateTheme.TEXT_MUTED);
			SlateTheme.drawText(graphics, font, title, titleX, getY() + (getHeight() - font.lineHeight) / 2, textColor);
		}

		if (hoveredStep != null) {
			setTooltip(Tooltip.create(Component.translatable(hoveredStep.translationKey())));
		} else {
			setTooltip(null);
		}
	}

	@Override
	protected void updateWidgetNarration(NarrationElementOutput output) {
		output.add(NarratedElementType.TITLE, Component.translatable(this.currentStep.translationKey()));
	}

	private EditorStep stepAt(double mouseX, double mouseY) {
		if (mouseY < getY() || mouseY > getY() + getHeight() || mouseX < getX() || mouseX > getX() + getWidth()) {
			return null;
		}
		EditorStep[] steps = EditorStep.values();
		int gap = 4;
		int tabW = Math.max(24, (getWidth() - gap * (steps.length - 1)) / steps.length);
		int index = (int) ((mouseX - getX()) / (tabW + gap));
		if (index < 0) {
			index = 0;
		} else if (index >= steps.length) {
			index = steps.length - 1;
		}
		return steps[index];
	}

	private static SlateIcon iconForStep(EditorStep step) {
		return switch (step) {
			case GALLERY -> SlateIcon.STEP_GALLERY;
			case FRAMING -> SlateIcon.STEP_FRAMING;
			case PALETTE -> SlateIcon.STEP_PALETTE;
			case PROCESS -> SlateIcon.STEP_PROCESS;
			case EXPORT -> SlateIcon.STEP_EXPORT;
		};
	}
}
