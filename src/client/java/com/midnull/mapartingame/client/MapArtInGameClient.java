package com.midnull.mapartingame.client;

import com.midnull.mapartingame.MapArtInGameMod;
import com.midnull.mapartingame.client.ui.MapArtEditorScreen;
import com.midnull.mapartingame.client.ui.slate.SlateTheme;
import com.midnull.mapartingame.config.MapArtConfig;
import com.midnull.mapartingame.config.UiTheme;
import com.mojang.blaze3d.platform.InputConstants;
import java.io.IOException;
import java.nio.file.Path;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Client-only entrypoint for Map Art Included (keybindings, client commands, UI screens).
 */
public class MapArtInGameClient implements ClientModInitializer {
	public static final KeyMapping.Category KEY_CATEGORY =
		KeyMapping.Category.register(MapArtInGameMod.id("general"));

	private static KeyMapping openEditorKey;
	private static MapArtConfig clientConfig = new MapArtConfig();

	@Override
	public void onInitializeClient() {
		clientConfig = MapArtConfig.load(getConfigPath());
		SlateTheme.apply(clientConfig.uiTheme());

		openEditorKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
			"key.map_art_included.open_editor",
			InputConstants.Type.KEYBOARD,
			InputConstants.KEY_V,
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

		MapArtInGameMod.LOGGER.info("Initialized Map Art Included client");
	}

	private static void openEditor(Minecraft client) {
		client.setScreenAndShow(new MapArtEditorScreen(null));
	}

	/**
	 * Applies {@code theme} immediately and persists it to {@code config/map_art_included.json}.
	 */
	public static void applyAndSaveTheme(UiTheme theme) {
		SlateTheme.apply(theme);
		clientConfig.setUiTheme(theme);
		Path configPath = getConfigPath();
		try {
			MapArtConfig.save(configPath, clientConfig);
		} catch (IOException ex) {
			MapArtInGameMod.LOGGER.warn("Failed to save UI theme to {}", configPath, ex);
		}
	}

	private static Path getConfigPath() {
		return FabricLoader.getInstance().getConfigDir().resolve(MapArtConfig.FILE_NAME);
	}
}
