package com.simpleforapanda.privatechests.mixin;

import com.simpleforapanda.privatechests.service.ProtectionService;
import net.minecraft.world.entity.ai.behavior.TransportItemsBetweenContainers;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Mixin to keep copper golems from taking items out of, or putting items into, locked chests,
 * when {@code blockGolemsAndCrafters} is on.
 */
@Mixin(TransportItemsBetweenContainers.class)
public abstract class CopperGolemTransportMixin {

    /**
     * Never pick a locked chest as the next target.
     */
    @Inject(method = "isContainerLocked", at = @At("HEAD"), cancellable = true)
    private void onIsContainerLocked(
        TransportItemsBetweenContainers.TransportItemTarget target,
        CallbackInfoReturnable<Boolean> cir
    ) {
        Level level = target.blockEntity().getLevel();
        if (level != null && ProtectionService.isGolemOrCrafterBlocked(level, target.pos())) {
            cir.setReturnValue(true);
        }
    }

    /**
     * Give up on a chest that gets locked while the golem is already on its way.
     */
    @Inject(method = "isTargetBlocked", at = @At("HEAD"), cancellable = true)
    private void onIsTargetBlocked(
        Level level,
        TransportItemsBetweenContainers.TransportItemTarget target,
        CallbackInfoReturnable<Boolean> cir
    ) {
        if (ProtectionService.isGolemOrCrafterBlocked(level, target.pos())) {
            cir.setReturnValue(true);
        }
    }
}
