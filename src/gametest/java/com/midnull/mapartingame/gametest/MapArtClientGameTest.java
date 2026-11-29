package com.midnull.mapartingame.gametest;

import com.midnull.mapartingame.MapArtInGameMod;
import com.midnull.mapartingame.client.MapArtInGameClient;
import com.midnull.mapartingame.client.ui.EditorSessionState.EditTool;
import com.midnull.mapartingame.client.ui.EditorSessionState.ProcessTab;
import com.midnull.mapartingame.client.ui.MapArtEditorScreen;
import com.midnull.mapartingame.config.UiTheme;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.TestInput;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/**
 * Automated in-game Fabric Client GameTest that verifies the MapArtEditorScreen
 * across all 5 steps, themes, dropdown swatches, pixel-art UI icons, and captures
 * HD 1280x720 showcase screenshots for documentation and Modrinth gallery.
 */
@SuppressWarnings("UnstableApiUsage")
public final class MapArtClientGameTest implements FabricClientGameTest {
	private static final int SAMPLE_SIZE = 512;

	@Override
	public void runTest(ClientGameTestContext context) {
		try (TestSingleplayerContext singleplayer = context.worldBuilder().create()) {
			singleplayer.getConnection().waitForChunksRender();

			// Resize test window to 1280x720 @ GUI scale 2 (640x360 logical) for crisp HD UI capture
			context.runOnClient(mc -> {
				mc.getWindow().setWindowed(1280, 720);
				mc.options.guiScale().set(2);
				mc.resizeGui();
			});
			context.waitTicks(4);

			Path sunsetPath = context.computeOnClient(mc -> {
				Path inputDir = mc.gameDirectory.toPath().resolve(MapArtInGameMod.MOD_ID).resolve("input");
				try {
					Files.createDirectories(inputDir);
					Path sunset = inputDir.resolve("sunset_mountains.png");
					writeSunsetMountainsSample(sunset);
					writeEmeraldIslandSample(inputDir.resolve("emerald_island.png"));
					copyModIconSample(inputDir.resolve("map_art_included_icon.png"));
					return sunset;
				} catch (IOException ex) {
					throw new UncheckedIOException("Failed to prepare showcase input images", ex);
				}
			});

			context.runOnClient(mc -> {
				MapArtInGameClient.applyAndSaveTheme(UiTheme.DARK_SLATE);
				MapArtEditorScreen screen = new MapArtEditorScreen(null);
				mc.setScreenAndShow(screen);
				screen.loadImageFile(sunsetPath);
				screen.controller().setMapGrid(2, 2);
				screen.syncTextures();
				screen.rebuildWidgets();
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

			// 1. Step 1 Gallery on Dark Slate
			neutralCursor(input, guiScale);
			context.waitTicks(2);
			context.takeScreenshot("01-gallery-dark-slate");

			// 2. Step 2 Size & Crop on Dark Slate
			clickGui(input, guiScale, stepCenterX(barX, tabW, 1), barY + 11);
			neutralCursor(input, guiScale);
			context.waitTicks(2);
			context.takeScreenshot("02-size-and-crop");

			// 3. Step 3 Palette on Light Paper (index 2)
			selectThemeViaDropdown(context, input, guiScale, themeCenterX, themeCenterY, themeY, 2);
			clickGui(input, guiScale, stepCenterX(barX, tabW, 2), barY + 11);
			neutralCursor(input, guiScale);
			context.waitTicks(2);
			context.takeScreenshot("03-palette-light-paper");

			// 4. Step 4 Process -> Adjust with Before/After split on Dark Slate (index 0)
			selectThemeViaDropdown(context, input, guiScale, themeCenterX, themeCenterY, themeY, 0);
			clickGui(input, guiScale, stepCenterX(barX, tabW, 3), barY + 11);
			context.waitTicks(2);
			context.runOnClient(mc -> {
				if (mc.gui.screen() instanceof MapArtEditorScreen screen) {
					screen.session().processTab = ProcessTab.ADJUST;
					screen.session().compareBeforeAfter = true;
					screen.session().compareSplitRatio = 0.5;
					screen.rebuildWidgets();
				}
			});
			neutralCursor(input, guiScale);
			context.waitTicks(2);
			context.takeScreenshot("04-process-before-after");

			// 5. Step 4 Pixel Edit on Classic MC (index 4)
			selectThemeViaDropdown(context, input, guiScale, themeCenterX, themeCenterY, themeY, 4);
			clickGui(input, guiScale, innerX + subTabW + 4 + subTabW / 2, innerY + 9);
			context.waitTicks(2);
			context.runOnClient(mc -> {
				if (mc.gui.screen() instanceof MapArtEditorScreen screen) {
					screen.session().compareBeforeAfter = false;
					screen.session().activeTool = EditTool.BRUSH;
					screen.session().brushRadius = 1;
					screen.session().previewZoom = 2.0;
					screen.rebuildWidgets();
				}
			});
			neutralCursor(input, guiScale);
			context.waitTicks(2);
			context.takeScreenshot("05-pixel-edit-classic-mc");

			// 6. Step 5 Export & Materials on Dark Slate (index 0)
			selectThemeViaDropdown(context, input, guiScale, themeCenterX, themeCenterY, themeY, 0);
			clickGui(input, guiScale, stepCenterX(barX, tabW, 4), barY + 11);
			neutralCursor(input, guiScale);
			context.waitTicks(2);
			context.takeScreenshot("06-export-materials-zip");

			// 7. Theme Dropdown showcase with all 7 swatches visible
			clickGui(input, guiScale, themeCenterX, themeCenterY);
			neutralCursor(input, guiScale);
			context.waitTicks(2);
			context.takeScreenshot("07-ui-themes-dropdown");

			// Clean exit: reset session & close dropdown/screen
			context.runOnClient(mc -> {
				MapArtInGameClient.applyAndSaveTheme(UiTheme.DARK_SLATE);
				if (mc.gui.screen() instanceof MapArtEditorScreen screen) {
					screen.controller().resetSession();
				}
			});
			input.pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(2);
			input.pressKey(InputConstants.KEY_ESCAPE);
			context.waitTicks(2);
		}
	}

	private static void selectThemeViaDropdown(
		ClientGameTestContext context,
		TestInput input,
		int guiScale,
		int themeCenterX,
		int themeCenterY,
		int themeY,
		int index
	) {
		clickGui(input, guiScale, themeCenterX, themeCenterY);
		context.waitTicks(2);
		// Menu opens at themeY + 16 + 2, with MENU_PAD = 2 and ROW_HEIGHT = 16
		int rowCenterY = themeY + 20 + index * 16 + 8;
		clickGui(input, guiScale, themeCenterX, rowCenterY);
		context.waitTicks(2);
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

	private static void writeSunsetMountainsSample(Path output) throws IOException {
		try (NativeImage img = new NativeImage(SAMPLE_SIZE, SAMPLE_SIZE, false)) {
			double sunCx = 0.62 * SAMPLE_SIZE;
			double sunCy = 0.34 * SAMPLE_SIZE;
			double sunR = 0.115 * SAMPLE_SIZE;
			int waterStartY = (int) (SAMPLE_SIZE * 0.72);

			for (int y = 0; y < SAMPLE_SIZE; y++) {
				double ny = (double) y / (SAMPLE_SIZE - 1);
				for (int x = 0; x < SAMPLE_SIZE; x++) {
					double nx = (double) x / (SAMPLE_SIZE - 1);

					int argb;
					if (y < waterStartY) {
						// Twilight gradient sky: deep indigo -> magenta -> warm sunset gold
						double skyT = ny / 0.72;
						int skyR = (int) lerp3(36, 178, 250, skyT);
						int skyG = (int) lerp3(28, 66, 174, skyT);
						int skyB = (int) lerp3(92, 128, 72, skyT);

						// Glowing sun disc + warm halo
						double dx = x - sunCx;
						double dy = y - sunCy;
						double dist = Math.sqrt(dx * dx + dy * dy);
						if (dist <= sunR) {
							double edge = Math.max(0.0, 1.0 - (dist / sunR) * 0.25);
							skyR = clamp255((int) (255 * edge));
							skyG = clamp255((int) (238 * edge));
							skyB = clamp255((int) (135 * edge));
						} else if (dist < sunR * 2.4) {
							double glow = Math.pow(1.0 - (dist - sunR) / (sunR * 1.4), 2.0) * 0.48;
							skyR = clamp255((int) (skyR + (255 - skyR) * glow));
							skyG = clamp255((int) (skyG + (210 - skyG) * glow));
							skyB = clamp255((int) (skyB + (110 - skyB) * glow));
						}

						// Three layered mountain ridges
						double ridgeFar = 0.48 - 0.13 * Math.sin(nx * 4.7 + 0.5) - 0.06 * Math.cos(nx * 11.3);
						double ridgeMid = 0.56 - 0.11 * Math.sin(nx * 6.2 + 2.1) - 0.05 * Math.sin(nx * 14.0);
						double ridgeNear = 0.65 - 0.08 * Math.cos(nx * 5.3 + 0.4) - 0.025 * Math.abs(Math.sin(nx * 36.0));

						if (ny >= ridgeNear) {
							argb = 0xFF1A1426;
						} else if (ny >= ridgeMid) {
							argb = 0xFF3E264C;
						} else if (ny >= ridgeFar) {
							argb = 0xFF703B68;
						} else {
							argb = rgb(skyR, skyG, skyB);
						}
					} else {
						// Reflective twilight lake with sun shimmer
						double lakeT = (ny - 0.72) / 0.28;
						int waterR = (int) lerp(72, 24, lakeT);
						int waterG = (int) lerp(54, 42, lakeT);
						int waterB = (int) lerp(112, 92, lakeT);

						double ripple = Math.sin(y * 0.45 + nx * 16.0) * 14.0;
						double shimmerDist = Math.abs((x + ripple) - sunCx);
						double shimmerWidth = sunR * (0.9 + lakeT * 1.1);
						if (shimmerDist < shimmerWidth && ((y / 3 + x / 7) % 3 != 0)) {
							double s = (1.0 - shimmerDist / shimmerWidth) * (0.85 - lakeT * 0.4);
							waterR = clamp255((int) (waterR + (255 - waterR) * s));
							waterG = clamp255((int) (waterG + (196 - waterG) * s));
							waterB = clamp255((int) (waterB + (96 - waterB) * s));
						}
						argb = rgb(waterR, waterG, waterB);
					}
					img.setPixel(x, y, argb);
				}
			}
			img.writeToFile(output);
		}
	}

	private static void writeEmeraldIslandSample(Path output) throws IOException {
		try (NativeImage img = new NativeImage(SAMPLE_SIZE, SAMPLE_SIZE, false)) {
			for (int y = 0; y < SAMPLE_SIZE; y++) {
				double ny = (double) y / (SAMPLE_SIZE - 1);
				for (int x = 0; x < SAMPLE_SIZE; x++) {
					double nx = (double) x / (SAMPLE_SIZE - 1);

					// Sky to ocean backdrop
					int argb;
					if (ny < 0.74) {
						double skyT = ny / 0.74;
						int r = (int) lerp(82, 168, skyT);
						int g = (int) lerp(168, 226, skyT);
						int b = (int) lerp(245, 255, skyT);
						// Soft clouds
						double cloud = Math.sin(nx * 9.0 + 0.6) * Math.cos(ny * 14.0);
						if (ny > 0.14 && ny < 0.38 && cloud > 0.35) {
							double blend = Math.min(1.0, (cloud - 0.35) * 2.2);
							r = clamp255((int) lerp(r, 250, blend));
							g = clamp255((int) lerp(g, 252, blend));
							b = clamp255((int) lerp(b, 255, blend));
						}
						argb = rgb(r, g, b);
					} else {
						double seaT = (ny - 0.74) / 0.26;
						int r = (int) lerp(26, 14, seaT);
						int g = (int) lerp(118, 68, seaT);
						int b = (int) lerp(196, 148, seaT);
						argb = rgb(r, g, b);
					}

					// Floating emerald grassy island
					double dx = (nx - 0.5) / 0.30;
					double topProfile = 0.42 - 0.03 * Math.cos(nx * 14.0);
					double bottomDepth = 0.22 * Math.max(0.0, 1.0 - dx * dx);
					if (Math.abs(dx) <= 1.0 && ny >= topProfile && ny <= 0.44 + bottomDepth) {
						if (ny < topProfile + 0.045) {
							// Bright emerald grass top
							argb = ((x / 8 + y / 8) % 2 == 0) ? 0xFF42B854 : 0xFF339E47;
						} else if (Math.abs(nx - 0.56) < 0.035) {
							// Waterfall cascading down island rock
							argb = ((y / 6) % 2 == 0) ? 0xFF56CCF2 : 0xFF2F80ED;
						} else {
							// Stone & earth underside
							argb = (ny < topProfile + 0.085) ? 0xFF7B5438 : 0xFF6B7280;
						}
					}

					// Beacon tower silhouette on the island
					if (nx >= 0.43 && nx <= 0.49 && ny >= 0.27 && ny <= 0.42) {
						argb = (ny < 0.31) ? 0xFF38BDF8 : 0xFFCBD5E1;
					} else if (Math.abs(nx - 0.46) < 0.012 && ny < 0.27) {
						argb = 0xFF7DD3FC;
					}

					img.setPixel(x, y, argb);
				}
			}
			img.writeToFile(output);
		}
	}

	private static void copyModIconSample(Path output) throws IOException {
		try (InputStream in = MapArtClientGameTest.class.getResourceAsStream("/assets/" + MapArtInGameMod.MOD_ID + "/icon.png")) {
			if (in != null) {
				Files.copy(in, output, StandardCopyOption.REPLACE_EXISTING);
			}
		}
	}

	private static double lerp(double a, double b, double t) {
		return a + (b - a) * Math.max(0.0, Math.min(1.0, t));
	}

	private static double lerp3(double a, double b, double c, double t) {
		double clamped = Math.max(0.0, Math.min(1.0, t));
		return clamped < 0.5 ? lerp(a, b, clamped * 2.0) : lerp(b, c, (clamped - 0.5) * 2.0);
	}

	private static int clamp255(int v) {
		return Math.max(0, Math.min(255, v));
	}

	private static int rgb(int r, int g, int b) {
		return 0xFF000000 | (clamp255(r) << 16) | (clamp255(g) << 8) | clamp255(b);
	}
}
