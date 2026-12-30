package com.simpleforapanda.privatechests.integration;

import mcp.mobius.waila.api.ICommonRegistrar;
import mcp.mobius.waila.api.IDataProvider;
import mcp.mobius.waila.api.IDataWriter;
import mcp.mobius.waila.api.IPluginConfig;
import mcp.mobius.waila.api.IServerAccessor;
import mcp.mobius.waila.api.IWailaCommonPlugin;
import mcp.mobius.waila.api.data.ItemData;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;

/**
 * Lock info in WTHIT. Players don't have this mod, so the lock is sent as the name of the
 * container, which every WTHIT shows: "Locked by Alex (Chest)".
 */
public class WthitLocks implements IWailaCommonPlugin, IDataProvider<BlockEntity> {
    /** Where WTHIT itself puts the name; not part of its API. */
    private static final String CUSTOM_NAME = "customName";

    /** After WTHIT has set the container's own name (1000), before it adds the items (1100 and up). */
    private static final int PRIORITY = 1050;

    @Override
    public void register(ICommonRegistrar registrar) {
        registrar.blockData(this, ChestBlockEntity.class, PRIORITY);
        registrar.blockData(this, BarrelBlockEntity.class, PRIORITY);
    }

    @Override
    public void appendData(IDataWriter data, IServerAccessor<BlockEntity> accessor, IPluginConfig config) {
        BlockPos pos = accessor.getTarget().getBlockPos();
        LockOverlay.find(accessor.getPlayer(), accessor.getLevel(), pos).ifPresent(lock -> {
            String name = LockOverlay.customName(accessor.getLevel(), pos).map(custom -> custom.getString() + " - ").orElse("");
            data.raw().putString(CUSTOM_NAME, name + lock.label());
            if (!lock.canOpen()) {
                data.blockAll(ItemData.TYPE);
            }
        });
    }
}
