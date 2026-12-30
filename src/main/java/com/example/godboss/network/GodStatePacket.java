package com.example.godboss.network;

import com.example.godboss.client.ClientHooks;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/** Server -> client: whether this player holds God Power, which form they are in (0 original, 1 phase 1, 2 phase 2), and whether to open the wheel. */
public record GodStatePacket(boolean enabled, int form, boolean open) {
    public static void encode(GodStatePacket m, FriendlyByteBuf buf) {
        buf.writeBoolean(m.enabled);
        buf.writeVarInt(m.form);
        buf.writeBoolean(m.open);
    }

    public static GodStatePacket decode(FriendlyByteBuf buf) {
        return new GodStatePacket(buf.readBoolean(), buf.readVarInt(), buf.readBoolean());
    }

    public static void handle(GodStatePacket m, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.onGodState(m.enabled(), m.form(), m.open())));
        ctx.get().setPacketHandled(true);
    }
}
