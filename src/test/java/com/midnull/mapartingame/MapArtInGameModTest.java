package com.midnull.mapartingame;

import static org.junit.jupiter.api.Assertions.assertEquals;

import net.minecraft.SharedConstants;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class MapArtInGameModTest {
	@BeforeAll
	static void bootstrapMinecraft() {
		SharedConstants.tryDetectVersion();
		Bootstrap.bootStrap();
	}

	@Test
	void idUsesModNamespace() {
		Identifier id = MapArtInGameMod.id("general");
		assertEquals("map_art_included", id.getNamespace());
		assertEquals("general", id.getPath());
		assertEquals("map_art_included:general", id.toString());
	}
}
