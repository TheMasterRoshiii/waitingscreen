package com.me.master.waitingscreen.client.network.payload;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record ScreenChangePayload(String screenName) implements CustomPayload {

    public static final Id<ScreenChangePayload> ID =
            new Id<>(Identifier.of("waitingscreen", "screen_change"));

    public static final PacketCodec<RegistryByteBuf, ScreenChangePayload> CODEC =
            PacketCodec.of(ScreenChangePayload::write, ScreenChangePayload::new);

    public ScreenChangePayload(RegistryByteBuf buf) {
        this(buf.readString());
    }

    private void write(RegistryByteBuf buf) {
        buf.writeString(screenName);
    }

    @Override
    public Id<? extends CustomPayload> getId() { return ID; }
}