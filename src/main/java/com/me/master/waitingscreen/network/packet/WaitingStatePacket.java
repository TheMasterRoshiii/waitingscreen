package com.me.master.waitingscreen.network.packet;

import com.me.master.waitingscreen.client.WaitingscreenClient;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record WaitingStatePacket(boolean isWaiting, int currentPlayers, int requiredPlayers,
                                 String screenName, boolean allowEscMenu, boolean exempt, boolean blockChat) {

    public static void encode(WaitingStatePacket packet, FriendlyByteBuf buf) {
        buf.writeBoolean(packet.isWaiting);
        buf.writeInt(packet.currentPlayers);
        buf.writeInt(packet.requiredPlayers);
        buf.writeUtf(packet.screenName);
        buf.writeBoolean(packet.allowEscMenu);
        buf.writeBoolean(packet.exempt);
        buf.writeBoolean(packet.blockChat);
    }

    public static WaitingStatePacket decode(FriendlyByteBuf buf) {
        return new WaitingStatePacket(
                buf.readBoolean(),
                buf.readInt(),
                buf.readInt(),
                buf.readUtf(),
                buf.readBoolean(),
                buf.readBoolean(),
                buf.readBoolean()
        );
    }

    public static void handle(WaitingStatePacket packet, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, 
                () -> () -> WaitingscreenClient.handleWaitingState(packet)));
        ctx.get().setPacketHandled(true);
    }
}
