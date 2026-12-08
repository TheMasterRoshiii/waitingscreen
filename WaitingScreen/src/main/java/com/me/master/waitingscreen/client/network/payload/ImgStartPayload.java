package com.me.master.waitingscreen.client.network.payload;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record ImgStartPayload(String screenName, int totalChunks) implements CustomPayload {

    public static final Id<ImgStartPayload> ID =
            new Id<>(Identifier.of("waitingscreen", "img_start"));

    public static final PacketCodec<RegistryByteBuf, ImgStartPayload> CODEC =
            PacketCodec.of(ImgStartPayload::write, ImgStartPayload::new);

    public ImgStartPayload(RegistryByteBuf buf) {
        this(buf.readString(), buf.readVarInt());
    }

    private void write(RegistryByteBuf buf) {
        buf.writeString(screenName);
        buf.writeVarInt(totalChunks);
    }

    @Override
    public Id<? extends CustomPayload> getId() { return ID; }
}