package com.simpleforapanda.privatechests.gametest;

import com.simpleforapanda.privatechests.model.LockRecord;
import com.simpleforapanda.privatechests.service.AccessControlService;
import com.simpleforapanda.privatechests.service.ProtectionService;
import com.simpleforapanda.privatechests.service.SignEditService;
import com.simpleforapanda.privatechests.util.SignUtils;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.NameAndId;
import net.minecraft.server.players.UserBanListEntry;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Date;
import java.util.Set;
import java.util.UUID;

import static com.simpleforapanda.privatechests.gametest.GameTestFixtures.ABSENT_OWNER;
import static com.simpleforapanda.privatechests.gametest.GameTestFixtures.editSign;
import static com.simpleforapanda.privatechests.gametest.GameTestFixtures.editSignWithoutPermission;
import static com.simpleforapanda.privatechests.gametest.GameTestFixtures.lockAt;
import static com.simpleforapanda.privatechests.gametest.GameTestFixtures.lockDirectly;
import static com.simpleforapanda.privatechests.gametest.GameTestFixtures.lockState;
import static com.simpleforapanda.privatechests.gametest.GameTestFixtures.placeSign;
import static com.simpleforapanda.privatechests.gametest.GameTestFixtures.strangerCanOpen;

/**
 * Regression tests for locks getting lost, left behind or created when they should not be.
 */
public class LockConsistencyGameTest {

    private static final BlockPos CHEST_REL = new BlockPos(2, 1, 2);
    private static final BlockPos SIGN_REL = CHEST_REL.east();

    private static ServerPlayer lockChest(GameTestHelper helper) {
        helper.setBlock(CHEST_REL, Blocks.CHEST);
        placeSign(helper, SIGN_REL, Direction.EAST);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        editSign(helper, SIGN_REL, owner, "[private]");
        return owner;
    }

    private static String firstLine(GameTestHelper helper, BlockPos signRel) {
        return SignUtils.getLine(helper.getBlockEntity(signRel, SignBlockEntity.class), true, 0);
    }

    @GameTest
    public void refusedSignEditCannotCreateLock(GameTestHelper helper) {
        // A modified client can send sign text for signs it never opened, or that are waxed
        helper.setBlock(CHEST_REL, Blocks.CHEST);
        placeSign(helper, SIGN_REL, Direction.EAST);
        ServerPlayer cheater = helper.makeMockServerPlayerInLevel();

        editSignWithoutPermission(helper, SIGN_REL, cheater, "[private]");
        if (lockAt(helper, CHEST_REL).isPresent()) {
            helper.fail("An edit vanilla refuses must not lock the container");
            return;
        }

        helper.getBlockEntity(SIGN_REL, SignBlockEntity.class).setWaxed(true);
        editSign(helper, SIGN_REL, cheater, "[private]");
        if (lockAt(helper, CHEST_REL).isPresent()) {
            helper.fail("Editing a waxed sign must not lock the container");
            return;
        }
        helper.succeed();
    }

    @GameTest
    public void deniedSignEditFreesTheSign(GameTestHelper helper) {
        lockChest(helper);
        editSign(helper, SIGN_REL, helper.makeMockServerPlayerInLevel(), "hacked");

        if (helper.getBlockEntity(SIGN_REL, SignBlockEntity.class).getPlayerWhoMayEdit() != null) {
            helper.fail("A denied editor must not keep the sign reserved");
            return;
        }
        helper.succeed();
    }

    @GameTest(maxTicks = 60)
    public void chestJoiningAnotherNeighbourKeepsLock(GameTestHelper helper) {
        placeBetweenTwoChests(helper, false);
    }

    @GameTest(maxTicks = 60)
    public void chestJoiningOneOfTwoLockedNeighboursKeepsBothLocks(GameTestHelper helper) {
        placeBetweenTwoChests(helper, true);
    }

    private static void placeBetweenTwoChests(GameTestHelper helper, boolean lockPartner) {
        BlockPos lockedRel = new BlockPos(2, 1, 3);
        BlockPos middleRel = lockedRel.east();
        BlockPos partnerRel = middleRel.east();
        BlockState chest = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
        helper.setBlock(middleRel.below(), Blocks.STONE);
        helper.setBlock(lockedRel, chest);
        helper.setBlock(partnerRel, chest);
        placeSign(helper, lockedRel.west(), Direction.WEST);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        editSign(helper, lockedRel.west(), owner, "[private]");
        if (lockPartner) {
            placeSign(helper, partnerRel.east(), Direction.EAST);
            editSign(helper, partnerRel.east(), owner, "[private]");
        }

        // Looking south places a north-facing chest, which prefers its eastern neighbour
        owner.setYRot(0);
        ItemStack stack = new ItemStack(Items.CHEST);
        owner.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos floor = helper.absolutePos(middleRel.below());
        owner.gameMode.useItemOn(owner, helper.getLevel(), stack, InteractionHand.MAIN_HAND,
            new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false));

