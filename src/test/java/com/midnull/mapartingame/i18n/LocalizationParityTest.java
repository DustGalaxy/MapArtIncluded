package com.midnull.mapartingame.i18n;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.Test;

class LocalizationParityTest {
	@Test
	void englishAndRussianLangFilesHaveIdenticalNonEmptyKeySets() throws IOException {
		JsonObject en = loadLang("assets/map_art_included/lang/en_us.json");
		JsonObject ru = loadLang("assets/map_art_included/lang/ru_ru.json");

		Set<String> enKeys = new TreeSet<>(en.keySet());
		Set<String> ruKeys = new TreeSet<>(ru.keySet());
		assertEquals(enKeys, ruKeys, "en_us.json and ru_ru.json translation keys must match");

		for (Map.Entry<String, JsonElement> entry : en.entrySet()) {
			assertFalse(entry.getValue().getAsString().isBlank(), "Empty en_us value for " + entry.getKey());
		}
		for (Map.Entry<String, JsonElement> entry : ru.entrySet()) {
			assertFalse(entry.getValue().getAsString().isBlank(), "Empty ru_ru value for " + entry.getKey());
		}
	}

	private static JsonObject loadLang(String resourcePath) throws IOException {
		try (InputStream stream = LocalizationParityTest.class.getClassLoader().getResourceAsStream(resourcePath)) {
			assertNotNull(stream, "Missing resource: " + resourcePath);
			try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
				return JsonParser.parseReader(reader).getAsJsonObject();
			}
		}
	}
}
