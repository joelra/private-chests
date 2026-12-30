package com.simpleforapanda.privatechests.gametest;

import com.simpleforapanda.privatechests.integration.LockOverlay;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;

import java.util.Optional;

import static com.simpleforapanda.privatechests.gametest.GameTestFixtures.ABSENT_OWNER;
import static com.simpleforapanda.privatechests.gametest.GameTestFixtures.lockDirectly;

/** What the overlay mods are told, whichever of them there are for this Minecraft version. */
public class LockOverlayGameTest {
    @GameTest
    public void strangersLearnTheOwnerButMayNotLookInside(GameTestHelper helper) {
        BlockPos barrel = new BlockPos(2, 1, 2);
        helper.setBlock(barrel, Blocks.BARREL);
        lockDirectly(helper, barrel, ABSENT_OWNER, "Alex");

        Optional<LockOverlay> overlay = LockOverlay.find(
            helper.makeMockServerPlayerInLevel(), helper.getLevel(), helper.absolutePos(barrel));
        if (!overlay.equals(Optional.of(new LockOverlay("Locked by Alex", false)))) {
            helper.fail("Unexpected overlay: " + overlay);
        }
        helper.succeed();
    }
}
