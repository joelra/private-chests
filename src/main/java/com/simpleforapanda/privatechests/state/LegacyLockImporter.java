package com.simpleforapanda.privatechests.state;

import com.simpleforapanda.privatechests.PrivateChests;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Carries locks over when a 1.21.11 world is opened on 26.x.
 *
 * <p>1.21.11 saves locks to {@code data/private_chests.dat}. 26.x namespaces saved
 * data and moves it per dimension, and Minecraft's world upgrade only relocates its
 * own files, so without this every lock silently disappears on upgrade.
 */
public final class LegacyLockImporter {
    private LegacyLockImporter() {
    }

    /**
     * Imports the old file once per world. The old file is never modified; the
     * "done" marker is saved together with the imported locks, so a crash before
     * the first save simply repeats the import on the next start.
     */
    public static void importIfNeeded(MinecraftServer server) {
        Path legacyFile = server.getWorldPath(LevelResource.ROOT).resolve("data").resolve("private_chests.dat");
        LockState state = LockState.get(server);
        if (state.isLegacyImported() || !Files.isRegularFile(legacyFile)) {
            return;
        }

        try {
            int imported = state.mergeLegacy(read(legacyFile));
            PrivateChests.LOGGER.info("Imported {} lock(s) saved by Minecraft 1.21.11 from {}", imported, legacyFile);
        } catch (IOException | RuntimeException e) {
            PrivateChests.LOGGER.error("Could not import locks saved by Minecraft 1.21.11 from {}; will retry on next start", legacyFile, e);
        }
    }

    static LockState read(Path legacyFile) throws IOException {
        CompoundTag root = NbtIo.readCompressed(legacyFile, NbtAccounter.unlimitedHeap());
        CompoundTag data = root.getCompound("data")
            .orElseThrow(() -> new IOException("No lock data in " + legacyFile));
        return LockState.load(data, null);
    }
}
