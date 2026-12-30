package com.simpleforapanda.privatechests.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.simpleforapanda.privatechests.PrivateChests;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Configuration for the Private Chests mod.
 */
public class ModConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    // Floodgate prefix for Bedrock players (commonly ".")
    public String floodgatePrefix = ".";

    // Permission level required for admin lock bypass and commands (1-4)
    public int adminPermissionLevel = 3;

    // Maximum number of entries to show in /private_chests list before abbreviating
    public int listMaxEntries = 50;

    // Number of entries to show in preview when list is abbreviated
    public int listPreviewEntries = 20;

    // Disable protection if the owner is banned
    public boolean disableProtectionIfOwnerBanned = true;

    // Maximum number of containers a single player may lock (0 = unlimited)
    public int maxLocksPerPlayer = 0;

    // Seconds before the same "you can't do that" message is shown to a player again (0 = always show)
    public int denialMessageCooldownSeconds = 3;

    // Keep copper golems and crafters away from locked containers, including their owner's own
    public boolean blockGolemsAndCrafters = false;

    /**
     * Load the configuration from file, or create default if it doesn't exist.
     */
    public static ModConfig load(Path configPath) {
        Path configFile = configPath.resolve("private-chests.json");
        ModConfig config;
        JsonObject savedSettings = new JsonObject();
        boolean needsSave = false;

        if (Files.exists(configFile)) {
            try {
                String json = Files.readString(configFile);
                JsonObject parsed = GSON.fromJson(json, JsonObject.class);
                config = GSON.fromJson(parsed, ModConfig.class);
                if (config == null) {
                    PrivateChests.LOGGER.warn("Configuration file {} is empty, using defaults", configFile);
                    config = new ModConfig();
                } else {
                    PrivateChests.LOGGER.info("Loaded configuration from {}", configFile);
                    savedSettings = parsed;
                    if (!parsed.keySet().containsAll(GSON.toJsonTree(new ModConfig()).getAsJsonObject().keySet())) {
                        PrivateChests.LOGGER.info("Adding settings that are new since the configuration was saved");
                        needsSave = true;
                    }
                }
            } catch (Exception e) {
                PrivateChests.LOGGER.error("Failed to load configuration, using defaults", e);
                config = new ModConfig();
            }
        } else {
            PrivateChests.LOGGER.info("Configuration file not found, creating default at {}", configFile);
            config = new ModConfig();
            needsSave = true;
        }

        // Validate and fix invalid values
        if (config.validate()) {
            PrivateChests.LOGGER.info("Configuration had invalid values, saving corrected version");
            needsSave = true;
        }

        if (needsSave) {
            config.save(configPath, savedSettings);
        }

        return config;
    }

    /**
     * Validate configuration values and fix any invalid settings.
     * Returns true if any value had to be corrected.
     */
    boolean validate() {
        boolean needsSave = false;

        if (adminPermissionLevel < 1 || adminPermissionLevel > 4) {
            PrivateChests.LOGGER.warn("Invalid adminPermissionLevel ({}), must be 1-4. Using default: 3", adminPermissionLevel);
            adminPermissionLevel = 3;
            needsSave = true;
        }

        if (listMaxEntries < 1) {
            PrivateChests.LOGGER.warn("Invalid listMaxEntries ({}), must be >= 1. Using default: 50", listMaxEntries);
            listMaxEntries = 50;
            needsSave = true;
        }

        if (listPreviewEntries < 1) {
            PrivateChests.LOGGER.warn("Invalid listPreviewEntries ({}), must be >= 1. Using default: 20", listPreviewEntries);
            listPreviewEntries = 20;
            needsSave = true;
        }

        if (listPreviewEntries > listMaxEntries) {
            PrivateChests.LOGGER.warn("listPreviewEntries ({}) cannot exceed listMaxEntries ({}). Adjusting to match.",
                listPreviewEntries, listMaxEntries);
            listPreviewEntries = listMaxEntries;
            needsSave = true;
        }

        if (maxLocksPerPlayer < 0) {
            PrivateChests.LOGGER.warn("Invalid maxLocksPerPlayer ({}), must be >= 0. Using default: 0 (unlimited)", maxLocksPerPlayer);
            maxLocksPerPlayer = 0;
            needsSave = true;
        }

        if (denialMessageCooldownSeconds < 0) {
            PrivateChests.LOGGER.warn("Invalid denialMessageCooldownSeconds ({}), must be >= 0. Using default: 3", denialMessageCooldownSeconds);
            denialMessageCooldownSeconds = 3;
            needsSave = true;
        }

        return needsSave;
    }

    /**
     * Save the configuration to file, on top of what the file already held so that
     * entries this version does not know are kept.
     */
    private void save(Path configPath, JsonObject savedSettings) {
        Path configFile = configPath.resolve("private-chests.json");

        try {
            GSON.toJsonTree(this).getAsJsonObject().entrySet()
                .forEach(setting -> savedSettings.add(setting.getKey(), setting.getValue()));
            String json = GSON.toJson(savedSettings);
            Files.createDirectories(configPath);
            Files.writeString(configFile, json);
            PrivateChests.LOGGER.info("Saved configuration to {}", configFile);
        } catch (IOException e) {
            PrivateChests.LOGGER.error("Failed to save configuration", e);
        }
    }

    public String getFloodgatePrefix() {
        return floodgatePrefix;
    }

    public int getAdminPermissionLevel() {
        return adminPermissionLevel;
    }

    public int getListMaxEntries() {
        return listMaxEntries;
    }

    public int getListPreviewEntries() {
        return listPreviewEntries;
    }

    public boolean isDisableProtectionIfOwnerBanned() {
        return disableProtectionIfOwnerBanned;
    }

    public int getMaxLocksPerPlayer() {
        return maxLocksPerPlayer;
    }

    public int getDenialMessageCooldownSeconds() {
        return denialMessageCooldownSeconds;
    }

    public boolean isBlockGolemsAndCrafters() {
        return blockGolemsAndCrafters;
    }
}
