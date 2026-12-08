package com.me.master.waitingscreen.client.network.payload;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record ImgChunkPayload(String screenName, int chunkIndex, byte[] data) implements CustomPayload {

    public static final Id<ImgChunkPayload> ID =
            new Id<>(Identifier.of("waitingscreen", "img_chunk"));

    public static final PacketCodec<RegistryByteBuf, ImgChunkPayload> CODEC =
            PacketCodec.of(ImgChunkPayload::write, ImgChunkPayload::new);

    public ImgChunkPayload(RegistryByteBuf buf) {
        this(buf.readString(), buf.readVarInt(), readBytes(buf));
    }

    private static byte[] readBytes(RegistryByteBuf buf) {
        int length = buf.readVarInt();
        byte[] data = new byte[length];
        buf.readBytes(data);
        return data;
    }

    private void write(RegistryByteBuf buf) {
        buf.writeString(screenName);
        buf.writeVarInt(chunkIndex);
        buf.writeVarInt(data.length);
        buf.writeBytes(data);
    }

    @Override
    public Id<? extends CustomPayload> getId() { return ID; }
}