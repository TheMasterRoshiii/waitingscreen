package com.me.master.waitingscreen.network.packet;

import com.me.master.waitingscreen.client.WaitingscreenClient;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ScreenChangePacket(String screenName) {

    public static void encode(ScreenChangePacket packet, FriendlyByteBuf buf) {
        buf.writeUtf(packet.screenName);
    }

    public static ScreenChangePacket decode(FriendlyByteBuf buf) {
        return new ScreenChangePacket(buf.readUtf());
    }

    public static void handle(ScreenChangePacket packet, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> WaitingscreenClient.handleScreenChange(packet)));
        ctx.get().setPacketHandled(true);
    }
}
