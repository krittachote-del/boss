package com.example.godboss.command;

import com.example.godboss.GodBossMod;
import com.example.godboss.power.GodPower;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * /godpower          grants God Power (OP only) and opens the wheel; run it again to reopen the wheel (or press G)
 * /godpower off      removes the power (OP only)
 * /godpower act <id> used by the wheel; works only for players who hold God Power
 */
@Mod.EventBusSubscriber(modid = GodBossMod.MOD_ID)
public final class GodPowerCommand {
    private GodPowerCommand() {}

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("godpower")
                .executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    if (!GodPower.has(p) && !ctx.getSource().hasPermission(2)) {
                        ctx.getSource().sendFailure(Component.literal("ต้องเป็น OP เพื่อรับ God Power"));
                        return 0;
                    }
                    GodPower.grantOrOpen(p);
                    return 1;
                })
                .then(Commands.literal("off").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    if (!ctx.getSource().hasPermission(2) || !GodPower.has(p)) return 0;
                    GodPower.revoke(p);
                    return 1;
                }))
                .then(Commands.literal("act").then(Commands.argument("id", StringArgumentType.word()).executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    if (!GodPower.has(p)) return 0;
                    GodPower.act(p, StringArgumentType.getString(ctx, "id"));
                    return 1;
                }))));
    }
}
