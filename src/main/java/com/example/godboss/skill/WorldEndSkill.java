package com.example.godboss.skill;

import com.example.godboss.config.GodBossConfig;
import com.example.godboss.entity.GodBossEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

/**
 * THE WORLD IS END: the world is crushed in his hand. Server effect: the difficulty goes Peaceful (hostile mobs
 * vanish and cannot respawn), everything that can be erased is queued for termination, and a few seconds later the
 * original difficulty is restored. Blocks and chunks are not modified, so the world save stays intact.
 */
public final class WorldEndSkill {
    private WorldEndSkill() {}

    public static void execute(GodBossEntity boss, ServerLevel bossLevel) {
        MinecraftServer server = bossLevel.getServer();
        DifficultyGuard.enterPeaceful(server, GodBossConfig.WORLD_END_PEACE_TICKS.get());
        if (GodBossConfig.WORLD_END_ALL_DIMENSIONS.get()) {
            for (ServerLevel level : server.getAllLevels()) ErasureSkill.everything(boss, level);
        } else {
            ErasureSkill.everything(boss, bossLevel);
        }
    }
}
