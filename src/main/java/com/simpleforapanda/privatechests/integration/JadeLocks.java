package com.simpleforapanda.privatechests.integration;

import com.simpleforapanda.privatechests.PrivateChests;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.ChestBlock;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.JadeIds;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.view.IServerExtensionProvider;
import snownee.jade.api.view.ViewGroup;

import java.util.List;
import java.util.Optional;

/**
 * Lock info in Jade. Players don't have this mod, so their Jade can't show a line of our
 * own and never asks for it. It does ask for the items, and that is where this hooks in:
 * it withholds them and puts the lock in the container's name, which every Jade shows.
 */
@WailaPlugin
public class JadeLocks implements IWailaPlugin, IServerExtensionProvider<ItemStack> {
    private static final Identifier ID = Identifier.fromNamespaceAndPath(PrivateChests.MOD_ID, "locks");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerItemStorage(this, ChestBlock.class);
        registration.registerItemStorage(this, BarrelBlock.class);
    }

    @Override
    public Identifier getUid() {
        return ID;
    }

    /** Jade asks its own provider for the items only if this returns null. */
    @Override
    public List<ViewGroup<ItemStack>> getGroups(Accessor<?> accessor) {
        if (!(accessor instanceof BlockAccessor block)) {
            return null;
        }
        Optional<LockOverlay> lock = LockOverlay.find(block.getPlayer(), block.getLevel(), block.getPosition());
        if (lock.isEmpty()) {
            return null;
        }

        Component name = LockOverlay.customName(block.getLevel(), block.getPosition()).orElseGet(block.getBlock()::getName);
        Component nameWithLock = Component.empty().append(name).append(" (" + lock.get().label() + ")");
        block.getServerData().put(JadeIds.CORE_OBJECT_NAME.toString(),
            block.encodeAsNbt(ComponentSerialization.STREAM_CODEC, nameWithLock));
        return lock.get().canOpen() ? null : List.of();
    }
}
