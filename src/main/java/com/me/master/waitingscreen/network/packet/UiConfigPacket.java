package com.me.master.waitingscreen.network.packet;

import com.me.master.waitingscreen.client.WaitingscreenClient;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record UiConfigPacket(
        String text,
        int color,
        float scale,
        float playerCountScale,
        int waitingTextX,
        int waitingTextY,
        int playerCountX,
        int playerCountY,
        int missingTextX,
        int missingTextY,
        int escTextX,
        int escTextY,
        int playerCurrentColor,
        int playerRequiredColor
) {

    public static void encode(UiConfigPacket packet, FriendlyByteBuf buf) {
        buf.writeUtf(packet.text);
        buf.writeInt(packet.color);
        buf.writeFloat(packet.scale);
        buf.writeFloat(packet.playerCountScale);
        buf.writeInt(packet.waitingTextX);
        buf.writeInt(packet.waitingTextY);
        buf.writeInt(packet.playerCountX);
        buf.writeInt(packet.playerCountY);
        buf.writeInt(packet.missingTextX);
        buf.writeInt(packet.missingTextY);
        buf.writeInt(packet.escTextX);
        buf.writeInt(packet.escTextY);
        buf.writeInt(packet.playerCurrentColor);
        buf.writeInt(packet.playerRequiredColor);
    }

    public static UiConfigPacket decode(FriendlyByteBuf buf) {
        return new UiConfigPacket(
                buf.readUtf(),
                buf.readInt(),
                buf.readFloat(),
                buf.readFloat(),
                buf.readInt(),
                buf.readInt(),
                buf.readInt(),
                buf.readInt(),
                buf.readInt(),
                buf.readInt(),
                buf.readInt(),
                buf.readInt(),
                buf.readInt(),
                buf.readInt()
        );
    }

    public static void handle(UiConfigPacket packet, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> WaitingscreenClient.handleUiConfig(packet)));
        ctx.get().setPacketHandled(true);
    }
}
