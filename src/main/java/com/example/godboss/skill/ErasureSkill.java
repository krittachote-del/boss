package com.example.godboss.skill;

import com.example.godboss.config.GodBossConfig;
import com.example.godboss.entity.CelestialDragonEntity;
import com.example.godboss.entity.GodBossEntity;
import com.example.godboss.entity.SkillFxEntity;
import com.example.godboss.power.GodPower;
import com.example.godboss.registry.ModEntities;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * "Non-hitbox erasure": targets are selected with plain vector maths on their position,
 * never with AABB / hitbox intersection or block raycasts, then removed from the world.
 * Always runs on the server thread (called from the boss tick).
 */
public final class ErasureSkill {
    private static final double PARTICLE_RANGE_SQR = 400.0 * 400.0;

    private ErasureSkill() {}

    /** Erases everything whose position lies inside the sphere. */
    public static int sphere(GodBossEntity boss, ServerLevel level, Vec3 center, double radius) {
        double r2 = radius * radius;
        List<Entity> victims = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (isErasable(boss, e) && e.position().distanceToSqr(center) <= r2) {
                victims.add(e);
            }
        }
        victims.forEach(e -> erase(boss, level, e));   // collected first: never mutate the entity list while iterating
        return victims.size();
    }

    /**
     * Erases everything whose centre lies within {@code radius} of the ray {origin + t*dir, 0 <= t <= range}.
     * Point-to-line distance: t = (p-o).d ; perpDist^2 = |p-o|^2 - t^2.
     */
    public static int beam(GodBossEntity boss, ServerLevel level, Vec3 origin, Vec3 dir, double range, double radius) {
        Vec3 d = dir.normalize();
        double r2 = radius * radius;
        List<Entity> victims = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (!isErasable(boss, e)) continue;
            Vec3 rel = e.position().add(0.0, e.getBbHeight() * 0.5, 0.0).subtract(origin);
            double t = rel.dot(d);
            if (t < 0.0 || t > range) continue;
            if (rel.lengthSqr() - t * t <= r2) victims.add(e);
        }
        victims.forEach(e -> erase(boss, level, e));
        return victims.size();
    }

    static boolean isErasable(GodBossEntity boss, Entity e) {
        if (e == boss || e instanceof GodBossEntity || e instanceof CelestialDragonEntity || e instanceof SkillFxEntity || e.isRemoved()) return false;
        if (e.getType().is(ModEntities.ERASE_IMMUNE)) return false;
        if (e instanceof Player p) {
            return GodBossConfig.ERASE_PLAYERS.get() && !p.isSpectator() && p.isAlive() && !GodPower.has(p);
        }
        if (e instanceof LivingEntity) return true;
        return GodBossConfig.ERASE_NON_LIVING.get();
    }

    static void erase(GodBossEntity boss, ServerLevel level, Entity target) {
        double x = target.getX(), y = target.getY() + target.getBbHeight() * 0.5, z = target.getZ();
        double w = Math.min(target.getBbWidth(), 12.0) * 0.5, h = Math.min(target.getBbHeight(), 24.0) * 0.5;
        sendFar(level, ParticleTypes.END_ROD, x, y, z, 6, w, h, w, 0.05);    // tiny puff only: a mass erase must not flood the network

        if (target instanceof ServerPlayer player) {
            // A connected player must not be discarded (that desyncs the session), so "erasure" means
            // a kill with a damage source that bypasses creative mode, armour, totems and invulnerability.
            // DamageSources#source(..) is private in 1.20.1, so the source is built from the registry holder
            var holder = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DamageTypes.GENERIC_KILL);
            DamageSource src = new DamageSource(holder, boss, boss);
            player.hurt(src, Float.MAX_VALUE);
        } else {
            ForceErase.prepare(target);                // invulnerability, effects and health first ...
            TerminationQueue.enqueue(level, target);   // ... then removed at the end of this level tick (never while iterating)
        }
    }

    /** Erases everything whose centre is within {@code radius} of the polyline (the dragon's body path). */
    public static int polyline(GodBossEntity boss, ServerLevel level, List<Vec3> pts, double radius) {
        if (pts.size() < 2) return 0;
        double r2 = radius * radius;
        List<Entity> victims = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (!isErasable(boss, e)) continue;
            Vec3 p = e.position().add(0.0, e.getBbHeight() * 0.5, 0.0);
            for (int i = 0; i < pts.size() - 1; i++) {
                if (distSqrToSegment(p, pts.get(i), pts.get(i + 1)) <= r2) { victims.add(e); break; }
            }
        }
        victims.forEach(e -> erase(boss, level, e));
        return victims.size();
    }

    /** Erases every erasable entity in the level (THE WORLD IS END). Blocks and chunks are never touched. */
    public static int everything(GodBossEntity boss, ServerLevel level) {
        List<Entity> victims = new ArrayList<>();
        for (Entity e : level.getAllEntities()) if (isErasable(boss, e)) victims.add(e);
        victims.forEach(e -> erase(boss, level, e));
        return victims.size();
    }

    private static double distSqrToSegment(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double l2 = ab.lengthSqr();
        double t = l2 < 1.0E-9 ? 0.0 : Mth.clamp(p.subtract(a).dot(ab) / l2, 0.0, 1.0);
        return p.distanceToSqr(a.add(ab.scale(t)));
    }

    /** Sends a particle burst to every player within 400 blocks (vanilla limits it to 32). */
    public static void sendFar(ServerLevel level, ParticleOptions particle, double x, double y, double z,
                               int count, double dx, double dy, double dz, double speed) {
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(x, y, z) < PARTICLE_RANGE_SQR) {
                level.sendParticles(p, particle, true, x, y, z, count, dx, dy, dz, speed);
            }
        }
    }
}
