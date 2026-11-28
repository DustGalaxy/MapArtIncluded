package com.midnull.mapartingame.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import com.midnull.mapartingame.MapArtInGameMod;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

/**
 * Persistent client configuration stored in {@code config/map_art_included.json}.
 */
public final class MapArtConfig {
	public static final String FILE_NAME = "map_art_included.json";
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private String uiTheme = UiTheme.DARK_SLATE.id();

	public MapArtConfig() {
	}

	public MapArtConfig(UiTheme theme) {
		this.uiTheme = Objects.requireNonNull(theme, "theme").id();
	}

	public UiTheme uiTheme() {
		return UiTheme.fromId(this.uiTheme);
	}

	public void setUiTheme(UiTheme theme) {
		this.uiTheme = Objects.requireNonNull(theme, "theme").id();
	}

	/**
	 * Loads configuration from {@code path}, returning defaults when missing or malformed.
	 */
	public static MapArtConfig load(Path path) {
		Objects.requireNonNull(path, "path");
		if (!Files.isRegularFile(path)) {
			return new MapArtConfig();
		}
		try (Reader reader = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
			MapArtConfig loaded = GSON.fromJson(reader, MapArtConfig.class);
			if (loaded == null) {
				return new MapArtConfig();
			}
			loaded.setUiTheme(loaded.uiTheme());
			return loaded;
		} catch (IOException | JsonParseException ex) {
			MapArtInGameMod.LOGGER.warn("Failed to read config {}, using defaults", path, ex);
			return new MapArtConfig();
		}
	}

	/**
	 * Persists configuration to {@code path}, creating parent directories as needed.
	 */
	public static void save(Path path, MapArtConfig config) throws IOException {
		Objects.requireNonNull(path, "path");
		Objects.requireNonNull(config, "config");
		Path parent = path.getParent();
		if (parent != null) {
			Files.createDirectories(parent);
		}
		try (Writer writer = Files.newBufferedWriter(path, StandardCharsets.UTF_8)) {
			GSON.toJson(config, writer);
		}
	}
}
