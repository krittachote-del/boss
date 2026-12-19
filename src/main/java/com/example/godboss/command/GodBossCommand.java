package com.example.godboss.command;

import com.example.godboss.GodBossMod;
import com.example.godboss.entity.GodBossEntity;
import com.example.godboss.registry.ModEntities;
import com.mojang.brigadier.CommandDispatcher;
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

/** /godboss spawn   - spawns the boss at your position.   /godboss defeat - plays the death sequence of every boss in this dimension. */
@Mod.EventBusSubscriber(modid = GodBossMod.MOD_ID)
public final class GodBossCommand {
    private GodBossCommand() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        d.register(Commands.literal("godboss").requires(s -> s.hasPermission(2))
                .then(Commands.literal("spawn").executes(ctx -> {
                    CommandSourceStack src = ctx.getSource();
                    ModEntities.GOD_BOSS.get().spawn(src.getLevel(), BlockPos.containing(src.getPosition()), MobSpawnType.COMMAND);
                    return 1;
                }))
                .then(Commands.literal("defeat").executes(ctx -> {
                    CommandSourceStack src = ctx.getSource();
                    List<GodBossEntity> bosses = new ArrayList<>();
                    for (Entity e : src.getLevel().getAllEntities()) {
                        if (e instanceof GodBossEntity b) bosses.add(b);
                    }
                    if (bosses.isEmpty()) {
                        src.sendFailure(Component.translatable("commands.godboss.none"));
                        return 0;
                    }
                    bosses.forEach(GodBossEntity::beginDefeat);
                    src.sendSuccess(() -> Component.translatable("commands.godboss.defeated", bosses.size()), true);
                    return bosses.size();
                })));
    }
}
