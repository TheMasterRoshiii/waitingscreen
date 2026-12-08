package com.me.master.waitingscreen.network.packet;

import com.me.master.waitingscreen.client.WaitingscreenClient;
import com.me.master.waitingscreen.util.NetworkLimits;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public record ImageDataPacket(String screenName, int totalLength, int chunkIndex, int chunkCount, byte[] imageData) {

    public static void encode(ImageDataPacket packet, FriendlyByteBuf buf) {
        buf.writeUtf(packet.screenName);
        buf.writeVarInt(packet.totalLength);
        buf.writeVarInt(packet.chunkIndex);
        buf.writeVarInt(packet.chunkCount);
        buf.writeVarInt(packet.imageData.length);
        buf.writeBytes(packet.imageData);
    }

    public static ImageDataPacket decode(FriendlyByteBuf buf) {
        String screenName = buf.readUtf();
        int totalLength = buf.readVarInt();
        int chunkIndex = buf.readVarInt();
        int chunkCount = buf.readVarInt();
        int length = buf.readVarInt();
        if (totalLength <= 0 || totalLength > NetworkLimits.MAX_IMAGE_BYTES) {
            throw new IllegalArgumentException("Invalid image length");
        }
        if (chunkCount <= 0 || chunkIndex < 0 || chunkIndex >= chunkCount) {
            throw new IllegalArgumentException("Invalid image chunk coordinates");
        }
        if (length <= 0 || length > NetworkLimits.IMAGE_CHUNK_BYTES || length > buf.readableBytes()) {
            throw new IllegalArgumentException("Invalid image chunk length");
        }
        byte[] imageData = new byte[length];
        buf.readBytes(imageData);
        return new ImageDataPacket(screenName, totalLength, chunkIndex, chunkCount, imageData);
    }

    public static void handle(ImageDataPacket packet, Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> WaitingscreenClient.handleImageData(packet)));
        ctx.get().setPacketHandled(true);
    }
}
