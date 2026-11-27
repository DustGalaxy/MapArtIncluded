package com.midnull.mapartingame.client;

import com.midnull.mapartingame.MapArtInGameMod;
import com.midnull.mapartingame.client.ui.MapArtEditorScreen;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Client-only entrypoint for MapArt In-Game (keybindings, client commands, UI screens).
 */
public class MapArtInGameClient implements ClientModInitializer {
	public static final KeyMapping.Category KEY_CATEGORY =
		KeyMapping.Category.register(MapArtInGameMod.id("general"));

	private static KeyMapping openEditorKey;

	@Override
	public void onInitializeClient() {
		openEditorKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
			"key.mapart_in_game.open_editor",
			InputConstants.Type.KEYBOARD,
			InputConstants.KEY_M,
			KEY_CATEGORY
		));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (openEditorKey.consumeClick()) {
				openEditor(client);
			}
		});

		ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
			dispatcher.register(ClientCommands.literal("mapart")
				.executes(context -> {
					Minecraft client = context.getSource().getClient();
					// Defer to the next client tick so closing the chat screen does not immediately dismiss our screen.
					client.execute(() -> openEditor(client));
					return 1;
				}))
		);

		MapArtInGameMod.LOGGER.info("Initialized MapArt In-Game client");
	}

	private static void openEditor(Minecraft client) {
		client.setScreenAndShow(new MapArtEditorScreen(null));
	}
}
