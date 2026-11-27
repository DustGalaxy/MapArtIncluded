package com.midnull.mapartingame.palette;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class TargetGameVersionTest {
	@BeforeAll
	static void bootstrapMinecraft() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void versionHierarchyAndNextWrapWorkMonotonically() {
		TargetGameVersion[] versions = TargetGameVersion.values();
		assertEquals(TargetGameVersion.MC_26_3, versions[0]);
		assertEquals(TargetGameVersion.MC_1_16_5, versions[versions.length - 1]);

		for (int i = 0; i < versions.length; i++) {
			assertTrue(versions[i].includes(null));
			assertTrue(versions[i].includes(versions[i]));
			for (int j = i; j < versions.length; j++) {
				assertTrue(versions[i].includes(versions[j]), versions[i] + " should include " + versions[j]);
			}
			for (int j = 0; j < i; j++) {
				assertFalse(versions[i].includes(versions[j]), versions[i] + " should not include newer " + versions[j]);
			}
		}

		assertEquals(TargetGameVersion.MC_26_3, versions[versions.length - 1].next());
	}

	@Test
	void allPresetsMigrateToEveryVersionWithoutEmptyPalette() {
		for (TargetGameVersion version : TargetGameVersion.values()) {
			for (BlockPalettePreset preset : BlockPalettePreset.values()) {
				BlockPalette palette = BlockPalettePresets.get(preset, version);
				assertFalse(palette.getEntries().isEmpty(), preset + " empty for " + version);
				for (BlockPaletteEntry entry : palette.getEntries()) {
					assertTrue(
						BlockCatalog.isAvailableIn(entry.selectedBlock(), version),
						entry.selectedBlock() + " unavailable in " + version
					);
					if (preset == BlockPalettePreset.SURVIVAL_SAFE) {
						assertTrue(
							BlockCatalog.isSurvivalSafe(entry.selectedBlock()),
							entry.selectedBlock() + " leaked unsafe block into SURVIVAL_SAFE for " + version
						);
					}
				}
			}
		}
	}
}
