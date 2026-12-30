package com.simpleforapanda.privatechests.event;

import com.simpleforapanda.privatechests.PrivateChests;
import com.simpleforapanda.privatechests.model.DormantSignRecord;
import com.simpleforapanda.privatechests.model.LockRecord;
import com.simpleforapanda.privatechests.service.AccessControlService;
import com.simpleforapanda.privatechests.service.LockService;
import com.simpleforapanda.privatechests.service.SignEditService;
import com.simpleforapanda.privatechests.state.LockState;
import com.simpleforapanda.privatechests.util.ContainerUtils;
import com.simpleforapanda.privatechests.util.SignUtils;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Optional;
import java.util.Set;

/**
 * Handles container access and placement events.
 */
public class ContainerEventHandler {
    public static void register() {
        UseBlockCallback.EVENT.register(ContainerEventHandler::onUseBlock);
    }

    private static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand, BlockHitResult hitResult) {
        // Both hands must be checked: sneak-placing from the off-hand would
        // otherwise bypass the sign- and chest-placement restrictions below.
        if (level.isClientSide()) {
            return InteractionResult.PASS;
        }

        if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.PASS;
        }

        BlockPos clickedPos = hitResult.getBlockPos();
        BlockState clickedState = level.getBlockState(clickedPos);
        ItemStack heldItem = player.getItemInHand(hand);

        if (SignUtils.isWallSign(clickedState)) {
            InteractionResult signResult = handleSignInteraction(serverPlayer, serverLevel, clickedPos);
            if (signResult != InteractionResult.PASS) {
                return signResult;
            }
        }

        if (heldItem.getItem() instanceof BlockItem blockItem && blockItem.getBlock() instanceof ChestBlock) {
            InteractionResult chestResult = handleChestPlacement(serverPlayer, serverLevel, clickedPos, clickedState, hitResult);
            if (chestResult != InteractionResult.PASS) {
                return chestResult;
            }
        }

        if (!ContainerUtils.isLockableContainer(clickedState)) {
            return InteractionResult.PASS;
        }

        // Checks the placed block rather than SignItem, which 26.3 removed
        if (heldItem.getItem() instanceof BlockItem blockItem && blockItem.getBlock() instanceof SignBlock) {
            Optional<LockRecord> lockOpt = LockService.findLock(serverLevel, clickedPos);
            if (lockOpt.isPresent() && !AccessControlService.canManage(serverPlayer, lockOpt.get())) {
                serverPlayer.sendSystemMessage(Component.literal(
                    "You cannot place a sign on someone else's locked container."
                ));
                serverPlayer.containerMenu.sendAllDataToRemote();
                return InteractionResult.FAIL;
            }
        }

        AccessControlService.AccessResult result = AccessControlService.canAccess(serverPlayer, level, clickedPos);
        if (!result.allowed()) {
            serverPlayer.sendSystemMessage(Component.literal(result.message()));
            return InteractionResult.FAIL;
        }

        return InteractionResult.PASS;
    }

    private static InteractionResult handleSignInteraction(ServerPlayer player, ServerLevel level, BlockPos signPos) {
        Optional<LockRecord> activeLock = SignUtils.getAttachedBlock(level, signPos)
            .flatMap(attachedPos -> LockService.findLock(level, attachedPos));
        if (activeLock.isPresent()) {
            boolean controlledByThisSign = activeLock.get().getSignPos().equals(signPos);
            return controlledByThisSign && !AccessControlService.canManage(player, activeLock.get())
                ? denySignEdit(player)
                : InteractionResult.PASS;
        }

        Optional<DormantSignRecord> dormantSign = LockService.findDormantSign(level, signPos);
        if (dormantSign.isEmpty()) {
            return InteractionResult.PASS;
        }
        if (!AccessControlService.canManage(player, dormantSign.get())) {
            return denySignEdit(player);
        }
        return SignEditService.reactivateDormantSign(player, level, signPos) ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    private static InteractionResult denySignEdit(ServerPlayer player) {
        player.sendSystemMessage(Component.literal("You cannot edit someone else's protected sign."));
        return InteractionResult.FAIL;
    }

    private static InteractionResult handleChestPlacement(
        ServerPlayer player,
        ServerLevel level,
        BlockPos clickedPos,
        BlockState clickedState,
        BlockHitResult hitResult
    ) {
        BlockPos placementPos = clickedState.canBeReplaced() ? clickedPos : clickedPos.relative(hitResult.getDirection());

        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos adjacentPos = placementPos.relative(dir);
            BlockState adjacentState = level.getBlockState(adjacentPos);
            if (!(adjacentState.getBlock() instanceof ChestBlock)) {
                continue;
            }

            Optional<LockRecord> lockOpt = LockService.findLock(level, adjacentPos);
            if (lockOpt.isEmpty()) {
                continue;
            }

            LockRecord lock = lockOpt.get();
            if (!AccessControlService.canManage(player, lock)) {
                player.sendSystemMessage(Component.literal(
                    "You cannot place a chest next to someone else's locked chest."
                ));
                player.containerMenu.sendAllDataToRemote();
                return InteractionResult.FAIL;
            }

            // server.execute would run inline (we are on the server thread) and
            // see the world before vanilla places the chest; defer a full tick.
            var server = level.getServer();
            server.schedule(new TickTask(
                server.getTickCount() + 1,
                () -> updateLockForExtendedChest(level, placementPos, lock)
            ));
        }

        return InteractionResult.PASS;
    }

    private static void updateLockForExtendedChest(ServerLevel level, BlockPos newChestPos, LockRecord existingLock) {
        Set<BlockPos> newContainerGroup = ContainerUtils.getContainerGroup(level, newChestPos);

        // The new chest may have joined a different neighbour, or none at all
        if (newContainerGroup.size() <= existingLock.getContainerPositions().size()
            || !newContainerGroup.containsAll(existingLock.getContainerPositions())) {
            return;
        }

        if (LockState.get(level.getServer()).replaceLock(existingLock, existingLock.withContainerPositions(newContainerGroup))) {
            PrivateChests.LOGGER.info(
                "Updated lock at {} - chest extended from {} to {} positions",
                existingLock.getSignPos(),
                existingLock.getContainerPositions().size(),
                newContainerGroup.size()
            );
        }
    }
}
