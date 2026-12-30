package com.simpleforapanda.privatechests;

import com.simpleforapanda.privatechests.command.PlayerLockCommand;
import com.simpleforapanda.privatechests.command.PrivateChestsCommand;
import com.simpleforapanda.privatechests.config.ModConfig;
import com.simpleforapanda.privatechests.event.BlockBreakHandler;
import com.simpleforapanda.privatechests.event.ContainerEventHandler;
//? if >=26
import com.simpleforapanda.privatechests.state.LegacyLockImporter;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class PrivateChests implements ModInitializer {
	public static final String MOD_ID = "private-chests";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private static ModConfig config;

	@Override
	public void onInitialize() {
		// Get mod version
		String version = FabricLoader.getInstance()
			.getModContainer(MOD_ID)
			.map(container -> container.getMetadata().getVersion().getFriendlyString())
			.orElse("unknown");

		LOGGER.info("Private Chests v{} initializing...", version);

		// Load configuration
		config = ModConfig.load(FabricLoader.getInstance().getConfigDir());

		// Register event handlers
		ContainerEventHandler.register();
		BlockBreakHandler.register();

		// On 1.21.11 the "legacy" file is the live save, so there is nothing to import
		//? if >=26
		ServerLifecycleEvents.SERVER_STARTED.register(LegacyLockImporter::importIfNeeded);

		// Register commands
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
			PrivateChestsCommand.register(dispatcher);
			PlayerLockCommand.register(dispatcher);
		});

		LOGGER.info("Private Chests v{} initialized successfully!", version);
	}

	public static ModConfig getConfig() {
		return config;
	}
}