package com.simpleforapanda.privatechests.service;

import com.simpleforapanda.privatechests.PrivateChests;
import com.simpleforapanda.privatechests.model.DormantSignRecord;
import com.simpleforapanda.privatechests.model.LockRecord;
import com.simpleforapanda.privatechests.state.LockState;
import com.simpleforapanda.privatechests.util.ContainerUtils;
import com.simpleforapanda.privatechests.util.SignUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.Optional;
import java.util.Set;

/**
 * The single place that answers "is there a lock here?".
 *
 * <p>A lock is only as good as the sign that controls it, so every lookup drops
 * records whose sign is gone. Opening, breaking, automation, explosions and
 * placement rules all go through here and therefore always agree.
 */
public final class LockService {
    private LockService() {
    }

    /** The lock on the container at {@code pos}, whichever half of a double chest that is. */
    public static Optional<LockRecord> findLock(ServerLevel level, BlockPos pos) {
        Set<BlockPos> containerGroup = ContainerUtils.getContainerGroup(level, pos);
        if (containerGroup.isEmpty()) {
            return Optional.empty();
        }

        LockState lockState = LockState.get(level.getServer());
        Optional<LockRecord> found = lockState.getLock(level, containerGroup);
        if (found.isEmpty()) {
            return found;
        }

        LockRecord lock = found.get();
        if (isSignMissing(level, lock)) {
            PrivateChests.LOGGER.info("Removing dangling lock at {} - sign no longer valid", pos);
            lockState.removeLock(lock);
            return Optional.empty();
        }

        if (lock.getContainerKind().isEmpty()) {
            // Saved before container kinds were recorded; fill it in now the block is at hand
            LockRecord withKind = lock.withContainerKind(ContainerUtils.getKind(level.getBlockState(pos)));
            lockState.replaceLock(lock, withKind);
            return Optional.of(withKind);
        }
        return found;
    }

    /** Like {@link #findLock}, but empty while protection is suspended because the owner is banned. */
    public static Optional<LockRecord> findEnforcedLock(ServerLevel level, BlockPos pos) {
        return findLock(level, pos)
            .filter(lock -> !AccessControlService.isSuspended(level.getServer(), lock));
    }

    /** The lock controlled by the sign at {@code signPos}, if that sign controls one. */
    public static Optional<LockRecord> findLockBySign(ServerLevel level, BlockPos signPos) {
        return SignUtils.getAttachedBlock(level, signPos)
            .flatMap(attachedPos -> findLock(level, attachedPos))
            .filter(lock -> lock.getSignPos().equals(signPos));
    }

    /** The dormant record for the sign at {@code signPos}, dropping it if that sign was since replaced. */
    public static Optional<DormantSignRecord> findDormantSign(ServerLevel level, BlockPos signPos) {
        LockState lockState = LockState.get(level.getServer());
        Optional<DormantSignRecord> found = lockState.getDormantSign(level, signPos);
        if (found.isPresent() && !SignUtils.isProtectionSign(level, signPos)) {
            lockState.removeDormantSign(level, signPos);
            return Optional.empty();
        }
        return found;
    }

    /**
     * Lookup for commands, where players may type any coordinates: never loads a
     * chunk. A lock in an unloaded chunk is returned from the saved data as is.
     */
    public static Optional<LockRecord> findLockWithoutLoading(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos)
            ? findLock(level, pos)
            : LockState.get(level.getServer()).getLock(level, pos);
    }

    private static boolean isSignMissing(ServerLevel level, LockRecord lock) {
        // A sign across a chunk border may not be loaded; that says nothing about the lock
        return level.isLoaded(lock.getSignPos())
            && !SignUtils.isValidProtectionSign(level, lock.getSignPos(), lock.getContainerPositions());
    }
}
