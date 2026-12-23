package com.example.godboss.skill;

import com.example.godboss.GodBossMod;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * THE WORLD IS END switches the server to Peaceful for a few seconds. The player's original difficulty is stored
 * in the world's saved data FIRST, so if the server stops or crashes in the middle of the skill it is restored on
 * the next start. The skill therefore can never leave a world stuck on Peaceful.
 */
@Mod.EventBusSubscriber(modid = GodBossMod.MOD_ID)
public final class DifficultyGuard extends SavedData {
    private static final String ID = "godboss_difficulty";
    private static volatile boolean pendingRestore;          // cheap flag so the tick handler costs nothing when idle

    boolean active;
    int originalId = Difficulty.NORMAL.getId();
    long restoreAtTick;

    public static DifficultyGuard get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(DifficultyGuard::load, DifficultyGuard::new, ID);
    }

    public static DifficultyGuard load(CompoundTag tag) {
        DifficultyGuard g = new DifficultyGuard();
        g.active = tag.getBoolean("Active");
        g.originalId = tag.getInt("Original");
        return g;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        tag.putBoolean("Active", active);
        tag.putInt("Original", originalId);
        return tag;
    }

    /** Switch to Peaceful for {@code ticks} ticks. Hardcore worlds are left alone (they are always Hard). */
    public static void enterPeaceful(MinecraftServer server, int ticks) {
        if (server.getWorldData().isHardcore()) return;
        DifficultyGuard g = get(server);
        if (!g.active) {
            g.originalId = server.getWorldData().getDifficulty().getId();
            g.active = true;
        }
        g.restoreAtTick = server.getTickCount() + ticks;
        g.setDirty();
        pendingRestore = true;
        server.setDifficulty(Difficulty.PEACEFUL, true);
    }

    private void restore(MinecraftServer server) {
        if (!active) return;
        server.setDifficulty(Difficulty.byId(originalId), true);
        active = false;
        setDirty();
        pendingRestore = false;
        GodBossMod.LOGGER.info("God Boss: difficulty restored to {}", Difficulty.byId(originalId));
    }

    @SubscribeEvent
    public static void onLevelTick(TickEvent.LevelTickEvent event) {
        if (!pendingRestore || event.phase != TickEvent.Phase.END || event.level.isClientSide() || event.level.dimension() != Level.OVERWORLD) return;
        MinecraftServer server = event.level.getServer();
        if (server == null) return;
        DifficultyGuard g = get(server);
        if (server.getTickCount() >= g.restoreAtTick) g.restore(server);
    }

    /** A crash / stop in the middle of the skill: put the difficulty back as soon as the server is up again. */
    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        DifficultyGuard g = get(event.getServer());
        if (g.active) g.restore(event.getServer());
    }
}
