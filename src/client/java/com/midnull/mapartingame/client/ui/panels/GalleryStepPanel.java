package com.midnull.mapartingame.client.ui.panels;

import com.midnull.mapartingame.client.ui.EditorSessionState;
import com.midnull.mapartingame.client.ui.EditorSessionState.GalleryTab;
import com.midnull.mapartingame.client.ui.GalleryFileScanner.InputImageEntry;
import com.midnull.mapartingame.client.ui.GalleryFileScanner.SchematicFileEntry;
import com.midnull.mapartingame.client.ui.slate.SearchEditBox;
import com.midnull.mapartingame.client.ui.slate.SlateButton;
import com.midnull.mapartingame.client.ui.slate.SlateIcon;
import com.midnull.mapartingame.client.ui.slate.SlateScrollList;
import com.midnull.mapartingame.client.ui.slate.SlateTheme;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/**
 * Step 1 panel: image & litematic gallery browser with live search.
 */
public final class GalleryStepPanel implements EditorStepPanel {
	private List<InputImageEntry> cachedImages = List.of();
	private List<SchematicFileEntry> cachedSchematics = List.of();
	private SlateScrollList<InputImageEntry> imageListWidget;
	private SlateScrollList<SchematicFileEntry> schematicListWidget;

	@Override
	public void buildWidgets(EditorPanelHost host, int leftColX, int leftColY, int leftColW, int leftColH) {
		this.imageListWidget = null;
		this.schematicListWidget = null;
		EditorSessionState session = host.session();

		int x = leftColX + 8;
		int y = leftColY + 24;
		int w = leftColW - 16;
		int folderW = 68;
		int tabW = (w - folderW - 8) / 2;

		host.addWidget(new SlateButton(
			x,
			y,
			tabW,
			18,
			Component.translatable("screen.map_art_included.gallery.tab_images"),
			button -> {
				session.galleryTab = GalleryTab.IMAGES;
				host.rebuildWidgets();
			}
		).withSelected(session.galleryTab == GalleryTab.IMAGES)
			.withUiIcon(SlateIcon.STEP_GALLERY));

		host.addWidget(new SlateButton(
			x + tabW + 4,
			y,
			tabW,
			18,
			Component.translatable("screen.map_art_included.gallery.tab_schematics"),
			button -> {
				session.galleryTab = GalleryTab.SCHEMATICS;
				host.rebuildWidgets();
			}
		).withSelected(session.galleryTab == GalleryTab.SCHEMATICS));

		host.addWidget(new SlateButton(
			x + w - folderW,
			y,
			folderW,
			18,
			Component.translatable("screen.map_art_included.editor.open_folder"),
			button -> host.openActiveGalleryFolder()
		).withUiIcon(SlateIcon.FOLDER));

		SearchEditBox searchBox = new SearchEditBox(
			host.font(),
			x,
			y + 22,
			w,
			18,
			Component.translatable("screen.map_art_included.search_hint"),
			true
		);
		searchBox.setValue(session.gallerySearchQuery);
		searchBox.setResponder(query -> {
			session.gallerySearchQuery = query;
			refreshListItems(session);
		});
		host.addWidget(searchBox);

		int listY = y + 44;
		int listH = leftColY + leftColH - 34 - listY;

		if (listH >= 24) {
			if (session.galleryTab == GalleryTab.IMAGES) {
				this.cachedImages = host.scanner().scanImages(host.minecraft(), host.inputFolder());
				this.imageListWidget = new SlateScrollList<>(
					x,
					listY,
					w,
					listH,
					44,
					Component.empty(),
					(g, entry, idx, rx, ry, rw, rh, hovered, selected) ->
						renderImageEntry(host.font(), g, entry, rx, ry, rw, rh, hovered, selected),
					(entry, idx) -> host.loadImageFile(entry.path())
				);
				host.addWidget(this.imageListWidget);
			} else {
				this.cachedSchematics = host.scanner().scanSchematics(host.schematicsFolder());
				this.schematicListWidget = new SlateScrollList<>(
					x,
					listY,
					w,
					listH,
					36,
					Component.empty(),
					(g, entry, idx, rx, ry, rw, rh, hovered, selected) ->
						renderSchematicEntry(host.font(), g, entry, rx, ry, rw, rh, hovered, selected),
					(entry, idx) -> host.loadLitematicFile(entry.path())
				);
				host.addWidget(this.schematicListWidget);
			}
			refreshListItems(session);
		}
	}

