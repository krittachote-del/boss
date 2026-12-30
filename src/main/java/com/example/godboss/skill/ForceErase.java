package com.example.godboss.skill;

import com.example.godboss.GodBossMod;
import com.example.godboss.api.IForceErasable;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.entity.EntityInLevelCallback;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;

/**
 * The erasure ladder, for entities that were written never to die:
 *
 *   prepare()  (immediately, nothing is removed yet)
 *     1. setInvulnerable(false), strip every effect and absorption
 *     2. force the synced health value (LivingEntity.DATA_HEALTH_ID) to 0 by reflection, then setHealth(0)
 *   execute()  (END of the level tick, via TerminationQueue - never while a damage loop or the entity list is being iterated)
 *     3. kill()                                   - what /kill does
 *     4. godboss$forceErase()                     - Mixin entry point: Entity#setRemoved(KILLED), skipping subclass overrides
 *        (plain setRemoved(KILLED) if the mixin is not present)
 *     5. invalidateCaps()                         - drop capability references
 *     6. EntityInLevelCallback.onRemove(KILLED)   - 1.20.1 keeps entities in the level's section storage, not in the chunk,
 *                                                   so this is the equivalent of "remove it from its chunk" if it is still tracked
 *     7. AntiRespawn                              - if steps 4-6 were needed, the same entity type may not re-enter nearby for 10 s
 */
public final class ForceErase {
    private static EntityDataAccessor<Float> healthAccessor;
    private static boolean healthLooked;
    private static Field callbackField;
    private static boolean callbackLooked;

    private ForceErase() {}

    // ------------------------------------------------------------------ steps 1-2
    public static void prepare(Entity e) {
        try { e.setInvulnerable(false); } catch (Throwable t) { debug("setInvulnerable", t); }
        if (!(e instanceof LivingEntity le)) return;
        try { le.removeAllEffects(); le.setAbsorptionAmount(0.0F); } catch (Throwable t) { debug("effects", t); }
        try {
            EntityDataAccessor<Float> acc = healthAccessor();
            if (acc != null) le.getEntityData().set(acc, 0.0F);                    // the network-level health value
        } catch (Throwable t) { debug("DATA_HEALTH_ID", t); }
        try { le.setHealth(0.0F); } catch (Throwable t) { debug("setHealth", t); }
    }

    @SuppressWarnings("unchecked")
    private static EntityDataAccessor<Float> healthAccessor() {
        if (healthLooked) return healthAccessor;
        healthLooked = true;
        try {
            // found by type, not by name, so it works with Mojang names (dev) and SRG names (production) alike
            for (Field f : LivingEntity.class.getDeclaredFields()) {
                if (Modifier.isStatic(f.getModifiers()) && f.getType() == EntityDataAccessor.class
                        && f.getGenericType() instanceof ParameterizedType pt && pt.getActualTypeArguments()[0] == Float.class) {
                    f.setAccessible(true);
                    healthAccessor = (EntityDataAccessor<Float>) f.get(null);
                    break;
                }
            }
        } catch (Throwable t) { debug("health accessor lookup", t); }
        return healthAccessor;
    }

    // ------------------------------------------------------------------ steps 3-7
    public static void execute(ServerLevel level, Entity e) {
        if (e.isRemoved()) return;
        boolean escalated = false;
        try { e.kill(); } catch (Throwable t) { debug("kill", t); }
        if (!e.isRemoved()) {
            escalated = true;
            try {
                ((IForceErasable) e).godboss$forceErase();
            } catch (Throwable t) {                                               // mixin missing / refused: go straight to setRemoved
                try { e.setRemoved(Entity.RemovalReason.KILLED); } catch (Throwable t2) { debug("setRemoved", t2); }
            }
            try { e.invalidateCaps(); } catch (Throwable t) { debug("invalidateCaps", t); }
        }
        if (e.isRemoved() && level.getEntity(e.getUUID()) != null) {              // flagged removed but still tracked by the level
            escalated = true;
            try {
                Field f = callbackField();
                if (f != null && f.get(e) instanceof EntityInLevelCallback cb) cb.onRemove(Entity.RemovalReason.KILLED);
            } catch (Throwable t) { debug("levelCallback", t); }
        }
        if (escalated) AntiRespawn.register(level, e);
    }

    private static Field callbackField() {
        if (callbackLooked) return callbackField;
        callbackLooked = true;
        try {
            for (Field f : Entity.class.getDeclaredFields()) {
                if (f.getType() == EntityInLevelCallback.class) { f.setAccessible(true); callbackField = f; break; }
            }
        } catch (Throwable t) { debug("callback lookup", t); }
        return callbackField;
    }

    private static void debug(String what, Throwable t) {
        GodBossMod.LOGGER.debug("ForceErase: {} failed: {}", what, t.toString());
    }
}
