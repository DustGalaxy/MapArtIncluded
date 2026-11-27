package com.midnull.mapartingame.palette;

/**
 * Target Minecraft versions for filtering compatible blocks in palettes and the BlockCatalog.
 */
public enum TargetGameVersion {
	MC_26_3("26.3", 7),
	MC_1_21_4("1.21.4", 6),
	MC_1_21_1("1.21.1", 5),
	MC_1_20_1("1.20.1", 4),
	MC_1_19_4("1.19.4", 3),
	MC_1_18_2("1.18.2", 2),
	MC_1_16_5("1.16.5", 1);

	private final String id;
	private final int rank;

	TargetGameVersion(String id, int rank) {
		this.id = id;
		this.rank = rank;
	}

	public String id() {
		return this.id;
	}

	public boolean includes(TargetGameVersion blockMinVersion) {
		return blockMinVersion == null || this.rank >= blockMinVersion.rank;
	}

	public TargetGameVersion next() {
		TargetGameVersion[] values = values();
		return values[(this.ordinal() + 1) % values.length];
	}
}