	private void refreshListItems(EditorSessionState session) {
		String q = session.gallerySearchQuery == null
			? ""
			: session.gallerySearchQuery.trim().toLowerCase(Locale.ROOT);

		if (this.imageListWidget != null) {
			List<InputImageEntry> filtered = this.cachedImages.stream()
				.filter(e -> q.isEmpty() || e.fileName().toLowerCase(Locale.ROOT).contains(q))
				.toList();
			this.imageListWidget.setItems(filtered);
		}
		if (this.schematicListWidget != null) {
			List<SchematicFileEntry> filtered = this.cachedSchematics.stream()
				.filter(e -> q.isEmpty()
					|| e.fileName().toLowerCase(Locale.ROOT).contains(q)
					|| e.displayName().toLowerCase(Locale.ROOT).contains(q))
				.toList();
			this.schematicListWidget.setItems(filtered);
		}
	}

	private static void renderImageEntry(
		Font font,
		GuiGraphicsExtractor graphics,
		InputImageEntry entry,
		int x,
		int y,
		int w,
		int h,
		boolean hovered,
		boolean selected
	) {
		int bg = selected ? SlateTheme.SURFACE_ACTIVE : (hovered ? SlateTheme.SURFACE_HOVER : SlateTheme.SURFACE_BG);
		int border = selected ? SlateTheme.ACCENT_CYAN : (hovered ? SlateTheme.BORDER_HOVER : SlateTheme.BORDER_SUBTLE);
		SlateTheme.drawCard(graphics, x, y, w, h, bg, border);

		int thumbSize = Math.min(36, h - 6);
		int thumbX = x + 4;
		int thumbY = y + (h - thumbSize) / 2;
		graphics.blit(entry.thumbnailId(), thumbX, thumbY, thumbX + thumbSize, thumbY + thumbSize, 0.0F, 1.0F, 0.0F, 1.0F);
		graphics.outline(thumbX, thumbY, thumbSize, thumbSize, SlateTheme.BORDER_SUBTLE);

		int textX = thumbX + thumbSize + 6;
		int textW = Math.max(16, w - (textX - x) - 6);
		SlateTheme.drawText(graphics, font, SlateTheme.ellipsize(font, entry.fileName(), textW), textX, y + 6, SlateTheme.TEXT_PRIMARY);
		SlateTheme.drawText(graphics, font, entry.sourceWidth() + "x" + entry.sourceHeight() + " px", textX, y + 20, SlateTheme.TEXT_MUTED);
	}

	private static void renderSchematicEntry(
		Font font,
		GuiGraphicsExtractor graphics,
		SchematicFileEntry entry,
		int x,
		int y,
		int w,
		int h,
		boolean hovered,
		boolean selected
	) {
		int bg = selected ? SlateTheme.SURFACE_ACTIVE : (hovered ? SlateTheme.SURFACE_HOVER : SlateTheme.SURFACE_BG);
		int border = selected ? SlateTheme.ACCENT_CYAN : (hovered ? SlateTheme.BORDER_HOVER : SlateTheme.BORDER_SUBTLE);
		SlateTheme.drawCard(graphics, x, y, w, h, bg, border);

		int textX = x + 6;
		int textW = Math.max(16, w - 12);
		SlateTheme.drawText(graphics, font, SlateTheme.ellipsize(font, entry.fileName(), textW), textX, y + 5, SlateTheme.TEXT_PRIMARY);
		String meta = entry.mapsWide() + "x" + entry.mapsHigh() + " maps (" + entry.sizeX() + "x" + entry.sizeY() + "x" + entry.sizeZ() + ") • " + entry.modifiedText();
		SlateTheme.drawText(graphics, font, SlateTheme.ellipsize(font, meta, textW), textX, y + 18, SlateTheme.TEXT_MUTED);
	}
}
