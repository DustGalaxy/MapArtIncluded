package com.midnull.mapartingame.client.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.material.MapColor;

/**
 * Main in-game UI screen for configuring map art settings and exporting .litematic files.
 */
public class MapArtEditorScreen extends Screen {
	private static final int PANEL_WIDTH = 360;
	private static final int PANEL_HEIGHT = 220;
	private static final int PREVIEW_SIZE = 128;

	private final Screen parent;
	private boolean staircaseMode = true;
	private Component statusMessage = Component.translatable("screen.mapart_in_game.editor.status_ready");

	public MapArtEditorScreen(Screen parent) {
		super(Component.translatable("screen.mapart_in_game.editor.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int panelLeft = (this.width - PANEL_WIDTH) / 2;
		int panelTop = (this.height - PANEL_HEIGHT) / 2;
		int controlsX = panelLeft + 16;
		int buttonWidth = 176;

		this.addRenderableWidget(Button.builder(
				getModeLabel(),
				button -> {
					this.staircaseMode = !this.staircaseMode;
					button.setMessage(getModeLabel());
				})
			.bounds(controlsX, panelTop + 44, buttonWidth, Button.DEFAULT_HEIGHT)
			.build());

		this.addRenderableWidget(Button.builder(
				Component.translatable("screen.mapart_in_game.editor.export_litematic"),
				button -> this.statusMessage = Component.translatable("screen.mapart_in_game.editor.status_wip"))
			.bounds(controlsX, panelTop + 72, buttonWidth, Button.DEFAULT_HEIGHT)
			.build());

		this.addRenderableWidget(Button.builder(
				CommonComponents.GUI_DONE,
				button -> this.onClose())
			.bounds((this.width - Button.DEFAULT_WIDTH) / 2, panelTop + PANEL_HEIGHT - 30, Button.DEFAULT_WIDTH, Button.DEFAULT_HEIGHT)
			.build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		int panelLeft = (this.width - PANEL_WIDTH) / 2;
		int panelTop = (this.height - PANEL_HEIGHT) / 2;

		// Semi-transparent dark card background with border
		graphics.fill(panelLeft, panelTop, panelLeft + PANEL_WIDTH, panelTop + PANEL_HEIGHT, 0xCC14161D);
		graphics.outline(panelLeft, panelTop, PANEL_WIDTH, PANEL_HEIGHT, 0xFF4B5568);

		graphics.centeredText(this.font, this.title, this.width / 2, panelTop + 14, 0xFFFFFFFF);
		graphics.text(this.font, this.statusMessage, panelLeft + 16, panelTop + 106, 0xFFB8C2D1);

		renderPalettePreview(graphics, panelLeft + PANEL_WIDTH - PREVIEW_SIZE - 16, panelTop + 44);

		super.extractRenderState(graphics, mouseX, mouseY, delta);
	}

	private void renderPalettePreview(GuiGraphicsExtractor graphics, int x, int y) {
		graphics.outline(x - 1, y - 1, PREVIEW_SIZE + 2, PREVIEW_SIZE + 2, 0xFF4B5568);

		// Render a 8x8 swatch grid from Minecraft's real MapColor registry as a live palette preview.
		int cols = 8;
		int cellSize = PREVIEW_SIZE / cols;
		MapColor.Brightness brightness = this.staircaseMode
			? MapColor.Brightness.HIGH
			: MapColor.Brightness.NORMAL;

		for (int i = 0; i < 64; i++) {
			int col = i % cols;
			int row = i / cols;
			int cx = x + col * cellSize;
			int cy = y + row * cellSize;

			MapColor mapColor = i > 0 ? MapColor.byId(i) : MapColor.NONE;
			int argb = (mapColor != null && mapColor != MapColor.NONE)
				? mapColor.calculateARGBColor(brightness)
				: 0xFF1F232E;

			graphics.fill(cx, cy, cx + cellSize, cy + cellSize, argb);
		}
	}

	private Component getModeLabel() {
		String key = this.staircaseMode
			? "screen.mapart_in_game.editor.mode_staircase"
			: "screen.mapart_in_game.editor.mode_flat";
		return Component.translatable(key);
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void onClose() {
		this.minecraft.setScreenAndShow(this.parent);
	}
}
