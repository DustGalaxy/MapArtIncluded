package com.midnull.mapartingame.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UiThemeAndConfigTest {
	@Test
	void allThemesHaveUniqueIdsAndResolveRoundTrip() {
		Set<String> ids = new HashSet<>();
		for (UiTheme theme : UiTheme.values()) {
			assertFalse(theme.id().isBlank());
			assertTrue(ids.add(theme.id()), "Duplicate theme id: " + theme.id());
			assertEquals(theme, UiTheme.fromId(theme.id()));
			assertEquals(theme, UiTheme.fromId("  " + theme.id().toUpperCase() + "  "));
			assertEquals("screen.map_art_included.theme." + theme.id(), theme.translationKey());
		}
		assertEquals(7, UiTheme.values().length);
		assertEquals(UiTheme.DARK_SLATE, UiTheme.fromId(null));
		assertEquals(UiTheme.DARK_SLATE, UiTheme.fromId(""));
		assertEquals(UiTheme.DARK_SLATE, UiTheme.fromId("nonexistent_theme"));
	}

	@Test
	void lightAndDarkShadowTokensMatchThemePolarity() {
		assertTrue(UiTheme.LIGHT_PAPER.isLight());
		assertEquals(0x45000000, UiTheme.LIGHT_PAPER.dropdownShadow());
		assertTrue(UiTheme.CLASSIC_MC.isLight());
		assertEquals(0x45000000, UiTheme.CLASSIC_MC.dropdownShadow());
		assertFalse(UiTheme.DARK_SLATE.isLight());
		assertEquals(0x90000000, UiTheme.DARK_SLATE.dropdownShadow());
	}

	@Test
	void configSaveAndLoadRoundTripsEveryTheme(@TempDir Path tempDir) throws IOException {
		Path configPath = tempDir.resolve("nested/map_art_included.json");
		assertEquals(UiTheme.DARK_SLATE, MapArtConfig.load(configPath).uiTheme());

		for (UiTheme theme : UiTheme.values()) {
			MapArtConfig.save(configPath, new MapArtConfig(theme));
			MapArtConfig reloaded = MapArtConfig.load(configPath);
			assertEquals(theme, reloaded.uiTheme());
		}
	}

	@Test
	void configFallsBackSafelyOnMalformedOrUnknownJson(@TempDir Path tempDir) throws IOException {
		Path malformed = tempDir.resolve("malformed.json");
		Files.writeString(malformed, "{not valid json", StandardCharsets.UTF_8);
		assertEquals(UiTheme.DARK_SLATE, MapArtConfig.load(malformed).uiTheme());

		Path unknownTheme = tempDir.resolve("unknown.json");
		Files.writeString(unknownTheme, "{\"uiTheme\":\"mystery\"}", StandardCharsets.UTF_8);
		assertEquals(UiTheme.DARK_SLATE, MapArtConfig.load(unknownTheme).uiTheme());
	}
}
