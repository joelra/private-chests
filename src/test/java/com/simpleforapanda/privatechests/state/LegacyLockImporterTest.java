package com.simpleforapanda.privatechests.state;

import com.simpleforapanda.privatechests.TestBootstrap;
import com.simpleforapanda.privatechests.model.AccessMode;
import com.simpleforapanda.privatechests.model.DormantSignRecord;
import com.simpleforapanda.privatechests.model.LockRecord;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Regression tests: opening a 1.21.11 world on 26.x used to drop every lock.
 */
class LegacyLockImporterTest {

    private static final UUID OLD_OWNER = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID NEW_OWNER = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final BlockPos CHEST_A = new BlockPos(100, 64, 200);
    private static final BlockPos CHEST_B = new BlockPos(300, 64, 200);

    @TempDir
    Path tempDir;

    @BeforeAll
    static void bootstrap() {
        TestBootstrap.init();
    }

    private static LockRecord lock(UUID owner, BlockPos chest) {
        return new LockRecord(Level.OVERWORLD, owner, "Owner", chest.north(), Set.of(chest), AccessMode.PRIVATE, Set.of());
    }

    @Test
    void readsLocksFromTheOldFileLayout() throws IOException {
        LockState saved = new LockState();
        saved.addLock(lock(OLD_OWNER, CHEST_A));
        CompoundTag root = new CompoundTag();
        root.put("data", saved.save(new CompoundTag(), null));
        Path file = tempDir.resolve("private_chests.dat");
        NbtIo.writeCompressed(root, file);

        LockState restored = LegacyLockImporter.read(file);

        assertEquals(OLD_OWNER, restored.getLock(Level.OVERWORLD, CHEST_A).orElseThrow().getOwnerUuid());
    }

    @Test
    void unreadableFileIsReportedRatherThanTreatedAsEmpty() throws IOException {
        Path file = tempDir.resolve("private_chests.dat");
        Files.writeString(file, "not nbt");

        assertThrows(IOException.class, () -> LegacyLockImporter.read(file));
    }

    @Test
    void locksMadeSinceTheUpgradeWinOverOldOnes() {
        LockState legacy = new LockState();
        legacy.addLock(lock(OLD_OWNER, CHEST_A));
        legacy.addLock(lock(OLD_OWNER, CHEST_B));
        LockState current = new LockState();
        current.addLock(lock(NEW_OWNER, CHEST_A));

        assertEquals(1, current.mergeLegacy(legacy));

        assertEquals(NEW_OWNER, current.getLock(Level.OVERWORLD, CHEST_A).orElseThrow().getOwnerUuid());
        assertEquals(OLD_OWNER, current.getLock(Level.OVERWORLD, CHEST_B).orElseThrow().getOwnerUuid());
        assertEquals(1, current.countLocksForPlayer(OLD_OWNER));
    }

    @Test
    void dormantSignsAreImportedToo() {
        LockState legacy = new LockState();
        legacy.addDormantSign(new DormantSignRecord(Level.OVERWORLD, OLD_OWNER, "Owner", CHEST_A.south()));
        LockState current = new LockState();

        current.mergeLegacy(legacy);

        assertTrue(current.getDormantSign(Level.OVERWORLD, CHEST_A.south()).isPresent());
    }

    @Test
    void importIsRememberedAcrossRestarts() {
        LockState current = new LockState();
        assertFalse(current.isLegacyImported());

        current.mergeLegacy(new LockState());
        LockState reloaded = LockState.load(current.save(new CompoundTag(), null), null);

        assertTrue(current.isDirty());
        assertTrue(reloaded.isLegacyImported());
    }
}
