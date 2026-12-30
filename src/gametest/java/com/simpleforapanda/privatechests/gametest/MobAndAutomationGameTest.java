package com.simpleforapanda.privatechests.gametest;

import com.simpleforapanda.privatechests.PrivateChests;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.FrontAndTop;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import static com.simpleforapanda.privatechests.gametest.GameTestFixtures.ABSENT_OWNER;
import static com.simpleforapanda.privatechests.gametest.GameTestFixtures.lockDirectly;

/**
 * In-world tests for mobs and machines that used to get at locked containers. Each
 * has an unlocked control, proving the mob or machine really did its thing.
 *
 * <p>Tests that turn golem and crafter blocking on have their own environment, because
 * the setting is shared and tests with the same environment run at the same time.
 */
public class MobAndAutomationGameTest {

    private static EntityType<?> entityType(String id) {
        return BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.parse("minecraft:" + id));
    }

    private static ChestBlockEntity chest(GameTestHelper helper, BlockPos rel) {
        return helper.getBlockEntity(rel, ChestBlockEntity.class);
    }

    private static boolean isAir(GameTestHelper helper, BlockPos rel) {
        return helper.getLevel().getBlockState(helper.absolutePos(rel)).isAir();
    }

    private static void buildPen(GameTestHelper helper) {
        for (int x = 0; x < 8; x++) {
            for (int z = 0; z < 8; z++) {
                boolean wall = x == 0 || z == 0 || x == 7 || z == 7;
                for (int y = 0; y <= (wall ? 3 : 0); y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
                }
            }
        }
    }

    @GameTest(maxTicks = 1200)
    public void copperGolemCanUseLockedChestsByDefault(GameTestHelper helper) {
        PrivateChests.getConfig().blockGolemsAndCrafters = false;
        buildPen(helper);
        BlockPos source = new BlockPos(3, 1, 3);
        BlockPos target = new BlockPos(5, 1, 3);
        helper.setBlock(source, BuiltInRegistries.BLOCK.getValue(Identifier.parse("minecraft:copper_chest")));
        helper.setBlock(target, Blocks.CHEST);
        chest(helper, source).setItem(0, new ItemStack(Items.DIAMOND, 16));
        lockDirectly(helper, source, ABSENT_OWNER, "X");
        lockDirectly(helper, target, ABSENT_OWNER, "X");

        helper.spawn(entityType("copper_golem"), new BlockPos(4, 1, 4));

        helper.succeedWhen(() -> helper.assertTrue(chest(helper, target).getItem(0).is(Items.DIAMOND),
            "The copper golem should have moved the diamonds"));
    }

    @GameTest(maxTicks = 100)
    public void crafterCanInsertIntoLockedChestByDefault(GameTestHelper helper) {
        PrivateChests.getConfig().blockGolemsAndCrafters = false;
        BlockPos lockedChest = new BlockPos(2, 1, 2);
        helper.setBlock(lockedChest, Blocks.CHEST);
        helper.setBlock(lockedChest.west(), Blocks.CRAFTER.defaultBlockState()
            .setValue(BlockStateProperties.ORIENTATION, FrontAndTop.EAST_UP));
        helper.getBlockEntity(lockedChest.west(), CrafterBlockEntity.class).setItem(0, new ItemStack(Items.OAK_LOG));
        lockDirectly(helper, lockedChest, ABSENT_OWNER, "X");
        helper.pulseRedstone(lockedChest.west().above(), 4);

        helper.succeedWhen(() -> helper.assertTrue(!chest(helper, lockedChest).isEmpty(),
            "The crafter should have filled the locked chest"));
    }

    @GameTest(environment = "private-chests-gametest:golems_and_crafters_blocked", maxTicks = 1200)
    public void copperGolemLeavesLockedChestsAloneWhenBlocked(GameTestHelper helper) {
        PrivateChests.getConfig().blockGolemsAndCrafters = true;
        buildPen(helper);
        Block copperChest = BuiltInRegistries.BLOCK.getValue(Identifier.parse("minecraft:copper_chest"));
        BlockPos lockedSource = new BlockPos(3, 1, 3);
        BlockPos lockedTarget = new BlockPos(5, 1, 3);
        BlockPos openSource = new BlockPos(1, 1, 6);
        BlockPos openTarget = new BlockPos(6, 1, 6);
        helper.setBlock(lockedSource, copperChest);
        helper.setBlock(openSource, copperChest);
        helper.setBlock(lockedTarget, Blocks.CHEST);
        helper.setBlock(openTarget, Blocks.CHEST);
        chest(helper, lockedSource).setItem(0, new ItemStack(Items.DIAMOND, 16));
        chest(helper, openSource).setItem(0, new ItemStack(Items.EMERALD, 16));
        lockDirectly(helper, lockedSource, ABSENT_OWNER, "X");
        lockDirectly(helper, lockedTarget, ABSENT_OWNER, "X");

        // Golems go for the nearest chest first, so the locked ones are the closest
        helper.spawn(entityType("copper_golem"), new BlockPos(4, 1, 4));

        helper.onEachTick(() -> {
            if (chest(helper, lockedSource).getItem(0).getCount() != 16) {
                helper.fail("A copper golem took items from a locked copper chest");
            } else if (!chest(helper, lockedTarget).isEmpty()) {
                helper.fail("A copper golem put items into a locked chest");
            } else if (chest(helper, openTarget).getItem(0).is(Items.EMERALD)) {
                helper.succeed();
            }
        });
    }

    @GameTest(environment = "private-chests-gametest:golems_and_crafters_blocked", maxTicks = 100)
    public void crafterCannotInsertIntoLockedChestWhenBlocked(GameTestHelper helper) {
        PrivateChests.getConfig().blockGolemsAndCrafters = true;
        BlockPos lockedChest = new BlockPos(2, 1, 2);
        BlockPos openChest = new BlockPos(2, 1, 5);
        for (BlockPos chestRel : new BlockPos[]{lockedChest, openChest}) {
            helper.setBlock(chestRel, Blocks.CHEST);
            helper.setBlock(chestRel.west(), Blocks.CRAFTER.defaultBlockState()
                .setValue(BlockStateProperties.ORIENTATION, FrontAndTop.EAST_UP));
            helper.getBlockEntity(chestRel.west(), CrafterBlockEntity.class).setItem(0, new ItemStack(Items.OAK_LOG));
        }
        lockDirectly(helper, lockedChest, ABSENT_OWNER, "X");
        helper.pulseRedstone(lockedChest.west().above(), 4);
        helper.pulseRedstone(openChest.west().above(), 4);

        helper.runAfterDelay(30, () -> {
            if (chest(helper, openChest).isEmpty()) {
                helper.fail("Control: the crafter should have filled the unlocked chest");
            } else if (!chest(helper, lockedChest).isEmpty()) {
                helper.fail("Crafter inserted into a locked chest");
            } else if (helper.getBlockEntity(lockedChest.west(), CrafterBlockEntity.class).isEmpty()) {
                helper.fail("Crafter should have kept its ingredients");
            } else {
                helper.succeed();
            }
        });
    }

    @GameTest(maxTicks = 100)
    public void witherCannotBreakLockedContainer(GameTestHelper helper) {
        BlockPos center = new BlockPos(4, 1, 4);
        BlockPos locked = center.west();
        BlockPos open = center.east();
        helper.setBlock(center.below(), Blocks.BEDROCK);
        helper.setBlock(locked, Blocks.BARREL);
        helper.setBlock(open, Blocks.BARREL);
        lockDirectly(helper, locked, ABSENT_OWNER, "X");

        ServerLevel level = helper.getLevel();
        WitherBoss wither = (WitherBoss) (Entity) helper.spawn(entityType("wither"), center);
        // Withers smash all blocks around them, in one go, about a second after being hurt
        wither.hurtServer(level, level.damageSources().generic(), 1.0F);

        Vec3 start = wither.position();
        helper.onEachTick(() -> {
            // Left alone it wanders off before smashing, or shoots at mobs in other tests
            wither.setPos(start);
            wither.setDeltaMovement(Vec3.ZERO);
            wither.setTarget(null);
            wither.setAlternativeTarget(1, 0);
            wither.setAlternativeTarget(2, 0);

            if (isAir(helper, locked) || isAir(helper, locked.north())) {
                wither.discard();
                helper.fail("The wither broke a locked barrel or its sign");
            } else if (isAir(helper, open)) {
                wither.discard();
                helper.succeed();
            }
        });
    }

    @GameTest
    public void enderDragonCannotRemoveLockedContainer(GameTestHelper helper) throws ReflectiveOperationException {
        BlockPos locked = new BlockPos(2, 1, 2);
        BlockPos open = new BlockPos(4, 1, 2);
        helper.setBlock(locked, Blocks.CHEST);
        helper.setBlock(open, Blocks.CHEST);
        lockDirectly(helper, locked, ABSENT_OWNER, "X");

        // Flying a real dragon through a test is unwieldy; run its collision step directly
        ServerLevel level = helper.getLevel();
        Entity dragon = entityType("ender_dragon").create(level, EntitySpawnReason.COMMAND);
        var checkWalls = EnderDragon.class.getDeclaredMethod("checkWalls", ServerLevel.class, AABB.class);
        checkWalls.setAccessible(true);
        for (BlockPos rel : new BlockPos[]{locked, locked.north(), open}) {
            checkWalls.invoke(dragon, level, new AABB(helper.absolutePos(rel)).deflate(0.1));
        }

        if (!isAir(helper, open)) {
            helper.fail("Control: the dragon should have removed the unlocked chest");
        } else if (isAir(helper, locked) || isAir(helper, locked.north())) {
            helper.fail("The dragon removed a locked chest or its sign");
        } else {
            helper.succeed();
        }
    }
}
