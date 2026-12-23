package com.example.godboss.command;

import com.example.godboss.GodBossMod;
import com.example.godboss.entity.GodBossEntity;
import com.example.godboss.registry.ModEntities;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * /godboss spawn              spawns the boss at your position
 * /godboss defeat             a lethal attempt, exactly like /kill: Phase 1 -> death cutscene -> Phase 2 -> last stand -> final death
 * /godboss phase2             jumps straight to Phase 2 (testing)
 * /godboss cast <skill>       spatial | beam | ultimate | dragon | punch | cosmos | worldend | domain   (testing; Phase 2 powers need Phase 2)
 * /godboss forceremove        skips every protection and cutscene (use it when a world is stuck)
 */
@Mod.EventBusSubscriber(modid = GodBossMod.MOD_ID)
public final class GodBossCommand {
    private GodBossCommand() {}

    private static List<GodBossEntity> bosses(CommandSourceStack src) {
        List<GodBossEntity> list = new ArrayList<>();
        for (Entity e : src.getLevel().getAllEntities()) if (e instanceof GodBossEntity b) list.add(b);
        return list;
    }

    private static int forEachBoss(CommandSourceStack src, Consumer<GodBossEntity> action) {
        List<GodBossEntity> list = bosses(src);
        if (list.isEmpty()) { src.sendFailure(Component.translatable("commands.godboss.none")); return 0; }
        list.forEach(action);
        src.sendSuccess(() -> Component.translatable("commands.godboss.done", list.size()), true);
        return list.size();
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("godboss").requires(s -> s.hasPermission(2));
        root.then(Commands.literal("spawn").executes(ctx -> {
            CommandSourceStack src = ctx.getSource();
            ModEntities.GOD_BOSS.get().spawn(src.getLevel(), BlockPos.containing(src.getPosition()), MobSpawnType.COMMAND);
            return 1;
        }));
        root.then(Commands.literal("defeat").executes(ctx -> forEachBoss(ctx.getSource(), GodBossEntity::beginDefeat)));
        root.then(Commands.literal("phase2").executes(ctx -> forEachBoss(ctx.getSource(), GodBossEntity::debugForcePhase2)));
        root.then(Commands.literal("forceremove").executes(ctx -> forEachBoss(ctx.getSource(), GodBossEntity::forceRemove)));

        LiteralArgumentBuilder<CommandSourceStack> cast = Commands.literal("cast");
        String[] names = {"spatial", "beam", "ultimate", "dragon", "punch", "cosmos", "worldend", "domain"};
        int[] states = {GodBossEntity.SPATIAL, GodBossEntity.BEAM, GodBossEntity.ULTIMATE, GodBossEntity.DRAGON, GodBossEntity.PUNCH,
                GodBossEntity.COSMOS, GodBossEntity.WORLD_END, GodBossEntity.DOMAIN};
        for (int i = 0; i < names.length; i++) {
            final int state = states[i];
            cast.then(Commands.literal(names[i]).executes(ctx -> forEachBoss(ctx.getSource(), b -> b.debugCast(state))));
        }
        root.then(cast);
        event.getDispatcher().register(root);
    }
}
