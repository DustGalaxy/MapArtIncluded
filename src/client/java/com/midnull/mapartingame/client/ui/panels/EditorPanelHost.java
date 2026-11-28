package com.midnull.mapartingame.client.ui.panels;

import com.midnull.mapartingame.client.ui.EditorSessionController;
import com.midnull.mapartingame.client.ui.EditorSessionState;
import com.midnull.mapartingame.client.ui.GalleryFileScanner;
import com.midnull.mapartingame.client.ui.slate.SlateDropdown;
import java.nio.file.Path;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.material.MapColor;

/**
 * Narrow UI host callback surface consumed by modular step panels.
 */
public interface EditorPanelHost {
	<T extends AbstractWidget> T addWidget(T widget);

	Font font();

	Minecraft minecraft();

	EditorSessionController controller();

	EditorSessionState session();

	GalleryFileScanner scanner();

	List<MapColor> allVanillaColors();

	Path inputFolder();

	Path schematicsFolder();

	void toggleDropdown(SlateDropdown<?> dropdown);

	void rebuildWidgets();

	void syncTextures();

	void openActiveGalleryFolder();

	void loadImageFile(Path file);

	void loadLitematicFile(Path file);

	void exportFormat(String formatId);

	void exportTiledZip();

	void copyMaterialsToClipboard();

	void setFocusedWidget(GuiEventListener listener);

	double scaledMouseX();

	default Component flattenStripsLabel() {
		return Component.translatable(
			session().flattenSolidRuns
				? "screen.map_art_included.editor.flatten_strips_on"
				: "screen.map_art_included.editor.flatten_strips_off"
		);
	}
}
