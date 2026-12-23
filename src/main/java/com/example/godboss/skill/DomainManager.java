package com.example.godboss.skill;

import com.example.godboss.GodBossMod;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** Server-side registry of the Eternal Heaven domains that are currently open. */
@Mod.EventBusSubscriber(modid = GodBossMod.MOD_ID)
public final class DomainManager {
    public record Domain(UUID owner, Vec3 center, double radius) {}

    private static final Map<ResourceKey<Level>, List<Domain>> ACTIVE = new ConcurrentHashMap<>();

    private DomainManager() {}

    public static void register(Level level, Domain domain) {
        ACTIVE.computeIfAbsent(level.dimension(), k -> new CopyOnWriteArrayList<>()).add(domain);
    }

    public static void unregister(Level level, UUID owner) {
        List<Domain> list = ACTIVE.get(level.dimension());
        if (list != null) list.removeIf(d -> d.owner().equals(owner));
    }

    /** Pure maths on the entity position - no hitbox. */
    public static boolean isInside(Level level, Vec3 pos) {
        if (ACTIVE.isEmpty()) return false;
        List<Domain> list = ACTIVE.get(level.dimension());
        if (list == null) return false;
        for (Domain d : list) if (d.center().distanceToSqr(pos) <= d.radius() * d.radius()) return true;
        return false;
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) { ACTIVE.clear(); }
}
