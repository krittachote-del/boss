package com.example.godboss.api;

/**
 * Injected into net.minecraft.world.entity.Entity by EntityMixin (interface injection).
 * Calls the lowest-level removal, skipping every override a subclass may have written for remove()/discard()/kill().
 */
public interface IForceErasable {
    void godboss$forceErase();
}
