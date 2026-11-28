package com.midnull.mapartingame.gametest;

import com.midnull.mapartingame.client.MapArtInGameClient;
import com.midnull.mapartingame.client.ui.MapArtEditorScreen;
import com.midnull.mapartingame.config.UiTheme;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Automated in-game Fabric Client GameTest that verifies the MapArtEditorScreen
 * across multiple themes, step tabs, dropdown swatches, and pixel-art UI icons.
 */
@SuppressWarnings("UnstableApiUsage")
public final class MapArtClientGameTest implements FabricClientGameTest {
	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			singleplayer.getConnection().waitForChunksRender();

			context.runOnClient(mc -> {
				MapArtInGameClient.applyAndSaveTheme(UiTheme.DARK_SLATE);
				mc.setScreenAndShow(new MapArtEditorScreen(null));
			});

			context.waitForScreen(MapArtEditorScreen.class);
			context.waitTicks(4);

			int guiScale = context.computeOnClient(mc -> mc.getWindow().getGuiScale());
			int[] screenDims = context.computeOnClient(mc -> {
				MapArtEditorScreen screen = (MapArtEditorScreen) mc.gui.screen();
				return new int[] {screen.width, screen.height};
			});

			int width = screenDims[0];
			int height = screenDims[1];
			int panelWidth = Math.max(Math.min(width - 12, 460), Math.min(820, (int) Math.round(width * 0.90)));
			int panelHeight = Math.max(Math.min(height - 12, 240), Math.min(500, (int) Math.round(height * 0.90)));
			int panelLeft = (width - panelWidth) / 2;
			int panelTop = (height - panelHeight) / 2;

			int closeX = panelLeft + panelWidth - 12 - 20;
			int themeX = closeX - 4 - 136;
			int themeY = panelTop + 6;
			int themeCenterX = themeX + 68;
			int themeCenterY = themeY + 8;

			int barX = panelLeft + 12;
			int barY = panelTop + 26;
			int barW = panelWidth - 24;
			int tabW = Math.max(24, (barW - 16) / 5);

			int bodyTop = panelTop + 54;
			int bodyW = panelWidth - 24;
			int leftColX = panelLeft + 12;
			int leftColW = Math.max(195, (int) Math.round(bodyW * 0.48));
			int innerX = leftColX + 8;
			int innerY = bodyTop + 24;
			int innerW = leftColW - 16;
			int subTabW = (innerW - 4) / 2;

			TestInput input = context.getInput();
			neutralCursor(input, guiScale);
			context.waitTicks(2);
			context.takeScreenshot("01-mapart-dark-slate-gallery");

			// 1. Open Theme dropdown to verify PALETTE_THEME icon and theme swatches
			clickGui(input, guiScale, themeCenterX, themeCenterY);
			neutralCursor(input, guiScale);
			context.waitTicks(2);
			context.takeScreenshot("02-mapart-theme-dropdown");

			// 2. Select CLASSIC_MC (index 4), navigate to Step 4 Process -> Pixel Edit tab
			clickGui(input, guiScale, themeCenterX, themeY + 16 + 4 + 4 * 16 + 8);
			context.waitTicks(2);
			clickGui(input, guiScale, stepCenterX(barX, tabW, 3), barY + 11);
			context.waitTicks(2);
			clickGui(input, guiScale, innerX + subTabW + 4 + subTabW / 2, innerY + 9);
			neutralCursor(input, guiScale);
			context.waitTicks(2);
			context.takeScreenshot("03-mapart-classic-mc-process");

			// 3. Switch to LIGHT_PAPER (index 2), navigate to Step 3 Palette
			clickGui(input, guiScale, themeCenterX, themeCenterY);
			context.waitTicks(2);
			clickGui(input, guiScale, themeCenterX, themeY + 16 + 4 + 2 * 16 + 8);
			context.waitTicks(2);
			clickGui(input, guiScale, stepCenterX(barX, tabW, 2), barY + 11);
			neutralCursor(input, guiScale);
			context.waitTicks(2);
			context.takeScreenshot("04-mapart-light-paper-palette");

			// 4. Switch back to DARK_SLATE (index 0) and navigate to Step 5 Export
			clickGui(input, guiScale, themeCenterX, themeCenterY);
			context.waitTicks(2);
			clickGui(input, guiScale, themeCenterX, themeY + 16 + 4 + 8);
			context.waitTicks(2);
			clickGui(input, guiScale, stepCenterX(barX, tabW, 4), barY + 11);
			neutralCursor(input, guiScale);
			context.waitTicks(2);
			context.takeScreenshot("05-mapart-dark-slate-export");

			input.pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(2);
		}
	}

	private static int stepCenterX(int barX, int tabW, int index) {
		return barX + index * (tabW + 4) + tabW / 2;
	}

	private static void neutralCursor(TestInput input, int guiScale) {
		input.setCursorPos(10.0 * guiScale, 10.0 * guiScale);
	}

	private static void clickGui(TestInput input, int guiScale, double guiX, double guiY) {
		input.setCursorPos(guiX * guiScale, guiY * guiScale);
		input.pressMouse(InputConstants.MOUSE_BUTTON_LEFT);
	}
}
