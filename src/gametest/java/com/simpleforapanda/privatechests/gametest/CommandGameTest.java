package com.simpleforapanda.privatechests.gametest;

import com.simpleforapanda.privatechests.model.AccessMode;
import com.simpleforapanda.privatechests.model.ContainerKind;
import com.simpleforapanda.privatechests.model.LockRecord;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.commands.CommandSource;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static com.simpleforapanda.privatechests.gametest.GameTestFixtures.lockState;

/**
 * In-world tests for the commands' output, and that they never load chunks.
 */
public class CommandGameTest {

    private static String run(GameTestHelper helper, ServerPlayer player, String command) {
        List<String> lines = new ArrayList<>();
        CommandSource capture = new CommandSource() {
            @Override
            public void sendSystemMessage(Component message) {
                lines.add(message.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        helper.getLevel().getServer().getCommands()
            .performPrefixedCommand(player.createCommandSourceStack().withSource(capture), command);
        return String.join("\n", lines);
    }

    @GameTest
    public void lockInfoCannotLoadChunks(GameTestHelper helper) {
        BlockPos farAway = new BlockPos(151_000, 64, 150_000);
        String output = run(helper, helper.makeMockServerPlayerInLevel(), "lock info 151000 64 150000");

        if (helper.getLevel().hasChunkAt(farAway)) {
            helper.fail("/lock info must not load chunks at arbitrary coordinates");
        } else if (!output.equals("No lock found at 151000, 64, 150000")) {
            helper.fail("Unexpected output: " + output);
        } else {
            helper.succeed();
        }
    }

    @GameTest
    public void lockCommandsDescribeDistantLocksFromSavedData(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        BlockPos chest = new BlockPos(153_000, 64, 150_000);
        LockRecord netherLock = new LockRecord(Level.NETHER, player.getUUID(), "P", chest.north(),
            Set.of(chest, chest.east()), AccessMode.PRIVATE, Set.of()).withContainerKind(ContainerKind.CHEST);
        LockRecord localLock = new LockRecord(helper.getLevel().dimension(), player.getUUID(), "P", chest.south(1000).north(),
            Set.of(chest.south(1000)), AccessMode.PRIVATE, Set.of()).withContainerKind(ContainerKind.BARREL);
        lockState(helper).addLock(netherLock);
        lockState(helper).addLock(localLock);
        String list = run(helper, player, "lock list");
        String info = run(helper, player, "lock info 153000 64 151000");
        lockState(helper).removeLock(netherLock);
        lockState(helper).removeLock(localLock);

        if (helper.getLevel().hasChunkAt(chest) || helper.getLevel().hasChunkAt(chest.south(1000))) {
            helper.fail("Describing locks must not load their chunks");
        } else if (!list.contains("Double Chest at 153000, 64, 150000 (minecraft:the_nether)") || !list.contains("Barrel at 153000, 64, 151000 |")) {
            helper.fail("Unexpected /lock list output: " + list);
        } else if (!info.contains("Container: Barrel")) {
            helper.fail("Unexpected /lock info output: " + info);
        } else {
            helper.succeed();
        }
    }
}
