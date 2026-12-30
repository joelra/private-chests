package com.simpleforapanda.privatechests.service;

import com.simpleforapanda.privatechests.PrivateChests;
import com.simpleforapanda.privatechests.model.AccessMode;
import com.simpleforapanda.privatechests.model.DormantSignRecord;
import com.simpleforapanda.privatechests.model.LockRecord;
import com.simpleforapanda.privatechests.state.LockState;
import com.simpleforapanda.privatechests.util.ContainerUtils;
import com.simpleforapanda.privatechests.util.SignUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.FilteredText;
import net.minecraft.world.level.block.entity.SignBlockEntity;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Service for handling sign editing and protection creation/updates.
 */
public class SignEditService {
    /** A sign on a container as it will read once the pending edit, if any, is applied. */
    private record SignContext(
        ServerPlayer player,
        ServerLevel level,
        LockState lockState,
        BlockPos signPos,
        BlockPos attachedPos,
        Optional<AccessMode> mode,
        Set<String> listedUsers
    ) {
        void tell(String message) {
            player.sendSystemMessage(Component.literal(message));
        }

        void refuse(String reason) {
            DenialMessages.send(player, reason);
        }

        Set<String> allowedUsers(String ownerName) {
            if (mode.isEmpty() || mode.get().isPublic()) {
                return Collections.emptySet();
            }
            Set<String> users = new HashSet<>(listedUsers);
            users.removeIf(name -> name.equalsIgnoreCase(ownerName));
            return users;
        }
    }

    /**
     * Applies a sign edit to the locks before vanilla applies it to the sign.
     *
     * @return false if the edit must be refused
     */
    public static boolean handleSignEdit(
        ServerPlayer player,
        BlockPos signPos,
        SignBlockEntity signEntity,
        List<FilteredText> newLines,
        boolean isFrontText
    ) {
        ServerLevel level = player.level();
        Optional<BlockPos> attachedPos = SignUtils.getAttachedBlock(level, signPos);
        if (attachedPos.isEmpty() || !ContainerUtils.isLockableContainer(level.getBlockState(attachedPos.get()))) {
            return true;
        }

        Optional<AccessMode> editedMode = SignUtils.getAccessMode(newLines);
        Optional<AccessMode> otherMode = SignUtils.getAccessMode(signEntity, !isFrontText);
        if (areMixed(editedMode, otherMode)) {
            DenialMessages.send(player, "A sign cannot mix [private] and [public] markers across its two sides.");
            return false;
        }

        Set<String> listedUsers = SignUtils.extractAllowedUsers(newLines);
        listedUsers.addAll(SignUtils.extractAllowedUsers(signEntity, !isFrontText));
        SignContext sign = new SignContext(
            player, level, LockState.get(level.getServer()), signPos, attachedPos.get(), editedMode.or(() -> otherMode), listedUsers);

        Optional<LockRecord> existingLock = LockService.findLock(level, attachedPos.get());
        Optional<DormantSignRecord> dormantSign = LockService.findDormantSign(level, signPos);
        if (existingLock.isEmpty()) {
            return handleUnlockedContainer(sign, dormantSign);
        }
        return existingLock.get().getSignPos().equals(signPos)
            ? handleActiveSignEdit(sign, existingLock.get(), newLines.stream().noneMatch(line -> line.raw().isBlank()))
            : handleAdditionalSign(sign, existingLock.get(), dormantSign);
    }

    public static boolean reactivateDormantSign(ServerPlayer player, ServerLevel level, BlockPos signPos) {
        Optional<DormantSignRecord> dormantSign = LockService.findDormantSign(level, signPos);
        if (dormantSign.isEmpty() || !AccessControlService.canManage(player, dormantSign.get())) {
            return false;
        }

        BlockPos attachedPos = SignUtils.getAttachedBlock(level, signPos).orElseThrow();
        if (!ContainerUtils.isLockableContainer(level.getBlockState(attachedPos))
            || LockService.findLock(level, attachedPos).isPresent()
            || !(level.getBlockEntity(signPos) instanceof SignBlockEntity signEntity)) {
            return false;
        }

        Optional<AccessMode> frontMode = SignUtils.getAccessMode(signEntity, true);
        Optional<AccessMode> backMode = SignUtils.getAccessMode(signEntity, false);
        if (areMixed(frontMode, backMode)) {
            return false;
        }

        Set<String> listedUsers = SignUtils.extractAllowedUsers(signEntity, true);
        listedUsers.addAll(SignUtils.extractAllowedUsers(signEntity, false));
        SignContext sign = new SignContext(
            player, level, LockState.get(level.getServer()), signPos, attachedPos, frontMode.or(() -> backMode), listedUsers);
        return createLock(sign, dormantSign.get().getOwnerUuid(), dormantSign.get().getOwnerName());
    }

