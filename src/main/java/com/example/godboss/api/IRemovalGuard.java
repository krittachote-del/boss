package com.example.godboss.api;

import net.minecraft.world.entity.Entity;

/** Implemented by this mod's own protected entities; EntityMixin consults it before Entity#setRemoved (which is final and cannot be overridden). */
public interface IRemovalGuard {
    boolean godboss$blocksRemoval(Entity.RemovalReason reason);

    void godboss$onBlockedRemoval();
}
