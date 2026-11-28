package com.midnull.mapartingame.client.ui.slate;

/**
 * The five top-level clickable workflow steps in the MapArt Editor.
 */
public enum EditorStep {
	GALLERY(0, "gallery"),
	FRAMING(1, "framing"),
	PALETTE(2, "palette"),
	PROCESS(3, "process"),
	EXPORT(4, "export");

	private final int index;
	private final String id;

	EditorStep(int index, String id) {
		this.index = index;
		this.id = id;
	}

	public int index() {
		return this.index;
	}

	public String id() {
		return this.id;
	}

	public String translationKey() {
		return "screen.map_art_included.step." + this.id;
	}

	public boolean hasPrevious() {
		return this.index > 0;
	}

	public boolean hasNext() {
		return this.index < values().length - 1;
	}

	public EditorStep previous() {
		EditorStep[] values = values();
		return this.index > 0 ? values[this.index - 1] : this;
	}

	public EditorStep next() {
		EditorStep[] values = values();
		return this.index < values.length - 1 ? values[this.index + 1] : this;
	}
}
