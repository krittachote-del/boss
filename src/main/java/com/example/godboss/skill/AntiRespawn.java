package com.example.godboss.skill;

import com.example.godboss.GodBossMod;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Some bosses notice they vanished and spawn themselves again. After an entity needed the heavy part of the erasure ladder,
 * the same entity type is refused re-entry near that spot for 10 seconds.
 */
@Mod.EventBusSubscriber(modid = GodBossMod.MOD_ID)
public final class AntiRespawn {
    private record Block(EntityType<?> type, Vec3 pos, long until, ResourceKey<Level> dimension) {}

    private static final List<Block> BLOCKS = new CopyOnWriteArrayList<>();
    private static final double RADIUS_SQR = 96.0 * 96.0;

    private AntiRespawn() {}

    public static void register(ServerLevel level, Entity erased) {
        BLOCKS.add(new Block(erased.getType(), erased.position(), level.getGameTime() + 200, level.dimension()));
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (BLOCKS.isEmpty() || event.getLevel().isClientSide()) return;
        Level level = event.getLevel();
        long now = level.getGameTime();
        BLOCKS.removeIf(b -> b.until() < now);
        Entity e = event.getEntity();
        for (Block b : BLOCKS) {
            if (b.dimension() == level.dimension() && e.getType() == b.type() && e.position().distanceToSqr(b.pos()) < RADIUS_SQR) {
                event.setCanceled(true);
                return;
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) { BLOCKS.clear(); }
}
