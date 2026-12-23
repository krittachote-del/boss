package com.example.godboss.skill;

import com.example.godboss.GodBossMod;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Safe, tick-queued entity termination. Skills never remove entities while iterating the entity list
 * (that is what causes ConcurrentModificationException): they enqueue the victim, and the queue is drained
 * at the END of that level's tick, on the server thread, where nothing is iterating anything.
 */
@Mod.EventBusSubscriber(modid = GodBossMod.MOD_ID)
public final class TerminationQueue {
    private static final Map<ResourceKey<Level>, Queue<Entity>> QUEUES = new ConcurrentHashMap<>();
    private static final int BUDGET_PER_TICK = 4000;

    private TerminationQueue() {}

    public static void enqueue(ServerLevel level, Entity entity) {
        QUEUES.computeIfAbsent(level.dimension(), k -> new ConcurrentLinkedQueue<>()).add(entity);
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.level instanceof ServerLevel level)) return;
        Queue<Entity> queue = QUEUES.get(level.dimension());
        if (queue == null || queue.isEmpty()) return;
        Entity e;
        for (int i = 0; i < BUDGET_PER_TICK && (e = queue.poll()) != null; i++) terminate(e);
    }

    private static void terminate(Entity e) {
        if (e.isRemoved() || e instanceof Player) return;
        try {
            e.kill();                                            // what /kill does
        } catch (Throwable t) {
            GodBossMod.LOGGER.debug("kill() threw for {}", e, t);
        }
        try {
            if (!e.isRemoved()) e.setRemoved(Entity.RemovalReason.KILLED);   // entities that override remove()/kill() still end here
        } catch (Throwable t) {
            GodBossMod.LOGGER.debug("setRemoved threw for {}", e, t);
        }
    }
}
