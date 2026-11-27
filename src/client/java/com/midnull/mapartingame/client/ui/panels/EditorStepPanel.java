package com.midnull.mapartingame.client.ui.panels;

/**
 * Contract for one step's left-column widget builder inside the MapArt Editor.
 */
public interface EditorStepPanel {
	void buildWidgets(EditorPanelHost host, int leftColX, int leftColY, int leftColW, int leftColH);
}