        helper.runAfterDelay(10, () -> {
            BlockState partner = helper.getLevel().getBlockState(helper.absolutePos(partnerRel));
            if (partner.getValue(BlockStateProperties.CHEST_TYPE) == ChestType.SINGLE) {
                helper.fail("Setup: the new chest should have joined the eastern chest");
            } else if (strangerCanOpen(helper, lockedRel)) {
                helper.fail("Placing a chest that joins another neighbour must not unlock this one");
            } else if (strangerCanOpen(helper, middleRel) == lockPartner) {
                helper.fail("The new double chest should be locked only if its other half was");
            } else if (lockState(helper).countLocksForPlayer(owner.getUUID()) != (lockPartner ? 2 : 1)) {
                helper.fail("The owner's lock count should not change");
            } else {
                helper.succeed();
            }
        });
    }

    @GameTest
    public void breakingDormantSignForgetsIt(GameTestHelper helper) {
        ServerPlayer owner = lockChest(helper);
        BlockPos dormantRel = CHEST_REL.north();
        placeSign(helper, dormantRel, Direction.NORTH);
        editSign(helper, dormantRel, owner, "[private]");
        owner.gameMode.destroyBlock(helper.absolutePos(dormantRel));
        owner.gameMode.destroyBlock(helper.absolutePos(SIGN_REL));

        if (lockState(helper).getDormantSign(helper.getLevel(), helper.absolutePos(dormantRel)).isPresent()) {
            helper.fail("Breaking a dormant sign should remove its record");
            return;
        }
        assertNewPlayerCanUseSpot(helper, dormantRel);
    }

    @GameTest
    public void dormantRecordOfVanishedSignIsIgnored(GameTestHelper helper) {
        // Signs also disappear without a break event, e.g. when their chest is removed
        ServerPlayer owner = lockChest(helper);
        BlockPos dormantRel = CHEST_REL.north();
        placeSign(helper, dormantRel, Direction.NORTH);
        editSign(helper, dormantRel, owner, "[private]");
        owner.gameMode.destroyBlock(helper.absolutePos(SIGN_REL));
        helper.setBlock(dormantRel, Blocks.AIR);

        assertNewPlayerCanUseSpot(helper, dormantRel);
    }

    private static void assertNewPlayerCanUseSpot(GameTestHelper helper, BlockPos signRel) {
        placeSign(helper, signRel, Direction.NORTH);
        ServerPlayer newcomer = helper.makeMockServerPlayerInLevel();
        editSign(helper, signRel, newcomer, "my sign");
        if (!"my sign".equals(firstLine(helper, signRel))) {
            helper.fail("Another player should be able to write on their own new sign here");
        } else if (!newcomer.gameMode.destroyBlock(helper.absolutePos(signRel))) {
            helper.fail("Another player should be able to break their own new sign here");
        } else {
            helper.succeed();
        }
    }

    @GameTest
    public void reactivatedSignKeepsItsListedUsers(GameTestHelper helper) {
        ServerPlayer owner = lockChest(helper);
        BlockPos dormantRel = CHEST_REL.north();
        placeSign(helper, dormantRel, Direction.NORTH);
        editSign(helper, dormantRel, owner, "[private]", "Alice");
        owner.gameMode.destroyBlock(helper.absolutePos(SIGN_REL));
        SignEditService.reactivateDormantSign(owner, helper.getLevel(), helper.absolutePos(dormantRel));

        if (!lockAt(helper, CHEST_REL).map(LockRecord::getAllowedUsers).orElse(Set.of()).equals(Set.of("Alice"))) {
            helper.fail("Players listed on the front of a dormant sign should have access once it is reactivated");
            return;
        }
        helper.succeed();
    }

    @GameTest
    public void lockWithoutSignProtectsNothing(GameTestHelper helper) {
        // Opening always ignored such locks; breaking and hoppers did not
        helper.setBlock(CHEST_REL, Blocks.CHEST);
        lockDirectly(helper, CHEST_REL, ABSENT_OWNER, "X");
        helper.setBlock(CHEST_REL.north(), Blocks.AIR);

        if (ProtectionService.isAutomationBlocked(helper.getLevel(), helper.absolutePos(CHEST_REL))) {
            helper.fail("Automation should not be blocked once the sign is gone");
        } else if (!helper.makeMockServerPlayerInLevel().gameMode.destroyBlock(helper.absolutePos(CHEST_REL))) {
            helper.fail("The chest should be breakable once the sign is gone");
        } else {
            helper.succeed();
        }
    }

    private static ServerPlayer lockDoubleChest(GameTestHelper helper) {
        BlockState chest = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, Direction.NORTH);
        helper.setBlock(CHEST_REL, chest.setValue(BlockStateProperties.CHEST_TYPE, ChestType.LEFT));
        helper.setBlock(CHEST_REL.east(), chest.setValue(BlockStateProperties.CHEST_TYPE, ChestType.RIGHT));
        placeSign(helper, CHEST_REL.west(), Direction.WEST);
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        editSign(helper, CHEST_REL.west(), owner, "[private]");
        return owner;
    }

    @GameTest
    public void breakingSignlessHalfKeepsOtherHalfLocked(GameTestHelper helper) {
        ServerPlayer owner = lockDoubleChest(helper);
        owner.gameMode.destroyBlock(helper.absolutePos(CHEST_REL.east()));

        if (strangerCanOpen(helper, CHEST_REL)) {
            helper.fail("The half that still has the sign should stay locked");
        } else if (lockAt(helper, CHEST_REL.east()).isPresent()) {
            helper.fail("The broken half should no longer be part of the lock");
        } else {
            helper.succeed();
        }
    }

    @GameTest
    public void breakingSignedHalfRemovesLock(GameTestHelper helper) {
        ServerPlayer owner = lockDoubleChest(helper);
        owner.gameMode.destroyBlock(helper.absolutePos(CHEST_REL));

        if (lockAt(helper, CHEST_REL).isPresent() || lockAt(helper, CHEST_REL.east()).isPresent()) {
            helper.fail("Without its sign the remaining half should not stay locked");
            return;
        }
        helper.succeed();
    }

    @GameTest
    public void bannedOwnersSignCanBeBroken(GameTestHelper helper) {
        helper.setBlock(CHEST_REL, Blocks.CHEST);
        UUID banned = UUID.randomUUID();
        lockDirectly(helper, CHEST_REL, banned, "BannedSignOwner");
        helper.getLevel().getServer().getPlayerList().getBans()
            .add(new UserBanListEntry(new NameAndId(banned, "BannedSignOwner")));

        BlockPos signAbs = helper.absolutePos(CHEST_REL.north());
        ServerPlayer stranger = helper.makeMockServerPlayerInLevel();
        stranger.setPos(Vec3.atCenterOf(signAbs));
        stranger.gameMode.handleBlockBreakAction(signAbs, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,
            Direction.NORTH, helper.getLevel().getMaxY(), 1);

        if (!helper.getLevel().getBlockState(signAbs).isAir()) {
            helper.fail("The sign of a banned owner should be breakable");
        } else if (lockAt(helper, CHEST_REL).isPresent()) {
            helper.fail("Breaking it should remove the lock");
        } else {
            helper.succeed();
        }
    }

    @GameTest
    public void expiredBanRestoresProtection(GameTestHelper helper) {
        helper.setBlock(CHEST_REL, Blocks.CHEST);
        UUID owner = UUID.randomUUID();
        lockDirectly(helper, CHEST_REL, owner, "WasBanned");
        Date past = new Date(System.currentTimeMillis() - 60_000);
        helper.getLevel().getServer().getPlayerList().getBans()
            .add(new UserBanListEntry(new NameAndId(owner, "WasBanned"), past, "test", past, "test"));

        if (strangerCanOpen(helper, CHEST_REL)) {
            helper.fail("Protection should be back once the owner's ban has run out");
            return;
        }
        helper.succeed();
    }

    @GameTest
    public void breakPacketCannotLoadChunks(GameTestHelper helper) {
        BlockPos farAway = new BlockPos(155_000, 64, 150_000);
        helper.makeMockServerPlayerInLevel().connection.handlePlayerAction(new ServerboundPlayerActionPacket(
            ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, farAway, Direction.UP, 1));

        if (helper.getLevel().hasChunkAt(farAway)) {
            helper.fail("A break packet for a far away block must not load its chunk");
            return;
        }
        helper.succeed();
    }
}
