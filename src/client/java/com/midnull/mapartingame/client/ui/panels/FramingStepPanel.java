package com.midnull.mapartingame.client.ui.panels;

import com.midnull.mapartingame.client.ui.EditorSessionState;
import com.midnull.mapartingame.client.ui.slate.SlateButton;
import com.midnull.mapartingame.client.ui.slate.SlateDropdown;
import com.midnull.mapartingame.client.ui.slate.SlateIcon;
import com.midnull.mapartingame.client.ui.slate.SlateSlider;
import com.midnull.mapartingame.convert.BackgroundFill;
import com.midnull.mapartingame.convert.ScaleMode;
import java.util.Arrays;
import java.util.Locale;
import net.minecraft.network.chat.Component;

/**
 * Step 2 panel: map grid size, scaling, background fill, auto-trim, and framing crop/zoom.
 */
public final class FramingStepPanel implements EditorStepPanel {
	private SlateSlider zoomSlider;

	@Override
	public void buildWidgets(EditorPanelHost host, int leftColX, int leftColY, int leftColW, int leftColH) {
		this.zoomSlider = null;
		EditorSessionState session = host.session();
		int x = leftColX + 8;
		int y = leftColY + 24;
		int w = leftColW - 16;
		int halfW = (w - 4) / 2;

		int pairBtnW = 20;
		int labelW = halfW - pairBtnW * 2 - 4;
		host.addWidget(new SlateButton(x, y, pairBtnW, 18, Component.empty(), b -> {
			host.controller().setMapGrid(session.mapsWide - 1, session.mapsHigh);
			host.syncTextures();
			host.rebuildWidgets();
		}).withUiIcon(SlateIcon.MINUS));
		host.addWidget(new SlateButton(x + pairBtnW + 2, y, labelW, 18, Component.translatable("screen.map_art_included.editor.maps_wide", session.mapsWide), b -> {}));
		host.addWidget(new SlateButton(x + pairBtnW + labelW + 4, y, pairBtnW, 18, Component.empty(), b -> {
			host.controller().setMapGrid(session.mapsWide + 1, session.mapsHigh);
			host.syncTextures();
			host.rebuildWidgets();
		}).withUiIcon(SlateIcon.PLUS));

		int hx = x + halfW + 4;
		int hLabelW = (w - halfW - 4) - pairBtnW * 2 - 4;
		host.addWidget(new SlateButton(hx, y, pairBtnW, 18, Component.empty(), b -> {
			host.controller().setMapGrid(session.mapsWide, session.mapsHigh - 1);
			host.syncTextures();
			host.rebuildWidgets();
		}).withUiIcon(SlateIcon.MINUS));
		host.addWidget(new SlateButton(hx + pairBtnW + 2, y, hLabelW, 18, Component.translatable("screen.map_art_included.editor.maps_high", session.mapsHigh), b -> {}));
		host.addWidget(new SlateButton(hx + pairBtnW + hLabelW + 4, y, pairBtnW, 18, Component.empty(), b -> {
			host.controller().setMapGrid(session.mapsWide, session.mapsHigh + 1);
			host.syncTextures();
			host.rebuildWidgets();
		}).withUiIcon(SlateIcon.PLUS));

		int presetW = (w - 12) / 4;
		int[][] presets = { {1, 1}, {2, 2}, {3, 2}, {4, 4} };
		for (int i = 0; i < presets.length; i++) {
			int pw = presets[i][0];
			int ph = presets[i][1];
			boolean active = session.mapsWide == pw && session.mapsHigh == ph;
			host.addWidget(new SlateButton(
				x + i * (presetW + 4),
				y + 22,
				presetW,
				18,
				Component.literal(pw + "x" + ph),
				b -> {
					host.controller().setMapGrid(pw, ph);
					host.syncTextures();
					host.rebuildWidgets();
				}
			).withSelected(active));
		}

		host.addWidget(new SlateDropdown<>(
			x,
			y + 44,
			halfW,
			18,
			Arrays.asList(ScaleMode.values()),
			session.scaleMode,
			mode -> Component.translatable("screen.map_art_included.editor.scale_button", Component.translatable(mode.getTranslationKey())),
			mode -> Component.translatable(mode.getTranslationKey()),
			mode -> {
				session.scaleMode = mode;
				host.controller().rebuildConversion();
				host.syncTextures();
			},
			host::toggleDropdown
		));

		host.addWidget(new SlateDropdown<>(
			x + halfW + 4,
			y + 44,
			w - halfW - 4,
			18,
			Arrays.asList(BackgroundFill.values()),
			session.backgroundFill,
			bg -> Component.translatable("screen.map_art_included.editor.background_button", Component.translatable(bg.getTranslationKey())),
			bg -> Component.translatable(bg.getTranslationKey()),
			bg -> {
				session.backgroundFill = bg;
				host.controller().rebuildConversion();
				host.syncTextures();
			},
			host::toggleDropdown
		));

		host.addWidget(new SlateButton(
			x,
			y + 66,
			halfW,
			18,
			autoTrimLabel(session),
			button -> {
				session.autoTrim = !session.autoTrim;
				button.setSelected(session.autoTrim);
				button.setMessage(autoTrimLabel(session));
				host.controller().rebuildConversion();
				host.syncTextures();
			}
		).withSelected(session.autoTrim));

		host.addWidget(new SlateButton(
			x + halfW + 4,
			y + 66,
			w - halfW - 4,
			18,
			Component.translatable("screen.map_art_included.editor.reset_crop"),
			button -> {
				session.zoom = 1.0;
				session.panX = 0.0;
				session.panY = 0.0;
				if (this.zoomSlider != null) {
					this.zoomSlider.setValue(1.0, false);
				}
				host.controller().rebuildConversion();
				host.syncTextures();
			}
		).withUiIcon(SlateIcon.RESET));

		this.zoomSlider = new SlateSlider(
			x,
			y + 88,
			w,
			24,
			Component.translatable("screen.map_art_included.editor.zoom"),
			1.0,
			8.0,
			0.1,
			session.zoom,
			val -> Component.literal(String.format(Locale.ROOT, "%.1fx", val)),
			val -> {
				session.zoom = val;
				host.controller().rebuildConversion();
				host.syncTextures();
			}
		);
		host.addWidget(this.zoomSlider);
	}

	public void syncZoomSlider(double zoom) {
		if (this.zoomSlider != null) {
			this.zoomSlider.setValue(zoom, false);
		}
	}

	private static Component autoTrimLabel(EditorSessionState session) {
		return Component.translatable(
			session.autoTrim
				? "screen.map_art_included.editor.autotrim_on"
				: "screen.map_art_included.editor.autotrim_off"
		);
	}
}
