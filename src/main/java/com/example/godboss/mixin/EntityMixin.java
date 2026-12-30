package com.example.godboss.mixin;

import com.example.godboss.api.IForceErasable;
import com.example.godboss.api.IRemovalGuard;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 1) Closes the one gap Java overrides cannot: Entity#setRemoved is final, so other mods could remove a protected boss with it.
 * 2) Gives every Entity the godboss$forceErase() entry point used by the Sword of Cosmos and the erasure skills.
 */
@Mixin(Entity.class)
public abstract class EntityMixin implements IForceErasable {
    @Shadow
    public abstract void setRemoved(Entity.RemovalReason reason);

    @Inject(method = "setRemoved", at = @At("HEAD"), cancellable = true)
    private void godboss$guardSetRemoved(Entity.RemovalReason reason, CallbackInfo ci) {
        if (this instanceof IRemovalGuard guard && guard.godboss$blocksRemoval(reason)) {
            guard.godboss$onBlockedRemoval();
            ci.cancel();
        }
    }

    @Override
    public void godboss$forceErase() {
        Entity self = (Entity) (Object) this;
        if (!self.level().isClientSide) {
            self.setInvulnerable(false);
            this.setRemoved(Entity.RemovalReason.KILLED);
        }
    }
}