    private static boolean areMixed(Optional<AccessMode> one, Optional<AccessMode> other) {
        return one.isPresent() && other.isPresent() && one.get() != other.get();
    }

    /** Another sign on a container that is already locked: it can only ever become dormant. */
    private static boolean handleAdditionalSign(SignContext sign, LockRecord existingLock, Optional<DormantSignRecord> dormantSign) {
        ServerPlayer player = sign.player();
        if ((sign.mode().isPresent() || dormantSign.isPresent()) && !AccessControlService.canManage(player, existingLock)) {
            sign.refuse("You cannot edit someone else's protected sign.");
            return false;
        }

        if (sign.mode().isEmpty()) {
            sign.lockState().removeDormantSign(sign.level(), sign.signPos());
        } else if (dormantSign.isEmpty()) {
            sign.lockState().addDormantSign(new DormantSignRecord(
                sign.level().dimension(), player.getUUID(), player.getName().getString(), sign.signPos()));
            sign.tell("Alternate protection sign saved. It stays inactive until the container is unprotected and its owner reactivates it.");
        }
        return true;
    }

    /** The sign that controls the lock. */
    private static boolean handleActiveSignEdit(SignContext sign, LockRecord lock, boolean isFull) {
        ServerPlayer player = sign.player();
        if (!AccessControlService.canManage(player, lock)) {
            sign.refuse("You cannot edit someone else's protected sign.");
            return false;
        }

        if (sign.mode().isEmpty()) {
            PrivateChests.LOGGER.info("Player {} removed protection marker from sign at {}, removing lock",
                player.getName().getString(), sign.signPos());
            sign.lockState().removeLock(lock);
            sign.tell("Protection removed from container." + PlayerAccessService.describeLostPlayers(lock));
            return true;
        }

        AccessMode mode = sign.mode().get();
        Set<String> allowedUsers = sign.allowedUsers(lock.getOwnerName());
        if (lock.getAccessMode() == mode && allowedUsers.equals(lock.getNamesOnSign())) {
            return true;
        }

        LockRecord updated = lock.withAccess(mode, allowedUsers);
        sign.lockState().replaceLock(lock, AccessControlService.withOnlinePlayers(sign.level().getServer(), updated));
        PrivateChests.LOGGER.info("Player {} updated protection at {}", player.getName().getString(), sign.signPos());
        sign.tell(mode.isPublic()
            ? "Protection updated. This container is public."
            : "Lock updated. " + updated.getAllowedUsers().size() + " player(s) now have access."
                + (isFull ? " Sign full? Use /lock add <player> to add more players." : ""));
        return true;
    }

    private static boolean handleUnlockedContainer(SignContext sign, Optional<DormantSignRecord> dormantSign) {
        if (dormantSign.isPresent()) {
            DormantSignRecord record = dormantSign.get();
            if (!AccessControlService.canManage(sign.player(), record)) {
                sign.refuse("You cannot edit someone else's protected sign.");
                return false;
            }
            if (sign.mode().isEmpty()) {
                sign.lockState().removeDormantSign(sign.level(), sign.signPos());
                return true;
            }
            return createLock(sign, record.getOwnerUuid(), record.getOwnerName());
        }

        return sign.mode().isEmpty()
            || createLock(sign, sign.player().getUUID(), sign.player().getName().getString());
    }

    private static boolean createLock(SignContext sign, UUID ownerUuid, String ownerName) {
        int maxLocks = PrivateChests.getConfig().getMaxLocksPerPlayer();
        if (maxLocks > 0
            && !AccessControlService.isAdmin(sign.player())
            && sign.lockState().countLocksForPlayer(ownerUuid) >= maxLocks) {
            sign.refuse("You have reached the maximum of " + maxLocks + " locked container(s). Remove an existing lock before adding a new one.");
            return false;
        }

        AccessMode mode = sign.mode().orElseThrow();
        LockRecord lock = new LockRecord(
            sign.level().dimension(),
            ownerUuid,
            ownerName,
            sign.signPos(),
            ContainerUtils.getContainerGroup(sign.level(), sign.attachedPos()),
            mode,
            sign.allowedUsers(ownerName)
        ).withContainerKind(ContainerUtils.getKind(sign.level().getBlockState(sign.attachedPos())));

        sign.lockState().addLock(AccessControlService.withOnlinePlayers(sign.level().getServer(), lock));
        sign.lockState().removeDormantSign(sign.level(), sign.signPos());

        PrivateChests.LOGGER.info("Player {} created new protection at {}", sign.player().getName().getString(), sign.signPos());
        sign.tell(mode.isPublic()
            ? "Container is now public. Anyone can open it, but only the owner or an admin can manage its protection."
            : "Container is now protected. To add more players, look at it and use /lock add <player>.");
        return true;
    }
}
